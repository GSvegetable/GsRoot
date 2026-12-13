package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/**
 * The wallpaper the glass reads from.
 *
 * Liquid glass only shows itself when something with structure sits behind
 * it, so the stage is a quiet field of large soft blooms that drift at
 * different speeds, over a system background, finished with a faint vignette
 * that keeps the edges calm.
 */
@Composable
fun GsRootStage(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "stage")
    val slow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(34000, easing = LinearEasing), RepeatMode.Reverse),
        label = "slow",
    )
    val medium by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse),
        label = "medium",
    )
    val gentle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(42000, easing = LinearEasing), RepeatMode.Reverse),
        label = "gentle",
    )

    val base = if (isDark) Color(0xFF04070D) else Color(0xFFF2F4F7)
    Box(modifier.fillMaxSize().background(base)) {
        Bloom(
            fraction = 0.82f,
            color = Color(0xFF2F5E8F),
            alpha = if (isDark) 0.30f else 0.36f,
            drift = slow,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Bloom(
            fraction = 0.70f,
            color = Color(0xFF1C3760),
            alpha = if (isDark) 0.34f else 0.28f,
            drift = -medium,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
        Bloom(
            fraction = 0.54f,
            color = Color(0xFF3E7C9E),
            alpha = if (isDark) 0.18f else 0.26f,
            drift = gentle,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
        Bloom(
            fraction = 0.46f,
            color = Color(0xFF223F73),
            alpha = if (isDark) 0.24f else 0.22f,
            drift = -slow,
            modifier = Modifier.align(Alignment.BottomStart),
        )
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.maxDimension * 0.75f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = if (isDark) 0.38f else 0.07f),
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

@Composable
private fun Bloom(
    fraction: Float,
    color: Color,
    alpha: Float,
    drift: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize(fraction)
            .graphicsLayer {
                translationX = drift * 56f
                translationY = drift * 36f
                scaleX = 1f + drift * 0.07f
                scaleY = 1f + drift * 0.07f
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
    }
}
