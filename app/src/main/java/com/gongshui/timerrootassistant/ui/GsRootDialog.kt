package com.gongshui.timerrootassistant.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import kotlinx.coroutines.launch

/**
 * The one way this app puts something in front of the page.
 *
 * A pane of glass rises over the whole page and the page dims behind it,
 * waiting.  Every popup in GsRoot uses this presentation, so a sheet, a
 * confirmation and a step all arrive the same way.
 */
@Composable
internal fun GsGlassPane(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = GlasmioTheme.colors
    val scope = rememberCoroutineScope()
    val appear = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        appear.snapTo(0f)
        appear.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
    }

    val dismiss: () -> Unit = {
        scope.launch {
            appear.animateTo(0f, tween(190, easing = FastOutSlowInEasing))
            shown = false
            onDismiss()
        }
    }
    BackHandler { dismiss() }
    if (!shown) return

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = appear.value }
                .background(Color.Black.copy(alpha = 0.26f))
                .clickable(interactionSource = null, indication = null) { dismiss() },
        )
        GlassSurface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .graphicsLayer {
                    alpha = appear.value
                    val scale = 1.07f - 0.07f * appear.value
                    scaleX = scale
                    scaleY = scale
                },
            shape = ContinuousRoundedRectangle(26.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = IosTypography.title3,
                            color = colors.content,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = IosTypography.subheadline,
                                color = colors.secondaryContent,
                            )
                        }
                    }
                    GlasmioIconButton(onClick = dismiss) {
                        Icon(
                            imageVector = GsIcons.Close,
                            contentDescription = "关闭",
                            tint = colors.secondaryContent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                content()
                if (footer != null) {
                    Spacer(Modifier.height(18.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 18.dp),
                    ) {
                        footer()
                    }
                }
            }
        }
    }
}

/**
 * The confirmation, in the same pane as everything else.
 */
@Composable
internal fun GsConfirmPane(
    confirm: GsRootConfirm,
    onDismiss: () -> Unit,
) {
    val colors = GlasmioTheme.colors
    GsGlassPane(
        title = confirm.title,
        subtitle = confirm.message,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlasmioButton(
                    onClick = onDismiss,
                    size = GlasmioButtonSize.Large,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "取消",
                        style = IosTypography.headline,
                        color = colors.content,
                        textAlign = TextAlign.Center,
                    )
                }
                GlasmioButton(
                    onClick = {
                        onDismiss()
                        confirm.onConfirm()
                    },
                    destructive = confirm.destructive,
                    emphasis = GlassEmphasis.Prominent,
                    size = GlasmioButtonSize.Large,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = confirm.confirmLabel,
                        style = IosTypography.headline,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
    ) {}
}
