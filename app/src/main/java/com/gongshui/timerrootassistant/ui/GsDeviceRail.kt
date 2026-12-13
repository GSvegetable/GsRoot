package com.gongshui.timerrootassistant.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.gongshui.timerrootassistant.root.GsDeviceChoices
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** One card on a rail: the device and the family it is filed under. */
private data class RailCard(
    val choice: GsDeviceChoices.Choice,
    val brand: String,
    val rail: Int,
    val row: Int,
    val code: String,
)

/** Pixel metrics of the rail plane, derived once per window size. */
private data class RailMetrics(
    val cardW: Float,
    val cardH: Float,
    val step: Float,
    val radius: Float,
    val focusY: Float,
    val maxDist: Float,
    val leftX: Float,
    val rightX: Float,
)

private val CardRadius = ContinuousRoundedRectangle(14.dp)
private val Paper = Color(0xFFF3F0EC)
private val PaperEdge = Color(0xFFE4DED3)
private val PaperInk = Color(0xFF191B1D)
private val Slate = Color(0xFF232E36)
private val SlateEdge = Color(0xFF161C21)
private val SlateInk = Color(0xFFE9EEF2)
private val Steel = Color(0xFF6E93BC)

/** The reference's arc: cards ride a circle whose radius comes from the curve. */
private const val Curve = 0.18f

/**
 * The device space.
 *
 * Two overlapping rails of cards, each one sent by its own drag, no panel and
 * no chrome around them: the cards are the only surface.  Cards stack 72dp
 * apart on a 112dp card, so a card's upper band is always covered by the card
 * below it; everything worth reading lives in the top 60dp, and the number in
 * the lower band is only seen when a card is at the focus line.
 */
@Composable
internal fun DeviceRailPanel(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val scope = rememberCoroutineScope()
    val entrance = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Keep the deliberate pause after tapping “选择设备”, then let both
        // rails enter together instead of appearing while the page is settling.
        delay(950)
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 300f),
        )
    }

    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                entrance.animateTo(0f, tween(190))
                actions.closeSheet()
            }
        }
    }
    val choose: (String?) -> Unit = { id ->
        if (!closing) {
            closing = true
            scope.launch {
                entrance.animateTo(0f, tween(160))
                actions.selectDevice(id)
            }
        }
    }
    BackHandler { close() }

    Box(Modifier.fillMaxSize()) {
        // Keep the full-screen outside-tap target, but do not draw a scrim:
        // opening the picker must not darken the page underneath.
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null) { close() },
        )

        RailSpace(
            state = state,
            entrance = entrance,
            onChoose = choose,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .widthIn(max = 430.dp)
                .fillMaxWidth(0.96f)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = (1f - entrance.value) * size.width * 1.08f
                },
        )

        AutoPill(
            selected = state.deviceAuto,
            onClick = { choose(null) },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 20.dp, bottom = 24.dp),
        )
    }
}

@Composable
private fun RailSpace(
    state: GsRootUiState,
    entrance: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    onChoose: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val cards = remember {
        GsDeviceChoices.groups.flatMap { group ->
            val brand = when {
                group.title.startsWith("内核链 · ") -> group.title.removePrefix("内核链 · ")
                group.title.contains("Vivo") -> "vivo"
                else -> group.title
            }
            group.choices.map { it to brand }
        }
    }
    val leftCards = remember(cards) {
        cards.filterIndexed { index, _ -> index % 2 == 0 }
            .mapIndexed { row, pair -> RailCard(pair.first, pair.second, 0, row, (row * 2 + 1).toString().padStart(2, '0')) }
    }
    val rightCards = remember(cards) {
        cards.filterIndexed { index, _ -> index % 2 == 1 }
            .mapIndexed { row, pair -> RailCard(pair.first, pair.second, 1, row, (row * 2 + 2).toString().padStart(2, '0')) }
    }

    var leftOffset by remember { mutableFloatStateOf(0f) }
    var rightOffset by remember { mutableFloatStateOf(0f) }
    var leftTarget by remember { mutableFloatStateOf(0f) }
    var rightTarget by remember { mutableFloatStateOf(0f) }
    var leftVelocity by remember { mutableFloatStateOf(0f) }
    var rightVelocity by remember { mutableFloatStateOf(0f) }
    var leftSpeed by remember { mutableFloatStateOf(0f) }
    var rightSpeed by remember { mutableFloatStateOf(0f) }
    var leftPointer by remember { mutableFloatStateOf(Float.NaN) }
    var rightPointer by remember { mutableFloatStateOf(Float.NaN) }
    var dragSide by remember { mutableStateOf(-1) }
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000.0)
                        .toFloat()
                        .coerceIn(0.001f, 0.05f)
                    val follow = 1f - exp(-16f * dt)
                    if (dragSide == 0) {
                        val previous = leftOffset
                        leftOffset += (leftTarget - leftOffset) * follow
                        leftSpeed = ((leftOffset - previous) / dt).coerceIn(-3600f, 3600f)
                    } else if (abs(leftVelocity) > 0.5f) {
                        leftOffset += leftVelocity * dt
                        leftVelocity *= exp(-1.1f * dt)
                        leftSpeed = leftVelocity
                    } else {
                        leftVelocity = 0f
                        leftSpeed = 0f
                    }
                    if (dragSide == 1) {
                        val previous = rightOffset
                        rightOffset += (rightTarget - rightOffset) * follow
                        rightSpeed = ((rightOffset - previous) / dt).coerceIn(-3600f, 3600f)
                    } else if (abs(rightVelocity) > 0.5f) {
                        rightOffset += rightVelocity * dt
                        rightVelocity *= exp(-1.1f * dt)
                        rightSpeed = rightVelocity
                    } else {
                        rightVelocity = 0f
                        rightSpeed = 0f
                    }
                }
                last = now
            }
        }
    }

    BoxWithConstraints(modifier) {
        val areaW = with(density) { maxWidth.toPx() }
        val areaH = with(density) { maxHeight.toPx() }
        val cardW = with(density) { 176.dp.toPx() }
        val cardH = with(density) { 112.dp.toPx() }
        val step = with(density) { 72.dp.toPx() }
        val gap = with(density) { (-24).dp.toPx() }
        val dropUnit = with(density) { 160.dp.toPx() }
        val leftHeight = max(1f, leftCards.size * step)
        val rightHeight = max(1f, rightCards.size * step)
        val focusY = areaH * 0.42f
        val metrics = RailMetrics(
            cardW = cardW,
            cardH = cardH,
            step = step,
            radius = max(with(density) { 140.dp.toPx() } / Curve, 1f),
            focusY = focusY,
            maxDist = max(areaH / 2f, 1f),
            leftX = (areaW - (cardW * 2f + gap)) / 2f,
            rightX = (areaW - (cardW * 2f + gap)) / 2f + cardW + gap,
        )
        val splitX = (metrics.leftX + metrics.rightX) / 2f + cardW / 2f

        LaunchedEffect(metrics.focusY, leftHeight, rightHeight) {
            if (!started) {
                val start = cardH / 2f - metrics.focusY
                leftOffset = start
                rightOffset = start
                leftTarget = start
                rightTarget = start
                started = true
            }
        }

        fun hitTest(x: Float, y: Float): RailCard? {
            val right = findCard(rightCards, rightOffset, metrics, metrics.rightX, 0.96f, x, y)
            if (right != null) return right
            return findCard(leftCards, leftOffset, metrics, metrics.leftX, 1.06f, x, y)
        }

        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(metrics, leftCards, rightCards, splitX) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val side = if (down.position.x < splitX) 0 else 1
                        dragSide = side
                        leftPointer = Float.NaN
                        rightPointer = Float.NaN
                        if (side == 0) {
                            leftVelocity = 0f
                            leftTarget = leftOffset
                            leftPointer = down.position.y
                        } else {
                            rightVelocity = 0f
                            rightTarget = rightOffset
                            rightPointer = down.position.y
                        }
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var dragging = false
                        var lastY = down.position.y
                        var total = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            val dy = change.position.y - lastY
                            lastY = change.position.y
                            total += dy
                            tracker.addPosition(change.uptimeMillis, change.position)
                            if (!dragging && abs(total) > viewConfiguration.touchSlop) {
                                dragging = true
                            }
                            if (dragging) {
                                if (side == 0) {
                                    leftTarget -= dy
                                    leftPointer = change.position.y
                                } else {
                                    rightTarget -= dy
                                    rightPointer = change.position.y
                                }
                                change.consume()
                            }
                        }
                        val velocity = tracker.calculateVelocity().y
                        if (dragging) {
                            if (side == 0) {
                                leftVelocity = -velocity
                            } else {
                                rightVelocity = -velocity
                            }
                        } else {
                            hitTest(down.position.x, down.position.y)?.let { card ->
                                onChoose(card.choice.id)
                            }
                        }
                        dragSide = -1
                        leftPointer = Float.NaN
                        rightPointer = Float.NaN
                    }
                },
        ) {
            RailLayer(
                cards = leftCards,
                offset = { leftOffset },
                speed = { leftSpeed },
                pointer = { leftPointer },
                entrance = { entrance.value },
                dropUnit = dropUnit,
                metrics = metrics,
                railX = metrics.leftX,
                railScale = 1.06f,
                selectedId = state.selectedDeviceId,
            )
            RailLayer(
                cards = rightCards,
                offset = { rightOffset },
                speed = { rightSpeed },
                pointer = { rightPointer },
                entrance = { entrance.value },
                dropUnit = dropUnit,
                metrics = metrics,
                railX = metrics.rightX,
                railScale = 0.96f,
                selectedId = state.selectedDeviceId,
            )
        }
    }
}

@Composable
private fun RailLayer(
    cards: List<RailCard>,
    offset: () -> Float,
    speed: () -> Float,
    pointer: () -> Float,
    entrance: () -> Float,
    dropUnit: Float,
    metrics: RailMetrics,
    railX: Float,
    railScale: Float,
    selectedId: String?,
) {
    val density = LocalDensity.current
    val cardWidth = with(density) { metrics.cardW.toDp() }
    val cardHeight = with(density) { metrics.cardH.toDp() }
    val height = max(1f, cards.size * metrics.step)
    val stretchUnit = with(density) { 70.dp.toPx() }

    Box(Modifier.fillMaxSize()) {
        cards.forEach { card ->
            Box(
                Modifier
                    .size(cardWidth, cardHeight)
                    .zIndex((card.row + 1).toFloat())
                    .graphicsLayer {
                        val current = offset()
                        val wrapped = ((current % height) + height) % height
                        val baseY = card.row * metrics.step - wrapped
                        val copy = ((metrics.focusY - (baseY + metrics.cardH / 2f)) / height)
                            .roundToInt()
                        val drop = (1f - entrance()) * -dropUnit
                        val base = baseY + copy * height + drop
                        val center = base + metrics.cardH / 2f
                        val anchor = pointer()
                        val anchorY = if (anchor.isNaN()) center else anchor
                        val stretchD = ((center - anchorY) / metrics.maxDist).coerceIn(-1f, 1f)
                        val stretch = (speed() / 3300f).coerceIn(-1.2f, 1.2f) *
                            stretchUnit * stretchD * abs(stretchD)
                        val s = center + stretch - metrics.focusY
                        val norm = (abs(s) / metrics.maxDist).coerceIn(0f, 1f)
                        val smooth = cos(norm * PI.toFloat() / 2f)
                        val theta = s / metrics.radius
                        val thetaC = theta.coerceIn(-PI.toFloat(), PI.toFloat())
                        val dx = metrics.radius * (1f - cos(thetaC))
                        val y = metrics.focusY + metrics.radius * sin(thetaC) - metrics.cardH / 2f
                        val out = max(0f, abs(theta) - PI.toFloat())
                        val fade = if (out < 0.001f) 1f else (1f - out * 2f).coerceIn(0f, 1f)
                        val scale = (0.88f + 0.16f * smooth) * railScale
                        translationX = railX + dx
                        translationY = y
                        scaleX = scale
                        scaleY = scale
                        alpha = fade
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    },
            ) {
                RailCardFace(
                    card = card,
                    tinted = card.rail == 0,
                    selected = card.choice.id == selectedId,
                )
            }
        }
    }
}

@Composable
private fun RailCardFace(
    card: RailCard,
    tinted: Boolean,
    selected: Boolean,
) {
    val background = if (tinted) Slate else Paper
    val edge = if (tinted) SlateEdge else PaperEdge
    val ink = if (tinted) SlateInk else PaperInk
    Column(
        Modifier
            .fillMaxSize()
            .clip(CardRadius)
            .background(background)
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, Steel, CardRadius)
                } else {
                    Modifier.border(1.dp, edge, CardRadius)
                },
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Text(
            text = card.choice.name,
            style = TextStyle(
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = GsDeviceChoices.kernelShort(card.choice),
                style = TextStyle(
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                ),
                color = ink.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Box(
                    Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(Steel),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = GsIcons.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = card.code,
            style = TextStyle(
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            ),
            color = ink.copy(alpha = 0.07f),
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun findCard(
    cards: List<RailCard>,
    offset: Float,
    metrics: RailMetrics,
    railX: Float,
    railScale: Float,
    x: Float,
    y: Float,
): RailCard? {
    val height = max(1f, cards.size * metrics.step)
    val wrapped = ((offset % height) + height) % height
    for (card in cards) {
        val baseY = card.row * metrics.step - wrapped
        val copy = ((metrics.focusY - (baseY + metrics.cardH / 2f)) / height).roundToInt()
        val base = baseY + copy * height
        val center = base + metrics.cardH / 2f
        val s = center - metrics.focusY
        val norm = (abs(s) / metrics.maxDist).coerceIn(0f, 1f)
        val smooth = cos(norm * PI.toFloat() / 2f)
        val theta = s / metrics.radius
        val thetaC = theta.coerceIn(-PI.toFloat(), PI.toFloat())
        val dx = metrics.radius * (1f - cos(thetaC))
        val top = metrics.focusY + metrics.radius * sin(thetaC) - metrics.cardH / 2f
        val scale = (0.88f + 0.16f * smooth) * railScale
        val w = metrics.cardW * scale
        val h = metrics.cardH * scale
        val left = railX + dx + (metrics.cardW - w) / 2f
        val rectTop = top + (metrics.cardH - h) / 2f
        if (x >= left && x <= left + w && y >= rectTop && y <= rectTop + h) return card
    }
    return null
}

@Composable
private fun AutoPill(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val shape = ContinuousRoundedRectangle(13.dp)
    Row(
        modifier
            .height(34.dp)
            .clip(shape)
            .background(colors.container)
            .then(if (selected) Modifier.border(1.dp, colors.accent, shape) else Modifier)
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = GsIcons.Device,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.secondaryContent,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = "自动匹配",
            style = IosTypography.caption1,
            color = if (selected) colors.accent else colors.secondaryContent,
        )
    }
}
