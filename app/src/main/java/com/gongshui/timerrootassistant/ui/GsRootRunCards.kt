package com.gongshui.timerrootassistant.ui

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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import com.gongshui.timerrootassistant.root.RootController
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioButton

@Composable
internal fun RunCard(state: GsRootUiState) {
    val colors = GlasmioTheme.colors
    var logOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
    ) {
        Text(text = "获取 Root", style = IosTypography.title3, color = colors.content)
        Spacer(Modifier.height(2.dp))
        Text(text = "V19.1 · iQOO Pad 2", style = IosTypography.subheadline, color = colors.secondaryContent)
        Spacer(Modifier.height(12.dp))

        val stages = runStages()
        val currentIndex = stages.indexOfFirst { it.phase == state.rootPhase }
        stages.forEachIndexed { index, stage ->
            StageRow(
                title = stage.title,
                detail = stage.detail,
                done = currentIndex >= 0 && index < currentIndex,
                running = stage.phase == state.rootPhase,
                failed = state.rootPhase == RootController.Phase.FAILED && index == currentIndex,
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { logOpen = !logOpen },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = GsIcons.Chevron,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(14.dp),
            )
            Text(text = "实时日志", style = IosTypography.subheadline, color = colors.accent)
        }

        if (logOpen) {
            Spacer(Modifier.height(8.dp))
            MonoBlock(text = state.terminalText.ifBlank { "等待输出…" }, maxHeight = 150.dp)
        }

        Spacer(Modifier.height(14.dp))
        GlasmioButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text(text = "正在执行…", style = IosTypography.headline, color = Color.White)
        }
    }
}

private data class RunStage(
    val phase: RootController.Phase,
    val title: String,
    val detail: String,
)

private fun runStages(): List<RunStage> = listOf(
    RunStage(RootController.Phase.CHECK, "环境自检", "核对设备型号、内核与 V19.1 配置"),
    RunStage(RootController.Phase.DEPLOY, "部署载荷", "推送二进制、kernel profile 与引导脚本"),
    RunStage(RootController.Phase.SELFCHECK, "Profile 自检", "只读检查 profile 与本机是否匹配"),
    RunStage(RootController.Phase.EXPLOIT, "执行利用链", "关闭 SELinux 强制并停用 vivo 反 root 探针"),
    RunStage(RootController.Phase.ROOTED, "握手并取得 uid=0", "子进程确认后进入 root shell"),
)

@Composable
private fun StageRow(
    title: String,
    detail: String,
    done: Boolean,
    running: Boolean,
    failed: Boolean,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    when {
                        failed -> Color(0xFFFF3B30)
                        done -> Color(0xFF34C759)
                        running -> Color.Transparent
                        else -> colors.container
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(
                    imageVector = GsIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Column {
            Text(
                text = title,
                style = IosTypography.body,
                color = if (done || running) colors.content else colors.secondaryContent,
            )
            Text(text = detail, style = IosTypography.caption1, color = colors.secondaryContent)
        }
    }
}
