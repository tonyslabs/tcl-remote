package com.tclpro.remote.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Botón de control con texto y/o icono. Dispara al tocar; con `repeat` mantiene presionado y repite
 * (volumen, flechas). `onLong` se dispara con pulsación larga (si no hay repeat).
 */
@Composable
fun TvKey(
    label: String? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    size: Dp = 56.dp,
    color: Color = Surface2,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: Int = 16,
    repeat: Boolean = false,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fire by rememberUpdatedState(onClick)
    val fireLong by rememberUpdatedState(onLong)
    var pressed by remember { mutableStateOf(false) }

    val bgColor by animateColorAsState(
        targetValue = if (pressed) lerp(color, Accent, 0.26f) else color,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "tvKeyBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (pressed) Accent.copy(alpha = 0.65f) else BorderSubtle,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "tvKeyBorder",
    )
    val fgColor by animateColorAsState(
        targetValue = if (pressed) lerp(contentColor, Accent, 0.35f) else contentColor,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "tvKeyFg",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
        label = "tvKeyScale",
    )
    val shape = RoundedCornerShape(12.dp)
    val isNumericLabel = label != null && label.all { it.isDigit() || it == '+' || it == '-' }

    Box(
        modifier
            .heightIn(min = size)
            .defaultMinSize(minWidth = size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .pointerInput(repeat, onLong != null) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        try {
                            if (repeat) {
                                fire()
                                val job = scope.launch {
                                    delay(380)
                                    while (true) { fire(); delay(110) }
                                }
                                try { awaitRelease() } finally { job.cancel() }
                            } else awaitRelease()
                        } finally { pressed = false }
                    },
                    onTap = { if (!repeat) fire() },
                    onLongPress = if (onLong != null && !repeat) ({ haptic.performHapticFeedback(HapticFeedbackType.LongPress); fireLong?.invoke() }) else null,
                )
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, null, tint = fgColor, modifier = Modifier.size((fontSize + 4).dp))
            if (label != null) {
                Text(
                    text = label,
                    color = fgColor,
                    fontSize = fontSize.sp,
                    fontFamily = if (isNumericLabel) FontFamily.Monospace else FontFamily.SansSerif,
                    fontWeight = if (isNumericLabel) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

/** Color estable por paquete/nombre para avatares (no hay forma fiable de bajar los iconos reales por ADB). */
fun stableColor(key: String): Color {
    val h = (key.hashCode() and 0x7fffffff) % 360
    return Color.hsv(h.toFloat(), 0.35f, 0.62f)
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).clip(CircleShape).background(color))
