package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize

/**
 * The main screen: one disc that says where you are, one sentence under it,
 * one list, one button. Everything else lives in a sheet.
 */
@Composable
fun RootTab(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    val hero = heroOf(state)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 20.dp)
            .padding(top = 36.dp, bottom = 128.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeroDisc(model = hero, progress = state.progress)
        Spacer(Modifier.height(26.dp))
        Text(
            text = hero.title,
            style = IosTypography.largeTitle,
            color = colors.content,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = hero.subtitle,
            style = IosTypography.subheadline,
            color = colors.secondaryContent,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))

        when {
            state.running -> StageList(state = state)
            state.rootReady -> RootFacts()
            state.failed -> FailureFacts(state = state)
            else -> StepList(state = state, actions = actions)
        }

        Spacer(Modifier.height(22.dp))
        PrimaryAction(state = state, actions = actions)
        Spacer(Modifier.height(10.dp))
        TertiaryAction(state = state, actions = actions)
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
        title = "已获得临时 Root",
        subtitle = "uid=0 · 内存态 · 重启后失效",
    )

    state.failed -> HeroModel(
        tone = HeroTone.Failure,
        icon = GsIcons.Close,
        title = "本次没有成功",
        subtitle = "设备需要重启后才能再次尝试",
    )

    state.running -> HeroModel(
        tone = HeroTone.Running,
        icon = GsIcons.Bolt,
        title = "正在获取 Root",
        subtitle = state.rootTitle.ifBlank { "利用链运行中" } + " · 全程约 30 秒",
    )

    state.ready -> HeroModel(
        tone = HeroTone.Accent,
        icon = GsIcons.Bolt,
        title = "准备就绪",
        subtitle = "V19.1 · 仅适配 iQOO Pad 2",
    )

    else -> HeroModel(
        tone = HeroTone.Neutral,
        icon = state.nextStep.icon(),
        title = "还差 " + (SetupStep.Ready - state.setupStep) + " 步",
        subtitle = "下一步：" + state.nextStep.title,
    )
}

internal fun SetupStep.icon(): ImageVector = when (this) {
    SetupStep.Wireless -> GsIcons.Wifi
    SetupStep.Pairing -> GsIcons.Link
    SetupStep.Service -> GsIcons.Server
    SetupStep.Permission -> GsIcons.Shield
}

@Composable
private fun HeroDisc(
    model: HeroModel,
    progress: Float,
) {
    val colors = GlasmioTheme.colors
    val tint = when (model.tone) {
        HeroTone.Neutral -> colors.secondaryContent
        HeroTone.Accent, HeroTone.Running -> colors.accent
        HeroTone.Success -> Color(0xFF34C759)
        HeroTone.Failure -> Color(0xFFFF3B30)
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
        GlassSurface(
            modifier = Modifier.size(132.dp),
            shape = CircleShape,
        ) {
            Icon(
                imageVector = model.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(44.dp),
            )
        }
        if (model.tone == HeroTone.Running) {
            Canvas(Modifier.size(132.dp)) {
                val stroke = 5.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(inset, inset)
                drawArc(
                    color = tint.copy(alpha = 0.22f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = tint,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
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
        state.running -> PrimaryActionModel("请勿关闭应用", false, false) {}
        state.ready -> PrimaryActionModel("获取 Root", true, false) { actions.startRoot() }
        else -> PrimaryActionModel("继续", true, false) { actions.openStep(state.setupStep) }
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
        state.running -> "查看实时日志" to { actions.openLog() }
        state.rootReady || state.failed -> "查看完整日志" to { actions.openLog() }
        else -> "这次操作会发生什么" to { actions.openRisk() }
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
