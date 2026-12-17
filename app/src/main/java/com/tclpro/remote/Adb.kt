package com.tclpro.remote

import android.content.Context
import dadb.AdbKeyPair
import dadb.AdbShellPacket
import dadb.AdbShellStream
import dadb.Dadb
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/** Conexión ADB (TCP) a la TV. La app genera su propia llave; la TV pide autorizarla la primera vez. */
class TvConnection(private val ctx: Context) {
    @Volatile private var dadb: Dadb? = null
    @Volatile private var agent: AgentSession? = null
    private val _state = MutableStateFlow(ConnState())
    val state: StateFlow<ConnState> = _state.asStateFlow()

    private fun keyPair(): AdbKeyPair {
        val priv = File(ctx.filesDir, "adbkey")
        val pub = File(ctx.filesDir, "adbkey.pub")
        if (!priv.exists() || !pub.exists()) AdbKeyPair.generate(priv, pub)
        return AdbKeyPair.read(priv, pub)
    }

    private fun reachable(host: String, port: Int, timeoutMs: Int = 2500): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
        true
    } catch (_: Throwable) {
        false
    }

    /** Busca en la subred local (/24) un host con el puerto ADB abierto (por si la TV cambió de IP por DHCP). */
    private fun scanSubnet(port: Int): String? = runCatching { scanSubnetUnsafe(port) }.getOrNull()

    private fun scanSubnetUnsafe(port: Int): String? {
        val mine = (java.net.NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList())
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is java.net.Inet4Address && it.isSiteLocalAddress }?.hostAddress ?: return null
        val prefix = mine.substringBeforeLast('.')
        val pool = java.util.concurrent.Executors.newFixedThreadPool(48)
        try {
            val tasks = (1..254).map { n ->
                val ip = "$prefix.$n"
                java.util.concurrent.Callable<String?> {
                    if (ip != mine && reachable(ip, port, 600)) ip else null
                }
            }
            return pool.invokeAll(tasks).mapNotNull { runCatching { it.get() }.getOrNull() }.firstOrNull()
        } finally {
            pool.shutdownNow()
        }
    }

    /** Prueba host (LAN), hostAlt (Tailscale) y por último escanea la subred. Devuelve el host usado o null. */
    @Synchronized
    fun connect(s: ConnSettings): String? {
        close()
        _state.value = ConnState(Kind.CONNECTING, "Buscando la TV…")
        var host = listOf(s.host, s.hostAlt).filter { it.isNotBlank() }.firstOrNull { reachable(it, s.port) }
        if (host == null) {
            _state.value = ConnState(Kind.CONNECTING, "Escaneando la red…")
            host = scanSubnet(s.port)
        }
        if (host == null) {
            _state.value = ConnState(Kind.ERROR, "TV no alcanzable (¿apagada? ¿ADB activo?)")
            return null
        }
        return try {
            _state.value = ConnState(Kind.CONNECTING, "Autorizá la conexión en la TV si aparece el aviso…")
            val d = Dadb.create(host, s.port, keyPair())
            val model = try {
                d.shell("getprop ro.product.model").output.trim()
            } catch (e: Throwable) {
                try { d.close() } catch (_: Throwable) {} // no filtrar el socket si la TV aún no autorizó la llave
                throw e
            }
            dadb = d
            _state.value = ConnState(Kind.ON, "$model · $host")
            // El agente residente arranca en segundo plano; mientras tanto las teclas usan `input`.
            val a = AgentSession(d, ctx)
            agent = a // asignado antes de arrancar: close() lo alcanza aunque aún esté levantando
            thread(isDaemon = true, name = "tv-agent") { if (!a.start() && agent === a) agent = null }
            host
        } catch (e: Throwable) {
            _state.value = ConnState(Kind.ERROR, e.message ?: "Error de conexión")
            null
        }
    }

    fun agentReady() = agent?.ready == true

    /** Pulsaciones en orden. Con agente: ~ms por tecla; sin él: una sola llamada `input` con todas. */
    fun sendKeys(codes: List<Int>) {
        if (codes.isEmpty()) return
        val a = agent
        if (a != null && a.ready) {
            // TIMEOUT: el agente ya recibió la línea y probablemente la ejecutó; reenviar duplicaría teclas.
            if (a.send("k " + codes.joinToString(" ")) != SendResult.FAILED) return
        }
        shell("input keyevent " + codes.joinToString(" "))
    }

    fun sendLongKey(code: Int) {
        val a = agent
        if (a != null && a.ready && a.send("kl $code", 3000) != SendResult.FAILED) return
        shell("input keyevent --longpress $code")
    }

    fun connected() = dadb != null && _state.value.kind == Kind.ON

    fun shell(cmd: String): String {
        val d = dadb ?: throw IllegalStateException("Sin conexión con la TV")
        return d.shell(cmd).allOutput
    }

    fun pull(remote: String, dest: File) {
        val d = dadb ?: throw IllegalStateException("Sin conexión con la TV")
        d.pull(dest, remote)
    }

    @Synchronized
    fun close() {
        agent?.close(); agent = null
        try { dadb?.close() } catch (_: Throwable) {}
        dadb = null
        _state.value = ConnState()
    }

    companion object {
        /** Wake-on-LAN: a veces despierta TVs en standby profundo (depende del modelo). */
        private val MAC_RE = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")

        /** MAC bien formada y distinta de la de ceros (el valor por defecto, que significa "sin configurar"). */
        fun isUsableMac(mac: String) = MAC_RE.matches(mac.trim()) && mac.any { it !in "0:-" }

        fun wakeOnLan(mac: String) {
            require(isUsableMac(mac)) { "Configura una MAC válida en Ajustes" }
            val bytes = mac.trim().split(':', '-').map { it.toInt(16).toByte() }.toByteArray()
            val payload = ByteArray(6) { 0xFF.toByte() } + ByteArray(16 * 6) { bytes[it % 6] }
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.send(DatagramPacket(payload, payload.size, InetAddress.getByName("255.255.255.255"), 9))
            }
        }
    }
}

/**
 * Prepara texto para `input text`: los espacios van como `%s`. El resto de caracteres se protege con
 * [shQuote] (comillas simples), así que NO se escapa con barras (`input text` no las interpreta).
 */
fun escapeInputText(t: String): String = t.replace(" ", "%s")

fun shQuote(s: String) = "'" + s.replace("'", "'\\''") + "'"

/**
 * Agente residente en la TV (assets/agent.dex, fuente en agent/src/Agent.java).
 * Se lanza con app_process y recibe comandos por stdin; inyecta teclas sin arrancar `input` (~1.2 s por llamada).
 */
enum class SendResult { OK, TIMEOUT, FAILED }

class AgentSession(private val dadb: Dadb, private val ctx: Context) {
    @Volatile var ready = false
        private set
    private var stream: AdbShellStream? = null
    @Volatile private var closed = false
    private val replies = LinkedBlockingQueue<String>()

    fun start(): Boolean {
        try {
            if (closed) return false
            val f = File(ctx.cacheDir, "tclagent.dex")
            f.writeBytes(ctx.assets.open("agent.dex").use { it.readBytes() })
            dadb.push(f, REMOTE, 420, System.currentTimeMillis()) // 0644
            if (closed) return false
            val st = dadb.openShell("CLASSPATH=$REMOTE exec app_process /system/bin Agent")
            stream = st
            if (closed) { try { st.close() } catch (_: Throwable) {}; return false }
            thread(isDaemon = true, name = "tv-agent-reader") {
                val sb = StringBuilder()
                try {
                    while (true) {
                        when (val p = st.read()) {
                            is AdbShellPacket.StdOut -> {
                                sb.append(String(p.payload))
                                while (true) {
                                    val i = sb.indexOf("\n")
                                    if (i < 0) break
                                    replies.put(sb.substring(0, i).trim()); sb.delete(0, i + 1)
                                }
                            }
                            is AdbShellPacket.Exit -> break
                            else -> {}
                        }
                    }
                } catch (_: Throwable) {}
                ready = false
            }
            // La TV (1 GB) puede tardar en levantar la JVM del agente: reintenta el ping ~30 s antes de rendirse.
            repeat(8) {
                if (closed) return false
                if (send("ping", 3500) == SendResult.OK) { ready = true; return true }
            }
            return false
        } catch (_: Throwable) {
            return false
        }
    }

    private val seq = java.util.concurrent.atomic.AtomicInteger(0)

    /**
     * Envía `<id> <cmd>` y espera la respuesta con ese mismo id; descarta respuestas tardías de otros ids.
     * OK = confirmado, TIMEOUT = no hubo confirmación a tiempo (puede haberse ejecutado), FAILED = no se pudo escribir.
     */
    @Synchronized
    fun send(cmd: String, timeoutMs: Long = 2500): SendResult {
        val id = seq.incrementAndGet()
        try {
            stream!!.write("$id $cmd\n")
        } catch (_: Throwable) {
            ready = false
            return SendResult.FAILED
        }
        val end = System.currentTimeMillis() + timeoutMs
        while (true) {
            val left = end - System.currentTimeMillis()
            if (left <= 0) return SendResult.TIMEOUT
            val r = try { replies.poll(left, TimeUnit.MILLISECONDS) } catch (_: InterruptedException) { null } ?: return SendResult.TIMEOUT
            val parts = r.split(' ')
            if (parts.size >= 2 && parts[1] == id.toString()) {
                return if (parts[0] == "ok" || parts[0] == "pong") SendResult.OK else SendResult.FAILED
            }
        }
    }

    fun close() {
        closed = true
        ready = false
        try { stream?.write("quit\n") } catch (_: Throwable) {}
        try { stream?.close() } catch (_: Throwable) {}
    }

    companion object { const val REMOTE = "/data/local/tmp/tclagent.dex" }
}
