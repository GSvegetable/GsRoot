package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.gongshui.timerrootassistant.root.RootController
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow

/** The four preparation steps, each one tappable. */
@Composable
internal fun StepList(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    GlasmioGroupedList(Modifier.fillMaxWidth()) {
        SetupStep.entries.forEachIndexed { index, step ->
            val done = index < state.setupStep
            val current = index == state.setupStep
            GlasmioListRow(
                title = step.title,
                leading = { StepMark(done = done, current = current, icon = step.icon()) },
                trailing = {
                    Text(
                        text = when {
                            done -> "已完成"
                            current -> "进行中"
                            else -> "待处理"
                        },
                        style = IosTypography.subheadline,
                        color = if (current) colors.accent else colors.secondaryContent,
                    )
                },
                onClick = { actions.openStep(index) },
                showTopSeparator = index != 0,
                showDisclosure = true,
            )
        }
    }
}

@Composable
private fun StepMark(
    done: Boolean,
    current: Boolean,
    icon: ImageVector,
) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(
                when {
                    done -> Color(0xFF34C759)
                    current -> colors.accent.copy(alpha = 0.16f)
                    else -> colors.container
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (done) GsIcons.Check else icon,
            contentDescription = null,
            tint = when {
                done -> Color.White
                current -> colors.accent
                else -> colors.secondaryContent
            },
            modifier = Modifier.size(15.dp),
        )
    }
}

private data class Stage(
    val phase: RootController.Phase,
    val title: String,
    val detail: String,
)

private val stages = listOf(
    Stage(RootController.Phase.CHECK, "环境自检", "核对设备型号、内核与 V19.1 配置"),
    Stage(RootController.Phase.DEPLOY, "部署载荷", "推送二进制、kernel profile 与引导脚本"),
    Stage(RootController.Phase.SELFCHECK, "Profile 自检", "只读检查 profile 与本机是否匹配"),
    Stage(RootController.Phase.EXPLOIT, "执行利用链", "关闭 SELinux 强制，停用 vivo 反 root 探针"),
    Stage(RootController.Phase.ROOTED, "取得 uid=0", "子进程确认后进入 root shell"),
)

/** What the chain is doing right now. */
@Composable
internal fun StageList(state: GsRootUiState) {
    val colors = GlasmioTheme.colors
    val current = stages.indexOfFirst { it.phase == state.rootPhase }
    GlasmioGroupedList(Modifier.fillMaxWidth()) {
        stages.forEachIndexed { index, stage ->
            val done = current >= 0 && index < current
            val running = index == current
            GlasmioListRow(
                title = stage.title,
                subtitle = stage.detail,
                leading = {
                    Box(
                        modifier = Modifier.size(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            done -> Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF34C759)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = GsIcons.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                            }

                            running -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colors.accent,
                            )

                            else -> Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.container),
                            )
                        }
                    }
                },
                showTopSeparator = index != 0,
            )
        }
    }
}

/** What the root shell actually is, stated plainly. */
@Composable
internal fun RootFacts() {
    GlasmioGroupedList(Modifier.fillMaxWidth()) {
        GlasmioListRow(title = "身份", detail = "uid=0(root)", showTopSeparator = false)
        GlasmioListRow(title = "SELinux", detail = "permissive")
        GlasmioListRow(title = "Capability", detail = "仅 bounding set")
        GlasmioListRow(title = "有效期", detail = "重启后失效")
    }
}

/** Why the last attempt stopped, and what to do next. */
@Composable
internal fun FailureFacts(state: GsRootUiState) {
    GlasmioGroupedList(Modifier.fillMaxWidth()) {
        GlasmioListRow(title = "已执行", detail = "自检 · 部署 · profile 自检", showTopSeparator = false)
        GlasmioListRow(title = "中断于", detail = state.rootTitle.ifBlank { "利用链" })
        GlasmioListRow(title = "下一步", detail = "重启设备后再试")
    }
}
