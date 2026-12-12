package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    GsPageScaffold(
        // The name this phone answers to, not a heading.
        title = state.deviceName.ifBlank { "设备" },
        subtitle = deviceSummary(state),
        navigation = navigation,
        padding = padding,
        stagger = stagger,
    ) {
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
                                color = GlasmioTheme.colors.accent,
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlasmioButton(
                    onClick = { actions.shareReport() },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = "分享报告", style = IosTypography.headline, color = GlasmioTheme.colors.accent)
                }
                GlasmioButton(
                    onClick = { actions.refreshDeviceInfo() },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = "重新采集", style = IosTypography.headline, color = GlasmioTheme.colors.accent)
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
