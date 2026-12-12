package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu

/**
 * The two round controls, on the bottom edge of a phone.
 *
 * They keep the sides they had in the toolbar: the appearance switch on the
 * left, the overflow menu on the right. The menu is anchored to its own
 * button, so the sheet grows out of the control that opened it instead of
 * appearing somewhere else.
 */
@Composable
internal fun GsBottomControls(
    state: GsRootUiState,
    actions: GsRootActions,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onToggleAppearance: () -> Unit,
    onAppearanceOrigin: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        GlasmioIconButton(onClick = onToggleAppearance) {
            Icon(
                imageVector = if (state.isDark) GsIcons.Sun else GsIcons.Moon,
                contentDescription = if (state.isDark) "切换到浅色外观" else "切换到深色外观",
                tint = colors.content,
                modifier = Modifier
                    .size(19.dp)
                    .onGloballyPositioned { onAppearanceOrigin(it.boundsInWindow().center) },
            )
        }
        GlasmioMenu(
            expanded = menuExpanded,
            onExpandedChange = onMenuExpandedChange,
            itemCount = GsOverflowItemCount,
            expandFromAnchor = Alignment.End,
            // The liquid morph opens the sheet in a full screen window and waits for
            // the native surface before anything is drawn.  On a panel this size that
            // wait reads as a dead second, so the menu opens in its own window right
            // away, still anchored to this button.
            morphFromAnchor = false,
            anchor = { openMenu ->
                GlasmioIconButton(onClick = openMenu) {
                    Icon(
                        imageVector = GsIcons.More,
                        contentDescription = "更多操作",
                        tint = colors.content,
                        modifier = Modifier.size(19.dp),
                    )
                }
            },
        ) { backdrop, close ->
            GsOverflowMenuItems(backdrop = backdrop, close = close, actions = actions)
        }
    }
}
