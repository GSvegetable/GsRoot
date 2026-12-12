package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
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

/** How long one page hands over to the next. */
private const val GsPageHandoverMillis = 300

/** How far a page drifts while it leaves or arrives. */
private val GsPageHandoverShift = 22.dp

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
    /** Zero is the light appearance, one the dark one; the wallpaper follows it. */
    darkMix: Float,
    /** The app's own opening. */
    entrance: GsEntrance,
    sweep: GsSweepState,
    /** Set while the primary column is open: a tap no control took folds it away. */
    onBackgroundTap: (() -> Unit)?,
    /** Opens the primary column on the catalogue of builds. */
    onOpenCatalogue: () -> Unit,
    /** The navigation capsule. A phone draws it inside the page, under the title. */
    navigation: @Composable () -> Unit,
) {
    GlasmioBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContentClipped = true,
        sampledContent = { source ->
            GsRootStage(
                darkMix = darkMix,
                modifier = Modifier
                    .graphicsLayer { alpha = entrance.alpha(0f) }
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
                            .then(
                                if (onBackgroundTap != null) {
                                    Modifier.clickable(
                                        interactionSource = null,
                                        indication = null,
                                    ) { onBackgroundTap() }
                                } else {
                                    Modifier
                                },
                            )
                            .graphicsLayer {
                                scaleX = lean
                                scaleY = lean
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                // The page comes up as the window opens.
                                val arrival = entrance.alpha(0.12f)
                                alpha = arrival
                                translationY = entrance.rise(0.12f, 14.dp).toPx()
                            },
                    ) {
                        GsPageHandover(
                            state = state,
                            actions = actions,
                            padding = padding,
                            sweep = sweep,
                            onOpenCatalogue = onOpenCatalogue,
                            navigation = navigation,
                        )
                    }
                    if (state.toast != null) {
                        Toast(
                            text = state.toast,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(
                                    top = if (rememberGsLayout() == GsLayout.Compact) {
                                        GsCompactCapsuleOffset + 58.dp
                                    } else {
                                        GsTopBarTopInset + 52.dp
                                    },
                                ),
                        )
                    }
                }
            }
        },
    )
}

/**
 * The page that is leaving and the page that is arriving.
 *
 * One page does not vanish while the other appears: the two hand over.  The
 * page that goes fades first and drifts a little to the left, and the page
 * that comes fades in from the right.  The switch reads as one movement, and
 * it keeps the pace of the capsule's lens, which travels at the same time.
 */
@Composable
private fun GsPageHandover(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
    sweep: GsSweepState,
    onOpenCatalogue: () -> Unit,
    navigation: @Composable () -> Unit,
) {
    var leaving by remember { mutableStateOf<GsTab?>(null) }
    var shown by remember { mutableStateOf(state.tab) }
    val handover = remember { Animatable(1f) }
    LaunchedEffect(state.tab) {
        if (shown != state.tab) {
            leaving = shown
            shown = state.tab
            handover.snapTo(0f)
            handover.animateTo(1f, tween(GsPageHandoverMillis, easing = FastOutSlowInEasing))
            leaving = null
        }
    }
    Box(Modifier.fillMaxSize()) {
        val leavingTab = leaving
        if (leavingTab != null) {
            GsTabContent(
                tab = leavingTab,
                state = state,
                actions = actions,
                padding = padding,
                sweep = sweep,
                onOpenCatalogue = onOpenCatalogue,
                // The capsule belongs to the page that is leaving: it steps
                // aside, so the two never sit on top of each other.
                navigation = {
                    Box(Modifier.graphicsLayer { alpha = 0f }) { navigation() }
                },
                modifier = Modifier.graphicsLayer {
                    // The two pages dissolve into each other, so the content
                    // never blinks out in the middle of the switch.
                    alpha = 1f - handover.value
                    translationX = -GsPageHandoverShift.toPx() * handover.value
                },
            )
        }
        GsTabContent(
            tab = shown,
            state = state,
            actions = actions,
            padding = padding,
            sweep = sweep,
            onOpenCatalogue = onOpenCatalogue,
            navigation = navigation,
            modifier = Modifier.graphicsLayer {
                alpha = handover.value
                translationX = GsPageHandoverShift.toPx() * (1f - handover.value)
            },
        )
    }
}

/** The page of one destination. */
@Composable
private fun GsTabContent(
    tab: GsTab,
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
    sweep: GsSweepState,
    onOpenCatalogue: () -> Unit,
    navigation: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (tab) {
        GsTab.Root -> RootTab(
            state = state,
            actions = actions,
            padding = padding,
            onOpenCatalogue = onOpenCatalogue,
            navigation = navigation,
            modifier = modifier,
        )
        GsTab.Device -> DeviceTab(
            state = state,
            actions = actions,
            padding = padding,
            navigation = navigation,
            modifier = modifier,
        )
        GsTab.Settings -> SettingsTab(
            state = state,
            actions = actions,
            padding = padding,
            sweep = sweep,
            navigation = navigation,
            modifier = modifier,
        )
    }
}

/**
 * The toast.
 *
 * The page leans in towards it and it comes up out of that lean, the way a
 * sheet of glass rises from the surface it was pressed into.
 */
@Composable
fun Toast(text: String, modifier: Modifier = Modifier) {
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
