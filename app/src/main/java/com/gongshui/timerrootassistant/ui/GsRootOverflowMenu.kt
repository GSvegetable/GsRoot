package com.gongshui.timerrootassistant.ui

import androidx.compose.runtime.Composable
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

/** How many rows the overflow menu holds. */
internal const val GsOverflowItemCount = 3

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
