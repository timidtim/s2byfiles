package com.s2by.files.ui.home

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import java.io.File
import kotlin.math.ceil

/** Settings of the first home card (device info + storage chart). Kept in plain preferences; read and written from the UI thread. */
object HomeConfig {
    /** Card whose settings section Home settings should scroll to when opened by long-pressing a card. */
    var focus: String? = null
    var chart by mutableStateOf("pie")
    var palette by mutableStateOf(0)
    /** Own colour per category (same order as [HOME_CATS]). 0 = use the palette. */
    var catColors by mutableStateOf(List(6) { 0 })
    /** Cards switched off in Settings, by id: device, quick, recent, favorites, big. */
    var hidden by mutableStateOf(emptySet<String>())
    /** Top-to-bottom order of the cards on the home screen. */
    var order by mutableStateOf(HOME_CARD_IDS)
    /** Corner radius in dp per card id; a card without an entry uses [DEFAULT_RADIUS]. */
    var radii by mutableStateOf(emptyMap<String, Int>())

    /** Glass amount 0..100 per card id: how see-through the card is and how much of the background it blurs. Not tied to the Appearance blur sliders. */
    var glass by mutableStateOf(emptyMap<String, Int>())

    var looks by mutableStateOf(emptyMap<String, CardLook>())
    /** Open the app on Home (true) or straight on the file browser. */
    var startOnHome by mutableStateOf(true)

    fun look(id: String): CardLook = looks[id] ?: CardLook()

    fun setLook(c: Context, id: String, look: CardLook) {
        val old = this.look(id)
        if (old.image.isNotEmpty() && old.image != look.image) File(old.image).delete()
        looks = looks + (id to look)
        save(c)
    }

    fun radius(id: String): Int = radii[id] ?: DEFAULT_RADIUS

    fun glass(id: String): Int = glass[id] ?: DEFAULT_GLASS

    fun setGlass(c: Context, id: String, pct: Int) {
        glass = glass + (id to pct)
        save(c)
    }

    /** One corner radius for every card. */
    fun setAllRadii(c: Context, dp: Int) {
        radii = listOf("device", "quick", "recent", "favorites", "big", "cleanup").associateWith { dp }
        save(c)
    }

    /** One background blur for every card, keeping each card's own colour, picture and opacity. */
    fun setAllBlur(c: Context, blur: Float) {
        looks = looks + listOf("device", "quick", "recent", "favorites", "big", "cleanup").associateWith { look(it).copy(blur = blur) }
        save(c)
    }

    fun setRadius(c: Context, id: String, dp: Int) {
        radii = radii + (id to dp)
        save(c)
    }

    fun move(c: Context, id: String, by: Int) {
        val from = order.indexOf(id)
        val to = from + by
        if (from < 0 || to !in order.indices) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        save(c)
    }
    /** Colour of the unfilled track. 0 = automatic. */
    var trackColor by mutableStateOf(0)
    var icon by mutableStateOf("")
    var showModel by mutableStateOf(true)
    var showRam by mutableStateOf(true)
    var showCpu by mutableStateOf(true)
    var showAndroid by mutableStateOf(true)
    var showRom by mutableStateOf(true)
    var customText by mutableStateOf("")

    /** Shadow under every home card. Off by default. [shadowColor] 0 = black. */
    var shadowOn by mutableStateOf(false)
    var shadowDp by mutableStateOf(8)
    var shadowColor by mutableStateOf(0)
    /** How dark the shadow is, 0..100. */
    var shadowStrength by mutableStateOf(60)

    /** Animated background of the device card: 0 off, see [DEVICE_FX_NAMES]. Speed 0 slow, 1 normal, 2 fast. */
    var deviceFx by mutableStateOf(0)
    var deviceFxSpeed by mutableStateOf(1)
    private var loaded = false

    private fun prefs(c: Context) = c.getSharedPreferences("home_card", Context.MODE_PRIVATE)

    /** Read everything again, after a backup was restored. */
    fun reload(c: Context) {
        loaded = false
        load(c)
    }

    fun load(c: Context) {
        if (loaded) return
        val p = prefs(c)
        chart = p.getString("chart", "pie") ?: "pie"
        palette = p.getInt("palette", 0)
        catColors = p.getString("catColors", "").orEmpty().split(",").map { it.toIntOrNull() ?: 0 }.let { l -> List(6) { l.getOrElse(it) { 0 } } }
        hidden = p.getStringSet("hidden", emptySet()).orEmpty().toSet()
        val savedOrder = p.getString("order", "").orEmpty().split(",").filter { it in HOME_CARD_IDS }.distinct()
        order = savedOrder + HOME_CARD_IDS.filter { it !in savedOrder }
        startOnHome = p.getBoolean("startOnHome", true)
        looks = p.getString("looks", "").orEmpty().split(";").mapNotNull { e ->
            val f = e.split("|")
            if (f.size != 5) return@mapNotNull null
            f[0] to CardLook(f[1].toIntOrNull() ?: 0, f[2], f[3].toFloatOrNull() ?: 0f, f[4].toFloatOrNull() ?: 1f)
        }.toMap()
        radii = p.getString("radii", "").orEmpty().split(",").mapNotNull { e ->
            val (k, v) = e.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
            v.toIntOrNull()?.let { k to it }
        }.toMap()
        glass = p.getString("glass", "").orEmpty().split(",").mapNotNull { e ->
            val (k, v) = e.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
            v.toIntOrNull()?.let { k to it }
        }.toMap()
        trackColor = p.getInt("trackColor", 0)
        icon = p.getString("icon", "").orEmpty()
        showModel = p.getBoolean("showModel", true)
        showRam = p.getBoolean("showRam", true)
        showCpu = p.getBoolean("showCpu", true)
        showAndroid = p.getBoolean("showAndroid", true)
        showRom = p.getBoolean("showRom", true)
        customText = p.getString("customText", "").orEmpty()
        shadowOn = p.getBoolean("shadowOn", false)
        shadowDp = p.getInt("shadowDp", 8).coerceIn(0, 32)
        shadowColor = p.getInt("shadowColor", 0)
        shadowStrength = p.getInt("shadowStrength", 60).coerceIn(0, 100)
        deviceFx = p.getInt("deviceFx", 0).coerceIn(0, DEVICE_FX_NAMES.size - 1)
        deviceFxSpeed = p.getInt("deviceFxSpeed", 1).coerceIn(0, 2)
        loaded = true
    }

    fun setShown(c: Context, id: String, shown: Boolean) {
        hidden = if (shown) hidden - id else hidden + id
        save(c)
    }

    fun save(c: Context) {
        prefs(c).edit()
            .putString("chart", chart).putInt("palette", palette)
            .putString("catColors", catColors.joinToString(",")).putStringSet("hidden", hidden).putBoolean("startOnHome", startOnHome).putString("looks", looks.entries.joinToString(";") { (k, v) -> "$k|${v.color}|${v.image}|${v.blur}|${v.opacity}" }).putString("order", order.joinToString(",")).putString("radii", radii.entries.joinToString(",") { "${it.key}:${it.value}" }).putInt("trackColor", trackColor)
            .putString("glass", glass.entries.joinToString(",") { "${it.key}:${it.value}" })
            .putString("icon", icon)
            .putBoolean("showModel", showModel).putBoolean("showRam", showRam).putBoolean("showCpu", showCpu)
            .putBoolean("showAndroid", showAndroid).putBoolean("showRom", showRom)
            .putString("customText", customText)
            .putBoolean("shadowOn", shadowOn).putInt("shadowDp", shadowDp).putInt("shadowColor", shadowColor).putInt("shadowStrength", shadowStrength)
            .putInt("deviceFx", deviceFx).putInt("deviceFxSpeed", deviceFxSpeed)
            .apply()
    }
}

const val DEFAULT_RADIUS = 28
const val DEFAULT_GLASS = 40

/** Card ids in their default order. */
val HOME_CARD_IDS = listOf("device", "quick", "recent", "favorites", "big", "cleanup")

/** Background of one card. colour 0 = none; opacity applies to colour and picture. */
data class CardLook(val color: Int = 0, val image: String = "", val blur: Float = 0f, val opacity: Float = 1f)

class HomeCat(val label: String, val icon: ImageVector)

val HOME_CATS = listOf(
    HomeCat("Images", Icons.Rounded.Image),
    HomeCat("Video", Icons.Rounded.Movie),
    HomeCat("Audio", Icons.Rounded.MusicNote),
    HomeCat("Docs", Icons.Rounded.Description),
    HomeCat("Apps", Icons.Rounded.Android),
    HomeCat("Other", Icons.Rounded.MoreHoriz),
)

/** The six category colours now in use: the palette, with the user's own colours on top. */
fun homeColors(cs: ColorScheme, palette: Int, own: List<Int>): List<Color> {
    val base = HOME_PALETTES.getOrNull(palette)?.second ?: listOf(
        cs.primary, cs.tertiary, cs.secondary, lerp(cs.primary, cs.tertiary, 0.5f), lerp(cs.secondary, cs.tertiary, 0.5f), cs.onSurfaceVariant.copy(alpha = 0.55f),
    )
    return base.mapIndexed { i, c -> own.getOrElse(i) { 0 }.let { if (it != 0) Color(it) else c } }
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
