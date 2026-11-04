package com.tclpro.remote.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsScreen(vm: TvViewModel) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val loading by vm.appsLoading.collectAsStateWithLifecycle()
    val conn by vm.state.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<TvApp?>(null) }

    LaunchedEffect(conn.kind) { if (conn.kind == Kind.ON && apps.isEmpty()) vm.loadApps() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
                placeholder = { Text("Buscar app") },
            )
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = Accent)
                } else {
                    IconButton(onClick = { vm.loadApps() }) {
                        Icon(Icons.Rounded.Refresh, "Actualizar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val shown = apps.filter { q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true) }
        if (shown.isEmpty()) {
            Text(
                text = if (conn.kind == Kind.ON) "Sin apps (tocá actualizar)" else "Conectá la TV para ver sus apps",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        val cardShape = RoundedCornerShape(16.dp)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(shown, key = { it.pkg }) { a ->
                Column(
                    modifier = Modifier
                        .clip(cardShape)
                        .background(Surface1)
                        .border(1.dp, BorderSubtle, cardShape)
                        .combinedClickable(onClick = { vm.openApp(a.pkg) }, onLongClick = { menuFor = a })
                        .padding(12.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(stableColor(a.pkg)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = a.label.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = a.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    menuFor?.let { a ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            containerColor = Surface1,
            title = { Text(a.label, style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = a.pkg,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveButton(CustomButton(label = a.label, icon = "tv", page = "Apps", actions = listOf(AppAct(a.pkg))))
                    menuFor = null
                }) { Text("Crear botón", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { vm.forceStop(a.pkg); menuFor = null }) {
                    Text("Forzar cierre", color = Danger)
                }
            },
        )
    }
}
