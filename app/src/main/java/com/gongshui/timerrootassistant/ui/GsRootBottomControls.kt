package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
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
 * button and grows out of the control that opened it.
 *
 * The menu's own flag lives in [overflow] instead of in the application
 * state, so opening it repaints the menu alone and leaves the page, its
 * wallpaper and the navigation shell exactly as they were.
 */
@Composable
internal fun GsBottomControls(
    state: GsRootUiState,
    actions: GsRootActions,
    overflow: GsOverflowState,
    onToggleAppearance: () -> Unit,
    onAppearanceOrigin: (Offset) -> Unit,
    onOpenAppearanceMenu: () -> Unit,
    onAppearanceBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier.shadow(
                elevation = 18.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.4f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            ),
        ) {
            GlasmioIconButton(onClick = onToggleAppearance) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .gsLongPress(onOpenAppearanceMenu)
                        .onGloballyPositioned { coordinates ->
                            val bounds = coordinates.boundsInWindow()
                            onAppearanceOrigin(bounds.center)
                            onAppearanceBounds(bounds)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    GsAppearanceGlyph(isDark = state.isDark)
                }
            }
        }
        GlasmioMenu(
            expanded = overflow.expanded,
            onExpandedChange = { overflow.expanded = it },
            itemCount = GS_OVERFLOW_ITEM_COUNT,
            expandFromAnchor = Alignment.End,
            // The liquid morph: the sheet grows out of the button that opened it.
            morphFromAnchor = true,
            anchor = { openMenu ->
                Box(
                    modifier = Modifier.shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.4f),
                        spotColor = Color.Black.copy(alpha = 0.55f),
                    ),
                ) {
                    GlasmioIconButton(onClick = openMenu) {
                        Icon(
                            imageVector = GsIcons.More,
                            contentDescription = "更多操作",
                            tint = GlasmioTheme.colors.content,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            },
        ) { backdrop, close ->
            GsOverflowMenuItems(backdrop = backdrop, close = close, actions = actions)
        }
    }
}
