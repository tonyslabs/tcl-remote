package com.tclpro.remote.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0A080B)
val Surface1 = Color(0xFF16121A)
val Surface2 = Color(0xFF1F1A26)
val Accent = Color(0xFFB9A7FF)
val Danger = Color(0xFFFF7A8A)
val Ok = Color(0xFF7BE0A0)

private val Scheme = darkColorScheme(
    primary = Accent, onPrimary = Color(0xFF1B1030),
    background = Bg, onBackground = Color(0xFFEAE4F2),
    surface = Surface1, onSurface = Color(0xFFEAE4F2),
    surfaceVariant = Surface2, onSurfaceVariant = Color(0xFFB8B0C4),
    secondaryContainer = Color(0xFF332B45), onSecondaryContainer = Color(0xFFEAE4F2),
    error = Danger,
)

@Composable
fun TclTheme(content: @Composable () -> Unit) {
    // App pensada para uso en oscuro.
    MaterialTheme(colorScheme = Scheme, content = content)
}
