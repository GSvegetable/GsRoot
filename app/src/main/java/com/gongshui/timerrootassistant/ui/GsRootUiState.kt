package com.gongshui.timerrootassistant.ui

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
        const val READY = 4
    }
}

/** Destinations in the capsule at the top of the interface. */
enum class GsTab(val label: String, val title: String) {
    Root("root", "GsRoot"),
    Device("设备", "设备"),
    Settings("设置", "设置"),
}

/** Sheets that sit above the tab content. */
enum class GsSheet { Step, Terminal, Log, Supported, DevicePick, Licenses }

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
    /** The version of the running package; empty when it cannot be read. */
    val versionName: String = "",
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
    val deviceFacts: List<Pair<String, String>> = emptyList(),
    /** The rest of the device, shown once the system permission is granted. */
    val deviceFactsExtra: List<Pair<String, String>> = emptyList(),
    /** The user granted the permission that unlocks the extra facts. */
    val deviceDetailsGranted: Boolean = false,
    /** The device profile the app matched, or 未适配. */
    val deviceProfile: String = "未适配",
    /** How many builds that profile carries. */
    val supportedChains: Int = 0,
    /** The model the support catalogue is answering for. */
    val deviceModel: String = "",
    /** The kernel line read from the device. */
    val deviceKernel: String = "",
    /** A short count of the catalogue, for the settings row. */
    val supportSummary: String = "",
    /** The kernel release of the profile the user imported, when there is one. */
    val importedProfile: String = "",
    /** The evidence level of this device, or 未收录. */
    val currentSupport: String = "未收录",
    /** The device picked by hand, or null when matching automatically. */
    val selectedDeviceId: String? = null,
    /** True when the profile comes from the phone rather than the picker. */
    val deviceAuto: Boolean = true,
    val pairingPort: String = "",
    val pairingCode: String = "",
    val connectPort: String = "",
    val toast: String? = null,
    val confirm: GsRootConfirm? = null,
) {
    /** Preparation is complete. */
    val ready: Boolean get() = setupStep >= SetupStep.READY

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

    /** The heading of the open sheet. */
    val sheetTitle: String
        get() = when (sheet) {
            GsSheet.Step -> SetupStep.entries[sheetStep.coerceIn(0, SetupStep.entries.lastIndex)].title
            GsSheet.Terminal -> "Root 终端"
            GsSheet.Log -> "实时日志"
            GsSheet.Supported -> "支持设备"
            GsSheet.DevicePick -> "选择设备"
            GsSheet.Licenses -> "开源许可"
            null -> ""
        }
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
    fun openSupported() {}
    fun openDevicePicker() {}
    fun openLicenses() {}
    fun importProfile() {}
    fun removeProfile() {}
    fun requestDeviceDetails() {}
    fun selectDevice(id: String?) {}
    fun openLink(url: String) {}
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
}
