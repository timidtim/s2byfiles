package com.s2by.files.ui.home

import android.os.StatFs
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.s2by.files.ui.theme.GlassModalBottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The fill-up animation plays once per app launch, not every time the home screen is shown. */
private object FillOnce { var played = false }

private class Seg(val label: String, val bytes: Long, val color: Color)

/** First home card: phone picture and details on the left, storage chart on the right. */
@Composable
fun DeviceCard(rootPath: String, onClick: () -> Unit) {
    val context = LocalContext.current
    remember { HomeConfig.load(context) }
    val cs = MaterialTheme.colorScheme
    var settings by remember { mutableStateOf(false) }

    val usage = remember(rootPath) { runCatching { StatFs(rootPath).let { it.totalBytes to it.availableBytes } }.getOrDefault(0L to 0L) }
    val total = usage.first
    val free = usage.second
    val used = (total - free).coerceAtLeast(0L)
    val split by produceState<StorageSplit?>(HomeData.last) { value = withContext(Dispatchers.IO) { HomeData.split(context) } }
    val s = split

    val palette = HOME_PALETTES.getOrNull(HomeConfig.palette)?.second ?: listOf(
        cs.primary, cs.tertiary, cs.secondary, lerp(cs.primary, cs.tertiary, 0.5f), lerp(cs.secondary, cs.tertiary, 0.5f), cs.onSurfaceVariant.copy(alpha = 0.55f),
    )
    val known = if (s == null) 0L else s.images + s.video + s.audio + s.docs + s.apps
    val single = HomeConfig.usedColor != 0
    val segs: List<Seg> = when {
        single -> listOf(Seg("Used", used, Color(HomeConfig.usedColor)))
        s == null -> emptyList()
        else -> listOf(
            Seg("Images", s.images, palette[0]), Seg("Video", s.video, palette[1]), Seg("Audio", s.audio, palette[2]),
            Seg("Docs", s.docs, palette[3]), Seg("Apps", s.apps, palette[4]), Seg("Other", (used - known).coerceAtLeast(0L), palette[5]),
        )
    }
    val ready = single || s != null
    val grow = remember { Animatable(if (FillOnce.played) 1f else 0f) }
    LaunchedEffect(ready) {
        if (ready && !FillOnce.played) {
            grow.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
            FillOnce.played = true
        }
    }
    val track = if (HomeConfig.trackColor != 0) Color(HomeConfig.trackColor) else cs.onSurface.copy(alpha = 0.12f)
    val pct = if (total > 0L) (used * 100 / total).toInt() else 0

    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Box {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    DeviceInfoColumn(Modifier.weight(1f).padding(end = 8.dp))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (HomeConfig.chart == "bar") {
                            Text("$pct%", style = MaterialTheme.typography.headlineMedium)
                            SegmentBar(segs, total, grow.value, track, Modifier.fillMaxWidth().height(18.dp))
                        } else {
                            Box(Modifier.fillMaxWidth(0.9f).aspectRatio(1f), contentAlignment = Alignment.Center) {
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
                        )
                        Text("${Formatter.formatShortFileSize(context, free)} free", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                }
                if (!single) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (seg in segs) {
                            Row(
                                Modifier.clip(RoundedCornerShape(12.dp)).background(seg.color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(seg.color))
                                Text(seg.label, style = MaterialTheme.typography.labelMedium)
                                Text(Formatter.formatShortFileSize(context, seg.bytes), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            IconButton(onClick = { settings = true }, modifier = Modifier.align(Alignment.TopEnd)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Card settings")
            }
        }
    }
    if (settings) HomeCardSettings { settings = false }
}

@Composable
private fun SegmentBar(segs: List<Seg>, total: Long, grow: Float, track: Color, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(9.dp)).background(track)) {
        var filled = 0f
        for (seg in segs) {
            val w = if (total > 0L) seg.bytes.toFloat() / total.toFloat() * grow else 0f
            if (w > 0.001f) { Box(Modifier.weight(w).fillMaxHeight().background(seg.color)); filled += w }
        }
        val rest = 1f - filled
        if (rest > 0.001f) Spacer(Modifier.weight(rest))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeCardSettings(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(context.filesDir, "home-icon-${System.currentTimeMillis()}")
                    context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
                    file.path
                }.getOrNull()
            }
            if (path != null) {
                if (HomeConfig.icon.isNotEmpty()) File(HomeConfig.icon).delete()
                HomeConfig.icon = path
                HomeConfig.save(context)
            }
        }
    }
    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Chart", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(HomeConfig.chart == "pie", { HomeConfig.chart = "pie"; HomeConfig.save(context) }, { Text("Pie") })
                FilterChip(HomeConfig.chart == "bar", { HomeConfig.chart = "bar"; HomeConfig.save(context) }, { Text("Bar") })
            }
            Text("Colours", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HOME_PALETTES.forEachIndexed { i, (name, _) ->
                    FilterChip(HomeConfig.palette == i && HomeConfig.usedColor == 0, { HomeConfig.palette = i; HomeConfig.usedColor = 0; HomeConfig.save(context) }, { Text(name) })
                }
            }
            Text("One colour", style = MaterialTheme.typography.labelLarge)
            SwatchRow(HomeConfig.usedColor, "Off") { HomeConfig.usedColor = it; HomeConfig.save(context) }
            Text("Empty part", style = MaterialTheme.typography.labelLarge)
            SwatchRow(HomeConfig.trackColor, "Auto") { HomeConfig.trackColor = it; HomeConfig.save(context) }
            Text("Picture", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Choose image") }
                OutlinedButton({
                    if (HomeConfig.icon.isNotEmpty()) File(HomeConfig.icon).delete()
                    HomeConfig.icon = ""
                    HomeConfig.save(context)
                }) { Text("Phone icon") }
            }
            Text("Show", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(HomeConfig.showModel, { HomeConfig.showModel = !HomeConfig.showModel; HomeConfig.save(context) }, { Text("Model") })
                FilterChip(HomeConfig.showRam, { HomeConfig.showRam = !HomeConfig.showRam; HomeConfig.save(context) }, { Text("RAM") })
                FilterChip(HomeConfig.showCpu, { HomeConfig.showCpu = !HomeConfig.showCpu; HomeConfig.save(context) }, { Text("CPU") })
                FilterChip(HomeConfig.showAndroid, { HomeConfig.showAndroid = !HomeConfig.showAndroid; HomeConfig.save(context) }, { Text("Android") })
                FilterChip(HomeConfig.showRom, { HomeConfig.showRom = !HomeConfig.showRom; HomeConfig.save(context) }, { Text("ROM") })
            }
            OutlinedTextField(
                value = HomeConfig.customText,
                onValueChange = { HomeConfig.customText = it; HomeConfig.save(context) },
                label = { Text("Your own text") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SwatchRow(selected: Int, offLabel: String, onPick: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(selected == 0, { onPick(0) }, { Text(offLabel) })
        for (v in HOME_SWATCHES) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(v))
                    .border(if (selected == v) 3.dp else 1.dp, if (selected == v) cs.primary else cs.outline.copy(alpha = 0.4f), CircleShape)
                    .clickable { onPick(v) },
            )
        }
    }
}
