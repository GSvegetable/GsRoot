package com.gongshui.timerrootassistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongshui.timerrootassistant.root.GsDeviceChoices
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsSupportCatalogue
import com.gongshui.timerrootassistant.root.GsSupportLevel
import com.gongshui.timerrootassistant.root.label
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioGroupedTableFooter
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
import io.github.neoruaa.glasmio.ui.GlasmioTextField

private data class StepContent(
    val body: String,
    val cta: String,
    val note: String,
)

private fun stepContent(step: Int): StepContent = when (step) {
    0 -> StepContent(
        body = "系统开发者选项中的无线调试开关。",
        cta = "打开系统设置",
        note = "仅读取状态，不修改系统设置。",
    )

    1 -> StepContent(
        body = "无线调试页面的配对端口与 6 位配对码。",
        cta = "配对",
        note = "连接目标固定为本机 127.0.0.1，不会连接外部主机。",
    )

    2 -> StepContent(
        body = "无线调试主页面的连接端口，与配对端口不同。",
        cta = "建立连接",
        note = "只启动本机服务，不执行任意命令，也不修改分区。",
    )

    else -> StepContent(
        body = "服务在线后申请 GsRoot 的运行权限。",
        cta = "申请权限",
        note = "拒绝不影响设备，只是不执行后续操作。",
    )
}

/** One preparation step, with only the fields that step needs. */
@Composable
internal fun StepSheet(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    val step = state.sheetStep.coerceIn(0, SetupStep.entries.lastIndex)
    val content = stepContent(step)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(text = content.body, style = IosTypography.subheadline, color = colors.secondaryContent)
        Spacer(Modifier.height(18.dp))

        if (step == 1) {
            Field(label = "配对端口") {
                GlasmioTextField(
                    value = state.pairingPort,
                    onValueChange = { actions.onPairingPortChange(it) },
                    placeholder = "例如 37123",
                )
            }
            Spacer(Modifier.height(14.dp))
            Field(label = "配对码") {
                GlasmioTextField(
                    value = state.pairingCode,
                    onValueChange = { actions.onPairingCodeChange(it) },
                    placeholder = "6 位数字",
                )
            }
            Spacer(Modifier.height(18.dp))
        }

        if (step == 2) {
            Field(label = "连接端口") {
                GlasmioTextField(
                    value = state.connectPort,
                    onValueChange = { actions.onConnectPortChange(it) },
                    placeholder = "无线调试主页面的端口",
                )
            }
            Spacer(Modifier.height(18.dp))
        }

        GlasmioButton(
            onClick = {
                when (step) {
                    0 -> actions.openWirelessSettings()
                    1 -> actions.pair()
                    2 -> actions.startService()
                    else -> actions.requestPermission()
                }
            },
            size = GlasmioButtonSize.Large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = content.cta, style = IosTypography.headline, color = colors.accent)
        }
        Spacer(Modifier.height(12.dp))
        Text(text = content.note, style = IosTypography.caption1, color = colors.secondaryContent)
    }
}

@Composable
private fun Field(label: String, content: @Composable () -> Unit) {
    val colors = GlasmioTheme.colors
    Column {
        Text(text = label, style = IosTypography.caption1, color = colors.secondaryContent)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

/** The uid 0 shell. */
@Composable
internal fun TerminalSheet(
    state: GsRootUiState,
    actions: GsRootActions,
) {
    val colors = GlasmioTheme.colors
    var command by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = "uid=0(root) · 退出后重启即失效",
            style = IosTypography.subheadline,
            color = colors.secondaryContent,
        )
        Spacer(Modifier.height(14.dp))
        TerminalBlock(text = state.terminalText)
        Spacer(Modifier.height(14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlasmioTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = "输入 root 命令",
                modifier = Modifier.weight(1f),
            )
            GlasmioIconButton(onClick = {
                val value = command.trim()
                if (value.isNotEmpty()) {
                    actions.sendCommand(value)
                    command = ""
                }
            }) {
                Icon(
                    imageVector = GsIcons.Chevron,
                    contentDescription = "发送",
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TerminalBlock(text: String) {
    // The terminal follows its own output: a line that arrives below the
    // fold is a line nobody sees, and the shell looks as if it did nothing.
    val scroll = rememberScrollState()
    LaunchedEffect(text) {
        if (text.isNotBlank()) scroll.scrollTo(scroll.maxValue)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp, max = 320.dp)
            .clip(ContinuousRoundedRectangle(18.dp))
            .background(Color(0xFF0A0A0C))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .verticalScroll(scroll),
    ) {
        Text(
            text = text.ifBlank { "root@gsroot:/# " },
            style = IosTypography.caption1.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 19.sp,
            ),
            color = Color(0xFFD6D6DB),
        )
    }
}

/** Everything the chain printed, without interpretation. */
@Composable
internal fun LogSheet(state: GsRootUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        MonoBlock(text = state.terminalText.ifBlank { "等待输出…" }, maxHeight = 420.dp)
    }
}

/** The manual device picker. */
@Composable
internal fun DevicePickerSheet(state: GsRootUiState, actions: GsRootActions) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = "自动匹配读的是机型和内核。厂商把型号码写进 ro.product.model 时，在这里手动指定。",
            style = IosTypography.subheadline,
            color = colors.secondaryContent,
        )
        Spacer(Modifier.height(18.dp))
        GlasmioSectionTitle("自动")
        GlasmioGroupedList(Modifier.fillMaxWidth()) {
            GlasmioListRow(
                title = "自动匹配",
                subtitle = "按本机机型与内核识别",
                detail = if (state.deviceAuto) "已选" else "",
                onClick = { actions.selectDevice(null) },
                showTopSeparator = false,
            )
        }
        GsDeviceChoices.groups.forEach { group ->
            Spacer(Modifier.height(20.dp))
            GlasmioSectionTitle(group.title)
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                group.choices.forEachIndexed { index, choice ->
                    GlasmioListRow(
                        title = choice.name,
                        subtitle = GsDeviceChoices.kernelShort(choice),
                        detail = if (state.selectedDeviceId == choice.id) "已选" else "",
                        onClick = { actions.selectDevice(choice.id) },
                        showTopSeparator = index != 0,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "选择只决定用哪条链；执行前仍会读取设备内核，不匹配会直接拒绝。",
            style = IosTypography.caption1,
            color = colors.secondaryContent,
        )
    }
}

/** What the app knows about this device, and about the devices it does not run yet. */
@Composable
internal fun SupportedSheet(state: GsRootUiState, actions: GsRootActions) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        GlasmioSectionTitle("当前设备")
        GlasmioGroupedList(Modifier.fillMaxWidth()) {
            GlasmioListRow(title = "型号", detail = state.deviceModel, showTopSeparator = false)
            GlasmioListRow(title = "内核", detail = state.deviceKernel)
            GlasmioListRow(title = "支持状态", detail = state.currentSupport)
        }

        GsSupportLevel.entries.forEach { level ->
            val rows = GsSupportCatalogue.entries.filter { it.level == level }
            if (rows.isEmpty()) return@forEach
            Spacer(Modifier.height(22.dp))
            GlasmioSectionTitle("${level.label}（${rows.size}）")
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, entry ->
                    GlasmioListRow(
                        title = entry.device + (entry.build?.let { build -> " · $build" } ?: ""),
                        subtitle = "${entry.family} · ${if (entry.bundled) "已内置" else "未内置"}",
                        detail = if (entry.bundled) "可执行" else "未内置",
                        showTopSeparator = index != 0,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "已内置的档案可以在 App 内执行；未内置的只是登记，执行链还没打进这个 APK。执行只看内核：uname -r 命中即可。",
            style = IosTypography.caption1,
            color = colors.secondaryContent,
        )
    }
}

/** What running the chain does to the tablet, stated before it runs. */
@Composable
internal fun RiskSheet(state: GsRootUiState, actions: GsRootActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        GlasmioGroupedList(Modifier.fillMaxWidth()) {
            GlasmioListRow(title = "适用目标", detail = state.deviceProfile, showTopSeparator = false)
            GlasmioListRow(title = "执行身份", detail = "ADB Shell（uid 2000）")
            GlasmioListRow(title = "系统改动", detail = "SELinux permissive · 停用反 root 探针")
            GlasmioListRow(title = "恢复方式", detail = "重启后自动恢复")
            GlasmioListRow(title = "失败后果", detail = "需重启清理，勿连续执行")
        }
        GlasmioGroupedTableFooter("本应用不修改分区、boot 镜像或启动设置。")
    }
}

/** The app's own version, and the answers that hang off it. */
@Composable
internal fun VersionSheet(state: GsRootUiState, actions: GsRootActions) {
    val colors = GlasmioTheme.colors
    val latest = GsPayloadCatalogue.versions.lastOrNull()
    val status = when {
        latest == null -> "目录中没有可用的构建"
        latest.id == state.payloadVersion.id -> "已是最新构建（${latest.label}）"
        else -> "目录中有更新的构建 ${latest.label}"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        GlasmioSectionTitle("版本")
        GlasmioGroupedList(Modifier.fillMaxWidth()) {
            GlasmioListRow(title = "当前版本", detail = state.versionName, showTopSeparator = false)
            GlasmioListRow(title = "更新状态", detail = status)
        }
        Spacer(Modifier.height(20.dp))
        GlasmioSectionTitle("更多")
        GlasmioGroupedList(Modifier.fillMaxWidth()) {
            GlasmioListRow(
                title = "支持设备",
                detail = state.supportSummary,
                onClick = { actions.openSupported() },
                showTopSeparator = false,
                showDisclosure = true,
            )
            GlasmioListRow(
                title = "开源许可",
                detail = "第三方组件",
                onClick = { actions.openLicenses() },
                showDisclosure = true,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "本次使用的载荷：${state.payloadVersion.label}",
            style = IosTypography.caption1,
            color = colors.secondaryContent,
        )
    }
}

@Composable
internal fun MonoBlock(text: String, maxHeight: Dp) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .clip(ContinuousRoundedRectangle(16.dp))
            .background(colors.container)
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = text,
            style = IosTypography.caption1.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 17.sp,
            ),
            color = colors.secondaryContent,
        )
    }
}
