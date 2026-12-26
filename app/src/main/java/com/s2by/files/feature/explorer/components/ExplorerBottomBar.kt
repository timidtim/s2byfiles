package com.s2by.files.feature.explorer.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.AssistChip
import androidx.compose.ui.unit.Dp
import com.s2by.files.core.model.contextual
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.West
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.FlexibleBottomAppBar
import com.s2by.files.ui.theme.LocalAppearance
import com.s2by.files.ui.theme.barAlpha
import com.s2by.files.ui.theme.GlassKind
import com.s2by.files.ui.theme.glassBlur
import com.s2by.files.ui.theme.prewarmMenuBlur
import com.s2by.files.ui.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.s2by.files.R
import com.s2by.files.core.model.BrowseAction
import com.s2by.files.core.model.BrowseContext
import com.s2by.files.core.model.SelectionAction
import com.s2by.files.core.model.SelectionContext
import com.s2by.files.core.model.Zoned
import com.s2by.files.core.model.available
import com.s2by.files.core.util.Formatters
import com.s2by.files.feature.settings.ToolbarTab
import com.s2by.files.ui.expressive.ExpressiveMenu
import com.s2by.files.ui.expressive.MenuEntry
import com.s2by.files.ui.icon

class BottomBarActions(
    val onBack: () -> Unit,
    val onForward: () -> Unit,
    val onUp: () -> Unit,
    val onHome: () -> Unit,
    val onNewFolder: () -> Unit,
    val onNewFile: () -> Unit,
    val onRefresh: () -> Unit,
    val onPaste: () -> Unit,
    val onCancelClipboard: () -> Unit,
    val onSelectAll: () -> Unit,
    val onClearSelection: () -> Unit,
    val onCopyToOther: () -> Unit,
    val onMoveToOther: () -> Unit,
    val onCopyToClipboard: () -> Unit,
    val onCutToClipboard: () -> Unit,
    val onDelete: () -> Unit,
    val onRename: () -> Unit,
    val onCompress: () -> Unit,
    val onShare: () -> Unit,
    val onProperties: () -> Unit,
    val onInvert: () -> Unit,
    val onBookmarks: () -> Unit,
    val onBookmarkFolder: () -> Unit,
    val onBookmarkSelection: () -> Unit,
    val onCreateLinks: () -> Unit,
    val onMerge: () -> Unit,
    val onCompare: () -> Unit,
    val onNewProject: () -> Unit = {},
    val onOpenTerminal: () -> Unit = {},
    val onRunProject: () -> Unit = {},
    val onSmaliToDex: () -> Unit = {},
    val onJarToDex: () -> Unit = {},
    val onFilter: () -> Unit = {},
    val onSearch: () -> Unit = {},
    val onSort: () -> Unit = {},
    val onJump: () -> Unit = {},
    val onToggleHidden: () -> Unit = {},
    val onCustomize: (ToolbarTab) -> Unit = {},
    val onMoveToVault: () -> Unit = {},
    val onRestore: () -> Unit = {},
    val onOpenWith: () -> Unit = {},
    val onExtract: () -> Unit = {},
    val onChecksum: () -> Unit = {},
    val onSplit: () -> Unit = {},
    val onEncrypt: () -> Unit = {},
    val onAddToClipboard: () -> Unit = {},
    val onShowClipboard: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExplorerBottomBar(
    selectionCount: Int,
    canBack: Boolean,
    canForward: Boolean,
    activeIsLeft: Boolean,
    dual: Boolean,
    clipboardCount: Int,
    clipboardIsMove: Boolean,
    actions: BottomBarActions,
    selectedFiles: Int = 0,
    remote: Boolean = false,
    projectLabel: String? = null,
    smaliFolder: Boolean = false,
    jarFile: Boolean = false,
    vault: Boolean = false,
    extractable: Boolean = false,
    plainFile: Boolean = false,
    encrypted: Boolean = false,
    contextRow: Boolean = false,
    browse: Zoned<BrowseAction> = com.s2by.files.core.model.ActionLayout.DEFAULT_BROWSE,
    selection: Zoned<SelectionAction> = com.s2by.files.core.model.ActionLayout.DEFAULT_SELECTION,
    showHidden: Boolean = false,
    sort: com.s2by.files.core.model.SortOrder = com.s2by.files.core.model.SortOrder(),
) {
    val motion = MaterialTheme.motionScheme
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    val current by rememberUpdatedState(actions)
    val selContext = SelectionContext(selectionCount, selectedFiles, dual, remote, smaliFolder, jarFile, vault, extractable, plainFile, encrypted, clipboard = clipboardCount > 0)
    val hasContextRow = selectionCount > 0 && contextRow && contextActions(selection, selContext).isNotEmpty()
    val barHeight by animateDpAsState(
        BottomAppBarDefaults.FlexibleBottomAppBarHeight + if (hasContextRow) 48.dp else 0.dp,
        motion.defaultSpatialSpec(),
        label = "barHeight",
    )
    FlexibleBottomAppBar(
        expandedHeight = barHeight,
        containerColor = BottomAppBarDefaults.containerColor.copy(alpha = LocalAppearance.current.barAlpha()),
        contentColor = MaterialTheme.colorScheme.onSurface,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.glassBlur(kind = GlassKind.BOTTOM_BAR).testTag("bottom-bar").pointerInput(Unit) {
            var dragged = 0f
            detectVerticalDragGestures(
                onDragStart = { dragged = 0f },
                onVerticalDrag = { change, dy ->
                    dragged += dy
                    change.consume()
                },
                onDragEnd = { if (dragged < -threshold) current.onBookmarks() },
            )
        },
    ) {
        AnimatedContent(
            targetState = selectionCount > 0,
            transitionSpec = {
                (slideInVertically(motion.defaultSpatialSpec()) { it / 2 } + fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(slideOutVertically(motion.defaultSpatialSpec()) { -it / 2 } + fadeOut(motion.fastEffectsSpec()))
            },
            label = "bottomBarMode",
            modifier = Modifier.fillMaxWidth(),
        ) { selecting ->
            if (selecting) {
                SelectionActions(selectionCount, selContext, activeIsLeft, selection, contextRow, actions)
            } else {
                val context = BrowseContext(clipboard = clipboardCount > 0, termux = !remote, project = projectLabel != null)
                BrowseActions(canBack, canForward, clipboardCount, clipboardIsMove, context, projectLabel, browse, showHidden, sort, actions)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BarButton(icon: ImageVector, description: String, enabled: Boolean = true, prewarm: Boolean = false, size: Dp = Dp.Unspecified, onClick: () -> Unit) {
    val sized = if (size != Dp.Unspecified) Modifier.size(size) else Modifier
    IconButton(onClick = onClick, enabled = enabled, shapes = IconButtonDefaults.shapes(), modifier = if (prewarm) sized.prewarmMenuBlur() else sized) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun BrowseAction.text(clipboardIsMove: Boolean, showHidden: Boolean, projectLabel: String?): String = when (this) {
    BrowseAction.PASTE -> stringResource(if (clipboardIsMove) R.string.explorer_move_here else R.string.explorer_paste_here)
    BrowseAction.HIDDEN_FILES -> stringResource(if (showHidden) R.string.common_hide_hidden else R.string.common_show_hidden)
    BrowseAction.RUN_PROJECT -> if (projectLabel != null) stringResource(R.string.explorer_run_project_kind, projectLabel) else stringResource(label)
    BrowseAction.JUMP -> stringResource(R.string.explorer_jump_to_path_more)
    else -> stringResource(label)
}

private fun BrowseAction.run(a: BottomBarActions) = when (this) {
    BrowseAction.BACK -> a.onBack()
    BrowseAction.FORWARD -> a.onForward()
    BrowseAction.NEW -> a.onNewFolder()
    BrowseAction.PASTE -> a.onPaste()
    BrowseAction.UP -> a.onUp()
    BrowseAction.HOME -> a.onHome()
    BrowseAction.REFRESH -> a.onRefresh()
    BrowseAction.BOOKMARKS -> a.onBookmarks()
    BrowseAction.BOOKMARK_FOLDER -> a.onBookmarkFolder()
    BrowseAction.SELECT_ALL -> a.onSelectAll()
    BrowseAction.RUN_PROJECT -> a.onRunProject()
    BrowseAction.TERMINAL -> a.onOpenTerminal()
    BrowseAction.FILTER -> a.onFilter()
    BrowseAction.SEARCH -> a.onSearch()
    BrowseAction.SORT -> a.onSort()
    BrowseAction.JUMP -> a.onJump()
    BrowseAction.HIDDEN_FILES -> a.onToggleHidden()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrowseActions(
    canBack: Boolean,
    canForward: Boolean,
    clipboardCount: Int,
    clipboardIsMove: Boolean,
    context: BrowseContext,
    projectLabel: String?,
    browse: Zoned<BrowseAction>,
    showHidden: Boolean,
    sort: com.s2by.files.core.model.SortOrder,
    a: BottomBarActions,
) {
    fun iconOf(action: BrowseAction): ImageVector = when {
        action == BrowseAction.HIDDEN_FILES && showHidden -> Icons.Rounded.VisibilityOff
        action == BrowseAction.SORT -> sort.icon
        else -> action.icon
    }
    val motion = MaterialTheme.motionScheme
    var newMenu by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    fun enabled(action: BrowseAction) = when (action) {
        BrowseAction.BACK -> canBack
        BrowseAction.FORWARD -> canForward
        else -> true
    }
    val newEntries = buildList {
        add(MenuEntry(stringResource(R.string.common_new_folder), Icons.Rounded.CreateNewFolder) { newMenu = false; more = false; a.onNewFolder() })
        add(MenuEntry(stringResource(R.string.common_new_file), Icons.AutoMirrored.Rounded.NoteAdd) { newMenu = false; more = false; a.onNewFile() })
        if (context.termux) add(MenuEntry(stringResource(R.string.explorer_new_project), Icons.Rounded.Code) { newMenu = false; more = false; a.onNewProject() })
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        for (action in browse.zones[0]) {
            when (action) {
                BrowseAction.PASTE -> AnimatedVisibility(
                    visible = clipboardCount > 0,
                    enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                    exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    IconButton(onClick = a.onPaste, shapes = IconButtonDefaults.shapes()) {
                        BadgedBox(badge = { Badge { Text(Formatters.number(clipboardCount.toLong())) } }) {
                            Icon(action.icon, contentDescription = action.text(clipboardIsMove, showHidden, projectLabel))
                        }
                    }
                }
                BrowseAction.NEW -> Box {
                    BarButton(action.icon, stringResource(action.label)) { newMenu = true }
                    ExpressiveMenu(expanded = newMenu, onDismiss = { newMenu = false }, groups = listOf(newEntries))
                }
                else -> if (action.available(context)) {
                    BarButton(
                        icon = iconOf(action),
                        description = action.text(clipboardIsMove, showHidden, projectLabel),
                        enabled = enabled(action),
                    ) { action.run(a) }
                }
            }
        }
        Box {
            BarButton(Icons.Rounded.MoreVert, stringResource(R.string.common_more), prewarm = true) { more = true }
            val entries = buildList {
                for (action in browse.zones[1]) {
                    if (!action.available(context)) continue
                    if (action == BrowseAction.NEW) {
                        addAll(newEntries)
                    } else {
                        add(
                            MenuEntry(
                                text = action.text(clipboardIsMove, showHidden, projectLabel),
                                icon = iconOf(action),
                                enabled = enabled(action),
                            ) { more = false; action.run(a) },
                        )
                    }
                }
            }
            val tools = buildList {
                if (clipboardCount > 0) add(MenuEntry(stringResource(R.string.explorer_show_clipboard), Icons.Rounded.ContentPaste) { more = false; a.onShowClipboard() })
                if (clipboardCount > 0) add(MenuEntry(stringResource(R.string.explorer_clear_clipboard), Icons.Rounded.LayersClear) { more = false; a.onCancelClipboard() })
                add(MenuEntry(stringResource(R.string.explorer_customize_bar), Icons.Rounded.DashboardCustomize) { more = false; a.onCustomize(ToolbarTab.BROWSE) })
            }
            ExpressiveMenu(expanded = more, onDismiss = { more = false }, groups = listOf(entries, tools))
        }
    }
}

@Composable
private fun SelectionAction.text(dual: Boolean, activeIsLeft: Boolean): String = when (this) {
    SelectionAction.COPY -> stringResource(
        when {
            !dual -> R.string.common_copy
            activeIsLeft -> R.string.explorer_copy_to_right_pane
            else -> R.string.explorer_copy_to_left_pane
        },
    )
    SelectionAction.MOVE -> stringResource(
        when {
            !dual -> R.string.explorer_cut
            activeIsLeft -> R.string.explorer_move_to_right_pane
            else -> R.string.explorer_move_to_left_pane
        },
    )
    else -> if (asks) stringResource(R.string.explorer_action_asks, stringResource(label)) else stringResource(label)
}

private fun SelectionAction.run(a: BottomBarActions, dual: Boolean) = when (this) {
    SelectionAction.COPY -> if (dual) a.onCopyToOther() else a.onCopyToClipboard()
    SelectionAction.MOVE -> if (dual) a.onMoveToOther() else a.onCutToClipboard()
    SelectionAction.DELETE -> a.onDelete()
    SelectionAction.RENAME -> a.onRename()
    SelectionAction.COMPRESS -> a.onCompress()
    SelectionAction.MERGE -> a.onMerge()
    SelectionAction.COMPARE -> a.onCompare()
    SelectionAction.SMALI_TO_DEX -> a.onSmaliToDex()
    SelectionAction.JAR_TO_DEX -> a.onJarToDex()
    SelectionAction.BOOKMARK -> a.onBookmarkSelection()
    SelectionAction.LINKS -> a.onCreateLinks()
    SelectionAction.VAULT -> a.onMoveToVault()
    SelectionAction.RESTORE -> a.onRestore()
    SelectionAction.SHARE -> a.onShare()
    SelectionAction.PROPERTIES -> a.onProperties()
    SelectionAction.SELECT_ALL -> a.onSelectAll()
    SelectionAction.INVERT -> a.onInvert()
    SelectionAction.OPEN_WITH -> a.onOpenWith()
    SelectionAction.EXTRACT -> a.onExtract()
    SelectionAction.CHECKSUM -> a.onChecksum()
    SelectionAction.SPLIT -> a.onSplit()
    SelectionAction.ENCRYPT -> a.onEncrypt()
    SelectionAction.ADD_TO_CLIPBOARD -> a.onAddToClipboard()
}

/** What the optional second row shows: actions that only apply to this particular selection, in the user's order. */
private fun contextActions(selection: Zoned<SelectionAction>, context: SelectionContext): List<SelectionAction> =
    (selection.zones[0] + selection.zones[1]).filter { it.contextual && it.available(context) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectionActions(
    count: Int,
    context: SelectionContext,
    activeIsLeft: Boolean,
    selection: Zoned<SelectionAction>,
    contextRow: Boolean,
    a: BottomBarActions,
) {
    var more by remember { mutableStateOf(false) }
    val dual = context.dual
    val chips = if (contextRow) contextActions(selection, context) else emptyList()
    val bar = selection.zones[0].filter { it.available(context) && !(contextRow && it.contextual) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Six buttons plus the close, count and more controls don't fit at 48dp on a narrow screen, so shrink to fit.
            val size = ((maxWidth - 28.dp) / (bar.size + 2)).coerceIn(36.dp, 48.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                BarButton(Icons.Rounded.Close, stringResource(R.string.common_clear_selection), size = size, onClick = a.onClearSelection)
                Text(Formatters.number(count.toLong()), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 2.dp))
                for (action in bar) {
                    if (dual && (action == SelectionAction.COPY || action == SelectionAction.MOVE)) {
                        DirectionalAction(action.icon, toRight = activeIsLeft, description = action.text(true, activeIsLeft)) { action.run(a, true) }
                    } else {
                        BarButton(action.icon, action.text(dual, activeIsLeft), size = size) { action.run(a, dual) }
                    }
                }
                Box {
                    BarButton(Icons.Rounded.MoreVert, stringResource(R.string.explorer_more_actions), prewarm = true, size = size) { more = true }
                    val entries = selection.zones[1]
                        .filter { it.available(context) && !(contextRow && it.contextual) }
                        .map { action -> MenuEntry(action.text(dual, activeIsLeft), action.icon) { more = false; action.run(a, dual) } }
                    val tools = listOf(MenuEntry(stringResource(R.string.explorer_customize_bar), Icons.Rounded.DashboardCustomize) { more = false; a.onCustomize(ToolbarTab.SELECTION) })
                    ExpressiveMenu(expanded = more, onDismiss = { more = false }, groups = listOf(entries, tools))
                }
            }
        }
        if (chips.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (action in chips) {
                    AssistChip(
                        onClick = { action.run(a, dual) },
                        label = { Text(action.text(dual, activeIsLeft), maxLines = 1) },
                        leadingIcon = { Icon(action.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DirectionalAction(icon: ImageVector, toRight: Boolean, description: String, onClick: () -> Unit) {
    val rightOnScreen = toRight != (LocalLayoutDirection.current == LayoutDirection.Rtl)
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Box {
            Icon(icon, contentDescription = description)
            Icon(
                if (rightOnScreen) Icons.Rounded.East else Icons.Rounded.West,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(14.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 4.dp),
            )
        }
    }
}
