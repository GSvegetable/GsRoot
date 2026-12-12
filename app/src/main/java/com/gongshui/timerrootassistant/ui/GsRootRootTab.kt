package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.GlassColors
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow

/**
 * The main screen: one line that says where the chain stands, one list, one
 * button. Everything else lives in a sheet.
 */
@Composable
internal fun RootTab(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
    onOpenCatalogue: () -> Unit,
    navigation: @Composable () -> Unit,
    stagger: GsStaggerScope,
) {
    val colors = GlasmioTheme.colors
    val compact = rememberGsLayout() == GsLayout.Compact
    // The blocks of this page are numbered again for every composition, so
    // they keep their order when the page hands over.
    stagger.restart()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(padding)
                .padding(bottom = gsPageBottomPadding()),
        ) {
            stagger.block {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                ) {
                    Text(
                        text = "GsRoot",
                        fontFamily = gsDisplayFont(),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                        fontSize = 38.sp,
                        letterSpacing = (-1.4).sp,
                        lineHeight = 44.sp,
                        color = colors.content,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "v${state.versionName}",
                        style = IosTypography.caption1.copy(letterSpacing = 0.4.sp),
                        color = colors.secondaryContent,
                    )
                }
            }
            stagger.block {
                if (compact) {
                    // A phone has no toolbar: the capsule belongs to the page, and
                    // the page puts it under the title.
                    Spacer(Modifier.height(14.dp))
                    navigation()
                    Spacer(Modifier.height(20.dp))
                } else {
                    Spacer(Modifier.height(18.dp))
                }
            }
            stagger.block {
                GlasmioGroupedList(Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "选择版本号",
                        detail = state.payloadVersion.label,
                        onClick = onOpenCatalogue,
                        showTopSeparator = false,
                    )
                }
            }
            if (state.running) {
                stagger.block {
                    Spacer(Modifier.height(16.dp))
                    ProgressTrack(progress = state.progress)
                }
            }
            stagger.block {
                Spacer(Modifier.height(24.dp))
                when {
                    state.running -> StageList(state = state)
                    state.rootReady -> RootFacts()
                    state.failed -> FailureFacts(state = state)
                    else -> StepList(state = state, actions = actions)
                }
            }
            stagger.block {
                Spacer(Modifier.height(22.dp))
                PrimaryAction(state = state, actions = actions)
            }
            stagger.block {
                Spacer(Modifier.height(10.dp))
                TertiaryAction(state = state, actions = actions)
            }
        }
    }
}

internal enum class HeroTone { Neutral, Accent, Running, Success, Failure }

internal data class HeroModel(
    val tone: HeroTone,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
)

private fun heroOf(state: GsRootUiState): HeroModel = when {
    state.rootReady -> HeroModel(
        tone = HeroTone.Success,
        icon = GsIcons.Check,
        title = "已授权",
        subtitle = "uid=0 · 内存态 · 重启后失效",
    )

    state.failed -> HeroModel(
        tone = HeroTone.Failure,
        icon = GsIcons.Close,
        title = "未完成",
        subtitle = "需要重启后才能重试",
    )

    state.running -> HeroModel(
        tone = HeroTone.Running,
        icon = GsIcons.Bolt,
        title = "执行中",
        subtitle = state.rootTitle.ifBlank { "利用链运行中" } + " · 约 30 秒",
    )

    state.ready -> HeroModel(
        tone = HeroTone.Accent,
        icon = GsIcons.Bolt,
        title = "就绪",
        subtitle = state.payloadVersion.label + " · 仅适配 iQOO Pad 2",
    )

    else -> HeroModel(
        tone = HeroTone.Neutral,
        icon = state.nextStep.icon(),
        title = "未就绪",
        subtitle = state.nextStep.pending,
    )
}

internal fun SetupStep.icon(): ImageVector = when (this) {
    SetupStep.Wireless -> GsIcons.Wifi
    SetupStep.Pairing -> GsIcons.Link
    SetupStep.Service -> GsIcons.Server
    SetupStep.Permission -> GsIcons.Shield
}

private fun toneColor(tone: HeroTone, colors: GlassColors): Color = when (tone) {
    HeroTone.Neutral -> colors.secondaryContent
    HeroTone.Accent, HeroTone.Running -> colors.accent
    HeroTone.Success -> Color(0xFF34C759)
    HeroTone.Failure -> Color(0xFFFF3B30)
}

/** The state of the chain, told with one glyph. */
@Composable
private fun HeroBadge(model: HeroModel) {
    val colors = GlasmioTheme.colors
    val tint = toneColor(model.tone, colors)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = model.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** How far the chain has come. */
@Composable
private fun ProgressTrack(progress: Float) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.container),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxSize()
                .clip(CircleShape)
                .background(colors.accent),
        )
    }
}

private data class PrimaryActionModel(
    val label: String,
    val enabled: Boolean,
    val destructive: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun PrimaryAction(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val action = when {
        state.rootReady -> PrimaryActionModel("打开终端", true, false) { actions.openTerminal() }
        state.failed -> PrimaryActionModel("重启设备", true, true) { actions.rebootDevice() }
        state.running -> PrimaryActionModel("执行中", false, false) {}
        state.ready -> PrimaryActionModel("获取 Root", true, false) { actions.startRoot() }
        else -> PrimaryActionModel(state.nextStep.action, true, false) { actions.openStep(state.setupStep) }
    }
    GlasmioButton(
        onClick = action.onClick,
        enabled = action.enabled,
        destructive = action.destructive,
        emphasis = GlassEmphasis.Prominent,
        size = GlasmioButtonSize.Large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = action.label, style = IosTypography.headline, color = Color.White)
    }
}

@Composable
private fun TertiaryAction(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    val (label, onClick) = when {
        state.running -> "实时日志" to { actions.openLog() }
        state.rootReady || state.failed -> "完整日志" to { actions.openLog() }
        else -> "执行范围" to { actions.openRisk() }
    }
    Text(
        text = label,
        style = IosTypography.body,
        color = colors.accent,
        modifier = Modifier
            .padding(vertical = 8.dp)
            .clickable { onClick() },
    )
}
