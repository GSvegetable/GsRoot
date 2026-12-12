package com.gongshui.timerrootassistant.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.label
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioGroupedTableFooter
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/** Appearance, about, and the two device actions that are not the main flow. */
@Composable
internal fun SettingsTab(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
    sweep: GsSweepState,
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
                        text = "Settings",
                        fontFamily = gsDisplayFont(),
                        fontWeight = FontWeight.Black,
                        fontSize = 34.sp,
                        letterSpacing = (-1.2).sp,
                        lineHeight = 40.sp,
                        color = colors.content,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "外观、载荷与设备",
                        style = IosTypography.caption1.copy(letterSpacing = 0.4.sp),
                        color = colors.secondaryContent,
                    )
                }
            }
            stagger.block {
                if (compact) {
                    // A phone has no toolbar: the capsule belongs to the page.
                    Spacer(Modifier.height(14.dp))
                    navigation()
                    Spacer(Modifier.height(20.dp))
                } else {
                    Spacer(Modifier.height(18.dp))
                }
            }

            stagger.block {
                GlasmioSectionTitle("外观")
                GlasmioGroupedList(Modifier.fillMaxWidth()) {
                    Appearance.entries.forEachIndexed { index, option ->
                        val selected = state.appearance == option
                        GlasmioListRow(
                            title = option.label,
                            trailing = {
                                if (selected) {
                                    Icon(
                                        imageVector = GsIcons.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            onClick = { actions.setAppearance(option) },
                            showTopSeparator = index != 0,
                        )
                    }
                }
            }

            stagger.block {
                Spacer(Modifier.height(24.dp))
                GlasmioSectionTitle("关于")
                GlasmioGroupedList(Modifier.fillMaxWidth()) {
                    GlasmioListRow(title = "版本", detail = state.versionName, showTopSeparator = false)
                    GlasmioListRow(title = "利用载荷", detail = "timer_vivo19")
                    GlasmioListRow(title = "内核 profile", detail = "V19.1 · iPA2453")
                    GlasmioListRow(
                        title = "查看版本更新",
                        detail = "比较目录中的最新构建",
                        onClick = { actions.checkVersionUpdate() },
                    )
                }
                GlasmioGroupedTableFooter("载荷与 profile 的 md5 由 CI 与设备端各校验一次。")
            }

            stagger.block {
                Spacer(Modifier.height(24.dp))
                GlasmioSectionTitle("载荷")
                GlasmioGroupedList(Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = state.payloadVersion.label,
                        detail = state.payloadVersion.note,
                        showTopSeparator = false,
                    )
                    GlasmioListRow(title = "分类", detail = GsPayloadCatalogue.CVE)
                    GlasmioListRow(title = "状态", detail = state.payloadVersion.status.label)
                }
            }

            stagger.block {
                Spacer(Modifier.height(24.dp))
                GlasmioSectionTitle("设备")
                GlasmioGroupedList(Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "状态强制刷新",
                        detail = "重新采集设备状态",
                        onClick = {
                            sweep.trigger()
                            actions.forceRefreshState()
                        },
                        showTopSeparator = false,
                    )
                    GlasmioListRow(
                        title = "检查现有 Root 通道",
                        detail = "只读",
                        onClick = { actions.checkRootChannel() },
                    )
                    GlasmioListRow(
                        title = "重启设备",
                        titleColor = colors.destructive,
                        onClick = { actions.rebootDevice() },
                    )
                }
                GlasmioGroupedTableFooter("临时 Root 只存在于内存，重启即失效。")
            }
        }
    }
}
