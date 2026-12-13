package com.s2by.files.core.util

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Bundle
import android.os.Debug
import android.os.Looper
import android.os.StrictMode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.core.content.FileProvider
import com.s2by.files.BuildConfig
import com.s2by.files.core.model.FileItem
import java.io.File

/**
 * Built-in performance log. It records what the app is doing while it stutters:
 *  - slow frames, split into layout, draw, sync and so on, and whether a list was scrolling at the time
 *  - startup steps (including work that blocks the main thread)
 *  - how long folders take to list, sort and open
 *
 * Detailed mode (Settings > About > Diagnostics) also runs a main-thread stall watchdog that logs the stack of
 * whatever blocks the UI, samples memory every 10 s, and reports main-thread disk access through StrictMode.
 * Every timed operation is also added up, so the log can say which operations cost the most in total.
 *
 * The log is kept in memory (for sharing) and in a rotating file in the cache directory.
 * Share it from Settings > About > Diagnostics after reproducing the stutter.
 */
object PerfLog {
    private const val TAG = "S2byPerf"
    private const val MAX_FILE_BYTES = 1024 * 1024L
    private const val MAX_LINES = 8000
    private const val COPY_LINES = 400
    private const val PARALLEL_STAT_FROM = 256
    private const val STALL_MS = 400L

    private val lock = Any()
    private val tail = ArrayDeque<String>()

    @Volatile
    private var dir: File? = null

    @Volatile
    private var handler: Handler? = null

    @Volatile
    private var scrollingIn: String? = null
    private var fileBytes = 0L

    /** Detailed mode: watchdog, memory samples and StrictMode. Lifecycle, crashes and timings are always logged. */
    var detailed by mutableStateOf(true)
        private set

    private val stats = HashMap<String, LongArray>()
    private val recomps = ConcurrentHashMap<String, AtomicInteger>()
    private val strictSeen = ConcurrentHashMap<String, AtomicInteger>()
    private var header = ""
    private var previousTail = ""

    @Volatile
    private var pongAt = SystemClock.uptimeMillis()

    @Volatile
    private var watchdogOn = false

    fun setDetailed(context: Context, on: Boolean) {
        detailed = on
        context.applicationContext.getSharedPreferences("perf", Context.MODE_PRIVATE).edit().putBoolean("detailed", on).apply()
        i("session", "detailed logging ${if (on) "on" else "off"}")
        if (on) startDetailed(context.applicationContext)
    }

    fun init(context: Context) {
        if (dir != null) return
        detailed = context.getSharedPreferences("perf", Context.MODE_PRIVATE).getBoolean("detailed", true)
        val d = File(context.cacheDir, "perf").apply { mkdirs() }
        val f = File(d, "perf.log")
        if (f.length() > MAX_FILE_BYTES) {
            File(d, "perf.old.log").delete()
            f.renameTo(File(d, "perf.old.log"))
        }
        fileBytes = f.length()
        previousTail = runCatching { f.readLines().takeLast(80).joinToString("\n") }.getOrDefault("")
        handler = Handler(HandlerThread("perf-log").also { it.start() }.looper)
        dir = d
        val rt = Runtime.getRuntime()
        i(
            "session",
            "v${BuildConfig.VERSION_NAME} debugBuild=${BuildConfig.DEBUG} ${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                "cpus=${rt.availableProcessors()} maxHeap=${rt.maxMemory() shr 20}MB detailed=$detailed",
        )
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        header = "S2byFiles v${BuildConfig.VERSION_NAME} (${if (BuildConfig.DEBUG) "debug" else "release"})\n" +
            "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}) Android ${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT}\n" +
            "cpus=${rt.availableProcessors()} ram=${mi.totalMem shr 20}MB heapLimit=${rt.maxMemory() shr 20}MB memoryClass=${am?.memoryClass}MB lowRam=${am?.isLowRamDevice}\n" +
            "density=${context.resources.displayMetrics.density} screen=${context.resources.displayMetrics.widthPixels}x${context.resources.displayMetrics.heightPixels}"
        i("device", header.replace("\n", " | "))
        logPreviousExit(context)
        installCrashHandler()
        (context.applicationContext as? Application)?.let { watchLifecycle(it) }
        if (detailed) startDetailed(context.applicationContext)
    }

    /** Asks Android how the previous run of the app ended: crash, native crash, killed for memory, ANR and so on. */
    private fun logPreviousExit(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.getHistoricalProcessExitReasons(context.packageName, 0, 3).forEach { e ->
                val reason = when (e.reason) {
                    android.app.ApplicationExitInfo.REASON_CRASH -> "CRASH (java)"
                    android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
                    android.app.ApplicationExitInfo.REASON_ANR -> "ANR"
                    android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY (killed by system)"
                    android.app.ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                    android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
                    android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED (swiped away)"
                    android.app.ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
                    android.app.ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
                    else -> "reason=${e.reason}"
                }
                i("EXIT", "previous run ended: $reason status=${e.status} importance=${e.importance} pss=${e.pss}KB rss=${e.rss}KB at=${e.timestamp} desc=${e.description}")
                if (e.reason == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE || e.reason == android.app.ApplicationExitInfo.REASON_ANR) {
                    val trace = runCatching { e.traceInputStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
                    if (trace.isNotBlank()) i("EXIT", "trace:\n" + trace.take(6000))
                }
            }
        }
    }

    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val line = "+${sinceStart()}ms [${t.name.take(16)}] CRASH: ${Log.getStackTraceString(e)}"
                dir?.let { File(it, "perf.log").appendText(line + "\n") }
            }
            previous?.uncaughtException(t, e)
        }
    }

    private fun watchLifecycle(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private fun log(a: Activity, what: String) = i("lifecycle", "${a.javaClass.simpleName} $what")
            override fun onActivityCreated(a: Activity, b: Bundle?) = log(a, "created${if (b != null) " (restored)" else ""}")
            override fun onActivityStarted(a: Activity) = log(a, "started")
            override fun onActivityResumed(a: Activity) = log(a, "resumed")
            override fun onActivityPaused(a: Activity) = log(a, "paused")
            override fun onActivityStopped(a: Activity) = log(a, "stopped")
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) = log(a, "destroyed")
        })
        app.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) = i("memory", "onTrimMemory level=$level")
            override fun onConfigurationChanged(c: Configuration) = i("lifecycle", "configuration changed")
            override fun onLowMemory() = i("memory", "onLowMemory")
        })
    }

    private fun memoryLine(): String {
        val rt = Runtime.getRuntime()
        val used = (rt.totalMemory() - rt.freeMemory()) shr 20
        return "heap=${used}MB/${rt.maxMemory() shr 20}MB native=${Debug.getNativeHeapAllocatedSize() shr 20}MB threads=${Thread.activeCount()}"
    }

    private fun startDetailed(context: Context) {
        if (watchdogOn) return
        watchdogOn = true
        val t = HandlerThread("perf-watchdog").also { it.start() }
        val h = Handler(t.looper)
        val main = Handler(Looper.getMainLooper())
        val mainThread = Looper.getMainLooper().thread
        pongAt = SystemClock.uptimeMillis()
        var stalled = false
        var lastStack = 0L
        var stallStart = 0L
        var ticks = 0
        h.post(object : Runnable {
            override fun run() {
                if (!detailed) {
                    watchdogOn = false
                    return
                }
                val now = SystemClock.uptimeMillis()
                val late = now - pongAt
                if (late > STALL_MS) {
                    if (!stalled) {
                        stalled = true
                        stallStart = now - late
                        lastStack = now
                        i("STALL", "main thread blocked ${late}ms so far, at:\n${stackOf(mainThread)}")
                    } else if (now - lastStack > 1000) {
                        lastStack = now
                        i("STALL", "still blocked ${late}ms, at:\n${stackOf(mainThread)}")
                    }
                } else if (stalled) {
                    stalled = false
                    val total = now - stallStart
                    stat("main-stall", total)
                    i("STALL", "main thread free again after about ${total}ms")
                }
                main.post { pongAt = SystemClock.uptimeMillis() }
                if (++ticks % 40 == 0) i("memory", memoryLine())
                h.postDelayed(this, 250)
            }
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                StrictMode.setThreadPolicy(
                    StrictMode.ThreadPolicy.Builder()
                        .detectDiskReads().detectDiskWrites().detectNetwork()
                        .penaltyListener({ it.run() }) { v ->
                            if (!detailed) return@penaltyListener
                            val frames = v.stackTrace.filter { it.className.startsWith("com.s2by") }.ifEmpty { v.stackTrace.toList() }.take(3)
                            val key = v.javaClass.simpleName + " " + frames.joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                            val n = strictSeen.getOrPut(key) { AtomicInteger() }.incrementAndGet()
                            if (n <= 3) i("strict", "$key (#$n)")
                        }
                        .build(),
                )
            }
        }
        i("session", "detailed logging started: stall watchdog, memory every 10s, StrictMode")
    }

    private fun stackOf(t: Thread): String =
        t.stackTrace.take(14).joinToString("\n") { "    at $it" }

    /** Adds one timing to the per-operation totals shown in the summary. */
    fun stat(key: String, ms: Long) {
        synchronized(lock) {
            val a = stats.getOrPut(key) { LongArray(3) }
            a[0]++
            a[1] += ms
            if (ms > a[2]) a[2] = ms
        }
    }

    /** Counts one recomposition of the named screen or card. Call from a SideEffect. */
    fun recomposed(name: String) {
        recomps.getOrPut(name) { AtomicInteger() }.incrementAndGet()
    }

    /** Totals of every timed operation, recompositions and main-thread disk access, biggest first. */
    fun report(): String {
        val sb = StringBuilder(header).append("\n\n")
        sb.append("Now: ").append(memoryLine()).append("\n\n")
        if (previousTail.isNotBlank()) sb.append("End of the previous run's log\n").append(previousTail).append("\n\n")
        sb.append("Slowest operations (by total time)\n")
        val rows = synchronized(lock) { stats.entries.map { it.key to it.value.copyOf() } }.sortedByDescending { it.second[1] }
        if (rows.isEmpty()) sb.append("  none yet\n")
        rows.take(25).forEach { (k, a) -> sb.append("  $k: ${a[0]}x total=${a[1]}ms avg=${a[1] / maxOf(1, a[0])}ms max=${a[2]}ms\n") }
        sb.append("\nRecompositions\n")
        if (recomps.isEmpty()) sb.append("  none counted\n")
        recomps.entries.sortedByDescending { it.value.get() }.forEach { sb.append("  ${it.key}: ${it.value.get()}\n") }
        sb.append("\nMain-thread disk or network access (StrictMode)\n")
        if (strictSeen.isEmpty()) sb.append("  none seen\n")
        strictSeen.entries.sortedByDescending { it.value.get() }.take(15).forEach { sb.append("  ${it.value.get()}x ${it.key}\n") }
        return sb.toString()
    }

    private fun sinceStart(): Long = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()

    fun i(tag: String, msg: String) {
        val line = "+${sinceStart()}ms [${Thread.currentThread().name.take(16)}] $tag: $msg"
        synchronized(lock) {
            tail.addLast(line)
            if (tail.size > MAX_LINES) tail.removeFirst()
        }
        Log.i(TAG, line)
        val d = dir ?: return
        handler?.post {
            runCatching {
                val f = File(d, "perf.log")
                f.appendText(line + "\n")
                fileBytes += line.length + 1
                if (fileBytes > MAX_FILE_BYTES) {
                    File(d, "perf.old.log").delete()
                    f.renameTo(File(d, "perf.old.log"))
                    fileBytes = 0
                }
            }
        }
    }

    /** Runs [block] and logs how long it took when that is at least [minMs]. */
    inline fun <T> time(tag: String, label: String = "", minMs: Long = 0, block: () -> T): T {
        val t0 = System.nanoTime()
        try {
            return block()
        } finally {
            val ms = (System.nanoTime() - t0) / 1_000_000
            stat(tag, ms)
            if (ms >= minMs) i(tag, "$label ${ms}ms")
        }
    }

    /** Lists a folder and logs how long listing and reading file info each took. */
    fun listDir(dir: File): List<FileItem>? {
        val t0 = System.nanoTime()
        val files = dir.listFiles()
        val t1 = System.nanoTime()
        val items = if (files != null && files.size >= PARALLEL_STAT_FROM) {
            // Shared storage answers several requests at once, so big folders are read in parallel.
            files.asList().parallelStream().map { FileItem.of(it) }.collect(java.util.stream.Collectors.toList())
        } else {
            files?.map { FileItem.of(it) }
        }
        val t2 = System.nanoTime()
        stat("list", (t2 - t0) / 1_000_000)
        i("list", "${dir.path} files=${files?.size ?: -1} listFiles=${(t1 - t0) / 1_000_000}ms stat=${(t2 - t1) / 1_000_000}ms")
        return items
    }

    /** Called when a list or grid starts or stops scrolling, so slow frames can be matched to scrolling. */
    fun scrolling(name: String, inProgress: Boolean) {
        scrollingIn = if (inProgress) name else null
        i("scroll", "${if (inProgress) "start" else "stop"} $name")
    }

    /** Logs slow frames of [activity]'s window. Needs Android 7+; does nothing on older versions. */
    fun watchFrames(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val refresh = activity.window.decorView.display?.refreshRate?.takeIf { it > 0f } ?: 60f
        val budget = 1000f / refresh
        val slowAt = budget * 1.5f
        val thread = HandlerThread("perf-frames").also { it.start() }
        var frames = 0
        var slow = 0
        var worst = 0L
        var summaryAt = SystemClock.uptimeMillis()
        var firstLogged = false
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000
            frames++
            if (total > worst) worst = total
            if (!firstLogged && metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) {
                firstLogged = true
                i("frame", "first frame drawn, ${total}ms")
            }
            if (total >= slowAt) {
                slow++
                stat("JANK", total)
                fun ms(id: Int) = metrics.getMetric(id) / 1_000_000
                val gpu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) " gpu=${ms(FrameMetrics.GPU_DURATION)}" else ""
                i(
                    "JANK",
                    "${total}ms (budget ${"%.1f".format(budget)}) wait=${ms(FrameMetrics.UNKNOWN_DELAY_DURATION)} input=${ms(FrameMetrics.INPUT_HANDLING_DURATION)} " +
                        "anim=${ms(FrameMetrics.ANIMATION_DURATION)} layout=${ms(FrameMetrics.LAYOUT_MEASURE_DURATION)} draw=${ms(FrameMetrics.DRAW_DURATION)} " +
                        "sync=${ms(FrameMetrics.SYNC_DURATION)} cmd=${ms(FrameMetrics.COMMAND_ISSUE_DURATION)} swap=${ms(FrameMetrics.SWAP_BUFFERS_DURATION)}$gpu " +
                        "scrolling=${scrollingIn ?: "no"}",
                )
            }
            val now = SystemClock.uptimeMillis()
            if (now - summaryAt >= 3000) {
                val rt = Runtime.getRuntime()
                i("frames", "last 3s: frames=$frames slow=$slow worst=${worst}ms heap=${(rt.totalMemory() - rt.freeMemory()) shr 20}MB")
                frames = 0
                slow = 0
                worst = 0
                summaryAt = now
            }
        }
        activity.window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
        i("frame", "watching frames, refresh=${refresh}Hz budget=${"%.1f".format(budget)}ms")
    }

    fun text(lastLines: Int = MAX_LINES): String = synchronized(lock) { tail.toList().takeLast(lastLines).joinToString("\n") }

    fun copyText(): String = text(COPY_LINES)

    /** A short digest for pasting into a chat: totals, then the last lines. */
    fun digestText(): String = report() + "\n----- last lines -----\n" + text(120)

    fun summary(): String = synchronized(lock) { "${tail.size} lines this session" }

    fun clear() {
        synchronized(lock) { tail.clear(); stats.clear() }
        recomps.clear()
        strictSeen.clear()
        val d = dir ?: return
        handler?.post {
            runCatching {
                File(d, "perf.log").delete()
                File(d, "perf.old.log").delete()
                fileBytes = 0
            }
        }
    }

    /** Opens the share sheet with the log as a text file. */
    fun share(context: Context) {
        val d = dir ?: return
        val out = File(d, "s2byfiles-perf.txt")
        runCatching {
            val fromFiles = listOf("perf.old.log", "perf.log").joinToString("\n") { n -> runCatching { File(d, n).readText() }.getOrDefault("") }.trim()
            out.writeText(report() + "\n----- log -----\n" + fromFiles.ifEmpty { text() })
        }.onFailure { return }
        val uri = runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out) }.getOrNull() ?: return
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, "Share performance log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
    }
}
