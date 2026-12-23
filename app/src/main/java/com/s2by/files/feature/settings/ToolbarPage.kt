package com.s2by.files.feature.settings

import com.s2by.files.core.i18n.separator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.s2by.files.ui.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.s2by.files.R
import com.s2by.files.core.i18n.tr
import com.s2by.files.core.i18n.trPlural
import com.s2by.files.core.util.Formatters
import com.s2by.files.core.data.StrataSettings
import com.s2by.files.core.model.ActionLayout
import com.s2by.files.core.model.BrowseAction
import com.s2by.files.core.model.SelectionAction
import com.s2by.files.core.model.SheetAction
import com.s2by.files.core.model.SheetGroup
import com.s2by.files.core.model.Zoned
import com.s2by.files.core.model.contextual
import com.s2by.files.core.model.hint
import com.s2by.files.ui.icon
import kotlinx.coroutines.launch

enum class ToolbarTab(@StringRes val label: Int) {
    BROWSE(R.string.settings_tab_bottom_bar),
    SELECTION(R.string.settings_tab_selection),
}

private fun joinNames(names: List<String>): String = names.reduce { a, b -> tr(R.string.settings_toolbar_and, a, b) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolbarPage(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit, startTab: ToolbarTab = ToolbarTab.BROWSE) {
    var tab by rememberSaveable { mutableStateOf(startTab) }
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf(settings.actions) }
    var pending by remember { mutableStateOf<ActionLayout?>(null) }
    LaunchedEffect(settings.actions) {
        val waiting = pending
        if (waiting == null || waiting == settings.actions) {
            layout = settings.actions
            pending = null
        }
    }
    fun commit(next: ActionLayout) {
        layout = next
        pending = next
        act.actions { next }
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun spilled(names: List<String>, @PluralsRes message: Int, slots: Int) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(trPlural(message, slots, slots, joinNames(names)))
        }
    }
    SettingsPageScaffold(stringResource(R.string.settings_page_toolbar), onBack, subtitle = stringResource(R.string.settings_toolbar_subtitle), snackbar = snackbar, scrollState = scroll) {
        ConnectedChoice(
            options = ToolbarTab.entries,
            selected = tab,
            label = { tr(it.label) },
            onSelect = { tab = it },
            modifier = Modifier.padding(top = 8.dp).testTag("toolbar-tabs"),
        )
        AnimatedContent(
            targetState = tab,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.96f)) },
        ) { current ->
            Column {
                when (current) {
                    ToolbarTab.BROWSE -> {
                        var preview by remember { mutableStateOf(layout.browse) }
                        BarPreview(preview.zones[0].map { PreviewButton(it.icon, stringResource(it.label), it.hint != null) }, selecting = false)
                        SettingNote(pluralStringResource(R.plurals.settings_toolbar_bar_note, ActionLayout.BROWSE_SLOTS, ActionLayout.BROWSE_SLOTS))
                        ZoneEditor(
                            zoned = layout.browse,
                            caps = ActionLayout.BROWSE_CAPS,
                            styles = barStyles(sheet = false),
                            buttons = { zone -> zoneButtons(zone, sheet = false) },
                            label = { tr(it.label) },
                            icon = { it.icon },
                            scroll = scroll,
                            onPreview = { preview = it },
                            onChange = { commit(layout.copy(browse = it)) },
                            hint = { it.hint?.let { h -> tr(h) } },
                            onSpill = { list -> spilled(list.map { tr(it.label) }, R.plurals.settings_toolbar_spill_bar, ActionLayout.BROWSE_SLOTS) },
                        )
                        ResetButton { commit(layout.copy(browse = ActionLayout.DEFAULT_BROWSE)) }
                    }
                    ToolbarTab.SELECTION -> {
                        var preview by remember { mutableStateOf(layout.selection) }
                        BarPreview(preview.zones[0].filter { !(layout.contextRow && it.contextual) }.map { PreviewButton(it.icon, stringResource(it.label), it.hint != null) }, selecting = true)
                        SettingNote(pluralStringResource(R.plurals.settings_toolbar_selection_note, ActionLayout.SELECTION_SLOTS, ActionLayout.SELECTION_SLOTS))
                        val contextTitle = stringResource(R.string.settings_toolbar_context_row)
                        val contextSummary = stringResource(R.string.settings_toolbar_context_row_summary)
                        SettingsGroup {
                            switch(
                                title = contextTitle,
                                checked = layout.contextRow,
                                onChange = { commit(layout.copy(contextRow = it)) },
                                summary = contextSummary,
                            )
                        }
                        ZoneEditor(
                            zoned = layout.selection,
                            caps = ActionLayout.SELECTION_CAPS,
                            styles = barStyles(sheet = false),
                            buttons = { zone -> zoneButtons(zone, sheet = false) },
                            label = { tr(it.label) },
                            icon = { it.icon },
                            scroll = scroll,
                            onPreview = { preview = it },
                            onChange = { commit(layout.copy(selection = it)) },
                            hint = { it.hint?.let { h -> tr(h) } },
                            onSpill = { list -> spilled(list.map { tr(it.label) }, R.plurals.settings_toolbar_spill_bar, ActionLayout.SELECTION_SLOTS) },
                        )
                        ResetButton { commit(layout.copy(selection = ActionLayout.DEFAULT_SELECTION)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun barStyles(sheet: Boolean) = listOf(
    ZoneStyle(
        tr(if (sheet) R.string.settings_zone_quick else R.string.settings_zone_in_bar),
        tr(R.string.settings_zone_drop_here),
        MaterialShapes.Cookie9Sided,
        Tint.PRIMARY,
    ),
    ZoneStyle(
        tr(if (sheet) R.string.settings_zone_in_menu else R.string.settings_zone_in_more),
        tr(R.string.settings_zone_nothing),
        MaterialShapes.Square,
        Tint.SECONDARY,
    ),
    ZoneStyle(tr(R.string.settings_zone_hidden), tr(R.string.settings_zone_hidden_empty), MaterialShapes.Ghostish, Tint.NEUTRAL),
)

private fun zoneButtons(zone: Int, sheet: Boolean): List<ZoneButton> = when (zone) {
    0 -> listOf(
        ZoneButton(Icons.Rounded.RemoveCircleOutline, { tr(if (sheet) R.string.settings_zone_move_to_menu else R.string.settings_zone_move_to_more, it) }, zone = 1, atEnd = false),
    )
    1 -> listOf(
        ZoneButton(Icons.Rounded.AddCircleOutline, { tr(if (sheet) R.string.settings_zone_add_to_quick else R.string.settings_zone_add_to_bar, it) }, zone = 0, atEnd = true),
        ZoneButton(Icons.Rounded.VisibilityOff, { tr(R.string.settings_zone_hide, it) }, zone = 2, atEnd = true),
    )
    else -> listOf(
        ZoneButton(Icons.Rounded.Visibility, { tr(if (sheet) R.string.settings_zone_show_in_menu else R.string.settings_zone_show_in_more, it) }, zone = 1, atEnd = true),
    )
}

@Composable
private fun ResetButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.settings_toolbar_reset))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BarPreview(buttons: List<PreviewButton>, selecting: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag("toolbar-preview"),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text(
                stringResource(R.string.settings_toolbar_preview),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 10.dp, bottom = 8.dp),
            )
            val clearLabel = stringResource(R.string.common_clear_selection)
            val moreLabel = stringResource(R.string.common_more)
            Surface(shape = CircleShape, color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                val items = buildList {
                    if (selecting) {
                        add(PreviewItem("close", Icons.Rounded.Close, clearLabel))
                        add(PreviewItem("count", null, Formatters.number(3)))
                    }
                    buttons.forEach { b -> add(PreviewItem(b.label, b.icon, b.label, b.conditional)) }
                    add(PreviewItem("more", Icons.Rounded.MoreVert, moreLabel))
                }
                // Six buttons plus close, count and more need a smaller cell to fit the preview.
                val itemSize = if (items.size > 7) 38.dp else 44.dp
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    userScrollEnabled = false,
                ) {
                    items(items, key = { it.key }) { p ->
                        val description = stringResource(R.string.settings_toolbar_preview_item, p.label)
                        Box(
                            Modifier
                                .animateItem()
                                .size(itemSize)
                                .graphicsLayer { alpha = if (p.conditional) 0.4f else 1f }
                                .semantics { contentDescription = description },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (p.icon != null) {
                                Icon(p.icon, contentDescription = null, tint = colors.onSurface)
                            } else {
                                Text(p.label, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

private class PreviewItem(val key: String, val icon: ImageVector?, val label: String, val conditional: Boolean = false)

class PreviewButton(val icon: ImageVector, val label: String, val conditional: Boolean)
