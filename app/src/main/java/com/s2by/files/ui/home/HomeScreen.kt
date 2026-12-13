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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val context = LocalContext.current
    BackHandler(enabled = backEnabled) { (context as? Activity)?.finish() }

    val recent by produceState<List<HomeFile>?>(null) { value = withContext(Dispatchers.IO) { HomeData.recent(context, 12) } }
    val largest by produceState<List<HomeFile>?>(null) { value = withContext(Dispatchers.IO) { HomeData.largest(context, 4) } }
    val trashSize by produceState<Long?>(null, rootPath) {
        value = withContext(Dispatchers.IO) { runCatching { RecycleBin.forStorage(rootPath).totalSize() }.getOrDefault(0L) }
    }
    val bookmarks by remember { BookmarkRepository(context).bookmarks }.collectAsState(initial = emptyList())

    fun open(f: HomeFile) = onOpenFile(FileItem.of(File(f.path)))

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
            item { StorageCard(rootPath) { onOpenFolder(rootPath) } }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (q in QUICK_ACCESS.take(3)) Tile(q.label, q.icon, Modifier.weight(1f)) { onOpenFolder("$rootPath/${q.folder}") }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (q in QUICK_ACCESS.drop(3)) Tile(q.label, q.icon, Modifier.weight(1f)) { onOpenFolder("$rootPath/${q.folder}") }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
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
            item {
                GlassCard(Modifier.fillMaxWidth()) {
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
            item {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassCard(Modifier.weight(1.45f).fillMaxHeight()) {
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
                    GlassCard(Modifier.weight(1f).fillMaxHeight(), onClick = onOpenTrash) {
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

/** A card that shows the app background blurred behind it, following the bar blur slider. */
@Composable
private fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val glass = modifier.glassBlur(shape, GlassKind.BARS)
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, modifier = glass) { Column(content = content) }
    } else {
        Surface(shape = shape, color = color, modifier = glass) { Column(content = content) }
    }
}

@Composable
private fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = modifier)
}

@Composable
private fun Empty(text: String) {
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
private fun StorageCard(rootPath: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val usage = remember(rootPath) {
        runCatching { StatFs(rootPath).let { it.totalBytes to it.availableBytes } }.getOrDefault(0L to 0L)
    }
    val total = usage.first
    val free = usage.second
    val used = (total - free).coerceAtLeast(0L)
    val split by produceState<StorageSplit?>(null) { value = withContext(Dispatchers.IO) { HomeData.split(context) } }
    val cs = MaterialTheme.colorScheme

    class Seg(val label: String, val bytes: Long, val color: Color)
    val s = split
    val known = if (s == null) 0L else s.images + s.video + s.audio + s.docs + s.apps
    val segs = if (s == null) emptyList() else listOf(
        Seg("Images", s.images, cs.primary),
        Seg("Video", s.video, cs.tertiary),
        Seg("Audio", s.audio, cs.secondary),
        Seg("Docs", s.docs, lerp(cs.primary, cs.tertiary, 0.5f)),
        Seg("Apps", s.apps, lerp(cs.secondary, cs.tertiary, 0.5f)),
        Seg("Other", (used - known).coerceAtLeast(0L), cs.onSurfaceVariant.copy(alpha = 0.55f)),
    )
    val grow by animateFloatAsState(if (s != null) 1f else 0f, tween(800), label = "ring")
    val track = cs.onSurface.copy(alpha = 0.12f)

    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 16.dp.toPx()
                        val d = size.minDimension - stroke
                        val topLeft = Offset(stroke / 2, stroke / 2)
                        val arc = Size(d, d)
                        drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
                        if (total > 0L) {
                            var start = -90f
                            for (seg in segs) {
                                val sweep = 360f * seg.bytes.toFloat() / total.toFloat() * grow
                                if (sweep > 1f) drawArc(seg.color, start, sweep - 1.5f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Butt))
                                start += sweep
                            }
                        }
                    }
                    val pct = if (total > 0L) (used * 100 / total).toInt() else 0
                    Text("$pct%", style = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((label, size) in listOf("Free" to free, "Used" to used, "Total" to total)) {
                        Column {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            Text(Formatter.formatShortFileSize(context, size), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            // Horizontal bar: the same split as the pie, laid out in one line, free space as the empty track.
            Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(track)) {
                for (seg in segs) {
                    val w = if (total > 0L) seg.bytes.toFloat() / total.toFloat() * grow else 0f
                    if (w > 0.001f) Box(Modifier.weight(w).fillMaxHeight().background(seg.color))
                }
                val rest = 1f - segs.sumOf { (if (total > 0L) it.bytes.toDouble() / total else 0.0) }.toFloat() * grow
                if (rest > 0.001f) Spacer(Modifier.weight(rest))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (seg in segs) {
                    Row(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(seg.color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(seg.color))
                        Text(seg.label, style = MaterialTheme.typography.labelMedium)
                        Text(Formatter.formatShortFileSize(context, seg.bytes), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier, onClick = onClick) {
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
