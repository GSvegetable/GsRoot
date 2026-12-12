package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize
import kotlin.math.hypot

/** One appearance change: where it started and what it covered. */
internal data class GsCurtain(
    /** The control that was tapped, in window coordinates. */
    val origin: Offset?,
    /** The background of the appearance that is being left. */
    val tint: Color,
)

/**
 * The mask that carries the interface from one appearance to the other.
 *
 * The theme underneath already holds the new colours.  This layer paints the
 * old background over it and opens a circle around the control that was
 * tapped, so the new appearance is revealed from that control outwards, the
 * way a chat client changes its theme.
 */
@Composable
internal fun GsAppearanceCurtain(
    curtain: GsCurtain,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(curtain) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        onFinished()
    }
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .onGloballyPositioned {
                windowOrigin = it.positionInWindow()
                size = it.size
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(curtain.tint)
            val center = curtain.origin?.let { it - windowOrigin } ?: return@Canvas
            val radius = progress.value * hypot(size.width.toFloat(), size.height.toFloat())
            drawCircle(Color.Transparent, radius = radius, center = center, blendMode = BlendMode.Clear)
        }
    }
}