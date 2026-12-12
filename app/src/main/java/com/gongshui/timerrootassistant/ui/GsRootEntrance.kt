package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.Dp

/** How long the interface takes to wake up. */
private const val GsEntranceDurationMillis = 620

/**
 * The app's own opening.
 *
 * Everything settles into place once, when the window appears: the wallpaper
 * comes up first, the page follows, and the capsule arrives last.  The clock
 * is read in the draw phase, so the opening never recomposes the page.
 */
@Stable
internal class GsEntrance {
    private val progress = Animatable(0f)

    /** Open the interface. */
    suspend fun open() {
        progress.animateTo(1f, tween(GsEntranceDurationMillis, easing = FastOutSlowInEasing))
    }

    /** How much of a layer that arrives at [delay] is there. */
    fun alpha(delay: Float): Float =
        ((progress.value - delay) / (1f - delay).coerceAtLeast(0.01f)).coerceIn(0f, 1f)

    /** The distance a layer that arrives at [delay] still has to travel. */
    fun rise(delay: Float, distance: Dp): Dp = distance * (1f - alpha(delay))
}
