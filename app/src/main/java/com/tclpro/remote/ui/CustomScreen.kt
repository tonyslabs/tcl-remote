package com.tclpro.remote.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tclpro.remote.*
import java.util.UUID

private val PALETTE = listOf(
    0xFF3A3150, 0xFF5A1A22, 0xFF1F3A2E, 0xFF2A2A44, 0xFF4A3A1A, 0xFF1A3A4A, 0xFF4A1F4A, 0xFF333333,
)
private val EMOJIS = listOf("⭐", "🎬", "▶️", "🎵", "🏠", "🌙", "🔊", "🔇", "📺", "🎮", "⚡", "🔥", "💡", "📡", "🍿", "⏯")

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun CustomScreen(vm: TvViewModel) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val running by vm.runningId.collectAsStateWithLifecycle()
    val clip = LocalClipboardManager.current
    var page by rememberSaveable { mutableStateOf("Todas") }
    var editing by remember { mutableStateOf<CustomButton?>(null) }
    var menuFor by remember { mutableStateOf<CustomButton?>(null) }

    val pages = listOf("Todas") + cfg.buttons.map { it.page }.distinct()
    if (page !in pages) page = "Todas"
    val shown = cfg.buttons.filter { page == "Todas" || it.page == page }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Botones", fontSize = 20.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { clip.setText(AnnotatedString(vm.exportButtons())) }) { Text("Exportar") }
            TextButton(onClick = {
                val n = vm.importButtons(clip.getText()?.text.orEmpty())
                if (n > 0) vm.messages.tryEmit("Importados $n botones")
            }) { Text("Importar") }
            Button(onClick = { editing = CustomButton(label = "", page = if (page == "Todas") "General" else page) }) { Text("+ Nuevo") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            pages.forEach { p ->
                FilterChip(selected = page == p, onClick = { page = p }, label = { Text(p) })
            }
        }
        if (shown.isEmpty()) Text("No hay botones. Creá uno con “+ Nuevo” (o desde la pestaña Apps con pulsación larga).", color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(shown, key = { it.id }) { b ->
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 92.dp).clip(RoundedCornerShape(18.dp)).background(Color(b.color))
                        .combinedClickable(onClick = { vm.run(b) }, onLongClick = { menuFor = b })
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (running == b.id) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp, color = Accent)
                    else Text(b.emoji, fontSize = 28.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(b.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 14.sp)
                }
            }
        }
    }

    menuFor?.let { b ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text("${b.emoji} ${b.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    b.actions.forEachIndexed { i, a -> Text("${i + 1}. ${a.describe()}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Spacer(Modifier.height(8.dp))
                    Row {
                        TextButton(onClick = { vm.moveButton(b.id, -1) }) { Text("← Mover") }
                        TextButton(onClick = { vm.moveButton(b.id, 1) }) { Text("Mover →") }
                        TextButton(onClick = { vm.saveButton(b.copy(id = UUID.randomUUID().toString(), label = b.label + " (copia)")); menuFor = null }) { Text("Duplicar") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editing = b; menuFor = null }) { Text("Editar") } },
            dismissButton = { TextButton(onClick = { vm.deleteButton(b.id); menuFor = null }) { Text("Eliminar", color = Danger) } },
        )
    }

    editing?.let { b ->
        ButtonEditor(vm, b, onSave = { vm.saveButton(it); editing = null }, onDismiss = { editing = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ButtonEditor(vm: TvViewModel, initial: CustomButton, onSave: (CustomButton) -> Unit, onDismiss: () -> Unit) {
    var label by remember { mutableStateOf(initial.label) }
    var emoji by remember { mutableStateOf(initial.emoji) }
    var color by remember { mutableLongStateOf(initial.color) }
    var page by remember { mutableStateOf(initial.page) }
    val actions: SnapshotStateList<TvAction> = remember { mutableStateListOf(*initial.actions.toTypedArray()) }
    var editIdx by remember { mutableStateOf<Int?>(null) } // -1 = nueva
    val isNew = initial.label.isEmpty() && initial.actions.isEmpty()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding().imePadding().padding(16.dp)) {
                Text(if (isNew) "Nuevo botón" else "Editar botón", fontSize = 20.sp)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(label, { label = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(emoji, { emoji = it.take(4) }, label = { Text("Icono") }, singleLine = true, modifier = Modifier.width(100.dp))
                        OutlinedTextField(page, { page = it }, label = { Text("Página / grupo") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EMOJIS.forEach { e -> Text(e, fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable { emoji = e }.padding(4.dp)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PALETTE.forEach { c ->
                            Box(
                                Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                                    .border(if (color == c) 2.dp else 0.dp, Accent, CircleShape).clickable { color = c },
                            )
                        }
                    }
                    SectionTitle("Acciones (se ejecutan en orden)")
                    if (actions.isEmpty()) Text("Sin acciones todavía.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    actions.forEachIndexed { i, a ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface1).clickable { editIdx = i }.padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${i + 1}. ${a.describe()}", fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = { if (i > 0) { val t = actions[i]; actions[i] = actions[i - 1]; actions[i - 1] = t } }, contentPadding = PaddingValues(0.dp), modifier = Modifier.width(36.dp)) { Text("▲") }
                            TextButton(onClick = { if (i < actions.lastIndex) { val t = actions[i]; actions[i] = actions[i + 1]; actions[i + 1] = t } }, contentPadding = PaddingValues(0.dp), modifier = Modifier.width(36.dp)) { Text("▼") }
                            TextButton(onClick = { actions.removeAt(i) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.width(36.dp)) { Text("✕", color = Danger) }
                        }
                    }
                    OutlinedButton(onClick = { editIdx = -1 }, modifier = Modifier.fillMaxWidth()) { Text("+ Añadir acción") }
                }
                Row(Modifier.padding(top = 8.dp, bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                    OutlinedButton(
                        onClick = { vm.run(CustomButton(label = "prueba", actions = actions.toList())) },
                        enabled = actions.isNotEmpty(), modifier = Modifier.weight(1f),
                    ) { Text("Probar") }
                    Button(
                        onClick = { onSave(initial.copy(label = label.trim(), emoji = emoji.ifBlank { "⭐" }, color = color, page = page.ifBlank { "General" }, actions = actions.toList())) },
                        enabled = label.isNotBlank() && actions.isNotEmpty(), modifier = Modifier.weight(1f),
                    ) { Text("Guardar") }
                }
            }
        }
    }

    editIdx?.let { idx ->
        ActionDialog(
            vm = vm, initial = actions.getOrNull(idx),
            onDone = { a -> if (idx < 0) actions.add(a) else actions[idx] = a; editIdx = null },
            onDismiss = { editIdx = null },
        )
    }
}

private enum class ActType(val label: String) { Key("Tecla"), Text("Texto"), App("App"), Shell("Shell"), Url("URL"), Delay("Espera") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionDialog(vm: TvViewModel, initial: TvAction?, onDone: (TvAction) -> Unit, onDismiss: () -> Unit) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    var type by remember {
        mutableStateOf(
            when (initial) { is TextAct -> ActType.Text; is AppAct -> ActType.App; is ShellAct -> ActType.Shell; is UrlAct -> ActType.Url; is DelayAct -> ActType.Delay; else -> ActType.Key },
        )
    }
    var code by remember { mutableStateOf((initial as? KeyAct)?.code?.toString() ?: "23") }
    var long by remember { mutableStateOf((initial as? KeyAct)?.long ?: false) }
    var rep by remember { mutableStateOf((initial as? KeyAct)?.repeat?.toString() ?: "1") }
    var text by remember { mutableStateOf((initial as? TextAct)?.text ?: "") }
    var pkg by remember { mutableStateOf((initial as? AppAct)?.pkg ?: "") }
    var cmd by remember { mutableStateOf((initial as? ShellAct)?.cmd ?: "") }
    var url by remember { mutableStateOf((initial as? UrlAct)?.url ?: "") }
    var ms by remember { mutableStateOf((initial as? DelayAct)?.ms?.toString() ?: "500") }

    val result: TvAction? = when (type) {
        ActType.Key -> code.toIntOrNull()?.let { KeyAct(it, long, (rep.toIntOrNull() ?: 1).coerceIn(1, 50)) }
        ActType.Text -> text.takeIf { it.isNotEmpty() }?.let { TextAct(it) }
        ActType.App -> pkg.takeIf { it.isNotBlank() }?.let { AppAct(it.trim()) }
        ActType.Shell -> cmd.takeIf { it.isNotBlank() }?.let { ShellAct(it) }
        ActType.Url -> url.takeIf { it.isNotBlank() }?.let { UrlAct(it.trim()) }
        ActType.Delay -> ms.toLongOrNull()?.let { DelayAct(it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Acción") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) }
                }
                when (type) {
                    ActType.Key -> {
                        Text("Elegí una tecla:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            KEY_CATALOG.forEach { (n, c) -> FilterChip(selected = code == c.toString(), onClick = { code = c.toString() }, label = { Text(n, fontSize = 12.sp) }) }
                        }
                        OutlinedTextField(code, { code = it.filter(Char::isDigit) }, label = { Text("keycode (número)") }, singleLine = true)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(long, { long = it }); Text("Pulsación larga")
                        }
                        OutlinedTextField(rep, { rep = it.filter(Char::isDigit) }, label = { Text("Repetir (veces)") }, singleLine = true)
                    }
                    ActType.Text -> OutlinedTextField(text, { text = it }, label = { Text("Texto a escribir (ASCII)") })
                    ActType.App -> {
                        OutlinedTextField(pkg, { pkg = it }, label = { Text("Paquete (ej. com.netflix.ninja)") }, singleLine = true)
                        val suggestions = (KNOWN_APPS.map { it.key to it.value } + apps.map { it.pkg to it.label }).distinctBy { it.first }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            suggestions.forEach { (p, n) -> FilterChip(selected = pkg == p, onClick = { pkg = p }, label = { Text(n, fontSize = 12.sp) }) }
                        }
                    }
                    ActType.Shell -> OutlinedTextField(cmd, { cmd = it }, label = { Text("Comando shell en la TV") })
                    ActType.Url -> OutlinedTextField(url, { url = it }, label = { Text("URL o deep link") })
                    ActType.Delay -> OutlinedTextField(ms, { ms = it.filter(Char::isDigit) }, label = { Text("Milisegundos") }, singleLine = true)
                }
            }
        },
        confirmButton = { TextButton(onClick = { result?.let(onDone) }, enabled = result != null) { Text("Listo") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
