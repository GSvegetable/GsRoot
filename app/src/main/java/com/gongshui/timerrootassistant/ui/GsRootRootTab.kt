package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.R
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsPayloadVersion
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlassColors
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize

/**
 * The main screen: one line that says where the chain stands, one list, one
 * button. Everything else lives in a sheet.
 */
@Composable
fun RootTab(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
) {
    val colors = GlasmioTheme.colors
    val hero = heroOf(state)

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
            if (hero.tone == HeroTone.Neutral) {
                BrandLockup(state = state)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HeroBadge(model = hero)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = hero.title,
                            style = IosTypography.title3,
                            color = colors.content,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = hero.subtitle,
                            style = IosTypography.subheadline,
                            color = colors.secondaryContent,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    VersionBadge(version = state.payloadVersion)
                }
            }
            if (!state.running) {
                Spacer(Modifier.height(12.dp))
                DeviceSelectorRow(state = state, actions = actions)
            }
            if (state.running) {
                Spacer(Modifier.height(16.dp))
                ProgressTrack(progress = state.progress)
            }
            Spacer(Modifier.height(24.dp))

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
}

/**
 * The classification and the build that is armed.
 *
 * The number travels when it changes: the old one leaves upwards and the new
 * one arrives from below, the way a counter rolls over.
 */
@Composable
private fun VersionBadge(version: GsPayloadVersion) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(colors.container)
            .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = GsPayloadCatalogue.CVE,
            style = IosTypography.caption1.copy(letterSpacing = 0.6.sp),
            color = colors.secondaryContent,
        )
        Spacer(Modifier.width(8.dp))
        AnimatedContent(
            targetState = version.label.removePrefix("v"),
            transitionSpec = {
                val slide = spring<IntOffset>(dampingRatio = 0.78f, stiffness = 420f)
                val grow = spring<Float>(dampingRatio = 0.78f, stiffness = 420f)
                (slideInVertically(slide) { height -> height / 2 } + fadeIn() +
                    scaleIn(initialScale = 0.86f, animationSpec = grow)) togetherWith
                    (slideOutVertically(slide) { height -> -height / 2 } + fadeOut() +
                        scaleOut(targetScale = 0.86f, animationSpec = grow))
            },
            label = "Version number",
        ) { number ->
            Text(
                text = number,
                style = IosTypography.headline,
                color = colors.accent,
            )
        }
    }
}

/**
 * The idle header: the app's own name, set in the lettering the project uses
 * on its seal, with the launcher mark inside a double rule.
 */
@Composable
private fun BrandLockup(state: GsRootUiState) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandSeal()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "GsRoot",
                style = TextStyle(
                    fontFamily = FontFamily(Font(R.font.gs_metamorphous)),
                    fontSize = 34.sp,
                    lineHeight = 36.sp,
                    letterSpacing = 0.4.sp,
                ),
                color = colors.content,
            )
            Text(
                text = "TEMPORARY ROOT · 1888",
                style = TextStyle(
                    fontFamily = FontFamily(Font(R.font.gs_cinzel)),
                    fontSize = 8.sp,
                    letterSpacing = 2.4.sp,
                ),
                color = colors.secondaryContent.copy(alpha = 0.75f),
            )
        }
        Spacer(Modifier.width(8.dp))
        VersionBadge(version = state.payloadVersion)
    }
}

/** The launcher mark inside two hairline rings. */
@Composable
private fun BrandSeal() {
    val colors = GlasmioTheme.colors
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val hair = 1.dp.toPx()
            drawCircle(
                color = colors.accent.copy(alpha = 0.55f),
                radius = size.minDimension / 2 - hair,
                style = Stroke(hair),
            )
            drawCircle(
                color = colors.accent.copy(alpha = 0.25f),
                radius = size.minDimension / 2 - 4.dp.toPx(),
                style = Stroke(hair * 0.7f),
            )
        }
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(26.dp).clip(CircleShape),
        )
    }
}

/** Which chain is armed, and whether the phone or the user chose it. */
@Composable
private fun DeviceSelectorRow(state: GsRootUiState, actions: GsRootActions) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(14.dp))
            .background(colors.container)
            .clickable { actions.openDevicePicker() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = GsIcons.Device,
            contentDescription = null,
            tint = colors.secondaryContent,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (state.deviceAuto) "设备 · 自动匹配" else "设备 · 手动选择",
                style = IosTypography.caption1,
                color = colors.secondaryContent,
            )
            Text(
                text = state.deviceProfile,
                style = IosTypography.subheadline,
                color = colors.content,
            )
        }
        Text(
            text = "选择",
            style = IosTypography.caption1,
            color = colors.accent,
        )
        Icon(
            imageVector = GsIcons.Chevron,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(12.dp),
        )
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
        subtitle = "${state.rootTitle.ifBlank { "利用链运行中" }} · 约 30 秒",
    )

    state.ready -> HeroModel(
        tone = HeroTone.Accent,
        icon = GsIcons.Bolt,
        title = "就绪",
        subtitle = "${state.payloadVersion.label} · ${state.deviceProfile}",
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
