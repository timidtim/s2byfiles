package com.s2by.files.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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

    val colors = homeColors(cs, HomeConfig.palette, HomeConfig.catColors)
    val trackNow = if (HomeConfig.trackColor != 0) Color(HomeConfig.trackColor) else cs.onSurface.copy(alpha = 0.12f)

    SettingsPageScaffold(title = "Home screen", onBack = back) {
        SettingsGroup(title = "Card 1 · Device and storage") {
            switch("Show card", "device" !in HomeConfig.hidden, { HomeConfig.setShown(context, "device", it) })
            layoutOf(context, "device")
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
        SettingsGroup(title = "Card 2 · Quick folders") {
            switch("Show card", "quick" !in HomeConfig.hidden, { HomeConfig.setShown(context, "quick", it) })
            layoutOf(context, "quick")
        }
        SettingsGroup(title = "Card 3 · Recent") {
            switch("Show card", "recent" !in HomeConfig.hidden, { HomeConfig.setShown(context, "recent", it) })
            layoutOf(context, "recent")
        }
        SettingsGroup(title = "Card 4 · Favorites") {
            switch("Show card", "favorites" !in HomeConfig.hidden, { HomeConfig.setShown(context, "favorites", it) })
            layoutOf(context, "favorites")
        }
        SettingsGroup(title = "Card 5 · Biggest files and trash") {
            switch("Show card", "big" !in HomeConfig.hidden, { HomeConfig.setShown(context, "big", it) })
            layoutOf(context, "big")
        }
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
private fun SettingsGroupScope.layoutOf(context: android.content.Context, id: String) {
    slider(
        title = "Corner radius",
        value = HomeConfig.radius(id).toFloat(),
        range = 0f..40f,
        steps = 39,
        valueLabel = { "${it.toInt()} dp" },
        onChange = { HomeConfig.setRadius(context, id, it.toInt()) },
    )
    custom(title = "Position") {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${HomeConfig.order.indexOf(id) + 1} of ${HomeConfig.order.size}", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton({ HomeConfig.move(context, id, -1) }) { Text("Up") }
            OutlinedButton({ HomeConfig.move(context, id, 1) }) { Text("Down") }
        }
    }
}
