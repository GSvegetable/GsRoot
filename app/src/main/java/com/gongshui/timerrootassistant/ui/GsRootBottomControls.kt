package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioIconButton

/**
 * The two round controls, on the bottom edge of a phone.
 *
 * The appearance switch is the app's own glass button.  The overflow button
 * is rit3zh's glass menu trigger: its glass is drawn by the menu overlay,
 * which records the button and stretches it into the panel.
 */
@Composable
internal fun GsBottomControls(
    state: GsRootUiState,
    actions: GsRootActions,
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
        GsGlassMenuTrigger(
            dark = state.isDark,
            actions = actions,
            modifier = Modifier.size(44.dp),
        )
    }
}
