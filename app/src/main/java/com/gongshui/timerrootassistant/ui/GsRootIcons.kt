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
 * Glyphs transcribed from the interface prototype in `design/prototype.html`.
 *
 * They are plain stroke vectors on purpose: the app ships no icon font and no
 * symbol catalog, every glyph is a handful of strokes drawn at the exact
 * geometry the prototype uses.
 */
private fun strokeIcon(name: String, build: PathBuilder.() -> Unit): ImageVector =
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

val GsIcons = object {
    /** Wireless debugging switch. */
    val Wifi: ImageVector = strokeIcon("Wifi") {
        moveTo(5f, 12.5f)
        arcTo(10f, 10f, 0f, false, true, 19f, 12.5f)
        moveTo(8.5f, 16f)
        arcTo(5.5f, 5.5f, 0f, false, true, 15.5f, 16f)
        moveTo(12f, 19.5f)
        lineTo(12.01f, 19.5f)
    }

    /** Wireless debugging pairing. */
    val Link: ImageVector = strokeIcon("Link") {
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

    /** Shizuku service. */
    val Server: ImageVector = strokeIcon("Server") {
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

    /** Permission grant. */
    val Shield: ImageVector = strokeIcon("Shield") {
        moveTo(12f, 3f)
        lineTo(19f, 6f)
        lineTo(19f, 11.5f)
        cubicTo(19f, 15.7f, 16.1f, 19.1f, 12f, 21f)
        cubicTo(7.9f, 19.1f, 5f, 15.7f, 5f, 11.5f)
        lineTo(5f, 6f)
        close()
        moveTo(9f, 12f)
        lineTo(11.2f, 14.2f)
        lineTo(15.5f, 10f)
    }

    /** Start the exploit chain. */
    val Bolt: ImageVector = strokeIcon("Bolt") {
        moveTo(13f, 2f)
        lineTo(5f, 13.5f)
        lineTo(10.5f, 13.5f)
        lineTo(10f, 22f)
        lineTo(18f, 10.5f)
        lineTo(12.5f, 10.5f)
        close()
    }

    val Check: ImageVector = strokeIcon("Check") {
        moveTo(5f, 12.5f)
        lineTo(9.5f, 17f)
        lineTo(19f, 7.5f)
    }

    val Close: ImageVector = strokeIcon("Close") {
        moveTo(6f, 6f)
        lineTo(18f, 18f)
        moveTo(18f, 6f)
        lineTo(6f, 18f)
    }

    val Chevron: ImageVector = strokeIcon("Chevron") {
        moveTo(9f, 6f)
        lineTo(15f, 12f)
        lineTo(9f, 18f)
    }

    val Terminal: ImageVector = strokeIcon("Terminal") {
        moveTo(5f, 7f)
        lineTo(10f, 12f)
        lineTo(5f, 17f)
        moveTo(12f, 17f)
        lineTo(19f, 17f)
    }

    val Share: ImageVector = strokeIcon("Share") {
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

    /** Device panel. */
    val Device: ImageVector = strokeIcon("Device") {
        moveTo(4f, 5f)
        lineTo(20f, 5f)
        lineTo(20f, 17f)
        lineTo(4f, 17f)
        close()
        moveTo(9f, 20f)
        lineTo(15f, 20f)
    }

    /** Diagnostics panel. */
    val Document: ImageVector = strokeIcon("Document") {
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

    /** Appearance panel. */
    val Moon: ImageVector = strokeIcon("Moon") {
        moveTo(20f, 14.5f)
        arcTo(8.5f, 8.5f, 0f, true, true, 9.5f, 4f)
        arcTo(8.5f, 8.5f, 0f, false, false, 20f, 14.5f)
        close()
    }

    /** More panel. */
    val Ellipsis: ImageVector = strokeIcon("Ellipsis") {
        moveTo(6f, 12f)
        lineTo(6.01f, 12f)
        moveTo(12f, 12f)
        lineTo(12.01f, 12f)
        moveTo(18f, 12f)
        lineTo(18.01f, 12f)
    }

    /** Restart device after a failed attempt. */
    val Restart: ImageVector = strokeIcon("Restart") {
        moveTo(20f, 12f)
        arcTo(8f, 8f, 0f, true, true, 12f, 4f)
        moveTo(12f, 4f)
        lineTo(15f, 7f)
        lineTo(12f, 10f)
    }
}
