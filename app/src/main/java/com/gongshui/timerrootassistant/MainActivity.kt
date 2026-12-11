package com.gongshui.timerrootassistant

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gongshui.timerrootassistant.adb.AdbInvalidPairingCodeException
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbPairingClient
import com.gongshui.timerrootassistant.adb.AdbServerStarter
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore
import com.gongshui.timerrootassistant.root.RootController
import com.gongshui.timerrootassistant.ui.Appearance
import com.gongshui.timerrootassistant.ui.GhostAction
import com.gongshui.timerrootassistant.ui.GsRootActions
import com.gongshui.timerrootassistant.ui.GsRootApp
import com.gongshui.timerrootassistant.ui.GsRootConfirm
import com.gongshui.timerrootassistant.ui.GsRootMode
import com.gongshui.timerrootassistant.ui.GsRootPanel
import com.gongshui.timerrootassistant.ui.GsRootUiState
import com.gongshui.timerrootassistant.ui.SetupStep
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * GsRoot: the Android front end of the V19.1 exploit chain for the vivo iQOO
 * Pad 2 (iPA2453 / DPD2345).
 *
 * The activity owns every device side call; the interface lives in the ui
 * package and only reads the snapshot this class publishes.
 */
class MainActivity : ComponentActivity(), GsRootActions {

    private val rootController by lazy { RootController(this) }
    private val pairingExecutor = Executors.newSingleThreadExecutor()
    private val pairingInProgress = AtomicBoolean(false)
    private val toastHandler = Handler(Looper.getMainLooper())
    private val report = StringBuilder()

    private var appearanceMode by mutableStateOf(Appearance.System)
    private var setupStep by mutableStateOf(0)
    private var mode by mutableStateOf(GsRootMode.Home)
    private var panel by mutableStateOf<GsRootPanel?>(null)
    private var toast by mutableStateOf<String?>(null)
    private var confirm by mutableStateOf<GsRootConfirm?>(null)
    private var pairingPort by mutableStateOf("")
    private var pairingCode by mutableStateOf("")
    private var connectPort by mutableStateOf("")
    private var reportText by mutableStateOf("尚未检测。")
    private var deviceFacts by mutableStateOf<List<Pair<String, String>>>(emptyList())
    private var adbPort by mutableStateOf<Int?>(null)
    private var shizukuStatus by mutableStateOf("Shizuku：尚未检测")

    private val permissionRequestCode = 1001

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { refreshShizukuStatus() }
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { refreshShizukuStatus() }
    }
    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == permissionRequestCode) {
                runOnUiThread {
                    appendReportLine(
                        if (grantResult == PackageManager.PERMISSION_GRANTED)
                            "Shizuku 授权：用户已允许 GsRoot。"
                        else
                            "Shizuku 授权：用户未允许，未执行任何特权操作。",
                    )
                    if (grantResult == PackageManager.PERMISSION_GRANTED && setupStep < SetupStep.Ready) {
                        setupStep = SetupStep.Ready
                    }
                    refreshShizukuStatus()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val stored = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString("appearance", Appearance.System.name)
        appearanceMode = runCatching { Appearance.valueOf(stored ?: Appearance.System.name) }
            .getOrDefault(Appearance.System)
        adbPort = loadAdbPort()
        adbPort?.let { rootController.setPort(it) }

        setContent {
            val isDark = when (appearanceMode) {
                Appearance.System -> isSystemInDarkTheme()
                Appearance.Light -> false
                Appearance.Dark -> true
            }
            GsRootApp(
                state = GsRootUiState(
                    isDark = isDark,
                    appearance = appearanceMode,
                    versionName = appVersionName(),
                    setupStep = setupStep,
                    mode = effectiveMode(),
                    rootPhase = rootController.phase,
                    rootTitle = rootController.phaseTitle,
                    rootDetail = rootController.phaseDetail,
                    rootReady = rootController.rootReady,
                    needsReboot = rootController.needsReboot,
                    terminalText = rootController.terminalText,
                    reportText = reportText,
                    deviceFacts = deviceFacts,
                    pairingPort = pairingPort,
                    pairingCode = pairingCode,
                    connectPort = connectPort,
                    panel = panel,
                    toast = toast,
                    confirm = confirm,
                ),
                actions = this,
            )
        }

        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshShizukuStatus()
        runDiagnostics()
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuStatus()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        pairingExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun effectiveMode(): GsRootMode = when {
        rootController.needsReboot && mode != GsRootMode.Terminal -> GsRootMode.Failure
        rootController.rootReady && mode == GsRootMode.Running -> GsRootMode.Home
        rootController.phase == RootController.Phase.FAILED && mode == GsRootMode.Running -> GsRootMode.Failure
        else -> mode
    }

    private fun appVersionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull() ?: "0.6.0"

    private fun appendReportLine(line: String) {
        report.append(line).append('\n')
        reportText = report.toString()
    }

    private fun showToast(message: String) {
        toast = message
        toastHandler.removeCallbacks(clearToast)
        toastHandler.postDelayed(clearToast, 2200)
    }

    private val clearToast = Runnable { toast = null }

    private fun loadAdbPort(): Int? {
        val stored = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt("adb_port", -1)
        return if (stored in 1..65535) stored else null
    }

    private fun rememberAdbPort(port: Int) {
        adbPort = port
        rootController.setPort(port)
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putInt("adb_port", port).apply()
    }

    private fun refreshShizukuStatus() {
        if (!Shizuku.pingBinder()) {
            shizukuStatus = "内置 Shizuku 服务：尚未启动或连接不可用。"
            return
        }
        try {
            val permission = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            val identity = if (!permission) {
                "尚未授权"
            } else {
                when (val uid = Shizuku.getUid()) {
                    0 -> "UID 0（Root 后端）"
                    2000 -> "UID 2000（ADB Shell 后端）"
                    else -> "UID " + uid + "（其他身份）"
                }
            }
            shizukuStatus = "服务在线 · 运行身份：" + identity +
                " · 本应用授权：" + if (permission) "已授权" else "尚未授权"
            if (permission && setupStep < SetupStep.Ready) {
                setupStep = SetupStep.Ready
            }
        } catch (e: Exception) {
            shizukuStatus = "服务响应异常（" + e.javaClass.simpleName + "）。"
        }
    }

    // ------------------------------------------------------------ preparation

    override fun openWirelessSettings() {
        // Prefer the OEM's dedicated wireless-debugging page. Android does not
        // expose a supported API for scrolling or tapping inside Settings.
        val direct = Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS")
        if (runCatching { startActivity(direct) }.isSuccess) {
            if (setupStep < 1) setupStep = 1
            return
        }
        if (runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }.isSuccess
        ) {
            showToast("请在开发者选项中找到「无线调试」")
        } else {
            showToast("无法直接打开设置，请搜索「无线调试」")
        }
        if (setupStep < 1) setupStep = 1
    }

    override fun pair() {
        val port = pairingPort.trim().toIntOrNull()
        val code = pairingCode.trim()
        if (port == null || port !in 1..65535) {
            showToast("请输入 1–65535 之间的配对端口")
            return
        }
        if (!code.matches(Regex("[0-9]{6}"))) {
            showToast("请输入系统页面显示的 6 位数字配对码")
            return
        }
        if (!pairingInProgress.compareAndSet(false, true)) {
            showToast("请等待当前配对操作结束")
            return
        }
        appendReportLine("开始无线调试配对：本机端口 " + port + "。配对码不会写入诊断报告。")
        pairingExecutor.execute {
            val result = runCatching {
                val keyStore = PreferenceAdbKeyStore(getSharedPreferences("adb_pairing_keys", MODE_PRIVATE))
                val key = AdbKey(keyStore, "GsRoot")
                AdbPairingClient("127.0.0.1", port, code, key).use { client ->
                    check(client.start()) { "ADB pairing protocol did not complete" }
                }
            }
            runOnUiThread {
                pairingInProgress.set(false)
                if (isFinishing || isDestroyed) return@runOnUiThread
                val error = result.exceptionOrNull()
                if (result.isSuccess) {
                    appendReportLine("无线调试配对成功。只完成 ADB 配对，不代表 Shizuku Server 已启动。")
                    if (setupStep < 2) setupStep = 2
                    mode = GsRootMode.Home
                    showToast("配对成功")
                } else {
                    val reason = when (error) {
                        is AdbInvalidPairingCodeException -> "配对码不正确，请返回系统页面重新确认。"
                        is java.net.ConnectException -> "无法连接本机配对端口，请确认配对页面仍打开且端口正确。"
                        is java.net.SocketTimeoutException -> "配对连接超时，请确认系统配对页面仍处于等待状态。"
                        else -> "配对失败（" + (error?.javaClass?.simpleName ?: "未知错误") + "）。"
                    }
                    appendReportLine("无线调试配对失败：" + reason)
                    showToast(reason)
                }
            }
        }
    }

    override fun startService() {
        val port = connectPort.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            showToast("请输入无线调试主页面的端口")
            return
        }
        if (Shizuku.pingBinder()) {
            if (setupStep < SetupStep.Ready) setupStep = SetupStep.Ready
            showToast("Shizuku 已在线")
            return
        }
        if (!pairingInProgress.compareAndSet(false, true)) {
            showToast("请等待当前操作结束")
            return
        }
        val binderLatch = CountDownLatch(1)
        val binderListener = Shizuku.OnBinderReceivedListener { binderLatch.countDown() }
        Shizuku.addBinderReceivedListener(binderListener)
        appendReportLine("用户已确认通过本机 ADB TLS 连接启动 Shizuku；目标端口：" + port + "。")
        pairingExecutor.execute {
            val result = runCatching {
                val output = AdbServerStarter(this).start(port)
                if (!Shizuku.pingBinder() && !binderLatch.await(20, TimeUnit.SECONDS)) {
                    throw java.util.concurrent.TimeoutException(
                        "Shizuku Binder was not received within 20 seconds",
                    )
                }
                check(Shizuku.pingBinder()) { "Shizuku Binder is not available" }
                output
            }
            runOnUiThread {
                pairingInProgress.set(false)
                Shizuku.removeBinderReceivedListener(binderListener)
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (result.isSuccess) {
                    appendReportLine("Shizuku Server 已通过 ADB Shell 启动，Binder 已连接。")
                    val outputText = result.getOrNull().orEmpty().trim()
                    if (outputText.isNotBlank()) appendReportLine(outputText)
                    rememberAdbPort(port)
                    if (setupStep < 3) setupStep = 3
                    mode = GsRootMode.Home
                    refreshShizukuStatus()
                    showToast("Shizuku 已启动")
                } else {
                    val error = result.exceptionOrNull()
                    val detail = when (error) {
                        is java.net.ConnectException ->
                            "无法连接本机无线调试端口。请确认无线调试已开启、端口正确。"
                        is java.net.SocketTimeoutException ->
                            "ADB TLS 连接或启动响应超时。请检查无线调试状态后重试。"
                        is java.util.concurrent.TimeoutException ->
                            "启动器已执行，但没有收到 Shizuku Binder。不要连续重复启动。"
                        else ->
                            "启动失败（" + (error?.javaClass?.simpleName ?: "未知错误") + "）。"
                    }
                    appendReportLine("Shizuku 启动失败：" + detail)
                    showToast(detail)
                }
            }
        }
    }

    override fun requestPermission() {
        if (!Shizuku.pingBinder()) {
            showToast("Shizuku 尚未连接，请先完成配对与启动")
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                if (setupStep < SetupStep.Ready) setupStep = SetupStep.Ready
                showToast("已获得授权")
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                showToast("你此前拒绝了授权请求，再次请求会显示确认界面")
            } else {
                Shizuku.requestPermission(permissionRequestCode)
            }
        } catch (e: Exception) {
            showToast("授权请求失败：" + e.javaClass.simpleName)
        }
    }

    // ------------------------------------------------------------- root flow

    override fun startRoot() {
        if (rootController.rootReady) {
            showToast("已获得 Root 权限")
            return
        }
        if (rootController.busy) {
            showToast("等待当前操作结束后再试")
            return
        }
        if (rootController.needsReboot) {
            showToast("上次运行残留需重启清理的内核状态")
            return
        }
        val port = adbPort
        if (port == null) {
            showToast("先完成无线调试配对并填入连接端口")
            return
        }
        confirm = GsRootConfirm(
            title = "确认执行 Root 利用链",
            message = "· 适用目标：iQOO Pad 2（iPA2453）。\n" +
                "· 以 ADB Shell（uid 2000）执行，无线调试需保持连接。\n" +
                "· 将 SELinux 切至 permissive，停用 vivo 反 root 探针；重启后恢复。\n" +
                "· 成功为内存态临时 Root，不含完整 capability、KernelSU 集成与重启持久化。\n" +
                "· 失败可能残留失效节点或内核临时状态，需重启后继续；勿连续执行。",
            confirmLabel = "开始执行",
            onConfirm = {
                mode = GsRootMode.Running
                rootController.start(port)
            },
        )
    }

    override fun stopRoot() {
        rootController.stopSession()
        mode = GsRootMode.Home
    }

    override fun rebootDevice() {
        rootController.rebootDevice()
        showToast("已下发重启指令")
    }

    override fun sendCommand(command: String) {
        rootController.sendInput(command)
    }

    override fun checkRootChannel() {
        if (!pairingInProgress.compareAndSet(false, true)) {
            showToast("请等待当前操作结束")
            return
        }
        appendReportLine("")
        appendReportLine("[现有 Root 通道检查]")
        appendReportLine("正在进行只读检查；不会尝试获取 Root 或修改系统。")
        pairingExecutor.execute {
            val lines = runCatching {
                val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
                val finished = process.waitFor(8, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    listOf(
                        "su 检查超时（8 秒），已停止本次检查。",
                        "结论：未确认可用的 UID 0 su 通道。",
                    )
                } else {
                    val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
                    val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
                    val exitCode = process.exitValue()
                    buildList {
                        add("su 退出码：" + exitCode)
                        if (stdout.isNotBlank()) add("su 输出：" + stdout)
                        if (stderr.isNotBlank()) add("su 错误：" + stderr)
                        val rootAvailable = exitCode == 0 &&
                            Regex("(^|\\s)uid=0([(:]|\\s|$)").containsMatchIn(stdout)
                        add(
                            if (rootAvailable) "结论：检测到可用的 UID 0 su 通道。"
                            else "结论：未确认可用的 UID 0 su 通道。",
                        )
                    }
                }
            }.getOrElse {
                listOf(
                    "无法调用 su：" + it.javaClass.simpleName + "。",
                    "结论：未确认可用的 UID 0 su 通道。",
                )
            }
            runOnUiThread {
                pairingInProgress.set(false)
                if (isFinishing || isDestroyed) return@runOnUiThread
                lines.forEach { appendReportLine(it) }
                appendReportLine("本检查仅验证现有 su 通道，不会尝试获取 Root 权限。")
                panel = GsRootPanel.Diagnostics
            }
        }
    }

    override fun showRebootNote() {
        showToast("重启设备后重新打开 GsRoot")
    }

    override fun shareReport() {
        val text = report.toString().ifBlank { "请先运行检测。" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "GsRoot 诊断报告")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "分享诊断报告"))
    }

    // ---------------------------------------------------------------- panels

    override fun togglePanel(target: GsRootPanel) {
        panel = if (panel == target) null else target
    }

    override fun dismissPanel() {
        panel = null
    }

    override fun focusStep(step: Int) {
        setupStep = step.coerceIn(0, SetupStep.Ready)
        mode = GsRootMode.Setup
        panel = null
    }

    override fun setAppearance(value: Appearance) {
        appearanceMode = value
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString("appearance", value.name)
            .apply()
    }

    override fun dismissConfirm() {
        confirm = null
    }

    override fun ghost(action: GhostAction) {
        when (action) {
            GhostAction.Report -> panel = GsRootPanel.Diagnostics
            GhostAction.Reboot -> showRebootNote()
        }
    }

    override fun openSetup() {
        mode = GsRootMode.Setup
    }

    override fun openTerminal() {
        mode = GsRootMode.Terminal
    }

    override fun openFailure() {
        mode = GsRootMode.Failure
    }

    override fun backHome() {
        mode = GsRootMode.Home
    }

    override fun onPairingPortChange(value: String) {
        pairingPort = value.filter { it.isDigit() }.take(5)
    }

    override fun onPairingCodeChange(value: String) {
        pairingCode = value.filter { it.isDigit() }.take(6)
    }

    override fun onConnectPortChange(value: String) {
        connectPort = value.filter { it.isDigit() }.take(5)
    }

    // ------------------------------------------------------------ diagnostics

    private fun runDiagnostics() {
        report.setLength(0)
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        appendReportLine("GsRoot " + appVersionName())
        appendReportLine("检测时间：" + stamp)
        appendReportLine("")
        appendReportLine("[设备]")
        appendReportLine("制造商：" + Build.MANUFACTURER)
        appendReportLine("品牌：" + Build.BRAND)
        appendReportLine("型号：" + Build.MODEL)
        appendReportLine("设备代号：" + Build.DEVICE)
        appendReportLine("Android：" + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
        appendReportLine("构建指纹：" + Build.FINGERPRINT)
        appendReportLine("安全补丁：" + Build.VERSION.SECURITY_PATCH)
        appendReportLine("")
        appendReportLine("[内核]")
        appendReportLine("内核版本：" + readProperty("os.version"))
        appendReportLine("")
        appendReportLine("[Shizuku]")
        appendReportLine(shizukuStatus)
        appendReportLine("注意：UID 2000 是 ADB Shell，不是 Root。")
        appendReportLine("")
        appendReportLine("[适配提示]")
        val target = listOf(Build.MODEL, Build.DEVICE, Build.PRODUCT, Build.FINGERPRINT)
            .any { it.contains("iPA2453", true) || it.contains("DPD2345", true) }
        appendReportLine(
            if (target) "设备标识中发现目标型号线索；仍需核对完整构建指纹与内核版本。"
            else "当前公开设备标识未直接匹配目标型号；不能据此判断是否兼容。",
        )
        appendReportLine("本检测只读取公开设备属性与 Shizuku 状态，不修改系统。")

        deviceFacts = listOf(
            "型号" to (Build.MODEL + " · " + Build.DEVICE),
            "系统" to (Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT),
            "内核" to readProperty("os.version"),
            "安全补丁" to Build.VERSION.SECURITY_PATCH,
            "适配" to if (target) "已匹配 V19.1" else "未匹配目标型号",
        )
    }

    private fun readProperty(name: String): String =
        try {
            System.getProperty(name) ?: "不可用"
        } catch (_: Exception) {
            "不可用"
        }

    private fun copyReport() {
        val text = report.toString().ifBlank { "请先运行检测。" }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("GsRoot 关键诊断报告", text))
    }

    companion object {
        private const val PREFS_NAME = "gsroot_preferences"
    }
}
