package com.gongshui.timerrootassistant

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.view.PixelCopy
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.os.SystemClock
import android.view.ViewTreeObserver
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.gongshui.timerrootassistant.adb.AdbInvalidPairingCodeException
import com.gongshui.timerrootassistant.adb.AdbMdns
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbPairingClient
import com.gongshui.timerrootassistant.adb.AdbServerStarter
import com.gongshui.timerrootassistant.device.DeviceInspector
import com.gongshui.timerrootassistant.device.DeviceSection
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore
import com.gongshui.timerrootassistant.root.GsPayloadCatalogue
import com.gongshui.timerrootassistant.root.label
import com.gongshui.timerrootassistant.root.GsPayloadVersion
import com.gongshui.timerrootassistant.root.RootController
import com.gongshui.timerrootassistant.ui.Appearance
import com.gongshui.timerrootassistant.ui.GsRootActions
import com.gongshui.timerrootassistant.ui.GsRootApp
import com.gongshui.timerrootassistant.ui.GsRootConfirm
import com.gongshui.timerrootassistant.ui.GsRootUiState
import com.gongshui.timerrootassistant.ui.GsSheet
import com.gongshui.timerrootassistant.ui.GsTab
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
    private val inspectExecutor = Executors.newSingleThreadExecutor()
    private val pairingInProgress = AtomicBoolean(false)
    private val toastHandler = Handler(Looper.getMainLooper())
    /** The snapshot the device page reads: device, kernel, pairing. */
    private val report = StringBuilder()
    /**
     * What happened while the window was open: pairings, permissions and the
     * checks that were asked for.  [report] is rebuilt whenever the device is
     * read again; this history is not.
     */
    private val eventLog = StringBuilder()

    private var appearanceMode by mutableStateOf(Appearance.System)
    private var payloadVersionId by mutableStateOf(GsPayloadCatalogue.VERIFIED_ID)
    private var tab by mutableStateOf(GsTab.Root)
    private var sheet by mutableStateOf<GsSheet?>(null)
    private var sheetStep by mutableStateOf(0)
    private var setupStep by mutableStateOf(0)
    private var toast by mutableStateOf<String?>(null)
    private var confirm by mutableStateOf<GsRootConfirm?>(null)
    private var pairingPort by mutableStateOf("")
    private var pairingCode by mutableStateOf("")
    private var connectPort by mutableStateOf("")
    private var reportText by mutableStateOf("尚未检测。")
    private var deviceSections by mutableStateOf<List<DeviceSection>>(emptyList())
    private var deviceName by mutableStateOf(Build.MODEL)
    private var deviceNeedsPermission by mutableStateOf(false)
    private var adbPort by mutableStateOf<Int?>(null)
    private var pairingDiscovery: AdbMdns? = null
    private var wirelessEntry by mutableStateOf("")
    private var shizukuStatus by mutableStateOf("无线配对：尚未检测")

    private val permissionRequestCode = 1001

    /** The appearance the window was last painted in. */
    private var windowIsDark: Boolean? = null

    /** The deeper device lines need the telephone and the location. */
    private val devicePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        collectDeviceInfo()
    }

    /** The notification the pairing offer needs; the answer only decides the offer. */
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) PairingNotification.post(this)
    }

    /**
     * The pairing window hands the port and the code back here, so the pairing
     * itself still runs in the activity that owns the wireless channel.
     */
    private val pairingReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val port = intent?.getStringExtra(PairingActivity.EXTRA_PORT).orEmpty()
            val code = intent?.getStringExtra(PairingActivity.EXTRA_CODE).orEmpty()
            if (port.isEmpty() || code.isEmpty()) return
            // The code was typed into the notification and it has been used
            // now.  Leaving it in the store would pair the tablet a second
            // time on the next resume, and the second pairing always fails:
            // a pairing code may only be used once.
            getSharedPreferences(PairingInputReceiver.PENDING, MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
            pairingPort = port
            pairingCode = code
            pair()
        }
    }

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
                            "服务授权：用户已允许 GsRoot。"
                        else
                            "服务授权：用户未允许，未执行任何特权操作。",
                    )
                    if (grantResult == PackageManager.PERMISSION_GRANTED && setupStep < SetupStep.Ready) {
                        setupStep = SetupStep.Ready
                    }
                    sheet = null
                    refreshShizukuStatus()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The window can be built again (a rotation, a change of the system
        // appearance).  The snapshot is rebuilt below; what happened before
        // the rebuild is carried over.
        savedInstanceState?.getString(STATE_EVENT_LOG)?.let { eventLog.append(it) }
        val stored = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString("appearance", Appearance.System.name)
        appearanceMode = runCatching { Appearance.valueOf(stored ?: Appearance.System.name) }
            .getOrDefault(Appearance.System)
        ContextCompat.registerReceiver(
            this,
            pairingReceiver,
            IntentFilter(PairingActivity.ACTION_PAIR),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        adbPort = loadAdbPort()
        adbPort?.let { rootController.setPort(it) }
        payloadVersionId = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getInt("payload_version", GsPayloadCatalogue.VERIFIED_ID)
            .let { GsPayloadCatalogue.byId(it).id }
        rootController.setPayloadVersion(GsPayloadCatalogue.byId(payloadVersionId))
        // A tool that is used with one hand does not need the system clock in
        // the way; the window takes the whole screen the way a game does.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // The theme starts in fullscreen before the first frame. Configure
        // transient system-bar behavior once; do not toggle visibility again
        // from onResume/onWindowFocusChanged, which can dispatch new insets
        // and resize the Compose root during the first seconds.
        applyImmersiveLayout()

        setContent {
            val isDark = when (appearanceMode) {
                Appearance.System -> isSystemInDarkTheme()
                Appearance.Light -> false
                Appearance.Dark -> true
            }
            // The platform's own bars and the window behind Compose follow
            // the appearance the user picked, not the system's.
            SideEffect { applyWindowAppearance(isDark) }
            GsRootApp(
                state = GsRootUiState(
                    isDark = isDark,
                    appearance = appearanceMode,
                    versionName = appVersionName(),
                    tab = tab,
                    payloadVersion = GsPayloadCatalogue.byId(payloadVersionId),
                    sheet = sheet,
                    sheetStep = sheetStep,
                    setupStep = setupStep,
                    rootPhase = rootController.phase,
                    rootTitle = rootController.phaseTitle,
                    rootDetail = rootController.phaseDetail,
                    rootReady = rootController.rootReady,
                    needsReboot = rootController.needsReboot,
                    terminalText = rootController.terminalText,
                    reportText = reportText,
                    deviceSections = deviceSections,
                    deviceNeedsPermission = deviceNeedsPermission,
                    deviceName = deviceName,
                    pairingPort = pairingPort,
                    pairingCode = pairingCode,
                    connectPort = connectPort,
                    wirelessEntry = wirelessEntry,
                    toast = toast,
                    confirm = confirm,
                ),
                actions = this,
                captureThemeSnapshot = { onReady -> captureWindow(onReady) },
            )
        }

        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshShizukuStatus()
        runDiagnostics()
        collectDeviceInfo()
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuStatus()
        takePendingPairing()
    }

    /** A code that was typed into the notification while the app was away. */
    private fun takePendingPairing() {
        val prefs = getSharedPreferences(PairingInputReceiver.PENDING, MODE_PRIVATE)
        val port = prefs.getInt(PairingNotification.EXTRA_PORT, -1)
        val code = prefs.getString(PairingNotification.EXTRA_CODE, null).orEmpty()
        if (port !in 1..65535 || code.isEmpty()) return
        prefs.edit().clear().apply()
        pairingPort = port.toString()
        pairingCode = code
        pair()
    }

    /**
     * Fullscreen is declared in the window theme so it is active before the
     * first Compose measure. Only configure transient-bar behavior here;
     * repeatedly hiding bars after focus/resume causes extra inset dispatches.
     */
    private fun applyImmersiveLayout() {
        WindowInsetsControllerCompat(window, window.decorView).systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    /**
     * The window follows the appearance the user picked, not the platform's.
     *
     * The bars are hidden, but they can be pulled down for a moment: their
     * icons and their scrim have to be the light ones on the light
     * appearance.  The window's own background does the same, so the frame
     * before the first pass of Compose never flashes the other appearance.
     */
    private fun applyWindowAppearance(isDark: Boolean) {
        if (windowIsDark == isDark) return
        windowIsDark = isDark
        val background = if (isDark) 0xFF03060A.toInt() else 0xFFEFEDE7.toInt()
        window.setBackgroundDrawable(ColorDrawable(background))
        val bars = WindowInsetsControllerCompat(window, window.decorView)
        bars.isAppearanceLightStatusBars = !isDark
        bars.isAppearanceLightNavigationBars = !isDark
    }

    /**
     * Photographs the window as it stands, for the appearance mask.
     *
     * The mask keeps the old appearance on top while the new one is cut out
     * of it, so the window has to be caught before the colours change.
     * PixelCopy reads the composited surface, which is the only way to keep
     * the glass: a software draw of the view would drop the shaders.
     */
    private fun captureWindow(onReady: (ImageBitmap?) -> Unit) {
        val view = window.decorView
        val width = view.width
        val height = view.height
        if (width <= 0 || height <= 0) {
            onReady(null)
            return
        }
        val bitmap = runCatching {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }.getOrNull()
        if (bitmap == null) {
            onReady(null)
            return
        }
        runCatching {
            PixelCopy.request(
                window,
                bitmap,
                { result ->
                    if (result == PixelCopy.SUCCESS) {
                        onReady(bitmap.asImageBitmap())
                    } else {
                        bitmap.recycle()
                        onReady(null)
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }.onFailure {
            bitmap.recycle()
            onReady(null)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_EVENT_LOG, eventLog.toString())
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        pairingDiscovery?.stop()
        pairingDiscovery = null
        runCatching { unregisterReceiver(pairingReceiver) }
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        pairingExecutor.shutdownNow()
        inspectExecutor.shutdownNow()
        // The root session belongs to the device, not to this window: it is
        // closed with the window so that a rebuilt activity does not leave an
        // orphan behind.
        rootController.close()
        super.onDestroy()
    }

    private fun appVersionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull() ?: "0.6.0"

    private fun appendReportLine(line: String) {
        eventLog.append(line).append('\n')
        // A long session must not carry an unbounded log around; the oldest
        // lines go first, and never in the middle of one.
        if (eventLog.length > MaxEventLogChars) {
            val cut = eventLog.indexOf("\n", eventLog.length - MaxEventLogChars)
            if (cut >= 0) eventLog.delete(0, cut + 1)
        }
        publishReport()
    }

    /** Rebuilds the text the device page shows from the snapshot and the history. */
    private fun publishReport() {
        reportText = buildString {
            append(report)
            if (eventLog.isNotEmpty()) {
                if (isNotEmpty()) append('\n')
                append("[事件流水]\n")
                append(eventLog)
            }
        }.ifEmpty { "尚未检测。" }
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

    private fun advanceTo(step: Int) {
        if (setupStep < step) setupStep = step
        sheet = null
    }

    private fun refreshShizukuStatus() {
        if (!Shizuku.pingBinder()) {
            shizukuStatus = "无线配对：尚未建立。"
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
            shizukuStatus = "无线配对：已建立 · 身份：" + identity +
                " · 应用授权：" + if (permission) "已授权" else "未授权"
            if (permission && setupStep < SetupStep.Ready) {
                setupStep = SetupStep.Ready
            }
        } catch (e: Exception) {
            shizukuStatus = "服务响应异常（" + e.javaClass.simpleName + "）。"
        }
    }

    // ------------------------------------------------------------ navigation

    override fun selectTab(target: GsTab) {
        tab = target
    }

    override fun selectPayloadVersion(version: GsPayloadVersion) {
        payloadVersionId = version.id
        rootController.setPayloadVersion(version)
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit().putInt("payload_version", version.id).apply()
        appendReportLine("已选择载荷：" + version.label + "（" + version.status.label + "）")
    }

    override fun openStep(step: Int) {
        sheetStep = step.coerceIn(0, SetupStep.entries.lastIndex)
        sheet = GsSheet.Step
    }

    override fun closeSheet() {
        sheet = null
    }

    override fun openTerminal() {
        sheet = GsSheet.Terminal
    }

    override fun openLog() {
        sheet = GsSheet.Log
    }

    override fun openRisk() {
        sheet = GsSheet.Risk
    }

    // ----------------------------------------------------------- preparation

    override fun openWirelessSettings() {
        // The system holds its pairing dialog on top of everything, so the code
        // can only be typed from somewhere else.  The notification is that
        // somewhere else: it carries an input of its own, so the code is typed
        // straight into the notification.
        ensureNotificationPermission()
        PairingNotification.post(this, pairingPort.takeIf { it.isNotBlank() }?.toIntOrNull())
        // The page publishes its pairing port; pick it up so the code alone
        // is enough.
        startPairingDiscovery()
        // The page is a fragment the settings app keeps for itself, so where
        // it opens depends on the build.  The launcher asks the system and
        // reports what answered instead of assuming one answer.
        val outcome = WirelessDebuggingLauncher.open(this)
        wirelessEntry = when (outcome.route) {
            WirelessDebuggingLauncher.Route.PAGE -> "入口：无线调试页面"
            WirelessDebuggingLauncher.Route.DEVELOPER_OPTIONS -> "入口：开发者选项 › 调试 › 无线调试"
            WirelessDebuggingLauncher.Route.NONE -> "入口：系统设置未响应"
        }
        appendReportLine("[无线调试入口] " + outcome.detail)
        showToast(
            when (outcome.route) {
                WirelessDebuggingLauncher.Route.PAGE -> "已打开无线调试"
                WirelessDebuggingLauncher.Route.DEVELOPER_OPTIONS -> "无线调试在开发者选项的「调试」分组"
                WirelessDebuggingLauncher.Route.NONE -> "无法打开系统设置"
            },
        )
        advanceTo(1)
    }

    /** Looks for the pairing port the device publishes while the page is open. */
    private fun startPairingDiscovery() {
        if (pairingDiscovery != null) return
        val discovery = AdbMdns(this, AdbMdns.PAIRING_SERVICE) { port ->
            runOnUiThread {
                pairingPort = port.toString()
                PairingNotification.post(this, port)
            }
        }
        pairingDiscovery = discovery
        discovery.start()
    }

    /** Asks for the notification permission the pairing offer needs. */
    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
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
        appendReportLine("开始无线配对：本机端口 " + port + "。配对码不会写入诊断报告。")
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
                    appendReportLine("无线配对握手完成。配对只授权本机 ADB 访问，尚未建立无线连接。")
                    advanceTo(2)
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
            advanceTo(SetupStep.Ready)
            showToast("无线配对已建立")
            return
        }
        if (!pairingInProgress.compareAndSet(false, true)) {
            showToast("请等待当前操作结束")
            return
        }
        val binderLatch = CountDownLatch(1)
        val binderListener = Shizuku.OnBinderReceivedListener { binderLatch.countDown() }
        Shizuku.addBinderReceivedListener(binderListener)
        appendReportLine("无线配对：启动本机服务；目标端口：" + port + "。")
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
                    appendReportLine("无线配对已建立，本机服务在线。")
                    val outputText = result.getOrNull().orEmpty().trim()
                    if (outputText.isNotBlank()) appendReportLine(outputText)
                    rememberAdbPort(port)
                    advanceTo(3)
                    refreshShizukuStatus()
                    showToast("无线配对已建立")
                } else {
                    val error = result.exceptionOrNull()
                    val detail = when (error) {
                        is java.net.ConnectException ->
                            "无法连接本机无线调试端口。请确认无线调试已开启、端口正确。"
                        is java.net.SocketTimeoutException ->
                            "ADB TLS 连接或启动响应超时。请检查无线调试状态后重试。"
                        is java.util.concurrent.TimeoutException ->
                            "启动器已执行，但没有收到服务连接。不要连续重复启动。"
                        else ->
                            "启动失败（" + (error?.javaClass?.simpleName ?: "未知错误") + "）。"
                    }
                    appendReportLine("无线配对失败：" + detail)
                    showToast(detail)
                }
            }
        }
    }

    override fun requestPermission() {
        if (!Shizuku.pingBinder()) {
            showToast("无线配对尚未建立")
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                advanceTo(SetupStep.Ready)
                showToast("已获得授权")
            } else {
                // The flag only says that the service wants to explain itself
                // once more.  It is not a refusal: not asking again left the
                // app without a way to get the permission at all.
                if (Shizuku.shouldShowRequestPermissionRationale()) {
                    showToast("再次请求授权：系统会先说明用途")
                }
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
            title = "获取 Root？",
            message = "将在本机运行 V19.1 利用链，过程中会关闭 SELinux 强制并停用 vivo 反 root 探针，重启后自动恢复。",
            confirmLabel = "开始执行",
            onConfirm = { rootController.start(port) },
        )
    }

    override fun stopRoot() {
        rootController.stopSession()
    }

    override fun rebootDevice() {
        // Rebooting ends the root session, and there is no way back from it
        // without the device coming up again.  It asks first.
        confirm = GsRootConfirm(
            title = "重启设备？",
            message = "内存态的临时 Root 会随之结束。设备回来之后需要重新走一遍准备步骤。",
            confirmLabel = "重启",
            onConfirm = {
                rootController.rebootDevice()
                showToast("已下发重启指令")
            },
        )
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
                tab = GsTab.Device
                showToast("检查完成，结果在诊断报告里")
            }
        }
    }

    override fun checkVersionUpdate() {
        val armed = GsPayloadCatalogue.byId(payloadVersionId)
        val latest = GsPayloadCatalogue.versions.lastOrNull()
        val message = when {
            latest == null -> "目录中没有可用的构建。"
            latest.id == armed.id -> "已是目录中最新的构建：${armed.label}"
            else -> "目录中有更新的构建：${latest.label}，当前 ${armed.label}"
        }
        showToast(message)
    }

    override fun forceRefreshState() {
        runDiagnostics()
        refreshShizukuStatus()
        // The wave is the feedback; the note lands once the wave has passed.
        toastHandler.postDelayed({ showToast("状态已刷新") }, 760)
    }

    override fun shareReport() {
        val text = reportText.ifBlank { "请先运行检测。" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "GsRoot 诊断报告")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "分享诊断报告"))
    }

    // ------------------------------------------------------------------ misc

    override fun setAppearance(value: Appearance) {
        appearanceMode = value
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString("appearance", value.name)
            .apply()
    }

    override fun toggleAppearance() {
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val currentDark = when (appearanceMode) {
            Appearance.System -> systemDark
            Appearance.Light -> false
            Appearance.Dark -> true
        }
        setAppearance(if (currentDark) Appearance.Light else Appearance.Dark)
    }

    override fun dismissConfirm() {
        confirm = null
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

    /**
     * Reads the device's own account of itself.
     *
     * The walk touches the file system and a few system services, so it runs
     * off the main thread and publishes what it found.
     */
    private fun collectDeviceInfo() {
        deviceNeedsPermission = DeviceInspector.missingPermissions(this).isNotEmpty()
        inspectExecutor.execute {
            val name = runCatching { DeviceInspector.deviceName(this) }.getOrDefault(Build.MODEL)
            val sections = runCatching { DeviceInspector.collect(this) }.getOrDefault(emptyList())
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                deviceName = name
                deviceSections = sections
                runDiagnostics()
            }
        }
    }

    override fun requestDevicePermissions() {
        devicePermissionLauncher.launch(DeviceInspector.wantedPermissions)
    }

    override fun refreshDeviceInfo() {
        collectDeviceInfo()
        showToast("正在重新采集设备信息")
    }

    override fun openDeveloper() {
        sheet = GsSheet.Developer
    }

    override fun openLink(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        runCatching { startActivity(intent) }
            .onFailure { showToast("没有可以打开该链接的应用") }
    }

    override fun copyToClipboard(text: String) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("GsRoot", text))
        showToast("已复制 " + text)
    }

    private fun runDiagnostics() {
        report.setLength(0)
        // The snapshot is rebuilt in place; the history above is left alone.
        fun line(text: String) {
            report.append(text).append('\n')
        }
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        line("GsRoot " + appVersionName())
        line("检测时间：" + stamp)
        line("")
        line("[设备]")
        line("制造商：" + Build.MANUFACTURER)
        line("品牌：" + Build.BRAND)
        line("型号：" + Build.MODEL)
        line("设备代号：" + Build.DEVICE)
        line("Android：" + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
        line("构建指纹：" + Build.FINGERPRINT)
        line("安全补丁：" + Build.VERSION.SECURITY_PATCH)
        line("")
        line("[内核]")
        line("内核版本：" + readProperty("os.version"))
        line("")
        line("[无线配对]")
        line(shizukuStatus)
        line("注意：UID 2000 是 ADB Shell，不是 Root。")
        line("")
        line("[适配提示]")
        val target = listOf(Build.MODEL, Build.DEVICE, Build.PRODUCT, Build.FINGERPRINT)
            .any { it.contains("iPA2453", true) || it.contains("DPD2345", true) }
        line(
            if (target) "设备标识中发现目标型号线索；仍需核对完整构建指纹与内核版本。"
            else "当前公开设备标识未直接匹配目标型号；不能据此判断是否兼容。",
        )
        line("本检测只读取公开设备属性与无线配对状态，不修改系统。")

        if (deviceSections.isNotEmpty()) {
            line("")
            line("[设备信息]")
            deviceSections.forEach { section ->
                line("— " + section.title)
                section.rows.forEach { row ->
                    line(row.label + "：" + row.value)
                }
            }
        }
        publishReport()
    }

    private fun readProperty(name: String): String =
        try {
            System.getProperty(name) ?: "不可用"
        } catch (_: Exception) {
            "不可用"
        }

    companion object {
        private const val PREFS_NAME = "gsroot_preferences"
        /** How much of the event history a window carries. */
        private const val MaxEventLogChars = 24_000
        private const val STATE_EVENT_LOG = "event_log"
    }
}
