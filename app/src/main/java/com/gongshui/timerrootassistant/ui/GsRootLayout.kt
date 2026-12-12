package com.gongshui.timerrootassistant.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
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

/** The tail every page keeps below its last row. */
@Composable
internal fun gsPageBottomPadding(): Dp =
    40.dp + if (rememberGsLayout() == GsLayout.Compact) GsBottomControlsClearance else 0.dp
