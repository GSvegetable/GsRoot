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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsDeviceChoices
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One card in the rail: the device plus the family it is filed under. */
private data class RailCard(
    val choice: GsDeviceChoices.Choice,
    val brand: String,
)

private val CardRadius = ContinuousRoundedRectangle(16.dp)
private val RailOverlap = 18.dp
private val CardHeight = 112.dp
private val RowStep = 148.dp
private val RailStagger = 26.dp

/** 冷石灰与暖石白：两条轨道各自的底色，和参考作品同一对明暗。 */
private val Paper = Color(0xFFF2EEE7)
private val PaperInk = Color(0xFF1A1C1E)
private val Slate = Color(0xFF232E36)
private val SlateInk = Color(0xFFE9EEF2)
private val Steel = Color(0xFF6E93BC)

/**
 * The device space, opened from the device row.
 *
 * It comes in from the edge opposite the sidebar: two rails of cards, filed by
 * brand, one rail of paper over one of slate, offset by half a step so the two
 * columns read as a single tilted plane rather than a list.
 */
@Composable
internal fun DeviceRailPanel(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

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
                query = query,
                onQuery = { query = it },
                onDismiss = dismiss,
                onChoose = choose,
            )
        }
    }
}

@Composable
private fun DeviceRailSurface(
    state: GsRootUiState,
    query: String,
    onQuery: (String) -> Unit,
    onDismiss: () -> Unit,
    onChoose: (String?) -> Unit,
) {
    val colors = GlasmioTheme.colors
    val cards = remember(query) {
        val needle = query.trim()
        GsDeviceChoices.groups
            .flatMap { group ->
                val brand = when {
                    group.title.startsWith("内核链 · ") -> group.title.removePrefix("内核链 · ")
                    group.title.contains("Vivo") -> "vivo"
                    else -> group.title
                }
                group.choices.map { RailCard(it, brand) }
            }
            .filter {
                needle.isEmpty() ||
                    it.choice.name.contains(needle, ignoreCase = true) ||
                    it.brand.contains(needle, ignoreCase = true) ||
                    GsDeviceChoices.kernelShort(it.choice).contains(needle, ignoreCase = true)
            }
    }

    Box(
        Modifier
            .widthIn(max = 430.dp)
            .fillMaxWidth(0.94f)
            .fillMaxHeight()
            .background(colors.groupedBackground),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(colors.separator.copy(alpha = 0.55f)),
        )

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp),
        ) {
            val cardWidth = (maxWidth + RailOverlap) / 2f
            Column(Modifier.fillMaxSize()) {
                RailHeader(
                    count = cards.size,
                    onDismiss = onDismiss,
                )
                Spacer(Modifier.height(14.dp))
                RailSearch(query = query, onQuery = onQuery)
                Spacer(Modifier.height(12.dp))
                AutoCard(
                    selected = state.deviceAuto,
                    onClick = { onChoose(null) },
                )
                Spacer(Modifier.height(14.dp))

                if (cards.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = "没有匹配的机型",
                            style = IosTypography.subheadline,
                            color = colors.secondaryContent,
                        )
                    }
                } else {
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        val rows = cards.chunked(2)
                        items(rows.size) { index ->
                            val row = rows[index]
                            RailRow(
                                left = row[0],
                                right = row.getOrNull(1),
                                cardWidth = cardWidth,
                                selectedId = state.selectedDeviceId,
                                onChoose = onChoose,
                            )
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RailHeader(count: Int, onDismiss: () -> Unit) {
    val colors = GlasmioTheme.colors
    Row(
        Modifier.fillMaxWidth(),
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
                text = "点一张卡；执行前仍会核对内核",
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
private fun RailSearch(query: String, onQuery: (String) -> Unit) {
    val colors = GlasmioTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(ContinuousRoundedRectangle(13.dp))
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
                    text = "搜索机型、品牌或内核",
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
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.groupedBackground)
                    .clickable(interactionSource = null, indication = null) { onQuery("") },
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

@Composable
private fun AutoCard(selected: Boolean, onClick: () -> Unit) {
    val colors = GlasmioTheme.colors
    val shape = ContinuousRoundedRectangle(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.container)
            .then(
                if (selected) Modifier.border(1.5.dp, colors.accent, shape) else Modifier,
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = GsIcons.Device,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.secondaryContent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "自动匹配",
                style = IosTypography.headline,
                color = colors.content,
            )
            Text(
                text = "按本机型号与内核识别",
                style = IosTypography.caption1,
                color = colors.secondaryContent,
            )
        }
        if (selected) {
            Text(
                text = "当前",
                style = IosTypography.caption1,
                color = colors.accent,
            )
        }
    }
}

@Composable
private fun RailRow(
    left: RailCard,
    right: RailCard?,
    cardWidth: androidx.compose.ui.unit.Dp,
    selectedId: String?,
    onChoose: (String?) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(RowStep),
    ) {
        if (right != null) {
            DeviceCard(
                card = right,
                width = cardWidth,
                tinted = true,
                selected = right.choice.id == selectedId,
                onClick = { onChoose(right.choice.id) },
                modifier = Modifier.offset(x = cardWidth - RailOverlap, y = RailStagger),
            )
        }
        DeviceCard(
            card = left,
            width = cardWidth,
            tinted = false,
            selected = left.choice.id == selectedId,
            onClick = { onChoose(left.choice.id) },
            modifier = Modifier.offset(x = 0.dp, y = 0.dp),
        )
    }
}

@Composable
private fun DeviceCard(
    card: RailCard,
    width: androidx.compose.ui.unit.Dp,
    tinted: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = if (tinted) Slate else Paper
    val ink = if (tinted) SlateInk else PaperInk
    Column(
        modifier
            .width(width)
            .height(CardHeight)
            .shadow(10.dp, CardRadius)
            .clip(CardRadius)
            .background(background)
            .then(if (selected) Modifier.border(1.5.dp, Steel, CardRadius) else Modifier)
            .clickable { onClick() }
            .padding(12.dp),
    ) {
        Text(
            text = card.brand.uppercase(),
            style = TextStyle(
                fontSize = 8.sp,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = ink.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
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
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                ),
                color = ink.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Steel),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = GsIcons.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(9.dp),
                    )
                }
            }
        }
    }
}
