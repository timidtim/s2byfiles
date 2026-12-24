package com.s2by.files.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.s2by.files.core.model.BackgroundMode
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The theme's real (opaque) background color. The scheme's own background is made transparent when a custom background is on. */
val LocalBaseBackground = staticCompositionLocalOf { Color.Black }

private object BackgroundCache {
    private val entries = object : LinkedHashMap<Pair<String, Int>, ImageBitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, Int>, ImageBitmap>?): Boolean = size > 8
    }

    @Synchronized
    fun get(path: String, blurKey: Int): ImageBitmap? = entries[path to blurKey]

    @Synchronized
    fun put(path: String, blurKey: Int, image: ImageBitmap?) {
        if (image != null) entries[path to blurKey] = image
    }
}

private const val BLUR_WORK_SIZE = 360
private const val MAX_BLUR_RADIUS = 24

private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val len = if (horizontal) w else h
    val lines = if (horizontal) h else w
    val div = 2 * r + 1
    for (line in 0 until lines) {
        var sr = 0
        var sg = 0
        var sb = 0
        for (i in -r..r) {
            val c = i.coerceIn(0, len - 1)
            val p = src[if (horizontal) line * w + c else c * w + line]
            sr += (p shr 16) and 0xFF
            sg += (p shr 8) and 0xFF
            sb += p and 0xFF
        }
        for (i in 0 until len) {
            val o = if (horizontal) line * w + i else i * w + line
            dst[o] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            val ai = (i + r + 1).coerceIn(0, len - 1)
            val si = (i - r).coerceIn(0, len - 1)
            val add = src[if (horizontal) line * w + ai else ai * w + line]
            val sub = src[if (horizontal) line * w + si else si * w + line]
            sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
            sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
            sb += (add and 0xFF) - (sub and 0xFF)
        }
    }
}

private fun boxBlur(src: IntArray, w: Int, h: Int, r: Int): IntArray {
    val tmp = IntArray(w * h)
    val out = IntArray(w * h)
    blurPass(src, tmp, w, h, r, true)
    blurPass(tmp, out, w, h, r, false)
    return out
}

/** Loads the saved background. With blurKey > 0 it is shrunk, blurred and later drawn scaled back up, which is cheap and works on every Android version. */
private fun loadBackground(path: String, blurKey: Int): ImageBitmap? {
    val bitmap = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: return null
    if (blurKey <= 0) return bitmap.asImageBitmap()
    val scale = BLUR_WORK_SIZE.toFloat() / max(bitmap.width, bitmap.height)
    val w = max(1, (bitmap.width * scale).roundToInt())
    val h = max(1, (bitmap.height * scale).roundToInt())
    val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    val radius = max(1, (blurKey / 100f * MAX_BLUR_RADIUS).roundToInt())
    var current = pixels
    repeat(2) { current = boxBlur(current, w, h, radius) }
    return Bitmap.createBitmap(current, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
internal fun rememberBackgroundImage(path: String, blurKey: Int): ImageBitmap? {
    val state = produceState<ImageBitmap?>(
        initialValue = BackgroundCache.get(path, blurKey),
        key1 = path,
        key2 = blurKey,
    ) {
        if (path.isBlank()) {
            value = null
        } else {
            val cached = BackgroundCache.get(path, blurKey)
            if (cached != null) {
                value = cached
            } else {
                val loaded = withContext(Dispatchers.IO) { runCatching { loadBackground(path, blurKey) }.getOrNull() }
                BackgroundCache.put(path, blurKey, loaded)
                value = loaded
            }
        }
    }
    return state.value
}

/** Paints the custom background (color, gradient or image) over [area], which starts at the current origin. */
internal fun DrawScope.paintBackground(
    area: Size,
    mode: BackgroundMode,
    c1: Color,
    c2: Color,
    dim: Float,
    base: Color,
    image: ImageBitmap?,
    blurKey: Int,
    fx: WallpaperFxState? = null,
    blurLevels: List<ImageBitmap?> = emptyList(),
) {
    when (mode) {
        BackgroundMode.COLOR -> drawRect(c1, size = area)
        BackgroundMode.GRADIENT -> drawRect(Brush.verticalGradient(listOf(c1, c2), startY = 0f, endY = area.height), size = area)
        BackgroundMode.IMAGE -> {
            if (image != null) {
                val zoom = fx?.zoom ?: 1f
                val quality = if (blurKey > 0) FilterQuality.High else FilterQuality.Low
                // The extra blur runs through a few pre-blurred copies, fading only between neighbours, so there is never a
                // sharp picture showing through a blurred one (which looks like a milky haze, not a blur).
                val n = blurLevels.size
                val p = if (n > 0) ((fx?.blur ?: 0f) * n).coerceIn(0f, n.toFloat()) else 0f
                val lowIndex = minOf(p.toInt(), n - 1)
                val mix = p - lowIndex
                clipRect(0f, 0f, area.width, area.height) {
                    scale(zoom, zoom, pivot = Offset(area.width / 2f, area.height / 2f)) {
                        if (n == 0 || p <= 0f) {
                            drawCover(image, area, quality, 1f)
                        } else {
                            val low = if (lowIndex == 0) image else blurLevels[lowIndex - 1] ?: image
                            drawCover(low, area, if (lowIndex == 0) quality else FilterQuality.High, 1f)
                            val high = blurLevels[lowIndex]
                            if (high != null && mix > 0f) drawCover(high, area, FilterQuality.High, mix)
                        }
                    }
                }
                drawRect(base.copy(alpha = dim), size = area)
            }
        }
        BackgroundMode.NONE -> Unit
    }
}

private fun DrawScope.drawCover(image: ImageBitmap, area: Size, quality: FilterQuality, alpha: Float) {
    val iw = image.width
    val ih = image.height
    val scale = max(area.width / iw, area.height / ih)
    val dw = (iw * scale).roundToInt()
    val dh = (ih * scale).roundToInt()
    val dx = ((area.width - dw) / 2f).roundToInt()
    val dy = ((area.height - dh) / 2f).roundToInt()
    drawImage(
        image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(iw, ih),
        dstOffset = IntOffset(dx, dy),
        dstSize = IntSize(dw, dh),
        alpha = alpha,
        filterQuality = quality,
    )
}

/** How far the wallpaper is zoomed in and how much it is blurred on top of the user's own blur. Animated by [WallpaperZoom]. */
class WallpaperFxState {
    var zoom by mutableFloatStateOf(1f)
    var blur by mutableFloatStateOf(0f)
}

val WallpaperFx = WallpaperFxState()

/** Null inside a folder that has a background of its own, so that background is drawn as it is. */
val LocalWallpaperFx = staticCompositionLocalOf<WallpaperFxState?> { WallpaperFx }

/** Steps of extra blur, mildest first. */
private val FX_BLUR_KEYS = intArrayOf(20, 45, 70)

/** The blurred copies of the wallpaper that the extra blur moves through. Loaded only while a blur is wanted. */
@Composable
internal fun rememberBlurLevels(path: String, isImage: Boolean, blurKey: Int, fx: WallpaperFxState?): List<ImageBitmap?> {
    val wanted by remember(fx) { derivedStateOf { fx != null && fx.blur > 0f } }
    val use = if (isImage && wanted) path else ""
    val a = rememberBackgroundImage(use, max(blurKey, FX_BLUR_KEYS[0]))
    val b = rememberBackgroundImage(use, max(blurKey, FX_BLUR_KEYS[1]))
    val c = rememberBackgroundImage(use, max(blurKey, FX_BLUR_KEYS[2]))
    return if (use.isEmpty()) emptyList() else listOf(a, b, c)
}

private fun depthOf(path: String, root: String): Int {
    if (!path.startsWith("/")) return 0
    val rel = if (path == root || path.startsWith("$root/")) path.removePrefix(root) else path
    return rel.split('/').count { it.isNotEmpty() }
}

/**
 * Zooms the wallpaper in and blurs it while the file browser is open, a little more with every folder level, and eases it back
 * when going up or back to Home. A folder with a background of its own leaves the wallpaper alone.
 */
@Composable
fun WallpaperZoom(active: Boolean, path: String, root: String) {
    val config = rememberFolderConfig(path)
    val appearance = LocalAppearance.current
    val own = config != null && config.bgMode != BackgroundMode.NONE
    val on = active && !own
    val depth = depthOf(path, root)
    val zooming = on && appearance.browseZoom
    val zoom = if (zooming) 1f + ((0.05f + 0.03f * depth).coerceAtMost(0.4f) * appearance.browseZoomStrength).coerceAtMost(0.6f) else 1f
    val blur = if (zooming && appearance.browseBlur) (0.6f + 0.05f * depth).coerceAtMost(1f) * appearance.browseBlurStrength else 0f
    LaunchedEffect(zoom, blur) {
        val z0 = WallpaperFx.zoom
        val b0 = WallpaperFx.blur
        if (z0 == zoom && b0 == blur) return@LaunchedEffect
        animate(0f, 1f, animationSpec = tween(520, easing = FastOutSlowInEasing)) { t, _ ->
            WallpaperFx.zoom = z0 + (zoom - z0) * t
            WallpaperFx.blur = b0 + (blur - b0) * t
        }
    }
}

/**
 * Paints the user's custom background (color, gradient or image) behind this node.
 * Does nothing when no custom background is selected.
 */
@Composable
fun Modifier.appBackground(): Modifier {
    val a = LocalAppearance.current
    val base = LocalBaseBackground.current
    val backdrop = LocalGlassBackdrop.current
    val active = a.bgMode != BackgroundMode.NONE
    val isImage = active && a.bgMode == BackgroundMode.IMAGE
    val blurKey = if (isImage) (a.bgBlur.coerceIn(0f, 1f) * 100f).roundToInt() else 0
    val image = rememberBackgroundImage(if (isImage) a.bgImage else "", blurKey)
    val fx = LocalWallpaperFx.current
    val blurLevels = rememberBlurLevels(a.bgImage, isImage, blurKey, fx)
    if (!active) return this
    val c1 = Color(a.bgColor)
    val c2 = Color(a.bgColor2)
    val mode = a.bgMode
    val dim = a.bgDim
    return this
        .onGloballyPositioned {
            backdrop.origin = it.positionInWindow()
            backdrop.size = it.size
        }
        .drawBehind {
            drawRect(base)
            paintBackground(size, mode, c1, c2, dim, base, image, blurKey, fx, blurLevels)
        }
}

/** Copies a picked image into app storage, scaled to a sensible size. Returns the saved path, or null on failure. */
object BackgroundStore {
    private const val MIN_SIDE = 1080
    private const val MAX_LONG_SIDE = 2800

    fun saveFromUri(context: Context, uri: Uri): String? = saveTo(context, uri, File(context.filesDir, "backgrounds"), "bg")

    /** Saves into [dir] as <baseName>-<time>.jpg, replacing older files with the same base name. */
    fun saveTo(context: Context, uri: Uri, dir: File, baseName: String): String? {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MIN_SIDE) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val longSide = max(decoded.width, decoded.height)
            val bitmap = if (longSide > MAX_LONG_SIDE) {
                val f = MAX_LONG_SIDE.toFloat() / longSide
                Bitmap.createScaledBitmap(decoded, (decoded.width * f).roundToInt(), (decoded.height * f).roundToInt(), true)
            } else {
                decoded
            }
            dir.mkdirs()
            dir.listFiles()?.filter { it.name.startsWith("$baseName-") }?.forEach { it.delete() }
            val out = File(dir, "$baseName-${System.currentTimeMillis()}.jpg")
            out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            return out.absolutePath
        } catch (e: Exception) {
            return null
        }
    }
}
