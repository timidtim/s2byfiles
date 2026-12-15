package com.s2by.files.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import kotlin.random.Random

/**
 * Own look for the icon badges in the drawer and in Settings: icon colour, background colour and background shape.
 * A style is stored per icon (by the icon's name), so an icon looks the same wherever it appears. 0 means "use the theme",
 * and a shape of -1 means "use the usual shape".
 */
object IconStyles {
    class Style(val fg: Int = 0, val bg: Int = 0, val shape: Int = -1) {
        val isDefault: Boolean get() = fg == 0 && bg == 0 && shape < 0
        fun copy(fg: Int = this.fg, bg: Int = this.bg, shape: Int = this.shape) = Style(fg, bg, shape)
    }

    private const val PREFS = "icons"

    var styles by mutableStateOf(emptyMap<String, Style>())
        private set

    fun keyOf(scope: String, icon: ImageVector): String = if (scope.isEmpty()) icon.name else "$scope.${icon.name}"

    fun load(c: Context) {
        val raw = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("styles", "").orEmpty()
        styles = raw.split(";").mapNotNull { entry ->
            val f = entry.split("|")
            if (f.size != 4) return@mapNotNull null
            val fg = f[1].toIntOrNull()
            val bg = f[2].toIntOrNull()
            val shape = f[3].toIntOrNull()
            if (fg == null || bg == null || shape == null) null else f[0] to Style(fg, bg, shape)
        }.toMap()
    }

    private fun save(c: Context) {
        val text = styles.entries.filter { !it.value.isDefault }
            .joinToString(";") { "${it.key}|${it.value.fg}|${it.value.bg}|${it.value.shape}" }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("styles", text).apply()
    }

    fun set(c: Context, key: String, style: Style) {
        styles = if (style.isDefault) styles - key else styles + (key to style)
        save(c)
    }

    fun setAll(c: Context, map: Map<String, Style>) {
        styles = map.filterValues { !it.isDefault }
        save(c)
    }
}

const val ICON_SHAPE_COUNT = 16

/** The shapes an icon background can have. Index 0 is the usual one in Settings. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun iconShape(i: Int): Shape = when (i) {
    0 -> MaterialShapes.Cookie9Sided.toShape()
    1 -> MaterialShapes.Cookie6Sided.toShape()
    2 -> MaterialShapes.Clover4Leaf.toShape()
    3 -> MaterialShapes.Cookie4Sided.toShape()
    4 -> MaterialShapes.Cookie7Sided.toShape()
    5 -> MaterialShapes.Cookie12Sided.toShape()
    6 -> MaterialShapes.Sunny.toShape()
    7 -> MaterialShapes.VerySunny.toShape()
    8 -> MaterialShapes.Gem.toShape()
    9 -> MaterialShapes.Puffy.toShape()
    10 -> MaterialShapes.PuffyDiamond.toShape()
    11 -> MaterialShapes.SoftBurst.toShape()
    12 -> MaterialShapes.Arch.toShape()
    13 -> MaterialShapes.Ghostish.toShape()
    14 -> CircleShape
    else -> RoundedCornerShape(28)
}

/**
 * An icon on a coloured, shaped background. The colours and shape the person picked win over the defaults given here.
 * With no background colour (the default for the drawer footer buttons) it is just the icon.
 */
@Composable
fun StyledIcon(
    key: String,
    icon: ImageVector,
    defaultBg: Color,
    defaultFg: Color = LocalContentColor.current,
    defaultShape: Shape = CircleShape,
    size: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    val s = IconStyles.styles[key]
    val fg = if (s != null && s.fg != 0) Color(s.fg) else defaultFg
    val bg = if (s != null && s.bg != 0) Color(s.bg) else defaultBg
    if (bg == Color.Unspecified) {
        Icon(icon, contentDescription = null, tint = fg, modifier = modifier.then(iconModifier).size(iconSize))
        return
    }
    val shape = if (s != null && s.shape >= 0) iconShape(s.shape) else defaultShape
    Box(modifier.size(size).clip(shape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = fg, modifier = iconModifier.size(iconSize))
    }
}

/** Ready-made looks, and a random one. They are applied to every icon at once. */
object IconPresets {
    val names = listOf("Default", "Mono", "Paper", "Neon", "Candy", "Sunset", "Ocean", "Forest", "Rainbow")

    private fun style(bg: Color, fg: Color, shape: Int) = IconStyles.Style(fg.toArgb(), bg.toArgb(), shape)
    private fun readable(bg: Color) = if (bg.luminance() > 0.5f) Color(0xFF1B1B1F) else Color.White

    fun build(name: String, keys: List<String>): Map<String, IconStyles.Style> {
        val n = keys.size.coerceAtLeast(2)
        val neon = listOf(0xFF00F5D4, 0xFFFF3CAC, 0xFFFEE440, 0xFF9B5DE5, 0xFF00BBF9).map { Color(it) }
        val candy = listOf(0xFFFFB5C2, 0xFFFFD6A5, 0xFFFDFFB6, 0xFFCAFFBF, 0xFF9BF6FF, 0xFFBDB2FF, 0xFFFFC6FF).map { Color(it) }
        val out = LinkedHashMap<String, IconStyles.Style>()
        keys.forEachIndexed { i, k ->
            val st = when (name) {
                "Mono" -> style(Color(0xFF3A3A40), Color(0xFFF2F2F5), 14)
                "Paper" -> style(Color(0xFFF1EDE4), Color(0xFF2B2A27), 15)
                "Neon" -> style(Color(0xFF14141F), neon[i % neon.size], 8)
                "Candy" -> style(candy[i % candy.size], Color(0xFF3A2A40), 9)
                "Sunset" -> Color.hsv(25f + 260f * i / (n - 1), 0.75f, 0.9f).let { style(it, readable(it), 6) }
                "Ocean" -> Color.hsv(175f + 55f * ((i % 6) / 5f), 0.7f, 0.75f).let { style(it, Color.White, 0) }
                "Forest" -> Color.hsv(80f + 70f * ((i % 6) / 5f), 0.6f, 0.55f).let { style(it, Color(0xFFEAF5E1), 9) }
                "Rainbow" -> Color.hsv(360f * i / n, 0.65f, 0.9f).let { style(it, readable(it), 1) }
                else -> null
            }
            if (st != null) out[k] = st
        }
        return out
    }

    fun random(keys: List<String>): Map<String, IconStyles.Style> {
        val out = LinkedHashMap<String, IconStyles.Style>()
        for (k in keys) {
            val bg = Color.hsv(Random.nextFloat() * 360f, 0.3f + Random.nextFloat() * 0.5f, 0.55f + Random.nextFloat() * 0.4f)
            out[k] = style(bg, readable(bg), Random.nextInt(ICON_SHAPE_COUNT))
        }
        return out
    }
}
