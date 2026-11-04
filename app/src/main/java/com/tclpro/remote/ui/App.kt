package com.tclpro.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.Kind
import com.tclpro.remote.TvViewModel

private enum class Tab(val label: String, val icon: String) {
    Control("Control", "🎮"), Apps("Apps", "📺"), Botones("Botones", "⚡"), Pro("Pro", "🛠"), Ajustes("Ajustes", "⚙️")
}

@Composable
fun TclApp(vm: TvViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.Control) }
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        vm.messages.collect { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() }
    }
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Surface1) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Text(t.icon, fontSize = 20.sp) },
                        label = { Text(t.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.secondaryContainer),
                    )
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().statusBarsPadding()) {
            StatusStrip(vm)
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.Control -> RemoteScreen(vm)
                    Tab.Apps -> AppsScreen(vm)
                    Tab.Botones -> CustomScreen(vm)
                    Tab.Pro -> ProScreen(vm)
                    Tab.Ajustes -> SettingsScreen(vm)
                }
            }
        }
    }
}

@Composable
private fun StatusStrip(vm: TvViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val color = when (s.kind) { Kind.ON -> Ok; Kind.CONNECTING -> Accent; Kind.ERROR -> Danger; Kind.OFF -> Color0 }
    Row(
        Modifier.fillMaxWidth().clickable { vm.connect() }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(s.text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.weight(1f))
        if (s.kind != Kind.ON && s.kind != Kind.CONNECTING) Text("Reconectar", fontSize = 12.sp, color = Accent, fontWeight = FontWeight.Medium)
    }
}

private val Color0 = androidx.compose.ui.graphics.Color(0xFF6B6475)
