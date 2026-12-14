package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
    /** Photographs the window before the appearance changes, for the curtain. */
    captureThemeSnapshot: ((ImageBitmap?) -> Unit) -> Unit = { it(null) },
) {
    GsRootTheme(isDark = state.isDark) {
        val adaptive = rememberGlasmioAdaptiveNavigationState()
        val layout = rememberGsLayout()
        val compact = layout == GsLayout.Compact
        val navigationBackdrop = rememberLayerBackdrop()
        val menuAnchor = rememberGlasmioMenuAnchorState()
        val overflow = remember { GsOverflowState() }
        val appearanceMenu = remember { GsAppearanceMenuState() }
        var appearanceBounds by remember { mutableStateOf<Rect?>(null) }
        val search = remember { GsSearchState() }
        val sweep = remember { GsSweepState() }
        var committedTab by remember { mutableStateOf(state.tab) }
        var appearanceOrigin by remember { mutableStateOf<Offset?>(null) }
        var curtain by remember { mutableStateOf<GsCurtain?>(null) }
        val headerMotion = remember { GlasmioNavHeaderMotion(state.tab) { _, _, _ -> GlasmioNavigationOperation.Tab } }
        val entries = remember { GsTab.entries.map { GsTabEntry(it, it.label) } }
        val background = GlasmioTheme.colors.groupedBackground
        val searchIndex = rememberGsSearchIndex(state, actions)

        // The title belongs to the page, so a destination change publishes the
        // new key to the header registry.
        LaunchedEffect(state.tab) {
            if (committedTab != state.tab) {
                committedTab = state.tab
                headerMotion.finish(state.tab)
            }
        }

        val toggleAppearance: () -> Unit = toggle@{
            if (curtain != null) return@toggle
            // The window is photographed first: the area the circle has not
            // reached yet must still show the old interface, not a bare
            // colour.  Only then do the colours change underneath.
            captureThemeSnapshot { snapshot ->
                if (curtain == null) {
                    curtain = GsCurtain(
                        origin = appearanceOrigin,
                        tint = background,
                        direction = if (state.isDark) {
                            GsCurtainDirection.Shrink
                        } else {
                            GsCurtainDirection.Grow
                        },
                        snapshot = snapshot,
                    )
                    actions.toggleAppearance()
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
                    GsSidebar(
                        state = state,
                        actions = actions,
                    )
                },
            ) {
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
                                onOpenAppearanceMenu = { appearanceMenu.expanded = true },
                                onAppearanceBounds = { appearanceBounds = it },
                            )
                        }
                    },
                    topBar = { availableWidth ->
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
                    },
                    topBarPreferredWidth = minOf(
                        560.dp,
                        GsTopTabDefaults.preferredWidth(
                            entries,
                            showsSidebar = true,
                            showsSearch = true,
                        ),
                    ),
                ) { padding ->
                    Box(Modifier.fillMaxSize()) {
                        GsPage(
                            state = state,
                            actions = actions,
                            padding = padding,
                        )
                        if (adaptive.sidebarExpanded) {
                            // The column is drawn above this scrim.  A tap on the
                            // page beside it is the way out of the column on a
                            // tablet, where the framework has no scrim of its own.
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = null,
                                        indication = null,
                                    ) { adaptive.sidebarExpanded = false },
                            )
                        }
                    }
                }

                val sheet = state.sheet
                if (sheet == GsSheet.DevicePick) {
                    DeviceRailPanel(state = state, actions = actions)
                } else if (sheet != null) {
                    GsGlassPane(
                        title = state.sheetTitle,
                        onDismiss = { actions.closeSheet() },
                    ) {
                        when (sheet) {
                            GsSheet.Step -> StepSheet(state = state, actions = actions)
                            GsSheet.Terminal -> TerminalSheet(state = state, actions = actions)
                            GsSheet.Log -> LogSheet(state = state)
                            GsSheet.Supported -> SupportedSheet(state = state, actions = actions)
                            GsSheet.DevicePick -> Unit
                            GsSheet.Licenses -> LicenseSheet()
                        }
                    }
                }

                GsAppearanceMenu(
                    state = appearanceMenu,
                    current = state.appearance,
                    actions = actions,
                    bounds = appearanceBounds,
                )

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
                            onOpenAppearanceMenu = { appearanceMenu.expanded = true },
                            onAppearanceBounds = { appearanceBounds = it },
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
                        topInset = GsTopBarTopInset,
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
