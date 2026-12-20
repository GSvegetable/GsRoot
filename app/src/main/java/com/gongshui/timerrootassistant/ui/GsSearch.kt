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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.gongshui.timerrootassistant.root.GsDeviceChoices
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsSupportCatalogue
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

    if (haystack == needle) return 1000
    if (haystack.startsWith(needle)) return 900 - (haystack.length - needle.length).coerceAtMost(60)

    val whole = haystack.indexOf(needle)
    if (whole >= 0) {
        // A hit near the front of the word beats one buried in the middle.
        return 700 - whole.coerceAtMost(60) - (haystack.length - needle.length).coerceAtMost(30)
    }

    // The characters in order, with gaps allowed: "p50" finds "Pixel 50".
    var score = 320
    var at = 0
    var previous = -1
    for (character in needle) {
        if (character.isWhitespace()) continue
        val found = haystack.indexOf(character, at)
        if (found < 0) return null
        score += 8
        if (previous >= 0 && found == previous + 1) score += 12
        previous = found
        at = found + 1
    }
    return score - haystack.length.coerceAtMost(60)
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
    limit: Int = 60,
): List<GsSearchEntry> {
    // Each word must land somewhere, so a second word narrows the list instead
    // of widening it: "pixel 内核" keeps only what carries both.
    val tokens = query.trim().lowercase().split(' ', '\n', '\t', '、', ',')
        .filter { it.isNotBlank() }
    if (tokens.isEmpty()) return emptyList()
    return entries
        .mapNotNull { entry ->
            var total = 0
            for (token in tokens) {
                val score = listOfNotNull(
                    gsFuzzyScore(token, entry.title)?.let { it + 140 },
                    gsFuzzyScore(token, entry.detail),
                    gsFuzzyScore(token, entry.keywords),
                ).maxOrNull() ?: return@mapNotNull null
                total += score
            }
            entry to total
        }
        .sortedByDescending { it.second }
        .take(limit)
        .map { it.first }
}

/**
 * Everything the search can reach.
 *
 * The index is rebuilt only when the page, the armed build or the device
 * changes, so typing stays cheap while the list stays wide: the destinations,
 * the four steps, every build of the catalogue, every device the picker knows,
 * every device the support list names, the settings, the actions and the facts
 * this phone publishes.
 */
@Composable
internal fun rememberGsSearchIndex(
    state: GsRootUiState,
    actions: GsRootActions,
): List<GsSearchEntry> = remember(
    state.tab,
    state.payloadVersion,
    state.deviceFacts,
    state.deviceFactsExtra,
    state.setupStep,
    state.rootReady,
    state.selectedDeviceId,
    state.supportSummary,
    state.importedProfile,
) {
    fun entry(
        kind: GsSearchKind,
        title: String,
        detail: String = "",
        keywords: String = "",
        onPick: () -> Unit = {},
    ) = GsSearchEntry(kind, title, detail, keywords, onPick)

    buildList {
        GsTab.entries.forEach { tab ->
            add(
                entry(GsSearchKind.Page, tab.title, tab.label, "页面 ${tab.label}") {
                    actions.selectTab(tab)
                },
            )
        }

        // The four preparation steps, each one opening its own sheet.
        SetupStep.entries.forEachIndexed { index, step ->
            add(
                entry(
                    GsSearchKind.Setting,
                    step.title,
                    "${step.pending} · ${step.action}",
                    "准备 步骤 ${index + 1} ${step.pending} ${step.action}",
                ) { actions.openStep(index) },
            )
        }

        add(entry(GsSearchKind.Action, "获取 Root", "执行 ${GsPayloadCatalogue.CVE} 利用链", "开始 运行 exploit") { actions.startRoot() })
        add(entry(GsSearchKind.Action, "打开终端", "uid=0 交互式 shell", "shell 命令 terminal") { actions.openTerminal() })
        add(entry(GsSearchKind.Action, "实时日志", "利用链的原始输出", "日志 log") { actions.openLog() })
        add(entry(GsSearchKind.Action, "分享诊断报告", "把当前报告交给其他应用", "分享 报告 report") { actions.shareReport() })
        add(entry(GsSearchKind.Action, "状态强制刷新", "重新采集设备状态", "刷新 refresh") { actions.forceRefreshState() })
        add(entry(GsSearchKind.Action, "检查现有 Root 通道", "只读检查，不修改系统", "su 通道 check") { actions.checkRootChannel() })
        add(entry(GsSearchKind.Action, "重启设备", "结束内存态的临时 Root", "reboot 重启") { actions.rebootDevice() })
        add(
            entry(
                GsSearchKind.Action,
                "自动匹配设备",
                "按本机机型与内核识别",
                "机型 自动 设备 auto",
            ) { actions.selectDevice(null) },
        )
        add(
            entry(
                GsSearchKind.Action,
                "手动选择机型",
                "从轨道里挑一条链",
                "设备 机型号 picker",
            ) { actions.openDevicePicker() },
        )
        add(
            entry(
                GsSearchKind.Action,
                "授权查看更多",
                "读取序列号等系统信息",
                "权限 设备 详情 permission",
            ) { actions.requestDeviceDetails() },
        )

        // Settings, including the version row and the two ways to the author.
        add(
            entry(
                GsSearchKind.Setting,
                "版本",
                state.versionName.ifBlank { "未知" },
                "版本号 version",
            ) { actions.selectTab(GsTab.Settings) },
        )
        add(entry(GsSearchKind.Setting, "支持设备", state.supportSummary, "机型 名录 support") { actions.openSupported() })
        add(
            entry(
                GsSearchKind.Action,
                "导入内核档案",
                if (state.importedProfile.isNotBlank()) {
                    "本机已导入 ${state.importedProfile}"
                } else {
                    "上游还没发布的内核，自己提取后导入"
                },
                "内核 档案 导入 profile import",
            ) { actions.importProfile() },
        )
        add(entry(GsSearchKind.Setting, "开源许可", "第三方组件", "许可 license 开源") { actions.openLicenses() })
        add(entry(GsSearchKind.Setting, "联系开发者", "Twitter · Telegram", "联系 contact") { actions.selectTab(GsTab.Settings) })
        add(entry(GsSearchKind.Action, "Twitter", "@gsyxyc", "X 联系 开发者") { actions.openLink("https://x.com/gsyxyc") })
        add(entry(GsSearchKind.Action, "Telegram", "@gs66gs", "tg 电报 频道 联系 开发者") { actions.openLink("https://t.me/gs66gs") })

        GsPayloadCatalogue.versions.forEach { version ->
            add(
                entry(
                    GsSearchKind.Version,
                    version.label,
                    version.note,
                    "${version.id} ${version.status.label} ${version.mode.label} 载荷 构建",
                ) { actions.selectPayloadVersion(version) },
            )
        }

        // Every device the picker offers, reachable by name, kernel or family.
        GsDeviceChoices.groups.forEach { group ->
            group.choices.forEach { choice ->
                add(
                    entry(
                        GsSearchKind.Device,
                        choice.name,
                        GsDeviceChoices.kernelShort(choice),
                        "${group.title} 机型 设备 选择",
                    ) { actions.selectDevice(choice.id) },
                )
            }
        }

        // The support list names devices that have no build in this package.
        GsSupportCatalogue.entries.forEach { device ->
            add(
                entry(
                    GsSearchKind.Device,
                    device.device,
                    "${device.family} · ${device.level.label}",
                    "${device.build.orEmpty()} 机型 设备 支持",
                ) { actions.openSupported() },
            )
        }

        listOf(
            "内核链核心" to "Apache License 2.0",
            "Glasmio 界面组件" to "Apache License 2.0",
            "Metamorphous" to "SIL Open Font License 1.1",
            "Cinzel Decorative" to "SIL Open Font License 1.1",
        ).forEach { (name, license) ->
            add(entry(GsSearchKind.Setting, name, license, "开源 许可 license") { actions.openLicenses() })
        }

        (state.deviceFacts + state.deviceFactsExtra).forEach { fact ->
            add(
                entry(GsSearchKind.Device, fact.first, fact.second, "设备 信息") {
                    actions.selectTab(GsTab.Device)
                },
            )
        }

        // Looking for the switches and the way the page behaves, not just its
        // destinations: the appearance, the hidden system bars, the two rails.
        add(
            entry(
                GsSearchKind.Setting,
                "外观",
                state.appearance.label,
                "主题 深浅色 昼夜 夜间 日间 跟随系统 appearance theme dark light",
            ) { actions.toggleAppearance() },
        )
        add(
            entry(
                GsSearchKind.Setting,
                "隐藏系统状态栏",
                "顶部状态栏不再出现，整页全屏",
                "状态栏 导航栏 全屏 沉浸 游戏 system bar status bar fullscreen",
            ) { actions.selectTab(GsTab.Settings) },
        )
        add(
            entry(
                GsSearchKind.Setting,
                "机型轨道",
                "两条轨道上下滑动挑选机型",
                "轨道 卡片 机型 选择 rail picker 滑动",
            ) { actions.openDevicePicker() },
        )
        add(
            entry(
                GsSearchKind.Setting,
                "执行范围",
                "按机型与内核校验后才执行利用",
                "范围 校验 内核 适配 scope kernel",
            ) { actions.selectTab(GsTab.Root) },
        )
        add(
            entry(
                GsSearchKind.Setting,
                "启动动画",
                "打开应用时立即播放",
                "启动 splash 开机 动画 launch",
            ) { actions.selectTab(GsTab.Root) },
        )
        add(
            entry(
                GsSearchKind.Setting,
                "搜索",
                "模糊搜索页面、设备、版本与操作",
                "搜索 search 查找 fuzzy",
            ) { actions.selectTab(GsTab.Root) },
        )

        listOf(
            "身份" to "uid=0(root)",
            "SELinux" to "permissive",
            "Capability" to "仅 bounding set",
            "有效期" to "重启后失效",
        ).forEach { (name, value) ->
            add(entry(GsSearchKind.Device, name, value, "root 状态") { actions.selectTab(GsTab.Root) })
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
    // An empty field still offers a place to go, so the surface never looks dead.
    val shown = remember(search.query, results, entries) {
        if (search.query.isBlank()) {
            entries.filter { it.kind == GsSearchKind.Action || it.kind == GsSearchKind.Page }.take(8)
        } else {
            results
        }
    }

    LaunchedEffect(Unit) {
        focus.requestFocus()
        kotlinx.coroutines.delay(160)
        keyboard?.show()
    }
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
                                text = "搜索设备、版本、设置与操作",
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

            if (search.query.isNotBlank() && results.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "没有找到与「${search.query}」相关的页面、设备、版本或操作",
                    style = IosTypography.caption1,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
            }

            if (shown.isNotEmpty()) {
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
                        itemsIndexed(shown) { _, entry ->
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
