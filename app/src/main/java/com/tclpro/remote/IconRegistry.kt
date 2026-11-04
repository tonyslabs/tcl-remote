package com.tclpro.remote

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

/** Iconos disponibles para botones personalizados (id estable guardado en config.json). */
data class IconDef(val id: String, val label: String, val category: String, val vector: ImageVector)

object IconRegistry {
    val all: List<IconDef> = listOf(
        IconDef("play", "Reproducir", "Medios", Icons.Rounded.PlayArrow),
        IconDef("pause", "Pausa", "Medios", Icons.Rounded.Pause),
        IconDef("stop", "Stop", "Medios", Icons.Rounded.Stop),
        IconDef("next", "Siguiente", "Medios", Icons.Rounded.SkipNext),
        IconDef("prev", "Anterior", "Medios", Icons.Rounded.SkipPrevious),
        IconDef("ff", "Avance", "Medios", Icons.Rounded.FastForward),
        IconDef("rw", "Retroceso", "Medios", Icons.Rounded.FastRewind),
        IconDef("movie", "Película", "Medios", Icons.Rounded.Movie),
        IconDef("theaters", "Cine", "Medios", Icons.Rounded.Theaters),
        IconDef("music", "Música", "Medios", Icons.Rounded.MusicNote),
        IconDef("live", "TV en vivo", "Medios", Icons.Rounded.LiveTv),
        IconDef("subtitles", "Subtítulos", "Medios", Icons.Rounded.Subtitles),
        IconDef("volume_up", "Volumen +", "Sonido", Icons.AutoMirrored.Rounded.VolumeUp),
        IconDef("volume_down", "Volumen −", "Sonido", Icons.AutoMirrored.Rounded.VolumeDown),
        IconDef("volume_off", "Silencio", "Sonido", Icons.AutoMirrored.Rounded.VolumeOff),
        IconDef("speaker", "Altavoz", "Sonido", Icons.Rounded.Speaker),
        IconDef("equalizer", "Ecualizador", "Sonido", Icons.Rounded.Equalizer),
        IconDef("bluetooth", "Bluetooth", "Sonido", Icons.Rounded.Bluetooth),
        IconDef("power", "Encender/apagar", "Sistema", Icons.Rounded.PowerSettingsNew),
        IconDef("sleep", "Dormir", "Sistema", Icons.Rounded.Bedtime),
        IconDef("timer", "Temporizador", "Sistema", Icons.Rounded.Timer),
        IconDef("settings", "Ajustes", "Sistema", Icons.Rounded.Settings),
        IconDef("wifi", "Wi-Fi", "Sistema", Icons.Rounded.Wifi),
        IconDef("refresh", "Reiniciar", "Sistema", Icons.Rounded.Refresh),
        IconDef("info", "Info", "Sistema", Icons.Rounded.Info),
        IconDef("terminal", "Shell", "Sistema", Icons.Rounded.Terminal),
        IconDef("home", "Inicio", "Navegación", Icons.Rounded.Home),
        IconDef("back", "Atrás", "Navegación", Icons.AutoMirrored.Rounded.ArrowBack),
        IconDef("menu", "Menú", "Navegación", Icons.Rounded.Menu),
        IconDef("apps", "Apps", "Navegación", Icons.Rounded.Apps),
        IconDef("search", "Buscar", "Navegación", Icons.Rounded.Search),
        IconDef("input", "Entrada", "Navegación", Icons.AutoMirrored.Rounded.Input),
        IconDef("keyboard", "Teclado", "Navegación", Icons.Rounded.Keyboard),
        IconDef("tv", "TV", "Otros", Icons.Rounded.Tv),
        IconDef("cast", "Transmitir", "Otros", Icons.Rounded.Cast),
        IconDef("games", "Juegos", "Otros", Icons.Rounded.SportsEsports),
        IconDef("light", "Luz", "Otros", Icons.Rounded.LightMode),
        IconDef("dark", "Modo oscuro", "Otros", Icons.Rounded.DarkMode),
        IconDef("bulb", "Bombillo", "Otros", Icons.Rounded.Lightbulb),
        IconDef("bolt", "Rayo", "Otros", Icons.Rounded.Bolt),
        IconDef("fire", "Fuego", "Otros", Icons.Rounded.Whatshot),
        IconDef("star", "Estrella", "Otros", Icons.Rounded.Star),
        IconDef("heart", "Favorito", "Otros", Icons.Rounded.Favorite),
        IconDef("camera", "Captura", "Otros", Icons.Rounded.PhotoCamera),
    )

    private val byId = all.associateBy { it.id }
    val fallback = byId.getValue("star")

    fun get(id: String): IconDef = byId[id] ?: fallback

    /** Emoji de la v1 → id de icono (migración de config.json). */
    private val legacy = mapOf(
        "⭐" to "star", "🎬" to "movie", "▶️" to "play", "▶" to "play", "🎵" to "music", "🏠" to "home",
        "🌙" to "sleep", "🔊" to "volume_up", "🔇" to "volume_off", "📺" to "tv", "🎮" to "games",
        "⚡" to "bolt", "🔥" to "fire", "💡" to "bulb", "📡" to "cast", "🍿" to "theaters", "⏯" to "play", "⏯️" to "play",
    )

    fun migrate(emoji: String): String = legacy[emoji.trim()] ?: "star"
}
