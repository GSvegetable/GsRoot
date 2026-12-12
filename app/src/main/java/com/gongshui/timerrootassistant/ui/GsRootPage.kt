package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop

/**
 * One page: the wallpaper, then the destination that is selected.
 *
 * The wallpaper keeps its own sampling layer. The glass controls of the page
 * read that layer, so they never sample themselves.
 */
@Composable
internal fun GsPage(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
) {
    GlasmioBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContentClipped = true,
        sampledContent = { source ->
            GsRootStage(
                isDark = state.isDark,
                modifier = Modifier
                    .drawWithContent {
                        if (drawContext.graphicsLayer === source.graphicsLayer) drawContent()
                    }
                    .graphicsLayer(),
            )
        },
        overlayContent = {
            CompositionLocalProvider(LocalBlurBackdrop provides LocalGlassBackdrop.current) {
                Box(Modifier.fillMaxSize()) {
                    when (state.tab) {
                        GsTab.Root -> RootTab(state = state, actions = actions, padding = padding)
                        GsTab.Device -> DeviceTab(state = state, actions = actions, padding = padding)
                        GsTab.Settings -> SettingsTab(state = state, actions = actions, padding = padding)
                    }
                    if (state.toast != null) {
                        Toast(
                            text = state.toast,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
internal fun Toast(text: String, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    GlassSurface(
        modifier = modifier,
        shape = ContinuousRoundedRectangle(22.dp),
    ) {
        Text(
            text = text,
            style = IosTypography.subheadline,
            color = colors.content,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}
