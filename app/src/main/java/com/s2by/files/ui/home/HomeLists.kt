package com.s2by.files.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.s2by.files.core.model.FileItem
import com.s2by.files.core.trash.RecycleBin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** What a list screen shows. Exactly one of files, groups, apps or folders is used. */
class ListSpec(
    val title: String,
    val files: List<ScanFile> = emptyList(),
    val groups: List<List<ScanFile>>? = null,
    val apps: List<AppSize>? = null,
    val folders: List<String>? = null,
    val count: Int? = null,
    val totalBytes: Long? = null,
    val note: String? = null,
    /** The folder this kind of file usually lives in; shows an open-folder button. */
    val folder: String? = null,
    /** Shows a sort menu. */
    val sortable: Boolean = false,
)

/** A set of paths that is cheap to test and change for tens of thousands of files, and still updates the screen. */
private class PathSet {
    private val items = HashSet<String>()
    private var version by mutableIntStateOf(0)
    val stamp: Int get() = version
    val size: Int get() { version; return items.size }
    fun isNotEmpty(): Boolean { version; return items.isNotEmpty() }
    operator fun contains(p: String): Boolean { version; return p in items }
    fun add(p: String) { if (items.add(p)) version++ }
    fun remove(p: String) { if (items.remove(p)) version++ }
    fun addAll(c: Collection<String>) { items.addAll(c); version++ }
    fun clear() { if (items.isNotEmpty()) { items.clear(); version++ } }
    fun toList(): List<String> { version; return items.toList() }
    fun sumOf(f: (String) -> Long): Long { version; var t = 0L; for (p in items) t += f(p); return t }
}

private fun sortFiles(f: List<ScanFile>, mode: Int): List<ScanFile> = when (mode) {
    1 -> f.sortedBy { it.modified }
    2 -> f.sortedByDescending { it.size }
    3 -> f.sortedBy { File(it.path).name.lowercase() }
    else -> f.sortedByDescending { it.modified }
}


private val PICTURE_EXT = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif", "mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v")

fun categorySpec(i: Int, r: ScanResult?): ListSpec {
    val label = HOME_CATS[i].label
    if (r == null) return ListSpec(label, note = "Still scanning, try again in a moment.")
    return when {
        i == 4 && r.appList != null -> ListSpec("Apps", apps = r.appList, count = r.appList.size, totalBytes = r.sizes[4])
        i == 4 -> ListSpec("Apps", files = r.files[4], count = r.counts[4], totalBytes = r.sizes[4], note = "These are APK files. For installed app sizes, allow usage access in Settings, Home screen.")
        i == 5 -> ListSpec("Other files", files = r.files[5], count = r.counts[5], totalBytes = null)
        else -> ListSpec(label, files = r.files[i], count = r.counts[i], totalBytes = r.sizes[i])
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeListScreen(
    spec: ListSpec,
    rootPath: String,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val removed = remember { PathSet() }
    val selected = remember { PathSet() }
    var sort by remember { mutableIntStateOf(0) }
    var sortMenu by remember { mutableStateOf(false) }
    BackHandler { if (selected.isNotEmpty()) selected.clear() else onBack() }

    val base = remember(spec, sort) { if (spec.sortable) sortFiles(spec.files, sort) else spec.files }
    val files = remember(base, removed.stamp) { base.filter { it.path !in removed } }
    val groups = spec.groups?.map { g -> g.filter { it.path !in removed } }?.filter { it.size >= 2 }
    val folders = spec.folders?.filter { it !in removed }
    val sizeOf = remember(spec) {
        HashMap<String, Long>().also { m ->
            spec.files.forEach { m[it.path] = it.size }
            spec.groups?.forEach { g -> g.forEach { m[it.path] = it.size } }
        }
    }
    val plain = groups == null && folders == null && spec.apps == null
    val selectedBytes = selected.sumOf { sizeOf[it] ?: 0L }

    fun toggle(path: String) { if (path in selected) selected.remove(path) else selected.add(path) }

    fun deleteSelected() {
        val paths = selected.toList()
        scope.launch {
            withContext(Dispatchers.IO) {
                if (spec.folders != null) {
                    paths.forEach { File(it).delete() }
                } else {
                    RecycleBin.forStorage(rootPath).moveToTrash(paths.map { FileItem.of(File(it)) }).collect { }
                }
            }
            removed.addAll(paths)
            selected.clear()
            ScanState.invalidate()
        }
    }

    val shownCount = when {
        groups != null -> groups.sumOf { it.size }
        folders != null -> folders.size
        spec.apps != null -> spec.apps.size
        else -> files.size
    }
    val subtitle = buildList {
        add("${spec.count ?: shownCount} ${if (spec.folders != null) "folders" else if (spec.apps != null) "apps" else "files"}")
        spec.totalBytes?.let { add(Formatter.formatShortFileSize(context, it)) }
        if (spec.files.size >= 300 && spec.count != null && spec.count > 300) add("biggest 300 shown")
    }.joinToString("  ·  ")

    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (selected.isNotEmpty()) selected.clear() else onBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(Modifier.weight(1f)) {
                    Text(spec.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
                if (plain && files.isNotEmpty()) {
                    IconButton(onClick = {
                        if (selected.size >= files.size) selected.clear() else selected.addAll(files.map { it.path })
                    }) { Icon(Icons.Rounded.SelectAll, contentDescription = "Select all") }
                    if (spec.sortable) Box {
                        IconButton(onClick = { sortMenu = true }) { Icon(Icons.Rounded.SortByAlpha, contentDescription = "Sort") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            listOf("Newest", "Oldest", "Largest", "Name").forEachIndexed { i, label ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = { sort = i; sortMenu = false },
                                    leadingIcon = if (sort == i) ({ Icon(Icons.Rounded.Check, contentDescription = null) }) else null,
                                )
                            }
                        }
                    }
                    spec.folder?.let { dir ->
                        IconButton(onClick = { onOpenFolder(dir) }) { Icon(Icons.Rounded.FolderOpen, contentDescription = "Open folder") }
                    }
                }
                if (groups != null) TextButton(onClick = {
                    selected.clear()
                    // Keep the oldest copy of every file, select the rest.
                    groups.forEach { g -> g.drop(1).forEach { selected.add(it.path) } }
                }) { Text("Keep one") }
            }
            spec.note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }
            LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                when {
                    spec.apps != null -> items(spec.apps, key = { it.pkg }) { app ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }.padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(Formatter.formatShortFileSize(context, app.bytes), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        }
                    }
                    folders != null -> items(folders, key = { it }) { path ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { if (selected.isNotEmpty()) toggle(path) else onOpenFolder(File(path).parent ?: path) },
                                    onLongClick = { toggle(path) },
                                ).padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = path in selected, onCheckedChange = { toggle(path) })
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = cs.primary, modifier = Modifier.padding(horizontal = 8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(File(path).name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(File(path).parent.orEmpty().removePrefix(rootPath), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    groups != null -> groups.forEach { g ->
                        item(key = "g-" + g[0].path) {
                            Text(
                                "${g.size} copies  ·  ${Formatter.formatShortFileSize(context, g[0].size)} each",
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary,
                                modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 4.dp),
                            )
                        }
                        items(g, key = { it.path }) { f -> FileRow(f, f.path in selected, selected.isNotEmpty(), rootPath, { toggle(f.path) }, onOpenFile, onOpenFolder) }
                    }
                    else -> items(files, key = { it.path }) { f -> FileRow(f, f.path in selected, selected.isNotEmpty(), rootPath, { toggle(f.path) }, onOpenFile, onOpenFolder) }
                }
            }
            if (selected.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().background(cs.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        if (spec.folders != null) "${selected.size} selected" else "${selected.size} selected  ·  ${Formatter.formatShortFileSize(context, selectedBytes)}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (plain) TextButton(onClick = { selected.addAll(files.map { it.path }) }) { Text("All") }
                    TextButton(onClick = { selected.clear() }) { Text("Clear") }
                    Button(onClick = { deleteSelected() }) { Text(if (spec.folders != null) "Delete" else "Move to trash") }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    f: ScanFile,
    checked: Boolean,
    selecting: Boolean,
    rootPath: String,
    onToggle: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val file = File(f.path)
    val picture = file.extension.lowercase() in PICTURE_EXT
    // Small, still thumbnails only. Decoding every GIF as an animation, at full size, ran the app out of memory.
    val thumb = remember(f.path) {
        val b = coil3.request.ImageRequest.Builder(context).data(file).size(coil3.size.Size(160, 160))
        if (file.extension.lowercase().let { it == "gif" || it == "webp" }) b.decoderFactory(coil3.decode.BitmapFactoryDecoder.Factory())
        b.build()
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = { if (selecting) onToggle() else onOpenFile(FileItem.of(file)) },
                onLongClick = onToggle,
            ).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(cs.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            if (picture) AsyncImage(model = thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Rounded.Description, contentDescription = null, tint = cs.primary)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(file.parent.orEmpty().removePrefix(rootPath).ifEmpty { "/" }, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(Formatter.formatShortFileSize(context, f.size), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        IconButton(onClick = { onOpenFolder(file.parent ?: f.path) }) {
            Icon(Icons.Rounded.Folder, contentDescription = "Show in folder", tint = cs.onSurfaceVariant)
        }
    }
}

private class CleanupRowData(val icon: ImageVector, val label: String, val detail: String, val spec: ListSpec, val enabled: Boolean)

/** Card: what could be cleared, from the last scan. */
@Composable
fun CleanupCard(r: ScanResult?, scanning: Boolean, onScan: () -> Unit, onOpen: (ListSpec) -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    fun size(b: Long) = Formatter.formatShortFileSize(context, b)
    GlassCard(Modifier.fillMaxWidth(), radius = HomeConfig.radius("cleanup").dp, look = "cleanup") {
        CardTitle("Cleanup", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        if (r == null) {
            Text(
                if (scanning) "Scanning your storage\u2026" else "Finds large files, old downloads, duplicates and empty folders.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            )
            Button(onClick = onScan, enabled = !scanning, modifier = Modifier.padding(start = 20.dp, bottom = 16.dp)) {
                Text(if (scanning) "Scanning\u2026" else "Scan")
            }
        } else {
            val potential = r.dupExtra + r.oldTotal
            Text(
                if (potential > 0L) "Up to ${size(potential)} can go" else "Nothing obvious to clear",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            )
            val rows = listOf(
                CleanupRowData(Icons.Rounded.Storage, "Large files", "${r.largeCount}  ·  ${size(r.largeTotal)}",
                    ListSpec("Large files (100 MB+)", files = r.large, count = r.largeCount, totalBytes = r.largeTotal), r.largeCount > 0),
                CleanupRowData(Icons.Rounded.Download, "Old downloads", "${r.oldCount}  ·  ${size(r.oldTotal)}",
                    ListSpec("Old downloads (30+ days)", files = r.oldDownloads, count = r.oldCount, totalBytes = r.oldTotal), r.oldCount > 0),
                CleanupRowData(Icons.Rounded.ContentCopy, "Duplicates", "${r.duplicates.size} sets  ·  ${size(r.dupExtra)}",
                    ListSpec("Duplicates", groups = r.duplicates, count = r.duplicates.sumOf { it.size }, totalBytes = r.dupExtra,
                        note = "Same size and same start and end. \"Keep one\" selects every copy except the oldest."), r.duplicates.isNotEmpty()),
                CleanupRowData(Icons.Rounded.FolderOpen, "Empty folders", "${r.emptyFolders.size}",
                    ListSpec("Empty folders", folders = r.emptyFolders, count = r.emptyFolders.size), r.emptyFolders.isNotEmpty()),
            )
            Column(Modifier.padding(bottom = 10.dp)) {
                for (row in rows) {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = row.enabled) { onOpen(row.spec) }.padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(row.icon, contentDescription = null, tint = if (row.enabled) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.5f))
                        Text(row.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(row.detail, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    }
                }
                TextButton(onClick = onScan, enabled = !scanning, modifier = Modifier.padding(start = 12.dp)) {
                    Text(if (scanning) "Scanning\u2026" else "Scan again")
                }
            }
        }
    }
}
