package com.tclpro.remote.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.TvViewModel
import kotlin.math.abs

private enum class PadMode(val label: String) { Keys("Flechas"), Touch("Touchpad"), Numpad("Números"), Text("Teclado"), Bar("Barra") }

@Composable
fun RemoteScreen(vm: TvViewModel) {
    var mode by rememberSaveable { mutableStateOf(PadMode.Keys) }
    val smart by vm.smart.collectAsStateWithLifecycle()
    // El sondeo de la TV corre solo mientras esta pantalla está visible.
    LifecycleResumeEffect(Unit) {
        vm.setProbing(true)
        onPauseOrDispose { vm.setProbing(false) }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey(
                icon = Icons.Rounded.PowerSettingsNew,
                modifier = Modifier.weight(1f),
                color = Color(0xFF3B1A22),
                contentColor = Danger,
                onLong = { vm.key(223) },
            ) { vm.key(26) }
            TvKey("Entrada", Modifier.weight(1.6f), icon = Icons.AutoMirrored.Rounded.Input, fontSize = 14) { vm.key(178) }
            TvKey(icon = Icons.AutoMirrored.Rounded.VolumeOff, modifier = Modifier.weight(1f)) { vm.key(164) }
            TvKey(icon = Icons.Rounded.Settings, modifier = Modifier.weight(1f)) { vm.key(176) }
        }
        Spacer(Modifier.height(12.dp))

        SmartSection(vm, smart)
        Spacer(Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PadMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { mode = m },
                    shape = SegmentedButtonDefaults.itemShape(i, PadMode.entries.size, baseShape = RoundedCornerShape(12.dp)),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = Accent.copy(alpha = 0.18f),
                        activeContentColor = Accent,
                        activeBorderColor = Accent.copy(alpha = 0.55f),
                        inactiveContainerColor = Surface1,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        inactiveBorderColor = BorderSubtle,
                    ),
                    label = {
                        Text(
                            text = m.label,
                            fontSize = 11.sp,
                            fontWeight = if (mode == m) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    },
                    icon = {},
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        when (mode) {
            PadMode.Keys -> CircularDPad(onKey = { vm.key(it) }, onOkLong = { vm.key(23, long = true) })
            PadMode.Touch -> TouchPad(vm)
            PadMode.Numpad -> NumPad(vm)
            PadMode.Text -> TextEntry(vm)
            PadMode.Bar -> BarMode(vm)
        }
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey("Atrás", Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.ArrowBack, fontSize = 14) { vm.key(4) }
            TvKey("Home", Modifier.weight(1f), icon = Icons.Rounded.Home, fontSize = 14, onLong = { vm.key(284) }) { vm.key(3) }
            TvKey("Menú", Modifier.weight(1f), icon = Icons.Rounded.Menu, fontSize = 14) { vm.key(82) }
        }
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Rocker("VOL", Icons.Rounded.Add, Icons.Rounded.Remove, onUp = { vm.key(24) }, onDown = { vm.key(25) })
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TvKey("Guía", Modifier.width(88.dp), size = 48.dp, fontSize = 14) { vm.key(172) }
                TvKey("Info", Modifier.width(88.dp), size = 48.dp, fontSize = 14) { vm.key(165) }
            }
            Rocker("CH", Icons.Rounded.KeyboardArrowUp, Icons.Rounded.KeyboardArrowDown, onUp = { vm.key(166) }, onDown = { vm.key(167) })
        }
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Icons.Rounded.SkipPrevious to 88, Icons.Rounded.FastRewind to 89, Icons.Rounded.PlayArrow to 126,
                Icons.Rounded.Pause to 127, Icons.Rounded.FastForward to 90, Icons.Rounded.SkipNext to 87,
            ).forEach { (ic, c) -> TvKey(icon = ic, modifier = Modifier.weight(1f), size = 48.dp) { vm.key(c) } }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0xFFB3363F to 183, 0xFF2E8B57 to 184, 0xFFC9A227 to 185, 0xFF3566C9 to 186).forEach { (c, k) ->
                TvKey(modifier = Modifier.weight(1f), size = 28.dp, color = Color(c)) { vm.key(k) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Rocker(title: String, upIcon: androidx.compose.ui.graphics.vector.ImageVector, downIcon: androidx.compose.ui.graphics.vector.ImageVector, onUp: () -> Unit, onDown: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(Surface1)
            .border(1.dp, BorderSubtle, shape)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TvKey(icon = upIcon, size = 56.dp, repeat = true, fontSize = 18, onClick = onUp)
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TvKey(icon = downIcon, size = 56.dp, repeat = true, fontSize = 18, onClick = onDown)
    }
}

/** Desliza para mover el foco (cada ~70px = una tecla), toca para OK, mantén para Atrás. */
@Composable
private fun TouchPad(vm: TvViewModel) {
    val step = 70f
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(248.dp)
            .clip(shape)
            .background(Surface1)
            .border(1.dp, BorderSubtle, shape)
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
        Text(
            text = "Deslizá para mover\nTocá = OK / mantené = Atrás",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NumPad(vm: TvViewModel) {
    val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { n -> TvKey("$n", Modifier.width(88.dp), size = 60.dp, fontSize = 20) { vm.key(7 + n) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey(icon = Icons.AutoMirrored.Rounded.Backspace, modifier = Modifier.width(88.dp), size = 60.dp, fontSize = 20) { vm.key(67) }
            TvKey("0", Modifier.width(88.dp), size = 60.dp, fontSize = 20) { vm.key(7) }
            TvKey(icon = Icons.AutoMirrored.Rounded.KeyboardReturn, modifier = Modifier.width(88.dp), size = 60.dp, fontSize = 20) { vm.key(66) }
        }
    }
}

@Composable
private fun TextEntry(vm: TvViewModel) {
    var text by rememberSaveable { mutableStateOf("") }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface1)
            .border(1.dp, BorderSubtle, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            label = { Text("Texto para la TV (solo ASCII)") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (text.isNotEmpty()) { vm.typeText(text); text = "" } }),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { if (text.isNotEmpty()) { vm.typeText(text); text = "" } },
                enabled = text.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Color(0xFF1B1030),
                    disabledContainerColor = Surface2,
                    disabledContentColor = TextDisabled,
                ),
                modifier = Modifier.weight(1f),
            ) { Text("Enviar") }
            OutlinedButton(
                onClick = { vm.typeText(text); vm.key(66); text = "" },
                enabled = text.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (text.isNotEmpty()) BorderSubtle else BorderSubtle.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    disabledContentColor = TextDisabled,
                ),
                modifier = Modifier.weight(1f),
            ) { Text("Enviar + Enter") }
            OutlinedButton(
                onClick = { vm.key(67) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderSubtle),
            ) { Icon(Icons.AutoMirrored.Rounded.Backspace, "Borrar") }
        }
        Text(
            text = "Útil para buscar en YouTube/Netflix. Primero abrí el campo de búsqueda en la TV.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BarMode(vm: TvViewModel) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface1)
            .border(1.dp, BorderSubtle, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Ajuste de barra",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Cuando la TV esté sobre una barra (brillo, contraste, etc.) arrastrá acá. Los menús de imagen de TCL no " +
                "exponen su valor, así que esta barra es relativa: mueve la de la TV paso a paso.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RelativeBar(vm, marks = 40)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey("-10", Modifier.weight(1f), size = 44.dp, fontSize = 14) { vm.keys(21, 10) }
            TvKey("-1", Modifier.weight(1f), size = 44.dp, fontSize = 14) { vm.key(21) }
            TvKey("+1", Modifier.weight(1f), size = 44.dp, fontSize = 14) { vm.key(22) }
            TvKey("+10", Modifier.weight(1f), size = 44.dp, fontSize = 14) { vm.keys(22, 10) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey("Confirmar", Modifier.weight(1f), size = 44.dp, fontSize = 14) { vm.key(23) }
            TvKey("Atrás", Modifier.weight(1f), size = 44.dp, fontSize = 14) { vm.key(4) }
        }
    }
}
