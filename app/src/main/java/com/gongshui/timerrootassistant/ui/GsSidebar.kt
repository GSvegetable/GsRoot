package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsPayloadStatus
import com.gongshui.timerrootassistant.root.label
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioSidebarRow
import io.github.neoruaa.glasmio.ui.GlasmioSidebarToolbar

/**
 * The primary column: the destinations on top, the exploit catalogue below.
 *
 * Every entry in the catalogue is a CVE-2026-98260 build of the same chain,
 * with the note the TimerRoot-vivo line wrote about it and how far it got on
 * the device.  Picking one arms the app with that build and folds the column
 * back into the capsule.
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
                    style = IosTypography.title2.copy(
                        fontFamily = gsDisplayFont(),
                        fontWeight = FontWeight.Black,
                    ),
                    modifier = Modifier.padding(start = 12.dp),
                )
            },
        )
        LazyColumn(Modifier.weight(1f)) {
            items(GsTab.entries, key = { it.name }) { tab ->
                GlasmioSidebarRow(
                    title = tab.label,
                    selected = state.tab == tab,
                    onClick = {
                        actions.selectTab(tab)
                        onCollapse()
                    },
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
            item(key = "catalogue-header") {
                Text(
                    text = GsPayloadCatalogue.CVE,
                    style = IosTypography.caption1.copy(letterSpacing = 1.4.sp),
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 6.dp),
                )
            }
            items(GsPayloadCatalogue.versions, key = { it.id }) { version ->
                val selected = state.payloadVersion.id == version.id
                GlasmioSidebarRow(
                    title = version.label,
                    selected = selected,
                    onClick = {
                        actions.selectPayloadVersion(version)
                        onCollapse()
                    },
                    leading = {
                        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                            if (selected) {
                                Icon(
                                    imageVector = GsIcons.Check,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    },
                    trailing = {
                        Text(
                            text = version.status.label,
                            style = IosTypography.caption1,
                            color = if (version.status == GsPayloadStatus.Verified) {
                                colors.accent
                            } else {
                                colors.secondaryContent
                            },
                        )
                    },
                )
            }
        }
    }
}