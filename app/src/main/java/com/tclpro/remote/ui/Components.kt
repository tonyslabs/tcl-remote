package com.tclpro.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Botón de control: dispara al tocar; si `repeat`, mantiene presionado repite (volumen, flechas).
 * `onLong` se dispara con pulsación larga (si no hay repeat).
 */
@Composable
fun TvKey(
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    color: Color = Surface2,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: Int = 18,
    repeat: Boolean = false,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fire by rememberUpdatedState(onClick)
    val fireLong by rememberUpdatedState(onLong)
    Box(
        modifier
            .heightIn(min = size)
            .defaultMinSize(minWidth = size)
            .clip(RoundedCornerShape(16.dp))
            .background(color)
            .pointerInput(repeat, onLong != null) {
                detectTapGestures(
                    onPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (repeat) {
                            fire()
                            val job = scope.launch {
                                delay(380)
                                while (true) { fire(); delay(110) }
                            }
                            try { awaitRelease() } finally { job.cancel() }
                        }
                    },
                    onTap = { if (!repeat) fire() },
                    onLongPress = if (onLong != null && !repeat) ({ haptic.performHapticFeedback(HapticFeedbackType.LongPress); fireLong?.invoke() }) else null,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = textColor, fontSize = fontSize.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text.uppercase(), fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
    )
}
