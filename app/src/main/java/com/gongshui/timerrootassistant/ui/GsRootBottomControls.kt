package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioIconButton

/**
 * The two round controls, on the bottom edge of a phone.
 *
 * They keep the sides they had in the toolbar: the appearance switch on the
 * left, the overflow menu on the right.  The menu opens above its own button
 * and grows out of it; the button itself collapses into the menu while the
 * menu is open, the way the glass menu this app follows behaves.
 *
 * The menu's own flag lives in [overflow] instead of in the application
 * state, so opening it repaints the menu alone and leaves the page, its
 * wallpaper and the navigation shell exactly as they were.
 */
@Composable
internal fun GsBottomControls(
    state: GsRootUiState,
    overflow: GsOverflowState,
    themeSwitch: GsThemeSwitch,
    onToggleAppearance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        GlasmioIconButton(
            onClick = onToggleAppearance,
            // The appearance mask grows out of this control, so its centre is
            // published before the switch runs.
            modifier = Modifier.onGloballyPositioned {
                themeSwitch.origin = it.boundsInWindow().center
            },
        ) {
            Icon(
                imageVector = if (state.isDark) GsIcons.Sun else GsIcons.Moon,
                contentDescription = if (state.isDark) "切换到浅色外观" else "切换到深色外观",
                tint = colors.content,
                modifier = Modifier.size(19.dp),
            )
        }
        GlasmioIconButton(
            onClick = { overflow.expanded = true },
            modifier = Modifier.graphicsLayer {
                // The control is the seed of the panel: it goes away as the
                // panel takes its shape, and comes back when the panel has
                // collapsed into it again.
                val presence = ((0.42f - overflow.collapse.value) / 0.42f).coerceIn(0f, 1f)
                val scale = 0.72f + 0.28f * presence
                scaleX = scale
                scaleY = scale
                alpha = presence
            },
        ) {
            // The button is the anchor the menu panel grows out of.
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        // The anchor is the control at rest.  Reading it while
                        // the control collapses would drag the menu after it.
                        if (overflow.collapse.value == 0f) {
                            overflow.anchorBounds = it.boundsInWindow()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GsIcons.More,
                    contentDescription = "更多操作",
                    tint = colors.content,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}
