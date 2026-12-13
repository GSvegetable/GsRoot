package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
 * it, so the stage is a deep single colour with one soft light above the
 * top edge and a vignette that keeps the edges calm.  There are no blooms:
 * a tool about the device should not look like a festival behind the glass.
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

/**
 * The whole field: one deep colour, one light, and a vignette.
 *
 * The light sits above the top edge, so every sheet of glass catches a
 * gradient and has a direction without a picture being painted behind it.
 * The vignette keeps the corners from glowing, which is what makes a dark
 * window look deep instead of merely black.
 */
private fun DrawScope.drawStage(dark: Float) {
    val top = lerp(Color(0xFFEFEDE7), Color(0xFF0B1118), dark)
    val bottom = lerp(Color(0xFFE2DFD7), Color(0xFF03060A), dark)
    drawRect(Brush.verticalGradient(listOf(top, bottom)))
    val lightCenter = Offset(size.width * 0.5f, -size.height * 0.08f)
    val lightRadius = size.maxDimension * 0.85f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = mix(0.06f, 0.045f, dark)),
                Color.Transparent,
            ),
            center = lightCenter,
            radius = lightRadius,
        ),
        radius = lightRadius,
        center = lightCenter,
    )
    val vignette = size.maxDimension * 0.78f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                Color.Black.copy(alpha = mix(0.04f, 0.5f, dark)),
            ),
            center = center,
            radius = vignette,
        ),
        radius = vignette,
        center = center,
    )
}
