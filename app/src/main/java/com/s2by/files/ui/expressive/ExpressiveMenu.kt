package com.s2by.files.ui.expressive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.s2by.files.ui.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.s2by.files.ui.theme.LocalGlassHost
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.s2by.files.ui.theme.GlassKind
import com.s2by.files.ui.theme.LocalAppearance
import com.s2by.files.ui.theme.blurOf
import com.s2by.files.ui.theme.glassPane
import com.s2by.files.ui.theme.MenuGate
import com.s2by.files.ui.theme.LocalMenuGate
import com.s2by.files.ui.theme.menuPop

class MenuEntry(
    val text: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val supporting: String? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveMenu(expanded: Boolean, onDismiss: () -> Unit, groups: List<List<MenuEntry>>, modifier: Modifier = Modifier) {
    val host = LocalView.current
    CompositionLocalProvider(LocalGlassHost provides host) {
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss, modifier = modifier) {
        val shown = groups.filter { it.isNotEmpty() }
        // With the menu blur on, the groups turn translucent so the blurred copy of the app shows through them.
        val glass = LocalAppearance.current.blurOf(GlassKind.MENUS) > 0f
        val tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
        val groupColor = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh
        val gate = remember { MenuGate() }
        CompositionLocalProvider(LocalMenuGate provides gate) {
        // Glass menus are laid out here instead of by Material's group and item surfaces: those paint their own container
        // inside the pane, which showed up as an uneven frame around every group.
        val width = if (glass) Modifier.widthIn(min = 112.dp, max = 280.dp).width(IntrinsicSize.Max) else Modifier
        Column(Modifier.menuPop(if (glass) gate else null).then(width).verticalScroll(rememberScrollState())) {
            shown.forEachIndexed { gi, group ->
                if (gi > 0) Spacer(Modifier.height(2.dp))
                // One blur pane per group, shaped like the group, so the slab never spills outside the rounded corners.
                val outer = 20.dp
                val inner = 4.dp
                val groupPane = RoundedCornerShape(
                    topStart = if (gi == 0) outer else inner, topEnd = if (gi == 0) outer else inner,
                    bottomStart = if (gi == shown.lastIndex) outer else inner, bottomEnd = if (gi == shown.lastIndex) outer else inner,
                )
                if (glass) {
                    Column(Modifier.fillMaxWidth().glassPane(groupPane, GlassKind.MENUS, tint = tint).clip(groupPane).padding(vertical = 4.dp)) {
                        group.forEach { entry -> GlassMenuItem(entry) }
                    }
                    return@forEachIndexed
                }
                Box {
                DropdownMenuGroup(
                    shapes = MenuDefaults.groupShape(gi, shown.size),
                    containerColor = groupColor,
                ) {
                    group.forEachIndexed { i, entry ->
                        DropdownMenuItem(
                            onClick = entry.onClick,
                            text = { Text(entry.text) },
                            shape = when {
                                group.size == 1 -> MenuDefaults.standaloneItemShape
                                i == 0 -> MenuDefaults.leadingItemShape
                                i == group.lastIndex -> MenuDefaults.trailingItemShape
                                else -> MenuDefaults.middleItemShape
                            },
                            leadingIcon = entry.icon?.let { icon ->
                                { Icon(icon, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize)) }
                            },
                            supportingText = entry.supporting?.let { s -> { Text(s) } },
                            enabled = entry.enabled,
                        )
                    }
                }
                }
            }
        }
        }
    }
    }
}

@Composable
private fun GlassMenuItem(entry: MenuEntry) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = entry.enabled, onClick = entry.onClick)
            .alpha(if (entry.enabled) 1f else 0.38f)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entry.icon?.let { icon ->
            Icon(icon, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
        }
        Column {
            Text(entry.text, style = MaterialTheme.typography.bodyLarge, color = ink)
            entry.supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
