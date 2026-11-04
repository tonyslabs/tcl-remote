package com.tclpro.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/** Una acción atómica que se puede mandar a la TV. Un botón personalizado es una lista de estas. */
@Serializable
sealed interface TvAction

@Serializable @SerialName("key")
data class KeyAct(val code: Int, val long: Boolean = false, val repeat: Int = 1) : TvAction

@Serializable @SerialName("text")
data class TextAct(val text: String) : TvAction

@Serializable @SerialName("app")
data class AppAct(val pkg: String) : TvAction

@Serializable @SerialName("shell")
data class ShellAct(val cmd: String) : TvAction

@Serializable @SerialName("url")
data class UrlAct(val url: String) : TvAction

@Serializable @SerialName("delay")
data class DelayAct(val ms: Long) : TvAction

fun TvAction.describe(): String = when (this) {
    is KeyAct -> (if (long) "Tecla larga " else "Tecla ") + keyName(code) + if (repeat > 1) " ×$repeat" else ""
    is TextAct -> "Escribir “$text”"
    is AppAct -> "Abrir $pkg"
    is ShellAct -> "Shell: $cmd"
    is UrlAct -> "URL: $url"
    is DelayAct -> "Esperar ${ms} ms"
}

@Serializable
data class CustomButton(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val emoji: String = "⭐",
    val color: Long = 0xFF3A3150,
    val page: String = "General",
    val actions: List<TvAction> = emptyList(),
)

@Serializable
data class ConnSettings(
    val host: String = "",
    val hostAlt: String = "", // Tailscale: funciona fuera de casa
    val port: Int = 5555,
    val mac: String = "00:00:00:00:00:00",
)

@Serializable
data class AppConfig(
    val settings: ConnSettings = ConnSettings(),
    val buttons: List<CustomButton> = defaultButtons(),
)

fun defaultButtons() = listOf(
    CustomButton(label = "Netflix", emoji = "🎬", color = 0xFF5A1A22, actions = listOf(AppAct("com.netflix.ninja"))),
    CustomButton(label = "YouTube", emoji = "▶️", color = 0xFF4A1F1F, actions = listOf(AppAct("com.google.android.youtube.tv"))),
    CustomButton(label = "Pantalla off", emoji = "🌙", color = 0xFF2A2A44, actions = listOf(KeyAct(223))),
    CustomButton(
        label = "Home ×2 + OK", emoji = "🏠", color = 0xFF1F3A2E, page = "Macros",
        actions = listOf(KeyAct(3), DelayAct(600), KeyAct(3), DelayAct(400), KeyAct(23)),
    ),
)

data class TvApp(val pkg: String, val label: String, val leanback: Boolean)

enum class Kind { OFF, CONNECTING, ON, ERROR }
data class ConnState(val kind: Kind = Kind.OFF, val text: String = "Sin conexión")
