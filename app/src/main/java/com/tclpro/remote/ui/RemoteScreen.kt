package com.tclpro.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tclpro.remote.TvViewModel
import kotlin.math.abs

private enum class PadMode(val label: String) { Keys("Flechas"), Touch("Touchpad"), Numpad("Números"), Text("Teclado") }

@Composable
fun RemoteScreen(vm: TvViewModel) {
    var mode by rememberSaveable { mutableStateOf(PadMode.Keys) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Fila superior
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvKey("Power", Modifier.weight(1.3f), fontSize = 14, color = Color(0xFF4A1F28), textColor = Danger, onLong = { vm.key(223) }) { vm.key(26) }
            TvKey("Entrada", Modifier.weight(1.6f), fontSize = 14) { vm.key(178) }
            TvKey("🔇", Modifier.weight(1f)) { vm.key(164) }
            TvKey("⚙", Modifier.weight(1f)) { vm.key(176) }
        }
        Spacer(Modifier.height(14.dp))

        // Selector de modo
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PadMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = mode == m, onClick = { mode = m },
                    shape = SegmentedButtonDefaults.itemShape(i, PadMode.entries.size),
                    label = { Text(m.label, fontSize = 11.sp, maxLines = 1) },
                    icon = {},
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        when (mode) {
            PadMode.Keys -> DPad(vm)
            PadMode.Touch -> TouchPad(vm)
            PadMode.Numpad -> NumPad(vm)
            PadMode.Text -> TextEntry(vm)
        }
        Spacer(Modifier.height(14.dp))

        // Atrás / Home / Menú
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvKey("◀ Atrás", Modifier.weight(1f), fontSize = 14) { vm.key(4) }
            TvKey("⌂ Home", Modifier.weight(1f), fontSize = 14, onLong = { vm.key(284) }) { vm.key(3) }
            TvKey("☰ Menú", Modifier.weight(1f), fontSize = 14) { vm.key(82) }
        }
        Spacer(Modifier.height(14.dp))

        // Volumen y canal
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Rocker("VOL", "+", "−", onUp = { vm.key(24) }, onDown = { vm.key(25) })
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TvKey("Guía", fontSize = 13) { vm.key(172) }
                TvKey("Info", fontSize = 13) { vm.key(165) }
            }
            Rocker("CH", "▲", "▼", onUp = { vm.key(166) }, onDown = { vm.key(167) })
        }
        Spacer(Modifier.height(14.dp))

        // Multimedia
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("⏮" to 88, "⏪" to 89, "⏯" to 85, "⏩" to 90, "⏭" to 87).forEach { (l, c) ->
                TvKey(l, Modifier.weight(1f), size = 48.dp, onLong = null) { vm.key(c) }
            }
        }
        Spacer(Modifier.height(10.dp))
        // Colores
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0xFFB3363F to 183, 0xFF2E8B57 to 184, 0xFFC9A227 to 185, 0xFF3566C9 to 186).forEach { (c, k) ->
                TvKey("", Modifier.weight(1f), size = 30.dp, color = Color(c)) { vm.key(k) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Rocker(title: String, up: String, down: String, onUp: () -> Unit, onDown: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(22.dp)).background(Surface1).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TvKey(up, size = 56.dp, repeat = true, fontSize = 22, onClick = onUp)
        Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TvKey(down, size = 56.dp, repeat = true, fontSize = 22, onClick = onDown)
    }
}

@Composable
private fun DPad(vm: TvViewModel) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TvKey("▲", size = 76.dp, repeat = true, fontSize = 26, modifier = Modifier.width(110.dp)) { vm.key(19) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TvKey("◀", size = 76.dp, repeat = true, fontSize = 26, modifier = Modifier.width(88.dp)) { vm.key(21) }
            TvKey("OK", size = 76.dp, color = Accent, textColor = Color(0xFF1B1030), fontSize = 20, modifier = Modifier.width(110.dp), onLong = { vm.key(23, long = true) }) { vm.key(23) }
            TvKey("▶", size = 76.dp, repeat = true, fontSize = 26, modifier = Modifier.width(88.dp)) { vm.key(22) }
        }
        TvKey("▼", size = 76.dp, repeat = true, fontSize = 26, modifier = Modifier.width(110.dp)) { vm.key(20) }
    }
}

/** Desliza para mover el foco (cada ~70px = una tecla), toca para OK, dos dedos no hace falta. */
@Composable
private fun TouchPad(vm: TvViewModel) {
    val step = 70f
    Box(
        Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(24.dp)).background(Surface1)
            .pointerInput(Unit) { detectTapGestures(onTap = { vm.key(23) }, onLongPress = { vm.key(4) }) }
            .pointerInput(Unit) {
                var ax = 0f; var ay = 0f
                detectDragGestures(
                    onDragStart = { ax = 0f; ay = 0f },
                    onDrag = { change, d ->
                        change.consume()
                        ax += d.x; ay += d.y
                        while (abs(ax) >= step || abs(ay) >= step) {
                            if (abs(ax) >= abs(ay)) {
                                if (ax > 0) { vm.key(22); ax -= step } else { vm.key(21); ax += step }
                                ay = 0f
                            } else {
                                if (ay > 0) { vm.key(20); ay -= step } else { vm.key(19); ay += step }
                                ax = 0f
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("Deslizá para mover\nTocá = OK · mantené = Atrás", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
    }
}

@Composable
private fun NumPad(vm: TvViewModel) {
    val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { n -> TvKey("$n", Modifier.width(88.dp), size = 60.dp, fontSize = 22) { vm.key(7 + n) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey("⌫", Modifier.width(88.dp), size = 60.dp, fontSize = 22) { vm.key(67) }
            TvKey("0", Modifier.width(88.dp), size = 60.dp, fontSize = 22) { vm.key(7) }
            TvKey("↵", Modifier.width(88.dp), size = 60.dp, fontSize = 22) { vm.key(66) }
        }
    }
}

@Composable
private fun TextEntry(vm: TvViewModel) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Texto para la TV (solo ASCII)") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (text.isNotEmpty()) { vm.typeText(text); text = "" } }),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { if (text.isNotEmpty()) { vm.typeText(text); text = "" } }, modifier = Modifier.weight(1f)) { Text("Enviar") }
            OutlinedButton(onClick = { vm.typeText(text); vm.key(66); text = "" }, modifier = Modifier.weight(1f)) { Text("Enviar + Enter") }
            OutlinedButton(onClick = { vm.key(67) }) { Text("⌫") }
        }
        Text("Útil para buscar en YouTube/Netflix. Primero abrí el campo de búsqueda en la TV.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
