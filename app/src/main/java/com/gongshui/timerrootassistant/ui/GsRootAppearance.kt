package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.neoruaa.glasmio.core.GlassColors

/** How long the interface takes to travel from one appearance to the other. */
private const val GsAppearanceDurationMillis = 320

/**
 * The colours of the interface while it travels from one appearance to the other.
 *
 * The switch is a cross-fade and not a curtain: every colour of the glass, the
 * text and the wallpaper moves from the old appearance to the new one at the
 * same time.  Nothing is covered on the way, so no control disappears while
 * the change happens.
 */
@Stable
internal class GsAppearanceState(initialDark: Boolean) {
    private val mix = Animatable(1f)
    private var rest by mutableStateOf(gsGlassColors(initialDark))
    private var from by mutableStateOf<GlassColors?>(null)
    private var to by mutableStateOf<GlassColors?>(null)

    /** The colours on the screen right now. */
    val colors: GlassColors
        get() {
            val start = from
            val end = to
            return if (start != null && end != null) {
                lerpGlassColors(start, end, mix.value)
            } else {
                rest
            }
        }

    /** Zero is the light appearance, one the dark one. */
    val darkMix: Float
        get() {
            val start = from
            val end = to
            if (start == null || end == null) return if (rest.isDark) 1f else 0f
            return if (end.isDark) mix.value else 1f - mix.value
        }

    /** Carry the interface from one appearance to the other. */
    suspend fun travel(from: GlassColors, to: GlassColors) {
        this.from = from
        this.to = to
        mix.snapTo(0f)
        mix.animateTo(1f, tween(GsAppearanceDurationMillis, easing = FastOutSlowInEasing))
        // A second switch may have taken over while this one was travelling.
        if (this.to === to) {
            rest = to
            this.from = null
            this.to = null
        }
    }
}
