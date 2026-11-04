package com.tclpro.remote

import android.content.Context
import dadb.AdbKeyPair
import dadb.Dadb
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
    private var dadb: Dadb? = null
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
    private fun scanSubnet(port: Int): String? {
        val mine = java.net.NetworkInterface.getNetworkInterfaces().toList()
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
            val model = d.shell("getprop ro.product.model").output.trim()
            dadb = d
            _state.value = ConnState(Kind.ON, "$model · $host")
            host
        } catch (e: Throwable) {
            _state.value = ConnState(Kind.ERROR, e.message ?: "Error de conexión")
            null
        }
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
        try { dadb?.close() } catch (_: Throwable) {}
        dadb = null
        _state.value = ConnState()
    }

    companion object {
        /** Wake-on-LAN: a veces despierta TVs en standby profundo (depende del modelo). */
        fun wakeOnLan(mac: String) {
            val bytes = mac.split(':', '-').map { it.toInt(16).toByte() }.toByteArray()
            require(bytes.size == 6) { "MAC inválida" }
            val payload = ByteArray(6) { 0xFF.toByte() } + ByteArray(16 * 6) { bytes[it % 6] }
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.send(DatagramPacket(payload, payload.size, InetAddress.getByName("255.255.255.255"), 9))
            }
        }
    }
}

/** Escapa texto para `input text` (espacios → %s, metacaracteres con backslash). */
fun escapeInputText(t: String): String = buildString {
    t.forEach { c ->
        when {
            c == ' ' -> append("%s")
            c in "\\\"'()<>|;&*~`$#!?[]{}^" -> append('\\').append(c)
            else -> append(c)
        }
    }
}

fun shQuote(s: String) = "'" + s.replace("'", "'\\''") + "'"
