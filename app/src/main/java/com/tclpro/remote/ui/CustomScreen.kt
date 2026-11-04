package com.tclpro.remote.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.text.font.FontFamily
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

@Composable
private fun RefinedFilterChip(selected: Boolean, onClick: () -> Unit, label: String) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Surface1,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = Accent.copy(alpha = 0.18f),
            selectedLabelColor = Accent,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = BorderSubtle,
            selectedBorderColor = Accent.copy(alpha = 0.55f),
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp,
        ),
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        },
    )
}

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

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Botones",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { clip.setText(AnnotatedString(vm.exportButtons())) }) {
                Text("Exportar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = {
                val n = vm.importButtons(clip.getText()?.text.orEmpty())
                if (n > 0) vm.messages.tryEmit("Importados $n botones")
            }) {
                Text("Importar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = { editing = CustomButton(label = "", page = if (page == "Todas") "General" else page) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Color(0xFF1B1030),
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("Nuevo", fontWeight = FontWeight.SemiBold)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            pages.forEach { p ->
                RefinedFilterChip(selected = page == p, onClick = { page = p }, label = p)
            }
        }
        if (shown.isEmpty()) {
            Text(
                text = "No hay botones. Creá uno con Nuevo (o desde la pestaña Apps con pulsación larga).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
        val tileShape = RoundedCornerShape(16.dp)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(shown, key = { it.id }) { b ->
                val isRunning = running == b.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(tileShape)
                        .background(Color(b.color))
                        .border(1.dp, if (isRunning) Accent else Color.White.copy(alpha = 0.08f), tileShape)
                        .combinedClickable(onClick = { vm.run(b) }, onLongClick = { menuFor = b })
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp, color = Accent)
                    } else {
                        Icon(
                            imageVector = IconRegistry.get(b.icon).vector,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = b.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    menuFor?.let { b ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            containerColor = Surface1,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(IconRegistry.get(b.icon).vector, null, tint = Accent, modifier = Modifier.size(20.dp))
                    Text(b.label, style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    b.actions.forEachIndexed { i, a ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${i + 1}.",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = Accent,
                            )
                            Text(
                                text = a.describe(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { vm.moveButton(b.id, -1) }) { Text("Mover izq.") }
                        TextButton(onClick = { vm.moveButton(b.id, 1) }) { Text("Mover der.") }
                        TextButton(onClick = { vm.saveButton(b.copy(id = UUID.randomUUID().toString(), label = b.label + " (copia)")); menuFor = null }) { Text("Duplicar") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editing = b; menuFor = null }) { Text("Editar", color = Accent) } },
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
    var icon by remember { mutableStateOf(initial.icon) }
    var color by remember { mutableLongStateOf(initial.color) }
    var page by remember { mutableStateOf(initial.page) }
    val actions: SnapshotStateList<TvAction> = remember { mutableStateListOf(*initial.actions.toTypedArray()) }
    var editIdx by remember { mutableStateOf<Int?>(null) } // -1 = nueva
    val isNew = initial.label.isEmpty() && initial.actions.isEmpty()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding().imePadding().padding(16.dp)) {
                Text(
                    text = if (isNew) "Nuevo botón" else "Editar botón",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = page,
                        onValueChange = { page = it },
                        label = { Text("Página / grupo") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    IconPicker(icon, onPick = { icon = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PALETTE.forEach { c ->
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(if (color == c) 2.dp else 1.dp, if (color == c) Accent else BorderSubtle, CircleShape)
                                    .clickable { color = c },
                            )
                        }
                    }
                    SectionTitle("Acciones (se ejecutan en orden)")
                    if (actions.isEmpty()) {
                        Text(
                            text = "Sin acciones todavía.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val rowShape = RoundedCornerShape(12.dp)
                    actions.forEachIndexed { i, a ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(Surface1)
                                .border(1.dp, BorderSubtle, rowShape)
                                .clickable { editIdx = i }
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${i + 1}.",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Accent,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            Text(
                                text = a.describe(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = { if (i > 0) { val t = actions[i]; actions[i] = actions[i - 1]; actions[i - 1] = t } },
                                enabled = i > 0,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, "Subir")
                            }
                            IconButton(
                                onClick = { if (i < actions.lastIndex) { val t = actions[i]; actions[i] = actions[i + 1]; actions[i + 1] = t } },
                                enabled = i < actions.lastIndex,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "Bajar")
                            }
                            IconButton(
                                onClick = { actions.removeAt(i) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.Close, "Eliminar", tint = Danger)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { editIdx = -1 },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Añadir acción") }
                }
                val canTest = actions.isNotEmpty()
                val canSave = label.isNotBlank() && actions.isNotEmpty()
                Row(
                    modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.weight(1f),
                    ) { Text("Cancelar") }
                    OutlinedButton(
                        onClick = { vm.run(CustomButton(label = "prueba", actions = actions.toList())) },
                        enabled = canTest,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (canTest) BorderSubtle else BorderSubtle.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            disabledContentColor = TextDisabled,
                        ),
                        modifier = Modifier.weight(1f),
                    ) { Text("Probar") }
                    Button(
                        onClick = { onSave(initial.copy(label = label.trim(), icon = icon, color = color, page = page.ifBlank { "General" }, actions = actions.toList())) },
                        enabled = canSave,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent,
                            contentColor = Color(0xFF1B1030),
                            disabledContainerColor = Surface2,
                            disabledContentColor = TextDisabled,
                        ),
                        modifier = Modifier.weight(1f),
                    ) { Text("Guardar", fontWeight = FontWeight.SemiBold) }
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

private enum class ActType(val label: String) {
    Key("Tecla"), Text("Texto"), App("App"), Shell("Shell"), Url("URL"), Delay("Espera"),
    WaitApp("Esperar app"), Volume("Volumen a"), Sleep("Apagar en")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionDialog(vm: TvViewModel, initial: TvAction?, onDone: (TvAction) -> Unit, onDismiss: () -> Unit) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    var type by remember {
        mutableStateOf(
            when (initial) { is TextAct -> ActType.Text; is AppAct -> ActType.App; is ShellAct -> ActType.Shell; is UrlAct -> ActType.Url; is DelayAct -> ActType.Delay; is WaitAppAct -> ActType.WaitApp; is VolumeToAct -> ActType.Volume; is SleepTimerAct -> ActType.Sleep; else -> ActType.Key },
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
    var waitPkg by remember { mutableStateOf((initial as? WaitAppAct)?.pkg ?: "") }
    var waitSec by remember { mutableStateOf(((initial as? WaitAppAct)?.timeoutMs?.div(1000))?.toString() ?: "8") }
    var volPct by remember { mutableStateOf((initial as? VolumeToAct)?.percent?.toString() ?: "30") }
    var sleepMin by remember { mutableStateOf((initial as? SleepTimerAct)?.minutes?.toString() ?: "30") }

    val result: TvAction? = when (type) {
        ActType.Key -> code.toIntOrNull()?.let { KeyAct(it, long, (rep.toIntOrNull() ?: 1).coerceIn(1, 50)) }
        ActType.Text -> text.takeIf { it.isNotEmpty() }?.let { TextAct(it) }
        ActType.App -> pkg.takeIf { it.isNotBlank() }?.let { AppAct(it.trim()) }
        ActType.Shell -> cmd.takeIf { it.isNotBlank() }?.let { ShellAct(it) }
        ActType.Url -> url.takeIf { it.isNotBlank() }?.let { UrlAct(it.trim()) }
        ActType.Delay -> ms.toLongOrNull()?.let { DelayAct(it) }
        ActType.WaitApp -> waitPkg.takeIf { it.isNotBlank() }?.let { WaitAppAct(it.trim(), ((waitSec.toLongOrNull() ?: 8) * 1000).coerceIn(500, 60_000)) }
        ActType.Volume -> volPct.toIntOrNull()?.takeIf { it in 0..100 }?.let { VolumeToAct(it) }
        ActType.Sleep -> sleepMin.toIntOrNull()?.takeIf { it in 1..600 }?.let { SleepTimerAct(it) }
    }

    val monoStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
    val fieldShape = RoundedCornerShape(12.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("Acción", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActType.entries.forEach { t ->
                        RefinedFilterChip(selected = type == t, onClick = { type = t }, label = t.label)
                    }
                }
                when (type) {
                    ActType.Key -> {
                        Text("Elegí una tecla:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            KEY_CATALOG.forEach { (n, c) ->
                                RefinedFilterChip(selected = code == c.toString(), onClick = { code = c.toString() }, label = n)
                            }
                        }
                        OutlinedTextField(code, { code = it.filter(Char::isDigit) }, label = { Text("keycode (número)") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(long, { long = it }); Text("Pulsación larga", style = MaterialTheme.typography.bodyMedium)
                        }
                        OutlinedTextField(rep, { rep = it.filter(Char::isDigit) }, label = { Text("Repetir (veces)") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                    }
                    ActType.Text -> OutlinedTextField(text, { text = it }, label = { Text("Texto a escribir (ASCII)") }, shape = fieldShape)
                    ActType.App -> {
                        OutlinedTextField(pkg, { pkg = it }, label = { Text("Paquete (ej. com.netflix.ninja)") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                        val suggestions = (KNOWN_APPS.map { it.key to it.value } + apps.map { it.pkg to it.label }).distinctBy { it.first }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            suggestions.forEach { (p, n) ->
                                RefinedFilterChip(selected = pkg == p, onClick = { pkg = p }, label = n)
                            }
                        }
                    }
                    ActType.Shell -> OutlinedTextField(cmd, { cmd = it }, label = { Text("Comando shell en la TV") }, textStyle = monoStyle, shape = fieldShape)
                    ActType.Url -> OutlinedTextField(url, { url = it }, label = { Text("URL o deep link") }, textStyle = monoStyle, shape = fieldShape)
                    ActType.Delay -> OutlinedTextField(ms, { ms = it.filter(Char::isDigit) }, label = { Text("Milisegundos") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                    ActType.WaitApp -> {
                        OutlinedTextField(waitPkg, { waitPkg = it }, label = { Text("Paquete a esperar") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            KNOWN_APPS.forEach { (p, n) ->
                                RefinedFilterChip(selected = waitPkg == p, onClick = { waitPkg = p }, label = n)
                            }
                        }
                        OutlinedTextField(waitSec, { waitSec = it.filter(Char::isDigit) }, label = { Text("Tiempo máximo (s)") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                    }
                    ActType.Volume -> OutlinedTextField(volPct, { volPct = it.filter(Char::isDigit) }, label = { Text("Porcentaje (0-100)") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                    ActType.Sleep -> OutlinedTextField(sleepMin, { sleepMin = it.filter(Char::isDigit) }, label = { Text("Minutos (1-600)") }, textStyle = monoStyle, shape = fieldShape, singleLine = true)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { result?.let(onDone) },
                enabled = result != null,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = Accent,
                    disabledContentColor = TextDisabled,
                ),
            ) { Text("Listo", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Selector de iconos con búsqueda y categorías (sin emojis). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPicker(selected: String, onPick: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<String?>(null) }
    val cats = remember { IconRegistry.all.map { it.category }.distinct() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val previewShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(previewShape)
                    .background(Accent.copy(alpha = 0.18f))
                    .border(1.dp, Accent.copy(alpha = 0.55f), previewShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(IconRegistry.get(selected).vector, null, tint = Accent)
            }
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                placeholder = { Text("Buscar icono") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            RefinedFilterChip(selected = cat == null, onClick = { cat = null }, label = "Todos")
            cats.forEach { c ->
                RefinedFilterChip(selected = cat == c, onClick = { cat = if (cat == c) null else c }, label = c)
            }
        }
        val shown = IconRegistry.all.filter { (cat == null || it.category == cat) && (q.isBlank() || it.label.contains(q, true) || it.id.contains(q, true)) }
        val iconShape = RoundedCornerShape(12.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEach { d ->
                val isSelected = d.id == selected
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconShape)
                        .background(if (isSelected) Accent.copy(alpha = 0.24f) else Surface1)
                        .border(1.dp, if (isSelected) Accent else BorderSubtle, iconShape)
                        .clickable { onPick(d.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = d.vector,
                        contentDescription = d.label,
                        tint = if (isSelected) Accent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
