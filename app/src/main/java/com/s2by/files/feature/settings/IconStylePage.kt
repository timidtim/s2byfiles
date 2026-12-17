package com.s2by.files.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import com.s2by.files.ui.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.s2by.files.feature.color.ColorPickerDialog
import com.s2by.files.ui.ICON_SHAPE_COUNT
import com.s2by.files.ui.IconPresets
import com.s2by.files.ui.IconStyles
import com.s2by.files.ui.StyledIcon
import com.s2by.files.ui.iconShape

/** One icon that can be restyled: how to find it (key), what to call it, and how to draw its badge at a size. */
private class IconEntry(val key: String, val label: String, val group: Int = 0, val badge: @Composable (Dp) -> Unit)

@Composable
private fun rememberIconEntries(): List<IconEntry> {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    return remember(cs) {
        fun drawer(label: String, icon: ImageVector, shape: Int) = IconEntry(IconStyles.keyOf("drawer", icon), label) { size ->
            StyledIcon(IconStyles.keyOf("drawer", icon), icon, cs.secondaryContainer, cs.onSecondaryContainer, iconShape(shape), size, size * 0.55f)
        }
        fun footer(label: String, icon: ImageVector) = IconEntry(IconStyles.keyOf("drawer", icon), label) { size ->
            StyledIcon(IconStyles.keyOf("drawer", icon), icon, Color.Unspecified, cs.onSecondaryContainer, iconShape(14), size, size * 0.55f)
        }
        buildList {
            add(drawer("Root", Icons.Rounded.Folder, 1))
            add(drawer("Storages", Icons.Rounded.Cloud, 2))
            add(drawer("Wi-Fi sharing", Icons.Rounded.Wifi, 2))
            add(drawer("Languages", Icons.Rounded.Terminal, 0))
            add(drawer("Apps", Icons.Rounded.Apps, 0))
            add(drawer("Color picker", Icons.Rounded.Palette, 0))
            add(drawer("Signing keys", Icons.Rounded.Key, 0))
            add(drawer("Plugins", Icons.Rounded.Extension, 0))
            add(
                IconEntry("drawer.vault", "Vault") { size ->
                    StyledIcon("drawer.vault", Icons.Rounded.EnhancedEncryption, cs.tertiary, cs.onTertiary, iconShape(4), size, size * 0.5f)
                },
            )
            add(footer("Recycle bin", Icons.Rounded.DeleteSweep))
            add(footer("Settings", Icons.Rounded.Settings))
            for (p in SettingsPage.entries) add(IconEntry(p.icon.name, context.getString(p.title)) { size -> SettingIcon(p.icon, p.tint, size.value.toInt()) })
            for ((label, icon) in SETTING_ICONS) if (none { it.key == icon.name }) add(IconEntry(icon.name, label) { size -> SettingIcon(icon, Tint.SECONDARY, size.value.toInt()) })
            // Icons used around the app (toolbars, menus, lists). They are restyled one by one, not by the presets.
            for ((label, icon) in UI_ICONS) if (none { it.key == icon.name }) add(IconEntry(icon.name, label, 1) { size -> SettingIcon(icon, Tint.SECONDARY, size.value.toInt()) })
        }
    }
}

/** Looks to start from, and a randomiser. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPresetControls() {
    val context = LocalContext.current
    val keys = rememberIconEntries().filter { it.group == 0 }.map { it.key }
    var allPick by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconPresets.names.forEach { name ->
                AssistChip(onClick = { IconStyles.setAll(context, IconPresets.build(name, keys)) }, label = { Text(name) })
            }
        }
        Text("Same for every icon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { allPick = 1 }, modifier = Modifier.weight(1f)) {
                Text("Icon colour", maxLines = 1)
            }
            OutlinedButton(onClick = { allPick = 2 }, modifier = Modifier.weight(1f)) {
                Text("Background", maxLines = 1)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until ICON_SHAPE_COUNT) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        .clickable { applyToAll(context, keys) { it.copy(shape = i) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(30.dp).clip(iconShape(i)).background(MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { IconStyles.setAll(context, IconPresets.random(keys)) }) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Randomise", modifier = Modifier.padding(start = 8.dp))
            }
            TextButton(onClick = { IconStyles.setAll(context, emptyMap()) }) { Text("Reset all") }
        }
    }
    if (allPick != 0) {
        ColorPickerDialog(
            initial = 0xFF6750A4.toInt(),
            title = if (allPick == 1) "Icon colour for all" else "Background for all",
            onPick = { picked ->
                val which = allPick
                allPick = 0
                val argb = if (picked == 0) 0x01000000 else picked
                applyToAll(context, keys) { if (which == 1) it.copy(fg = argb) else it.copy(bg = argb) }
            },
            onDismiss = { allPick = 0 },
        )
    }
}

/** Changes one part of every icon's style and leaves the rest as it was. */
private fun applyToAll(context: android.content.Context, keys: List<String>, change: (IconStyles.Style) -> IconStyles.Style) {
    val next = LinkedHashMap(IconStyles.styles)
    for (k in keys) next[k] = change(IconStyles.styles[k] ?: IconStyles.Style())
    IconStyles.setAll(context, next)
}

/** Every icon as a tile; tap one to change it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconStyleGrid(all: Boolean = false, group: Int? = null) {
    val every = rememberIconEntries()
    // The short list is the icons used most places; the full list lives on its own page.
    val entries = if (all) every.filter { group == null || it.group == group } else TOP_ICONS.mapNotNull { n -> every.firstOrNull { it.key == "Rounded.$n" } }
    var editing by remember { mutableStateOf<String?>(null) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEach { e ->
            Column(
                Modifier.width(72.dp).clip(RoundedCornerShape(14.dp)).clickable { editing = e.key }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                e.badge(44.dp)
                Text(e.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    every.firstOrNull { it.key == editing }?.let { IconEditor(it) { editing = null } }
}

private val TOP_ICONS = listOf("Folder", "Palette", "ContentCopy", "Android", "Image", "Key", "Delete", "Share", "Lock", "SelectAll")

/** The Icons section of Settings: looks to start from, the icons used most, and a way to every icon. */
@Composable
fun IconStylePage(onBack: () -> Unit) {
    var all by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = all) { all = false }
    if (all) {
        IconsPage { all = false }
        return
    }
    SettingsPageScaffold("Icons", onBack, subtitle = "Colours and shapes for every icon") {
        SettingsGroup("Looks") {
            custom(title = "Presets", summary = "A look for every settings and drawer icon at once, or a random one") { IconPresetControls() }
        }
        SettingsGroup("Edit icons", footer = "Icons in toolbars, menus and lists are changed one by one under All icons.") {
            custom(title = "Used most", summary = "Tap one to change it") {
                androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconStyleGrid()
                    OutlinedButton(onClick = { all = true }) { Text("All icons") }
                }
            }
        }
    }
}

/** Every icon that can be restyled, on a page of its own. */
@Composable
fun IconsPage(onBack: () -> Unit) {
    SettingsPageScaffold("All icons", onBack, subtitle = "Tap an icon to change it") {
        SettingsGroup("Settings and drawer", footer = "Rows that use the same icon share its look.") {
            custom { IconStyleGrid(all = true, group = 0) }
        }
        SettingsGroup("Toolbars, menus and lists", footer = "Leave an icon on its default and it keeps the app's normal look.") {
            custom { IconStyleGrid(all = true, group = 1) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconEditor(entry: IconEntry, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val style = IconStyles.styles[entry.key] ?: IconStyles.Style()
    var pick by remember { mutableIntStateOf(0) }
    fun change(s: IconStyles.Style) = IconStyles.set(context, entry.key, s)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        entry.badge(64.dp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pick = 1 }, modifier = Modifier.weight(1f)) {
                        Swatch(style.fg)
                        Text("Icon", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = { pick = 2 }, modifier = Modifier.weight(1f)) {
                        Swatch(style.bg)
                        Text("Background", modifier = Modifier.padding(start = 8.dp), maxLines = 1)
                    }
                }
                Text("Shape", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = style.shape < 0, onClick = { change(IconStyles.Style(style.fg, style.bg, -1)) }, label = { Text("Default") })
                    for (i in 0 until ICON_SHAPE_COUNT) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (style.shape == i) cs.primaryContainer else Color.Transparent)
                                .clickable { change(IconStyles.Style(style.fg, style.bg, i)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(30.dp).clip(iconShape(i)).background(cs.onSurfaceVariant))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = { change(IconStyles.Style()) }) { Text("Reset") } },
    )

    if (pick != 0) {
        ColorPickerDialog(
            initial = (if (pick == 1) style.fg else style.bg).takeIf { it != 0 } ?: 0xFF6750A4.toInt(),
            title = if (pick == 1) "Icon colour" else "Background colour",
            onPick = { picked ->
                val which = pick
                pick = 0
                val argb = if (picked == 0) 0x01000000 else picked
                change(if (which == 1) IconStyles.Style(argb, style.bg, style.shape) else IconStyles.Style(style.fg, argb, style.shape))
            },
            onDismiss = { pick = 0 },
        )
    }
}

@Composable
private fun Swatch(color: Int) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(18.dp).clip(CircleShape).background(if (color != 0) Color(color) else cs.surfaceVariant).border(1.dp, cs.outline, CircleShape),
    )
}
