package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.shape.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.IntSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsPayloadStatus
import com.gongshui.timerrootassistant.root.GsPayloadVersion
import com.gongshui.timerrootassistant.root.label
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioSidebarRow
import io.github.neoruaa.glasmio.ui.LocalGlasmioSidebarPressReset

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
    backdrop: Backdrop,
) {
    val colors = GlasmioTheme.colors
    // While the capsule morphs into the column, the column has no panel of
    // its own yet and the morph must not be covered.
    val morphing = (LocalGlasmioSidebarPressReset.current as? Pair<*, *>)?.first as? Boolean ?: false
    var versionSearchOpen by rememberSaveable { mutableStateOf(false) }
    var versionQuery by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val visibleGroups = remember(versionQuery) {
        if (versionQuery.isBlank()) GsVersionGroups
        else GsVersionGroups.mapNotNull { group ->
            val matches = group.versions.filter { version ->
                listOf(version.label, version.note, version.status.label, group.subtitle)
                    .any { it.contains(versionQuery.trim(), ignoreCase = true) }
            }
            if (matches.isEmpty()) null else group.copy(versions = matches)
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (!morphing) {
            // The column has no panel of its own: the page that is behind it
            // is drawn over the shared background, so every bubble below
            // stands on its own ground.
            Box(
                Modifier
                    .matchParentSize()
                    .drawPlainBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = {},
                    ),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp),
        ) {
        GsSidebarHeader(
            searchOpen = versionSearchOpen,
            query = versionQuery,
            onQueryChange = { versionQuery = it },
            onSearchClick = {
                versionSearchOpen = !versionSearchOpen
                if (versionSearchOpen) versionQuery = ""
            },
            focusRequester = focusRequester,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .shadow(14.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(colors.container.copy(alpha = 0.88f))
                .border(1.dp, colors.content.copy(alpha = 0.09f), RoundedCornerShape(24.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(GsTab.entries, key = { it.name }) { tab ->
                GlasmioSidebarRow(
                    title = tab.label,
                    selected = state.tab == tab,
                    onClick = {
                        actions.selectTab(tab)
                        onCollapse()
                    },
                    leading = {
                        Icon(
                            imageVector = tab.icon(),
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
            item(key = "catalogue-header") {
                Text(
                    text = "版本目录",
                    style = IosTypography.caption1.copy(letterSpacing = 1.4.sp),
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 4.dp),
                )
            }
            items(visibleGroups, key = { it.title }) { group ->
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
}

/**
 * The head of the column.
 *
 * It says what is being exploited and which build is armed, and nothing else:
 * no product name, no room name.
 */
@Composable
private fun GsSidebarHeader(
    searchOpen: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchClick: () -> Unit,
    focusRequester: FocusRequester,
) {
    val colors = GlasmioTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            withFrameNanos { }
            focusRequester.requestFocus()
            keyboard?.show()
        } else keyboard?.hide()
    }
    val spin by animateFloatAsState(
        targetValue = if (searchOpen) 360f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "CVE pill search flip",
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Surface 1: standalone kernel version capsule.  It turns over its own
        // horizontal axis when the search opens, and the field comes up in the
        // place the capsule was.
        Box(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .shadow(12.dp, RoundedCornerShape(50.dp))
                .clip(RoundedCornerShape(50.dp))
                .background(colors.container.copy(alpha = 0.94f))
                .border(1.dp, colors.content.copy(alpha = 0.12f), RoundedCornerShape(50.dp))
                .graphicsLayer { rotationX = spin; cameraDistance = 24 * density }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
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
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = IosTypography.body.copy(color = colors.content),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text(
                            "搜索版本号或版本说明",
                            style = IosTypography.body,
                            color = colors.tertiaryContent,
                            maxLines = 1,
                        )
                        inner()
                    },
                )
            }
        }

        // Surface 2: the magnifier stands beside the version capsule.
        Box(
            modifier = Modifier
                .size(44.dp)
                .shadow(12.dp, RoundedCornerShape(50.dp))
                .clip(RoundedCornerShape(50.dp))
                .background(colors.container.copy(alpha = 0.94f))
                .border(1.dp, colors.content.copy(alpha = 0.12f), RoundedCornerShape(50.dp))
                .clickable { onSearchClick() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (searchOpen) GsIcons.Close else GsIcons.Search,
                contentDescription = if (searchOpen) "关闭版本搜索" else "搜索版本",
                tint = colors.content,
                modifier = Modifier.size(19.dp),
            )
        }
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
                .background(if (open) colors.content.copy(alpha = 0.06f) else androidx.compose.ui.graphics.Color.Transparent)
                .clickable { open = !open }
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
                    GlasmioSidebarRow(
                        title = "${version.label}  ·  ${version.note}",
                        selected = selected,
                        onClick = { onSelect(version) },
                        contentIndent = 14.dp,
                        leading = {
                            Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                                if (selected) {
                                    Icon(
                                        imageVector = GsIcons.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        },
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
