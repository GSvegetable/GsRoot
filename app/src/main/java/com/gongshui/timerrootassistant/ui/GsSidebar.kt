package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsPayloadMode
import com.gongshui.timerrootassistant.root.GsPayloadStatus
import com.gongshui.timerrootassistant.root.GsPayloadVersion
import com.gongshui.timerrootassistant.root.label
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioSidebarRow

/**
 * The primary column: the armed build on top, the destinations in the middle,
 * the build catalogue below.
 *
 * The catalogue is no longer a flat run of rows.  It is the history of the
 * line, filed by the way the build is invoked, and each row keeps the build's
 * own note so two builds that differ only by a number do not look the same.
 * Choosing a destination or a build leaves the column open: the column is a
 * place to read and compare, not a one-shot dialog.
 */
@Composable
internal fun GsSidebar(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp),
    ) {
        GsSidebarHeader(state = state)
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
            item(key = "catalogue-header") {
                GsCatalogueHeader()
            }
            items(GsVersionGroups, key = { it.title }) { group ->
                GsVersionSection(
                    group = group,
                    selectedId = state.payloadVersion.id,
                    onSelect = { version -> actions.selectPayloadVersion(version) },
                )
            }
            item(key = "catalogue-tail") {
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

/**
 * The head of the column: what is being exploited, and which build is armed.
 */
@Composable
private fun GsSidebarHeader(state: GsRootUiState) {
    val colors = GlasmioTheme.colors
    val version = state.payloadVersion
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 14.dp),
    ) {
        Text(
            text = GsPayloadCatalogue.CVE,
            style = IosTypography.title2.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.35).sp,
            ),
            color = colors.content,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        val support = if (state.supportedChains > 0) {
            "${state.currentSupport} · ${state.supportedChains} 个构建"
        } else {
            state.currentSupport
        }
        Text(
            text = "支持：$support",
            style = IosTypography.caption1,
            color = if (state.supportedChains > 0) colors.accent else colors.secondaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.content.copy(alpha = 0.055f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = version.label,
                    style = IosTypography.headline.copy(fontWeight = FontWeight.Bold),
                    color = colors.content,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = version.status.label,
                    style = IosTypography.caption2,
                    color = if (version.status == GsPayloadStatus.Verified) {
                        colors.accent
                    } else {
                        colors.secondaryContent
                    },
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = version.mode.label,
                style = IosTypography.caption1,
                color = colors.secondaryContent,
                maxLines = 1,
            )
            Text(
                text = version.note,
                style = IosTypography.caption1,
                color = colors.secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The heading of the catalogue and the size of the history behind it. */
@Composable
private fun GsCatalogueHeader() {
    val colors = GlasmioTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "版本目录",
            style = IosTypography.caption1.copy(letterSpacing = 1.4.sp),
            color = colors.secondaryContent,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${GsPayloadCatalogue.versions.size} 个构建",
            style = IosTypography.caption2,
            color = colors.secondaryContent,
        )
    }
}

/** One run of builds that belong together. */
private data class GsVersionGroup(
    val title: String,
    val subtitle: String,
    val versions: List<GsPayloadVersion>,
)

/**
 * The catalogue, filed by the way the build is invoked.  A build is not a
 * number in a range: the two runs are two command lines, and the ranges are
 * only what those lines happen to cover.
 */
private val GsVersionGroups: List<GsVersionGroup> =
    GsPayloadMode.entries.mapNotNull { mode ->
        val versions = GsPayloadCatalogue.versions.filter { it.mode == mode }
        if (versions.isEmpty()) return@mapNotNull null
        GsVersionGroup(
            title = when (mode) {
                GsPayloadMode.Protocol -> "自有链"
                GsPayloadMode.Upstream -> "兼容实现"
                GsPayloadMode.KernelProfile -> "内核链"
            },
            subtitle = if (versions.size == 1) "1 个构建" else "${versions.first().label} – ${versions.last().label} · ${versions.size} 个构建",
            versions = versions,
        )
    }

/**
 * A folded run of builds.
 *
 * The header tile takes a rounded shape while it is open, the chevron turns,
 * and the rows spring out of it.
 */
@Composable
private fun GsVersionSection(
    group: GsVersionGroup,
    selectedId: Int,
    onSelect: (GsPayloadVersion) -> Unit,
) {
    val colors = GlasmioTheme.colors
    var open by rememberSaveable(group.title) {
        mutableStateOf(group.versions.any { it.id == selectedId })
    }
    LaunchedEffect(selectedId) {
        if (group.versions.any { it.id == selectedId }) open = true
    }
    val chevron by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "Section chevron",
    )

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (open) colors.content.copy(alpha = 0.06f) else Color.Transparent)
                .clickable { open = !open }
                .padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = group.title,
                    style = IosTypography.body.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.content,
                )
                Text(
                    text = group.subtitle,
                    style = IosTypography.caption1,
                    color = colors.secondaryContent,
                )
            }
            Icon(
                imageVector = GsIcons.ChevronDown,
                contentDescription = if (open) "折叠" else "展开",
                tint = colors.secondaryContent,
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer { rotationZ = chevron },
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(
                spring<IntSize>(dampingRatio = 0.86f, stiffness = 320f),
            ) + fadeIn(),
            exit = shrinkVertically(
                spring<IntSize>(dampingRatio = 0.9f, stiffness = 360f),
            ) + fadeOut(),
        ) {
            Column(Modifier.padding(bottom = 6.dp)) {
                group.versions.forEach { version ->
                    GsVersionRow(
                        version = version,
                        selected = version.id == selectedId,
                        onClick = { onSelect(version) },
                    )
                }
            }
        }
    }
}

/**
 * One build: its name, how far it got, and the one line it changed.
 *
 * The status is a dot until the build is armed; then the dot becomes the
 * check that says which build the next run will deploy.
 */
@Composable
private fun GsVersionRow(
    version: GsPayloadVersion,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val statusColor = when (version.status) {
        GsPayloadStatus.Verified -> colors.accent
        GsPayloadStatus.Tested -> colors.content.copy(alpha = 0.75f)
        GsPayloadStatus.Built -> colors.secondaryContent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.content.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = GsIcons.Check,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = version.label,
                    style = IosTypography.body.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.content,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = version.status.label,
                    style = IosTypography.caption2,
                    color = statusColor,
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = version.note,
                style = IosTypography.caption1,
                color = colors.secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
