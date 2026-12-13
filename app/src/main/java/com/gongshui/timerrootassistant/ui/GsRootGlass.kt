package com.gongshui.timerrootassistant.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
