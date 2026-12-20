package com.s2by.files.feature.settings

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.LaunchedEffect
import android.content.Intent
import android.provider.Settings
import com.s2by.files.ui.home.CardLook
import com.s2by.files.ui.home.ScanState
import com.s2by.files.ui.home.StorageScan
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import com.s2by.files.ui.Icon
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.s2by.files.feature.color.ColorPickerDialog
import com.s2by.files.ui.home.HOME_CATS
import com.s2by.files.ui.home.HomeKind
import com.s2by.files.ui.home.MACRO_CATEGORIES
import com.s2by.files.ui.home.MACRO_ICONS
import com.s2by.files.ui.home.HOME_PALETTES
import com.s2by.files.ui.home.HomeConfig
import com.s2by.files.ui.home.homeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Settings, Look and feel, Home screen: one section per card on the home dashboard. */
@Composable
fun HomeScreenPage(back: () -> Unit) {
    val context = LocalContext.current
    remember { HomeConfig.load(context) }
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // -1 is the empty part of the chart, 0..5 are the categories.
    var picking by remember { mutableStateOf<Int?>(null) }
    // Card whose background colour is being picked, and card whose background picture is being chosen.
    var bgColorFor by remember { mutableStateOf<String?>(null) }
    var shadowPick by remember { mutableStateOf(false) }
    var bgImageFor by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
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

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = bgImageFor
        if (uri != null && target != null) scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(context.filesDir, "card-bg-${System.currentTimeMillis()}")
                    context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
                    file.path
                }.getOrNull()
            }
            if (path != null) HomeConfig.setLook(context, target, HomeConfig.look(target).copy(image = path))
        }
    }
    val bgActions = BgActions(
        onColor = { bgColorFor = it },
        onImage = { id ->
            bgImageFor = id
            bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
    )

    val colors = homeColors(cs, HomeConfig.palette, HomeConfig.catColors)
    val trackNow = if (HomeConfig.trackColor != 0) Color(HomeConfig.trackColor) else cs.onSurface.copy(alpha = 0.12f)

    val scroll = rememberScrollState()
    val sectionY = remember { mutableMapOf<String, Int>() }
    LaunchedEffect(Unit) {
        val id = HomeConfig.focus ?: return@LaunchedEffect
        HomeConfig.focus = null
        repeat(3) { withFrameNanos { } }
        sectionY[id]?.let { scroll.scrollTo(it) }
    }
    SettingsPageScaffold(title = "Home screen", onBack = back, scrollState = scroll) {
        SettingsGroup(title = "Order of the top cards") {
            custom { CardOrderEditor(context) }
        }
        SettingsGroup(title = "All cards") {
            slider(
                title = "Corner radius",
                value = HomeConfig.radius("device").toFloat(),
                range = 0f..40f,
                steps = 39,
                valueLabel = { "${it.toInt()} dp" },
                onChange = { HomeConfig.setAllRadii(context, it.toInt()) },
            )
            slider(
                title = "Background blur",
                value = HomeConfig.look("device").blur,
                range = 0f..40f,
                steps = 39,
                valueLabel = { "${it.toInt()}" },
                onChange = { HomeConfig.setAllBlur(context, it) },
            )
            switch("Shadow", HomeConfig.shadowOn, { HomeConfig.shadowOn = it; HomeConfig.save(context) }, summary = "A soft shadow under every card")
            if (HomeConfig.shadowOn) {
                slider(
                    title = "Shadow size",
                    value = HomeConfig.shadowDp.toFloat(),
                    range = 1f..32f,
                    steps = 30,
                    valueLabel = { "${it.toInt()} dp" },
                    onChange = { HomeConfig.shadowDp = it.toInt(); HomeConfig.save(context) },
                )
                slider(
                    title = "Shadow strength",
                    value = HomeConfig.shadowStrength.toFloat(),
                    range = 0f..100f,
                    steps = 19,
                    valueLabel = { "${it.toInt()}%" },
                    onChange = { HomeConfig.shadowStrength = it.toInt(); HomeConfig.save(context) },
                )
                custom(title = "Shadow colour") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton({ shadowPick = true }) {
                            Box(
                                Modifier.size(18.dp).clip(CircleShape)
                                    .background(if (HomeConfig.shadowColor != 0) Color(HomeConfig.shadowColor) else Color.Black)
                                    .border(1.dp, cs.outline, CircleShape),
                            )
                            Text("Colour", modifier = Modifier.padding(start = 8.dp))
                        }
                        OutlinedButton({ HomeConfig.shadowColor = 0; HomeConfig.save(context) }) { Text("Black") }
                    }
                }
            }
        }
        SettingsGroup(title = "General") {
            switch("Open the app on Home", HomeConfig.startOnHome, { HomeConfig.startOnHome = it; HomeConfig.save(context) })
            link(
                "Installed app sizes",
                summary = if (StorageScan.hasUsageAccess(context)) "On" else "Needs usage access",
                chevron = true,
            ) {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            link("Rescan storage", summary = "Clears the last scan; run it again from Cleanup", chevron = false) { ScanState.invalidate() }
        }
        Spacer(Modifier.height(0.dp).onGloballyPositioned { sectionY["device"] = it.positionInParent().y.toInt() })
        SettingsGroup(title = "Card 1 · Device and storage") {
            switch("Show card", "device" !in HomeConfig.hidden, { HomeConfig.setShown(context, "device", it) })
            layoutOf(context, "device", bgActions)
            custom(title = "Chart") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(HomeConfig.chart == "pie", { HomeConfig.chart = "pie"; HomeConfig.save(context) }, { Text("Pie") })
                    FilterChip(HomeConfig.chart == "bar", { HomeConfig.chart = "bar"; HomeConfig.save(context) }, { Text("Bars") })
                }
            }
            custom(title = "Colour set") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HOME_PALETTES.forEachIndexed { i, (name, _) ->
                        FilterChip(HomeConfig.palette == i, { HomeConfig.palette = i; HomeConfig.save(context) }, { Text(name) })
                    }
                }
            }
            HOME_CATS.forEachIndexed { i, cat ->
                link(cat.label, icon = cat.icon, chevron = false, trailing = { Dot(colors[i]) }) { picking = i }
            }
            link("Empty part", chevron = false, trailing = { Dot(trackNow) }) { picking = -1 }
            link("Reset colours", chevron = false) {
                HomeConfig.catColors = List(6) { 0 }
                HomeConfig.trackColor = 0
                HomeConfig.save(context)
            }
            custom(title = "Picture") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Choose image") }
                    OutlinedButton({
                        if (HomeConfig.icon.isNotEmpty()) File(HomeConfig.icon).delete()
                        HomeConfig.icon = ""
                        HomeConfig.save(context)
                    }) { Text("Phone icon") }
                }
            }
            custom(title = "Phone details") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(HomeConfig.showModel, { HomeConfig.showModel = !HomeConfig.showModel; HomeConfig.save(context) }, { Text("Model") })
                    FilterChip(HomeConfig.showRam, { HomeConfig.showRam = !HomeConfig.showRam; HomeConfig.save(context) }, { Text("RAM") })
                    FilterChip(HomeConfig.showCpu, { HomeConfig.showCpu = !HomeConfig.showCpu; HomeConfig.save(context) }, { Text("CPU") })
                    FilterChip(HomeConfig.showAndroid, { HomeConfig.showAndroid = !HomeConfig.showAndroid; HomeConfig.save(context) }, { Text("Android") })
                    FilterChip(HomeConfig.showRom, { HomeConfig.showRom = !HomeConfig.showRom; HomeConfig.save(context) }, { Text("ROM") })
                }
            }
            custom(title = "Your own text") {
                OutlinedTextField(
                    value = HomeConfig.customText,
                    onValueChange = { HomeConfig.customText = it; HomeConfig.save(context) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(0.dp).onGloballyPositioned { sectionY["quick"] = it.positionInParent().y.toInt() })
        SettingsGroup(title = "Card 2 · Categories") {
            switch("Show card", "quick" !in HomeConfig.hidden, { HomeConfig.setShown(context, "quick", it) })
            layoutOf(context, "quick", bgActions)
        }
        Spacer(Modifier.height(0.dp).onGloballyPositioned { sectionY["favorites"] = it.positionInParent().y.toInt() })
        SettingsGroup(title = "Card 3 · Favorites") {
            switch("Show card", "favorites" !in HomeConfig.hidden, { HomeConfig.setShown(context, "favorites", it) })
            layoutOf(context, "favorites", bgActions)
        }
        Spacer(Modifier.height(0.dp).onGloballyPositioned { sectionY["settings"] = it.positionInParent().y.toInt() })
        SettingsGroup(title = "Bottom cards · Settings") {
            switch("Show card", "settings" !in HomeConfig.hidden, { HomeConfig.setShown(context, "settings", it) })
            layoutOf(context, "settings", bgActions)
        }
        Spacer(Modifier.height(0.dp).onGloballyPositioned { sectionY["macro"] = it.positionInParent().y.toInt() })
        SettingsGroup(title = "Bottom cards · Macro button") {
            switch("Show card", "macro" !in HomeConfig.hidden, { HomeConfig.setShown(context, "macro", it) })
            custom(title = "Name") {
                OutlinedTextField(
                    value = HomeConfig.macroName,
                    onValueChange = { HomeConfig.macroName = it.take(20); HomeConfig.save(context) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            custom(title = "Icon") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MACRO_ICONS.forEach { (key, label, icon) ->
                        FilterChip(
                            HomeConfig.macroIcon == key,
                            { HomeConfig.macroIcon = key; HomeConfig.save(context) },
                            { Text(label) },
                            leadingIcon = { Icon(icon, contentDescription = null) },
                        )
                    }
                }
            }
            custom(title = "What it does") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("none" to "Nothing", "folder" to "Open a folder", "category" to "Open a category", "termux" to "Run in Termux").forEach { (kind, label) ->
                        FilterChip(
                            HomeConfig.macroKind == kind,
                            {
                                if (HomeConfig.macroKind != kind) HomeConfig.macroTarget = if (kind == "category") HomeKind.IMAGES.name else ""
                                HomeConfig.macroKind = kind
                                HomeConfig.save(context)
                            },
                            { Text(label) },
                        )
                    }
                }
            }
            when (HomeConfig.macroKind) {
                "folder" -> custom(title = "Folder path") {
                    OutlinedTextField(
                        value = HomeConfig.macroTarget,
                        onValueChange = { HomeConfig.macroTarget = it; HomeConfig.save(context) },
                        placeholder = { Text("/storage/emulated/0/Download") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                "category" -> custom(title = "Category") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MACRO_CATEGORIES.forEach { (label, kind) ->
                            FilterChip(HomeConfig.macroTarget == kind.name, { HomeConfig.macroTarget = kind.name; HomeConfig.save(context) }, { Text(label) })
                        }
                    }
                }
                "termux" -> custom(title = "Command") {
                    OutlinedTextField(
                        value = HomeConfig.macroTarget,
                        onValueChange = { HomeConfig.macroTarget = it; HomeConfig.save(context) },
                        placeholder = { Text("cd ~/project && git pull") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            layoutOf(context, "macro", bgActions)
        }
        Spacer(Modifier.height(0.dp).onGloballyPositioned { sectionY["trash"] = it.positionInParent().y.toInt() })
        SettingsGroup(title = "Bottom cards · Trash") {
            switch("Show card", "trash" !in HomeConfig.hidden, { HomeConfig.setShown(context, "trash", it) })
            layoutOf(context, "trash", bgActions)
        }
        Spacer(Modifier.height(0.dp).onGloballyPositioned { sectionY["cleanup"] = it.positionInParent().y.toInt() })
        SettingsGroup(title = "Bottom cards · Cleanup (Scan)") {
            switch("Show card", "cleanup" !in HomeConfig.hidden, { HomeConfig.setShown(context, "cleanup", it) })
            layoutOf(context, "cleanup", bgActions)
        }
    }

    if (shadowPick) {
        ColorPickerDialog(
            initial = HomeConfig.shadowColor.let { if (it != 0) it else 0xFF000000.toInt() },
            title = "Shadow colour",
            onPick = { picked ->
                HomeConfig.shadowColor = if (picked == 0) 0x01000000 else picked
                HomeConfig.save(context)
                shadowPick = false
            },
            onDismiss = { shadowPick = false },
        )
    }
    bgColorFor?.let { id ->
        ColorPickerDialog(
            initial = HomeConfig.look(id).color.let { if (it != 0) it else cs.surfaceContainerHigh.toArgb() },
            title = "Background colour",
            onPick = { picked ->
                HomeConfig.setLook(context, id, HomeConfig.look(id).copy(color = picked))
                bgColorFor = null
            },
            onDismiss = { bgColorFor = null },
        )
    }
    picking?.let { which ->
        ColorPickerDialog(
            initial = (if (which < 0) trackNow else colors[which]).toArgb(),
            title = if (which < 0) "Empty part" else HOME_CATS[which].label,
            onPick = { picked ->
                if (which < 0) HomeConfig.trackColor = picked
                else HomeConfig.catColors = HomeConfig.catColors.toMutableList().also { it[which] = picked }
                HomeConfig.save(context)
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        Modifier
            .size(28.dp)
            .background(color, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
    )
}

/** Corner radius and position in the stack, for one card. */
private class BgActions(val onColor: (String) -> Unit, val onImage: (String) -> Unit)

private fun SettingsGroupScope.layoutOf(context: android.content.Context, id: String, bg: BgActions) {
    slider(
        title = "Corner radius",
        value = HomeConfig.radius(id).toFloat(),
        range = 0f..40f,
        steps = 39,
        valueLabel = { "${it.toInt()} dp" },
        onChange = { HomeConfig.setRadius(context, id, it.toInt()) },
    )
    slider(
        title = "Glass",
        value = HomeConfig.glass(id).toFloat(),
        range = 0f..100f,
        steps = 19,
        valueLabel = { "${it.toInt()}%" },
        onChange = { HomeConfig.setGlass(context, id, it.toInt()) },
    )
    custom(title = "Background") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ bg.onColor(id) }) { Text("Colour") }
            OutlinedButton({ bg.onImage(id) }) { Text("Image") }
            OutlinedButton({ HomeConfig.setLook(context, id, CardLook()) }) { Text("Reset") }
        }
    }
    slider(
        title = "Background blur",
        value = HomeConfig.look(id).blur,
        range = 0f..40f,
        steps = 39,
        valueLabel = { "${it.toInt()}" },
        onChange = { HomeConfig.setLook(context, id, HomeConfig.look(id).copy(blur = it)) },
    )
    slider(
        title = "Background opacity",
        value = HomeConfig.look(id).opacity,
        range = 0.1f..1f,
        steps = 0,
        valueLabel = { "${(it * 100).toInt()}%" },
        onChange = { HomeConfig.setLook(context, id, HomeConfig.look(id).copy(opacity = it)) },
    )
}

private val CARD_NAMES = mapOf(
    "device" to "Device and storage",
    "quick" to "Categories",
    "favorites" to "Favorites",
)

/** Tiles in home-screen order. Hold the handle and drag a tile up or down; the others slide out of the way. */
@Composable
private fun CardOrderEditor(context: android.content.Context) {
    val density = LocalDensity.current
    val itemH = 52.dp
    val gap = 8.dp
    val stepPx = with(density) { (itemH + gap).toPx() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height((itemH + gap) * HomeConfig.order.size - gap)) {
        for (id in HomeConfig.order) key(id) {
            val index = HomeConfig.order.indexOf(id)
            val active = dragging == id
            val slot by animateFloatAsState(index * stepPx, label = "slot")
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(itemH)
                    .zIndex(if (active) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (active) index * stepPx + dragY else slot
                        if (active) { scaleX = 1.02f; scaleY = 1.02f }
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (active) cs.primaryContainer else cs.surfaceContainerHighest),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(itemH)
                        .pointerInput(id) {
                            detectDragGestures(
                                onDragStart = { dragging = id; dragY = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragY += amount.y
                                    val cur = HomeConfig.order.indexOf(id)
                                    val target = (cur + (dragY / stepPx).roundToInt()).coerceIn(0, HomeConfig.order.size - 1)
                                    if (target != cur) {
                                        HomeConfig.move(context, id, target - cur)
                                        dragY -= (target - cur) * stepPx
                                    }
                                },
                                onDragEnd = { dragging = null; dragY = 0f },
                                onDragCancel = { dragging = null; dragY = 0f },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.DragHandle, contentDescription = "Drag to move", tint = cs.onSurfaceVariant) }
                Text(CARD_NAMES[id].orEmpty(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (id in HomeConfig.hidden) Text("Hidden", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(end = 16.dp))
            }
        }
    }
}
