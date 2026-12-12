package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.shapes.Capsule
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.navigationGlassBackground
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.rememberGlassMaterialContext
import io.github.neoruaa.glasmio.glass.rememberNavigationInnerShadows
import io.github.neoruaa.glasmio.ui.GlasmioTabBarPresentation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The motion that carries the top capsule into the primary column.
 *
 * The framework morphs between two endpoints it owns, and the page cannot
 * join that motion: nothing reports where the glass is halfway.  This motion
 * belongs to the app instead.  The glass that rests in the top bar is the
 * glass that lands in the column, so the interface never shows one piece of
 * material turning into another, and the page can step aside in step with it.
 */
internal class GsSidebarTransition {

    /** The capsule in the top bar, in window coordinates. */
    var capsuleBounds by mutableStateOf<Rect?>(null)
        private set

    /** 0 = the capsule where it rests, 1 = the column in place. */
    val travel = Animatable(0f)

    /** 0 = the column is empty, 1 = the column is filled. */
    val unfurl = Animatable(0f)

    /** The column is on screen: it is open, or on its way there or back. */
    var present by mutableStateOf(false)

    /** The top bar owns the glass again: nothing is travelling. */
    var resting by mutableStateOf(true)

    fun publishCapsule(bounds: Rect) {
        if (capsuleBounds != bounds) capsuleBounds = bounds
    }
}

/** The spring the glass rides on: quick, with a whisper of overshoot. */
private val gsTravelSpring =
    spring<Float>(dampingRatio = 0.84f, stiffness = 240f, visibilityThreshold = 0.0004f)

/** The spring the column opens with: soft, and it does not bounce. */
private val gsUnfurlSpring =
    spring<Float>(dampingRatio = 0.92f, stiffness = 300f, visibilityThreshold = 0.0004f)

@Composable
internal fun rememberGsSidebarTransition(expanded: Boolean): GsSidebarTransition {
    val transition = remember { GsSidebarTransition() }
    LaunchedEffect(expanded) {
        if (expanded) {
            transition.present = true
            transition.resting = false
            val bloom = launch {
                // The column starts to open while the glass is still gliding.
                delay(120)
                transition.unfurl.animateTo(1f, gsUnfurlSpring)
            }
            transition.travel.animateTo(1f, gsTravelSpring)
            bloom.join()
            transition.resting = true
        } else {
            transition.resting = false
            val back = launch {
                delay(70)
                transition.travel.animateTo(0f, gsTravelSpring)
            }
            transition.unfurl.animateTo(0f, gsUnfurlSpring)
            back.join()
            transition.resting = true
            transition.present = false
        }
    }
    return transition
}

/**
 * The top bar hands its glass over while it travels.
 *
 * The bar keeps its own glass out of the way and fades its labels early, so
 * the travelling glass is the only glass on screen while it is in flight.
 */
internal class GsTopBarPresentation(
    private val transition: GsSidebarTransition,
) : GlasmioTabBarPresentation {

    override val backgroundVisible: () -> Boolean = { transition.resting }

    override val contentAlpha: () -> Float =
        { 1f - (transition.travel.value * 5f).coerceIn(0f, 1f) }

    override val interactive: Boolean get() = transition.resting

    override fun onSurfaceBounds(windowBounds: Rect) {
        transition.publishCapsule(windowBounds)
    }
}

/** The width the primary column takes; the system sizes a sidebar the same way. */
internal fun gsSidebarColumnWidth(widthDp: Float, heightDp: Float): Dp {
    val maximum = if (widthDp < heightDp) 320f else 400f
    return (widthDp * 0.3125f).coerceIn(280f, maximum).dp
}

/** The height of the header row; the glass lands in it. */
private val gsHeaderHeight = 44.dp

/** The gap the column keeps from the edge of the window. */
private val gsColumnEdge = 10.dp

/** The gap between the glass and the magnifier. */
private val gsHeaderGap = 10.dp

/**
 * The primary column, and the glass on its way into it.
 *
 * The glass is drawn once, wherever it currently is: at the top of the
 * window while it rests, in the header of the column once it has landed.
 * Everything else in the column opens behind it.
 */
@Composable
internal fun GsSidebarOverlay(
    state: GsRootUiState,
    actions: GsRootActions,
    transition: GsSidebarTransition,
    backdrop: Backdrop,
    onCollapse: () -> Unit,
) {
    val colors = LocalGlassColors.current
    val density = LocalDensity.current
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            withFrameNanos { }
            focusRequester.requestFocus()
            keyboard?.show()
        } else keyboard?.hide()
    }
    // The progress is read inside the drawing code, so a travelling glass
    // costs a layer to redraw and not a tree to recompose.
    val travel: () -> Float = { transition.travel.value }
    val unfurl: () -> Float = { transition.unfurl.value }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columnWidth = gsSidebarColumnWidth(maxWidth.value, maxHeight.value)
        val bubbleWidth = columnWidth - gsColumnEdge * 2 - gsHeaderGap - gsHeaderHeight
        val headerTopPx = maxOf(
            WindowInsets.statusBars.getTop(density),
            WindowInsets.displayCutout.getTop(density),
        )
        // The column's header sits where the top bar sits, so the glass only
        // has to travel sideways.
        val headerTop = GsTopBarTopInset + with(density) { headerTopPx.toDp() }
        val landing = Rect(
            left = with(density) { gsColumnEdge.toPx() },
            top = with(density) { headerTop.toPx() },
            right = with(density) { (gsColumnEdge + bubbleWidth).toPx() },
            bottom = with(density) { (headerTop + gsHeaderHeight).toPx() },
        )
        val frame: () -> Rect = {
            val capsule = transition.capsuleBounds
            if (capsule == null) landing else gsLerpRect(capsule, landing, travel())
        }
        val flip by animateFloatAsState(
            targetValue = if (searchOpen) 360f else 0f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
            label = "Column glass flip",
        )
        Box(Modifier.fillMaxSize()) {
            // The page steps aside: a veil over what the column now covers.
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = travel().coerceIn(0f, 1f) }
                    .background(Color.Black.copy(alpha = 0.10f))
                    .clickable(enabled = transition.present) { onCollapse() },
            )
            // The column the glass joins.
            Column(
                Modifier.fillMaxHeight().width(columnWidth)
                    .padding(start = gsColumnEdge, end = gsColumnEdge),
            ) {
                Spacer(Modifier.height(headerTop))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The room the glass lands in.
                    Spacer(Modifier.width(bubbleWidth).height(gsHeaderHeight))
                    Spacer(Modifier.width(gsHeaderGap))
                    GsMagnifierBubble(
                        open = searchOpen,
                        // The magnifier waits for the glass to be most of the way there.
                        progress = {
                            unfurl() * ((travel() - 0.45f) / 0.55f).coerceIn(0f, 1f)
                        },
                        onClick = {
                            searchOpen = !searchOpen
                            if (searchOpen) searchQuery = ""
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.weight(1f)) {
                    GsSidebarPanel(
                        state = state,
                        actions = actions,
                        query = searchQuery,
                        progress = unfurl,
                        onCollapse = onCollapse,
                    )
                }
            }
            // The glass.
            GsPlacedAt(frame) {
                GsColumnGlass(
                    backdrop = backdrop,
                    glassAlpha = { (1f - travel() * 1.9f).coerceIn(0f, 1f) },
                    flatAlpha = { ((travel() - 0.42f) / 0.5f).coerceIn(0f, 1f) },
                    flip = flip,
                    modifier = Modifier.graphicsLayer {
                        // A glass that is being pulled along stretches a little
                        // in the direction of the pull, and settles on arrival.
                        val pull = runCatching { transition.travel.velocity }.getOrDefault(0f)
                        val stretch = (abs(pull) * 0.02f).coerceIn(0f, 0.045f)
                        scaleX = 1f + stretch
                        scaleY = 1f - stretch * 0.55f
                    },
                ) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            alpha = ((travel() - 0.45f) / 0.45f).coerceIn(0f, 1f)
                        },
                    ) {
                        if (!searchOpen) {
                            Text(
                                text = GsPayloadCatalogue.CVE,
                                style = IosTypography.title3.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.35).sp,
                                ),
                                color = colors.content,
                                maxLines = 1,
                            )
                        } else {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = IosTypography.body.copy(color = colors.content),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            "搜索版本号或版本说明",
                                            style = IosTypography.body,
                                            color = colors.tertiaryContent,
                                            maxLines = 1,
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The magnifier beside the glass; it opens the search inside the glass. */
@Composable
private fun GsMagnifierBubble(
    open: Boolean,
    progress: () -> Float,
    onClick: () -> Unit,
) {
    val colors = LocalGlassColors.current
    Box(
        modifier = Modifier.size(gsHeaderHeight)
            .graphicsLayer {
                val p = progress().coerceIn(0f, 1f)
                val scale = (0.7f + 0.3f * p).coerceIn(0f, 1f)
                scaleX = scale
                scaleY = scale
                alpha = p
            }
            .shadow(12.dp, RoundedCornerShape(50.dp))
            .clip(RoundedCornerShape(50.dp))
            .background(colors.container.copy(alpha = 0.94f))
            .border(1.dp, colors.content.copy(alpha = 0.12f), RoundedCornerShape(50.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (open) GsIcons.Close else GsIcons.Search,
            contentDescription = if (open) "关闭版本搜索" else "搜索版本",
            tint = colors.content,
            modifier = Modifier.size(19.dp),
        )
    }
}

/**
 * The glass itself: the material of the top bar on its way, settling into
 * the column's own surface.
 */
@Composable
private fun GsColumnGlass(
    backdrop: Backdrop,
    glassAlpha: () -> Float,
    flatAlpha: () -> Float,
    flip: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val materialContext = rememberGlassMaterialContext()
    val innerShadows = rememberNavigationInnerShadows(appearance.usesBackdrop, renderScale = .5f)
    Box(
        modifier.fillMaxSize().graphicsLayer {
            rotationX = flip
            cameraDistance = 24 * density
        },
    ) {
        // The material the top bar wears.
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = glassAlpha().coerceIn(0f, 1f) }
                .navigationGlassBackground(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    containerColor = colors.container,
                    navigationMaterial = appearance.usesBackdrop,
                    innerShadows = innerShadows,
                    isDark = colors.isDark,
                    appearance = appearance,
                    materialContext = materialContext,
                    material = NavigationGlassMaterial.RegularLarge,
                    shadowMaterial = NavigationGlassMaterial.RegularSmall,
                ),
        )
        // The surface the column keeps.
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = flatAlpha().coerceIn(0f, 1f) }
                .shadow(12.dp, RoundedCornerShape(50.dp))
                .clip(RoundedCornerShape(50.dp))
                .background(colors.container.copy(alpha = 0.94f))
                .border(1.dp, colors.content.copy(alpha = 0.12f), RoundedCornerShape(50.dp)),
        )
        Box(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            content()
        }
    }
}

/** Places its child at a rectangle inside the parent. */
@Composable
private fun GsPlacedAt(rect: () -> Rect, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val frame = rect()
        val width = frame.width.roundToInt().coerceAtLeast(0)
        val height = frame.height.roundToInt().coerceAtLeast(0)
        val placeables = measurables.map { it.measure(Constraints.fixed(width, height)) }
        val viewportWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            frame.right.roundToInt()
        }
        val viewportHeight = if (constraints.hasBoundedHeight) {
            constraints.maxHeight
        } else {
            frame.bottom.roundToInt()
        }
        layout(viewportWidth, viewportHeight) {
            placeables.forEach { it.place(frame.left.roundToInt(), frame.top.roundToInt()) }
        }
    }
}

/** The straight line between two rectangles. */
private fun gsLerpRect(from: Rect, to: Rect, t: Float): Rect {
    val p = t.coerceIn(0f, 1f)
    return Rect(
        left = from.left + (to.left - from.left) * p,
        top = from.top + (to.top - from.top) * p,
        right = from.right + (to.right - from.right) * p,
        bottom = from.bottom + (to.bottom - from.bottom) * p,
    )
}
