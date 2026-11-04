package com.tclpro.remote.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowLeft
import androidx.compose.material.icons.automirrored.rounded.ArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

private enum class Zone { Up, Down, Left, Right, Ok }

/**
 * D-pad circular con cuatro sectores táctiles y botón central. Una sola superficie de gestos:
 * mantener un sector repite la tecla; mantener OK manda pulsación larga.
 */
@Composable
fun CircularDPad(onKey: (Int) -> Unit, onOkLong: () -> Unit, modifier: Modifier = Modifier, diameter: Dp = 270.dp) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fire by rememberUpdatedState(onKey)
    val fireLong by rememberUpdatedState(onOkLong)
    var active by remember { mutableStateOf<Zone?>(null) }

    val upAlpha by animateFloatAsState(if (active == Zone.Up) 0.24f else 0f, tween(110, easing = FastOutSlowInEasing), label = "upAlpha")
    val downAlpha by animateFloatAsState(if (active == Zone.Down) 0.24f else 0f, tween(110, easing = FastOutSlowInEasing), label = "downAlpha")
    val leftAlpha by animateFloatAsState(if (active == Zone.Left) 0.24f else 0f, tween(110, easing = FastOutSlowInEasing), label = "leftAlpha")
    val rightAlpha by animateFloatAsState(if (active == Zone.Right) 0.24f else 0f, tween(110, easing = FastOutSlowInEasing), label = "rightAlpha")

    val upTint by animateColorAsState(if (active == Zone.Up) Accent else MutedIcon, tween(110), label = "upTint")
    val downTint by animateColorAsState(if (active == Zone.Down) Accent else MutedIcon, tween(110), label = "downTint")
    val leftTint by animateColorAsState(if (active == Zone.Left) Accent else MutedIcon, tween(110), label = "leftTint")
    val rightTint by animateColorAsState(if (active == Zone.Right) Accent else MutedIcon, tween(110), label = "rightTint")

    val okBg by animateColorAsState(
        targetValue = if (active == Zone.Ok) Color(0xFFD2C6FF) else Accent,
        animationSpec = tween(110, easing = FastOutSlowInEasing),
        label = "okBg",
    )
    val okScale by animateFloatAsState(
        targetValue = if (active == Zone.Ok) 0.94f else 1f,
        animationSpec = tween(100, easing = FastOutSlowInEasing),
        label = "okScale",
    )
    val outerBorder by animateColorAsState(
        targetValue = if (active != null && active != Zone.Ok) Accent.copy(alpha = 0.45f) else BorderSubtle,
        animationSpec = tween(140),
        label = "outerBorder",
    )

    fun zoneOf(p: Offset, side: Float): Zone {
        val c = side / 2f
        val dx = p.x - c; val dy = p.y - c
        if (hypot(dx, dy) < side * 0.19f) return Zone.Ok
        return if (abs(dx) > abs(dy)) (if (dx > 0) Zone.Right else Zone.Left) else (if (dy > 0) Zone.Down else Zone.Up)
    }
    fun code(z: Zone) = when (z) { Zone.Up -> 19; Zone.Down -> 20; Zone.Left -> 21; Zone.Right -> 22; Zone.Ok -> 23 }

    Box(
        modifier.size(diameter).pointerInput(Unit) {
            detectTapGestures(
                onPress = { p ->
                    val z = zoneOf(p, size.width.toFloat())
                    active = z
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    try {
                        if (z == Zone.Ok) {
                            val long = scope.launch { delay(550); haptic.performHapticFeedback(HapticFeedbackType.LongPress); fireLong() }
                            val released = tryAwaitRelease()
                            if (long.isActive) { long.cancel(); if (released) fire(code(z)) }
                        } else {
                            fire(code(z))
                            val job = scope.launch { delay(380); while (true) { fire(code(z)); delay(110) } }
                            try { tryAwaitRelease() } finally { job.cancel() }
                        }
                    } finally { active = null }
                },
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(diameter)) {
            val r = this.size.minDimension / 2f
            drawCircle(Surface1, radius = r)
            val arcSize = Size(this.size.width, this.size.height)
            if (rightAlpha > 0f) drawArc(Accent.copy(alpha = rightAlpha), -45f, 90f, true, Offset.Zero, arcSize)
            if (downAlpha > 0f) drawArc(Accent.copy(alpha = downAlpha), 45f, 90f, true, Offset.Zero, arcSize)
            if (leftAlpha > 0f) drawArc(Accent.copy(alpha = leftAlpha), 135f, 90f, true, Offset.Zero, arcSize)
            if (upAlpha > 0f) drawArc(Accent.copy(alpha = upAlpha), 225f, 90f, true, Offset.Zero, arcSize)

            // Separadores diagonales sutiles
            for (a in listOf(45f, 135f)) rotate(a, pivot = center) {
                drawLine(BorderSubtle, Offset(center.x - r, center.y), Offset(center.x + r, center.y), 1.dp.toPx())
            }
            drawCircle(outerBorder, radius = r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
            // Anillo interior que enmarca el botón OK
            drawCircle(Surface2, radius = r * 0.40f)
            drawCircle(BorderSubtle, radius = r * 0.40f, style = Stroke(1.dp.toPx()))
            drawCircle(okBg, radius = r * 0.35f * okScale)
        }
        val off = diameter * 0.36f
        Icon(Icons.Rounded.ArrowDropUp, null, tint = upTint, modifier = Modifier.size(36.dp).align(Alignment.Center).offsetY(-off))
        Icon(Icons.Rounded.ArrowDropDown, null, tint = downTint, modifier = Modifier.size(36.dp).align(Alignment.Center).offsetY(off))
        Icon(Icons.AutoMirrored.Rounded.ArrowLeft, null, tint = leftTint, modifier = Modifier.size(36.dp).align(Alignment.Center).offsetX(-off))
        Icon(Icons.AutoMirrored.Rounded.ArrowRight, null, tint = rightTint, modifier = Modifier.size(36.dp).align(Alignment.Center).offsetX(off))
        Text(
            text = "OK",
            color = Color(0xFF1B1030),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.graphicsLayer {
                scaleX = okScale
                scaleY = okScale
            },
        )
    }
}

private val MutedIcon = Color(0xFFB8B0C4)
private fun Modifier.offsetX(d: Dp) = this.then(Modifier.offset(x = d))
private fun Modifier.offsetY(d: Dp) = this.then(Modifier.offset(y = d))
