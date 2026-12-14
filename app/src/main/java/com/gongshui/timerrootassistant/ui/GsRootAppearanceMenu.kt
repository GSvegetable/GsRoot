package com.gongshui.timerrootassistant.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Whether the appearance menu is open.
 *
 * It lives in its own holder, like the overflow flag, so opening it repaints
 * the menu and nothing else.
 */
@Stable
internal class GsAppearanceMenuState {
    var expanded by mutableStateOf(false)
}

/** The appearance options, in the order the menu shows them. */
internal val GsAppearanceChoices: List<Appearance> =
    listOf(Appearance.Light, Appearance.Dark, Appearance.System)

/** The three ways the interface can follow the light. */
@Composable
internal fun GsAppearanceMenu(
    state: GsAppearanceMenuState,
    current: Appearance,
    actions: GsRootActions,
    bounds: Rect?,
) {
    GlasmioMenu(
        expanded = state.expanded,
        onExpandedChange = { state.expanded = it },
        itemCount = GsAppearanceChoices.size,
        externalAnchorBounds = bounds,
        expandFromAnchor = Alignment.Start,
        anchor = {},
    ) { backdrop, close ->
        GsAppearanceMenuItems(
            backdrop = backdrop,
            close = close,
            current = current,
            actions = actions,
        )
    }
}

@Composable
private fun GsAppearanceMenuItems(
    backdrop: LayerBackdrop,
    close: () -> Unit,
    current: Appearance,
    actions: GsRootActions,
) {
    GsAppearanceChoices.forEach { option ->
        GlasmioMenuItem(
            title = option.label,
            onClick = {
                actions.setAppearance(option)
                close()
            },
            backdrop = backdrop,
            icon = {
                GsMenuIcon(
                    icon = when (option) {
                        Appearance.Light -> GsIcons.Sun
                        Appearance.Dark -> GsIcons.Moon
                        Appearance.System -> GsIcons.Sliders
                    },
                    // The active choice keeps the accent; the others step back.
                    tint = if (option == current) GlasmioTheme.colors.accent
                    else GlasmioTheme.colors.secondaryContent,
                )
            },
        )
    }
}

/**
 * A long press on the control, without taking the tap away from it.
 *
 * The gesture listens in the main pass and consumes nothing until the press
 * has lasted: a tap still reaches the button and its press optics, and a hold
 * opens the menu and swallows the release that would otherwise toggle.
 */
internal fun Modifier.gsLongPress(onLongPress: () -> Unit): Modifier = pointerInput(onLongPress) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var moved = false
        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                    ?: return@withTimeoutOrNull false
                if (!change.pressed) return@withTimeoutOrNull false
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    moved = true
                    return@withTimeoutOrNull false
                }
            }
            false
        }
        if (released == null && !moved) {
            onLongPress()
            var pressed = true
            while (pressed) {
                val event = awaitPointerEvent()
                event.changes.forEach { it.consume() }
                pressed = event.changes.any { it.pressed }
            }
        }
    }
}
