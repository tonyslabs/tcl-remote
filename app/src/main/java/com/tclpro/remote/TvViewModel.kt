package com.tclpro.remote

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Lo que la app sabe de la TV en este momento (lo llena el sondeo mientras la pestaña Control está visible). */
data class SmartState(
    val volume: VolumeInfo? = null,
    val media: MediaInfo? = null,
    /** elapsedRealtime de la TV cuando se leyó `media` (para extrapolar la posición). */
    val nowMs: Long = 0,
    val focusPkg: String? = null,
    val slider: SliderNode? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TvViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val conn = TvConnection(app)
    private val appsFile = File(app.filesDir, "apps.json")

    val config = MutableStateFlow(store.load())
    val state: StateFlow<ConnState> = conn.state
    val apps = MutableStateFlow<List<TvApp>>(emptyList())
    val appsLoading = MutableStateFlow(false)
    val console = MutableStateFlow<List<String>>(emptyList())
    val screenshot = MutableStateFlow<Bitmap?>(null)
    val info = MutableStateFlow<String?>(null)
    val runningId = MutableStateFlow<String?>(null)
    val smart = MutableStateFlow(SmartState())
    val agentOn = MutableStateFlow(false)
    /** Latencia media (ms) de los últimos envíos de teclas, para mostrarla en Pro. */
    val keyLatencyMs = MutableStateFlow<Int?>(null)
    val sleepEndsAt = MutableStateFlow<Long?>(null)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** Teclas en un solo hilo para que se respete el orden; lo pesado va aparte. */
    private val keyDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    /** Un gesto = una entrada (nunca se parte un lote al descartar). */
    private class KeyEntry(val at: Long, val codes: List<Int>)
    private val keyQueue = Channel<KeyEntry>(Channel.UNLIMITED)
    private var probeJob: Job? = null
    @Volatile private var lastKeyAt = 0L
    private val connecting = java.util.concurrent.atomic.AtomicBoolean(false)

    init {
        loadAppsCache()
        connect()
        startKeySender()
    }

    // ---------- config ----------
    @Synchronized
    fun updateConfig(f: (AppConfig) -> AppConfig) {
        val n = f(config.value)
        config.value = n
        try { store.save(n) } catch (e: Throwable) { say("No se pudo guardar la configuración: ${e.message}") }
    }

    fun saveButton(b: CustomButton) = updateConfig { c ->
        val i = c.buttons.indexOfFirst { it.id == b.id }
        c.copy(buttons = if (i >= 0) c.buttons.toMutableList().also { it[i] = b } else c.buttons + b)
    }

    fun deleteButton(id: String) = updateConfig { c -> c.copy(buttons = c.buttons.filterNot { it.id == id }) }

    fun moveButton(id: String, delta: Int) = updateConfig { c ->
        val l = c.buttons.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + delta
        if (i >= 0 && j in l.indices) { val t = l[i]; l[i] = l[j]; l[j] = t }
        c.copy(buttons = l)
    }

    fun exportButtons(): String = AppJson.encodeToString(ListSerializer(CustomButton.serializer()), config.value.buttons)

    /**
     * Importa botones (JSON) con id nuevo. Los botones con acciones `shell` se avisan: ejecutan
     * comandos en la TV cuando los tocás.
     */
    fun importButtons(json: String): Int = try {
        var dropped = 0
        val list = AppJson.decodeFromString(ListSerializer(CustomButton.serializer()), json).map { b ->
            // Los paquetes se interpolan en comandos de la TV: solo se aceptan nombres sin metacaracteres.
            val ok = b.actions.filter { a ->
                val pkg = when (a) { is AppAct -> a.pkg; is WaitAppAct -> a.pkg; else -> null }
                (pkg == null || isSafePkg(pkg)).also { if (!it) dropped++ }
            }
            b.copy(id = java.util.UUID.randomUUID().toString(), actions = ok)
        }
        updateConfig { it.copy(buttons = it.buttons + list) }
        val shells = list.count { b -> b.actions.any { it is ShellAct } }
        if (shells > 0) say("$shells botón(es) con comandos shell: revisalos antes de usarlos")
        if (dropped > 0) say("Se descartaron $dropped acción(es) con paquete inválido")
        list.size
    } catch (e: Throwable) {
        say("JSON inválido: ${e.message}")
        0
    }

    fun saveSettings(s: ConnSettings) {
        updateConfig { it.copy(settings = s) }
        connect()
    }

    // ---------- conexión ----------
    /** Conecta si no hay una conexión en curso (arranque y onResume pedían a la vez y se pisaban). */
    fun connect() {
        if (!connecting.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try { connectAndRemember() } finally { connecting.set(false) }
        }
    }

    /** Conecta y, si la TV apareció en otra IP de la LAN (DHCP), la guarda como nueva IP principal. */
    /** Reconecta una sola vez a la vez: si ya hay una en curso, espera a que termine en vez de pisarla. */
    private fun reconnectOnce() {
        if (connecting.compareAndSet(false, true)) {
            try { connectAndRemember() } finally { connecting.set(false) }
        } else {
            var w = 0
            while (connecting.get() && w < 60) { Thread.sleep(500); w++ }
        }
    }

    private fun connectAndRemember() {
        val s = config.value.settings
        val used = conn.connect(s)
        if (used != null && used != s.host && used != s.hostAlt) updateConfig { it.copy(settings = s.copy(host = used)) }
    }

    fun wake() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                TvConnection.wakeOnLan(config.value.settings.mac)
                say("Wake-on-LAN enviado")
                delay(4000)
                if (!conn.connected()) connectAndRemember()
            } catch (e: Throwable) { say(e.message ?: "Error WOL") }
        }
    }

    private fun say(m: String) { messages.tryEmit(m) }

    /** Ejecuta un comando; si se cayó la conexión, reconecta una vez y reintenta. */
    private fun exec(cmd: String): String = try {
        conn.shell(cmd)
    } catch (_: Throwable) {
        reconnectOnce()
        conn.shell(cmd)
    }

    private fun launchIo(d: CoroutineDispatcher = Dispatchers.IO, block: suspend () -> Unit) {
        viewModelScope.launch(d) {
            try { block() } catch (e: Throwable) { say(e.message ?: "Error") }
        }
    }

    // ---------- teclas: cola + lotes ----------
    /**
     * Todas las pulsaciones pasan por una cola. El emisor las agrupa en lotes (una sola llamada al agente
     * o a `input`) y, si el usuario va más rápido que la TV, descarta las más viejas para no quedar atrasado.
     */
    private fun startKeySender() {
        viewModelScope.launch(keyDispatcher) {
            val batch = ArrayList<Int>(64)
            val samples = ArrayDeque<Long>()
            while (true) {
                batch.clear()
                val first = keyQueue.receive()
                fun fresh(e: KeyEntry) = System.currentTimeMillis() - e.at <= 2500
                if (fresh(first)) batch += first.codes
                // Agrupa los gestos que ya esperan; descarta enteros solo los que llevan >2.5 s de atraso.
                var taken = 0
                while (taken < 20) {
                    val e = keyQueue.tryReceive().getOrNull() ?: break
                    if (fresh(e)) batch += e.codes
                    taken++
                }
                if (batch.isEmpty()) continue
                val t0 = System.nanoTime()
                try {
                    conn.sendKeys(batch)
                } catch (e: Throwable) {
                    try { reconnectOnce(); conn.sendKeys(batch) } catch (e2: Throwable) { say(e2.message ?: "Error") }
                }
                val ms = (System.nanoTime() - t0) / 1_000_000
                lastKeyAt = System.currentTimeMillis()
                android.util.Log.d("TCLPRO", "keys n=${batch.size} agent=${conn.agentReady()} ms=$ms")
                samples.addLast(ms); if (samples.size > 20) samples.removeFirst()
                keyLatencyMs.value = samples.average().roundToInt()
                agentOn.value = conn.agentReady()
            }
        }
    }

    fun key(code: Int, long: Boolean = false) {
        if (long) launchIo(keyDispatcher) { conn.sendLongKey(code) }
        else keyQueue.trySend(KeyEntry(System.currentTimeMillis(), listOf(code)))
    }

    fun keys(code: Int, times: Int) {
        keyQueue.trySend(KeyEntry(System.currentTimeMillis(), List(times.coerceIn(1, 60)) { code }))
    }

    fun typeText(t: String) = launchIo(keyDispatcher) { perform(TextAct(t)) }

    fun openApp(pkg: String) = launchIo { perform(AppAct(pkg)) }

    fun shellQuick(cmd: String) = launchIo { exec(cmd) }

    fun settingsPanel(action: String) = launchIo { exec("am start -a $action") }

    /** Ejecuta una acción de forma síncrona (se usa desde corrutinas ya en IO). */
    private suspend fun perform(a: TvAction) {
        when (a) {
            is KeyAct -> {
                if (a.long) repeat(a.repeat.coerceIn(1, 50)) { conn.sendLongKey(a.code); if (a.repeat > 1) delay(150) }
                else conn.sendKeys(List(a.repeat.coerceIn(1, 50)) { a.code })
            }
            is TextAct -> exec("input text ${shQuote(escapeInputText(a.text))}")
            is AppAct -> {
                require(isSafePkg(a.pkg)) { "Paquete inválido" }
                val out = exec("monkey -p ${a.pkg} -c android.intent.category.LEANBACK_LAUNCHER 1")
                if (out.contains("No activities found")) exec("monkey -p ${a.pkg} -c android.intent.category.LAUNCHER 1")
            }
            is ShellAct -> exec(a.cmd)
            is UrlAct -> exec("am start -a android.intent.action.VIEW -d ${shQuote(a.url)}")
            is DelayAct -> delay(a.ms.coerceIn(0, 60_000))
            is WaitAppAct -> { require(isSafePkg(a.pkg)) { "Paquete inválido" }; waitForApp(a.pkg, a.timeoutMs.coerceIn(500, 60_000)) }
            is VolumeToAct -> adjustVolume(a.percent.coerceIn(0, 100))
            is SleepTimerAct -> doStartSleepTimer(a.minutes)
        }
    }

    fun run(b: CustomButton) {
        if (runningId.value != null) return
        viewModelScope.launch(Dispatchers.IO) {
            runningId.value = b.id
            try {
                for (a in b.actions) perform(a)
            } catch (e: Throwable) {
                say("${b.label}: ${e.message}")
            } finally {
                runningId.value = null
            }
        }
    }

    private suspend fun waitForApp(pkg: String, timeoutMs: Long) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (parseFocusPkg(exec("dumpsys window | grep -m1 mCurrentFocus")) == pkg) return
            delay(500)
        }
    }

    // ---------- sondeo inteligente + barras ----------
    private val probeCmd =
        "dumpsys audio | sed -n '/- STREAM_MUSIC:/,/Devices:/p'; echo '##MEDIA'; " +
            "dumpsys media_session | grep -E 'package=|active=|state=PlaybackState|metadata:'; echo '##FOCUS'; " +
            "dumpsys window | grep -m1 mCurrentFocus; echo '##UP'; cat /proc/uptime"

    /** Activa/desactiva el sondeo (la UI lo enciende solo cuando Control está visible y la app en primer plano). */
    fun setProbing(on: Boolean) {
        if (on && probeJob?.isActive == true) return
        probeJob?.cancel()
        if (!on) { probeJob = null; return }
        probeJob = viewModelScope.launch(Dispatchers.IO) {
            var lastSliderAt = 0L
            while (true) {
                // Mientras el usuario manda teclas, el sondeo se calla: la TV es lenta y se atrasaría.
                if (System.currentTimeMillis() - lastKeyAt < 2500) { delay(500); continue }
                if (conn.connected()) {
                    try {
                        val out = conn.shell(probeCmd)
                        fun part(a: String, b: String?) =
                            out.substringAfter(a, "").let { if (b == null) it else it.substringBefore(b) }
                        val vol = parseVolume(out.substringBefore("##MEDIA"))
                        val media = pickMedia(parseMediaSessions(part("##MEDIA", "##FOCUS")))
                        val focus = parseFocusPkg(part("##FOCUS", "##UP"))
                        val up = part("##UP", null).trim().substringBefore(' ').toDoubleOrNull()?.let { (it * 1000).toLong() } ?: 0L
                        var slider = smart.value.slider
                        if (focus == "com.android.tv.settings") {
                            // Ajustes de Android TV sí expone su jerarquía: detecta la barra enfocada sola.
                            if (System.currentTimeMillis() - lastSliderAt > 3500) {
                                lastSliderAt = System.currentTimeMillis()
                                slider = parseFocusedSlider(
                                    conn.shell("uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; cat /data/local/tmp/ui.xml"),
                                )
                            }
                        } else slider = null
                        smart.value = SmartState(vol, media, up, focus, slider)
                    } catch (_: Throwable) { /* conexión caída: el próximo ciclo reintenta */ }
                }
                delay(2000)
            }
        }
    }

    private fun readVolume(): VolumeInfo? =
        parseVolume(exec("dumpsys audio | sed -n '/- STREAM_MUSIC:/,/Devices:/p'")).also { v ->
            if (v != null) smart.value = smart.value.copy(volume = v)
        }

    /**
     * Lleva el volumen a `targetPct` % en lazo cerrado: manda un lote de VOL+/VOL−, relee el volumen real,
     * aprende cuántos niveles sube cada pulsación en esta TV y corrige hasta quedar dentro de la tolerancia.
     */
    fun setVolumePercent(targetPct: Int) = launchIo { adjustVolume(targetPct.coerceIn(0, 100)) }

    private suspend fun adjustVolume(targetPct: Int) {
        var step = 0f
        var total = 0      // tope duro de pulsaciones por llamada (salida fija/ARC: no spamear la barra de sonido)
        var stalls = 0
        repeat(8) {
            val v = readVolume() ?: return
            val targetLevel = (targetPct * v.max / 100f).roundToInt()
            val diff = targetLevel - v.level
            val tol = max(1, (step / 2f).toInt())
            if (abs(diff) <= tol) return
            val est = if (step > 0f) step else max(1f, v.max / 15f)
            var n = (abs(diff) / est).roundToInt().coerceIn(1, 40)
            if (stalls > 0) n = 1 // si no se movió, prueba con una sola pulsación
            n = n.coerceAtMost(60 - total)
            if (n <= 0) { say("Volumen: demasiadas pulsaciones, me detengo"); return }
            conn.sendKeys(List(n) { if (diff > 0) 24 else 25 })
            total += n
            delay(650)
            val after = readVolume()?.level ?: return
            val moved = abs(after - v.level)
            if (moved > 0) { step = moved.toFloat() / n; stalls = 0 }
            else if (++stalls >= 2) { say("El volumen no responde (¿salida de volumen fijo?)"); return }
        }
    }

    /** Salto relativo en la reproducción activa (±10 s por pulsación de avance/retroceso). */
    fun seekBy(deltaMs: Long) {
        val n = (abs(deltaMs) / 10_000f).roundToInt().coerceIn(1, 60)
        keys(if (deltaMs > 0) 90 else 89, n)
    }

    // ---------- temporizador de sueño (corre en la TV) ----------
    /** Se llama desde la UI (hilo principal): la red va en IO. */
    fun startSleepTimer(minutes: Int) = launchIo { doStartSleepTimer(minutes) }

    private fun doStartSleepTimer(minutes: Int) {
        val m = minutes.coerceIn(1, 600)
        exec(
            // Cancela el temporizador anterior para no dejar dos corriendo (solo se podría cancelar el último).
            "kill \$(cat /data/local/tmp/tclsleep.pid) 2>/dev/null; " +
                "nohup sh -c 'echo \$\$ > /data/local/tmp/tclsleep.pid; sleep ${m * 60}; input keyevent 223; " +
                "rm -f /data/local/tmp/tclsleep.pid' >/dev/null 2>&1 &",
        )
        sleepEndsAt.value = System.currentTimeMillis() + m * 60_000L
        say("La TV apagará la pantalla en $m min")
    }

    fun cancelSleepTimer() = launchIo {
        exec("kill \$(cat /data/local/tmp/tclsleep.pid) 2>/dev/null; rm -f /data/local/tmp/tclsleep.pid")
        sleepEndsAt.value = null
        say("Temporizador cancelado")
    }

    // ---------- apps (con caché en disco) ----------
    private fun loadAppsCache() {
        try {
            if (appsFile.exists()) apps.value = AppJson.decodeFromString(ListSerializer(TvApp.serializer()), appsFile.readText())
        } catch (_: Throwable) {}
    }

    fun loadApps() {
        if (appsLoading.value) return
        appsLoading.value = true
        launchIo {
            try {
                val lean = exec("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER")
                val norm = exec("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER")
                val leanSet = parseComponents(lean)
                val all = leanSet + parseComponents(norm)
                val list = (if (all.isEmpty()) {
                    exec("pm list packages -3").lines().mapNotNull { it.trim().removePrefix("package:").takeIf { p -> p.isNotBlank() } }.toSet()
                } else all)
                    .map { TvApp(it, prettyApp(it), it in leanSet) }
                    .sortedBy { it.label.lowercase() }
                apps.value = list
                try { appsFile.writeText(AppJson.encodeToString(ListSerializer(TvApp.serializer()), list)) } catch (_: Throwable) {}
            } finally {
                appsLoading.value = false
            }
        }
    }

    fun forceStop(pkg: String) = launchIo {
        require(isSafePkg(pkg)) { "Paquete inválido" }
        exec("am force-stop $pkg"); say("Cerrada: ${prettyApp(pkg)}")
    }

    // ---------- pro ----------
    fun runConsole(cmd: String) {
        if (cmd.isBlank()) return
        console.value = console.value + "$ $cmd"
        launchIo {
            val out = try { exec(cmd).trimEnd() } catch (e: Throwable) { "error: ${e.message}" }
            console.value = (console.value + out.ifBlank { "(sin salida)" }).takeLast(400)
        }
    }

    fun clearConsole() { console.value = emptyList() }

    fun takeScreenshot() = launchIo {
        // screencap a archivo + pull: exec-out mete basura en el PNG de esta TV.
        exec("screencap -p /sdcard/.tclpro.png")
        val f = File(getApplication<Application>().cacheDir, "tv.png")
        conn.pull("/sdcard/.tclpro.png", f)
        exec("rm /sdcard/.tclpro.png")
        screenshot.value = BitmapFactory.decodeFile(f.path)
    }

    fun clearScreenshot() { screenshot.value = null }

    fun saveScreenshotToGallery(): File? {
        val f = File(getApplication<Application>().cacheDir, "tv.png")
        if (!f.exists()) return null
        val dir = getApplication<Application>().getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES) ?: return null
        val dest = File(dir, "tv-${System.currentTimeMillis()}.png")
        f.copyTo(dest, overwrite = true)
        say("Guardada en ${dest.path}")
        return dest
    }

    fun loadInfo() = launchIo {
        val out = exec(
            "echo \"Modelo: \$(getprop ro.product.model)\"; " +
                "echo \"Android: \$(getprop ro.build.version.release) (SDK \$(getprop ro.build.version.sdk))\"; " +
                "echo \"Build: \$(getprop ro.build.display.id)\"; " +
                "echo \"Serie: \$(getprop ro.serialno)\"; " +
                "echo \"Uptime: \$(uptime -p 2>/dev/null || uptime)\"; " +
                "grep -E 'MemTotal|MemAvailable' /proc/meminfo; " +
                "echo \"Almacenamiento:\"; df -h /data | tail -1; " +
                "echo \"IP wlan0: \$(ip -f inet addr show wlan0 2>/dev/null | grep -o 'inet [0-9.]*')\"; " +
                "echo \"En pantalla: \$(dumpsys window 2>/dev/null | grep -m1 mCurrentFocus)\"",
        )
        info.value = out.trim()
    }

    /** Cierra la app en primer plano. */
    fun killForeground() = launchIo {
        val pkg = parseFocusPkg(exec("dumpsys window | grep -m1 mCurrentFocus"))
        if (pkg == null || pkg == "com.tcl.tv" || pkg.contains("launcher") || pkg == "com.gathin.tvhome") {
            say("Nada que cerrar ($pkg)")
        } else {
            exec("am force-stop $pkg"); say("Cerrada: ${prettyApp(pkg)}")
        }
    }

    fun reboot() = launchIo { exec("reboot") }

    override fun onCleared() {
        probeJob?.cancel()
        // close() escribe `quit` al agente por la red: no puede ir en el hilo principal.
        Thread { conn.close() }.start()
    }
}
