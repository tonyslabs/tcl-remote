package com.tclpro.remote

/** Catálogo de KEYCODE_* de Android útiles en una Android TV / TCL. */
val KEY_CATALOG: List<Pair<String, Int>> = listOf(
    "Power (standby)" to 26, "TV Power" to 177, "Sleep" to 223, "Wakeup" to 224,
    "Home" to 3, "Atrás" to 4, "Menú" to 82, "Ajustes TV" to 176, "Todas las apps" to 284,
    "Arriba" to 19, "Abajo" to 20, "Izquierda" to 21, "Derecha" to 22, "OK" to 23,
    "Vol +" to 24, "Vol −" to 25, "Mute" to 164,
    "Canal +" to 166, "Canal −" to 167, "Guía" to 172, "Info" to 165, "Subtítulos" to 175,
    "Entrada (TV Input)" to 178, "TV" to 170, "Zoom" to 168, "Audio" to 222,
    "HDMI 1" to 243, "HDMI 2" to 244, "HDMI 3" to 245, "HDMI 4" to 246,
    "Play/Pausa" to 85, "Play" to 126, "Pausa" to 127, "Stop" to 86,
    "Siguiente" to 87, "Anterior" to 88, "Avance" to 90, "Retroceso" to 89, "Grabar" to 130,
    "Rojo" to 183, "Verde" to 184, "Amarillo" to 185, "Azul" to 186,
    "Asistente" to 219, "Buscar" to 84, "Notificaciones" to 83,
    "Enter" to 66, "Borrar" to 67, "Pág ↑" to 92, "Pág ↓" to 93, "Tab" to 61,
    "0" to 7, "1" to 8, "2" to 9, "3" to 10, "4" to 11, "5" to 12, "6" to 13, "7" to 14, "8" to 15, "9" to 16,
)

fun keyName(code: Int): String = KEY_CATALOG.firstOrNull { it.second == code }?.first ?: "keycode $code"

/** Apps de streaming conocidas (paquete → nombre) para mostrar bonito y como atajos. */
val KNOWN_APPS = mapOf(
    "com.netflix.ninja" to "Netflix",
    "com.google.android.youtube.tv" to "YouTube",
    "com.amazon.amazonvideo.livingroom" to "Prime Video",
    "com.disney.disneyplus" to "Disney+",
    "com.wbd.stream" to "Max",
    "tv.pluto.android" to "Pluto TV",
    "com.spotify.tv.android" to "Spotify",
    "com.android.tv.settings" to "Ajustes",
    "com.android.vending" to "Play Store",
    "com.tcl.tv" to "TV en vivo",
    "com.tailscale.ipn" to "Tailscale",
    "com.gathin.tvhome" to "Launcher",
    "com.google.android.apps.tv.launcherx" to "Google TV",
)

fun prettyApp(pkg: String): String =
    KNOWN_APPS[pkg] ?: pkg.split('.').last().replaceFirstChar { it.uppercase() }
