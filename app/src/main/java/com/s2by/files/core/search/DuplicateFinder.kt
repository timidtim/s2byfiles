package com.s2by.files.core.search

import com.s2by.files.core.fs.FsUtil
import com.s2by.files.core.model.FileItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.security.MessageDigest

/** Files with identical content. [files] is ordered oldest first. */
data class DuplicateGroup(val size: Long, val files: List<FileItem>) {
    /** Space freed by keeping a single copy. */
    val wasted: Long get() = size * (files.size - 1)
}

/**
 * Finds files with identical content under a folder. Files are grouped by size first, then by a hash of their first
 * 64 KB, and only files still matching are hashed in full, so most files are never read completely.
 */
object DuplicateFinder {

    sealed interface Event {
        data class Scanning(val files: Int) : Event
        data class Hashing(val fraction: Float, val name: String) : Event
        data class Done(val groups: List<DuplicateGroup>) : Event
    }

    private const val QUICK_BYTES = 64L * 1024
    private const val BUFFER = 128 * 1024

    fun find(root: String, includeHidden: Boolean): Flow<Event> = flow {
        val bySize = HashMap<Long, MutableList<File>>()
        var scanned = 0
        val pending = ArrayDeque<File>()
        pending.add(File(root))
        while (pending.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val dir = pending.removeLast()
            val kids = dir.listFiles() ?: continue
            for (k in kids) {
                if (!includeHidden && (k.isHidden || k.name.startsWith('.'))) continue
                if (FsUtil.isSymlink(k)) continue
                if (k.isDirectory) {
                    if (k.name != ".strata") pending.add(k)
                } else {
                    val len = k.length()
                    if (len > 0) bySize.getOrPut(len) { ArrayList() }.add(k)
                    scanned++
                    if (scanned % 256 == 0) emit(Event.Scanning(scanned))
                }
            }
        }
        emit(Event.Scanning(scanned))

        val candidates = bySize.filterValues { it.size > 1 }
        var total = 0L
        for ((len, list) in candidates) total += (len + minOf(len, QUICK_BYTES)) * list.size
        var done = 0L
        var lastEmit = 0L
        var current = ""
        val groups = ArrayList<DuplicateGroup>()

        suspend fun bytesRead(n: Int) {
            done += n
            val now = System.nanoTime()
            if (now - lastEmit > 120_000_000L) {
                lastEmit = now
                emit(Event.Hashing(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f, current))
            }
        }

        for ((len, list) in candidates) {
            val quick = HashMap<String, MutableList<File>>()
            for (f in list) {
                current = f.name
                val h = digest(f, QUICK_BYTES, ::bytesRead) ?: continue
                quick.getOrPut(h) { ArrayList() }.add(f)
            }
            for (same in quick.values) {
                if (same.size < 2) continue
                val sets: Collection<List<File>> = if (len <= QUICK_BYTES) {
                    listOf(same)
                } else {
                    val full = HashMap<String, MutableList<File>>()
                    for (f in same) {
                        current = f.name
                        val h = digest(f, Long.MAX_VALUE, ::bytesRead) ?: continue
                        full.getOrPut(h) { ArrayList() }.add(f)
                    }
                    full.values
                }
                for (set in sets) {
                    if (set.size < 2) continue
                    val items = set.map { FileItem.of(it) }.sortedWith(compareBy({ it.lastModified }, { it.path }))
                    groups.add(DuplicateGroup(len, items))
                }
            }
        }
        groups.sortByDescending { it.wasted }
        emit(Event.Done(groups))
    }.flowOn(Dispatchers.IO)

    private suspend fun digest(file: File, limit: Long, onBytes: suspend (Int) -> Unit): String? = try {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(BUFFER)
        var left = limit
        file.inputStream().use { input ->
            while (left > 0) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) break
                md.update(buf, 0, n)
                left -= n
                onBytes(n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
