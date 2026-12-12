package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioMenu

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
        var menuExpanded by remember { mutableStateOf(false) }
        var committedTab by remember { mutableStateOf(state.tab) }
        var appearanceOrigin by remember { mutableStateOf<Offset?>(null) }
        var curtain by remember { mutableStateOf<GsCurtain?>(null) }
        val headerMotion = remember { GlasmioNavHeaderMotion(state.tab) { _, _, _ -> GlasmioNavigationOperation.Tab } }
        val entries = remember { GsTab.entries.map { GsTabEntry(it, it.label) } }
        val background = GlasmioTheme.colors.groupedBackground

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
                curtain = GsCurtain(origin = appearanceOrigin, tint = background)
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
                GlasmioNavigationScaffold(
                    motion = headerMotion,
                    contentBackdrop = navigationBackdrop,
                    header = { entryKey ->
                        key(entryKey) {
                            gsHeaderSpec(
                                state = state,
                                actions = actions,
                                menuAnchor = menuAnchor,
                                onOpenMenu = { menuExpanded = true },
                                compact = compact,
                                onToggleAppearance = toggleAppearance,
                                onAppearanceOrigin = { appearanceOrigin = it },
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
                            modifier = Modifier
                                .widthIn(max = minOf(560.dp, availableWidth))
                                .onGloballyPositioned {
                                    // The morph needs the capsule's window bounds.
                                    adaptive.tabBarBounds.value = it.boundsInWindow()
                                },
                        )
                    },
                    topBarPreferredWidth = minOf(
                        560.dp,
                        GsTopTabDefaults.preferredWidth(entries, showsSidebar = true),
                    ),
                ) { padding ->
                    GsPage(
                        state = state,
                        actions = actions,
                        padding = padding,
                    )
                }

                val sheet = state.sheet
                if (sheet != null) {
                    GlasmioBottomSheet(
                        onDismissRequest = { actions.closeSheet() },
                        title = sheetTitle(state),
                    ) {
                        when (sheet) {
                            GsSheet.Step -> StepSheet(state = state, actions = actions)
                            GsSheet.Terminal -> TerminalSheet(state = state, actions = actions)
                            GsSheet.Log -> LogSheet(state = state)
                            GsSheet.Risk -> RiskSheet(actions = actions)
                        }
                    }
                }

                val confirm = state.confirm
                if (confirm != null) {
                    GlasmioAlertDialog(
                        visible = true,
                        title = confirm.title,
                        message = confirm.message,
                        onDismissRequest = { actions.dismissConfirm() },
                        buttons = listOf(
                            GlasmioAlertButtonSpec(
                                label = "取消",
                                onClick = { actions.dismissConfirm() },
                                role = GlasmioAlertButtonRole.Cancel,
                            ),
                            GlasmioAlertButtonSpec(
                                label = confirm.confirmLabel,
                                onClick = {
                                    actions.dismissConfirm()
                                    confirm.onConfirm()
                                },
                                role = if (confirm.destructive) {
                                    GlasmioAlertButtonRole.Destructive
                                } else {
                                    GlasmioAlertButtonRole.Default
                                },
                            ),
                        ),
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
                            menuExpanded = menuExpanded,
                            onMenuExpandedChange = { menuExpanded = it },
                            onToggleAppearance = toggleAppearance,
                            onAppearanceOrigin = { appearanceOrigin = it },
                        )
                    }
                } else {
                    GlasmioMenu(
                        expanded = menuExpanded,
                        onExpandedChange = { menuExpanded = it },
                        itemCount = GsOverflowItemCount,
                        menuAnchorState = menuAnchor,
                        externalAnchorBounds = menuAnchor.bounds,
                        expandFromAnchor = Alignment.End,
                        // See the note in GsBottomControls: the liquid morph waits
                        // for a full screen surface before it draws anything.
                        morphFromAnchor = false,
                        anchor = {},
                    ) { backdrop, close ->
                        GsOverflowMenuItems(backdrop = backdrop, close = close, actions = actions)
                    }
                }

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
    null -> ""
}