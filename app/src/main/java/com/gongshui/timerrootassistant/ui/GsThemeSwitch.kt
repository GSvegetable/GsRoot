package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlin.math.hypot

/** How long the new appearance takes to sweep the window. */
private const val GsThemeMaskDurationMillis = 460

/**
 * The appearance switch's mask.
 *
 * The window is photographed before the colours change, and that photograph
 * stays on top while a growing circle cuts the new appearance out of it.  It
 * is the way Telegram changes its theme: the change is a reveal from the
 * control that was pressed, not a cross-fade of a hundred surfaces.
 */
@Stable
internal class GsThemeSwitch {
    /** The photograph of the window before the switch. */
    var image by mutableStateOf<ImageBitmap?>(null)
        private set

    /** The centre of the control that was pressed, in window coordinates. */
    var origin by mutableStateOf(Offset.Zero)

    var running by mutableStateOf(false)
        private set

    internal var token by mutableIntStateOf(0)
        private set

    /**
     * How far the reveal has come, from zero to one.
     *
     * It is a plain state instead of an Animatable because [begin] has to put
     * it back to zero in the same frame the photograph goes on top: a stale
     * one would show the new appearance for a frame, and the reveal would
     * start by jumping backwards.
     */
    internal var progress by mutableFloatStateOf(0f)
        private set

    /** Puts the photograph on top at once, before the colours change. */
    fun begin(snapshot: ImageBitmap) {
        if (running) return
        image = snapshot
        progress = 0f
        running = true
        token += 1
    }

    /** Runs the reveal; the circle starts at the pressed control. */
    suspend fun run() {
        animate(
            0f,
            1f,
            animationSpec = tween(GsThemeMaskDurationMillis, easing = FastOutSlowInEasing),
        ) { value, _ ->
            progress = value
        }
        progress = 1f
        image = null
        running = false
    }
}

/**
 * The photograph of the old appearance, with a hole that grows from [switch].
 *
 * The hole is the new appearance.  Only the draw phase reads the progress, so
 * the reveal never recomposes the page underneath it.
 */
@Composable
internal fun GsThemeMask(
    switch: GsThemeSwitch,
    modifier: Modifier = Modifier,
) {
    val image = switch.image ?: return
    var host by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { host = it.positionInWindow() }
            // The reveal is short, but a tap must not reach a control that is
            // still covered by the photograph.
            .clickable(interactionSource = null, indication = null) {},
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val origin = switch.origin - host
            val reach = maxOf(
                hypot(origin.x, origin.y),
                hypot(size.width - origin.x, origin.y),
                hypot(origin.x, size.height - origin.y),
                hypot(size.width - origin.x, size.height - origin.y),
            )
            val radius = reach * switch.progress
            val dst = IntSize(size.width.toInt(), size.height.toInt())
            // The photograph is of the window; the canvas may start a little
            // inside it.  Draw the photograph where the window is.
            val offset = IntOffset(-host.x.roundToInt(), -host.y.roundToInt())
            if (radius <= 0f) {
                drawImage(image, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.Medium)
                return@Canvas
            }
            val hole = Path().apply { addOval(Rect(center = origin, radius = radius)) }
            clipPath(hole, clipOp = ClipOp.Difference) {
                drawImage(image, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.Medium)
            }
        }
    }
    LaunchedEffect(switch.token) {
        if (switch.image != null) switch.run()
    }
}
