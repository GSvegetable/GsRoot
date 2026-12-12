package com.gongshui.timerrootassistant.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.device.DeviceSection
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/**
 * The device page: everything the device says about itself.
 *
 * The page is a reading, not a control surface. Each group is a question the
 * device can answer; the lines that need a permission the app does not hold
 * say so and ask for it.
 */
@Composable
internal fun DeviceTab(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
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
                        // The name this phone answers to, not a heading.
                        text = state.deviceName.ifBlank { "设备" },
                        fontFamily = gsDisplayFont(),
                        fontWeight = FontWeight.Black,
                        fontSize = 34.sp,
                        letterSpacing = (-1.2).sp,
                        lineHeight = 40.sp,
                        color = colors.content,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = deviceSummary(state),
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

            if (state.deviceNeedsPermission) {
                stagger.block {
                    GlasmioGroupedList(Modifier.fillMaxWidth()) {
                        GlasmioListRow(
                            title = "补全设备信息",
                            subtitle = "电话与位置权限可以让本页显示 SIM、网络制式、Wi-Fi 名称与序列号",
                            trailing = {
                                Text(
                                    text = "去授权",
                                    style = IosTypography.subheadline,
                                    color = colors.accent,
                                )
                            },
                            onClick = { actions.requestDevicePermissions() },
                            showTopSeparator = false,
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }

            state.deviceSections.forEach { section ->
                stagger.block {
                    DeviceSectionBlock(section = section, actions = actions)
                    Spacer(Modifier.height(22.dp))
                }
            }

            stagger.block {
                GlasmioSectionTitle("诊断报告")
                MonoBlock(text = state.reportText.ifBlank { "尚未生成报告。" }, maxHeight = 320.dp)
            }
            stagger.block {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    GlasmioButton(
                        onClick = { actions.shareReport() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "分享报告", style = IosTypography.headline, color = colors.accent)
                    }
                    GlasmioButton(
                        onClick = { actions.refreshDeviceInfo() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "重新采集", style = IosTypography.headline, color = colors.accent)
                    }
                }
            }
        }
    }
}

/** One group of the device page. */
@Composable
private fun DeviceSectionBlock(
    section: DeviceSection,
    actions: GsRootActions,
) {
    GlasmioSectionTitle(section.title)
    GlasmioGroupedList(Modifier.fillMaxWidth()) {
        section.rows.forEachIndexed { index, row ->
            when {
                row.needsPermission -> GlasmioListRow(
                    title = row.label,
                    detail = row.value,
                    onClick = { actions.requestDevicePermissions() },
                    showTopSeparator = index != 0,
                    showDisclosure = true,
                )

                row.value.length > 34 -> GlasmioListRow(
                    title = row.label,
                    subtitle = row.value,
                    showTopSeparator = index != 0,
                )

                else -> GlasmioListRow(
                    title = row.label,
                    detail = row.value,
                    showTopSeparator = index != 0,
                )
            }
        }
    }
}

/** The line under the title: how much the device has told so far. */
private fun deviceSummary(state: GsRootUiState): String {
    val count = state.deviceSections.sumOf { it.rows.size }
    if (count == 0) return "正在采集"
    val pending = state.deviceSections.sumOf { section -> section.rows.count { it.needsPermission } }
    return if (pending > 0) {
        "$count 项可读信息 · $pending 项待授权"
    } else {
        "$count 项可读信息"
    }
}
