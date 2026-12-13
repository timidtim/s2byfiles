package com.s2by.files.ui.home

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.PriorityQueue

class ScanFile(val path: String, val size: Long, val modified: Long)

class AppSize(val label: String, val pkg: String, val bytes: Long)

/**
 * What one pass over the storage found.
 * [sizes] are Images, Video, Audio, Docs, Apps; "Other" is worked out against the used space by the screen.
 * [files] has six lists (the five above plus uncategorised files), each the biggest few hundred.
 */
class ScanResult(
    val sizes: List<Long>,
    val counts: List<Int>,
    val files: List<List<ScanFile>>,
    val appList: List<AppSize>?,
    val large: List<ScanFile>, val largeCount: Int, val largeTotal: Long,
    val oldDownloads: List<ScanFile>, val oldCount: Int, val oldTotal: Long,
    val duplicates: List<List<ScanFile>>, val dupExtra: Long,
    val emptyFolders: List<String>,
)

object ScanState {
    var result by mutableStateOf<ScanResult?>(null)
    var scanning by mutableStateOf(false)
    private val lock = Mutex()

    /** Forget the result (after files were deleted, or on request); the next scan starts from nothing. */
    fun invalidate() { result = null }

    /** Run a full scan. Only when asked for: opening the Cleanup card, or a category list with no result yet. */
    suspend fun ensure(context: Context, root: String, force: Boolean = false) {
        if (result != null && !force) return
        if (!lock.tryLock()) return
        try {
            scanning = true
            val r = try {
                withContext(Dispatchers.IO) { com.s2by.files.core.util.PerfLog.time("scan", "storage scan") { StorageScan.run(context, root) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } ?: return
            com.s2by.files.core.util.PerfLog.i("scan", "done: total=${r.sizes.sum() shr 20}MB")
            result = r
            context.getSharedPreferences("home_scan", Context.MODE_PRIVATE).edit().putString("sizes", r.sizes.joinToString(",")).apply()
        } finally {
            scanning = false
            lock.unlock()
        }
    }

    /** Sizes from the last finished scan of an earlier run, so the chart can draw before the new scan ends. */
    fun cached(context: Context): List<Long>? =
        context.getSharedPreferences("home_scan", Context.MODE_PRIVATE).getString("sizes", null)
            ?.split(",")?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 5 }
}

private class TopN(private val cap: Int) {
    private val queue = PriorityQueue<ScanFile>(cap + 1, compareBy<ScanFile> { it.size })
    fun add(f: ScanFile) {
        queue.add(f)
        if (queue.size > cap) queue.poll()
    }
    fun sorted(): List<ScanFile> = queue.sortedByDescending { it.size }
}

object StorageScan {

    private val CATEGORY: Map<String, Int> = buildMap {
        for (e in listOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif")) put(e, 0)
        for (e in listOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v", "ts")) put(e, 1)
        for (e in listOf("mp3", "m4a", "ogg", "wav", "flac", "aac", "opus", "amr", "wma")) put(e, 2)
        for (e in listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "epub", "rtf", "odt", "ods", "csv")) put(e, 3)
        for (e in listOf("apk", "apks", "xapk", "apkm")) put(e, 4)
    }

    private const val LARGE = 100L * 1024 * 1024
    private const val MIN_DUPLICATE = 1024L * 1024
    private const val DAY = 24L * 60 * 60 * 1000

    fun hasUsageAccess(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun installedApps(context: Context): List<AppSize>? {
        if (Build.VERSION.SDK_INT < 26 || !hasUsageAccess(context)) return null
        return runCatching {
            val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
            val pm = context.packageManager
            val me = Process.myUserHandle()
            pm.getInstalledApplications(0).mapNotNull { info ->
                runCatching {
                    val s = stats.queryStatsForPackage(StorageManager.UUID_DEFAULT, info.packageName, me)
                    AppSize(pm.getApplicationLabel(info).toString(), info.packageName, s.appBytes + s.dataBytes + s.cacheBytes)
                }.getOrNull()
            }.sortedByDescending { it.bytes }
        }.getOrNull()
    }

    /** Cheap fingerprint: size plus the first and last 128 KB. Same fingerprint means almost certainly the same file. */
    private fun fingerprint(file: File): String? = runCatching {
        val md = MessageDigest.getInstance("MD5")
        val buf = ByteArray(128 * 1024)
        RandomAccessFile(file, "r").use { raf ->
            val n = raf.read(buf)
            if (n > 0) md.update(buf, 0, n)
            if (raf.length() > buf.size * 2L) {
                raf.seek(raf.length() - buf.size)
                val m = raf.read(buf)
                if (m > 0) md.update(buf, 0, m)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    suspend fun run(context: Context, root: String): ScanResult {
        val now = System.currentTimeMillis()
        val sizes = LongArray(6)
        val counts = IntArray(6)
        val tops = List(6) { TopN(300) }
        val large = TopN(100)
        var largeTotal = 0L
        var largeCount = 0
        val old = TopN(300)
        var oldTotal = 0L
        var oldCount = 0
        val bySize = HashMap<Long, MutableList<ScanFile>>()
        val empty = ArrayList<String>()
        val downloads = File(root, "Download").path + "/"

        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(File(root) to 0)
        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeLast()
            val kids = dir.listFiles() ?: continue
            if (kids.isEmpty() && dir.path != root && !dir.path.contains("/Android/")) empty += dir.path
            for (f in kids) {
                if (f.isDirectory) {
                    if (depth < 24) stack.add(f to depth + 1)
                    continue
                }
                val len = f.length()
                if (len <= 0L) continue
                val cat = CATEGORY[f.name.substringAfterLast('.', "").lowercase()] ?: 5
                sizes[cat] += len
                counts[cat]++
                val sf = ScanFile(f.path, len, f.lastModified())
                tops[cat].add(sf)
                if (len >= LARGE) { large.add(sf); largeTotal += len; largeCount++ }
                if (f.path.startsWith(downloads) && sf.modified < now - 30 * DAY) { old.add(sf); oldTotal += len; oldCount++ }
                if (len >= MIN_DUPLICATE) bySize.getOrPut(len) { ArrayList() }.add(sf)
            }
        }

        val duplicates = ArrayList<List<ScanFile>>()
        var dupExtra = 0L
        val candidates = bySize.values.filter { it.size >= 2 }.sortedByDescending { it[0].size }.take(400)
        for (group in candidates) {
            currentCoroutineContext().ensureActive()
            val byPrint = group.groupBy { fingerprint(File(it.path)) }
            for ((print, same) in byPrint) {
                if (print == null || same.size < 2) continue
                duplicates += same.sortedBy { it.modified }
                dupExtra += same[0].size * (same.size - 1)
            }
        }
        duplicates.sortByDescending { it[0].size * (it.size - 1) }

        val apps = installedApps(context)
        val appsTotal = apps?.sumOf { it.bytes } ?: 0L
        val five = List(5) { i -> if (i == 4 && apps != null) appsTotal else sizes[i] }
        return ScanResult(
            sizes = five,
            counts = counts.toList(),
            files = tops.map { it.sorted() },
            appList = apps,
            large = large.sorted(), largeCount = largeCount, largeTotal = largeTotal,
            oldDownloads = old.sorted(), oldCount = oldCount, oldTotal = oldTotal,
            duplicates = duplicates,
            dupExtra = dupExtra,
            emptyFolders = empty,
        )
    }
}
