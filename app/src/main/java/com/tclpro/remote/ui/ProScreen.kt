package com.tclpro.remote.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.TvViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProScreen(vm: TvViewModel) {
    val shot by vm.screenshot.collectAsStateWithLifecycle()
    val info by vm.info.collectAsStateWithLifecycle()
    val console by vm.console.collectAsStateWithLifecycle()
    var cmd by rememberSaveable { mutableStateOf("") }
    var confirmReboot by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        SectionTitle("Entradas")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Selector") { vm.key(178) }
            Chip("HDMI 1") { vm.key(243) }
            Chip("HDMI 2") { vm.key(244) }
            Chip("HDMI 3") { vm.key(245) }
            Chip("HDMI 4") { vm.key(246) }
            Chip("TV en vivo") { vm.key(170) }
        }

        SectionTitle("Ajustes del sistema")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Ajustes") { vm.settingsPanel("android.settings.SETTINGS") }
            Chip("Wi-Fi") { vm.settingsPanel("android.settings.WIFI_SETTINGS") }
            Chip("Bluetooth") { vm.settingsPanel("android.settings.BLUETOOTH_SETTINGS") }
            Chip("Pantalla") { vm.settingsPanel("android.settings.DISPLAY_SETTINGS") }
            Chip("Sonido") { vm.settingsPanel("android.settings.SOUND_SETTINGS") }
            Chip("Apps") { vm.settingsPanel("android.settings.APPLICATION_SETTINGS") }
            Chip("Almacenamiento") { vm.settingsPanel("android.settings.INTERNAL_STORAGE_SETTINGS") }
            Chip("Accesibilidad") { vm.settingsPanel("android.settings.ACCESSIBILITY_SETTINGS") }
            Chip("Fecha y hora") { vm.settingsPanel("android.settings.DATE_SETTINGS") }
            Chip("Idioma") { vm.settingsPanel("android.settings.LOCALE_SETTINGS") }
            Chip("Desarrollador") { vm.settingsPanel("android.settings.APPLICATION_DEVELOPMENT_SETTINGS") }
        }

        SectionTitle("Herramientas")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Captura") { vm.takeScreenshot() }
            Chip("Info del TV") { vm.loadInfo() }
            Chip("Cerrar app actual") { vm.killForeground() }
            Chip("Liberar RAM") { vm.shellQuick("am kill-all") }
            Chip("Pantalla off") { vm.key(223) }
            Chip("Reiniciar TV") { confirmReboot = true }
        }

        SectionTitle("Temporizador de sueño")
        val sleepEnd by vm.sleepEndsAt.collectAsStateWithLifecycle()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60, 90).forEach { m -> Chip("$m min") { vm.startSleepTimer(m) } }
            if (sleepEnd != null) Chip("Cancelar") { vm.cancelSleepTimer() }
        }
        sleepEnd?.let {
            val left = ((it - System.currentTimeMillis()) / 60_000).coerceAtLeast(0)
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "La TV apaga la pantalla en",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "$left min",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Accent,
                )
                Text(
                    text = "(corre en la TV, aunque cierres la app)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionTitle("Rendimiento")
        val agent by vm.agentOn.collectAsStateWithLifecycle()
        val lat by vm.keyLatencyMs.collectAsStateWithLifecycle()
        val perfShape = RoundedCornerShape(12.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(perfShape)
                .background(Surface1)
                .border(1.dp, BorderSubtle, perfShape)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Dot(if (agent) Ok else TextDisabled)
            Text(
                text = if (agent) "Agente residente activo - teclas por lotes" else "Sin agente: las teclas usan input (lento, aprox. 1 s por llamada)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            lat?.let {
                Text(
                    text = "$it ms",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Accent,
                )
            }
        }

        shot?.let { bmp ->
            Spacer(Modifier.height(12.dp))
            val shotShape = RoundedCornerShape(12.dp)
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Captura",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shotShape)
                    .border(1.dp, BorderSubtle, shotShape),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                TextButton(onClick = { vm.saveScreenshotToGallery() }) { Text("Guardar", color = Accent) }
                TextButton(onClick = { vm.clearScreenshot() }) { Text("Cerrar") }
            }
        }
        info?.let {
            Spacer(Modifier.height(12.dp))
            val infoShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(infoShape)
                    .background(Surface1)
                    .border(1.dp, BorderSubtle, infoShape)
                    .padding(12.dp),
            ) {
                Text(
                    text = it,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        SectionTitle("Consola shell (ADB)")
        val consoleShape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp, max = 260.dp)
                .clip(consoleShape)
                .background(Surface1)
                .border(1.dp, BorderSubtle, consoleShape)
                .padding(12.dp),
        ) {
            val scroll = rememberScrollState()
            LaunchedEffect(console.size) { scroll.animateScrollTo(scroll.maxValue) }
            Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (console.isEmpty()) {
                    Text(
                        text = "Ej: pm list packages -3",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                console.forEach {
                    Text(
                        text = it,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = cmd,
                onValueChange = { cmd = it },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
                placeholder = { Text("comando", fontFamily = FontFamily.Monospace) },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
            )
            Button(
                onClick = { vm.runConsole(cmd); cmd = "" },
                enabled = cmd.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Color(0xFF1B1030),
                    disabledContainerColor = Surface2,
                    disabledContentColor = TextDisabled,
                ),
                modifier = Modifier.height(56.dp),
            ) { Text("Run", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold) }
        }
        TextButton(onClick = { vm.clearConsole() }) { Text("Limpiar", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(16.dp))
    }

    if (confirmReboot) {
        AlertDialog(
            onDismissRequest = { confirmReboot = false },
            containerColor = Surface1,
            title = { Text("¿Reiniciar la TV?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Tarda aprox. 1 min y la app se reconecta sola al volver (ADB queda abierto).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = { TextButton(onClick = { vm.reboot(); confirmReboot = false }) { Text("Reiniciar", color = Danger) } },
            dismissButton = { TextButton(onClick = { confirmReboot = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    val isNumeric = label.firstOrNull()?.isDigit() == true
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Surface1,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, BorderSubtle),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontFamily = if (isNumeric) FontFamily.Monospace else FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
        )
    }
}
