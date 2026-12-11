package com.gongshui.timerrootassistant.ui

import com.gongshui.timerrootassistant.root.RootController

/** The four preparation steps shown in the status island. */
enum class SetupStep(val title: String) {
    Wireless("打开无线调试"),
    Pairing("配对无线调试"),
    Service("启动内置 Shizuku"),
    Permission("授予 GsRoot 权限");

    companion object {
        /** Every step is done; the exploit chain may run. */
        const val Ready = 4
    }
}

/** What the centre body shows. */
enum class GsRootMode { Home, Setup, Running, Terminal, Failure }

/** The bottom dock panels. */
enum class GsRootPanel { Device, Diagnostics, Appearance, More }

/** Light or dark, or follow the system. */
enum class Appearance { System, Light, Dark }

/** The single secondary action under the headline. */
enum class GhostAction { Report, Reboot }

enum class IslandTone { Idle, Ready, Running, Failed }

data class IslandStatus(val tone: IslandTone, val text: String)

data class HeadlineCopy(
    val title: String,
    val subtitle: String,
    val chips: List<String> = emptyList(),
    val ghost: GhostAction? = null,
    val ghostLabel: String = "",
)

data class GsRootConfirm(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit,
)

/**
 * Everything the interface needs to draw itself. The activity owns the real
 * state; this is the immutable snapshot the composables read.
 */
data class GsRootUiState(
    val isDark: Boolean = false,
    val appearance: Appearance = Appearance.System,
    val versionName: String = "0.6.0",
    val setupStep: Int = 0,
    val mode: GsRootMode = GsRootMode.Home,
    val rootPhase: RootController.Phase = RootController.Phase.IDLE,
    val rootTitle: String = "尚未开始",
    val rootDetail: String = "",
    val rootReady: Boolean = false,
    val needsReboot: Boolean = false,
    val terminalText: String = "",
    val reportText: String = "",
    val deviceFacts: List<Pair<String, String>> = emptyList(),
    val pairingPort: String = "",
    val pairingCode: String = "",
    val connectPort: String = "",
    val panel: GsRootPanel? = null,
    val toast: String? = null,
    val confirm: GsRootConfirm? = null,
) {
    val setupDone: Boolean get() = setupStep >= SetupStep.Ready

    val running: Boolean
        get() = mode == GsRootMode.Running ||
            rootPhase == RootController.Phase.EXPLOIT ||
            rootPhase == RootController.Phase.CHECK ||
            rootPhase == RootController.Phase.DEPLOY ||
            rootPhase == RootController.Phase.SELFCHECK

    fun islandStatus(): IslandStatus = when {
        running -> IslandStatus(IslandTone.Running, "正在执行利用链")
        rootReady -> IslandStatus(IslandTone.Ready, "已获得临时 Root")
        needsReboot -> IslandStatus(IslandTone.Failed, "未成功 · 需要重启")
        setupDone -> IslandStatus(IslandTone.Ready, "Shizuku 在线 · 已就绪")
        else -> IslandStatus(IslandTone.Idle, "未连接 · 还差 " + (SetupStep.Ready - setupStep) + " 步")
    }

    fun headlineCopy(): HeadlineCopy = when {
        rootReady -> HeadlineCopy(
            title = "已获得临时 Root",
            subtitle = "uid=0 · 内存态 · 重启后失效",
            chips = listOf("uid=0", "SELinux permissive", "capability 受限", "重启失效"),
            ghost = GhostAction.Report,
            ghostLabel = "查看本次报告",
        )

        needsReboot -> HeadlineCopy(
            title = "本次没有成功",
            subtitle = "设备需要重启后才能再次尝试。",
            ghost = GhostAction.Reboot,
            ghostLabel = "重启说明",
        )

        running -> HeadlineCopy(
            title = "正在获取 Root",
            subtitle = "V19.1 · iQOO Pad 2 · 全程约 30 秒",
        )

        setupDone -> HeadlineCopy(
            title = "已准备就绪",
            subtitle = "V19.1 · 仅适配 iQOO Pad 2（iPA2453）",
        )

        else -> HeadlineCopy(
            title = "还差 " + (SetupStep.Ready - setupStep) + " 步就能获取 Root",
            subtitle = "下一步：" + SetupStep.entries[setupStep.coerceIn(0, SetupStep.entries.lastIndex)].title,
        )
    }
}

/**
 * The interface's outbound calls. Implemented by the activity so the
 * composables stay free of Android framework types.
 */
interface GsRootActions {
    fun openWirelessSettings() {}
    fun pair() {}
    fun startService() {}
    fun requestPermission() {}
    fun startRoot() {}
    fun stopRoot() {}
    fun rebootDevice() {}
    fun sendCommand(command: String) {}
    fun shareReport() {}
    fun checkRootChannel() {}
    fun showRebootNote() {}
    fun togglePanel(panel: GsRootPanel) {}
    fun dismissPanel() {}
    fun focusStep(step: Int) {}
    fun setAppearance(appearance: Appearance) {}
    fun dismissConfirm() {}
    fun ghost(action: GhostAction) {}
    fun openSetup() {}
    fun openTerminal() {}
    fun openFailure() {}
    fun backHome() {}
    fun onPairingPortChange(value: String) {}
    fun onPairingCodeChange(value: String) {}
    fun onConnectPortChange(value: String) {}
}
