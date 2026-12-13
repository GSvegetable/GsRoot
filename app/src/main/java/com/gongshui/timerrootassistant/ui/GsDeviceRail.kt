package com.gongshui.timerrootassistant.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
)

/** Pixel metrics of a rail, derived once per panel size. */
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

/** A fling to run outside the restricted pointer scope. */
private data class FlingRequest(val side: Int, val velocity: Float, val stamp: Long)

/** A search jump to run outside the restricted pointer scope. */
private data class GlideRequest(val side: Int, val target: Float, val stamp: Long)

/** The reference's arc: cards ride a circle whose radius comes from the curve. */
private const val Curve = 0.20f

/**
 * The device space, opened from the device row.
 *
 * It is the two-rail space of 3_sy used for picking: two overlapping columns
 * of cards, each scrolled on its own, cards stacked 72dp apart on a 112dp card
 * so every card shows its lower band, and the whole rail bending on an arc
 * around the focus line at 42% of the height.
 */
@Composable
internal fun DeviceRailPanel(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { shown = true }

    val dismiss: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                shown = false
                delay(190)
                actions.closeSheet()
            }
        }
    }
    val choose: (String?) -> Unit = { id ->
        if (!closing) {
            closing = true
            scope.launch {
                shown = false
                delay(150)
                actions.selectDevice(id)
            }
        }
    }
    BackHandler { dismiss() }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(190)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(interactionSource = null, indication = null) { dismiss() },
            )
        }

        AnimatedVisibility(
            visible = shown,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(),
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(340, easing = FastOutSlowInEasing),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(220, easing = FastOutSlowInEasing),
            ),
        ) {
            DeviceRailSurface(
                state = state,
                onDismiss = dismiss,
                onChoose = choose,
            )
        }
    }
}

@Composable
private fun DeviceRailSurface(
    state: GsRootUiState,
    onDismiss: () -> Unit,
    onChoose: (String?) -> Unit,
) {
    val colors = GlasmioTheme.colors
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
            .mapIndexed { row, pair -> RailCard(pair.first, pair.second, 0, row) }
    }
    val rightCards = remember(cards) {
        cards.filterIndexed { index, _ -> index % 2 == 1 }
            .mapIndexed { row, pair -> RailCard(pair.first, pair.second, 1, row) }
    }

    var leftOffset by remember { mutableFloatStateOf(0f) }
    var rightOffset by remember { mutableFloatStateOf(0f) }
    var started by remember { mutableStateOf(false) }
    var flingRequest by remember { mutableStateOf<FlingRequest?>(null) }
    var glideRequest by remember { mutableStateOf<GlideRequest?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current

    Box(
        Modifier
            .widthIn(max = 430.dp)
            .fillMaxWidth(0.96f)
            .fillMaxHeight()
            .background(colors.groupedBackground),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(colors.separator.copy(alpha = 0.55f)),
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            RailHeader(count = cards.size, onDismiss = onDismiss)
            Spacer(Modifier.height(10.dp))
            AutoPill(
                selected = state.deviceAuto,
                onClick = { onChoose(null) },
            )
            Spacer(Modifier.height(6.dp))

            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val areaW = with(density) { maxWidth.toPx() }
                val areaH = with(density) { maxHeight.toPx() }
                val cardW = with(density) { 176.dp.toPx() }
                val cardH = with(density) { 112.dp.toPx() }
                val step = with(density) { 72.dp.toPx() }
                val gap = with(density) { (-24).dp.toPx() }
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
                        started = true
                    }
                }

                LaunchedEffect(flingRequest) {
                    val request = flingRequest ?: return@LaunchedEffect
                    var velocity = request.velocity
                    var last = 0L
                    while (abs(velocity) > 24f) {
                        withFrameNanos { now ->
                            if (last != 0L) {
                                val dt = ((now - last) / 1_000_000_000.0)
                                    .toFloat()
                                    .coerceIn(0f, 0.05f)
                                if (request.side == 0) {
                                    leftOffset += velocity * dt
                                } else {
                                    rightOffset += velocity * dt
                                }
                                velocity *= exp(-3.4f * dt)
                            }
                            last = now
                        }
                    }
                    flingRequest = null
                }

                LaunchedEffect(glideRequest) {
                    val request = glideRequest ?: return@LaunchedEffect
                    val start = if (request.side == 0) leftOffset else rightOffset
                    var begin = 0L
                    var done = false
                    while (!done) {
                        withFrameNanos { now ->
                            if (begin == 0L) begin = now
                            val progress = ((now - begin) / 1_000_000_000.0).toFloat() / 0.72f
                            val t = progress.coerceIn(0f, 1f)
                            val ease = 1f - (1f - t) * (1f - t) * (1f - t)
                            val value = start + (request.target - start) * ease
                            if (request.side == 0) leftOffset = value else rightOffset = value
                            if (progress >= 1f) done = true
                        }
                    }
                    glideRequest = null
                }

                fun hitTest(x: Float, y: Float): RailCard? {
                    val right = findCard(
                        rightCards, rightOffset, metrics, metrics.rightX, 0.96f, x, y,
                    )
                    if (right != null) return right
                    return findCard(
                        leftCards, leftOffset, metrics, metrics.leftX, 1.06f, x, y,
                    )
                }

                fun jumpTo(raw: String) {
                    val needle = raw.trim()
                    if (needle.isEmpty()) return
                    val hit = cards.firstOrNull { pair ->
                        pair.first.name.contains(needle, ignoreCase = true) ||
                            pair.second.contains(needle, ignoreCase = true) ||
                            GsDeviceChoices.kernelShort(pair.first).contains(needle, ignoreCase = true)
                    } ?: return
                    val index = cards.indexOf(hit)
                    val onLeft = index % 2 == 0
                    val row = index / 2
                    val height = if (onLeft) leftHeight else rightHeight
                    val current = if (onLeft) leftOffset else rightOffset
                    val desired = row * step + cardH / 2f - metrics.focusY
                    val target = desired + ((current - desired) / height).roundToInt() * height
                    glideRequest = GlideRequest(
                        side = if (onLeft) 0 else 1,
                        target = target,
                        stamp = System.nanoTime(),
                    )
                }

                Box(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(metrics, leftCards, rightCards, splitX) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                flingRequest = null
                                glideRequest = null
                                val side = if (down.position.x < splitX) 0 else 1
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
                                            leftOffset -= dy
                                        } else {
                                            rightOffset -= dy
                                        }
                                        change.consume()
                                    }
                                }
                                if (dragging) {
                                    flingRequest = FlingRequest(
                                        side = side,
                                        velocity = -tracker.calculateVelocity().y,
                                        stamp = System.nanoTime(),
                                    )
                                } else {
                                    hitTest(down.position.x, down.position.y)?.let { card ->
                                        onChoose(card.choice.id)
                                    }
                                }
                            }
                        },
                ) {
                    RailLayer(
                        cards = leftCards,
                        offset = { leftOffset },
                        metrics = metrics,
                        railX = metrics.leftX,
                        railScale = 1.06f,
                        selectedId = state.selectedDeviceId,
                    )
                    RailLayer(
                        cards = rightCards,
                        offset = { rightOffset },
                        metrics = metrics,
                        railX = metrics.rightX,
                        railScale = 0.96f,
                        selectedId = state.selectedDeviceId,
                    )
                }

                SearchDock(
                    query = query,
                    onQuery = { query = it },
                    onSubmit = {
                        keyboard?.hide()
                        jumpTo(query)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun RailLayer(
    cards: List<RailCard>,
    offset: () -> Float,
    metrics: RailMetrics,
    railX: Float,
    railScale: Float,
    selectedId: String?,
) {
    val density = LocalDensity.current
    val cardWidth = with(density) { metrics.cardW.toDp() }
    val cardHeight = with(density) { metrics.cardH.toDp() }
    val height = max(1f, cards.size * metrics.step)

    Box(Modifier.fillMaxSize()) {
        cards.forEach { card ->
            Box(
                Modifier
                    .size(cardWidth, cardHeight)
                    .zIndex((cards.size - card.row).toFloat())
                    .graphicsLayer {
                        val current = offset()
                        val wrapped = ((current % height) + height) % height
                        val baseY = card.row * metrics.step - wrapped
                        val copy = ((metrics.focusY - (baseY + metrics.cardH / 2f)) / height)
                            .roundToInt()
                        val base = baseY + copy * height
                        val center = base + metrics.cardH / 2f
                        val s = center - metrics.focusY
                        val norm = (abs(s) / metrics.maxDist).coerceIn(0f, 1f)
                        val smooth = cos(norm * PI.toFloat() / 2f)
                        val theta = s / metrics.radius
                        val thetaC = theta.coerceIn(-PI.toFloat(), PI.toFloat())
                        val dx = -metrics.radius * (1f - cos(thetaC))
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
            .shadow(6.dp, CardRadius)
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
            text = card.brand.uppercase(),
            style = TextStyle(
                fontSize = 8.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = ink.copy(alpha = 0.42f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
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
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = GsDeviceChoices.kernelShort(card.choice),
                style = TextStyle(
                    fontSize = 9.5.sp,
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
        val dx = -metrics.radius * (1f - cos(thetaC))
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
private fun RailHeader(count: Int, onDismiss: () -> Unit) {
    val colors = GlasmioTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 14.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "选择设备",
                    style = IosTypography.title2,
                    color = colors.content,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = count.toString() + " 款",
                    style = IosTypography.caption1,
                    color = colors.tertiaryContent,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "两条轨道，各自上下滑动",
                style = IosTypography.caption1,
                color = colors.secondaryContent,
            )
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.container)
                .clickable(interactionSource = null, indication = null) { onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = GsIcons.Close,
                contentDescription = "关闭",
                tint = colors.secondaryContent,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun AutoPill(selected: Boolean, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    val shape = ContinuousRoundedRectangle(13.dp)
    Row(
        Modifier
            .padding(horizontal = 20.dp)
            .height(36.dp)
            .clip(shape)
            .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.container)
            .then(if (selected) Modifier.border(1.dp, colors.accent, shape) else Modifier)
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = GsIcons.Device,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.secondaryContent,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "自动匹配",
            style = IosTypography.subheadline,
            color = colors.content,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (selected) "当前" else "按本机内核",
            style = IosTypography.caption1,
            color = if (selected) colors.accent else colors.tertiaryContent,
        )
    }
}

@Composable
private fun SearchDock(
    query: String,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    Row(
        modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(ContinuousRoundedRectangle(14.dp))
            .background(colors.container)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = GsIcons.Search,
            contentDescription = null,
            tint = colors.tertiaryContent,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = "搜索机型，回车定位",
                    style = IosTypography.body,
                    color = colors.tertiaryContent,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = IosTypography.body.copy(color = colors.content),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.groupedBackground)
                    .clickable(interactionSource = null, indication = null) {
                        onQuery("")
                        keyboard?.show()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GsIcons.Close,
                    contentDescription = "清空",
                    tint = colors.secondaryContent,
                    modifier = Modifier.size(10.dp),
                )
            }
        }
    }
}
