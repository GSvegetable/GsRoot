package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** The plain arithmetic between two numbers. */
private fun mix(from: Float, to: Float, t: Float): Float = from + (to - from) * t

/**
 * The wallpaper the glass reads from.
 *
 * Liquid glass only shows itself when something with structure sits behind
 * it, so the stage is a quiet field of large soft blooms that rest at
 * different places, over a system background, finished with a faint
 * vignette that keeps the edges calm.
 *
 * The field stands still.  A wallpaper that drifts has to redraw the whole
 * screen on every frame, and that screen is the layer the glass samples: a
 * moving wallpaper would spend the frame budget of the tablet on something
 * nobody can see, and every page switch would wait for it.
 *
 * [darkMix] carries the field from the light appearance to the dark one, so
 * the wallpaper changes with the glass instead of jumping to it.
 */
@Composable
fun GsRootStage(
    darkMix: Float,
    modifier: Modifier = Modifier,
) {
    val dark = darkMix.coerceIn(0f, 1f)

    val base = lerp(Color(0xFFF2F2F7), Color(0xFF050506), dark)
    Box(modifier.fillMaxSize().background(base)) {
        Bloom(
            fraction = 0.82f,
            color = Color(0xFF7FA8FF),
            alpha = mix(0.42f, 0.26f, dark),
            drift = 0.5f,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Bloom(
            fraction = 0.70f,
            color = Color(0xFFFFC4A8),
            alpha = mix(0.36f, 0.20f, dark),
            drift = -0.5f,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
        Bloom(
            fraction = 0.54f,
            color = Color(0xFFA8E6C8),
            alpha = mix(0.30f, 0.15f, dark),
            drift = 0.5f,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
        Bloom(
            fraction = 0.46f,
            color = Color(0xFFC7B6FF),
            alpha = mix(0.28f, 0.17f, dark),
            drift = -0.5f,
            modifier = Modifier.align(Alignment.BottomStart),
        )
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.maxDimension * 0.75f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = mix(0.07f, 0.38f, dark)),
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
    }
}

/**
 * One soft bloom.
 *
 * The bloom is drawn where it rests, with its own size and its own place.
 * Nothing about it changes from frame to frame, so the sampling layer of the
 * page holds it until the appearance changes.
 */
@Composable
private fun Bloom(
    fraction: Float,
    color: Color,
    alpha: Float,
    drift: Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(fraction)) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f * (1f + drift * 0.07f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                center = center.copy(
                    x = center.x + drift * 56f,
                    y = center.y + drift * 36f,
                ),
                radius = radius,
            )
        }
    }
}
