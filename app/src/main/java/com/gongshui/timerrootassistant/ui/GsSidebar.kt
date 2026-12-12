package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsPayloadStatus
import com.gongshui.timerrootassistant.root.GsPayloadVersion
import com.gongshui.timerrootassistant.root.label
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioSidebarRow

/**
 * The catalogue: what is being exploited, and every build of it.
 *
 * Every entry is a CVE-2026-98260 build of the same chain, with the note the
 * TimerRoot-vivo line wrote about it and how far it got on the device.  The
 * builds are filed in the runs they belong to, and a run folds away the way a
 * section folds away in the system settings.
 */
@Composable
internal fun GsSidebarPanel(
    state: GsRootUiState,
    actions: GsRootActions,
    query: String,
    progress: () -> Float,
    onCollapse: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    val visibleGroups = remember(query) {
        if (query.isBlank()) GsVersionGroups
        else GsVersionGroups.mapNotNull { group ->
            val matches = group.versions.filter { version ->
                listOf(version.label, version.note, version.status.label, group.subtitle)
                    .any { it.contains(query.trim(), ignoreCase = true) }
            }
            if (matches.isEmpty()) null else group.copy(versions = matches)
        }
    }
    Box(
        modifier = Modifier.fillMaxSize()
            .graphicsLayer {
                val p = progress().coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * 16.dp.toPx()
                scaleY = 0.97f + 0.03f * p
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .shadow(14.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(colors.container.copy(alpha = 0.88f))
            .border(1.dp, colors.content.copy(alpha = 0.09f), RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(GsTab.entries, key = { it.name }) { tab ->
                // The destinations come in one after the other, as the column
                // opens behind the glass.
                Box(
                    Modifier.graphicsLayer {
                        val entrance = gsStagger(progress(), tab.ordinal, GsTab.entries.size)
                        alpha = entrance
                        translationX = (1f - entrance) * -22.dp.toPx()
                    },
                ) {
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
            }
            item(key = "catalogue-header") {
                Text(
                    text = "版本目录",
                    style = IosTypography.caption1.copy(letterSpacing = 1.4.sp),
                    color = colors.secondaryContent,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = gsStagger(
                                progress(),
                                GsTab.entries.size,
                                GsTab.entries.size + 3,
                            )
                        }
                        .padding(start = 12.dp, top = 20.dp, bottom = 4.dp),
                )
            }
            items(visibleGroups, key = { it.title }) { group ->
                Box(
                    Modifier.graphicsLayer {
                        alpha = gsStagger(
                            progress(),
                            GsTab.entries.size + 1,
                            GsTab.entries.size + 3,
                        )
                    },
                ) {
                    GsVersionSection(
                        group = group,
                        selectedId = state.payloadVersion.id,
                        onSelect = { version ->
                            actions.selectPayloadVersion(version)
                            onCollapse()
                        },
                    )
                }
            }
        }
    }
}

/** One destination arrives before the next; the last one arrives last. */
private fun gsStagger(progress: Float, index: Int, count: Int): Float {
    val step = 0.07f
    val span = (1f - step * (count - 1)).coerceAtLeast(0.2f)
    return ((progress - index * step) / span).coerceIn(0f, 1f)
}

/** One run of builds that belong together. */
private data class GsVersionGroup(
    val title: String,
    val subtitle: String,
    val versions: List<GsPayloadVersion>,
)

/**
 * The catalogue is grouped by execution profile, then split into readable
 * ranges. The labels describe the technical path without upstream/downstream
 * jargon.
 */
private val GsVersionGroups: List<GsVersionGroup> = buildList {
    GsPayloadCatalogue.versions
        .groupBy { it.mode }
        .forEach { (mode, versions) ->
            val half = (versions.size + 1) / 2
            val head = versions.take(half)
            val tail = versions.drop(half)
            add(
                GsVersionGroup(
                    title = "${head.first().label} – ${head.last().label}",
                    subtitle = mode.label,
                    versions = head,
                ),
            )
            if (tail.isNotEmpty()) {
                add(
                    GsVersionGroup(
                        title = "${tail.first().label} – ${tail.last().label}",
                        subtitle = mode.label,
                        versions = tail,
                    ),
                )
            }
        }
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
                    val selected = version.id == selectedId
                    GlasmioSidebarRow(
                        title = "${version.label}  ·  ${version.note}",
                        selected = selected,
                        onClick = { onSelect(version) },
                        contentIndent = 14.dp,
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
}
