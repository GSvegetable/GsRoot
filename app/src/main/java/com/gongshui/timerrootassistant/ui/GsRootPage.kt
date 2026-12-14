package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
                val leaning = state.toast != null
                val lean by animateFloatAsState(
                    targetValue = if (leaning) 0.985f else 1f,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 260f),
                    label = "Page lean",
                )
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = lean
                                scaleY = lean
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            },
                    ) {
                        when (state.tab) {
                            GsTab.Root -> RootTab(state = state, actions = actions, padding = padding)
                            GsTab.Device -> DeviceTab(state = state, actions = actions, padding = padding)
                            GsTab.Settings -> SettingsTab(
                                state = state,
                                actions = actions,
                                padding = padding,
                            )
                        }
                    }
                    // The shade that keeps the floating controls off the page.  The
                    // capsule carries a shadow of its own; this is the ground under
                    // the round controls beside it.
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(68.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.22f),
                                    0.5f to Color.Black.copy(alpha = 0.08f),
                                    1f to Color.Transparent,
                                ),
                            ),
                    )
                    if (state.toast != null) {
                        GsToast(
                            text = state.toast,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                // Below the capsule, with room to read it: a popup
                                // that touches the navigation bar is hard to see.
                                .padding(top = GsTopBarTopInset + GsTopTabDefaults.Height + 18.dp),
                        )
                    }
                }
            }
        },
    )
}

/**
 * The toast.
 *
 * The page leans in towards it and it comes up out of that lean, the way a
 * sheet of glass rises from the surface it was pressed into.
 */
@Composable
internal fun GsToast(text: String, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    val appear = remember { Animatable(0f) }
    LaunchedEffect(text) {
        appear.snapTo(0f)
        appear.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f))
    }
    GlassSurface(
        modifier = modifier.graphicsLayer {
            alpha = appear.value
            val scale = 0.82f + 0.18f * appear.value
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0.5f, 0f)
        },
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
