package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.example.data.ModuleCategory
import com.example.data.ModuleStatus
import com.example.data.SystemModule
import com.example.ui.components.AnimatedThemeToggleButton
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HudPanelCard
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.moduleStatusColor
import com.example.ui.theme.LocalNexusPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModulesScreen(
    modules: List<SystemModule>,
    onSaveModule: (
        existingId: String?,
        name: String,
        category: ModuleCategory,
        status: ModuleStatus,
        loadPercent: Int,
        latencyMs: Int,
        enabled: Boolean,
        notes: String
    ) -> Unit,
    onToggleModule: (SystemModule, Boolean) -> Unit,
    onDeleteModule: (SystemModule) -> Unit,
    onInitializeSubsystems: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val palette = LocalNexusPalette.current
    var selectedCategory by remember { mutableStateOf<ModuleCategory?>(null) }
    var editingModule by remember { mutableStateOf<SystemModule?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filtered = remember(modules, selectedCategory) {
        if (selectedCategory == null) modules
        else modules.filter { it.category == selectedCategory!!.name }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "SUBSYSTEMS",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Cloud-synced telemetry modules",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveStatusPill(label = "${modules.count { it.enabled }} ON", activeColor = palette.corePrimary)
                        AnimatedThemeToggleButton(isDark = palette.isDark, onToggle = onToggleTheme)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    ModuleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Bolt,
                        title = "No Subsystems Found",
                        body = if (modules.isEmpty())
                            "Deploy a custom module or initialize the core telemetry stack to begin live cloud monitoring."
                        else
                            "No modules match this category filter.",
                        action = if (modules.isEmpty()) {
                            {
                                Button(
                                    onClick = onInitializeSubsystems,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Initialize Subsystems")
                                }
                            }
                        } else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { mod ->
                    val status = ModuleStatus.fromRaw(mod.status)
                    val sColor = moduleStatusColor(status)
                    val animatedLoad by animateFloatAsState(
                        targetValue = mod.loadPercent.coerceIn(0L, 100L) / 100f,
                        animationSpec = tween(420),
                        label = "mod_load_${mod.id}"
                    )
                    HudPanelCard(modifier = Modifier.animateItem()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mod.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${ModuleCategory.fromRaw(mod.category).label} • ${status.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sColor
                                )
                            }
                            Switch(
                                checked = mod.enabled,
                                onCheckedChange = { onToggleModule(mod, it) }
                            )
                        }
                        if (mod.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = mod.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Load ${mod.loadPercent}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Latency ${mod.latencyMs}ms", style = MaterialTheme.typography.labelSmall, color = palette.corePrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { animatedLoad },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = sColor,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = {
                                    editingModule = mod
                                    showEditor = true
                                },
                                modifier = Modifier.testTag("edit_module_${mod.id}")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit module", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onDeleteModule(mod) },
                                modifier = Modifier.testTag("delete_module_${mod.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete module",
                                    tint = palette.critical,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingModule = null
                showEditor = true
            },
            containerColor = palette.corePrimary,
            contentColor = if (palette.isDark) androidx.compose.ui.graphics.Color(0xFF03060C) else androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("deploy_module_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Deploy module")
        }
    }

    if (showEditor) {
        ModuleEditorSheet(
            initial = editingModule,
            onDismiss = { showEditor = false },
            onSave = { name, category, status, load, latency, enabled, notes ->
                onSaveModule(editingModule?.id, name, category, status, load, latency, enabled, notes)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModuleEditorSheet(
    initial: SystemModule?,
    onDismiss: () -> Unit,
    onSave: (String, ModuleCategory, ModuleStatus, Int, Int, Boolean, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var category by remember(initial) { mutableStateOf(ModuleCategory.fromRaw(initial?.category)) }
    var status by remember(initial) { mutableStateOf(ModuleStatus.fromRaw(initial?.status)) }
    var load by remember(initial) { mutableFloatStateOf((initial?.loadPercent ?: 35L).toFloat()) }
    var latency by remember(initial) { mutableStateOf((initial?.latencyMs ?: 16L).toString()) }
    var enabled by remember(initial) { mutableStateOf(initial?.enabled ?: true) }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "DEPLOY MODULE" else "EDIT MODULE",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(48)
                    validationError = null
                },
                label = { Text("Module Name") },
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { msg -> { Text(msg) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("module_name_input")
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModuleCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            Text("Status", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModuleStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            Text("Load: ${load.toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = load,
                onValueChange = { load = it },
                valueRange = 0f..100f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = latency,
                    onValueChange = { latency = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Latency (ms)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Active", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(200) },
                label = { Text("Operational Notes (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        validationError = "Module name is required"
                        return@Button
                    }
                    onSave(
                        trimmed,
                        category,
                        status,
                        load.toInt().coerceIn(0, 100),
                        (latency.toIntOrNull() ?: 0).coerceIn(0, 9999),
                        enabled,
                        notes.trim()
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_module_button")
            ) {
                Text(if (initial == null) "Deploy to Cloud" else "Save Changes")
            }
        }
    }
}
