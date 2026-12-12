package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.CompositingStrategy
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
 *
 * The whole page sits in a layer of its own.  The capsule's lens, the
 * appearance switch and the sidebar's morph all draw outside it, and while
 * they draw, the page has to be painted again - the wallpaper, the glass rows
 * and the text of seventy lines.  In a layer of its own the page is painted
 * once and moved, and only the thing that actually changed costs anything.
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
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                // The page comes up as the window opens.
                alpha = entrance.alpha(0f)
            },
    ) {
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContentClipped = true,
            // The wallpaper is drawn here and recorded into the layer the glass
            // samples.  It has to be both.  A wallpaper that is drawn only into
            // the sampling layer leaves the window's own colour behind the
            // content, and at night that colour is black: the page would black
            // out for as long as the content is not there.
            sampledContent = { GsRootStage(darkMix = darkMix) },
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
                                    // The content follows the wallpaper in.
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
}

/**
 * The page that is leaving and the page that is arriving.
 *
 * The two do not overlap.  The page that goes hands the screen over first:
 * its title and its blocks leave one after another, each one going down and
 * fading out.  Only when the last of them has gone does the new page come
 * in from above, block by block, so the text of a page reads in order and the
 * switch has one direction instead of two.
 *
 * Only one page is composed at a time.  A tablet carries a page with seventy
 * lines on it; keeping two of them alive would double the work of every
 * switch.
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
    var visible by remember { mutableStateOf(state.tab) }
    var leaving by remember { mutableStateOf<GsTab?>(null) }
    val exitClock = remember { GsStaggerClock() }
    // The clock of the arriving page starts finished: a page that is simply
    // there must not wait for a handover that never came.
    val enterClock = remember { GsStaggerClock(started = true) }
    val exitScope = remember { GsStaggerScope(exitClock, GsStaggerPhase.Exit) }
    val enterScope = remember { GsStaggerScope(enterClock, GsStaggerPhase.Enter) }

    LaunchedEffect(state.tab) {
        if (visible == state.tab) return@LaunchedEffect
        if (leaving != null) {
            // A page is already on its way out.  It goes at once instead of
            // starting over, and the page that was asked for comes in next.
            exitClock.finish()
            leaving = null
        } else {
            // A page that is still arriving is there at once, so it does not
            // jump back to nothing before it leaves.
            enterClock.finish()
            leaving = visible
            exitClock.reset()
            exitClock.run()
            leaving = null
        }
        visible = state.tab
        enterClock.reset()
        enterClock.run()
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
                navigation = navigation,
                stagger = exitScope,
            )
        } else {
            GsTabContent(
                tab = visible,
                state = state,
                actions = actions,
                padding = padding,
                sweep = sweep,
                onOpenCatalogue = onOpenCatalogue,
                navigation = navigation,
                stagger = enterScope,
            )
        }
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
    stagger: GsStaggerScope,
) {
    when (tab) {
        GsTab.Root -> RootTab(
            state = state,
            actions = actions,
            padding = padding,
            onOpenCatalogue = onOpenCatalogue,
            navigation = navigation,
            stagger = stagger,
        )
        GsTab.Device -> DeviceTab(
            state = state,
            actions = actions,
            padding = padding,
            navigation = navigation,
            stagger = stagger,
        )
        GsTab.Settings -> SettingsTab(
            state = state,
            actions = actions,
            padding = padding,
            sweep = sweep,
            navigation = navigation,
            stagger = stagger,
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
