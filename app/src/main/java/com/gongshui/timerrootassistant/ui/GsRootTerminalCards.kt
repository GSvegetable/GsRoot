package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioTextField

@Composable
internal fun TerminalCard(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    var command by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(text = "Root 终端", style = IosTypography.title3, color = colors.content)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "uid=0(root) · 退出后重启即失效",
                    style = IosTypography.subheadline,
                    color = colors.secondaryContent,
                )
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
        Spacer(Modifier.height(12.dp))
        TerminalBlock(state.terminalText)
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlasmioTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = "输入 root 命令",
                modifier = Modifier.weight(1f),
            )
            GlasmioIconButton(onClick = {
                val value = command.trim()
                if (value.isNotEmpty()) {
                    actions.sendCommand(value)
                    command = ""
                }
            }) {
                Icon(
                    imageVector = GsIcons.Chevron,
                    contentDescription = "发送",
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TerminalBlock(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 150.dp, max = 260.dp)
            .clip(ContinuousRoundedRectangle(16.dp))
            .background(Color(0xFF0A0A0C))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = text.ifBlank { "root@iPA2453:/# " },
            style = IosTypography.caption1.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 19.sp,
            ),
            color = Color(0xFFD6D6DB),
        )
    }
}

@Composable
internal fun FailureCard(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(text = "为什么没成功", style = IosTypography.title3, color = colors.content)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.rootDetail.ifBlank { "利用未完成，设备可能残留需要重启清理的内核状态。" },
                    style = IosTypography.subheadline,
                    color = colors.secondaryContent,
                )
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
        Spacer(Modifier.height(12.dp))
        MiniFact("已完成", "自检 · 部署 · profile 自检")
        MiniFact("中断于", state.rootTitle.ifBlank { "利用链" })
        MiniFact("下一步", "重启设备后再试")
        Spacer(Modifier.height(14.dp))
        GlasmioButton(onClick = { actions.rebootDevice() }, modifier = Modifier.fillMaxWidth()) {
            Text(text = "我知道了", style = IosTypography.headline, color = Color.White)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "不要连续重复执行：内核残留状态必须靠重启清理。",
            style = IosTypography.caption1,
            color = colors.secondaryContent,
        )
    }
}

@Composable
private fun MiniFact(label: String, value: String) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = IosTypography.body, color = colors.secondaryContent)
        Text(text = value, style = IosTypography.body, color = colors.content)
    }
}

@Composable
internal fun MonoBlock(text: String, maxHeight: Dp) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(colors.container)
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = text,
            style = IosTypography.caption1.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            ),
            color = colors.secondaryContent,
        )
    }
}
