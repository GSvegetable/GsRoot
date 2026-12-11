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
 * The stage behind the glass: a flat system background plus three slowly
 * drifting colour blooms. The prototype renders them as blurred radial
 * gradients; here the same falloff is drawn as a radial brush, which keeps
 * the look without a full-screen blur pass.
 */
@Composable
fun GsRootStage(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "stage")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "drift",
    )
    val background = if (isDark) Color(0xFF050506) else Color(0xFFF2F2F7)

    Box(modifier.fillMaxSize().background(background)) {
        Bloom(
            fraction = 0.62f,
            color = Color(0xFF6E9BFF),
            alpha = if (isDark) 0.30f else 0.50f,
            drift = drift,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Bloom(
            fraction = 0.58f,
            color = Color(0xFFFFB199),
            alpha = if (isDark) 0.24f else 0.45f,
            drift = -drift,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
        Bloom(
            fraction = 0.42f,
            color = Color(0xFF9FE3C4),
            alpha = if (isDark) 0.18f else 0.36f,
            drift = drift,
            modifier = Modifier.align(Alignment.Center),
        )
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
                translationX = drift * 48f
                translationY = drift * 32f
                scaleX = 1f + drift * 0.08f
                scaleY = 1f + drift * 0.08f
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
