package com.gongshui.timerrootassistant.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlassColors
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors

/**
 * The glass of this app.
 *
 * The system material is tinted enough to hide what is behind it.  A tool that
 * reports on the device should let the device show through, so the tint is
 * thinner and the diffusion that spreads it is weaker.
 */
internal fun gsGlassColors(isDark: Boolean): GlassColors {
    val base = defaultGlassColors(isDark)
    return base.copy(
        accent = if (isDark) Color(0xFF7FADE8) else Color(0xFF234A78),
        // Prominent buttons use this surface rather than the accent tint.
        // Keep the primary action in the same deep-blue identity as the app.
        prominentContainer = Color(0xFF234A78),
        container = base.container.copy(alpha = if (isDark) 0.40f else 0.46f),
    )
}

/**
 * One appearance carried into another.
 *
 * Every colour moves on the same clock, so the interface changes as a single
 * thing instead of one surface at a time.
 */
internal fun lerpGlassColors(from: GlassColors, to: GlassColors, t: Float): GlassColors {
    val f = t.coerceIn(0f, 1f)
    return GlassColors(
        isDark = to.isDark,
        accent = lerp(from.accent, to.accent, f),
        content = lerp(from.content, to.content, f),
        secondaryContent = lerp(from.secondaryContent, to.secondaryContent, f),
        container = lerp(from.container, to.container, f),
        prominentContainer = lerp(from.prominentContainer, to.prominentContainer, f),
        subtleStroke = lerp(from.subtleStroke, to.subtleStroke, f),
        groupedBackground = lerp(from.groupedBackground, to.groupedBackground, f),
        elevatedBackground = lerp(from.elevatedBackground, to.elevatedBackground, f),
        separator = lerp(from.separator, to.separator, f),
        tertiaryContent = lerp(from.tertiaryContent, to.tertiaryContent, f),
        destructive = lerp(from.destructive, to.destructive, f),
    )
}

/** Less tint, more see-through: the same spread, a thinner colour. */
internal val gsGlassAppearance: GlassAppearance = GlassAppearance(glassDiffusion = 0.32f)

/** The theme every window of this app is drawn in. */
@Composable
internal fun GsRootTheme(
    isDark: Boolean,
    colors: GlassColors = gsGlassColors(isDark),
    content: @Composable () -> Unit,
) {
    GlasmioTheme(
        isDark = isDark,
        typography = gsTypography(),
        colors = colors,
        appearance = gsGlassAppearance,
        content = content,
    )
}
