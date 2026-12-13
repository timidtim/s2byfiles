package com.s2by.files.ui.home

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlin.math.ceil

/** Settings of the first home card (device info + storage chart). Kept in plain preferences; read and written from the UI thread. */
object HomeConfig {
    var chart by mutableStateOf("pie")
    var palette by mutableStateOf(0)
    /** One colour for the whole used part. 0 = use the palette. */
    var usedColor by mutableStateOf(0)
    /** Colour of the unfilled track. 0 = automatic. */
    var trackColor by mutableStateOf(0)
    var icon by mutableStateOf("")
    var showModel by mutableStateOf(true)
    var showRam by mutableStateOf(true)
    var showCpu by mutableStateOf(true)
    var showAndroid by mutableStateOf(true)
    var showRom by mutableStateOf(true)
    var customText by mutableStateOf("")
    private var loaded = false

    private fun prefs(c: Context) = c.getSharedPreferences("home_card", Context.MODE_PRIVATE)

    fun load(c: Context) {
        if (loaded) return
        val p = prefs(c)
        chart = p.getString("chart", "pie") ?: "pie"
        palette = p.getInt("palette", 0)
        usedColor = p.getInt("usedColor", 0)
        trackColor = p.getInt("trackColor", 0)
        icon = p.getString("icon", "").orEmpty()
        showModel = p.getBoolean("showModel", true)
        showRam = p.getBoolean("showRam", true)
        showCpu = p.getBoolean("showCpu", true)
        showAndroid = p.getBoolean("showAndroid", true)
        showRom = p.getBoolean("showRom", true)
        customText = p.getString("customText", "").orEmpty()
        loaded = true
    }

    fun save(c: Context) {
        prefs(c).edit()
            .putString("chart", chart).putInt("palette", palette)
            .putInt("usedColor", usedColor).putInt("trackColor", trackColor)
            .putString("icon", icon)
            .putBoolean("showModel", showModel).putBoolean("showRam", showRam).putBoolean("showCpu", showCpu)
            .putBoolean("showAndroid", showAndroid).putBoolean("showRom", showRom)
            .putString("customText", customText)
            .apply()
    }
}

/** Ring and bar colours: six colours for Images, Video, Audio, Docs, Apps, Other. A null list means "use the app theme". */
val HOME_PALETTES: List<Pair<String, List<Color>?>> = listOf(
    "Theme" to null,
    "Ocean" to listOf(0xFF29B6F6, 0xFF1E88E5, 0xFF26C6DA, 0xFF5C6BC0, 0xFF00ACC1, 0xFF78909C).map { Color(it) },
    "Sunset" to listOf(0xFFFF7043, 0xFFFFA726, 0xFFEC407A, 0xFFFFCA28, 0xFFAB47BC, 0xFF8D6E63).map { Color(it) },
    "Forest" to listOf(0xFF66BB6A, 0xFF26A69A, 0xFF9CCC65, 0xFFD4E157, 0xFF43A047, 0xFF78909C).map { Color(it) },
    "Candy" to listOf(0xFFEC407A, 0xFFAB47BC, 0xFF7E57C2, 0xFFFF7043, 0xFF29B6F6, 0xFF90A4AE).map { Color(it) },
    "Mono" to listOf(0xFFFFFFFF, 0xFFCFD8DC, 0xFFB0BEC5, 0xFF90A4AE, 0xFF78909C, 0xFF546E7A).map { Color(it) },
)

val HOME_SWATCHES = listOf(0xFF42A5F5, 0xFF26C6DA, 0xFF66BB6A, 0xFFFFCA28, 0xFFFFA726, 0xFFEF5350, 0xFFEC407A, 0xFFAB47BC, 0xFFFFFFFF, 0xFF90A4AE, 0xFF263238, 0xFF000000).map { it.toInt() }

/** Facts about this phone, as label/value pairs. */
object DeviceInfo {

    private fun prop(key: String): String = runCatching {
        val cls = Class.forName("android.os.SystemProperties")
        cls.getMethod("get", String::class.java, String::class.java).invoke(null, key, "") as String
    }.getOrDefault("")

    private val ROMS = listOf(
        "ro.lineage.version" to "LineageOS",
        "ro.crdroid.version" to "crDroid",
        "ro.pixelexperience.version" to "PixelExperience",
        "ro.evolution.version" to "Evolution X",
        "ro.mi.os.version.name" to "HyperOS",
        "ro.miui.ui.version.name" to "MIUI",
        "ro.build.version.oneui" to "One UI",
        "ro.build.version.opporom" to "ColorOS",
        "ro.oxygen.version" to "OxygenOS",
        "ro.vivo.os.version" to "Funtouch OS",
        "ro.build.version.emui" to "EMUI",
        "ro.build.version.realmeui" to "realme UI",
    )

    fun model(): String {
        val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        return if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
    }

    fun ram(context: Context): String {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        val gb = ceil(info.totalMem / 1073741824.0).toInt().coerceAtLeast(1)
        return "$gb GB"
    }

    fun cpu(): String {
        val cores = Runtime.getRuntime().availableProcessors()
        val chip = if (Build.VERSION.SDK_INT >= 31) {
            listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL).filter { it.isNotBlank() && !it.equals("unknown", true) }.joinToString(" ")
        } else ""
        return "${chip.ifBlank { Build.HARDWARE }} · $cores cores"
    }

    fun android(): String = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    fun rom(): String {
        for ((key, name) in ROMS) {
            val v = prop(key)
            if (v.isNotBlank()) return "$name $v"
        }
        return if (Build.MANUFACTURER.equals("google", true)) "Stock Android" else Build.DISPLAY
    }
}
