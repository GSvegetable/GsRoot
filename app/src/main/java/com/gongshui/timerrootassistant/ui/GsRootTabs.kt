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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.label
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/** What the tablet is, and what the last run left behind. */
@Composable
fun DeviceTab(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
) {
    val colors = GlasmioTheme.colors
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
            Spacer(Modifier.height(22.dp))

            GlasmioSectionTitle("硬件")
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                state.deviceFacts.forEachIndexed { index, fact ->
                    GlasmioListRow(
                        title = fact.first,
                        detail = fact.second,
                        showTopSeparator = index != 0,
                    )
                }
            }

            if (state.deviceDetailsGranted) {
                if (state.deviceFactsExtra.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    GlasmioSectionTitle("系统授权信息")
                    GlasmioGroupedList(Modifier.fillMaxWidth()) {
                        state.deviceFactsExtra.forEachIndexed { index, fact ->
                            GlasmioListRow(
                                title = fact.first,
                                detail = fact.second,
                                showTopSeparator = index != 0,
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(18.dp))
                GlasmioButton(
                    onClick = { actions.requestDeviceDetails() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "授权查看更多", style = IosTypography.headline, color = colors.accent)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "授权后系统会弹窗一次，确认后可读取序列号等更多信息。",
                    style = IosTypography.caption1,
                    color = colors.secondaryContent,
                )
            }

            Spacer(Modifier.height(24.dp))
            GlasmioSectionTitle("诊断报告")
            MonoBlock(text = state.reportText.ifBlank { "尚未生成报告。" }, maxHeight = 320.dp)
            Spacer(Modifier.height(14.dp))
            GlasmioButton(onClick = { actions.shareReport() }, modifier = Modifier.fillMaxWidth()) {
                Text(text = "分享报告", style = IosTypography.headline, color = colors.accent)
            }
        }
    }
}

/** The version, and the two ways to reach the developer. */
@Composable
internal fun SettingsTab(
    state: GsRootUiState,
    actions: GsRootActions,
    padding: PaddingValues,
) {
    val colors = GlasmioTheme.colors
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
            Spacer(Modifier.height(22.dp))

            GlasmioSectionTitle("关于")
            var showVersion by rememberSaveable { mutableStateOf(false) }
            val latest = GsPayloadCatalogue.versions.lastOrNull()
            val updateState = when {
                latest == null -> "目录中没有可用的构建"
                latest.id == state.payloadVersion.id -> "已是最新构建（${latest.label}）"
                else -> "目录中有更新的构建 ${latest.label}"
            }
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                GlasmioListRow(
                    title = "版本",
                    detail = state.versionName.ifBlank { "未知" },
                    onClick = { },
                    showTopSeparator = false,
                    showDisclosure = false,
                )
                GlasmioListRow(title = "更新状态", detail = updateState)
                GlasmioListRow(title = "当前载荷", detail = state.payloadVersion.label)
            }
            run {
                Spacer(Modifier.height(12.dp))
                GlasmioGroupedList(Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "支持设备",
                        detail = state.supportSummary,
                        onClick = { actions.openSupported() },
                        showTopSeparator = false,
                        showDisclosure = true,
                    )
                    GlasmioListRow(
                        title = "开源许可",
                        detail = "第三方组件",
                        onClick = { actions.openLicenses() },
                        showDisclosure = true,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            GlasmioSectionTitle("内核档案")
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                GlasmioListRow(
                    title = "本机内核档案",
                    detail = state.importedProfile.ifBlank { "未导入（使用内置档案）" },
                    showTopSeparator = false,
                )
                GlasmioListRow(
                    title = "导入内核档案",
                    detail = "自己提取的 .bin",
                    onClick = { actions.importProfile() },
                    showDisclosure = true,
                )
                if (state.importedProfile.isNotEmpty()) {
                    GlasmioListRow(
                        title = "删除导入的档案",
                        detail = state.importedProfile,
                        onClick = { actions.removeProfile() },
                        showDisclosure = true,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "上游还没发布的内核，可以导入自己提取的档案：档案里写着自己那份内核，" +
                    "App 只会把它用在同一款内核上。",
                style = IosTypography.caption1,
                color = colors.secondaryContent,
            )

            Spacer(Modifier.height(24.dp))
            GlasmioSectionTitle("联系开发者")
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                GlasmioListRow(
                    title = "Twitter",
                    subtitle = "@gsyxyc",
                    leading = {
                        Icon(
                            imageVector = GsIcons.X,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(17.dp),
                        )
                    },
                    onClick = { actions.openLink("https://x.com/gsyxyc") },
                    showTopSeparator = false,
                    showDisclosure = true,
                )
                GlasmioListRow(
                    title = "Telegram",
                    subtitle = "@gs66gs",
                    leading = {
                        Icon(
                            imageVector = GsIcons.Telegram,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(17.dp),
                        )
                    },
                    onClick = { actions.openLink("https://t.me/gs66gs") },
                    showDisclosure = true,
                )
            }
        }
    }
}
