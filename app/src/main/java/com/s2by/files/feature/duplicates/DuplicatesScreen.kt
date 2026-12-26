package com.s2by.files.feature.duplicates

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.s2by.files.R
import com.s2by.files.core.model.FileItem
import com.s2by.files.core.util.FileKinds
import com.s2by.files.core.util.Formatters
import com.s2by.files.feature.explorer.components.TaskOverlay
import com.s2by.files.ui.Icon
import com.s2by.files.ui.asPath
import com.s2by.files.ui.expressive.ArtTone
import com.s2by.files.ui.expressive.ExpressiveDialog
import com.s2by.files.ui.expressive.ExpressiveEmptyState
import com.s2by.files.ui.expressive.HeroShapes
import com.s2by.files.ui.isolated
import com.s2by.files.ui.theme.GlassDropdownMenu
import com.s2by.files.ui.theme.glassBlur
import com.s2by.files.ui.theme.glassTopBarColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
    root: String,
    onBack: () -> Unit,
    onOpenItem: (FileItem) -> Unit,
    vm: DuplicatesViewModel = viewModel(),
) {
    LaunchedEffect(root) { vm.initRoot(root) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val shown = remember(ui.groups, ui.sort) { sortGroups(ui.groups, ui.sort) }

    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = glassTopBarColors(),
                modifier = Modifier.glassBlur(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                title = {
                    Column {
                        Text(stringResource(R.string.dup_title))
                        Text(
                            if (ui.groups.isNotEmpty()) {
                                stringResource(R.string.dup_summary, ui.groups.size, Formatters.size(ui.reclaimable))
                            } else {
                                ui.root
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    if (ui.groups.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.common_more))
                            }
                            GlassDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.dup_keep_oldest)) },
                                    onClick = { menu = false; vm.selectAllBut(DupKeep.OLDEST) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.dup_keep_newest)) },
                                    onClick = { menu = false; vm.selectAllBut(DupKeep.NEWEST) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.dup_keep_shortest_path)) },
                                    onClick = { menu = false; vm.selectAllBut(DupKeep.SHORTEST_PATH) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.dup_keep_shortest_name)) },
                                    onClick = { menu = false; vm.selectAllBut(DupKeep.SHORTEST_NAME) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.dup_tick_copies)) },
                                    onClick = { menu = false; vm.selectCopyNames() },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.dup_invert)) },
                                    onClick = { menu = false; vm.invertSelection() },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.common_clear_selection)) },
                                    onClick = { menu = false; vm.clearSelection() },
                                )
                                HorizontalDivider()
                                listOf(
                                    DupSort.WASTED to R.string.dup_sort_wasted,
                                    DupSort.SIZE to R.string.dup_sort_size,
                                    DupSort.COPIES to R.string.dup_sort_copies,
                                    DupSort.NAME to R.string.dup_sort_name,
                                ).forEach { (mode, label) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(label)) },
                                        trailingIcon = { if (ui.sort == mode) Icon(Icons.Rounded.Check, contentDescription = null) },
                                        onClick = { menu = false; vm.setSort(mode) },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (ui.selected.isNotEmpty()) {
                BottomAppBar {
                    IconButton(onClick = vm::clearSelection) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_clear_selection))
                    }
                    Text(
                        stringResource(R.string.dup_selected, ui.selected.size, Formatters.size(ui.selectedSize)),
                        Modifier.weight(1f),
                    )
                    TextButton(onClick = { confirm = true }) {
                        Icon(Icons.Rounded.DeleteSweep, null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            stringResource(R.string.dup_to_bin),
                            Modifier.padding(start = 6.dp),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilterChip(
                    selected = ui.includeHidden,
                    onClick = { vm.setIncludeHidden(!ui.includeHidden) },
                    enabled = !ui.running,
                    label = { Text(stringResource(R.string.search_hidden)) },
                )
                if (ui.running) {
                    OutlinedButton(onClick = vm::stop, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Text(stringResource(R.string.common_stop))
                    }
                } else {
                    Button(onClick = vm::start, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                        Text(stringResource(R.string.dup_find))
                    }
                }
            }
            if (ui.running) {
                Text(
                    if (ui.fraction < 0f) stringResource(R.string.dup_scanning, ui.scanned)
                    else stringResource(R.string.dup_comparing, ui.hashing),
                    Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (ui.fraction < 0f) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                else LinearProgressIndicator(progress = { ui.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
            HorizontalDivider(Modifier.padding(top = 4.dp))
            when {
                ui.finished && ui.groups.isEmpty() -> ExpressiveEmptyState(
                    stringResource(R.string.dup_none),
                    Modifier.fillMaxSize().padding(24.dp),
                    icon = Icons.Rounded.ContentCopy,
                    tone = ArtTone.SECONDARY,
                    body = stringResource(R.string.dup_none_body),
                    maxHero = 136.dp,
                )
                ui.groups.isEmpty() && !ui.running -> Text(
                    stringResource(R.string.dup_intro),
                    Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    shown.forEach { g ->
                        item(key = "h:" + g.files.first().path) {
                            Text(
                                stringResource(R.string.dup_group, g.files.size, Formatters.size(g.size)),
                                Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(g.files, key = { it.path }) { f ->
                            DuplicateRow(
                                item = f,
                                selected = f.path in ui.selected,
                                onToggle = { vm.toggle(f) },
                                onOpen = { onOpenItem(f) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirm) {
        ExpressiveDialog(
            onDismissRequest = { confirm = false },
            title = stringResource(R.string.dup_to_bin),
            icon = Icons.Rounded.DeleteSweep,
            tone = ArtTone.ERROR,
            shapes = HeroShapes.danger,
            text = {
                Column {
                    Text(stringResource(R.string.dup_confirm, ui.selected.size, Formatters.size(ui.selectedSize)))
                    val emptied = ui.emptiedGroups
                    if (emptied > 0) {
                        Text(
                            pluralStringResource(R.plurals.dup_confirm_empty, emptied, emptied),
                            Modifier.padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { confirm = false; vm.deleteSelected() }) {
                    Text(stringResource(R.string.dup_to_bin), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    ui.task?.let { TaskOverlay(it) }
}

@Composable
private fun DuplicateRow(item: FileItem, selected: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        ),
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onToggle),
        leadingContent = {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Rounded.Check else FileKinds.of(item).icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        headlineContent = { Text(isolated(item.name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                Text(
                    item.parentPath ?: item.path,
                    style = MaterialTheme.typography.bodySmall.asPath(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(Formatters.date(item.lastModified), style = MaterialTheme.typography.bodySmall)
            }
        },
        trailingContent = {
            IconButton(onClick = onOpen) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = stringResource(R.string.common_open))
            }
        },
    )
}
