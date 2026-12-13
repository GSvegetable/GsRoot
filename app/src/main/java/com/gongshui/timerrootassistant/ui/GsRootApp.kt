package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.IosPageHorizontalPadding
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.rememberGlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.scaffold.GlasmioAdaptiveNavigationScaffold
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationLayout
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationScaffold
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationOperation
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioAdaptiveNavigationState
import io.github.neoruaa.glasmio.ui.GlasmioTabBarPresentation
import io.github.neoruaa.glasmio.ui.LocalGlasmioTabBarPresentation

/**
 * The whole GsRoot interface.
 *
 * The navigation lives in the framework's own shell: the destinations sit in
 * a capsule at the top of the toolbar, and the leading sidebar action morphs
 * that capsule into the primary column. Everything below is the page.
 */
@Composable
fun GsRootApp(
    state: GsRootUiState,
    actions: GsRootActions,
    /** Photographs the window before the appearance changes, for the mask. */
    captureThemeSnapshot: ((ImageBitmap?) -> Unit) -> Unit = { it(null) },
) {
    GsRootTheme(isDark = state.isDark) {
        val adaptive = rememberGlasmioAdaptiveNavigationState()
        val layout = rememberGsLayout()
        val compact = layout == GsLayout.Compact
        val navigationBackdrop = rememberLayerBackdrop()
        val menuAnchor = rememberGlasmioMenuAnchorState()
        val overflow = remember { GsOverflowState() }
        val search = remember { GsSearchState() }
        val sweep = remember { GsSweepState() }
        val scope = rememberCoroutineScope()
        // The bubble of the capsule lives above the pages.  A phone draws the
        // capsule inside the page, so the page is taken away and built again
        // when the destination changes; the bubble has to keep travelling
        // through that, or it would simply appear at its destination.
        val tabMotion = remember { GsTabMotionHolder(scope) }
        // The appearance switch keeps its own photograph and its own clock.
        val themeSwitch = remember { GsThemeSwitch() }
        val entrance = remember { GsEntrance() }
        var committedTab by remember { mutableStateOf(state.tab) }
        val headerMotion = remember { GlasmioNavHeaderMotion(state.tab) { _, _, _ -> GlasmioNavigationOperation.Tab } }
        val entries = remember { GsTab.entries.map { GsTabEntry(it, it.label) } }
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val density = LocalDensity.current
        val searchIndex = rememberGsSearchIndex(state, actions)

        // A tablet switches the appearance from the toolbar, and the toolbar
        // is the framework's own; the reveal starts where that button lives.
        LaunchedEffect(compact, statusBarTop) {
            if (!compact) {
                themeSwitch.origin = Offset(
                    with(density) { 26.dp.toPx() },
                    with(density) { (statusBarTop + 26.dp).toPx() },
                )
            }
        }

        // The framework's own presentation of the top capsule.  A phone keeps
        // the capsule in the page, so the page needs this as well: it is what
        // hands the capsule's rectangle and its pixels to the column's morph.
        val tabPresentation = remember { mutableStateOf<GlasmioTabBarPresentation?>(null) }

        // The window opens: the wallpaper, the page and the capsule settle
        // into place one after the other.
        LaunchedEffect(Unit) { entrance.open() }

        // The title belongs to the page, so a destination change publishes the
        // new key to the header registry.
        LaunchedEffect(state.tab) {
            if (committedTab != state.tab) {
                committedTab = state.tab
                headerMotion.finish(state.tab)
            }
        }

        // Where the capsule really stands.  The search takes its place, and
        // the hint above the page has to stand below it: both are measured
        // instead of written down, so a change of the rhythm of a page cannot
        // put them in the wrong place.
        val capsuleBounds = adaptive.tabBarBounds.value
        val capsuleTop = with(LocalDensity.current) {
            (capsuleBounds?.top ?: (statusBarTop + GsTopBarTopInset).toPx()).toDp()
        }
        val capsuleBottom = with(LocalDensity.current) {
            (capsuleBounds?.bottom ?: (statusBarTop + GsTopBarTopInset + 44.dp).toPx()).toDp()
        }

        // The toolbar's menu button is the anchor the menu panel grows out of.
        val toolbarAnchorBounds = if (compact) null else menuAnchor.bounds
        SideEffect {
            if (!compact) overflow.anchorBounds = toolbarAnchorBounds
        }

        val toggleAppearance: () -> Unit = toggle@{
            // The switch is a reveal, not a cross-fade: the window as it was
            // is photographed first, the colours change underneath, and the
            // new appearance is cut out of the photograph in a circle that
            // starts at the control that was pressed.
            if (themeSwitch.running) return@toggle
            captureThemeSnapshot { snapshot ->
                if (snapshot != null) themeSwitch.begin(snapshot)
                actions.toggleAppearance()
            }
        }

        // The settings page offers the same three appearances as rows.  They
        // go through the same reveal, so the switch looks the same wherever
        // it is pressed.
        val pageActions = remember(actions) {
            object : GsRootActions by actions {
                override fun setAppearance(value: Appearance) {
                    if (themeSwitch.running) return
                    captureThemeSnapshot { snapshot ->
                        if (snapshot != null) themeSwitch.begin(snapshot)
                        actions.setAppearance(value)
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalGlassBackdrop provides navigationBackdrop,
            LocalBlurBackdrop provides navigationBackdrop,
        ) {
            GlasmioAdaptiveNavigationScaffold(
                state = adaptive,
                contentBackdrop = navigationBackdrop,
                layout = GlasmioNavigationLayout.TopTabs,
                sidebar = {
                    // The column's own sheet steps aside while the framework
                    // carries the morph, so it needs the same presentation the
                    // capsule publishes.
                    val presentation = tabPresentation.value
                    CompositionLocalProvider(
                        LocalGlasmioTabBarPresentation provides
                            (presentation ?: LocalGlasmioTabBarPresentation.current),
                    ) {
                        GsSidebar(
                            state = state,
                            actions = actions,
                            onCollapse = { adaptive.sidebarExpanded = false },
                        )
                    }
                },
            ) {
                // The slot that holds the capsule is always given to the
                // framework, so the column's morph is never switched off.  A
                // tablet draws the capsule in it; a phone draws the capsule in
                // the page and only takes the presentation from it.
                val topBarSlot: (@Composable (Dp) -> Unit)? = { availableWidth ->
                    val presentation = LocalGlasmioTabBarPresentation.current
                    SideEffect { tabPresentation.value = presentation }
                    if (!compact) {
                        GsTopTabs(
                            items = entries,
                            selectedKey = state.tab,
                            onSelected = { actions.selectTab(it) },
                            onSidebarToggle = { adaptive.toggleSidebar() },
                            sidebarToggleLabel = if (adaptive.sidebarExpanded) "隐藏侧栏" else "显示侧栏",
                            onSearchClick = { search.open() },
                            searchActive = search.active,
                            motionHolder = tabMotion,
                            modifier = Modifier
                                .widthIn(max = minOf(560.dp, availableWidth))
                                .offset(y = GsTopBarTopInset)
                                .graphicsLayer {
                                    // The capsule arrives after the page, in place:
                                    // nothing moves, because a window that settles
                                    // upward after it opens reads as a jump.
                                    alpha = entrance.alpha(0.3f)
                                }
                                .onGloballyPositioned {
                                    // The morph needs the capsule's window bounds.
                                    adaptive.tabBarBounds.value = it.boundsInWindow()
                                },
                        )
                    }
                }
                GlasmioNavigationScaffold(
                    motion = headerMotion,
                    contentBackdrop = navigationBackdrop,
                    header = { entryKey ->
                        key(entryKey) {
                            gsHeaderSpec(
                                state = state,
                                menuAnchor = menuAnchor,
                                onOpenMenu = { overflow.expanded = true },
                                compact = compact,
                                onToggleAppearance = toggleAppearance,
                            )
                        }
                    },
                    topBar = topBarSlot,
                    topBarPreferredWidth = minOf(
                        560.dp,
                        GsTopTabDefaults.preferredWidth(
                            entries,
                            showsSidebar = true,
                            showsSearch = true,
                        ),
                    ),
                ) { padding ->
                    GsPage(
                        state = state,
                        actions = pageActions,
                        padding = gsPagePadding(padding),
                        darkMix = if (state.isDark) 1f else 0f,
                        entrance = entrance,
                        sweep = sweep,
                        navigation = {
                            // On a phone the page owns the capsule, so it is drawn
                            // here rather than in the toolbar.  The framework's
                            // presentation comes with it, so the column still
                            // grows out of the capsule instead of sliding in.
                            if (compact) {
                                val presentation = tabPresentation.value
                                BoxWithConstraints {
                                    CompositionLocalProvider(
                                        LocalGlasmioTabBarPresentation provides
                                            (presentation ?: LocalGlasmioTabBarPresentation.current),
                                    ) {
                                        GsTopTabs(
                                            items = entries,
                                            selectedKey = state.tab,
                                            onSelected = { actions.selectTab(it) },
                                            onSidebarToggle = { adaptive.toggleSidebar() },
                                            sidebarToggleLabel = if (adaptive.sidebarExpanded) "隐藏侧栏" else "显示侧栏",
                                            onSearchClick = { search.open() },
                                            searchActive = search.active,
                                            motionHolder = tabMotion,
                                            modifier = Modifier
                                                .widthIn(max = minOf(560.dp, maxWidth))
                                                .onGloballyPositioned {
                                                    adaptive.tabBarBounds.value = it.boundsInWindow()
                                                },
                                        )
                                    }
                                }
                            }
                        },
                        // A tap that no control took folds the column back away.
                        onBackgroundTap = if (adaptive.sidebarExpanded) {
                            { adaptive.sidebarExpanded = false }
                        } else {
                            null
                        },
                        onOpenCatalogue = { adaptive.sidebarExpanded = true },
                    )
                }

                val sheet = state.sheet
                if (sheet != null) {
                    GsGlassPane(
                        title = sheetTitle(state),
                        onDismiss = { actions.closeSheet() },
                    ) {
                        when (sheet) {
                            GsSheet.Step -> StepSheet(state = state, actions = actions)
                            GsSheet.Terminal -> TerminalSheet(state = state, actions = actions)
                            GsSheet.Log -> LogSheet(state = state)
                            GsSheet.Risk -> RiskSheet(actions = actions)
                            GsSheet.Developer -> DeveloperSheet(actions = actions)
                        }
                    }
                }

                val confirm = state.confirm
                if (confirm != null) {
                    GsConfirmPane(
                        confirm = confirm,
                        onDismiss = { actions.dismissConfirm() },
                    )
                }

                if (compact) {
                    // A phone keeps both round controls at the bottom edge, and
                    // the menu opens above the button that opened it.
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = IosPageHorizontalPadding, vertical = 10.dp)
                            .graphicsLayer {
                                // The controls arrive last of all, in place.
                                alpha = entrance.alpha(0.34f)
                            },
                    ) {
                        GsBottomControls(
                            state = state,
                            overflow = overflow,
                            themeSwitch = themeSwitch,
                            onToggleAppearance = toggleAppearance,
                        )
                    }
                }

                // The menu is a panel of this window, so the control that opened
                // it can be used again the moment the menu closes.
                GsOverflowMenuOverlay(
                    overflow = overflow,
                    anchor = overflow.anchorBounds,
                    opensAbove = compact,
                    actions = actions,
                    backdrop = navigationBackdrop,
                )

                if (state.toast != null) {
                    // The hint belongs to the window and not to the page: it
                    // stands below the capsule and it is not taken away with
                    // the text of a page.
                    Toast(
                        text = state.toast,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = capsuleBottom + 10.dp),
                    )
                }

                if (search.active) {
                    GsSearchOverlay(
                        search = search,
                        entries = searchIndex,
                        onPick = { entry ->
                            entry.onPick()
                            search.close()
                        },
                        onDismiss = { search.close() },
                        // The phone's capsule sits under the title, so the search
                        // takes that place instead of the top of the window. On a
                        // tablet it takes the capsule's own line.
                        // The search takes the place of the capsule, so it has to
                        // stand exactly where the capsule stands.
                        topInset = capsuleTop,
                    )
                }

                GsSweepOverlay(state = sweep)

                // The appearance switch: the old window stays on top until
                // the new one has been cut out of it.
                GsThemeMask(themeSwitch)
            }
        }
    }
}

private fun sheetTitle(state: GsRootUiState): String = when (state.sheet) {
    GsSheet.Step -> SetupStep.entries[state.sheetStep.coerceIn(0, SetupStep.entries.lastIndex)].title
    GsSheet.Terminal -> "Root 终端"
    GsSheet.Log -> "实时日志"
    GsSheet.Risk -> "执行范围"
    GsSheet.Developer -> "开发者"
    null -> ""
}
