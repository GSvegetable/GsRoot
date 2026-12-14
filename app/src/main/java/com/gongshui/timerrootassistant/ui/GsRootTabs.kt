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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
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
            Text(
                text = "只读信息，来自系统公开属性。",
                style = IosTypography.subheadline,
                color = colors.secondaryContent,
            )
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
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                GlasmioListRow(
                    title = "版本",
                    detail = state.versionName,
                    onClick = { actions.openVersion() },
                    showTopSeparator = false,
                    showDisclosure = true,
                )
            }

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
