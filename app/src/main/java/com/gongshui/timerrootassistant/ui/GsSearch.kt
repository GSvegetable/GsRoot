package com.gongshui.timerrootassistant.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.label
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassSurface

/** The kinds of thing the search can find. */
internal enum class GsSearchKind(val label: String) {
    Page("页面"),
    Version("版本"),
    Setting("设置"),
    Device("设备"),
    Action("操作"),
}

/** One thing the search can find. */
internal data class GsSearchEntry(
    val kind: GsSearchKind,
    val title: String,
    val detail: String,
    /** Extra text that is matched but not shown. */
    val keywords: String = "",
    val onPick: () -> Unit = {},
    /**
     * A key of its own.  Two rows of the search may look the same, but they
     * may not share a key: the list would refuse to lay them out and the
     * app would go down.
     */
    val id: String = kind.name + "|" + title + "|" + detail,
)

/**
 * Whether the search is open, and what has been typed into it.
 *
 * It is its own holder so that typing does not redraw the page behind it.
 */
@Stable
internal class GsSearchState {
    var active by mutableStateOf(false)
    var query by mutableStateOf("")

    fun open() {
        active = true
    }

    fun close() {
        active = false
        query = ""
    }
}

/**
 * How well a query fits a target.
 *
 * A target that holds the query as one piece always wins; a target that only
 * holds its characters in order takes second place.  Everything else does not
 * match at all, so the list never fills with noise.
 */
internal fun gsFuzzyScore(query: String, target: String): Int? {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return 0
    val haystack = target.lowercase()
    if (haystack.isEmpty()) return null

    val whole = haystack.indexOf(needle)
    if (whole >= 0) {
        // A hit at the front of the word beats one buried in the middle, and a
        // whole hit always beats a scattered one.
        return 1000 - whole.coerceAtMost(400) + (40 - haystack.length.coerceAtMost(40))
    }

    var score = 100
    var at = 0
    var previous = -1
    for (character in needle) {
        val found = haystack.indexOf(character, at)
        if (found < 0) return null
        score += 6
        if (previous >= 0 && found == previous + 1) score += 10
        previous = found
        at = found + 1
    }
    return score + (40 - haystack.length.coerceAtMost(40))
}

/**
 * Rank the entries against a query.
 *
 * Every entry is measured by its title, its detail and its hidden keywords,
 * and the best of the three decides the score.
 */
internal fun gsSearchRank(
    query: String,
    entries: List<GsSearchEntry>,
    limit: Int = 80,
): List<GsSearchEntry> {
    // An empty field still shows everything: the search is a list, not a
    // guessing game.
    if (query.isBlank()) return entries.take(limit)
    return entries
        .mapNotNull { entry ->
            val score = listOfNotNull(
                gsFuzzyScore(query, entry.title),
                gsFuzzyScore(query, entry.detail),
                gsFuzzyScore(query, entry.keywords),
            ).maxOrNull() ?: return@mapNotNull null
            entry to score
        }
        .sortedByDescending { it.second }
        .take(limit)
        .map { it.first }
}

/**
 * Everything the search can reach.
 *
 * The index is rebuilt only when the armed build or the device facts change,
 * so typing stays cheap and switching a page costs nothing.
 */
@Composable
internal fun rememberGsSearchIndex(
    state: GsRootUiState,
    actions: GsRootActions,
): List<GsSearchEntry> = remember(
    state.payloadVersion,
    state.deviceSections,
    state.setupStep,
    state.rootReady,
) {
    buildList {
        GsTab.entries.forEach { tab ->
            add(
                GsSearchEntry(
                    kind = GsSearchKind.Page,
                    title = tab.title,
                    detail = tab.label,
                    keywords = tab.label,
                    onPick = { actions.selectTab(tab) },
                ),
            )
        }
        GsPayloadCatalogue.versions.forEach { version ->
            add(
                GsSearchEntry(
                    kind = GsSearchKind.Version,
                    title = version.label,
                    detail = version.note,
                    keywords = "${version.id} ${version.status.label} ${version.mode.label}",
                    onPick = { actions.selectPayloadVersion(version) },
                ),
            )
        }
        // The settings of the app, one list.  There were two lists with the
        // same titles in them: the search showed every setting twice, and the
        // two rows of "重启设备" did different things - one of them rebooted
        // the tablet without asking.  A setting that changes the device is
        // left to the settings page, where it asks first.
        add(
            GsSearchEntry(
                kind = GsSearchKind.Setting,
                title = "外观",
                detail = "跟随系统 · 浅色 · 深色",
                keywords = "设置 外观 深色 浅色",
                onPick = { actions.selectTab(GsTab.Settings) },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Setting,
                title = "查看版本更新",
                detail = "比较目录中的最新构建",
                keywords = "设置 版本 更新",
                onPick = { actions.checkVersionUpdate() },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Setting,
                title = "状态强制刷新",
                detail = "重新采集设备状态",
                keywords = "设置 刷新 状态",
                onPick = { actions.forceRefreshState() },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Setting,
                title = "检查现有 Root 通道",
                detail = "只读检查，不修改系统",
                keywords = "设置 检查 通道",
                onPick = { actions.checkRootChannel() },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Setting,
                title = "重启设备",
                detail = "结束内存态的临时 Root",
                keywords = "设置 重启",
                // The settings page asks before it reboots the tablet.
                onPick = { actions.selectTab(GsTab.Settings) },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Setting,
                title = "版本",
                detail = "GsRoot 的版本号",
                keywords = "关于 版本号",
                onPick = { actions.selectTab(GsTab.Settings) },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Setting,
                title = "内核 profile",
                detail = "V19.1 · iPA2453",
                keywords = "关于 profile 内核",
                onPick = { actions.selectTab(GsTab.Settings) },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Action,
                title = "打开终端",
                detail = "uid=0 交互式 shell",
                onPick = { actions.openTerminal() },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Action,
                title = "实时日志",
                detail = "利用链的原始输出",
                onPick = { actions.openLog() },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Action,
                title = "执行范围",
                detail = "运行前的影响说明",
                onPick = { actions.openRisk() },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Action,
                title = "获取 Root",
                detail = "执行 ${GsPayloadCatalogue.CVE} 利用链",
                onPick = { actions.startRoot() },
            ),
        )
        add(
            GsSearchEntry(
                kind = GsSearchKind.Action,
                title = "开发者",
                detail = "Twitter @gsyxyc · Telegram @gs66gs",
                keywords = "联系方式 twitter telegram 频道 作者",
                onPick = { actions.openDeveloper() },
            ),
        )
        SetupStep.entries.forEachIndexed { index, step ->
            add(
                GsSearchEntry(
                    kind = GsSearchKind.Setting,
                    title = step.title,
                    detail = step.pending,
                    keywords = "准备 步骤 ${step.action}",
                    onPick = { actions.openStep(index) },
                ),
            )
        }
        state.deviceSections.forEach { section ->
            add(
                GsSearchEntry(
                    kind = GsSearchKind.Device,
                    title = section.title,
                    detail = "设备信息 · " + section.rows.size + " 项",
                    keywords = section.rows.joinToString(" ") { it.label },
                    onPick = { actions.selectTab(GsTab.Device) },
                    id = "DeviceGroup|" + section.title,
                ),
            )
            section.rows.forEach { row ->
                add(
                    GsSearchEntry(
                        kind = GsSearchKind.Device,
                        title = row.label,
                        detail = row.value,
                        keywords = section.title,
                        onPick = { actions.selectTab(GsTab.Device) },
                        // Two groups may hold a line with the same name.
                        id = "Device|" + section.title + "|" + row.label,
                    ),
                )
            }
        }
    }
}

/**
 * The search surface.
 *
 * It takes the place of the navigation capsule while it is open: the field
 * sits where the capsule was, and the results grow out of the field.
 */
@Composable
internal fun GsSearchOverlay(
    search: GsSearchState,
    entries: List<GsSearchEntry>,
    onPick: (GsSearchEntry) -> Unit,
    onDismiss: () -> Unit,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val results = remember(search.query, entries) { gsSearchRank(search.query, entries) }

    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler {
        keyboard?.hide()
        onDismiss()
    }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.16f))
                .clickable(interactionSource = null, indication = null) {
                    keyboard?.hide()
                    onDismiss()
                },
        )
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .imePadding()
                .padding(top = topInset),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = Capsule(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GsIcons.Search,
                        contentDescription = null,
                        tint = colors.secondaryContent,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (search.query.isEmpty()) {
                            Text(
                                text = "搜索版本、设置与设备信息",
                                style = IosTypography.body,
                                color = colors.tertiaryContent,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = search.query,
                            onValueChange = { search.query = it },
                            singleLine = true,
                            textStyle = IosTypography.body.copy(color = colors.content),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focus),
                        )
                    }
                    if (search.query.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.container)
                                .clickable(interactionSource = null, indication = null) {
                                    search.query = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = GsIcons.Close,
                                contentDescription = "清空",
                                tint = colors.secondaryContent,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }

            if (results.isEmpty() && search.query.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    shape = ContinuousRoundedRectangle(22.dp),
                ) {
                    Text(
                        text = "没有匹配「${search.query}」的内容",
                        style = IosTypography.body,
                        color = colors.secondaryContent,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }

            if (results.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .heightIn(max = 420.dp),
                    shape = ContinuousRoundedRectangle(22.dp),
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(results, key = { it.id }) { entry ->
                            GsSearchRow(entry = entry, onPick = onPick)
                        }
                    }
                }
            }
        }
    }
}

/** One result: what it is, what it is called, and where it leads. */
@Composable
private fun GsSearchRow(
    entry: GsSearchEntry,
    onPick: (GsSearchEntry) -> Unit,
) {
    val colors = GlasmioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPick(entry) }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = entry.kind.label,
            style = IosTypography.caption2,
            color = colors.accent,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = IosTypography.body,
                color = colors.content,
                maxLines = 1,
            )
            if (entry.detail.isNotBlank()) {
                Text(
                    text = entry.detail,
                    style = IosTypography.caption1,
                    color = colors.secondaryContent,
                    maxLines = 1,
                )
            }
        }
    }
}
