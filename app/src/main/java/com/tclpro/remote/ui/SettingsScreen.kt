package com.tclpro.remote.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.TvViewModel

@Composable
fun SettingsScreen(vm: TvViewModel) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    var host by remember(cfg.settings) { mutableStateOf(cfg.settings.host) }
    var alt by remember(cfg.settings) { mutableStateOf(cfg.settings.hostAlt) }
    var port by remember(cfg.settings) { mutableStateOf(cfg.settings.port.toString()) }
    var mac by remember(cfg.settings) { mutableStateOf(cfg.settings.mac) }

    val monoStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
    val fieldShape = RoundedCornerShape(12.dp)
    val cardShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Conexión",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Surface1)
                .border(1.dp, BorderSubtle, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = host,
                onValueChange = { host = it },
                label = { Text("IP de la TV (LAN)") },
                textStyle = monoStyle,
                shape = fieldShape,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = alt,
                onValueChange = { alt = it },
                label = { Text("IP alterna (Tailscale, fuera de casa)") },
                textStyle = monoStyle,
                shape = fieldShape,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter(Char::isDigit) },
                label = { Text("Puerto ADB") },
                textStyle = monoStyle,
                shape = fieldShape,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = mac,
                onValueChange = { mac = it },
                label = { Text("MAC (Wake-on-LAN)") },
                textStyle = monoStyle,
                shape = fieldShape,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Button(
            onClick = { vm.saveSettings(cfg.settings.copy(host = host.trim(), hostAlt = alt.trim(), port = port.toIntOrNull() ?: 5555, mac = mac.trim())) },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent,
                contentColor = Color(0xFF1B1030),
                disabledContainerColor = Surface2,
                disabledContentColor = TextDisabled,
            ),
            contentPadding = PaddingValues(vertical = 12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Guardar y reconectar", fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = { vm.wake() },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface,
                disabledContentColor = TextDisabled,
            ),
            contentPadding = PaddingValues(vertical = 12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Despertar TV (Wake-on-LAN)")
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Surface1)
                .border(1.dp, BorderSubtle, cardShape)
                .padding(16.dp),
        ) {
            Text(
                text = "Primera vez: la TV muestra Permitir depuración USB para esta app. Marcá Permitir siempre.\n\n" +
                    "La app prueba primero la IP de la LAN y luego la de Tailscale. Necesita ADB por red activo en la TV (puerto 5555).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
