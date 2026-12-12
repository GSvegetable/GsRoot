package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import io.github.neoruaa.glasmio.core.GlasmioTheme

/**
 * The wave that crosses the page when the state is forced to refresh.
 *
 * The band is drawn on its own, so the cost is one narrow gradient rather
 * than a full screen of glass work.
 */
@Stable
internal class GsSweepState {
    /** Bumped for every wave; the overlay watches it. */
    var token by mutableStateOf(0)

    fun trigger() {
        token++
    }
}

/**
 * A wave of colour crosses the screen, and the next page is there behind it.
 */
@Composable
internal fun GsSweepOverlay(
    state: GsSweepState,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val progress = remember { Animatable(0f) }
    var seen by remember { mutableStateOf(state.token) }
    LaunchedEffect(state.token) {
        if (state.token != seen) {
            seen = state.token
            progress.snapTo(0f)
            progress.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val value = progress.value
        if (value <= 0f) return@Canvas
        val band = size.width * 0.34f
        val center = -band + value * (size.width + band * 2f)
        val left = center - band / 2f
        rotate(degrees = -12f, pivot = Offset(center, size.height / 2f)) {
            drawRect(
                brush = Brush.linearGradient(
                    0f to Color.Transparent,
                    0.42f to colors.accent.copy(alpha = 0.04f),
                    0.5f to colors.accent.copy(alpha = 0.30f),
                    0.58f to colors.accent.copy(alpha = 0.04f),
                    1f to Color.Transparent,
                    start = Offset(left, 0f),
                    end = Offset(left + band, 0f),
                ),
                topLeft = Offset(left, -size.height * 0.2f),
                size = Size(band, size.height * 1.4f),
            )
        }
    }
}
