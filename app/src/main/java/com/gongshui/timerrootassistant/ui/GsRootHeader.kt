package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioMenuAnchorState
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderAction
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderGroup
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderSpec

/**
 * The two round controls that flank the capsule: the appearance switch on the
 * leading edge, the overflow menu on the trailing edge.
 */
@Composable
internal fun gsHeaderSpec(
    state: GsRootUiState,
    actions: GsRootActions,
    menuAnchor: GlasmioMenuAnchorState,
    onOpenMenu: () -> Unit,
    compact: Boolean,
    onToggleAppearance: () -> Unit,
    onAppearanceOrigin: (Offset) -> Unit,
    /** A hold on the appearance switch opens the three way menu. */
    onOpenAppearanceMenu: () -> Unit,
    onAppearanceBounds: (Rect) -> Unit,
): GlasmioHeaderSpec {
    // On a phone the two round controls live at the bottom edge, so the toolbar
    // holds nothing but the capsule and the space it needs.
    if (compact) {
        return GlasmioHeaderSpec(title = state.tab.title)
    }
    return GlasmioHeaderSpec(
        title = state.tab.title,
        leading = listOf(
            GlasmioHeaderGroup(
                key = "leading",
                actions = listOf(
                    GlasmioHeaderAction(
                        key = "appearance",
                        visualKey = "appearance",
                        contentDescription = appearanceActionLabel(state.isDark),
                        onClick = onToggleAppearance,
                    ) {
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
                    },
                ),
            ),
        ),
        trailing = listOf(
            GlasmioHeaderGroup(
                key = "trailing",
                actions = listOf(
                    GlasmioHeaderAction(
                        key = "menu",
                        visualKey = "menu",
                        contentDescription = "更多操作",
                        onClick = onOpenMenu,
                        menuAnchor = menuAnchor,
                    ) {
                        Icon(
                            imageVector = GsIcons.More,
                            contentDescription = null,
                            tint = GlasmioTheme.colors.content,
                            modifier = Modifier.size(19.dp),
                        )
                    },
                ),
            ),
        ),
    )
}

/** What the appearance switch does, in the words a screen reader says. */
internal fun appearanceActionLabel(isDark: Boolean): String =
    if (isDark) "切换到浅色外观" else "切换到深色外观"

/**
 * The glyph of the appearance switch.
 *
 * The toolbar and the phone's bottom edge draw the same control; only the
 * place they put its origin differs.
 */
@Composable
internal fun GsAppearanceGlyph(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = if (isDark) GsIcons.Sun else GsIcons.Moon,
        contentDescription = appearanceActionLabel(isDark),
        tint = GlasmioTheme.colors.content,
        modifier = modifier.size(19.dp),
    )
}

/** The glyph slot of a menu row. */
@Composable
internal fun GsMenuIcon(
    icon: ImageVector,
    tint: Color? = null,
) {
    val colors = GlasmioTheme.colors
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint ?: colors.accent,
        modifier = Modifier.size(18.dp),
    )
}
