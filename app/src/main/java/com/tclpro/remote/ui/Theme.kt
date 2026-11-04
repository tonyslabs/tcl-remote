package com.tclpro.remote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF0A080B)
val Surface1 = Color(0xFF16121A)
val Surface2 = Color(0xFF1F1A26)
val Accent = Color(0xFFB9A7FF)
val Danger = Color(0xFFFF7A8A)
val Ok = Color(0xFF7BE0A0)
val BorderSubtle = Color(0xFF2A2433)
val TextPrimary = Color(0xFFEAE4F2)
val TextSecondary = Color(0xFFB8B0C4)
val TextDisabled = Color(0xFF6B6475)

private val Scheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF1B1030),
    primaryContainer = Color(0xFF2D2346),
    onPrimaryContainer = Color(0xFFE5DEFF),
    secondary = Color(0xFFC9BEFF),
    onSecondary = Color(0xFF231B38),
    secondaryContainer = Color(0xFF2A233B),
    onSecondaryContainer = TextPrimary,
    tertiary = Ok,
    onTertiary = Color(0xFF0B2917),
    tertiaryContainer = Color(0xFF163824),
    onTertiaryContainer = Color(0xFFB8F5CE),
    background = Bg,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    surfaceTint = Accent,
    inverseSurface = TextPrimary,
    inverseOnSurface = Bg,
    inversePrimary = Color(0xFF554194),
    error = Danger,
    onError = Color(0xFF3B0912),
    errorContainer = Color(0xFF3B1A22),
    onErrorContainer = Color(0xFFFFD9DD),
    outline = BorderSubtle,
    outlineVariant = Color(0xFF221D2A),
    scrim = Color(0xCC000000),
    surfaceBright = Color(0xFF282231),
    surfaceDim = Bg,
    surfaceContainerLowest = Color(0xFF070508),
    surfaceContainerLow = Color(0xFF120E16),
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Color(0xFF282231),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp,
    ),
)

@Composable
fun TclTheme(content: @Composable () -> Unit) {
    // App pensada para uso en oscuro.
    MaterialTheme(
        colorScheme = Scheme,
        typography = AppTypography,
        content = content,
    )
}
