package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.core.animateIntSizeAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.layout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassSurface
import kotlin.math.roundToInt

/**
 * The top of the interface: a floating capsule that holds every destination,
 * the way the framework's own demo carries its tabs, with the appearance
 * switch standing beside it.
 *
 * The capsule is content sized and centred in the window. The selected
 * destination keeps a lens behind it that slides instead of jumping.
 */
@Composable
internal fun GsTopBar(
    state: GsRootUiState,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        TopTabCapsule(state = state, actions = actions)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            AppearanceButton(state = state, actions = actions)
        }
    }
}

/** The capsule of destinations. */
@Composable
private fun TopTabCapsule(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }
    val labelOffsets = remember { mutableStateMapOf<GsTab, Offset>() }
    val labelSizes = remember { mutableStateMapOf<GsTab, IntSize>() }

    val targetOffset = rowOrigin + (labelOffsets[state.tab] ?: Offset.Zero)
    val targetSize = labelSizes[state.tab] ?: IntSize.Zero
    val lensOffset by animateOffsetAsState(
        targetValue = targetOffset,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "tabLensOffset",
    )
    val lensSize by animateIntSizeAsState(
        targetValue = targetSize,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "tabLensSize",
    )

    GlassSurface(
        modifier = Modifier.height(44.dp),
        shape = ContinuousRoundedRectangle(22.dp),
    ) {
        Box {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(lensOffset.x.roundToInt(), lensOffset.y.roundToInt())
                    }
                    .layout { measurable, _ ->
                        val width = lensSize.width
                        val height = lensSize.height
                        val placeable = measurable.measure(Constraints.fixed(width, height))
                        layout(width, height) { placeable.place(0, 0) }
                    }
                    .clip(ContinuousRoundedRectangle(16.dp))
                    .background(colors.container),
            )
            Row(
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .onGloballyPositioned { rowOrigin = it.positionInParent() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GsTab.entries.forEach { tab ->
                    val selected = state.tab == tab
                    Text(
                        text = tab.label,
                        style = IosTypography.body.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) colors.accent else colors.content,
                        modifier = Modifier
                            .onGloballyPositioned { coordinates ->
                                val offset = coordinates.positionInParent()
                                if (labelOffsets[tab] != offset) labelOffsets[tab] = offset
                                val size = coordinates.size
                                if (labelSizes[tab] != size) labelSizes[tab] = size
                            }
                            .selectable(
                                interactionSource = null,
                                indication = null,
                                selected = selected,
                                role = Role.Tab,
                            ) { actions.selectTab(tab) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** The appearance switch that stands beside the capsule. */
@Composable
private fun AppearanceButton(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    GlassSurface(
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        onClick = { actions.toggleAppearance() },
    ) {
        Icon(
            imageVector = if (state.isDark) GsIcons.Sun else GsIcons.Moon,
            contentDescription = if (state.isDark) "切换到浅色外观" else "切换到深色外观",
            tint = colors.content,
            modifier = Modifier.size(20.dp),
        )
    }
}
