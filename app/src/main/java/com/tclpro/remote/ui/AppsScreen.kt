package com.tclpro.remote.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = q, onValueChange = { q = it }, singleLine = true, modifier = Modifier.weight(1f),
                placeholder = { Text("Buscar app") },
            )
            Spacer(Modifier.width(8.dp))
            if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            else TextButton(onClick = { vm.loadApps() }) { Text("↻") }
        }
        Spacer(Modifier.height(8.dp))
        val shown = apps.filter { q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true) }
        if (shown.isEmpty()) {
            Text(
                if (conn.kind == Kind.ON) "Sin apps (tocá ↻)" else "Conectá la TV para ver sus apps",
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(shown, key = { it.pkg }) { a ->
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(Surface1)
                        .combinedClickable(onClick = { vm.openApp(a.pkg) }, onLongClick = { menuFor = a })
                        .padding(10.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(if (a.leanback) Accent else Surface2), contentAlignment = Alignment.Center) {
                        Text(a.label.take(1).uppercase(), fontWeight = FontWeight.Bold, color = if (a.leanback) androidx.compose.ui.graphics.Color(0xFF1B1030) else MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(a.label, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
                }
            }
        }
    }

    menuFor?.let { a ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text(a.label) },
            text = { Text(a.pkg, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveButton(CustomButton(label = a.label, emoji = "📺", page = "Apps", actions = listOf(AppAct(a.pkg))))
                    menuFor = null
                }) { Text("Crear botón") }
            },
            dismissButton = { TextButton(onClick = { vm.forceStop(a.pkg); menuFor = null }) { Text("Forzar cierre") } },
        )
    }
}
