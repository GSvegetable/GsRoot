package com.gongshui.timerrootassistant.ui

import com.gongshui.timerrootassistant.device.DeviceSection
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.GsPayloadVersion
import com.gongshui.timerrootassistant.root.RootController

/** The four things that have to be true before the chain may run. */
enum class SetupStep(val title: String, val pending: String, val action: String) {
    Wireless("无线调试", "无线调试未开启", "打开系统设置"),
    Pairing("配对码", "配对码未填写", "填写配对码"),
    Service("无线配对", "无线配对未建立", "建立连接"),
    Permission("权限", "权限未授予", "申请权限");

    companion object {
        /** Every step is done; the exploit chain may run. */
        const val Ready = 4
    }
}

/** Destinations in the capsule at the top of the interface. */
enum class GsTab(val label: String, val title: String) {
    Root("root", "GsRoot"),
    Device("设备", "设备"),
    Settings("设置", "设置"),
}

/** Sheets that sit above the tab content. */
enum class GsSheet { Step, Terminal, Log, Risk, Developer }

enum class Appearance(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色"),
}

data class GsRootConfirm(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val destructive: Boolean = false,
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
    val tab: GsTab = GsTab.Root,
    /** The exploit build the flow will deploy. */
    val payloadVersion: GsPayloadVersion = GsPayloadCatalogue.default,
    val sheet: GsSheet? = null,
    /** Which preparation step the open sheet is showing. */
    val sheetStep: Int = 0,
    val setupStep: Int = 0,
    val rootPhase: RootController.Phase = RootController.Phase.IDLE,
    val rootTitle: String = "尚未开始",
    val rootDetail: String = "",
    val rootReady: Boolean = false,
    val needsReboot: Boolean = false,
    val terminalText: String = "",
    val reportText: String = "",
    /** Every group the device page shows. */
    val deviceSections: List<DeviceSection> = emptyList(),
    /** The name this phone answers to. */
    val deviceName: String = "",
    /** Some lines stay unread until the user grants the deeper permissions. */
    val deviceNeedsPermission: Boolean = false,
    val pairingPort: String = "",
    val pairingCode: String = "",
    val connectPort: String = "",
    /** Where the wireless debugging page was found, once it was opened. */
    val wirelessEntry: String = "",
    val toast: String? = null,
    val confirm: GsRootConfirm? = null,
) {
    /** Preparation is complete. */
    val ready: Boolean get() = setupStep >= SetupStep.Ready

    /** The chain is on its way. */
    val running: Boolean
        get() = !rootReady && rootPhase != RootController.Phase.IDLE &&
            rootPhase != RootController.Phase.FAILED

    /** The last attempt left the kernel in a state that needs a reboot. */
    val failed: Boolean
        get() = needsReboot || rootPhase == RootController.Phase.FAILED

    /** How far the chain has come, as a share of its stages. */
    val progress: Float
        get() = when (rootPhase) {
            RootController.Phase.CHECK -> 0.1f
            RootController.Phase.DEPLOY -> 0.3f
            RootController.Phase.SELFCHECK -> 0.5f
            RootController.Phase.EXPLOIT -> 0.8f
            RootController.Phase.ROOTED -> 1f
            else -> 0f
        }

    val nextStep: SetupStep
        get() = SetupStep.entries[setupStep.coerceIn(0, SetupStep.entries.lastIndex)]
}

/**
 * The interface's outbound calls. Implemented by the activity so the
 * composables stay free of Android framework types.
 */
interface GsRootActions {
    fun selectTab(tab: GsTab) {}
    fun selectPayloadVersion(version: GsPayloadVersion) {}
    fun openStep(step: Int) {}
    fun closeSheet() {}
    fun openTerminal() {}
    fun openLog() {}
    fun openRisk() {}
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
    fun checkVersionUpdate() {}
    fun forceRefreshState() {}
    fun setAppearance(value: Appearance) {}
    fun toggleAppearance() {}
    fun dismissConfirm() {}
    fun onPairingPortChange(value: String) {}
    fun onPairingCodeChange(value: String) {}
    fun onConnectPortChange(value: String) {}
    /** Asks for the permissions the deeper device lines need. */
    fun requestDevicePermissions() {}
    /** Reads the device's own account of itself again. */
    fun refreshDeviceInfo() {}
    /** Opens the page that says who builds this. */
    fun openDeveloper() {}
    /** Opens a link outside the app. */
    fun openLink(url: String) {}
    /** Puts a line of text on the clipboard. */
    fun copyToClipboard(text: String) {}
}
