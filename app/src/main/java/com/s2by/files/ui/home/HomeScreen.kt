package com.s2by.files.ui.home

import android.app.Activity
import android.os.StatFs
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.s2by.files.core.bookmarks.BookmarkRepository
import com.s2by.files.core.model.FileItem
import com.s2by.files.core.trash.RecycleBin
import com.s2by.files.ui.theme.GlassKind
import com.s2by.files.ui.theme.glassBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private class QuickItem(val label: String, val icon: ImageVector, val folder: String)

private val QUICK_ACCESS = listOf(
    QuickItem("Downloads", Icons.Rounded.Download, "Download"),
    QuickItem("Images", Icons.Rounded.Image, "Pictures"),
    QuickItem("Camera", Icons.Rounded.CameraAlt, "DCIM"),
    QuickItem("Movies", Icons.Rounded.Movie, "Movies"),
    QuickItem("Music", Icons.Rounded.MusicNote, "Music"),
    QuickItem("Documents", Icons.Rounded.Description, "Documents"),
)

/** The home dashboard: storage ring, quick folders, recent files, favorites, biggest files and trash. */
@Composable
fun HomeScreen(
    rootPath: String,
    backEnabled: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenTrash: () -> Unit,
) {
    androidx.compose.runtime.SideEffect { com.s2by.files.core.util.PerfLog.recomposed("HomeScreen") }
    val context = LocalContext.current
    BackHandler(enabled = backEnabled) { (context as? Activity)?.finish() }

    val recent by produceState<List<HomeFile>?>(null) { value = withContext(Dispatchers.IO) { HomeData.recent(context, 12) } }
    val largest by produceState<List<HomeFile>?>(null) { value = withContext(Dispatchers.IO) { HomeData.largest(context, 4) } }
    val trashSize by produceState<Long?>(null, rootPath) {
        value = withContext(Dispatchers.IO) { runCatching { RecycleBin.forStorage(rootPath).totalSize() }.getOrDefault(0L) }
    }
    val bookmarks by remember { BookmarkRepository(context).bookmarks }.collectAsState(initial = emptyList())

    remember { HomeConfig.load(context) }
    val hidden = HomeConfig.hidden

    fun open(f: HomeFile) = onOpenFile(FileItem.of(File(f.path)))

    var list by remember { mutableStateOf<ListSpec?>(null) }
    val scope = rememberCoroutineScope()
    val scan = ScanState.result
    // A category was tapped before any scan existed: scan now, then open it.
    var wantCat by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(wantCat, scan) {
        val c = wantCat
        if (c != null && scan != null) { list = categorySpec(c, scan); wantCat = null }
    }

    list?.let { spec ->
        BackHandler { list = null }
        HomeListScreen(spec, rootPath, onBack = { list = null }, onOpenFile = onOpenFile, onOpenFolder = onOpenFolder)
        return
    }

    // Transparent so the app's custom background shows through and the glass cards have something to blur.
    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenDrawer) { Icon(Icons.Rounded.Menu, contentDescription = "Menu") }
                    Text(
                        "s2byFiles",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                }
            }
            for (id in HomeConfig.order) {
                if (id in hidden) continue
                when (id) {
                    "device" -> {
                    item(key = "device") { DeviceCard(rootPath, onCategory = { i ->
                            val r = ScanState.result
                            if (r != null) list = categorySpec(i, r) else { wantCat = i; scope.launch { ScanState.ensure(context, rootPath) } }
                        }) { onOpenFolder(rootPath) } }
                    }
                    "quick" -> {
                    item(key = "quick1") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (q in QUICK_ACCESS.take(3)) Tile(q.label, q.icon, Modifier.weight(1f)) { onOpenFolder("$rootPath/${q.folder}") }
                        }
                    }
                    item(key = "quick2") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (q in QUICK_ACCESS.drop(3)) Tile(q.label, q.icon, Modifier.weight(1f)) { onOpenFolder("$rootPath/${q.folder}") }
                        }
                    }
                    }
                    "recent" -> {
                    item(key = "recent") {
                        GlassCard(Modifier.fillMaxWidth(), radius = HomeConfig.radius("recent").dp, look = "recent") {
                            CardTitle("Recent", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 10.dp))
                            val list = recent
                            when {
                                list == null -> Empty("")
                                list.isEmpty() -> Empty("Nothing yet")
                                else -> LazyRow(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) { items(list, key = { it.path }) { RecentTile(it) { open(it) } } }
                            }
                        }
                    }
                    }
                    "favorites" -> {
                    item(key = "favorites") {
                        GlassCard(Modifier.fillMaxWidth(), radius = HomeConfig.radius("favorites").dp, look = "favorites") {
                            CardTitle("Favorites", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 10.dp))
                            if (bookmarks.isEmpty()) {
                                Empty("Bookmark a folder to pin it here")
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(bookmarks, key = { it.path }) { b ->
                                        Row(
                                            Modifier
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                .clickable { onOpenFolder(b.path) }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            Text(b.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                    "cleanup" -> {
                        item(key = "cleanup") { CleanupCard(scan, ScanState.scanning, onScan = { scope.launch { ScanState.ensure(context, rootPath, force = true) } }) { list = it } }
                    }
                    "big" -> {
                    item(key = "big") {
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GlassCard(Modifier.weight(1.45f).fillMaxHeight(), radius = HomeConfig.radius("big").dp, look = "big") {
                                CardTitle("Biggest files", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp))
                                val list = largest
                                when {
                                    list == null -> Empty("")
                                    list.isEmpty() -> Empty("Nothing yet")
                                    else -> Column(Modifier.padding(bottom = 8.dp)) {
                                        for (f in list) {
                                            Row(
                                                Modifier.fillMaxWidth().clickable { open(f) }.padding(horizontal = 20.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                Text(
                                                    Formatter.formatShortFileSize(context, f.size),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(start = 8.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            GlassCard(Modifier.weight(1f).fillMaxHeight(), onClick = onOpenTrash, radius = HomeConfig.radius("big").dp, look = "big") {
                                Column(
                                    Modifier.fillMaxSize().padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                                    Text("Trash", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                                    Text(
                                        trashSize?.let { Formatter.formatShortFileSize(context, it) } ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

/** A card that shows the app background blurred behind it, following the bar blur slider. */
@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    radius: Dp = DEFAULT_RADIUS.dp,
    look: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val glass = modifier.glassBlur(shape, GlassKind.BARS)
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    val inner: @Composable () -> Unit = {
        Box(propagateMinConstraints = true) {
            if (look != null) CardBackground(look, Modifier.matchParentSize())
            Column(content = content)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, modifier = glass) { inner() }
    } else {
        Surface(shape = shape, color = color, modifier = glass) { inner() }
    }
}

/** The colour or picture a card was given in Settings, drawn behind its content. */
@Composable
private fun CardBackground(id: String, modifier: Modifier) {
    val look = HomeConfig.look(id)
    if (look.color == 0 && look.image.isEmpty()) return
    Box(modifier) {
        if (look.color != 0) Box(Modifier.matchParentSize().background(Color(look.color).copy(alpha = look.opacity)))
        if (look.image.isNotEmpty()) {
            AsyncImage(
                model = File(look.image),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = look.opacity,
                modifier = Modifier.matchParentSize().blur(look.blur.dp, BlurredEdgeTreatment.Unbounded),
            )
        }
    }
}

@Composable
internal fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = modifier)
}

@Composable
internal fun Empty(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    )
}

@Composable
private fun RecentTile(file: HomeFile, onClick: () -> Unit) {
    val picture = file.mime.startsWith("image/") || file.mime.startsWith("video/")
    Column(Modifier.width(88.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(88.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            if (picture) {
                AsyncImage(model = File(file.path), contentDescription = file.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
        }
        Text(file.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier, onClick = onClick, radius = HomeConfig.radius("quick").dp, look = "quick") {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
