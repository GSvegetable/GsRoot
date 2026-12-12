package com.gongshui.timerrootassistant.ui

/*
 * Adapted from Glasmio 0.1.6
 * (io.github.neoruaa.glasmio:glasmio-ui, file
 * glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlasmioTabBar.kt),
 * Copyright the Glasmio authors, licensed under the Apache License 2.0.
 *
 * GsRoot has no search field, so the trailing search action is removed and an
 * item carries only a key and a label. The leading sidebar action is kept:
 * it drives the framework's tab morph into the primary column. Everything
 * that shapes the feel is unchanged: the navigation glass backplate, the
 * native control lens that lifts and refracts the selected tab, the press
 * highlight that follows the indicator, and the drag motion between tabs.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toIntSize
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
import io.github.neoruaa.glasmio.ui.GlasmioSidebarToggleIcon
import io.github.neoruaa.glasmio.ui.LocalGlasmioTabBarPresentation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** The plain arithmetic between two numbers. */
private fun gsMix(from: Float, to: Float, t: Float): Float = from + (to - from) * t

/**
 * The bubble of the capsule, held above the pages.
 *
 * A phone draws the capsule inside the page, so the page is taken away and
 * built again when the destination changes.  The bubble belongs to the
 * capsule and not to the page: a bubble that starts at the destination
 * instead of travelling to it never lifts, and it never slides either.
 */
@Stable
class GsTabMotionHolder(
    /** The clock the bubble runs on. It outlives the page it was drawn on. */
    val scope: CoroutineScope,
) {
    /** The bubble's own motion. */
    internal var motion: GsNavigationTabMotion? = null
}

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
    val ActionWidth = 54.dp

    /** The width the search action takes at the trailing edge. */
    val SearchActionWidth = 46.dp

    /** The bar hugs this width; a caller's smaller maximum width compresses its cells. */
    @Composable
    fun <T> preferredWidth(
        items: List<GsTabEntry<T>>,
        showsSidebar: Boolean = false,
        showsSearch: Boolean = false,
    ): Dp =
        tabBarMetrics(items).fold(ContentPadding * 2) { total, metrics -> total + metrics.cellWidth } +
            (if (showsSidebar) ActionWidth else 0.dp) +
            (if (showsSearch) SearchActionWidth else 0.dp)
}

/** One tab's natural geometry: the text it needs, and the cell it occupies. */
private data class GsTabMetrics(val textWidth: Dp, val cellWidth: Dp)

@Composable
private fun <T> tabBarMetrics(items: List<GsTabEntry<T>>): List<GsTabMetrics> {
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
            val textWidth = with(density) { width.toDp() }
            GsTabMetrics(textWidth = textWidth, cellWidth = textWidth + 32.dp)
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
    onSidebarToggle: (() -> Unit)? = null,
    sidebarToggleLabel: String = "显示侧边栏",
    /** The trailing action that opens the search. */
    onSearchClick: (() -> Unit)? = null,
    /** The search is open, so the capsule steps aside for it. */
    searchActive: Boolean = false,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    /**
     * The bubble of the capsule, held above the pages.  A phone draws the
     * capsule inside the page, so the page is taken away and built again
     * when the destination changes; the bubble has to survive that.
     */
    motionHolder: GsTabMotionHolder? = null,
) {
    require(items.map { it.key }.distinct().size == items.size) { "Duplicate tab keys" }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val presentation = LocalGlasmioTabBarPresentation.current
    val isInteractive = presentation.interactive
    SideEffect { presentation.onMaterialEndpoint(colors, appearance) }
    val previewLayer = rememberGraphicsLayer()
    val previewDisplayLayer = rememberGraphicsLayer()
    val labelsBackdrop = rememberLayerBackdrop()
    val trackBackdrop = rememberLayerBackdrop()
    val indicatorBackdrop = rememberCombinedBackdrop(backdrop, trackBackdrop)
    val materialContext = rememberGlassMaterialContext()
    val innerShadows = rememberNavigationInnerShadows(appearance.usesBackdrop, renderScale = .5f)
    val scope = rememberCoroutineScope()
    // The bubble's clock belongs to the capsule, and the capsule belongs to
    // the navigation shell: it outlives the page it was drawn on.
    val motionScope = motionHolder?.scope ?: scope
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val tabs = items
    val selectedIndex = tabs.indexOfFirst { it.key == selectedKey }
    val currentItems by rememberUpdatedState(tabs)
    val currentSelection by rememberUpdatedState(selectedIndex)
    val reselect by rememberUpdatedState(onReselect)
    val currentSearchClick by rememberUpdatedState<(() -> Unit)?>(onSearchClick)
    val select by rememberUpdatedState<(T) -> Unit> { key -> onSelected(key) }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // A phone's capsule joins the morph late: it takes the framework's
    // presentation from the toolbar's slot.  Republish the rectangle whenever
    // that presentation changes, so the morph always has a source to grow
    // from, even when the capsule itself did not move.
    SideEffect {
        coordinates?.let { presentation.onSurfaceBounds(it.boundsInWindow()) }
    }
    val labelStyle = IosTypography.body.copy(fontWeight = FontWeight.SemiBold)
    val metrics = tabBarMetrics(items)
    val naturalWidths = metrics.map { it.cellWidth }
    val sidebarWidth = if (onSidebarToggle != null) GsTopTabDefaults.ActionWidth else 0.dp
    val searchWidth = if (onSearchClick != null) GsTopTabDefaults.SearchActionWidth else 0.dp
    val naturalWidth = naturalWidths.fold(GsTopTabDefaults.ContentPadding * 2 + sidebarWidth) { total, width -> total + width } + searchWidth

    BoxWithConstraints(
        modifier.width(naturalWidth).swipeBackExcluded().height(GsTopTabDefaults.Height)
            .graphicsLayer {
                // The hidden source must still draw while exporting its unattenuated preview.
                alpha = if (presentation.capturesPreview) 1f else presentation.contentAlpha().coerceIn(0f, 1f)
            }
            .drawWithContent {
                if (presentation.capturesPreview) {
                    clipRect(0f, 0f, 0f, 0f) { this@drawWithContent.drawContent() }
                    presentation.onPreviewLayer(previewLayer, size.toIntSize())
                    if (presentation.drawsContentInPlace) {
                        val opacity = presentation.contentAlpha().coerceIn(0f, 1f)
                        if (opacity >= 1f) drawLayer(previewLayer)
                        else if (opacity > 0f) {
                            // Apply opacity to a display wrapper, never to the exported layer.
                            previewDisplayLayer.record { drawLayer(previewLayer) }
                            previewDisplayLayer.alpha = opacity
                            drawLayer(previewDisplayLayer)
                        }
                    }
                } else if (presentation.drawsContentInPlace) drawContent()
            }
            .then(if (isInteractive) Modifier.selectableGroup() else Modifier.clearAndSetSemantics { })
            .layout { measurable, constraints ->
                val child = measurable.measure(constraints)
                layout(child.width, child.height) {
                    // Keep the hidden endpoint placed so its exact capsule bounds remain
                    // available after actions or insets change with the sidebar expanded.
                    child.placeWithLayer(0, 0, previewLayer)
                }
            }
            .onGloballyPositioned {
                coordinates = it
                presentation.onSurfaceBounds(it.boundsInWindow())
            },
    ) {
        val surfaceWidthPx = constraints.maxWidth.toFloat()
        val paddingPx = with(density) { GsTopTabDefaults.ContentPadding.toPx() }
        val totalWidthPx = (surfaceWidthPx - paddingPx * 2f).coerceAtLeast(1f)
        val actionCount = if (onSidebarToggle != null) 1 else 0
        val actionWidthPx = if (actionCount == 0) 0f
        else minOf(with(density) { GsTopTabDefaults.ActionWidth.toPx() }, totalWidthPx / actionCount)
        val sidebarWidthPx = actionWidthPx
        val labelWidthsPx = naturalWidths.map { with(density) { it.toPx() } }
        val searchWidthPx = if (onSearchClick != null) {
            minOf(with(density) { searchWidth.toPx() }, totalWidthPx / 2f)
        } else 0f
        val labelSpace = (totalWidthPx - actionWidthPx * actionCount - searchWidthPx).coerceAtLeast(.001f)
        val labelRatio = labelSpace / labelWidthsPx.sum().coerceAtLeast(1f)
        val widthsPx = labelWidthsPx.map { (it * labelRatio).coerceAtLeast(.001f) }
        // A cell that the toolbar squeezed shortens its label instead of cutting
        // it off: the title scales with the cell, the way a compact tab bar keeps
        // every word readable.
        val labelPaddingPx = with(density) { 16.dp.toPx() }
        val labelScale = metrics.indices.fold(1f) { scale, index ->
            val text = with(density) { metrics[index].textWidth.toPx() }
            if (text <= 0f) scale else minOf(scale, (widthsPx[index] - labelPaddingPx) / text)
        }.coerceIn(.75f, 1f)
        val scaledLabelStyle = if (labelStyle.fontSize == TextUnit.Unspecified) labelStyle
        else labelStyle.copy(fontSize = (labelStyle.fontSize.value * labelScale).sp)
        val lefts = widthsPx.runningFold(sidebarWidthPx, Float::plus).dropLast(1)
        val centers = widthsPx.indices.map { lefts[it] + widthsPx[it] / 2f }
        val currentWidths by rememberUpdatedState(widthsPx)
        val currentCenters by rememberUpdatedState(centers)
        val currentLefts by rememberUpdatedState(lefts)
        val currentLogicalX by rememberUpdatedState<(Offset) -> Float> { position ->
            if (isLtr) position.x - paddingPx else surfaceWidthPx - paddingPx - position.x
        }
        fun indexAt(x: Float): Int = currentLefts.indexOfLast { it <= x }.coerceAtLeast(0)
        // The search sits at the trailing edge of the capsule, outside the
        // cells of the tabs.  The gesture layer covers the whole capsule, so
        // it has to know where the search is: otherwise a tap on the
        // magnifying glass is read as a tap on the last tab, and the app
        // changes its destination instead of opening the search.
        val searchLeftPx =
            if (onSearchClick == null) Float.MAX_VALUE else surfaceWidthPx - paddingPx - searchWidthPx
        fun isSearchSlot(x: Float): Boolean = x >= searchLeftPx
        val dragOffset = remember { Animatable(0f) }
        val animation = remember(motionHolder, tabs.size, isLtr, density.density) {
            var touchAnchor = .5f
            var pressedIndex = -1
            var pressedSearch = false
            motionHolder?.motion ?: GsNavigationTabMotion(
                animationScope = motionScope,
                isTopBar = true,
                density = density.density,
                initialCenterPx = centers[selectedIndex.coerceAtLeast(0)],
                initialWidthPx = widthsPx[selectedIndex.coerceAtLeast(0)],
                heightPx = with(density) { GsTopTabDefaults.IndicatorHeight.toPx() },
                dragCoordinateSpace = { coordinates },
                onDragStarted = { position ->
                    val x = currentLogicalX(position)
                    if (isSearchSlot(x)) {
                        // The search has an action of its own; the lens does
                        // not follow it.
                        pressedSearch = true
                    } else {
                        pressedSearch = false
                        val index = indexAt(x)
                        pressedIndex = index
                        val width = currentWidths[index]
                        touchAnchor = ((x - currentLefts[index]) / width).coerceIn(0f, 1f)
                        moveTo(currentCenters[index], width, tracking = true)
                    }
                },
                onDragStopped = { position, isTap ->
                    if (pressedSearch) {
                        pressedSearch = false
                        currentSearchClick?.invoke()
                        motionScope.launch { dragOffset.animateTo(0f, spring(1f, 300f, .5f)) }
                    } else {
                        val index = indexAt(currentLogicalX(position))
                        moveTo(currentCenters[index], currentWidths[index])
                        if (index != currentSelection) select(currentItems[index].key)
                        else if (isTap && index == pressedIndex) reselect?.invoke(currentItems[index].key)
                        motionScope.launch { dragOffset.animateTo(0f, spring(1f, 300f, .5f)) }
                    }
                },
                onDragCancelled = {
                    pressedSearch = false
                    val index = currentSelection.coerceAtLeast(0)
                    moveTo(currentCenters[index], currentWidths[index])
                    motionScope.launch { dragOffset.animateTo(0f, spring(1f, 300f, .5f)) }
                },
                onDrag = { position, amount ->
                    val x = currentLogicalX(position)
                    if (!isSearchSlot(x)) {
                        val width = currentWidths[indexAt(x)]
                        val center = (x + (.5f - touchAnchor) * width)
                            .coerceIn(currentCenters.first(), currentCenters.last())
                        moveTo(center, width, tracking = true)
                        motionScope.launch { dragOffset.snapTo(amount.x) }
                    }
                },
            ).also { motionHolder?.motion = it }
        }
        // The capsule that is really on screen measures itself against its
        // own coordinates, not against the ones of a page that is gone.
        SideEffect { animation.attachCoordinateSpace { coordinates } }
        // Match the tab indicator's logical coordinate system so the lens
        // travels smoothly from the selected tab into the trailing search slot.
        val searchCenterPx = surfaceWidthPx - paddingPx * 2f - searchWidthPx / 2f
        val searchBubbleWidthPx = with(density) { 38.dp.toPx() }
        // The bubble's own spring already animates its place and its width.
        // This only adds the travel into the search slot, which is a switch and
        // not a moving target: reading the spring's values while composing
        // would recompose the whole bar on every frame of the bubble's travel,
        // which is exactly when the bar has to stay cheap.
        val searchMorph = animateFloatAsState(
            targetValue = if (searchActive) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            label = "Navigation bubble to search",
        )
        fun indicatorCenter(): Float = gsMix(animation.centerPx, searchCenterPx, searchMorph.value)
        fun indicatorWidth(): Float = gsMix(animation.widthPx, searchBubbleWidthPx, searchMorph.value)
        var previousSelection by remember(animation) { mutableIntStateOf(selectedIndex) }
        LaunchedEffect(animation, isInteractive, selectedIndex, centers, widthsPx) {
            val selectionChanged = previousSelection != selectedIndex
            previousSelection = selectedIndex
            val index = selectedIndex.coerceAtLeast(0)
            if (!isInteractive) {
                // Keep the sidebar transition's hidden tab preview at its current endpoint.
                animation.cancelPress()
                animation.snapTo(centers[index], widthsPx[index])
                dragOffset.snapTo(0f)
            } else if (selectionChanged || !animation.isDragging) {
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
        LaunchedEffect(highlight, isInteractive) { if (!isInteractive) highlight.cancelPress() }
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
        // The search takes the capsule's place, so the capsule steps out of the way.
        val searchFade by animateFloatAsState(
            targetValue = if (searchActive) 0f else 1f,
            animationSpec = tween(180),
            label = "Top tabs search fade",
        )
        fun panelScale(): Float = 1f + 16f * puff.value / longDimension
        val panelTransform = Modifier.graphicsLayer {
            translationX = panelOffset()
            scaleX = panelScale()
            scaleY = panelScale()
        }
        Box(Modifier.fillMaxSize().graphicsLayer {
                translationX = panelOffset()
                alpha = (if (presentation.backgroundVisible()) 1f else 0f) * searchFade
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
            if (onSidebarToggle != null) Box(
                Modifier.weight(sidebarWidthPx).fillMaxHeight().clip(Capsule())
                    .then(if (interactive && isInteractive) Modifier
                        .semantics { contentDescription = sidebarToggleLabel }
                        .clickable(interactionSource = null, indication = null, role = Role.Button,
                            onClick = onSidebarToggle) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                GlasmioSidebarToggleIcon(tint = colors.content)
            }
            tabs.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Box(
                    Modifier.weight(widthsPx[index]).fillMaxHeight().clip(Capsule())
                        .then(if (interactive) Modifier else Modifier.graphicsLayer {
                            val scale = 1f + .16f * animation.pressProgress
                            scaleX = scale
                            scaleY = scale
                        })
                        .then(if (interactive && isInteractive) Modifier
                            .semantics { contentDescription = item.contentDescription }
                            .selectable(selected, interactionSource = null, indication = null, role = Role.Tab,
                                onClick = { onUserSelected(item.key) }) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(item.label,
                        style = if (interactive) scaledLabelStyle
                        else scaledLabelStyle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp),
                        color = {
                            if (!interactive) colors.accent else if (selected)
                                androidx.compose.ui.graphics.lerp(colors.accent, colors.content, animation.pressProgress)
                            else colors.content
                        })
                }
            }
            if (onSearchClick != null) {
                // The search action sits at the trailing edge, behind a hairline.
                Box(
                    Modifier
                        .width(with(density) { searchWidthPx.toDp() })
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(Capsule())
                            .then(if (interactive && isInteractive) Modifier
                                .semantics { contentDescription = "搜索" }
                                .clickable(interactionSource = null, indication = null, role = Role.Button,
                                    onClick = onSearchClick) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = GsIcons.Search,
                            contentDescription = null,
                            tint = colors.content,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize()
            .padding(GsTopTabDefaults.ContentPadding).clip(Capsule())
            .graphicsLayer { alpha = searchFade }
            .then(panelTransform)) { Labels(interactive = true) }

        if (selectedIndex >= 0 && appearance.usesRefraction) Row(
            Modifier.fillMaxSize().clearAndSetSemantics { }.alpha(0f)
                .layerBackdrop(labelsBackdrop).drawWithContent {
                    if (drawContext.graphicsLayer === labelsBackdrop.graphicsLayer) drawContent()
                }.then(panelTransform).padding(GsTopTabDefaults.ContentPadding),
        ) { Labels(interactive = false) }

        if (selectedIndex >= 0) Box(
            Modifier.align(AbsoluteAlignment.TopLeft).graphicsLayer {
                val placed = indicatorCenter()
                val center = if (isLtr) {
                    paddingPx + placed
                } else {
                    surfaceWidthPx - paddingPx - placed
                }
                val panelCenter = surfaceWidthPx / 2f
                translationX = panelCenter + (center - panelCenter) * panelScale() + panelOffset() - size.width / 2f
                translationY = GsTopTabDefaults.ContentPadding.toPx()
                alpha = if (searchActive) 1f else searchFade
            }.height(GsTopTabDefaults.IndicatorHeight).clearAndSetSemantics { }
                .layout { measurable, constraints ->
                    val width = indicatorWidth().roundToInt().coerceAtLeast(1)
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
        if (searchActive && onSearchClick != null) {
            // Keep the magnifier crisp above the moving glass lens.
            Box(
                Modifier
                    .align(AbsoluteAlignment.TopRight)
                    .width(with(density) { searchWidthPx.toDp() })
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GsIcons.Search,
                    contentDescription = "搜索",
                    tint = colors.content,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        // While the column is taking the capsule away, the capsule is a
        // picture and not a control: it may not be pressed or dragged.
        if (isInteractive) {
            Box(
                Modifier.fillMaxSize()
                    .padding(
                        start = with(density) { (paddingPx + sidebarWidthPx).toDp() },
                        end = GsTopTabDefaults.ContentPadding,
                    )
                    .then(animation.gestureModifier(highlight)),
            )
        }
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
