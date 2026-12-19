package com.s2by.files.ui.home

import android.content.pm.ApplicationInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil3.compose.AsyncImage
import com.s2by.files.core.model.FileItem
import com.s2by.files.core.trash.RecycleBin
import com.s2by.files.core.util.IntentUtils
import com.s2by.files.ui.Icon
import com.s2by.files.ui.theme.GlassDropdownMenu
import com.s2by.files.ui.theme.prewarmMenuBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

private class InstalledApp(
    val label: String,
    val pkg: String,
    val version: String,
    val installed: Long,
    val updated: Long,
    val bytes: Long,
    val apk: String,
    val system: Boolean,
)

/** One row on a category page: either a file or an installed app. */
private class Entry(
    val key: String,
    val title: String,
    val subtitle: String,
    val meta: String,
    val size: Long,
    val app: InstalledApp?,
    val file: ScanFile?,
)

private enum class FileAction { OPEN, OPEN_WITH, SHARE, FOLDER, PROPS, TRASH }
private enum class AppAction { OPEN, INFO, SHARE, BACKUP, UNINSTALL, PROPS }

private val CAT_PICTURE_EXT = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif", "mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v")

private val DOC_GROUPS = listOf(
    "PDF" to setOf("pdf"),
    "Word" to setOf("doc", "docx", "odt", "rtf"),
    "Sheets" to setOf("xls", "xlsx", "ods", "csv"),
    "Slides" to setOf("ppt", "pptx", "odp"),
    "Text" to setOf("txt", "md"),
    "Books" to setOf("epub"),
)

private fun loadApps(context: Context): List<InstalledApp> = runCatching {
    val pm = context.packageManager
    pm.getInstalledPackages(0).mapNotNull { p ->
        val ai = p.applicationInfo ?: return@mapNotNull null
        val splits = ai.splitSourceDirs?.sumOf { File(it).length() } ?: 0L
        InstalledApp(
            label = ai.loadLabel(pm).toString(),
            pkg = p.packageName,
            version = p.versionName.orEmpty(),
            installed = p.firstInstallTime,
            updated = p.lastUpdateTime,
            bytes = File(ai.sourceDir).length() + splits,
            apk = ai.sourceDir,
            system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
        )
    }
}.getOrDefault(emptyList())

private fun sortScan(f: List<ScanFile>, mode: Int): List<ScanFile> = when (mode) {
    1 -> f.sortedBy { it.modified }
    2 -> f.sortedByDescending { it.size }
    3 -> f.sortedBy { File(it.path).name.lowercase() }
    else -> f.sortedByDescending { it.modified }
}

private fun exportApk(app: InstalledApp, dir: File): File? = runCatching {
    dir.mkdirs()
    val name = (app.label + "_" + app.version).replace(Regex("[^A-Za-z0-9._ -]"), "_")
    val out = File(dir, "$name.apk")
    File(app.apk).inputStream().use { i -> out.outputStream().use { o -> i.copyTo(o) } }
    out
}.getOrNull()

/**
 * A category page from the Home "categories" card: every file of one kind, or for APKs every installed app too.
 * Three views (list, compact, grid), names wrap, and a menu on the page and on every row.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    kind: HomeKind,
    rootPath: String,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val prefs = remember { context.getSharedPreferences("home_card", Context.MODE_PRIVATE) }

    var reload by remember { mutableIntStateOf(0) }
    var view by remember { mutableIntStateOf(prefs.getInt("catView_" + kind.name, if (kind == HomeKind.IMAGES || kind == HomeKind.VIDEOS) 2 else 0)) }
    var sort by remember { mutableIntStateOf(prefs.getInt("catSort_" + kind.name, 0)) }
    var appSort by remember { mutableIntStateOf(0) }
    var chip by remember { mutableStateOf(if (kind == HomeKind.APKS) "all" else "") }
    var menu by remember { mutableStateOf(false) }
    var removed by remember { mutableStateOf(setOf<String>()) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var props by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(searching) { if (searching) runCatching { focus.requestFocus() } }

    fun closeSearch() { searching = false; query = "" }
    BackHandler { if (selected.isNotEmpty()) selected = emptySet() else if (searching) closeSearch() else onBack() }

    val files by produceState<List<ScanFile>?>(null, kind, reload) {
        value = null
        value = withContext(Dispatchers.IO) { HomeData.category(context, kind) }
    }
    val apps by produceState<List<InstalledApp>?>(null, kind, reload) {
        value = if (kind == HomeKind.APKS) withContext(Dispatchers.IO) { loadApps(context) } else emptyList()
    }

    val showApps = kind == HomeKind.APKS && chip != "apk"
    val loading = if (showApps) apps == null else files == null
    val dateFmt = remember { android.text.format.DateFormat.getMediumDateFormat(context) }
    fun date(ms: Long) = dateFmt.format(Date(ms))

    val chips: List<Pair<String, String>> = remember(kind, files, apps, removed) {
        when (kind) {
            HomeKind.APKS -> {
                val a = apps ?: emptyList()
                val f = (files ?: emptyList()).count { it.path !in removed }
                listOf(
                    "All ${a.size}" to "all",
                    "User ${a.count { !it.system }}" to "user",
                    "System ${a.count { it.system }}" to "system",
                    "APK files $f" to "apk",
                )
            }
            HomeKind.DOCS -> {
                val all = (files ?: emptyList()).filter { it.path !in removed }
                val counts = DOC_GROUPS.map { (n, ex) -> Triple(n, ex, all.count { File(it.path).extension.lowercase() in ex }) }.filter { it.third > 0 }
                listOf("All ${all.size}" to "") + counts.map { "${it.first} ${it.third}" to it.first }
            }
            HomeKind.RECENT -> listOf("All" to "")
            else -> {
                val all = (files ?: emptyList()).filter { it.path !in removed }
                val top = all.groupingBy { File(it.path).parent.orEmpty() }.eachCount().entries.sortedByDescending { it.value }.take(8)
                if (top.size < 2) listOf("All" to "") else listOf("All ${all.size}" to "") + top.map { "${File(it.key).name} ${it.value}" to it.key }
            }
        }
    }

    val entries: List<Entry> = remember(kind, files, apps, removed, chip, sort, appSort, showApps, query) {
        val built: List<Entry> = if (showApps) {
            val a = (apps ?: emptyList()).filter { chip == "all" || (chip == "user" && !it.system) || (chip == "system" && it.system) }
            val s = when (appSort) {
                1 -> a.sortedByDescending { it.bytes }
                2 -> a.sortedByDescending { it.installed }
                3 -> a.sortedByDescending { it.updated }
                else -> a.sortedBy { it.label.lowercase() }
            }
            s.map { Entry("app:" + it.pkg, it.label, it.pkg, "v${it.version}  ·  ${date(it.updated)}", it.bytes, it, null) }
        } else {
            val all = (files ?: emptyList()).filter { it.path !in removed }
            val f = when {
                chip.isEmpty() || chip == "apk" -> all
                kind == HomeKind.DOCS -> {
                    val ex = DOC_GROUPS.firstOrNull { it.first == chip }?.second ?: emptySet()
                    all.filter { File(it.path).extension.lowercase() in ex }
                }
                else -> all.filter { File(it.path).parent == chip }
            }
            val base = if (kind == HomeKind.APKS) f.filter { File(it.path).extension.equals("apk", true) } else f
            sortScan(base, sort).map {
                val file = File(it.path)
                Entry(it.path, file.name, file.parent.orEmpty().removePrefix(rootPath).ifEmpty { "/" }, date(it.modified), it.size, null, it)
            }
        }
        val q = query.trim()
        if (q.isEmpty()) built else built.filter { it.title.contains(q, true) || it.subtitle.contains(q, true) }
    }

    val sizeOf = remember(files, apps) {
        HashMap<String, Long>().also { m ->
            files?.forEach { m[it.path] = it.size }
            apps?.forEach { m["app:" + it.pkg] = it.bytes }
        }
    }
    val selectedBytes = selected.sumOf { sizeOf[it] ?: 0L }
    val folderPath = kind.folder?.let { File(rootPath, it) }?.takeIf { it.isDirectory }?.path

    fun setView(v: Int) { view = v; prefs.edit().putInt("catView_" + kind.name, v).apply() }
    fun setSort(s: Int) {
        if (showApps) appSort = s else { sort = s; prefs.edit().putInt("catSort_" + kind.name, s).apply() }
    }
    fun toast(m: String) { Toast.makeText(context, m, Toast.LENGTH_SHORT).show() }

    fun trash(paths: List<String>) {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { RecycleBin.forStorage(rootPath).moveToTrash(paths.map { FileItem.of(File(it)) }).collect { } }
            }
            removed = removed + paths
            selected = selected - paths.toSet()
            ScanState.invalidate()
        }
    }

    fun fileAction(a: FileAction, f: ScanFile) {
        val file = File(f.path)
        when (a) {
            FileAction.OPEN -> onOpenFile(FileItem.of(file))
            FileAction.OPEN_WITH -> runCatching { IntentUtils.openWith(context, FileItem.of(file)) }
            FileAction.SHARE -> runCatching { IntentUtils.share(context, listOf(FileItem.of(file))) }
            FileAction.FOLDER -> onOpenFolder(file.parent ?: f.path)
            FileAction.PROPS -> props = listOf(
                "Name" to file.name,
                "Folder" to file.parent.orEmpty(),
                "Size" to "${Formatter.formatShortFileSize(context, f.size)} (${f.size} bytes)",
                "Modified" to date(f.modified),
            )
            FileAction.TRASH -> trash(listOf(f.path))
        }
    }

    fun appAction(a: AppAction, app: InstalledApp) {
        when (a) {
            AppAction.OPEN -> context.packageManager.getLaunchIntentForPackage(app.pkg)?.let {
                runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            AppAction.INFO -> runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            AppAction.SHARE -> scope.launch {
                val out = withContext(Dispatchers.IO) { exportApk(app, File(context.cacheDir, "apk-share")) }
                if (out == null) toast("Could not read the APK") else runCatching { IntentUtils.share(context, listOf(FileItem.of(out))) }
            }
            AppAction.BACKUP -> scope.launch {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AppBackups")
                val out = withContext(Dispatchers.IO) { exportApk(app, dir) }
                toast(if (out == null) "Backup failed" else "Saved to Download/AppBackups")
            }
            AppAction.UNINSTALL -> runCatching {
                context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            AppAction.PROPS -> props = listOf(
                "Name" to app.label,
                "Package" to app.pkg,
                "Version" to app.version,
                "Size" to Formatter.formatShortFileSize(context, app.bytes),
                "Installed" to date(app.installed),
                "Updated" to date(app.updated),
                "Type" to if (app.system) "System app" else "User app",
                "APK" to app.apk,
            )
        }
    }

    val subtitle = "${entries.size} ${if (showApps) "apps" else "files"}  ·  ${Formatter.formatShortFileSize(context, entries.sumOf { it.size })}"
    val selecting = selected.isNotEmpty()

    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (selecting) selected = emptySet() else if (searching) closeSearch() else onBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                if (searching) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Search ${kind.label.lowercase()}") },
                        trailingIcon = {
                            IconButton(onClick = { if (query.isEmpty()) closeSearch() else query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.weight(1f).focusRequester(focus),
                    )
                } else {
                    Column(Modifier.weight(1f)) {
                        Text(kind.label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (loading) "Loading\u2026" else subtitle, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                    IconButton(onClick = { searching = true }) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.prewarmMenuBlur()) { Icon(Icons.Rounded.MoreVert, contentDescription = "More") }
                    GlassDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        MenuHeader("View")
                        listOf("List", "Compact", "Grid").forEachIndexed { i, label ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = { setView(i); menu = false },
                                leadingIcon = if (view == i) ({ Icon(Icons.Rounded.Check, contentDescription = null) }) else null,
                            )
                        }
                        HorizontalDivider()
                        MenuHeader("Sort by")
                        val labels = if (showApps) listOf("Name", "Size", "Newly installed", "Recently updated") else listOf("Newest", "Oldest", "Largest", "Name")
                        val current = if (showApps) appSort else sort
                        labels.forEachIndexed { i, label ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = { setSort(i); menu = false },
                                leadingIcon = if (current == i) ({ Icon(Icons.Rounded.Check, contentDescription = null) }) else null,
                            )
                        }
                        HorizontalDivider()
                        if (entries.isNotEmpty()) DropdownMenuItem(
                            text = { Text(if (selected.size >= entries.size) "Clear selection" else "Select all") },
                            onClick = {
                                selected = if (selected.size >= entries.size) emptySet() else entries.map { it.key }.toSet()
                                menu = false
                            },
                        )
                        if (folderPath != null) DropdownMenuItem(
                            text = { Text("Open ${kind.folder} folder") },
                            onClick = { menu = false; onOpenFolder(folderPath) },
                        )
                        DropdownMenuItem(text = { Text("Refresh") }, onClick = { menu = false; reload++ })
                    }
                }
            }

            if (chips.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(chips, key = { it.second }) { (label, key) ->
                        FilterChip(
                            selected = chip == key,
                            onClick = { chip = key; selected = emptySet() },
                            label = { Text(label) },
                        )
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    entries.isEmpty() -> Text(if (query.isNotBlank()) "No matches" else "Nothing here", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
                    else -> {
                        val item: @Composable (Entry) -> Unit = { e ->
                            EntryItem(
                                e = e, kind = kind, view = view,
                                checked = e.key in selected, selecting = selecting,
                                sizeText = Formatter.formatShortFileSize(context, e.size),
                                onToggle = { selected = if (e.key in selected) selected - e.key else selected + e.key },
                                onFileAction = { a, f -> fileAction(a, f) },
                                onAppAction = { a, app -> appAction(a, app) },
                            )
                        }
                        if (view == 2) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(104.dp),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            ) { items(entries, key = { it.key }) { e -> item(e) } }
                        } else {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                items(entries, key = { it.key }) { e -> item(e) }
                            }
                        }
                    }
                }
            }

            if (selecting) {
                Row(
                    Modifier.fillMaxWidth().background(cs.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "${selected.size}  ·  ${Formatter.formatShortFileSize(context, selectedBytes)}",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        if (showApps) {
                            val picked = (apps ?: emptyList()).filter { ("app:" + it.pkg) in selected }
                            scope.launch {
                                val outs = withContext(Dispatchers.IO) { picked.mapNotNull { exportApk(it, File(context.cacheDir, "apk-share")) } }
                                if (outs.isEmpty()) toast("Could not read the APKs") else runCatching { IntentUtils.share(context, outs.map { FileItem.of(it) }) }
                            }
                        } else {
                            runCatching { IntentUtils.share(context, selected.map { FileItem.of(File(it)) }) }
                        }
                    }) { Icon(Icons.Rounded.Share, contentDescription = "Share") }
                    TextButton(onClick = { selected = emptySet() }) { Text("Clear") }
                    if (showApps) {
                        TextButton(onClick = {
                            val picked = (apps ?: emptyList()).filter { ("app:" + it.pkg) in selected }
                            scope.launch {
                                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "AppBackups")
                                val n = withContext(Dispatchers.IO) { picked.count { exportApk(it, dir) != null } }
                                toast("Saved $n to Download/AppBackups")
                                selected = emptySet()
                            }
                        }) { Text("Backup") }
                        Button(onClick = {
                            val picked = (apps ?: emptyList()).filter { ("app:" + it.pkg) in selected && !it.system }
                            picked.forEach { appAction(AppAction.UNINSTALL, it) }
                            selected = emptySet()
                        }) { Text("Uninstall") }
                    } else {
                        Button(onClick = { trash(selected.toList()) }) { Text("Move to trash") }
                    }
                }
            }
        }
    }

    props?.let { rows ->
        AlertDialog(
            onDismissRequest = { props = null },
            confirmButton = { TextButton(onClick = { props = null }) { Text("Close") } },
            title = { Text("Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { (k, v) ->
                        Column {
                            Text(k, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                            Text(v, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryItem(
    e: Entry,
    kind: HomeKind,
    view: Int,
    checked: Boolean,
    selecting: Boolean,
    sizeText: String,
    onToggle: () -> Unit,
    onFileAction: (FileAction, ScanFile) -> Unit,
    onAppAction: (AppAction, InstalledApp) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val tint = if (checked) cs.primary.copy(alpha = 0.16f) else Color.Transparent
    val click: () -> Unit = {
        val f = e.file
        if (f != null) {
            if (selecting) onToggle() else onFileAction(FileAction.OPEN, f)
        } else {
            if (selecting) onToggle() else { menu = true }
        }
    }
    val longClick: () -> Unit = { onToggle() }

    @Composable
    fun Dots(boxSize: Dp, iconSize: Dp) {
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(boxSize).prewarmMenuBlur()) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = cs.onSurfaceVariant, modifier = Modifier.size(iconSize))
            }
            EntryMenu(menu, { menu = false }, e, onFileAction, onAppAction)
        }
    }

    if (view == 2) {
        Column(
            Modifier.fillMaxWidth().padding(2.dp).clip(shape).background(tint)
                .combinedClickable(onClick = click, onLongClick = longClick).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(cs.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                EntryIcon(e, kind, 52.dp)
                if (checked) Box(Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp).clip(RoundedCornerShape(11.dp)).background(cs.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
            Row(verticalAlignment = Alignment.Top) {
                Text(e.title, style = MaterialTheme.typography.labelMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(top = 6.dp, start = 2.dp))
                Dots(30.dp, 18.dp)
            }
            Text(sizeText, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        return
    }

    val compact = view == 1
    Row(
        Modifier.fillMaxWidth().clip(shape).background(tint)
            .combinedClickable(onClick = click, onLongClick = longClick)
            .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) Checkbox(checked = checked, onCheckedChange = { onToggle() })
        val box = if (compact) 34.dp else 46.dp
        Box(Modifier.size(box).clip(RoundedCornerShape(10.dp)).background(cs.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            EntryIcon(e, kind, if (compact) 24.dp else 32.dp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                e.title,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                maxLines = if (compact) 1 else 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                Text(e.subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("$sizeText  ·  ${e.meta}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
        if (compact) Text(sizeText, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        Dots(40.dp, 22.dp)
    }
}

@Composable
private fun EntryMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    e: Entry,
    onFileAction: (FileAction, ScanFile) -> Unit,
    onAppAction: (AppAction, InstalledApp) -> Unit,
) {
    val context = LocalContext.current
    GlassDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val app = e.app
        val file = e.file
        if (app != null) {
            fun item(label: String, a: AppAction) = label to a
            val canOpen = remember(app.pkg) { context.packageManager.getLaunchIntentForPackage(app.pkg) != null }
            val rows = buildList {
                if (canOpen) add(item("Open", AppAction.OPEN))
                add(item("App info", AppAction.INFO))
                add(item("Share APK", AppAction.SHARE))
                add(item("Backup APK", AppAction.BACKUP))
                if (!app.system) add(item("Uninstall", AppAction.UNINSTALL))
                add(item("Properties", AppAction.PROPS))
            }
            rows.forEach { (label, a) -> DropdownMenuItem(text = { Text(label) }, onClick = { onDismiss(); onAppAction(a, app) }) }
        } else if (file != null) {
            listOf(
                "Open" to FileAction.OPEN,
                "Open with" to FileAction.OPEN_WITH,
                "Share" to FileAction.SHARE,
                "Show in folder" to FileAction.FOLDER,
                "Properties" to FileAction.PROPS,
                "Move to trash" to FileAction.TRASH,
            ).forEach { (label, a) -> DropdownMenuItem(text = { Text(label) }, onClick = { onDismiss(); onFileAction(a, file) }) }
        }
    }
}

@Composable
private fun EntryIcon(e: Entry, kind: HomeKind, iconSize: Dp) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val app = e.app
    val file = e.file
    if (app != null) {
        val bmp by produceState<ImageBitmap?>(null, app.pkg) {
            value = withContext(Dispatchers.IO) {
                runCatching { context.packageManager.getApplicationIcon(app.pkg).toBitmap(112, 112).asImageBitmap() }.getOrNull()
            }
        }
        val b = bmp
        if (b != null) Image(b, contentDescription = null, modifier = Modifier.size(iconSize))
        else Icon(Icons.Rounded.Android, contentDescription = null, tint = cs.primary, modifier = Modifier.size(iconSize))
        return
    }
    if (file == null) return
    val f = File(file.path)
    val ext = f.extension.lowercase()
    if (ext in CAT_PICTURE_EXT) {
        // Small, still thumbnails only: decoding every GIF as an animation at full size ran the app out of memory.
        val req = remember(file.path) {
            val b = coil3.request.ImageRequest.Builder(context).data(f).size(coil3.size.Size(256, 256))
            if (ext == "gif" || ext == "webp") b.decoderFactory(coil3.decode.BitmapFactoryDecoder.Factory())
            b.build()
        }
        AsyncImage(model = req, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    } else {
        val icon = when {
            ext == "apk" -> Icons.Rounded.Android
            kind == HomeKind.MUSIC -> Icons.Rounded.MusicNote
            kind == HomeKind.VIDEOS -> Icons.Rounded.Movie
            else -> Icons.Rounded.Description
        }
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(iconSize))
    }
}
