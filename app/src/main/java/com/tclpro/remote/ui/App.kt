package com.tclpro.remote.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.Kind
import com.tclpro.remote.TvViewModel

private enum class Tab(val label: String, val icon: ImageVector) {
    Control("Control", Icons.Rounded.SettingsRemote), Apps("Apps", Icons.Rounded.GridView),
    Botones("Botones", Icons.Rounded.Bolt), Pro("Pro", Icons.Rounded.Tune), Ajustes("Ajustes", Icons.Rounded.Settings)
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
            Column {
                HorizontalDivider(thickness = 1.dp, color = BorderSubtle)
                NavigationBar(
                    containerColor = Surface1,
                    tonalElevation = 0.dp,
                ) {
                    Tab.entries.forEach { t ->
                        val isSelected = tab == t
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, t.label, modifier = Modifier.size(20.dp)) },
                            label = {
                                Text(
                                    text = t.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                indicatorColor = Accent.copy(alpha = 0.16f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                                disabledIconColor = TextDisabled,
                                disabledTextColor = TextDisabled,
                            ),
                        )
                    }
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
    val agent by vm.agentOn.collectAsStateWithLifecycle()
    val color = when (s.kind) { Kind.ON -> Ok; Kind.CONNECTING -> Accent; Kind.ERROR -> Danger; Kind.OFF -> Color0 }
    val pillShape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(pillShape)
            .background(Surface1)
            .border(1.dp, BorderSubtle, pillShape)
            .clickable { vm.connect() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(
            text = s.text + if (s.kind == Kind.ON && agent) " - agente" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (s.kind != Kind.ON && s.kind != Kind.CONNECTING) {
            Text(
                text = "Reconectar",
                fontSize = 12.sp,
                color = Accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private val Color0 = Color(0xFF6B6475)
