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
            text = "GsRoot 使用的开源组件。许可全文随安装包分发，见 assets/licenses/。",
            style = IosTypography.subheadline,
            color = colors.secondaryContent,
        )
        Spacer(Modifier.height(18.dp))
        GlasmioSectionTitle("组件")
        GlasmioGroupedList(Modifier.fillMaxWidth()) {
            GlasmioListRow(
                title = "内核链核心",
                subtitle = "Apache License 2.0",
                showTopSeparator = false,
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
    }
}
