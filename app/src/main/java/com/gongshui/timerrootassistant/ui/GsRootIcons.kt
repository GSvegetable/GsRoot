package com.gongshui.timerrootassistant.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Stroke glyphs on a 24 point grid, drawn at the same weight the system uses
 * for its own symbols. The app ships no icon font: every glyph here is a
 * handful of strokes, which keeps the package small and the weight consistent.
 */
private fun glyph(name: String, build: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = build,
        )
    }.build()

/** A full circle drawn as two half arcs. */
private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

/** A filled disc. */
private fun PathBuilder.dot(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

/** Solid glyphs, for marks that are discs rather than strokes. */
private fun filledGlyph(name: String, build: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathBuilder = build,
        )
    }.build()

object GsIcons {
    val Wifi: ImageVector = glyph("Wifi") {
        moveTo(5f, 12.5f)
        arcTo(10f, 10f, 0f, false, true, 19f, 12.5f)
        moveTo(8.5f, 16f)
        arcTo(5.5f, 5.5f, 0f, false, true, 15.5f, 16f)
        moveTo(12f, 19.5f)
        lineTo(12.01f, 19.5f)
    }

    val Link: ImageVector = glyph("Link") {
        moveTo(10f, 14f)
        arcTo(4f, 4f, 0f, false, false, 15.7f, 14f)
        lineTo(18.7f, 11f)
        arcTo(4f, 4f, 0f, false, false, 13f, 5.3f)
        lineTo(12f, 6.3f)
        moveTo(14f, 10f)
        arcTo(4f, 4f, 0f, false, false, 8.3f, 10f)
        lineTo(5.3f, 13f)
        arcTo(4f, 4f, 0f, false, false, 11f, 18.7f)
        lineTo(12f, 17.7f)
    }

    val Server: ImageVector = glyph("Server") {
        moveTo(4f, 5f)
        lineTo(20f, 5f)
        lineTo(20f, 11f)
        lineTo(4f, 11f)
        close()
        moveTo(4f, 13f)
        lineTo(20f, 13f)
        lineTo(20f, 19f)
        lineTo(4f, 19f)
        close()
        moveTo(7.5f, 8f)
        lineTo(7.51f, 8f)
        moveTo(7.5f, 16f)
        lineTo(7.51f, 16f)
    }

    val Shield: ImageVector = glyph("Shield") {
        moveTo(12f, 3f)
        lineTo(19f, 6f)
        lineTo(19f, 11.5f)
        curveTo(19f, 15.7f, 16.1f, 19.1f, 12f, 21f)
        curveTo(7.9f, 19.1f, 5f, 15.7f, 5f, 11.5f)
        lineTo(5f, 6f)
        close()
        moveTo(9f, 12f)
        lineTo(11.2f, 14.2f)
        lineTo(15.5f, 10f)
    }

    val Bolt: ImageVector = glyph("Bolt") {
        moveTo(13f, 2f)
        lineTo(5f, 13.5f)
        lineTo(10.5f, 13.5f)
        lineTo(10f, 22f)
        lineTo(18f, 10.5f)
        lineTo(12.5f, 10.5f)
        close()
    }

    val Check: ImageVector = glyph("Check") {
        moveTo(5f, 12.5f)
        lineTo(9.5f, 17f)
        lineTo(19f, 7.5f)
    }

    val Close: ImageVector = glyph("Close") {
        moveTo(6f, 6f)
        lineTo(18f, 18f)
        moveTo(18f, 6f)
        lineTo(6f, 18f)
    }

    val Chevron: ImageVector = glyph("Chevron") {
        moveTo(9f, 6f)
        lineTo(15f, 12f)
        lineTo(9f, 18f)
    }

    val Terminal: ImageVector = glyph("Terminal") {
        moveTo(5f, 7f)
        lineTo(10f, 12f)
        lineTo(5f, 17f)
        moveTo(12f, 17f)
        lineTo(19f, 17f)
    }

    val Share: ImageVector = glyph("Share") {
        moveTo(12f, 15f)
        lineTo(12f, 4f)
        moveTo(8f, 8f)
        lineTo(12f, 4f)
        lineTo(16f, 8f)
        moveTo(5f, 13f)
        lineTo(5f, 19f)
        lineTo(19f, 19f)
        lineTo(19f, 13f)
    }

    val Device: ImageVector = glyph("Device") {
        moveTo(4f, 5f)
        lineTo(20f, 5f)
        lineTo(20f, 17f)
        lineTo(4f, 17f)
        close()
        moveTo(9f, 20f)
        lineTo(15f, 20f)
    }

    val Document: ImageVector = glyph("Document") {
        moveTo(7f, 3f)
        lineTo(14f, 3f)
        lineTo(18f, 7f)
        lineTo(18f, 21f)
        lineTo(7f, 21f)
        close()
        moveTo(14f, 3f)
        lineTo(14f, 7f)
        lineTo(18f, 7f)
        moveTo(10f, 12f)
        lineTo(15f, 12f)
        moveTo(10f, 16f)
        lineTo(15f, 16f)
    }

    val Sliders: ImageVector = glyph("Sliders") {
        moveTo(4f, 7f)
        lineTo(10f, 7f)
        moveTo(16f, 7f)
        lineTo(20f, 7f)
        circle(13f, 7f, 2f)
        moveTo(4f, 17f)
        lineTo(7f, 17f)
        moveTo(13f, 17f)
        lineTo(20f, 17f)
        circle(10f, 17f, 2f)
    }

    val Info: ImageVector = glyph("Info") {
        circle(12f, 12f, 8.5f)
        moveTo(12f, 11f)
        lineTo(12f, 16.5f)
        moveTo(12f, 8f)
        lineTo(12.01f, 8f)
    }

    val Restart: ImageVector = glyph("Restart") {
        moveTo(20f, 12f)
        arcTo(8f, 8f, 0f, true, true, 12f, 4f)
        moveTo(12f, 4f)
        lineTo(15f, 7f)
        lineTo(12f, 10f)
    }

    val Moon: ImageVector = glyph("Moon") {
        moveTo(20f, 14.5f)
        arcTo(8.5f, 8.5f, 0f, true, true, 9.5f, 4f)
        arcTo(8.5f, 8.5f, 0f, false, false, 20f, 14.5f)
        close()
    }

    val More: ImageVector = filledGlyph("More") {
        dot(6f, 12f, 1.7f)
        dot(12f, 12f, 1.7f)
        dot(18f, 12f, 1.7f)
    }

    /** A magnifying glass. */
    val Search: ImageVector = glyph("Search") {
        circle(10.5f, 10.5f, 5.6f)
        moveTo(14.7f, 14.7f)
        lineTo(19.5f, 19.5f)
    }

    /** A chevron that points down. */
    val ChevronDown: ImageVector = glyph("ChevronDown") {
        moveTo(6.5f, 9.5f)
        lineTo(12f, 15f)
        lineTo(17.5f, 9.5f)
    }

    /** The mark of X. */
    val X: ImageVector = glyph("X") {
        moveTo(5f, 5f)
        lineTo(19f, 19f)
        moveTo(19f, 5f)
        lineTo(5f, 19f)
    }

    /** The paper plane of Telegram. */
    val Telegram: ImageVector = glyph("Telegram") {
        moveTo(20.8f, 4.4f)
        lineTo(3.6f, 11.1f)
        lineTo(10.6f, 13.5f)
        lineTo(20.8f, 4.4f)
        lineTo(17.5f, 19.6f)
        lineTo(10.6f, 13.5f)
    }

    val Sun: ImageVector = glyph("Sun") {
        circle(12f, 12f, 4f)
        moveTo(12f, 3f)
        lineTo(12f, 5f)
        moveTo(12f, 19f)
        lineTo(12f, 21f)
        moveTo(3f, 12f)
        lineTo(5f, 12f)
        moveTo(19f, 12f)
        lineTo(21f, 12f)
        moveTo(5.6f, 5.6f)
        lineTo(7f, 7f)
        moveTo(17f, 17f)
        lineTo(18.4f, 18.4f)
        moveTo(5.6f, 18.4f)
        lineTo(7f, 17f)
        moveTo(17f, 7f)
        lineTo(18.4f, 5.6f)
    }
}

/** The mark that stands for a destination in the primary column. */
internal fun GsTab.icon(): ImageVector = when (this) {
    GsTab.Root -> GsIcons.Bolt
    GsTab.Device -> GsIcons.Device
    GsTab.Settings -> GsIcons.Sliders
}
