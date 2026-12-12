package com.gongshui.timerrootassistant.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.IntSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.neoruaa.glasmio.ui.GlasmioSidebarRow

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
) {
    val colors = GlasmioTheme.colors
    var versionSearchOpen by rememberSaveable { mutableStateOf(false) }
    var versionQuery by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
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
                if (versionSearchOpen) {
                    LaunchedEffect(Unit) { }
                } else {
                    versionQuery = ""
                    keyboard?.hide()
                }
            },
            focusRequester = focusRequester,
        )
        LazyColumn(Modifier.weight(1f)) {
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
            if (versionQuery.isNotBlank() && visibleGroups.isEmpty()) {
                item(key = "no-version-results") {
                    Text(
                        text = "没有找到匹配的版本",
                        style = IosTypography.caption1,
                        color = colors.secondaryContent,
                        modifier = Modifier.padding(start = 12.dp, top = 14.dp),
                    )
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
    val spin by animateFloatAsState(
        targetValue = if (searchOpen) 360f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "CVE pill search flip",
    )
    val pillWidth by animateDpAsState(
        targetValue = if (searchOpen) 1000.dp else 280.dp,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f),
        label = "CVE pill search width",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 18.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.container.copy(alpha = 0.92f))
                .graphicsLayer {
                    rotationZ = spin
                    cameraDistance = 24 * density
                }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = !searchOpen,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Text(
                    text = GsPayloadCatalogue.CVE,
                    style = IosTypography.title3.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.35).sp,
                    ),
                    color = colors.content,
                    maxLines = 1,
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = searchOpen,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = IosTypography.body.copy(color = colors.content),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = "搜索版本号或版本说明",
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
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.container.copy(alpha = 0.92f))
                .clickable {
                    onSearchClick()
                    if (!searchOpen) {
                        focusRequester.requestFocus()
                        keyboard?.show()
                    }
                },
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

