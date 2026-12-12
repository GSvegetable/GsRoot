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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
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
        var committedTab by remember { mutableStateOf(state.tab) }
        var appearanceOrigin by remember { mutableStateOf<Offset?>(null) }
        var curtain by remember { mutableStateOf<GsCurtain?>(null) }
        val headerMotion = remember { GlasmioNavHeaderMotion(state.tab) { _, _, _ -> GlasmioNavigationOperation.Tab } }
        val entries = remember { GsTab.entries.map { GsTabEntry(it, it.label) } }
        val background = GlasmioTheme.colors.groupedBackground
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val searchIndex = rememberGsSearchIndex(state, actions)

        // The title belongs to the page, so a destination change publishes the
        // new key to the header registry.
        androidx.compose.runtime.LaunchedEffect(state.tab) {
            if (committedTab != state.tab) {
                committedTab = state.tab
                headerMotion.finish(state.tab)
            }
        }

        val toggleAppearance: () -> Unit = {
            if (curtain == null) {
                // Leaving the dark appearance draws the old one back into the
                // control; arriving at it opens the new one out of the control.
                curtain = GsCurtain(
                    origin = appearanceOrigin,
                    tint = background,
                    direction = if (state.isDark) {
                        GsCurtainDirection.Shrink
                    } else {
                        GsCurtainDirection.Grow
                    },
                )
            }
            actions.toggleAppearance()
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
                    GsSidebar(
                        state = state,
                        actions = actions,
                        onCollapse = { adaptive.sidebarExpanded = false },
                    )
                },
            ) {
                // A tablet keeps the capsule in the framework's toolbar. A phone
                // has no toolbar at all: the capsule belongs to the page, and the
                // page puts it under the title.
                val topBarSlot: (@Composable (Dp) -> Unit)? = if (compact) {
                    null
                } else {
                    { availableWidth ->
                        GsTopTabs(
                            items = entries,
                            selectedKey = state.tab,
                            onSelected = { actions.selectTab(it) },
                            onSidebarToggle = { adaptive.toggleSidebar() },
                            sidebarToggleLabel = if (adaptive.sidebarExpanded) "隐藏侧栏" else "显示侧栏",
                            onSearchClick = { search.open() },
                            searchActive = search.active,
                            modifier = Modifier
                                .widthIn(max = minOf(560.dp, availableWidth))
                                .offset(y = GsTopBarTopInset)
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
                                actions = actions,
                                menuAnchor = menuAnchor,
                                onOpenMenu = { overflow.expanded = true },
                                compact = compact,
                                onToggleAppearance = toggleAppearance,
                                onAppearanceOrigin = { appearanceOrigin = it },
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
                        actions = actions,
                        padding = gsPagePadding(padding),
                        sweep = sweep,
                        navigation = {
                            // On a phone the page owns the capsule, so it is drawn
                            // here rather than in the toolbar.
                            if (compact) {
                                BoxWithConstraints {
                                    GsTopTabs(
                                        items = entries,
                                        selectedKey = state.tab,
                                        onSelected = { actions.selectTab(it) },
                                        onSidebarToggle = { adaptive.toggleSidebar() },
                                        sidebarToggleLabel = if (adaptive.sidebarExpanded) "隐藏侧栏" else "显示侧栏",
                                        onSearchClick = { search.open() },
                                        searchActive = search.active,
                                        modifier = Modifier
                                            .widthIn(max = minOf(560.dp, maxWidth))
                                            .onGloballyPositioned {
                                                adaptive.tabBarBounds.value = it.boundsInWindow()
                                            },
                                    )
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
                    // A phone keeps both round controls at the bottom edge, and the
                    // menu grows out of the button that opened it.
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = IosPageHorizontalPadding, vertical = 10.dp),
                    ) {
                        GsBottomControls(
                            state = state,
                            actions = actions,
                            overflow = overflow,
                            onToggleAppearance = toggleAppearance,
                            onAppearanceOrigin = { appearanceOrigin = it },
                        )
                    }
                } else {
                    GsToolbarOverflowMenu(
                        overflow = overflow,
                        menuAnchor = menuAnchor,
                        actions = actions,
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
                        topInset = if (compact) {
                            statusBarTop + GsCompactCapsuleOffset
                        } else {
                            statusBarTop + GsTopBarTopInset
                        },
                    )
                }

                GsSweepOverlay(state = sweep)

                curtain?.let { active ->
                    GsAppearanceCurtain(curtain = active, onFinished = { curtain = null })
                }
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
