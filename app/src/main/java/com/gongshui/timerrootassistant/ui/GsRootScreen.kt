package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonRole
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
import io.github.neoruaa.glasmio.ui.GlasmioTextField

/**
 * The whole GsRoot interface: one liquid glass stage with a status island on
 * top, a morphing action body in the middle and a dock at the bottom.
 *
 * The layout follows `design/prototype.html`; the glass itself comes from
 * Glasmio, which samples the stage drawn behind the host.
 */
@Composable
fun GsRootApp(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    GlasmioTheme(isDark = state.isDark) {
        GlasmioBackdropHost(
            modifier = modifier.fillMaxSize(),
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
                GsRootScreen(state = state, actions = actions)
            },
        )
    }
}

@Composable
private fun GsRootScreen(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    Box(Modifier.fillMaxSize()) {
        StatusIsland(
            state = state,
            actions = actions,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(top = 10.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OrbStage(state = state, actions = actions)
            Spacer(Modifier.height(18.dp))
            HeadlineBlock(state = state, actions = actions)
        }

        Dock(
            state = state,
            actions = actions,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(bottom = 14.dp),
        )

        if (state.panel != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f))
                    .clickable { actions.dismissPanel() },
            )
            InfoPanel(
                state = state,
                actions = actions,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 12.dp, vertical = 84.dp)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            )
        }

        if (state.toast != null) {
            Toast(
                text = state.toast,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(top = 72.dp),
            )
        }

        if (state.confirm != null) {
            val request = state.confirm
            // The alert samples the page behind it; without a blur backdrop
            // provider Glasmio refuses to draw.
            CompositionLocalProvider(LocalBlurBackdrop provides LocalGlassBackdrop.current) {
            GlasmioAlertDialog(
                visible = true,
                title = request.title,
                message = request.message,
                onDismissRequest = { actions.dismissConfirm() },
                buttons = listOf(
                    GlasmioAlertButtonSpec(
                        label = "取消",
                        onClick = { actions.dismissConfirm() },
                        role = GlasmioAlertButtonRole.Cancel,
                    ),
                    GlasmioAlertButtonSpec(
                        label = request.confirmLabel,
                        onClick = {
                            actions.dismissConfirm()
                            request.onConfirm()
                        },
                    ),
                ),
            )
            }
        }
    }
}

/* ------------------------------------------------------------------ island */

@Composable
private fun StatusIsland(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = GlasmioTheme.colors
    val status = state.islandStatus()

    GlassSurface(
        modifier = modifier
            .width(if (expanded) 430.dp else 236.dp)
            .height(if (expanded) 306.dp else 42.dp)
            .clip(ContinuousRoundedRectangle(if (expanded) 32.dp else 21.dp)),
        shape = ContinuousRoundedRectangle(if (expanded) 32.dp else 21.dp),
        onClick = { expanded = !expanded },
        contentAlignment = Alignment.TopStart,
    ) {
        if (expanded) {
            Column(Modifier.padding(18.dp)) {
                Text("准备状态", style = IosTypography.title3, color = colors.content)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (state.setupStep >= SetupStep.Ready) "四项全部完成，可以获取 Root。"
                    else "四项全部完成后才能获取 Root。",
                    style = IosTypography.subheadline,
                    color = colors.secondaryContent,
                )
                Spacer(Modifier.height(10.dp))
                SetupStep.entries.forEachIndexed { index, step ->
                    val done = index < state.setupStep
                    val current = index == state.setupStep && state.setupStep < SetupStep.Ready
                    SetupStepRow(
                        title = step.title,
                        status = when {
                            done -> "已完成"
                            current -> "进行中"
                            else -> "待完成"
                        },
                        done = done,
                        current = current,
                        onClick = { actions.focusStep(index) },
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                val dotColor = when (status.tone) {
                    IslandTone.Ready -> Color(0xFF34C759)
                    IslandTone.Running -> Color(0xFF007AFF)
                    IslandTone.Failed -> Color(0xFFFF3B30)
                    IslandTone.Idle -> colors.tertiaryContent
                }
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = status.text,
                    style = IosTypography.headline,
                    color = colors.content,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SetupStepRow(
    title: String,
    status: String,
    done: Boolean,
    current: Boolean,
    onClick: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    when {
                        done -> Color(0xFF34C759)
                        current -> Color(0xFF007AFF)
                        else -> colors.container
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                androidx.compose.material3.Icon(
                    imageVector = GsIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Text(
            text = title,
            style = IosTypography.body,
            color = if (done || current) colors.content else colors.secondaryContent,
            modifier = Modifier.weight(1f),
        )
        Text(text = status, style = IosTypography.subheadline, color = colors.secondaryContent)
    }
}

/* ------------------------------------------------------------------ centre */

@Composable
private fun HeadlineBlock(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    val copy = state.headlineCopy()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = copy.title,
            style = IosTypography.largeTitle,
            color = colors.content,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 340.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = copy.subtitle,
            style = IosTypography.body,
            color = colors.secondaryContent,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 380.dp),
        )
        if (copy.chips.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                copy.chips.forEach { chip -> Chip(chip) }
            }
        }
        if (copy.ghost != null) {
            Spacer(Modifier.height(6.dp))
            GlasmioButton(
                onClick = { copy.ghost!!.let { actions.ghost(it) } },
                modifier = Modifier,
            ) {
                Text(copy.ghostLabel, style = IosTypography.body, color = colors.accent)
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(13.dp))
            .background(colors.container)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(text = text, style = IosTypography.footnote, color = colors.secondaryContent)
    }
}

/* -------------------------------------------------------------------- dock */

@Composable
private fun Dock(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val items = listOf(
        DockItem("设备", GsIcons.Device, GsRootPanel.Device),
        DockItem("诊断", GsIcons.Document, GsRootPanel.Diagnostics),
        DockItem("外观", GsIcons.Moon, GsRootPanel.Appearance),
        DockItem("更多", GsIcons.Ellipsis, GsRootPanel.More),
    )
    GlassSurface(
        modifier = modifier,
        shape = ContinuousRoundedRectangle(26.dp),
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items.forEach { item ->
                val selected = state.panel == item.panel
                Column(
                    modifier = Modifier
                        .width(62.dp)
                        .height(50.dp)
                        .clip(ContinuousRoundedRectangle(21.dp))
                        .clickable { actions.togglePanel(item.panel) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (selected) colors.content else colors.secondaryContent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        style = IosTypography.caption2,
                        color = if (selected) colors.content else colors.secondaryContent,
                    )
                }
            }
        }
    }
}

private data class DockItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val panel: GsRootPanel,
)

/* ------------------------------------------------------------------- panel */

@Composable
private fun InfoPanel(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    GlassSurface(
        modifier = modifier,
        shape = ContinuousRoundedRectangle(30.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            when (state.panel) {
                GsRootPanel.Device -> {
                    PanelTitle("设备", "只读信息，来自系统公开属性。")
                    Spacer(Modifier.height(10.dp))
                    state.deviceFacts.forEach { fact ->
                        FactRow(fact.first, fact.second)
                    }
                }

                GsRootPanel.Diagnostics -> {
                    PanelTitle("诊断报告", "只读检测，不会修改系统。")
                    Spacer(Modifier.height(12.dp))
                    MonoReportBlock(state.reportText.ifBlank { "尚未生成报告。" })
                    Spacer(Modifier.height(14.dp))
                    GlasmioButton(onClick = { actions.shareReport() }) {
                        Text("分享报告", style = IosTypography.body, color = colors.accent)
                    }
                }

                GsRootPanel.Appearance -> {
                    PanelTitle("外观", "跟随系统，或手动指定。")
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedRectangle(12.dp))
                            .background(colors.container)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Segment("浅色", state.appearance == Appearance.Light) {
                            actions.setAppearance(Appearance.Light)
                        }
                        Segment("深色", state.appearance == Appearance.Dark) {
                            actions.setAppearance(Appearance.Dark)
                        }
                        Segment("跟随系统", state.appearance == Appearance.System) {
                            actions.setAppearance(Appearance.System)
                        }
                    }
                }

                GsRootPanel.More -> {
                    PanelTitle("更多", "GsRoot " + state.versionName)
                    Spacer(Modifier.height(10.dp))
                    GlasmioListRow(
                        title = "检查现有 Root 通道",
                        detail = "只读",
                        onClick = { actions.checkRootChannel() },
                    )
                    GlasmioListRow(
                        title = "分享诊断报告",
                        detail = "导出",
                        onClick = { actions.shareReport() },
                    )
                    GlasmioListRow(
                        title = "重启说明",
                        detail = "查看",
                        onClick = { actions.showRebootNote() },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "临时 Root：重启后失效。本应用不会修改分区或启动设置。",
                        style = IosTypography.footnote,
                        color = colors.secondaryContent,
                    )
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun PanelTitle(title: String, subtitle: String) {
    val colors = GlasmioTheme.colors
    Text(text = title, style = IosTypography.title1, color = colors.content)
    Spacer(Modifier.height(2.dp))
    Text(text = subtitle, style = IosTypography.subheadline, color = colors.secondaryContent)
}

@Composable
private fun FactRow(label: String, value: String) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = IosTypography.body, color = colors.secondaryContent)
        Text(
            text = value,
            style = IosTypography.body,
            color = if (value.startsWith("已匹配")) Color(0xFF34C759) else colors.content,
        )
    }
}

@Composable
private fun MonoReportBlock(text: String) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .clip(ContinuousRoundedRectangle(14.dp))
            .background(colors.container)
            .padding(12.dp),
    ) {
        Text(
            text = text,
            style = IosTypography.caption1.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 17.sp,
            ),
            color = colors.secondaryContent,
        )
    }
}

@Composable
private fun RowScope.Segment(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .weight(1f)
            .height(36.dp)
            .clip(ContinuousRoundedRectangle(9.dp))
            .background(if (selected) colors.elevatedBackground else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = IosTypography.body,
            color = if (selected) colors.content else colors.secondaryContent,
        )
    }
}

/* ------------------------------------------------------------------- toast */

@Composable
private fun Toast(text: String, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    GlassSurface(
        modifier = modifier,
        shape = ContinuousRoundedRectangle(19.dp),
    ) {
        Text(
            text = text,
            style = IosTypography.body,
            color = colors.content,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}
