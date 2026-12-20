package com.s2by.files.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.s2by.files.core.fs.FsUtil
import com.s2by.files.core.model.FileItem
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * The Cleanup card opens the normal file browser in this mode: hidden files are shown, every folder gets its total size, and each
 * row gets a bar behind it showing its share of the folder it is in. Going back to Home ends it.
 */
object ScanMode {
    var on by mutableStateOf(false)
        private set

    /** Folder sizes found so far, by path. */
    val sizes = mutableStateMapOf<String, Long>()

    fun begin() {
        sizes.clear()
        on = true
    }

    fun end() {
        on = false
    }

    /** [items] with every folder's size filled in, as far as it has been counted. */
    fun withSizes(items: List<FileItem>): List<FileItem> =
        items.map { if (it.isDirectory) it.copy(size = sizes[it.path] ?: 0L) else it }
}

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

/** In scan mode, counts the size of every folder in [items] in the background, three at a time. */
@Composable
fun TrackFolderSizes(items: List<FileItem>) {
    if (!ScanMode.on) return
    LaunchedEffect(items) {
        val gate = Semaphore(3)
        coroutineScope {
            for (e in items) {
                if (e.isDirectory && e.path !in ScanMode.sizes) {
                    launch(Dispatchers.IO) { gate.withPermit { ScanMode.sizes[e.path] = folderSize(File(e.path)) } }
                }
            }
        }
    }
}
