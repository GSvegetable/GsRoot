package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioSidebarRow
import io.github.neoruaa.glasmio.ui.GlasmioSidebarToggleIcon
import io.github.neoruaa.glasmio.ui.GlasmioSidebarToolbar

/**
 * The primary column: the same destinations, read as a vertical menu.
 */
@Composable
internal fun GsSidebar(
    state: GsRootUiState,
    actions: GsRootActions,
    onCollapse: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp),
    ) {
        GlasmioSidebarToolbar(
            leading = {
                Text(
                    text = "GsRoot",
                    style = IosTypography.headline.copy(
                        fontFamily = gsDisplayFont(),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                    ),
                    modifier = Modifier.padding(start = 12.dp),
                )
            },
            trailing = {
                GlasmioIconButton(
                    onClick = onCollapse,
                    modifier = Modifier.semantics { contentDescription = "隐藏侧栏" },
                ) {
                    GlasmioSidebarToggleIcon()
                }
            },
        )
        LazyColumn(Modifier.weight(1f)) {
            items(GsTab.entries, key = { it.name }) { tab ->
                GlasmioSidebarRow(
                    title = tab.label,
                    selected = state.tab == tab,
                    onClick = { actions.selectTab(tab) },
                    leading = {
                        Icon(
                            imageVector = tab.icon(),
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}
