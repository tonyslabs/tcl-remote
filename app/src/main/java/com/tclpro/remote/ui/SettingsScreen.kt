package com.tclpro.remote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.TvViewModel

@Composable
fun SettingsScreen(vm: TvViewModel) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    var host by remember(cfg.settings) { mutableStateOf(cfg.settings.host) }
    var alt by remember(cfg.settings) { mutableStateOf(cfg.settings.hostAlt) }
    var port by remember(cfg.settings) { mutableStateOf(cfg.settings.port.toString()) }
    var mac by remember(cfg.settings) { mutableStateOf(cfg.settings.mac) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Conexión", fontSize = 20.sp)
        OutlinedTextField(host, { host = it }, label = { Text("IP de la TV (LAN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(alt, { alt = it }, label = { Text("IP alterna (Tailscale, fuera de casa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(port, { port = it.filter(Char::isDigit) }, label = { Text("Puerto ADB") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(mac, { mac = it }, label = { Text("MAC (Wake-on-LAN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { vm.saveSettings(cfg.settings.copy(host = host.trim(), hostAlt = alt.trim(), port = port.toIntOrNull() ?: 5555, mac = mac.trim())) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Guardar y reconectar") }
        OutlinedButton(onClick = { vm.wake() }, modifier = Modifier.fillMaxWidth()) { Text("Despertar TV (Wake-on-LAN)") }
        Spacer(Modifier.height(8.dp))
        Text(
            "Primera vez: la TV muestra “¿Permitir depuración USB?” para esta app. Marcá “Permitir siempre”.\n\n" +
                "La app prueba primero la IP de la LAN y luego la de Tailscale. Necesita ADB por red activo en la TV (puerto 5555).",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
