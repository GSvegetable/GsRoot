package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

/** The plain arithmetic between two numbers. */
private fun mix(from: Float, to: Float, t: Float): Float = from + (to - from) * t

/**
 * The wallpaper the glass reads from.
 *
 * Liquid glass only shows itself when something with structure sits behind
 * it, so the stage is a quiet field of large soft blooms over a system
 * background, finished with a faint vignette that keeps the edges calm.
 *
 * The field is painted once, into two pictures: one for the light appearance
 * and one for the dark one.  From then on the wallpaper is two image draws and
 * nothing else.  This matters because the wallpaper is also the layer the
 * glass samples, and that layer is recorded again on every frame in which
 * anything on the screen changes: five gradients over a 2800×2120 screen,
 * twice, would cost a frame on its own.  An image draw costs almost nothing,
 * so the page can be handed over without the wallpaper holding it back.
 *
 * [darkMix] carries the field from one appearance to the other, so the
 * wallpaper changes with the glass instead of jumping to it.
 */
@Composable
fun GsRootStage(
    darkMix: Float,
    modifier: Modifier = Modifier,
) {
    val dark = darkMix.coerceIn(0f, 1f)
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Half the resolution: the field is nothing but soft gradients, and a
        // quarter of the pixels is a quarter of the work.
        val width = (constraints.maxWidth / 2).coerceAtLeast(1)
        val height = (constraints.maxHeight / 2).coerceAtLeast(1)
        val day = remember(width, height) { stageImage(width, height, 0f, density) }
        val night = remember(width, height) { stageImage(width, height, 1f, density) }
        Canvas(Modifier.fillMaxSize()) {
            val full = IntSize(size.width.toInt(), size.height.toInt())
            if (dark < 1f) drawImage(day, dstSize = full)
            if (dark > 0f) drawImage(night, dstSize = full, alpha = dark)
        }
    }
}

/** The field of one appearance, painted once. */
private fun stageImage(width: Int, height: Int, dark: Float, density: Density): ImageBitmap {
    val bitmap = ImageBitmap(width, height, hasAlpha = false)
    CanvasDrawScope().draw(
        density,
        LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(bitmap),
        Size(width.toFloat(), height.toFloat()),
    ) {
        drawStage(dark)
    }
    return bitmap
}

/** The whole field: the system background, four blooms, and a vignette. */
private fun DrawScope.drawStage(dark: Float) {
    drawRect(lerp(Color(0xFFF2F2F7), Color(0xFF050506), dark))
    bloom(0.82f, Color(0xFF7FA8FF), mix(0.42f, 0.26f, dark), 0.5f, Alignment.TopStart)
    bloom(0.70f, Color(0xFFFFC4A8), mix(0.36f, 0.20f, dark), -0.5f, Alignment.BottomEnd)
    bloom(0.54f, Color(0xFFA8E6C8), mix(0.30f, 0.15f, dark), 0.5f, Alignment.CenterEnd)
    bloom(0.46f, Color(0xFFC7B6FF), mix(0.28f, 0.17f, dark), -0.5f, Alignment.BottomStart)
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

/**
 * One soft bloom, resting where it was drawn.
 *
 * The bloom takes [fraction] of the field, sits against [anchor], and leans
 * [drift] to one side.  Nothing about it moves: a wallpaper that drifts has
 * to redraw the whole screen on every frame, and the screen is the layer the
 * glass samples.
 */
private fun DrawScope.bloom(
    fraction: Float,
    color: Color,
    alpha: Float,
    drift: Float,
    anchor: Alignment,
) {
    val space = IntSize(size.width.toInt(), size.height.toInt())
    val box = IntSize((size.width * fraction).toInt(), (size.height * fraction).toInt())
    val topLeft = anchor.align(box, space, LayoutDirection.Ltr)
    val radius = minOf(box.width, box.height) / 2f * (1f + drift * 0.07f)
    val center = Offset(
        x = topLeft.x + box.width / 2f + drift * 28f,
        y = topLeft.y + box.height / 2f + drift * 18f,
    )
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
