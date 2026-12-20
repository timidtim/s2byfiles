package com.s2by.files.ui.home

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.s2by.files.core.data.sortFor
import com.s2by.files.core.fs.FsUtil
import com.s2by.files.core.model.FileItem
import com.s2by.files.feature.explorer.components.FileRow
import com.s2by.files.ui.Icon
import com.s2by.files.ui.LocalSettings
import com.s2by.files.ui.theme.LocalExtraColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Total size of everything under [root]. Symbolic links are skipped, so a loop cannot trap it. */
private suspend fun folderSize(root: File): Long {
    var total = 0L
    val pending = ArrayDeque<File>()
    pending.add(root)
    while (pending.isNotEmpty()) {
        currentCoroutineContext().ensureActive()
        val dir = pending.removeLast()
        val kids = dir.listFiles() ?: continue
        for (k in kids) {
            if (FsUtil.isSymlink(k)) continue
            if (k.isDirectory) pending.add(k) else total += k.length()
        }
    }
    return total
}

/**
 * The Cleanup page: the folders and files of the storage, listed like the file browser (same sorting, hidden files and row
 * settings), each with a bar behind it showing its share of the folder it is in, and its size on the left.
 */
@Composable
fun StorageAnalyzerScreen(
    rootPath: String,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val context = LocalContext.current
    val settings = LocalSettings.current
    val cs = MaterialTheme.colorScheme
    val fillColor = LocalExtraColors.current.sizeFill.takeOrElse { cs.primary }
    var path by remember { mutableStateOf(rootPath) }
    // Folder sizes found so far. They stay while the page is open, so going back into a folder is instant.
    val sizes = remember { mutableStateMapOf<String, Long>() }

    fun up() {
        val parent = File(path).parent
        if (path == rootPath || parent == null || !parent.startsWith(rootPath)) onBack() else path = parent
    }
    BackHandler { up() }

    val listing by produceState<List<FileItem>?>(null, path, settings.showHidden) {
        value = null
        value = withContext(Dispatchers.IO) {
            File(path).listFiles()?.map { FileItem.of(it) }?.filter { settings.showHidden || !it.isHidden } ?: emptyList()
        }
    }

    LaunchedEffect(listing) {
        val items = listing ?: return@LaunchedEffect
        val gate = Semaphore(3)
        coroutineScope {
            for (e in items) {
                if (e.isDirectory && e.path !in sizes) {
                    launch(Dispatchers.IO) { gate.withPermit { sizes[e.path] = folderSize(File(e.path)) } }
                }
            }
        }
    }

    val order = settings.sortFor(path)
    val shown by remember(listing, order) {
        derivedStateOf {
            listing.orEmpty()
                .map { if (it.isDirectory) it.copy(size = sizes[it.path] ?: 0L) else it }
                .sortedWith(order.comparator())
        }
    }
    val total = shown.sumOf { it.size }
    val waiting = shown.count { it.isDirectory && it.path !in sizes }

    Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { up() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (path == rootPath) "Storage" else File(path).name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Formatter.formatShortFileSize(context, total) + if (waiting > 0) "  ·  adding up folders\u2026" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            val loaded = listing
            when {
                loaded == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                shown.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Nothing here", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(shown, key = { it.path }) { item ->
                        val bytes: Long? = if (item.isDirectory) sizes[item.path] else item.size
                        // Share of the folder, but never so thin that it cannot be seen.
                        val share = if (bytes == null || bytes <= 0L || total <= 0L) 0f else maxOf(bytes.toFloat() / total, 0.012f)
                        AnalyzerRow(
                            item = item,
                            sizeText = bytes?.let { Formatter.formatShortFileSize(context, it) } ?: "\u2026",
                            share = share,
                            fill = fillColor,
                            onClick = { if (item.isDirectory) path = item.path else onOpenFile(item) },
                            // Long press shows the item in the normal file browser.
                            onLongClick = { onOpenFolder(if (item.isDirectory) item.path else item.parentPath ?: rootPath) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyzerRow(
    item: FileItem,
    sizeText: String,
    share: Float,
    fill: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                if (share > 0f) drawRect(fill.copy(alpha = 0.30f), size = Size(this.size.width * share.coerceAtMost(1f), this.size.height))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            sizeText,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
            maxLines = 1,
            modifier = Modifier.width(72.dp).padding(start = 10.dp),
        )
        FileRow(
            item = item,
            selected = false,
            flashKey = 0,
            showThumbnail = true,
            onClick = onClick,
            onLongClick = onLongClick,
            onIconClick = onClick,
            modifier = Modifier.weight(1f),
        )
    }
}
