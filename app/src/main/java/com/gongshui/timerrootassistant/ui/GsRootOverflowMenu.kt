package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioContextMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import kotlinx.coroutines.launch

/** How many rows the overflow menu holds. */
internal const val GsOverflowItemCount = 3

/** The height of one row. */
private val GsOverflowRowHeight = 44.dp

/** The panel's own padding, above and below the rows. */
private val GsOverflowPanelPadding = 10.dp

/** The width of the panel. */
private val GsOverflowMenuWidth = 238.dp

/** The height of the panel: three rows and the panel's padding. */
private val GsOverflowMenuHeight =
    GsOverflowRowHeight * GsOverflowItemCount + GsOverflowPanelPadding * 2

/** The gap between the control that opened the menu and the menu itself. */
private val GsOverflowMenuGap = 8.dp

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

    /** Where the control that opens the menu sits, in window coordinates. */
    var anchorBounds by mutableStateOf<Rect?>(null)

    /**
     * How far the control has collapsed into the menu, from zero to one.
     *
     * The controls read this in their draw phase, so the trigger shrinks
     * without recomposing the row it stands in.
     */
    internal val collapse = Animatable(0f)
}

/**
 * The overflow menu.
 *
 * It is drawn inside the app's own window instead of a system popup.  A popup
 * owns the whole screen until it is torn down, so the control that opened it
 * could not be pressed again while the panel was still on its way out.  Here
 * the panel is a sheet of the app's own glass: it grows out of the control
 * that opened it, and the control is free again the moment the menu closes.
 */
@Composable
internal fun GsOverflowMenuOverlay(
    overflow: GsOverflowState,
    /** The control that opens the menu, in window coordinates. */
    anchor: Rect?,
    /** The menu opens above the control instead of below it. */
    opensAbove: Boolean,
    actions: GsRootActions,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(overflow.expanded) {
        if (overflow.expanded) {
            // The trigger collapses while the panel is ejected out of it.
            launch {
                overflow.collapse.animateTo(
                    1f,
                    spring(dampingRatio = 0.9f, stiffness = 900f),
                )
            }
            progress.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 460f))
        } else {
            // The panel is absorbed first; the trigger comes back after it,
            // with a little more bounce than it left with.
            progress.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 360f))
            overflow.collapse.animateTo(0f, spring(dampingRatio = 0.64f, stiffness = 520f))
        }
    }
    val value = progress.value
    if (value <= 0f && !overflow.expanded) return
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        // A tap that no row took folds the menu away.  The catcher is only
        // there while the menu is open, so it never keeps a control from
        // being used.
        if (overflow.expanded) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = null,
                        indication = null,
                    ) { overflow.expanded = false },
            )
        }
        val bounds = anchor
        if (bounds != null) {
            val left = with(density) { (bounds.right - origin.x).toDp() } - GsOverflowMenuWidth
            val top = with(density) {
                (if (opensAbove) bounds.top - origin.y else bounds.bottom - origin.y).toDp()
            } + if (opensAbove) -GsOverflowMenuHeight - GsOverflowMenuGap else GsOverflowMenuGap
            GlasmioContextMenu(
                visible = true,
                modifier = Modifier.offset(x = left, y = top),
                backdrop = backdrop,
                animationProgress = value,
                // The panel keeps the pivot of the control that opened it, so it
                // grows out of that corner instead of out of its middle.
                transformOriginProgress = 0f,
                menuAlpha = value,
                contentAlpha = value,
                shadowAlpha = value,
                opensAbove = opensAbove,
                itemCount = GsOverflowItemCount,
                compact = true,
                heightOverride = GsOverflowMenuHeight,
                menuWidth = GsOverflowMenuWidth,
                initialTransformOrigin = TransformOrigin(1f, if (opensAbove) 1f else 0f),
            ) { childBackdrop ->
                GsOverflowMenuItems(
                    backdrop = childBackdrop,
                    close = { overflow.expanded = false },
                    actions = actions,
                )
            }
        }
    }
}

/**
 * The overflow menu itself.
 *
 * The toolbar button and the phone's bottom button open this same panel;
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
        title = "开发者",
        onClick = { actions.openDeveloper(); close() },
        backdrop = backdrop,
        icon = { GsMenuIcon(GsIcons.Info) },
    )
}
