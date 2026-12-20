package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/** The open-source components the package is built on. */
@Composable
internal fun LicenseSheet() {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = "GsRoot 使用的开源组件。",
            style = IosTypography.subheadline,
            color = colors.secondaryContent,
        )
        Spacer(Modifier.height(18.dp))
        GlasmioSectionTitle("组件")
        GlasmioGroupedList(Modifier.fillMaxWidth()) {
            GlasmioListRow(
                title = "内核链核心与内核档案",
                subtitle = "GNU GPL v3 或更高版本",
                showTopSeparator = false,
            )
            GlasmioListRow(
                title = "无线配对服务",
                subtitle = "Apache License 2.0",
            )
            GlasmioListRow(
                title = "Glasmio 界面组件",
                subtitle = "Apache License 2.0",
            )
            GlasmioListRow(
                title = "Metamorphous",
                subtitle = "SIL Open Font License 1.1",
            )
            GlasmioListRow(
                title = "Cinzel Decorative",
                subtitle = "SIL Open Font License 1.1",
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "本应用打包了 GPL-3.0-or-later 的内核链代码与内核档案，" +
                "因此整体以 GPL-3.0-or-later 许可分发。许可全文与上游的出处声明" +
                "随包放在 licenses 目录里。",
            style = IosTypography.caption1,
            color = colors.secondaryContent,
        )
    }
}
