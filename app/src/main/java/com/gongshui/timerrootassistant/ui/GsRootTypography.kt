package com.gongshui.timerrootassistant.ui

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.gongshui.timerrootassistant.R
import io.github.neoruaa.glasmio.core.glasmioTypography

/**
 * The app's type: the system face for everything, and one Victorian display
 * face for the large titles. Playfair Display is a high-contrast Didone cut
 * in the London of the late 1880s; it carries no CJK, so Chinese titles fall
 * back to the system face.
 */
@Composable
internal fun gsTypography(): Typography {
    val base = glasmioTypography()
    val display = gsDisplayFont()
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = display, fontWeight = FontWeight.Black),
        headlineLarge = base.headlineLarge.copy(fontFamily = display, fontWeight = FontWeight.Black),
    )
}

/** The wordmark face: Playfair Display Black. */
@Composable
internal fun gsDisplayFont(): FontFamily = remember {
    FontFamily(
        Font(
            resId = R.font.playfair_display,
            weight = FontWeight.Black,
            variationSettings = FontVariation.Settings(FontVariation.weight(900)),
        ),
    )
}
