package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioTextField

/**
 * The centre body. It is a small glass disc while idle and grows into a card
 * that carries the current step, the live exploit trace or the root terminal.
 */
@Composable
fun OrbStage(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    val card = state.mode != GsRootMode.Home
    val shape = if (card) ContinuousRoundedRectangle(34.dp) else CircleShape

    GlassSurface(
        modifier = modifier
            .then(if (card) Modifier.fillMaxWidth().widthIn(max = 400.dp) else Modifier.size(188.dp))
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessLow),
            ),
        shape = shape,
        contentAlignment = Alignment.TopStart,
    ) {
        when (state.mode) {
            GsRootMode.Home -> OrbFace(state = state, actions = actions)
            GsRootMode.Setup -> SetupCard(state = state, actions = actions)
            GsRootMode.Running -> RunCard(state = state)
            GsRootMode.Terminal -> TerminalCard(state = state, actions = actions)
            GsRootMode.Failure -> FailureCard(state = state, actions = actions)
        }
    }
}

@Composable
private fun OrbFace(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    val icon = when {
        state.rootReady -> GsIcons.Terminal
        state.needsReboot -> GsIcons.Close
        state.setupDone -> GsIcons.Bolt
        else -> GsIcons.Wifi
    }
    val label = when {
        state.rootReady -> "打开终端"
        state.needsReboot -> "查看原因"
        state.setupDone -> "获取 Root"
        else -> "继续"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(188.dp)
            .clickable {
                when {
                    state.rootReady -> actions.openTerminal()
                    state.needsReboot -> actions.openFailure()
                    state.setupDone -> actions.startRoot()
                    else -> actions.openSetup()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.content,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(text = label, style = IosTypography.headline, color = colors.content)
        }
    }
}

@Composable
private fun SetupCard(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    val step = state.setupStep.coerceIn(0, SetupStep.entries.lastIndex)
    val content = setupContent(step)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(text = content.title, style = IosTypography.title3, color = colors.content)
                Spacer(Modifier.height(4.dp))
                Text(text = content.description, style = IosTypography.subheadline, color = colors.secondaryContent)
            }
            GlasmioIconButton(onClick = { actions.backHome() }) {
                Icon(
                    imageVector = GsIcons.Close,
                    contentDescription = "关闭",
                    tint = colors.secondaryContent,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        StepDots(current = step)
        Spacer(Modifier.height(14.dp))

        if (step == 1) {
            Field("配对端口") {
                GlasmioTextField(
                    value = state.pairingPort,
                    onValueChange = { actions.onPairingPortChange(it) },
                    placeholder = "例如 37123",
                    trailing = { Text("已自动找到", style = IosTypography.caption1, color = colors.accent) },
                )
            }
            Spacer(Modifier.height(12.dp))
            Field("配对码") {
                GlasmioTextField(
                    value = state.pairingCode,
                    onValueChange = { actions.onPairingCodeChange(it) },
                    placeholder = "6 位数字",
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        if (step == 2) {
            Field("连接端口") {
                GlasmioTextField(
                    value = state.connectPort,
                    onValueChange = { actions.onConnectPortChange(it) },
                    placeholder = "无线调试主页面的端口",
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        GlasmioButton(
            onClick = {
                when (step) {
                    0 -> actions.openWirelessSettings()
                    1 -> actions.pair()
                    2 -> actions.startService()
                    else -> actions.requestPermission()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = content.cta, style = IosTypography.headline, color = Color.White)
        }
        Spacer(Modifier.height(10.dp))
        Text(text = content.note, style = IosTypography.caption1, color = colors.secondaryContent)
    }
}

@Composable
private fun Field(label: String, content: @Composable () -> Unit) {
    val colors = GlasmioTheme.colors
    Column {
        Text(text = label, style = IosTypography.caption1, color = colors.secondaryContent)
        Spacer(Modifier.height(5.dp))
        content()
    }
}

@Composable
private fun StepDots(current: Int) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        SetupStep.entries.forEachIndexed { index, _ ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(ContinuousRoundedRectangle(2.dp))
                    .background(if (index <= current) colors.accent else colors.container),
            )
        }
    }
}

private data class SetupContent(
    val title: String,
    val description: String,
    val cta: String,
    val note: String,
)

private fun setupContent(step: Int): SetupContent = when (step) {
    0 -> SetupContent(
        title = "打开无线调试",
        description = "进入「设置 › 开发者选项 › 无线调试」并打开开关。",
        cta = "打开无线调试设置",
        note = "打开后返回这里，GsRoot 会继续下一步。",
    )

    1 -> SetupContent(
        title = "配对无线调试",
        description = "在系统页面点「使用配对码配对设备」，GsRoot 会自动找到配对端口，你只需要填 6 位配对码。",
        cta = "配对",
        note = "连接目标固定为本机 127.0.0.1，不会连接外部主机。",
    )

    2 -> SetupContent(
        title = "启动内置 Shizuku",
        description = "GsRoot 会通过本机 ADB 连接启动内置 Shizuku 服务。",
        cta = "启动服务",
        note = "只会启动 Shizuku Server，不会执行任意命令，也不会修改分区。",
    )

    else -> SetupContent(
        title = "授予 GsRoot 权限",
        description = "服务在线后申请授权，是否允许由你决定。",
        cta = "申请授权",
        note = "拒绝不会影响设备，只是不执行后续操作。",
    )
}
