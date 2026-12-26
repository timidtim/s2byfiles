package com.s2by.files.feature.organizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.s2by.files.R
import com.s2by.files.core.fs.Conflict
import com.s2by.files.core.organize.FolderOrganizer
import com.s2by.files.ui.Icon
import com.s2by.files.ui.asPath
import com.s2by.files.ui.expressive.ArtTone
import com.s2by.files.ui.expressive.ExpressiveDialog
import com.s2by.files.ui.expressive.ExpressiveEmptyState
import com.s2by.files.ui.isolated
import com.s2by.files.ui.theme.glassBlur
import com.s2by.files.ui.theme.glassTopBarColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizerScreen(source: String?, onBack: () -> Unit, vm: OrganizerViewModel = viewModel()) {
    LaunchedEffect(source) { vm.openFor(source) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.explorer_undo)

    LaunchedEffect(ui.message) {
        val text = ui.message ?: return@LaunchedEffect
        val canUndo = ui.undoable > 0
        val result = snackbar.showSnackbar(text, actionLabel = if (canUndo) undoLabel else null)
        vm.consumeMessage()
        if (result == SnackbarResult.ActionPerformed) vm.undo()
    }

    val editing = ui.editing
    BackHandler(enabled = editing != null) { vm.closeEditor() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = glassTopBarColors(),
                modifier = Modifier.glassBlur(),
                navigationIcon = {
                    IconButton(onClick = { if (editing != null) vm.closeEditor() else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                title = { Text(stringResource(R.string.org_title)) },
                actions = {
                    if (editing != null) {
                        if (ui.organizers.any { it.id == editing.id }) {
                            IconButton(onClick = { vm.delete(editing) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.org_delete))
                            }
                        }
                        IconButton(onClick = vm::save) {
                            Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.common_save))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (ui.planning || ui.working) {
                Text(
                    if (ui.working) stringResource(R.string.org_working, ui.done, ui.total) else stringResource(R.string.org_scanning),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (ui.working && ui.total > 0) {
                    LinearProgressIndicator(progress = { ui.done.toFloat() / ui.total }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            if (editing != null) Editor(editing, vm) else OrganizerList(ui, vm)
        }
    }

    ui.plan?.let { plan ->
        val groups = plan.moves.groupBy { it.destDir }
        ExpressiveDialog(
            onDismissRequest = vm::dismissPlan,
            title = pluralStringResource(R.plurals.org_move_title, plan.moves.size, plan.moves.size),
            icon = Icons.Rounded.Category,
            text = {
                Column {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(groups.entries.toList(), key = { it.key }) { (dest, moves) ->
                            Column(Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    stringResource(R.string.org_plan_line, moves.first().rule, moves.size),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    dest,
                                    style = MaterialTheme.typography.bodySmall.asPath(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.org_plan_note),
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = vm::run) { Text(stringResource(R.string.org_move)) } },
            dismissButton = { TextButton(onClick = vm::dismissPlan) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun OrganizerList(ui: OrganizerUiState, vm: OrganizerViewModel) {
    if (ui.organizers.isEmpty()) {
        ExpressiveEmptyState(
            stringResource(R.string.org_empty_title),
            Modifier.fillMaxSize().padding(24.dp),
            icon = Icons.Rounded.Category,
            tone = ArtTone.SECONDARY,
            body = stringResource(R.string.org_empty_body),
            maxHero = 136.dp,
            action = { Button(onClick = vm::newOrganizer) { Text(stringResource(R.string.org_add)) } },
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(ui.organizers, key = { it.id }) { o ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        File(o.source).name.ifEmpty { o.source },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        o.source,
                        style = MaterialTheme.typography.bodySmall.asPath(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        pluralStringResource(R.plurals.org_rules, o.rules.size, o.rules.size),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { vm.preview(o) }, enabled = !ui.working && !ui.planning, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Text(stringResource(R.string.org_preview), Modifier.padding(start = 6.dp), maxLines = 1)
                        }
                        OutlinedButton(onClick = { vm.edit(o) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null)
                            Text(stringResource(R.string.org_edit), Modifier.padding(start = 6.dp), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        item {
            TextButton(onClick = vm::newOrganizer) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text(stringResource(R.string.org_add), Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun Editor(o: FolderOrganizer, vm: OrganizerViewModel) {
    var pickSource by remember { mutableStateOf(false) }
    var pickRule by remember { mutableStateOf<Int?>(null) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedCard(Modifier.fillMaxWidth().clickable { pickSource = true }) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.org_source), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        o.source.ifBlank { stringResource(R.string.org_pick_folder) },
                        style = MaterialTheme.typography.bodyLarge.asPath(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.org_subfolders))
                    Text(
                        stringResource(R.string.org_subfolders_sum),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = o.subfolders, onCheckedChange = { v -> vm.update { it.copy(subfolders = v) } })
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.org_conflict), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Conflict.KEEP_BOTH to R.string.common_keep_both,
                        Conflict.SKIP to R.string.common_skip,
                        Conflict.OVERWRITE to R.string.common_replace,
                    ).forEach { (c, label) ->
                        FilterChip(selected = o.conflict == c, onClick = { vm.update { it.copy(conflict = c) } }, label = { Text(stringResource(label)) })
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.org_rules), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = vm::addDefaultRules) { Text(stringResource(R.string.org_add_defaults)) }
            }
        }
        itemsIndexed(o.rules) { index, rule ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = rule.name,
                            onValueChange = { v -> vm.updateRule(index) { it.copy(name = v) } },
                            label = { Text(stringResource(R.string.org_rule_name)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { vm.removeRule(index) }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_remove))
                        }
                    }
                    OutlinedTextField(
                        value = rule.extensions,
                        onValueChange = { v -> vm.updateRule(index) { it.copy(extensions = v) } },
                        label = { Text(stringResource(R.string.org_rule_ext)) },
                        placeholder = { Text(stringResource(R.string.org_rule_ext_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = rule.destination,
                            onValueChange = { v -> vm.updateRule(index) { it.copy(destination = v) } },
                            label = { Text(stringResource(R.string.org_rule_dest)) },
                            placeholder = { Text(stringResource(R.string.org_rule_dest_hint)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { pickRule = index }) {
                            Icon(Icons.Rounded.Folder, contentDescription = stringResource(R.string.org_pick_folder))
                        }
                    }
                }
            }
        }
        item {
            TextButton(onClick = vm::addRule) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text(stringResource(R.string.org_add_rule), Modifier.padding(start = 6.dp))
            }
        }
    }
    if (pickSource) {
        FolderPickerDialog(
            initial = o.source.ifBlank { "/storage/emulated/0" },
            onPick = { path -> pickSource = false; vm.update { it.copy(source = path) } },
            onDismiss = { pickSource = false },
        )
    }
    pickRule?.let { index ->
        FolderPickerDialog(
            initial = o.rules.getOrNull(index)?.destination?.takeIf { it.startsWith("/") } ?: o.source.ifBlank { "/storage/emulated/0" },
            onPick = { path -> pickRule = null; vm.updateRule(index) { it.copy(destination = path) } },
            onDismiss = { pickRule = null },
        )
    }
}

/** A small folder chooser: walk down the tree and tap "Use this folder". */
@Composable
private fun FolderPickerDialog(initial: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var path by remember { mutableStateOf(if (File(initial).isDirectory) initial else "/storage/emulated/0") }
    val folders = remember(path) {
        File(path).listFiles().orEmpty().filter { it.isDirectory }.sortedBy { it.name.lowercase() }
    }
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.org_pick_folder),
        icon = Icons.Rounded.CreateNewFolder,
        text = {
            Column {
                Text(
                    isolated(path),
                    style = MaterialTheme.typography.bodySmall.asPath(),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    val parent = File(path).parent
                    if (parent != null) {
                        item(key = "..") {
                            Row(
                                Modifier.fillMaxWidth().clickable { path = parent }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null)
                                Text("..", Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                    items(folders, key = { it.path }) { f ->
                        Row(
                            Modifier.fillMaxWidth().clickable { path = f.path }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null)
                            Text(isolated(f.name), Modifier.padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(path) }) { Text(stringResource(R.string.org_use_folder)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
