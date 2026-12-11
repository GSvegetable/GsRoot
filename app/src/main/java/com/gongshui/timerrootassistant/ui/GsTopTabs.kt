package com.gongshui.timerrootassistant.ui

/*
 * Adapted from Glasmio 0.1.6
 * (io.github.neoruaa.glasmio:glasmio-ui, file
 * glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlasmioTabBar.kt),
 * Copyright the Glasmio authors, licensed under the Apache License 2.0.
 *
 * GsRoot has neither a search field nor a primary sidebar, so the trailing
 * search action and the leading sidebar action are removed and an item
 * carries only a key and a label. Everything that shapes the feel is
 * unchanged: the navigation glass backplate, the native control lens that
 * lifts and refracts the selected tab, the press highlight that follows the
 * indicator, and the drag motion between tabs.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.swipeBackExcluded
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.NativeControlLensStyle
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.navigationGlassBackground
import io.github.neoruaa.glasmio.glass.nativeControlLens
import io.github.neoruaa.glasmio.glass.rememberNavigationInnerShadows
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.isRuntimeShaderSupported
import io.github.neoruaa.glasmio.glass.render.rememberGlassMaterialContext
import io.github.neoruaa.glasmio.glass.warmupNativeSheetGlass
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** A destination in the top capsule. */
data class GsTabEntry<T>(
    val key: T,
    val label: String,
    val contentDescription: String = label,
)

/** iPad-style top tab geometry, excluding the enclosing toolbar's safe-area insets. */
object GsTopTabDefaults {
    val Height = 44.dp
    val ContentPadding = 4.dp
    val IndicatorHeight = 36.dp

    /** The bar hugs this width; a caller's smaller maximum width compresses its cells. */
    @Composable
    fun <T> preferredWidth(items: List<GsTabEntry<T>>): Dp =
        tabBarNaturalWidths(items).fold(ContentPadding * 2) { total, width -> total + width }
}

@Composable
private fun <T> tabBarNaturalWidths(items: List<GsTabEntry<T>>): List<Dp> {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = IosTypography.body
    return remember(items, density, textMeasurer, labelStyle) {
        items.map { item ->
            val width = maxOf(
                textMeasurer.measure(
                    AnnotatedString(item.label),
                    labelStyle.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                ).size.width,
                textMeasurer.measure(
                    AnnotatedString(item.label),
                    labelStyle.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                ).size.width,
            )
            with(density) { width.toDp() } + 32.dp
        }
    }
}

/**
 * Content-sized top tabs with navigation glass, native press optics and a
 * draggable indicator.
 */
@Composable
fun <T> GsTopTabs(
    items: List<GsTabEntry<T>>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    onReselect: ((T) -> Unit)? = null,
    backdrop: Backdrop = LocalGlassBackdrop.current,
) {
    require(items.map { it.key }.distinct().size == items.size) { "Duplicate tab keys" }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val labelsBackdrop = rememberLayerBackdrop()
    val trackBackdrop = rememberLayerBackdrop()
    val indicatorBackdrop = rememberCombinedBackdrop(backdrop, trackBackdrop)
    val materialContext = rememberGlassMaterialContext()
    val innerShadows = rememberNavigationInnerShadows(appearance.usesBackdrop, renderScale = .5f)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val tabs = items
    val selectedIndex = tabs.indexOfFirst { it.key == selectedKey }
    val currentItems by rememberUpdatedState(tabs)
    val currentSelection by rememberUpdatedState(selectedIndex)
    val reselect by rememberUpdatedState(onReselect)
    val select by rememberUpdatedState<(T) -> Unit> { key -> onSelected(key) }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val labelStyle = IosTypography.body.copy(fontWeight = FontWeight.SemiBold)
    val naturalWidths = tabBarNaturalWidths(items)
    val naturalWidth = naturalWidths.fold(GsTopTabDefaults.ContentPadding * 2) { total, width -> total + width }

    BoxWithConstraints(
        modifier.width(naturalWidth).swipeBackExcluded().height(GsTopTabDefaults.Height)
            .selectableGroup()
            .onGloballyPositioned { coordinates = it },
    ) {
        val surfaceWidthPx = constraints.maxWidth.toFloat()
        val paddingPx = with(density) { GsTopTabDefaults.ContentPadding.toPx() }
        val totalWidthPx = (surfaceWidthPx - paddingPx * 2f).coerceAtLeast(1f)
        val labelWidthsPx = naturalWidths.map { with(density) { it.toPx() } }
        val labelRatio = totalWidthPx / labelWidthsPx.sum().coerceAtLeast(1f)
        val widthsPx = labelWidthsPx.map { (it * labelRatio).coerceAtLeast(.001f) }
        val lefts = widthsPx.runningFold(0f, Float::plus).dropLast(1)
        val centers = widthsPx.indices.map { lefts[it] + widthsPx[it] / 2f }
        val currentWidths by rememberUpdatedState(widthsPx)
        val currentCenters by rememberUpdatedState(centers)
        val currentLefts by rememberUpdatedState(lefts)
        val currentLogicalX by rememberUpdatedState<(Offset) -> Float> { position ->
            if (isLtr) position.x - paddingPx else surfaceWidthPx - paddingPx - position.x
        }
        fun indexAt(x: Float): Int = currentLefts.indexOfLast { it <= x }.coerceAtLeast(0)
        val dragOffset = remember { Animatable(0f) }
        val animation = remember(scope, tabs.size, isLtr, density.density) {
            var touchAnchor = .5f
            var pressedIndex = -1
            GsNavigationTabMotion(
                animationScope = scope,
                isTopBar = true,
                density = density.density,
                initialCenterPx = centers[selectedIndex.coerceAtLeast(0)],
                initialWidthPx = widthsPx[selectedIndex.coerceAtLeast(0)],
                heightPx = with(density) { GsTopTabDefaults.IndicatorHeight.toPx() },
                dragCoordinateSpace = { coordinates },
                onDragStarted = { position ->
                    val x = currentLogicalX(position)
                    val index = indexAt(x)
                    pressedIndex = index
                    val width = currentWidths[index]
                    touchAnchor = ((x - currentLefts[index]) / width).coerceIn(0f, 1f)
                    moveTo(currentCenters[index], width, tracking = true)
                },
                onDragStopped = { position, isTap ->
                    val index = indexAt(currentLogicalX(position))
                    moveTo(currentCenters[index], currentWidths[index])
                    if (index != currentSelection) select(currentItems[index].key)
                    else if (isTap && index == pressedIndex) reselect?.invoke(currentItems[index].key)
                    scope.launch { dragOffset.animateTo(0f, spring(1f, 300f, .5f)) }
                },
                onDragCancelled = {
                    val index = currentSelection.coerceAtLeast(0)
                    moveTo(currentCenters[index], currentWidths[index])
                    scope.launch { dragOffset.animateTo(0f, spring(1f, 300f, .5f)) }
                },
                onDrag = { position, amount ->
                    val x = currentLogicalX(position)
                    val width = currentWidths[indexAt(x)]
                    val center = (x + (.5f - touchAnchor) * width)
                        .coerceIn(currentCenters.first(), currentCenters.last())
                    moveTo(center, width, tracking = true)
                    scope.launch { dragOffset.snapTo(amount.x) }
                },
            )
        }
        val indicatorWidthPx by remember(animation) {
            derivedStateOf { animation.widthPx.roundToInt().coerceAtLeast(1) }
        }
        var previousSelection by remember(animation) { mutableIntStateOf(selectedIndex) }
        LaunchedEffect(animation, selectedIndex, centers, widthsPx) {
            val selectionChanged = previousSelection != selectedIndex
            previousSelection = selectedIndex
            val index = selectedIndex.coerceAtLeast(0)
            if (selectionChanged || !animation.isDragging) {
                if (selectionChanged || animation.isMoving) {
                    animation.moveTo(centers[index], widthsPx[index])
                } else {
                    animation.snapTo(centers[index], widthsPx[index])
                }
            }
        }
        val onUserSelected: (T) -> Unit = remember(animation) {
            { key ->
                animation.press()
                val onReselect = reselect
                if (onReselect != null && currentItems.getOrNull(currentSelection)?.key == key) onReselect(key)
                else select(key)
                animation.release()
            }
        }

        fun panelOffset(): Float {
            val fraction = (dragOffset.value / surfaceWidthPx).coerceIn(-1f, 1f)
            return paddingPx * fraction.sign * EaseOut.transform(abs(fraction))
        }
        val highlightCenterX by rememberUpdatedState<() -> Float> {
            val center = animation.centerPx
            (if (isLtr) paddingPx + center else surfaceWidthPx - paddingPx - center) + panelOffset()
        }
        val highlight = remember(scope, animation) {
            InteractiveHighlight(scope) { size, _ -> Offset(highlightCenterX(), size.height / 2f) }
        }
        val longDimension = with(density) { surfaceWidthPx.toDp().value }.coerceAtLeast(44f)
        val springProgress = if (longDimension < 120f) 0f else ((longDimension - 44f) / 116f).coerceIn(0f, 1f)
        val pressed = highlight.isPressed
        val puffSpring = remember(pressed, springProgress) {
            val response = if (pressed) .262 + (.314 - .262) * springProgress
                else .4 + (.36 - .4) * springProgress
            val damping = if (pressed) .625f else .375f + .225f * springProgress
            spring<Float>(damping, (4.0 * PI * PI / (response * response)).toFloat(), .001f)
        }
        val puff = animateFloatAsState(if (pressed) 1f else 0f, puffSpring, .001f, "Top tabs press")
        fun panelScale(): Float = 1f + 16f * puff.value / longDimension
        val panelTransform = Modifier.graphicsLayer {
            translationX = panelOffset()
            scaleX = panelScale()
            scaleY = panelScale()
        }
        Box(Modifier.fillMaxSize().graphicsLayer {
                translationX = panelOffset()
            }
            .then(if (appearance.usesBackdrop) Modifier.layerBackdrop(trackBackdrop) else Modifier)
            .navigationGlassBackground(
                backdrop = backdrop, shape = { Capsule() }, containerColor = colors.container,
                navigationMaterial = appearance.usesBackdrop, innerShadows = innerShadows,
                isDark = colors.isDark, appearance = appearance, materialContext = materialContext,
                material = NavigationGlassMaterial.RegularLarge,
                shadowMaterial = NavigationGlassMaterial.RegularSmall,
                pressProgressState = animation.pressProgressState,
                layerBlock = { scaleX = panelScale(); scaleY = panelScale() },
            ).then(highlight.modifier))

        @Composable
        fun RowScope.Labels(interactive: Boolean) {
            tabs.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Box(
                    Modifier.weight(widthsPx[index]).fillMaxHeight().clip(Capsule())
                        .then(if (interactive) Modifier else Modifier.graphicsLayer {
                            val scale = 1f + .16f * animation.pressProgress
                            scaleX = scale
                            scaleY = scale
                        })
                        .then(if (interactive) Modifier
                            .semantics { contentDescription = item.contentDescription }
                            .selectable(selected, interactionSource = null, indication = null, role = Role.Tab,
                                onClick = { onUserSelected(item.key) }) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(item.label,
                        style = if (interactive) labelStyle else labelStyle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp),
                        color = {
                            if (!interactive) colors.accent else if (selected)
                                androidx.compose.ui.graphics.lerp(colors.accent, colors.content, animation.pressProgress)
                            else colors.content
                        })
                }
            }
        }
        Row(Modifier.fillMaxSize()
            .padding(GsTopTabDefaults.ContentPadding).clip(Capsule())
            .then(panelTransform)) { Labels(interactive = true) }

        if (selectedIndex >= 0 && appearance.usesRefraction) Row(
            Modifier.fillMaxSize().clearAndSetSemantics { }.alpha(0f)
                .layerBackdrop(labelsBackdrop).drawWithContent {
                    if (drawContext.graphicsLayer === labelsBackdrop.graphicsLayer) drawContent()
                }.then(panelTransform).padding(GsTopTabDefaults.ContentPadding),
        ) { Labels(interactive = false) }

        if (selectedIndex >= 0) Box(
            Modifier.align(AbsoluteAlignment.TopLeft).graphicsLayer {
                val center = if (isLtr) paddingPx + animation.centerPx else surfaceWidthPx - paddingPx - animation.centerPx
                val panelCenter = surfaceWidthPx / 2f
                translationX = panelCenter + (center - panelCenter) * panelScale() + panelOffset() - size.width / 2f
                translationY = GsTopTabDefaults.ContentPadding.toPx()
            }.height(GsTopTabDefaults.IndicatorHeight).clearAndSetSemantics { }
                .layout { measurable, constraints ->
                    val width = indicatorWidthPx
                    val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(child.width, child.height) { child.place(0, 0) }
                },
        ) {
            Box(Modifier.fillMaxSize().layout { measurable, constraints ->
                val progress = if (appearance.usesRefraction) animation.pressProgress else 0f
                val width = (constraints.maxWidth + 16.dp.toPx() * progress).roundToInt().coerceAtLeast(1)
                val height = (constraints.maxHeight + 16.dp.toPx() * progress).roundToInt().coerceAtLeast(1)
                val child = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    child.place((constraints.maxWidth - width) / 2, (constraints.maxHeight - height) / 2)
                }
            }
                .drawPlainBackdrop(
                    backdrop = if (appearance.usesRefraction) indicatorBackdrop else emptyBackdrop(),
                    shape = { Capsule() }, effects = {
                        if (appearance.usesRefraction) nativeControlLens(
                            style = NativeControlLensStyle.TabBarIndicator,
                            liftProgress = animation.pressProgress,
                            isDark = colors.isDark, liftedContent = labelsBackdrop,
                        )
                    }, layerBlock = {
                        scaleX = panelScale() * animation.scaleX
                        scaleY = panelScale() * animation.scaleY
                        translationX = animation.flexOffsetPx * if (isLtr) 1f else -1f
                    }, onDrawSurface = {
                        if (!appearance.usesRefraction) drawRect(colors.content.copy(alpha = .1f))
                    },
                ))
        }
        Box(
            Modifier.fillMaxSize()
                .padding(
                    start = with(density) { paddingPx.toDp() },
                    end = GsTopTabDefaults.ContentPadding,
                )
                .then(animation.gestureModifier(highlight)),
        )
        if (selectedIndex >= 0 && appearance.usesRefraction && isRuntimeShaderSupported()) {
            var warmed by remember { mutableStateOf(false) }
            if (!warmed) {
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    withFrameNanos { warmed = true }
                }
                Box(
                    Modifier
                        .size(8.dp, 8.dp)
                        .clearAndSetSemantics { }
                        .graphicsLayer { alpha = 0.004f }
                        .drawPlainBackdrop(
                            backdrop = emptyBackdrop(),
                            shape = { Capsule() },
                            effects = {
                                nativeControlLens(
                                    style = NativeControlLensStyle.TabBarIndicator,
                                    liftProgress = 0.5f,
                                    isDark = colors.isDark,
                                    liftedContent = emptyBackdrop(),
                                )
                            },
                        ),
                )
                Box(
                    Modifier
                        .size(24.dp, 24.dp)
                        .clearAndSetSemantics { }
                        .graphicsLayer { alpha = 0.004f }
                        .drawPlainBackdrop(
                            backdrop = emptyBackdrop(),
                            shape = { ContinuousRoundedRectangle(8.dp) },
                            samplingScale = { _, _ -> 0.5f },
                            effects = { warmupNativeSheetGlass(colors.isDark, appearance.resolvedGlassDiffusion) },
                        ),
                )
            }
        }
    }
}
