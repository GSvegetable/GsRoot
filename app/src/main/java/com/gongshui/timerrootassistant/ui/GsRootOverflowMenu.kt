package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioContextMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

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
     * The morph, from the closed control (zero) to the open panel (one).
     *
     * It is geometry, not a fade: the panel's rectangle is carried from the
     * control's own rectangle to the menu's, so the glass visibly grows out
     * of the button.  The controls read it in their draw phase.
     */
    internal val collapse = Animatable(0f)
}

/**
 * The overflow menu.
 *
 * It is drawn inside the app's own window instead of a system popup.  A popup
 * owns the whole screen until it is torn down, so the control that opened it
 * could not be pressed again while the panel was still on its way out.
 *
 * The panel is not scaled from a corner: its own rectangle travels from the
 * three-dot button's rectangle to the menu's rectangle on a spring, and the
 * rows only become legible once the glass has nearly finished growing.  On
 * the way back the rectangle collapses into the button again.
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
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(overflow.expanded) {
        if (overflow.expanded) {
            visible = true
            overflow.collapse.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 380f))
        } else {
            overflow.collapse.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 430f))
            visible = false
        }
    }
    if (!visible) return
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
        val bounds = anchor ?: return@Box
        val widthPx = with(density) { GsOverflowMenuWidth.toPx() }
        val heightPx = with(density) { GsOverflowMenuHeight.toPx() }
        val gapPx = with(density) { GsOverflowMenuGap.toPx() }
        val finalLeft = bounds.right - origin.x - widthPx
        val finalTop = if (opensAbove) {
            bounds.top - origin.y - heightPx - gapPx
        } else {
            bounds.bottom - origin.y + gapPx
        }
        val triggerLeft = bounds.left - origin.x
        val triggerTop = bounds.top - origin.y
        val triggerWidth = bounds.width
        val triggerHeight = bounds.height
        GlasmioContextMenu(
            visible = true,
            modifier = Modifier
                .offset(
                    x = with(density) { finalLeft.toDp() },
                    y = with(density) { finalTop.toDp() },
                )
                .graphicsLayer {
                    // The panel's rectangle, carried from the button to the
                    // menu.  The layout stays at the destination; the draw
                    // moves and stretches it over the button.
                    val t = overflow.collapse.value
                    val width = triggerWidth + (widthPx - triggerWidth) * t
                    val height = triggerHeight + (heightPx - triggerHeight) * t
                    val left = triggerLeft + (finalLeft - triggerLeft) * t
                    val top = triggerTop + (finalTop - triggerTop) * t
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = (width / widthPx).coerceAtLeast(0.01f)
                    scaleY = (height / heightPx).coerceAtLeast(0.01f)
                    translationX = left - finalLeft
                    translationY = top - finalTop
                },
            backdrop = backdrop,
            // The framework's own entrance is switched off: this panel has
            // its own shape to grow through.
            animationProgress = 1f,
            transformOriginProgress = 1f,
            menuAlpha = 1f,
            contentAlpha = 1f,
            shadowAlpha = 1f,
            opensAbove = opensAbove,
            itemCount = GsOverflowItemCount,
            compact = true,
            heightOverride = GsOverflowMenuHeight,
            menuWidth = GsOverflowMenuWidth,
        ) { childBackdrop ->
            Column(
                Modifier.graphicsLayer {
                    // The rows arrive last, after the glass has taken the
                    // menu's shape, instead of being stretched with it.
                    alpha = ((overflow.collapse.value - 0.52f) / 0.36f).coerceIn(0f, 1f)
                },
            ) {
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
