package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassSurface

/**
 * The top of the interface: a floating capsule that holds every destination,
 * the way the framework's own demo carries its tabs, with the appearance
 * switch standing beside it.
 *
 * The capsule is content sized and centred in the window; the appearance
 * switch stays at the trailing edge of the window.
 */
@Composable
internal fun GsTopBar(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    val entries = remember { GsTab.entries.map { GsTabEntry(it, it.label) } }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        GsTopTabs(
            items = entries,
            selectedKey = state.tab,
            onSelected = { actions.selectTab(it) },
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            AppearanceButton(state = state, actions = actions)
        }
    }
}

/** The appearance switch that stands beside the capsule. */
@Composable
private fun AppearanceButton(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    GlassSurface(
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        onClick = { actions.toggleAppearance() },
    ) {
        Icon(
            imageVector = if (state.isDark) GsIcons.Sun else GsIcons.Moon,
            contentDescription = if (state.isDark) "切换到浅色外观" else "切换到深色外观",
            tint = colors.content,
            modifier = Modifier.size(20.dp),
        )
    }
}
