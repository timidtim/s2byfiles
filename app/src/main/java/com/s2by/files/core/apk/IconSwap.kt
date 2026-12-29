package com.s2by.files.core.apk

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.drawable.toBitmap
import com.s2by.files.R
import com.s2by.files.core.build.BuildListener
import com.s2by.files.core.i18n.tr
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import kotlin.math.abs

object IconSwap {

    val STEP_CHECK: String get() = tr(R.string.iconswap_step_check)
    val STEP_NAME: String get() = tr(R.string.iconswap_step_name)

    enum class Level { LIKELY, SHAKY, UNLIKELY }

    data class Factor(val text: String, val penalty: Int)

    data class Assessment(val percent: Int, val factors: List<Factor>, val blocked: Boolean) {
        val level: Level
            get() = when {
                percent >= 75 -> Level.LIKELY
                percent >= 45 -> Level.SHAKY
                else -> Level.UNLIKELY
            }
    }

    private const val BASE = 92
    private const val CHUNK = 256 * 1024

    private class Probe(val text: Int, val penalty: Int, val needles: List<String>)

    private val probes = listOf(
        Probe(R.string.iconswap_f_integrity, 25, listOf("com/google/android/play/core/integrity", "com/google/android/play/integrity", "com/google/android/gms/safetynet")),
        Probe(R.string.iconswap_f_licensing, 20, listOf("com/android/vending/licensing", "com/google/android/vending/licensing")),
        Probe(R.string.iconswap_f_signin, 15, listOf("com/google/android/gms/auth/api/signin", "com/google/android/libraries/identity/googleid")),
        Probe(R.string.iconswap_f_selfcheck, 10, listOf("getApkContentsSigners", "getSigningCertificateHistory")),
        Probe(R.string.iconswap_f_maps, 8, listOf("com/google/android/gms/maps/")),
    )

    fun assess(
        pm: PackageManager,
        filesDir: File,
        apk: File,
        manifest: ApkManifestInfo,
        protection: List<String>?,
    ): Assessment {
        val factors = mutableListOf<Factor>()
        val names = ZipFile(apk).use { zip -> zip.entries().asSequence().map { it.name }.toList() }

        val noTable = "resources.arsc" !in names

        val packers = protection ?: ProtectionDetector.detect(names.asSequence())
        if (packers.isNotEmpty()) factors += Factor(tr(R.string.iconswap_f_packed, packers.joinToString(", ")), 45)

        if (manifest.splitNames.isNotEmpty()) factors += Factor(tr(R.string.iconswap_f_split), 60)

        InstalledSigners.of(pm, manifest.packageName)?.let { installed ->
            val installedHashes = installed.current.map(InstalledSigners::sha256).toSet()
            val mine = SigningKeys.default(filesDir).certificates.map(InstalledSigners::sha256).toSet()
            val past = installed.past.map(InstalledSigners::sha256).toSet()
            if (installedHashes.intersect(mine).isEmpty() && past.intersect(mine).isEmpty()) {
                factors += Factor(tr(R.string.iconswap_f_other_key), 30)
            }
        }

        val hits = scan(apk, probes.flatMap { it.needles })
        for (probe in probes) {
            if (probe.needles.any { it in hits }) factors += Factor(tr(probe.text), probe.penalty)
        }

        val percent = (BASE - factors.sumOf { it.penalty }).coerceIn(2, 95)
        return Assessment(percent, factors.sortedByDescending { it.penalty }, blocked = noTable)
    }

    fun verify(
        pm: PackageManager,
        original: ApkManifestInfo,
        originalIcon: Bitmap?,
        changedIcon: Boolean,
        newLabel: String?,
        output: File,
        log: BuildListener,
    ) {
        log.step(STEP_CHECK)
        val info = runCatching { ApkManifestReader(pm).read(output.path) }.getOrNull()
            ?: throw IOException(tr(R.string.iconswap_check_unreadable))
        if (info.packageName != original.packageName || info.versionCode != original.versionCode) {
            throw IOException(tr(R.string.iconswap_check_mismatch))
        }
        log.info("${info.packageName} · ${info.versionName} (${info.versionCode}) unchanged")

        val signature = ApkSignatureInspector.inspect(output)
        if (!signature.verified) throw IOException(tr(R.string.iconswap_check_signature))

        if (newLabel != null) {
            if (info.label != newLabel) throw IOException(tr(R.string.iconswap_check_name))
            log.info("The name reads \"${info.label}\"")
        }
        if (changedIcon) {
            val fresh = loadIcon(pm, output.path) ?: throw IOException(tr(R.string.iconswap_check_no_icon))
            if (originalIcon != null && similar(originalIcon, fresh)) throw IOException(tr(R.string.iconswap_check_same))
            log.info("The new icon resolves and differs from the old one")
        }
    }

    @Suppress("DEPRECATION")
    private fun loadIcon(pm: PackageManager, path: String): Bitmap? = runCatching {
        val app = pm.getPackageArchiveInfo(path, 0)?.applicationInfo ?: return null
        app.sourceDir = path
        app.publicSourceDir = path
        app.loadIcon(pm).toBitmap(SAMPLE * 4, SAMPLE * 4, Bitmap.Config.ARGB_8888)
    }.getOrNull()

    private const val SAMPLE = 16

    private fun similar(a: Bitmap, b: Bitmap): Boolean {
        val pa = flatten(a)
        val pb = flatten(b)
        var total = 0L
        for (i in pa.indices) {
            total += abs(Color.red(pa[i]) - Color.red(pb[i])) + abs(Color.green(pa[i]) - Color.green(pb[i])) + abs(Color.blue(pa[i]) - Color.blue(pb[i]))
        }
        return total / (pa.size * 3.0) < 6.0
    }

    private fun flatten(bitmap: Bitmap): IntArray {
        val small = Bitmap.createScaledBitmap(bitmap, SAMPLE, SAMPLE, true)
        val px = IntArray(SAMPLE * SAMPLE).also { small.getPixels(it, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE) }
        return IntArray(px.size) { i ->
            val c = px[i]
            val alpha = Color.alpha(c) / 255f
            fun over(v: Int) = (v * alpha + 255 * (1 - alpha)).toInt()
            Color.rgb(over(Color.red(c)), over(Color.green(c)), over(Color.blue(c)))
        }
    }

    private fun scan(apk: File, needles: List<String>): Set<String> {
        val found = HashSet<String>()
        val patterns = needles.associateWith { it.toByteArray(Charsets.US_ASCII) }
        val keep = patterns.values.maxOf { it.size } - 1
        ZipFile(apk).use { zip ->
            for (entry in zip.entries().asSequence()) {
                if ('/' in entry.name || !entry.name.endsWith(".dex")) continue
                zip.getInputStream(entry).use { input ->
                    val buf = ByteArray(CHUNK + keep)
                    var carry = 0
                    while (true) {
                        val n = input.read(buf, carry, CHUNK)
                        if (n < 0) break
                        val len = carry + n
                        for ((needle, bytes) in patterns) {
                            if (needle !in found && indexOf(buf, len, bytes) >= 0) found += needle
                        }
                        if (found.size == patterns.size) return found
                        carry = minOf(keep, len)
                        System.arraycopy(buf, len - carry, buf, 0, carry)
                    }
                }
            }
        }
        return found
    }

    private fun indexOf(haystack: ByteArray, length: Int, needle: ByteArray): Int {
        val first = needle[0]
        val last = length - needle.size
        var i = 0
        while (i <= last) {
            if (haystack[i] == first) {
                var j = 1
                while (j < needle.size && haystack[i + j] == needle[j]) j++
                if (j == needle.size) return i
            }
            i++
        }
        return -1
    }
}
