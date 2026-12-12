package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsPayloadStatus
import com.gongshui.timerrootassistant.root.GsPayloadVersion
import com.gongshui.timerrootassistant.root.label
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.NativeControlLensStyle
import io.github.neoruaa.glasmio.glass.nativeControlLens
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.isRuntimeShaderSupported
import io.github.neoruaa.glasmio.ui.LocalGlasmioTabBarPresentation
import kotlin.math.abs
import kotlin.math.roundToInt

/** The corner the column's own sheet is rounded with. */
private val GsSidebarCornerRadius: Dp = 26.dp

/** A click that answers without the platform's spreading water. */
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    clickable(interactionSource = null, indication = null, onClick = onClick)

/**
 * The primary column: what is being exploited on top, the destinations in the
 * middle, the build catalogue below.
 *
 * Every entry in the catalogue is a CVE-2026-98260 build of the same chain,
 * with the note the TimerRoot-vivo line wrote about it and how far it got on
 * the device.  The builds are filed in the runs they belong to, and a run
 * folds away the way a section folds away in the system settings.
 */
@Composable
internal fun GsSidebar(
    state: GsRootUiState,
    actions: GsRootActions,
    onCollapse: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The column's own sheet. It reaches past the framework's square pane
        // on the far side, so the four corners of the column are round.
        GsSidebarSheet(maxWidth = maxWidth, maxHeight = maxHeight)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp),
        ) {
            GsSidebarHeader()
            GsSidebarDestinations(
                state = state,
                onSelected = { tab ->
                    actions.selectTab(tab)
                    onCollapse()
                },
            )
            LazyColumn(Modifier.weight(1f)) {
                item(key = "catalogue-header") {
                    Text(
                        text = "版本目录",
                        style = IosTypography.caption1.copy(letterSpacing = 1.4.sp),
                        color = colors.secondaryContent,
                        modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 4.dp),
                    )
                }
                items(GsVersionGroups, key = { it.title }) { group ->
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

/**
 * The column's own glass.
 *
 * The framework's pane is a plain rectangle; this sheet reaches one corner
 * radius past it on the far side and past the top and the bottom, so the
 * rectangle underneath is covered and only the round shape is seen.
 */
@Composable
private fun GsSidebarSheet(maxWidth: Dp, maxHeight: Dp) {
    val colors = GlasmioTheme.colors
    val direction = LocalLayoutDirection.current
    val radius = GsSidebarCornerRadius
    // While the column grows out of the top capsule, the framework carries the
    // transition with its own glass.  This sheet would cover that glass, so it
    // steps aside for the length of the morph and comes back afterwards.
    val presentation = LocalGlasmioTabBarPresentation.current
    val morphing = presentation.capturesPreview
    val sheetAlpha = remember { Animatable(1f) }
    LaunchedEffect(morphing) {
        if (morphing) {
            sheetAlpha.animateTo(0f, tween(120))
        } else {
            sheetAlpha.animateTo(1f, tween(220))
        }
    }
    Box(
        Modifier
            .requiredWidth(maxWidth + radius * 2)
            .requiredHeight(maxHeight + radius * 2)
            .offset {
                val near = if (direction == LayoutDirection.Ltr) -radius else radius
                IntOffset(x = near.roundToPx(), y = (-radius).roundToPx())
            }
            .graphicsLayer { alpha = sheetAlpha.value }
            .drawPlainBackdrop(
                backdrop = LocalGlassBackdrop.current,
                shape = { ContinuousRoundedRectangle(radius) },
                effects = {},
                onDrawSurface = { drawRect(colors.elevatedBackground) },
            ),
    )
}

/**
 * The head of the column.
 *
 * It says what is being exploited and which build is armed, and nothing else:
 * no product name, no room name.
 */
@Composable
private fun GsSidebarHeader() {
    val colors = GlasmioTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 16.dp),
    ) {
        Text(
            text = GsPayloadCatalogue.CVE,
            style = IosTypography.title2.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
            ),
            color = colors.content,
            maxLines = 1,
        )
    }
}

/**
 * The three destinations, and the lens that travels between them.
 *
 * The lens is the same control the top capsule uses: it lifts, it refracts
 * what lies under it, and it can be held and dragged from one destination to
 * the next.
 */
@Composable
private fun GsSidebarDestinations(
    state: GsRootUiState,
    onSelected: (GsTab) -> Unit,
) {
    val colors = GlasmioTheme.colors
    val appearance = LocalGlassAppearance.current
    val density = LocalDensity.current
    val tabs = GsTab.entries
    val selected = tabs.indexOfFirst { it == state.tab }.coerceAtLeast(0)

    // The lens samples the column's own material and the titles it lifts.
    val labelsBackdrop = rememberLayerBackdrop()
    val indicatorBackdrop = rememberCombinedBackdrop(LocalGlassBackdrop.current, labelsBackdrop)
    val refracts = appearance.usesRefraction && isRuntimeShaderSupported()

    // Where every destination sits, in the column's own coordinates.
    var rowTops by remember { mutableStateOf(List(tabs.size) { 0f }) }
    var rowHeight by remember { mutableFloatStateOf(0f) }
    var firstRowTop by remember { mutableFloatStateOf(0f) }
    // Where the lens stands: a finger moves it outright, a spring settles it.
    var indicatorY by remember { mutableFloatStateOf(0f) }
    var settleTarget by remember { mutableStateOf<Float?>(null) }
    val settle = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Int?>(null) }

    fun indexAt(y: Float): Int {
        if (rowHeight <= 0f) return selected
        var best = 0
        var bestDistance = Float.MAX_VALUE
        rowTops.forEachIndexed { index, top ->
            val distance = abs(top + rowHeight / 2f - y)
            if (distance < bestDistance) {
                bestDistance = distance
                best = index
            }
        }
        return best
    }

    // The lens rests on the chosen destination unless a finger holds it.
    LaunchedEffect(selected, dragging, rowTops) {
        if (!dragging) {
            settleTarget = rowTops.getOrElse(selected) { 0f }
        }
    }
    // The spring that carries the lens home.
    LaunchedEffect(settleTarget) {
        val target = settleTarget ?: return@LaunchedEffect
        settle.snapTo(indicatorY)
        settle.animateTo(
            target,
            spring(dampingRatio = 0.82f, stiffness = 460f),
        ) { indicatorY = value }
        settleTarget = null
    }
    LaunchedEffect(dragging) {
        lift.animateTo(
            if (dragging) 1f else 0f,
            spring(dampingRatio = 0.72f, stiffness = 520f),
        )
    }

    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(tabs) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragging = true
                        preview = indexAt(indicatorY + rowHeight / 2f)
                    },
                    onDragCancel = {
                        dragging = false
                        preview = null
                    },
                    onDragEnd = {
                        val index = preview ?: indexAt(indicatorY + rowHeight / 2f)
                        dragging = false
                        preview = null
                        onSelected(tabs[index.coerceIn(0, tabs.lastIndex)])
                    },
                    onVerticalDrag = { _, amount ->
                        // The lens follows the finger outright; the spring is
                        // cancelled until the finger lets go.
                        settleTarget = null
                        val travel = (indicatorY - amount)
                            .coerceIn(0f, rowTops.lastOrNull() ?: 0f)
                        indicatorY = travel
                        preview = indexAt(travel + rowHeight / 2f)
                    },
                )
            },
    ) {
        // The destinations themselves.
        Column(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
                GsSidebarDestinationRow(
                    tab = tab,
                    selected = index == (preview ?: selected),
                    onClick = { onSelected(tab) },
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        val top = coordinates.positionInWindow().y
                        if (index == 0) {
                            firstRowTop = top
                            rowHeight = coordinates.size.height.toFloat()
                            rowTops = rowTops.toMutableList().also { it[0] = 0f }
                        } else {
                            rowTops = rowTops.toMutableList().also {
                                it[index] = top - firstRowTop
                            }
                        }
                    },
                )
            }
        }

        // A copy of the titles, invisible but recorded: the lens lifts these
        // pixels when it passes over them.
        Box(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { }
                .alpha(0f)
                .layerBackdrop(labelsBackdrop)
                .drawWithContent {
                    if (drawContext.graphicsLayer === labelsBackdrop.graphicsLayer) drawContent()
                },
        ) {
            Column(Modifier.fillMaxWidth()) {
                tabs.forEach { tab ->
                    Text(
                        text = tab.label,
                        style = IosTypography.body,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .padding(start = 48.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
                    )
                }
            }
        }

        // The lens itself.
        if (rowHeight > 0f) {
            Box(
                Modifier
                    .offset { IntOffset(0, indicatorY.roundToInt()) }
                    .fillMaxWidth()
                    .height(with(density) { rowHeight.toDp() })
                    .padding(horizontal = 2.dp)
                    .drawPlainBackdrop(
                        backdrop = indicatorBackdrop,
                        shape = { Capsule() },
                        effects = {
                            if (refracts) {
                                nativeControlLens(
                                    style = NativeControlLensStyle.TabBarIndicator,
                                    liftProgress = lift.value,
                                    isDark = colors.isDark,
                                    liftedContent = labelsBackdrop,
                                )
                            }
                        },
                        onDrawSurface = {
                            if (!refracts) drawRect(colors.content.copy(alpha = 0.1f))
                        },
                    ),
            )
        }
    }
}

/** One destination in the column. */
@Composable
private fun GsSidebarDestinationRow(
    tab: GsTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(Capsule())
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(start = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = tab.icon(),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = tab.label,
            style = IosTypography.body,
            color = colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 11.dp),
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
                // No ripple: the column answers with its own lens, not with the
                // platform's spreading water.
                .clickableNoRipple { open = !open }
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
                    GsSidebarCatalogueRow(
                        title = "${version.label}  ·  ${version.note}",
                        selected = selected,
                        onClick = { onSelect(version) },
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

/** One catalogue entry: the framework's row, without its ripple. */
@Composable
private fun GsSidebarCatalogueRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val colors = GlasmioTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(Capsule())
            .background(if (selected) colors.content.copy(alpha = 0.1f) else Color.Transparent)
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(start = 24.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = GsIcons.Check,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            style = IosTypography.body,
            color = colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 11.dp),
        )
        trailing()
    }
}
