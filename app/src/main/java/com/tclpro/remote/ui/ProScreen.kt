package com.tclpro.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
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
            Chip("📸 Captura") { vm.takeScreenshot() }
            Chip("Info del TV") { vm.loadInfo() }
            Chip("Cerrar app actual") { vm.killForeground() }
            Chip("Liberar RAM") { vm.shellQuick("am kill-all") }
            Chip("Pantalla off") { vm.key(223) }
            Chip("Reiniciar TV") { confirmReboot = true }
        }

        shot?.let { bmp ->
            Spacer(Modifier.height(12.dp))
            Image(bmp.asImageBitmap(), "Captura", Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { vm.saveScreenshotToGallery() }) { Text("Guardar") }
                TextButton(onClick = { vm.clearScreenshot() }) { Text("Cerrar") }
            }
        }
        info?.let {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface1).padding(12.dp)) {
                Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }

        SectionTitle("Consola shell (ADB)")
        Box(Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 260.dp).clip(RoundedCornerShape(12.dp)).background(Surface1).padding(10.dp)) {
            val scroll = rememberScrollState()
            LaunchedEffect(console.size) { scroll.animateScrollTo(scroll.maxValue) }
            Column(Modifier.verticalScroll(scroll)) {
                if (console.isEmpty()) Text("Ej: pm list packages -3", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = FontFamily.Monospace)
                console.forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp) }
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                cmd, { cmd = it }, singleLine = true, modifier = Modifier.weight(1f), placeholder = { Text("comando") },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
            )
            Button(onClick = { vm.runConsole(cmd); cmd = "" }) { Text("Run") }
        }
        TextButton(onClick = { vm.clearConsole() }) { Text("Limpiar") }
        Spacer(Modifier.height(16.dp))
    }

    if (confirmReboot) {
        AlertDialog(
            onDismissRequest = { confirmReboot = false },
            title = { Text("¿Reiniciar la TV?") },
            text = { Text("Tarda ~1 min y la app se reconecta sola al volver (ADB queda abierto).") },
            confirmButton = { TextButton(onClick = { vm.reboot(); confirmReboot = false }) { Text("Reiniciar") } },
            dismissButton = { TextButton(onClick = { confirmReboot = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { Text(label, fontSize = 13.sp) }
}
