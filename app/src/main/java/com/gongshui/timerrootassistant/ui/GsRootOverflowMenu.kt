package com.gongshui.timerrootassistant.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import io.github.neoruaa.glasmio.glass.GlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

/** How many rows the overflow menu holds. */
internal const val GS_OVERFLOW_ITEM_COUNT = 3

/**
 * Whether the overflow menu is open.
 *
 * The flag lives in its own holder instead of in the application state, so
 * opening the menu repaints the menu and nothing else: the page, its
 * wallpaper and the navigation shell keep the pixels they already have.
 */
@Stable
internal class GsOverflowState {
    var expanded by mutableStateOf(false)
}

/**
 * The overflow menu of the toolbar.
 *
 * It reads the flag itself, so a tap on the toolbar button does not redraw
 * the page behind it.
 */
@Composable
internal fun GsToolbarOverflowMenu(
    overflow: GsOverflowState,
    menuAnchor: GlasmioMenuAnchorState,
    actions: GsRootActions,
) {
    GlasmioMenu(
        expanded = overflow.expanded,
        onExpandedChange = { overflow.expanded = it },
        itemCount = GS_OVERFLOW_ITEM_COUNT,
        menuAnchorState = menuAnchor,
        externalAnchorBounds = menuAnchor.bounds,
        expandFromAnchor = Alignment.End,
        // The liquid morph: the sheet grows out of the button that opened it.
        morphFromAnchor = true,
        anchor = {},
    ) { backdrop, close ->
        GsOverflowMenuItems(backdrop = backdrop, close = close, actions = actions)
    }
}

/**
 * The overflow menu itself.
 *
 * Both the toolbar button and the phone's bottom button open this same sheet;
 * only the anchor it grows out of differs.
 */
@Composable
internal fun GsOverflowMenuItems(
    backdrop: LayerBackdrop,
    close: () -> Unit,
    actions: GsRootActions,
) {
    GlasmioMenuItem(
        title = "分享诊断报告",
        onClick = { actions.shareReport(); close() },
        backdrop = backdrop,
        icon = { GsMenuIcon(GsIcons.Share) },
    )
    GlasmioMenuItem(
        title = "检查 Root 通道",
        onClick = { actions.checkRootChannel(); close() },
        backdrop = backdrop,
        icon = { GsMenuIcon(GsIcons.Shield) },
    )
    GlasmioMenuItem(
        title = "重启设备",
        onClick = { actions.rebootDevice(); close() },
        destructive = true,
        backdrop = backdrop,
        icon = { GsMenuIcon(GsIcons.Restart) },
    )
}
