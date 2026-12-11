package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet

/**
 * The whole GsRoot interface: a wallpaper, three destinations behind a
 * floating tab bar, and sheets for anything that needs its own space.
 *
 * Nothing here is glass on glass: content sits on the system background,
 * controls float above it.
 */
@Composable
fun GsRootApp(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    GlasmioTheme(isDark = state.isDark) {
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
                        // A tablet is wide; the column keeps a readable width.
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            when (state.tab) {
                                GsTab.Root -> RootTab(state = state, actions = actions)
                                GsTab.Device -> DeviceTab(state = state, actions = actions)
                                GsTab.Settings -> SettingsTab(state = state, actions = actions)
                            }
                        }
                        GsTabBar(
                            state = state,
                            actions = actions,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                        if (state.toast != null) {
                            Toast(
                                text = state.toast,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .windowInsetsPadding(WindowInsets.systemBars)
                                    .padding(top = 12.dp),
                            )
                        }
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
                }
            },
        )
    }
}

private fun sheetTitle(state: GsRootUiState): String = when (state.sheet) {
    GsSheet.Step -> SetupStep.entries[state.sheetStep.coerceIn(0, SetupStep.entries.lastIndex)].title
    GsSheet.Terminal -> "Root 终端"
    GsSheet.Log -> "实时日志"
    GsSheet.Risk -> "这次操作会发生什么"
    null -> ""
}

@Composable
private fun GsTabBar(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    GlassSurface(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(bottom = 10.dp),
        shape = ContinuousRoundedRectangle(32.dp),
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            GsTab.entries.forEach { tab ->
                val selected = state.tab == tab
                Column(
                    modifier = Modifier
                        .width(84.dp)
                        .height(52.dp)
                        .clip(ContinuousRoundedRectangle(26.dp))
                        .background(if (selected) colors.container else Color.Transparent)
                        .clickable { actions.selectTab(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tab.icon(),
                        contentDescription = tab.label,
                        tint = if (selected) colors.accent else colors.secondaryContent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = IosTypography.caption2,
                        color = if (selected) colors.content else colors.secondaryContent,
                    )
                }
            }
        }
    }
}

private fun GsTab.icon(): ImageVector = when (this) {
    GsTab.Root -> GsIcons.Bolt
    GsTab.Device -> GsIcons.Device
    GsTab.Settings -> GsIcons.Sliders
}

@Composable
private fun Toast(text: String, modifier: Modifier = Modifier) {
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
