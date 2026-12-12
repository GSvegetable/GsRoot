package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The two shapes this interface takes.
 *
 * A tablet keeps the appearance switch and the overflow menu beside the tab
 * capsule, the way iPad puts its accessories in the toolbar. A phone has no
 * room for them there, so they move to the bottom edge and the capsule keeps
 * the whole width for its labels.
 */
internal enum class GsLayout { Compact, Regular }

/** The width that separates a phone from a tablet. */
private const val GsCompactWidthDp = 600

/** The width this window is laid out for. */
@Composable
internal fun rememberGsLayout(): GsLayout {
    val width = LocalConfiguration.current.screenWidthDp
    return if (width < GsCompactWidthDp) GsLayout.Compact else GsLayout.Regular
}

/** The room the floating controls need at the bottom of a phone. */
internal val GsBottomControlsClearance: Dp = 56.dp

/** The gap the navigation capsule keeps from the top edge of the window. */
internal val GsTopBarTopInset: Dp = 14.dp

/** The clearance the framework keeps for its own toolbar on every layout. */
internal val GsToolbarClearance: Dp = 72.dp

/** The gap between the top of the window and the phone's own title. */
internal val GsCompactTopGap: Dp = 6.dp

/**
 * The distance from the top of the window to the top of the phone's capsule:
 * the gap, the title, the version line, and the gap that follows them.
 */
internal val GsCompactCapsuleOffset: Dp = 84.dp

/**
 * The top padding the page content uses.
 *
 * The framework clears 72 dp for its toolbar on every layout. A tablet keeps
 * that clearance, because the capsule still lives in the toolbar. A phone has
 * no toolbar: its own header sits at the top of the window, so the content
 * starts there instead.
 */
@Composable
internal fun gsPagePadding(padding: PaddingValues): PaddingValues {
    if (rememberGsLayout() != GsLayout.Compact) return padding
    val direction = LocalLayoutDirection.current
    val top = (padding.calculateTopPadding() - GsToolbarClearance).coerceAtLeast(0.dp) +
        GsCompactTopGap
    return PaddingValues(
        start = padding.calculateStartPadding(direction),
        top = top,
        end = padding.calculateEndPadding(direction),
        bottom = padding.calculateBottomPadding(),
    )
}

/** The tail every page keeps below its last row. */
@Composable
internal fun gsPageBottomPadding(): Dp =
    40.dp + if (rememberGsLayout() == GsLayout.Compact) GsBottomControlsClearance else 0.dp
