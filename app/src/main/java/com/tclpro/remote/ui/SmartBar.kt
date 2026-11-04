package com.tclpro.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tclpro.remote.*
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tarjetas que aparecen solas según lo que la TV esté haciendo:
 *  - volumen real (barra con valor absoluto, lazo cerrado),
 *  - reproducción activa (posición en vivo + salto arrastrando),
 *  - barra enfocada en Ajustes de Android TV (se detecta y se mueve con la barra del teléfono).
 */
@Composable
fun SmartSection(vm: TvViewModel, s: SmartState) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        s.volume?.let { VolumeCard(vm, it) }
        s.media?.let { MediaCard(vm, it, s.nowMs) }
        s.slider?.let { FocusedSliderCard(vm, it) }
    }
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface1)
            .border(1.dp, Color(0xFF2A2433), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun VolumeCard(vm: TvViewModel, v: VolumeInfo) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: v.percent
    CardBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (v.muted || v.level == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Volumen",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${shown.roundToInt()}%",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Accent,
            )
        }
        Slider(
            value = shown,
            onValueChange = { drag = it },
            onValueChangeFinished = { drag?.let { vm.setVolumePercent(it.roundToInt()) }; drag = null },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = Surface2,
            ),
        )
    }
}

private fun fmt(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
private fun MediaCard(vm: TvViewModel, m: MediaInfo, nowMs: Long) {
    // Posición en vivo: se extrapola entre sondeos con la hora de la TV.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(m, nowMs) {
        val base = System.currentTimeMillis()
        while (true) { tick = System.currentTimeMillis() - base; kotlinx.coroutines.delay(500) }
    }
    val pos = m.positionAt(nowMs + tick)
    var jump by remember { mutableStateOf<Float?>(null) } // segundos relativos, paso 10
    CardBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = m.title ?: prettyApp(m.pkg),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = prettyApp(m.pkg) + if (m.playing) " - Reproduciendo" else " - En pausa",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = fmt(pos),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Accent,
            )
        }
        val j = jump
        Slider(
            value = j ?: 0f,
            onValueChange = { jump = (it / 10f).roundToInt() * 10f },
            onValueChangeFinished = { j?.let { s -> if (abs(s) >= 10f) vm.seekBy((s * 1000).toLong()) }; jump = null },
            valueRange = -300f..300f,
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = Surface2,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isJumping = j != null && abs(j) >= 10f
            Text(
                text = if (!isJumping) "Arrastrá para saltar (+-5 min)" else (if (j!! > 0) "Saltar +" else "Saltar -") + fmt((abs(j) * 1000).toLong()),
                fontFamily = if (isJumping) FontFamily.Monospace else FontFamily.SansSerif,
                style = MaterialTheme.typography.bodySmall,
                color = if (isJumping) Accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TvKey(icon = Icons.Rounded.FastRewind, size = 40.dp, fontSize = 14, onClick = { vm.seekBy(-30_000) })
            TvKey(icon = if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, size = 40.dp, fontSize = 14, onClick = { vm.key(85) })
            TvKey(icon = Icons.Rounded.FastForward, size = 40.dp, fontSize = 14, onClick = { vm.seekBy(30_000) })
        }
    }
}

@Composable
private fun FocusedSliderCard(vm: TvViewModel, s: SliderNode) {
    CardBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Barra enfocada" + if (s.label.isNotBlank()) ": ${s.label}" else "",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            s.valueText?.let {
                Text(
                    text = it,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Accent,
                )
            }
        }
        RelativeBar(vm)
    }
}

/**
 * Barra "joystick" para mover cualquier barra de la TV: mientras la arrastrás manda izquierda/derecha
 * (una pulsación por marca) y al soltar vuelve al centro. No conoce el valor absoluto.
 */
@Composable
fun RelativeBar(vm: TvViewModel, modifier: Modifier = Modifier, marks: Int = 30) {
    var v by remember { mutableFloatStateOf(0.5f) }
    var last by remember { mutableFloatStateOf(0.5f) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Slider(
            value = v,
            onValueChange = {
                v = it
                val n = ((it - last) * marks).toInt()
                if (n != 0) {
                    vm.keys(if (n > 0) 22 else 21, abs(n))
                    last += n.toFloat() / marks
                }
            },
            onValueChangeFinished = { v = 0.5f; last = 0.5f },
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Surface2,
                inactiveTrackColor = Surface2,
            ),
        )
        Text(
            text = "Arrastrá: cada marca es un paso. Al soltar vuelve al centro.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
