package com.tclpro.remote

/* Parsers puros (sin Android) de la salida de comandos de la TV. Testeables en JVM. */

data class VolumeInfo(val level: Int, val max: Int, val muted: Boolean) {
    val percent get() = if (max <= 0) 0f else (level * 100f / max).coerceIn(0f, 100f)
}

/** Parsea el bloque `- STREAM_MUSIC:` de `dumpsys audio` (nivel del dispositivo activo, máximo y mute). */
fun parseVolume(block: String): VolumeInfo? {
    val max = Regex("Max:\\s*(\\d+)").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: return null
    val level = Regex("streamVolume:\\s*(\\d+)").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: return null
    val muted = Regex("Muted:\\s*(true|false)").find(block)?.groupValues?.get(1) == "true"
    return VolumeInfo(level, max, muted)
}

data class MediaInfo(
    val pkg: String,
    val active: Boolean,
    val state: Int,
    val positionMs: Long,
    val speed: Float,
    val updatedMs: Long,
    val title: String?,
) {
    val playing get() = state == 3
    /** Posición extrapolada a `nowMs` (elapsedRealtime de la TV). */
    fun positionAt(nowMs: Long): Long =
        if (playing) positionMs + ((nowMs - updatedMs).coerceAtLeast(0) * speed).toLong() else positionMs
}

/** Sesiones de `dumpsys media_session` (bloques con `package=` y `state=PlaybackState`; `metadata:` puede venir antes o después). */
fun parseMediaSessions(dump: String): List<MediaInfo> {
    val out = mutableListOf<MediaInfo>()
    var pkg: String? = null
    var active = false
    var title: String? = null
    var stateLine: String? = null

    fun flush() {
        val p = pkg ?: return
        val l = stateLine ?: return
        // Los campos van tras `{` o `, `: así "buffered position=" no se confunde con "position=".
        fun num(k: String) = Regex("[{,]\\s*$k=(-?[\\d.]+)").find(l)?.groupValues?.get(1)
        val st = num("state")?.toIntOrNull() ?: return
        out += MediaInfo(
            p, active, st, num("position")?.toLongOrNull() ?: 0L,
            num("speed")?.toFloatOrNull() ?: 0f, num("updated")?.toLongOrNull() ?: 0L, title,
        )
    }

    for (raw in dump.lines()) {
        val l = raw.trim()
        when {
            l.startsWith("package=") -> { flush(); pkg = l.removePrefix("package=").trim(); active = false; title = null; stateLine = null }
            l.startsWith("active=") -> active = l.removePrefix("active=").trim() == "true"
            l.startsWith("metadata:") ->
                title = Regex("description=(.*)$").find(l)?.groupValues?.get(1)?.substringBefore(", ")?.takeIf { it.isNotBlank() && it != "null" }
            l.startsWith("state=PlaybackState") -> stateLine = l
        }
    }
    flush()
    return out
}

/** Sesión de reproducción que vale la pena mostrar (reproduciendo / pausada / buffering, no Bluetooth). */
fun pickMedia(list: List<MediaInfo>): MediaInfo? =
    list.firstOrNull { it.pkg != "com.android.bluetooth" && it.state in setOf(2, 3, 6) }

/** Paquete de `mCurrentFocus=Window{... u0 pkg/activity}`. */
fun parseFocusPkg(line: String): String? =
    Regex("\\s([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+\\}?").find(line)?.groupValues?.get(1)

/** Paquetes de la salida de `cmd package query-activities --brief` (líneas `pkg/Actividad`). */
fun parseComponents(out: String): Set<String> {
    val rx = Regex("^([A-Za-z0-9_.]+)/\\S+$")
    return out.lines().mapNotNull { rx.matchEntire(it.trim())?.groupValues?.get(1) }.toSet()
}

data class SliderNode(val cls: String, val label: String, val valueText: String?)

/**
 * Busca en un `uiautomator dump` si el nodo enfocado (o su subárbol) es una barra (SeekBar/Slider/ProgressBar).
 * `label` es el primer texto del nodo/hermanos cercanos; `valueText` el primer texto numérico ("45", "30%").
 */
fun parseFocusedSlider(xml: String): SliderNode? {
    val nodes = Regex("<node [^>]*>").findAll(xml).map { it.value }.toList()
    val idx = nodes.indexOfFirst { it.contains("focused=\"true\"") }
    if (idx < 0) return null
    fun attr(n: String, a: String) = Regex("$a=\"([^\"]*)\"").find(n)?.groupValues?.get(1).orEmpty()
    // El enfocado y los siguientes nodos hasta que acabe su subárbol (aprox.: ventana de 8 nodos).
    val window = nodes.subList(idx, minOf(nodes.size, idx + 8))
    val bar = window.firstOrNull { attr(it, "class").let { c -> c.contains("SeekBar") || c.contains("Slider") || c.contains("ProgressBar") } }
        ?: return null
    val texts = window.mapNotNull { attr(it, "text").ifBlank { attr(it, "content-desc") }.takeIf { t -> t.isNotBlank() } }
    val value = texts.firstOrNull { Regex("^-?\\d+(\\.\\d+)?\\s*%?$").matches(it.trim()) }
    val label = texts.firstOrNull { it != value }.orEmpty()
    return SliderNode(attr(bar, "class"), label, value)
}

private val PKG_RX = Regex("^[A-Za-z0-9_.]+$")

/** Nombre de paquete seguro para interpolar en comandos shell (sin metacaracteres). */
fun isSafePkg(s: String): Boolean = s.isNotEmpty() && s.length <= 255 && PKG_RX.matches(s)
