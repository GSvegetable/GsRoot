package com.gongshui.timerrootassistant.ui

/*
 * Adapted from Glasmio 0.1.6
 * (io.github.neoruaa.glasmio:glasmio-ui, file
 * glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/NavigationTabMotion.kt),
 * Copyright the Glasmio authors, licensed under the Apache License 2.0.
 *
 * The tab capsule, its lens lift and its flex all advance on the same clock
 * with independent springs. The loupe deformation helpers are copied from the
 * same release because the framework keeps them internal to its own module.
 */

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.util.lerp
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import io.github.neoruaa.glasmio.glass.LiquidMenuSpring
import io.github.neoruaa.glasmio.glass.LiquidMenuSpringSpec
import io.github.neoruaa.glasmio.glass.awaitHorizontalControlGesture
import io.github.neoruaa.glasmio.ui.GlasmioLoupeFlex
import io.github.neoruaa.glasmio.ui.GlasmioLoupeFlexMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.tanh

private const val ReferenceFrameSeconds = 1f / 60f

/** Largest frame gap accepted by an integrator, so a long stall cannot fling a lens across the screen. */
private const val MaxFrameSeconds = 0.1f

/** Initial slope of UIKit's soft-clamp shoulder. */
private const val SoftClampSlope = 0.55f

/**
 * Per-frame coefficient equivalent to [alphaPerFrame] at 60 Hz, rescaled for the real frame time.
 */
private fun loupeLowPassAlpha(alphaPerFrame: Float, elapsedSeconds: Float): Float {
    val frame = elapsedSeconds.coerceIn(0f, MaxFrameSeconds) / ReferenceFrameSeconds
    return 1f - (1f - alphaPerFrame).pow(frame)
}

private fun loupeLerp(amount: Float, from: Float, to: Float): Float =
    (1f - amount) * from + amount * to

/**
 * UIKit's soft clamp around an axis range: exact inside the range, then a tanh shoulder.
 */
private fun loupeSoftClamp(value: Float, lower: Float, upper: Float): Float {
    val margin = (upper - lower) / 3f
    if (margin <= 0f) return value.coerceIn(lower, upper)
    return when {
        value > upper -> upper + margin * tanh((value - upper) / margin * SoftClampSlope)
        value < lower -> {
            val floor = lower - margin
            floor + margin * (tanh((value - floor) / margin * SoftClampSlope - SoftClampSlope) + 1f)
        }
        else -> value
    }
}

private fun flexLowerBound(dimension: Float, motion: GlasmioLoupeFlexMotion): Float =
    max(motion.minScale, (dimension - motion.scalePoints) / dimension)

private fun flexUpperBound(dimension: Float, motion: GlasmioLoupeFlexMotion): Float =
    min(motion.maxScale, (dimension + motion.scalePoints) / dimension)

/**
 * The loupe deformation. Acceleration and velocity are in dp per second and dp per second squared.
 */
private fun loupeFlex(
    acceleration: Offset,
    velocity: Offset,
    width: Float,
    height: Float,
    motion: GlasmioLoupeFlexMotion,
    bodyScale: Offset = Offset(1f, 1f),
): GlasmioLoupeFlex {
    if (!motion.enabled || acceleration == Offset.Zero) return GlasmioLoupeFlex()
    val liveWidth = (width * bodyScale.x).coerceAtLeast(1f)
    val liveHeight = (height * bodyScale.y).coerceAtLeast(1f)
    val nx = acceleration.x / motion.normalization
    val ny = acceleration.y / motion.normalization
    var scaleX = 1f
    var scaleY = 1f
    var driftX = 0f
    var driftY = 0f
    if (nx != 0f) {
        val widthLower = flexLowerBound(liveWidth, motion)
        val widthUpper = flexUpperBound(liveWidth, motion)
        val stretch = loupeSoftClamp(loupeLerp(nx, 1f, widthUpper), widthLower, widthUpper)
        scaleX += stretch - 1f
        val heightLower = flexLowerBound(liveHeight, motion)
        val heightUpper = flexUpperBound(liveHeight, motion)
        val squeeze = loupeSoftClamp(loupeLerp(nx, 1f, heightLower), heightLower, heightUpper)
        scaleY += squeeze - 1f
        driftX = (1f - stretch) * 0.5f * liveWidth * sign(velocity.x)
    }
    if (ny != 0f) {
        val heightLower = flexLowerBound(liveHeight, motion)
        val heightUpper = flexUpperBound(liveHeight, motion)
        val stretch = loupeSoftClamp(loupeLerp(ny, 1f, heightUpper), heightLower, heightUpper)
        scaleY += stretch - 1f
        driftY = (1f - stretch) * 0.5f * liveHeight * sign(velocity.y)
    }
    return GlasmioLoupeFlex(scale = Offset(scaleX, scaleY), drift = Offset(driftX, driftY))
}

/** Advances the tab capsule, lens lift and flex on the same clock with independent springs. */
internal class GsNavigationTabMotion(
    private val animationScope: CoroutineScope,
    private val isTopBar: Boolean,
    private val density: Float,
    initialCenterPx: Float,
    initialWidthPx: Float,
    private val heightPx: Float,
    private var dragCoordinateSpace: () -> LayoutCoordinates?,
    private val onDragStarted: GsNavigationTabMotion.(position: Offset) -> Unit,
    private val onDragStopped: GsNavigationTabMotion.(position: Offset, isTap: Boolean) -> Unit,
    private val onDragCancelled: GsNavigationTabMotion.() -> Unit,
    private val onDrag: GsNavigationTabMotion.(position: Offset, amount: Offset) -> Unit,
) {
    private val center = LiquidMenuSpring(.05f * density, .5f * density).apply { reset(initialCenterPx) }
    private val width = LiquidMenuSpring(.05f * density, .5f * density).apply { reset(initialWidthPx) }
    private val lift = LiquidMenuSpring(.001f, .015f)
    private val horizontalFlex = LiquidMenuSpring(.001f, .015f).apply { reset(1f) }
    private val verticalFlex = LiquidMenuSpring(.001f, .015f).apply { reset(1f) }
    private val flexDrift = LiquidMenuSpring(.05f * density, .5f * density)
    private var targetCenter = initialCenterPx
    private var targetWidth = initialWidthPx
    private var tracking = false
    private var liftRequested = false
    private var releasePending = false
    private var liftedFor = 0f
    private var renderJob: Job? = null

    private var filteredPosition = initialCenterPx / density
    private var filteredVelocity = 0f
    private var filteredAcceleration = 0f
    private var movementPending = false
    private var flexSizeFraction = -1f
    private var flexSpec = GlasmioLoupeFlexMotion()
    private var trackingFlexSpring = LiquidMenuSpringSpec(.90f, .50f)
    private var restingFlexSpring = LiquidMenuSpringSpec(1f, .50f)

    var centerPx by mutableFloatStateOf(initialCenterPx)
        private set
    var widthPx by mutableFloatStateOf(initialWidthPx)
        private set
    private val liftProgress = mutableFloatStateOf(0f)
    val pressProgressState: State<Float> get() = liftProgress
    val pressProgress: Float get() = liftProgress.floatValue
    private var flexScale by mutableStateOf(Offset(1f, 1f))
    val scaleX: Float get() = flexScale.x
    val scaleY: Float get() = flexScale.y
    var flexOffsetPx by mutableFloatStateOf(0f)
        private set
    var isDragging = false
        private set
    val isMoving: Boolean get() = !center.isSettled || !width.isSettled

    /**
     * The capsule that is on screen hands its own coordinates over.
     *
     * A phone draws the capsule inside the page, so the page is taken away
     * and built again when the destination changes.  The bubble belongs to
     * the capsule and not to the page, and the coordinates it measures itself
     * against have to follow the capsule that is really there.
     */
    fun attachCoordinateSpace(space: () -> LayoutCoordinates?) {
        dragCoordinateSpace = space
    }

    private var inputCoordinates: LayoutCoordinates? = null
    fun gestureModifier(highlight: InteractiveHighlight): Modifier = Modifier
        .onGloballyPositioned { inputCoordinates = it }
        .pointerInput(this, highlight) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val downPosition = inTabCoordinates(down.position)
                isDragging = true
                try {
                    highlight.startPress(down.position)
                    press()
                    onDragStarted(downPosition)
                    awaitHorizontalControlGesture(
                        down = down,
                        allowPointerHandoff = false,
                        onTap = { up ->
                            finishDrag(up.position, up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis)
                        },
                        onDrag = { _, position, _ ->
                            if (isDragging) {
                                val current = inTabCoordinates(position)
                                onDrag(current, current - downPosition)
                            }
                        },
                        onDragEnd = { _, position -> finishDrag(position, isTap = false) },
                    )
                } finally {
                    highlight.endPress()
                    cancelDrag()
                }
            }
        }

    private fun inTabCoordinates(position: Offset): Offset {
        val source = inputCoordinates
        val destination = dragCoordinateSpace()
        return if (source?.isAttached == true && destination?.isAttached == true) {
            destination.localPositionOf(source, position)
        } else position
    }

    private fun finishDrag(position: Offset, isTap: Boolean) {
        if (!isDragging) return
        isDragging = false
        onDragStopped(inTabCoordinates(position), isTap)
        release()
    }

    private fun cancelDrag() {
        if (!isDragging) return
        isDragging = false
        onDragCancelled()
        release()
    }

    fun moveTo(centerPx: Float, widthPx: Float, tracking: Boolean = false) {
        if (targetCenter == centerPx && targetWidth == widthPx && this.tracking == tracking) return
        targetCenter = centerPx
        targetWidth = widthPx
        this.tracking = tracking
        // Retarget the same oscillators so the release and reversals inherit their momentum.
        center.target(centerPx, when {
            tracking -> TrackingCenter
            isTopBar -> TopRestingCenter
            else -> BottomRestingCenter
        })
        width.target(widthPx, when {
            !tracking -> RestingWidth
            isTopBar -> TopTrackingWidth
            else -> BottomTrackingWidth
        })
        requestFrames()
    }

    fun snapTo(centerPx: Float, widthPx: Float) {
        targetCenter = centerPx
        targetWidth = widthPx
        tracking = false
        center.reset(centerPx)
        width.reset(widthPx)
        resetFlex()
        publish()
    }

    fun press() {
        releasePending = false
        if (!liftRequested) liftedFor = 0f
        liftRequested = true
        lift.target(1f, LensLift)
        requestFrames()
    }

    fun release() {
        if (!liftRequested) return
        releasePending = true
        requestFrames()
    }

    fun cancelPress() {
        isDragging = false
        liftRequested = false
        releasePending = false
        liftedFor = 0f
        lift.reset(0f)
        resetFlex()
        publish()
    }

    private val needsFrame: Boolean
        get() = isMoving || !lift.isSettled || releasePending ||
            (liftRequested && liftedFor < MinimumLiftSeconds) ||
            movementPending || !horizontalFlex.isSettled || !verticalFlex.isSettled || !flexDrift.isSettled

    private fun requestFrames() {
        if (renderJob?.isActive == true || !needsFrame) return
        renderJob = animationScope.launch {
            var previousFrame = 0L
            val motion = coroutineContext[MotionDurationScale]
            while (needsFrame) withFrameNanos { now ->
                val scale = motion?.scaleFactor ?: 1f
                if (scale <= 0f) {
                    center.finish()
                    width.finish()
                    if (releasePending) liftRequested = false
                    releasePending = false
                    liftedFor = MinimumLiftSeconds
                    lift.reset(if (liftRequested) 1f else 0f)
                    resetFlex()
                    publish()
                } else if (previousFrame != 0L) {
                    advance((now - previousFrame) / 1_000_000_000f / scale)
                }
                previousFrame = now
            }
        }
    }

    internal fun advance(seconds: Float) {
        if (seconds <= 0f) return
        val dt = seconds.coerceAtMost(.1f)
        val positionWasMoving = !center.isSettled
        center.advance(dt)
        width.advance(dt)
        lift.advance(dt)
        if (liftRequested) liftedFor = (liftedFor + dt).coerceAtMost(MinimumLiftSeconds)
        if (releasePending && liftedFor >= MinimumLiftSeconds &&
            abs(center.value - targetCenter) <= 8f * density
        ) {
            releasePending = false
            liftRequested = false
            lift.target(0f, LensLift)
        }
        if (positionWasMoving || movementPending) updateFlex(dt)
        horizontalFlex.advance(dt)
        verticalFlex.advance(dt)
        flexDrift.advance(dt)
        publish()
    }

    private fun updateFlex(dt: Float) {
        val position = center.value / density
        val alpha = loupeLowPassAlpha(.3f, dt)
        val nextPosition = lerp(filteredPosition, position, alpha)
        val nextVelocity = lerp(filteredVelocity, (nextPosition - filteredPosition) / dt, alpha)
        val acceleration = (abs(nextVelocity) - abs(filteredVelocity)) / dt
        filteredAcceleration = lerp(filteredAcceleration, acceleration, alpha)
        filteredPosition = nextPosition
        filteredVelocity = nextVelocity
        movementPending = !center.isSettled || abs(filteredPosition - position) > .01f ||
            abs(filteredVelocity) > .1f || abs(filteredAcceleration) > 2f
        val liveWidth = (width.value / density + 16f * lift.value).coerceAtLeast(1f)
        val liveHeight = heightPx / density + 16f * lift.value
        val sizeFraction = ((minOf(liveWidth, liveHeight) - 37f) / 33f).coerceIn(0f, 1f)
        if (sizeFraction != flexSizeFraction) {
            flexSizeFraction = sizeFraction
            flexSpec = GlasmioLoupeFlexMotion(
                minScale = lerp(.90f, .75f, sizeFraction),
                maxScale = lerp(1.10f, 1.15f, sizeFraction),
                scalePoints = lerp(10f, 100f, sizeFraction),
                normalization = lerp(2000f, 2500f, sizeFraction),
            )
            val response = lerp(.444f, .50f, sizeFraction)
            trackingFlexSpring = LiquidMenuSpringSpec(lerp(.56f, .90f, sizeFraction), response)
            restingFlexSpring = LiquidMenuSpringSpec(lerp(.56f, 1f, sizeFraction), response)
        }
        val spring = if (tracking) trackingFlexSpring else restingFlexSpring
        val flex = if (movementPending) loupeFlex(
            Offset(filteredAcceleration, 0f), Offset(filteredVelocity, 0f),
            liveWidth, liveHeight, flexSpec,
        ) else GlasmioLoupeFlex()
        horizontalFlex.target(flex.scale.x, spring)
        verticalFlex.target(flex.scale.y, spring)
        flexDrift.target(flex.drift.x * density, spring)
    }

    private fun resetFlex() {
        filteredPosition = center.value / density
        filteredVelocity = 0f
        filteredAcceleration = 0f
        movementPending = false
        horizontalFlex.reset(1f)
        verticalFlex.reset(1f)
        flexDrift.reset(0f)
    }

    private fun publish() {
        centerPx = center.value
        widthPx = width.value
        liftProgress.floatValue = lift.value
        flexScale = Offset(horizontalFlex.value, verticalFlex.value)
        flexOffsetPx = flexDrift.value
    }

    private companion object {
        const val MinimumLiftSeconds = .22f
        val TrackingCenter = LiquidMenuSpringSpec(.85f, .20f)
        val TopRestingCenter = LiquidMenuSpringSpec(.90f, .40f)
        val BottomRestingCenter = LiquidMenuSpringSpec(.85f, .40f)
        val TopTrackingWidth = LiquidMenuSpringSpec(.90f, .30f)
        val BottomTrackingWidth = LiquidMenuSpringSpec(.85f, .30f)
        val RestingWidth = LiquidMenuSpringSpec(.85f, .60f)
        val LensLift = LiquidMenuSpringSpec(1f, .25f)
    }
}
