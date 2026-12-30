package com.s2by.files.ui.home

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import com.s2by.files.ui.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The fill-up animation plays once per app launch, not every time the home screen is shown. */
private object FillOnce { var played = false }

private class Seg(val bytes: Long, val color: Color)

/** The most the storage ring may measure, in pixels, so the card can't grow taller on a wide screen. 0 means no limit. */
internal val LocalRingCap = androidx.compose.runtime.compositionLocalOf { 0 }

/** First home card: phone picture and details on the left, storage chart on the right. Set up in Settings, Home screen. */
@Composable
fun DeviceCard(rootPath: String, onCategory: (Int) -> Unit, onClick: () -> Unit) {
    androidx.compose.runtime.SideEffect { com.s2by.files.core.util.PerfLog.recomposed("DeviceCard") }
    val context = LocalContext.current
    remember { HomeConfig.load(context) }
    val cs = MaterialTheme.colorScheme

    val usage = remember(rootPath) { runCatching { StatFs(rootPath).let { it.totalBytes to it.availableBytes } }.getOrDefault(0L to 0L) }
    val total = usage.first
    val free = usage.second
    val used = (total - free).coerceAtLeast(0L)
    val scan = ScanState.result
    val cached = remember { ScanState.cached(context) }
    // Without a finished scan, a quick estimate from the media index keeps the chart filled in at no cost.
    val quick by produceState<StorageSplit?>(HomeData.last) {
        if (cached == null && value == null) value = withContext(Dispatchers.IO) { HomeData.split(context) }
    }
    val five = scan?.sizes ?: cached ?: quick?.let { listOf(it.images, it.video, it.audio, it.docs, it.apps) }
    val colors = homeColors(cs, HomeConfig.palette, HomeConfig.catColors)
    val sizes = if (five == null) List(6) { 0L } else five + (used - five.sum()).coerceAtLeast(0L)
    val segs = sizes.mapIndexed { i, b -> Seg(b, colors[i]) }

    val grow = remember { Animatable(if (FillOnce.played) 1f else 0f) }
    LaunchedEffect(five != null) {
        if (five != null && !FillOnce.played) {
            grow.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
            FillOnce.played = true
        }
    }
    val track = if (HomeConfig.trackColor != 0) Color(HomeConfig.trackColor) else cs.onSurface.copy(alpha = 0.12f)
    val pct = if (total > 0L) (used * 100 / total).toInt() else 0
    val bars = HomeConfig.chart == "bar"
    // The category breakdown is tucked away until the arrow is tapped.
    var expanded by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")

    GlassCard(Modifier.fillMaxWidth(), onClick = onClick, radius = HomeConfig.radius("device").dp, look = "device") {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DeviceInfoColumn(Modifier.weight(1f).padding(end = 8.dp))
                // No spacedBy here: a gap that exists only while the hidden list is still composed makes the card jump when the animation ends.
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (bars) {
                        Text("$pct%", style = MaterialTheme.typography.headlineMedium)
                        androidx.compose.animation.AnimatedVisibility(expanded) {
                        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            segs.forEachIndexed { i, seg ->
                                Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable { onCategory(i) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(HOME_CATS[i].icon, contentDescription = HOME_CATS[i].label, tint = seg.color, modifier = Modifier.size(18.dp))
                                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(track)) {
                                        val frac = if (total > 0L) seg.bytes.toFloat() / total.toFloat() else 0f
                                        val shown = if (seg.bytes > 0L) (frac * grow.value).coerceAtLeast(0.02f * grow.value) else 0f
                                        Box(Modifier.fillMaxWidth(shown.coerceIn(0f, 1f)).fillMaxHeight().background(seg.color))
                                    }
                                    Text(
                                        Formatter.formatShortFileSize(context, seg.bytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.widthIn(min = 44.dp),
                                    )
                                }
                            }
                        }
                        }
                    } else {
                        val capPx = LocalRingCap.current
                        val ringCap = if (capPx > 0) Modifier.widthIn(max = with(androidx.compose.ui.platform.LocalDensity.current) { capPx.toDp() }) else Modifier
                        Box(Modifier.fillMaxWidth(0.9f).then(ringCap).aspectRatio(1f), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val stroke = 16.dp.toPx()
                                val d = size.minDimension - stroke
                                val topLeft = Offset(stroke / 2, stroke / 2)
                                val arc = Size(d, d)
                                drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
                                if (total > 0L) {
                                    var start = -90f
                                    for (seg in segs) {
                                        val sweep = 360f * seg.bytes.toFloat() / total.toFloat() * grow.value
                                        if (sweep > 1f) drawArc(seg.color, start, sweep - 1.5f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Butt))
                                        start += sweep
                                    }
                                }
                            }
                            Text("$pct%", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Text(
                        "${Formatter.formatShortFileSize(context, used)} of ${Formatter.formatShortFileSize(context, total)}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        if (ScanState.scanning) "${Formatter.formatShortFileSize(context, free)} free  \u00B7  scanning\u2026" else "${Formatter.formatShortFileSize(context, free)} free",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            if (!bars) androidx.compose.animation.AnimatedVisibility(expanded) {
                Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    segs.forEachIndexed { i, seg ->
                        Row(
                            Modifier.clip(RoundedCornerShape(12.dp)).clickable { onCategory(i) }.background(seg.color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(HOME_CATS[i].icon, contentDescription = HOME_CATS[i].label, tint = seg.color, modifier = Modifier.size(18.dp))
                            Text(Formatter.formatShortFileSize(context, seg.bytes), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Hide categories" else "Show categories",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable { expanded = !expanded }.padding(2.dp).graphicsLayer { rotationZ = turn },
                )
            }
        }
    }
}

@Composable
private fun DeviceInfoColumn(modifier: Modifier) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lines = remember(HomeConfig.showRam, HomeConfig.showCpu, HomeConfig.showAndroid, HomeConfig.showRom) {
        buildList {
            if (HomeConfig.showRam) add("RAM" to DeviceInfo.ram(context))
            if (HomeConfig.showCpu) add("CPU" to DeviceInfo.cpu())
            if (HomeConfig.showAndroid) add("Android" to DeviceInfo.android())
            if (HomeConfig.showRom) add("ROM" to DeviceInfo.rom())
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(cs.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            if (HomeConfig.icon.isNotEmpty()) {
                AsyncImage(model = File(HomeConfig.icon), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = cs.primary, modifier = Modifier.size(32.dp))
            }
        }
        if (HomeConfig.showModel) Text(DeviceInfo.model(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
        for ((label, value) in lines) {
            Text("$label  $value", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (HomeConfig.customText.isNotBlank()) {
            Text(HomeConfig.customText, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
