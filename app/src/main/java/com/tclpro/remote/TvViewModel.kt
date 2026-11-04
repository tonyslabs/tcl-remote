package com.tclpro.remote

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class TvViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val conn = TvConnection(app)

    val config = MutableStateFlow(store.load())
    val state: StateFlow<ConnState> = conn.state
    val apps = MutableStateFlow<List<TvApp>>(emptyList())
    val appsLoading = MutableStateFlow(false)
    val console = MutableStateFlow<List<String>>(emptyList())
    val screenshot = MutableStateFlow<Bitmap?>(null)
    val info = MutableStateFlow<String?>(null)
    val runningId = MutableStateFlow<String?>(null)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** Teclas en un solo hilo para que se respete el orden; lo pesado va aparte. */
    private val keyDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    init {
        connect()
    }

    // ---------- config ----------
    fun updateConfig(f: (AppConfig) -> AppConfig) {
        val n = f(config.value)
        config.value = n
        store.save(n)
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

    fun exportButtons(): String = AppJson.encodeToString(
        kotlinx.serialization.builtins.ListSerializer(CustomButton.serializer()), config.value.buttons,
    )

    /** Importa una lista de botones (JSON); agrega los nuevos con id fresco. Devuelve cuántos. */
    fun importButtons(json: String): Int = try {
        val list = AppJson.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(CustomButton.serializer()), json,
        ).map { it.copy(id = java.util.UUID.randomUUID().toString()) }
        updateConfig { it.copy(buttons = it.buttons + list) }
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
    fun connect() {
        viewModelScope.launch(Dispatchers.IO) { connectAndRemember() }
    }

    /** Conecta y, si la TV apareció en otra IP de la LAN (DHCP), la guarda como nueva IP principal. */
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
        connectAndRemember()
        conn.shell(cmd)
    }

    private fun launchIo(d: CoroutineDispatcher = Dispatchers.IO, block: suspend () -> Unit) {
        viewModelScope.launch(d) {
            try { block() } catch (e: Throwable) { say(e.message ?: "Error") }
        }
    }

    // ---------- control ----------
    fun key(code: Int, long: Boolean = false) = launchIo(keyDispatcher) { perform(KeyAct(code, long)) }

    fun typeText(t: String) = launchIo(keyDispatcher) { perform(TextAct(t)) }

    fun openApp(pkg: String) = launchIo { perform(AppAct(pkg)) }

    fun shellQuick(cmd: String) = launchIo { exec(cmd) }

    fun settingsPanel(action: String) = launchIo { exec("am start -a $action") }

    /** Ejecuta una acción de forma síncrona (se usa desde corrutinas ya en IO). */
    private suspend fun perform(a: TvAction) {
        when (a) {
            is KeyAct -> repeat(a.repeat.coerceIn(1, 50)) {
                exec(if (a.long) "input keyevent --longpress ${a.code}" else "input keyevent ${a.code}")
                if (a.repeat > 1) delay(90)
            }
            is TextAct -> exec("input text ${shQuote(escapeInputText(a.text))}")
            is AppAct -> {
                val out = exec("monkey -p ${a.pkg} -c android.intent.category.LEANBACK_LAUNCHER 1")
                if (out.contains("No activities found")) exec("monkey -p ${a.pkg} -c android.intent.category.LAUNCHER 1")
            }
            is ShellAct -> exec(a.cmd)
            is UrlAct -> exec("am start -a android.intent.action.VIEW -d ${shQuote(a.url)}")
            is DelayAct -> delay(a.ms.coerceIn(0, 60_000))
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

    // ---------- apps ----------
    private val compRegex = Regex("^([A-Za-z0-9_.]+)/\\S+$")

    fun loadApps() {
        if (appsLoading.value) return
        appsLoading.value = true
        launchIo {
            try {
                val lean = exec("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER")
                val norm = exec("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER")
                fun pkgs(s: String) = s.lines().mapNotNull { compRegex.matchEntire(it.trim())?.groupValues?.get(1) }.toSet()
                val leanSet = pkgs(lean)
                val all = leanSet + pkgs(norm)
                val list = (if (all.isEmpty()) {
                    exec("pm list packages -3").lines().mapNotNull { it.trim().removePrefix("package:").takeIf { p -> p.isNotBlank() } }.toSet()
                } else all)
                    .map { TvApp(it, prettyApp(it), it in leanSet) }
                    .sortedBy { it.label.lowercase() }
                apps.value = list
            } finally {
                appsLoading.value = false
            }
        }
    }

    fun forceStop(pkg: String) = launchIo { exec("am force-stop $pkg"); say("Cerrada: ${prettyApp(pkg)}") }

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
        val focus = exec("dumpsys window | grep -m1 mCurrentFocus")
        val pkg = Regex("([A-Za-z0-9_.]+)/").find(focus)?.groupValues?.get(1)
        if (pkg == null || pkg == "com.tcl.tv" || pkg.contains("launcher") || pkg == "com.gathin.tvhome") {
            say("Nada que cerrar ($pkg)")
        } else {
            exec("am force-stop $pkg"); say("Cerrada: ${prettyApp(pkg)}")
        }
    }

    fun reboot() = launchIo { exec("reboot") }
}
