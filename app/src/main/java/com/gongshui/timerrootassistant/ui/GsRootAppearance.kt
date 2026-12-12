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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlin.math.hypot

/** Which way an appearance change travels across the page. */
internal enum class GsCurtainDirection {
    /** The new appearance opens out of the control that was tapped. */
    Grow,

    /** The old appearance draws back into the control that was tapped. */
    Shrink,
}

/** One appearance change: where it started and what it covered. */
internal data class GsCurtain(
    /** The control that was tapped, in window coordinates. */
    val origin: Offset?,
    /** The background of the appearance that is being left. */
    val tint: Color,
    /** The direction the change travels. */
    val direction: GsCurtainDirection,
)

/**
 * The mask that carries the interface from one appearance to the other.
 *
 * The theme underneath already holds the new colours.  This layer paints the
 * old background over it and opens a circle around the control that was
 * tapped, so the new appearance is revealed from that control outwards.
 *
 * Turning the dark appearance off is the same journey in reverse: the old
 * background keeps only a disc around the control and that disc shrinks into
 * it, so the new appearance comes back from the edges of the page.
 */
@Composable
internal fun GsAppearanceCurtain(
    curtain: GsCurtain,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(curtain) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
        onFinished()
    }
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .onGloballyPositioned { windowOrigin = it.positionInWindow() },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = curtain.origin?.let { it - windowOrigin } ?: return@Canvas
            val reach = hypot(size.width.toFloat(), size.height.toFloat())
            when (curtain.direction) {
                GsCurtainDirection.Grow -> {
                    // The old appearance holds the page while a hole opens around the control.
                    drawRect(curtain.tint)
                    drawCircle(
                        color = Color.Transparent,
                        radius = progress.value * reach,
                        center = center,
                        blendMode = BlendMode.Clear,
                    )
                }

                GsCurtainDirection.Shrink -> {
                    // The old appearance keeps only the disc around the control, and the
                    // disc closes into it.
                    drawCircle(
                        color = curtain.tint,
                        radius = (1f - progress.value) * reach,
                        center = center,
                    )
                }
            }
        }
    }
}
