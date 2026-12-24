package com.gongshui.timerrootassistant

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.content.IntentFilter
import android.content.SharedPreferences
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.gongshui.timerrootassistant.adb.AdbInvalidPairingCodeException
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbPairingClient
import com.gongshui.timerrootassistant.adb.AdbServerStarter
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore
import com.gongshui.timerrootassistant.root.GsDeviceCatalogue
import com.gongshui.timerrootassistant.root.GsDeviceChoices
import com.gongshui.timerrootassistant.root.GsGhostLockCatalogue
import com.gongshui.timerrootassistant.root.GsImportedProfile
import com.gongshui.timerrootassistant.root.GsDeviceProfile
import com.gongshui.timerrootassistant.root.GsSupportCatalogue
import com.gongshui.timerrootassistant.root.GsSupportEntry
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
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * GsRoot: the Android front end of a device profile's exploit chain.
 *
 * The activity does not know which device the chain belongs to.  It matches a
 * [GsDeviceProfile] from the identity the system publishes, and the executor
 * checks the same profile again over ADB before anything is deployed.
 *
 * The activity owns every device side call; the interface lives in the ui
 * package and only reads the snapshot this class publishes.
 */
class MainActivity : ComponentActivity(), GsRootActions {

    private val rootController by lazy { RootController(this) }
    private val pairingExecutor = Executors.newSingleThreadExecutor()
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
    private var deviceFacts by mutableStateOf<List<Pair<String, String>>>(emptyList())
    /** The profile the current device matched, if any. */
    private var deviceProfile by mutableStateOf<GsDeviceProfile?>(null)
    /** The kernel release of the profile the user imported, when there is one. */
    private var importedProfileReleaseCache: String? = null
    /** Whether the imported profile has been looked for already. */
    private var importedProfileKnown = false
    /** The device picked by hand, or null for automatic matching. */
    private var selectedDeviceId by mutableStateOf<String?>(null)
    /** The support catalogue entry for this device, if it is known. */
    private var supportEntry by mutableStateOf<GsSupportEntry?>(null)
    private var adbPort by mutableStateOf<Int?>(null)
    private var shizukuStatus by mutableStateOf("无线配对：尚未检测")
    /** The extra facts the system publishes only to a permitted app. */
    private var deviceFactsExtra by mutableStateOf<List<Pair<String, String>>>(emptyList())
    /** True once the user grants the permission that unlocks them. */
    private var deviceDetailsGranted by mutableStateOf(false)

    private val permissionRequestCode = 1001

    /** The opening work, delayed so the first frames belong to the animation. */
    private val startupRunnable = Runnable { startUp() }

    /** The note that lands once the refresh wave has passed. */
    private val refreshToastRunnable = Runnable { showToast("状态已刷新") }

    /** The listener that waits for the service while it is being started. */
    private var serviceBinderListener: Shizuku.OnBinderReceivedListener? = null

    /** The system page shows exactly six digits. */
    private val pairingCodePattern = Regex("[0-9]{6}")

    private val prefs: SharedPreferences
        get() = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

    /** The notification the pairing offer needs; the answer only decides the offer. */
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) PairingNotification.post(this)
    }

    /** The system dialog that unlocks the serial and the other guarded facts. */
    private val deviceDetailPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        refreshDeviceDetails()
    }

    /**
     * The file the user picked for a kernel profile.
     *
     * The picker is the system one, so the app never asks for a storage
     * permission: the user hands over exactly one file, and only that file.
     */
    private val profilePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onProfilePicked(uri)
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
                    if (grantResult == PackageManager.PERMISSION_GRANTED && setupStep < SetupStep.READY) {
                        setupStep = SetupStep.READY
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
        appearanceMode = prefs.getString("appearance", null)
            ?.let { stored -> runCatching { Appearance.valueOf(stored) }.getOrNull() }
            ?: Appearance.System
        ContextCompat.registerReceiver(
            this,
            pairingReceiver,
            IntentFilter(PairingActivity.ACTION_PAIR),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        adbPort = loadAdbPort()
        adbPort?.let { rootController.setPort(it) }
        // The profile is matched from the device's own identity.  The
        // executor checks the same profile again over ADB before it deploys
        // anything, but the interface already knows whether this is a
        // supported device.
        // A hand-picked device overrides the automatic match; the chain still
        // checks the kernel before it runs anything.
        selectedDeviceId = prefs.getString("selected_device", "")?.takeIf { it.isNotBlank() }
        deviceProfile = matchDeviceProfile()
        rootController.setDeviceProfile(deviceProfile)
        supportEntry = GsSupportCatalogue.match(
            model = Build.MODEL,
            device = Build.DEVICE,
            fingerprint = Build.FINGERPRINT,
            buildId = Build.ID,
            kernel = System.getProperty("os.version").orEmpty(),
        )
        val payload = resolvePayloadVersion(
            profile = deviceProfile,
            wanted = prefs.getInt("payload_version", GsPayloadCatalogue.VERIFIED_ID),
        )
        payloadVersionId = payload.id
        rootController.setPayloadVersion(payload)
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
            GsRootApp(
                state = uiState(isDark = isDark),
                actions = this,
                captureThemeSnapshot = { onReady -> captureWindow(onReady) },
            )
        }

        // Binder calls and the device read are slow enough to hold the window
        // on its background before the opening is ever drawn.  The animation
        // takes the first frames; the device is read once it is under way.
        window.decorView.postDelayed(startupRunnable, 600)
    }

    private fun startUp() {
        if (isFinishing || isDestroyed) return
        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshShizukuStatus()
        runDiagnostics()
        refreshDeviceDetails()
    }

    /** The snapshot the interface draws itself from. */
    private fun uiState(isDark: Boolean): GsRootUiState = GsRootUiState(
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
        deviceFacts = deviceFacts,
        deviceFactsExtra = deviceFactsExtra,
        deviceDetailsGranted = deviceDetailsGranted,
        deviceProfile = deviceLabel(),
        supportedChains = deviceProfile?.versions?.size ?: 0,
        deviceModel = Build.MODEL,
        deviceKernel = System.getProperty("os.version").orEmpty(),
        supportSummary = GsSupportCatalogue.summary(),
        importedProfile = importedProfileRelease().orEmpty(),
        currentSupport = currentSupportLabel(),
        selectedDeviceId = selectedDeviceId,
        deviceAuto = selectedDeviceId == null,
        pairingPort = pairingPort,
        pairingCode = pairingCode,
        connectPort = connectPort,
        toast = toast,
        confirm = confirm,
    )

    /** The profile name, with the hand-picked device beside it when there is one. */
    private fun deviceLabel(): String = deviceProfile?.let { profile ->
        GsDeviceChoices.byId(selectedDeviceId)?.let { "${profile.name} · ${it.name}" }
            ?: profile.name
    } ?: "未适配"

    /** What the app knows about this device, or that it knows nothing. */
    private fun currentSupportLabel(): String =
        supportEntry?.let { "${it.level.label} · ${it.family}" }
            ?: GsGhostLockCatalogue.byKernel(System.getProperty("os.version").orEmpty())
                ?.let { "已内置 · 内核链 · ${it.devices.joinToString(" / ")}" }
            ?: importedProfileRelease()?.let { "已导入 · 内核链 · $it" }
            ?: "未收录"

    /**
     * The profile for the hand-picked device, or the one this device matches
     * by itself. The two callers resolve it the same way.
     */
    private fun matchDeviceProfile(): GsDeviceProfile? =
        GsDeviceChoices.byId(selectedDeviceId)
            ?.let { GsDeviceCatalogue.byId(it.profileId) }
            ?: GsDeviceCatalogue.match(
                model = Build.MODEL,
                device = Build.DEVICE,
                product = Build.PRODUCT,
                fingerprint = Build.FINGERPRINT,
                kernel = System.getProperty("os.version").orEmpty(),
                // A profile the user brought for this kernel arms the kernel
                // chain even when the package does not ship that build.
                imported = importedProfileRelease() != null,
            )

    /**
     * The build a profile carries for this id, the profile's verified build, or
     * the catalogue entry when no profile matched.
     */
    private fun resolvePayloadVersion(profile: GsDeviceProfile?, wanted: Int): GsPayloadVersion =
        profile?.versions?.firstOrNull { it.id == wanted }
            ?: profile?.verified
            ?: GsPayloadCatalogue.byId(wanted)

    override fun onResume() {
        super.onResume()
        // A system page can bring the bars back on its way out; take them away
        // again so the window keeps the whole screen.
        applyImmersiveLayout()
        refreshShizukuStatus()
    }

    /**
     * Fullscreen is declared in the window theme so it is active before the
     * first Compose measure. Only configure transient-bar behavior here;
     * repeatedly hiding bars after focus/resume causes extra inset dispatches.
     */
    private fun applyImmersiveLayout() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        // A game does not show the clock and the battery: both bars stay away
        // and come back only while a finger swipes in from the edge.
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    /**
     * Photographs the window as it stands, for the appearance curtain.
     *
     * The curtain keeps the old interface on top while the new one is cut out
     * of it, so the window has to be caught before the colours change.
     * PixelCopy reads the composited surface, which is the only way to keep
     * the glass.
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
        // Nothing that was scheduled for later may run against a window that
        // is already gone.
        window.decorView.removeCallbacks(startupRunnable)
        toastHandler.removeCallbacks(clearToast)
        toastHandler.removeCallbacks(refreshToastRunnable)
        runCatching { unregisterReceiver(pairingReceiver) }
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        serviceBinderListener?.let { Shizuku.removeBinderReceivedListener(it) }
        serviceBinderListener = null
        pairingExecutor.shutdownNow()
        // The root session belongs to the device, not to this window: it is
        // closed with the window so that a rebuilt activity does not leave an
        // orphan behind.
        rootController.close()
        super.onDestroy()
    }

    /**
     * The version of the running package.
     *
     * The manifest is the only place the version is written down, so it is
     * read from there instead of being repeated in the source.
     */
    private fun appVersionName(): String = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0L),
            ).versionName
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        }
    }.getOrNull().orEmpty()

    private fun appendReportLine(line: String) {
        eventLog.append(line).append('\n')
        // A long session must not carry an unbounded log around; the oldest
        // lines go first, and never in the middle of one.
        if (eventLog.length > MAX_EVENT_LOG_CHARS) {
            val cut = eventLog.indexOf("\n", eventLog.length - MAX_EVENT_LOG_CHARS)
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

    /**
     * Hands a task to the pairing thread.
     *
     * The thread belongs to the window: when the window goes away the task
     * is refused instead of throwing at the caller, and the flag that says
     * "an operation is running" is released again.
     */
    private fun runPairingTask(task: () -> Unit): Boolean = try {
        pairingExecutor.execute(task)
        true
    } catch (_: RejectedExecutionException) {
        pairingInProgress.set(false)
        false
    }

    private fun showToast(message: String) {
        toast = message
        toastHandler.removeCallbacks(clearToast)
        toastHandler.postDelayed(clearToast, 2200)
    }

    private val clearToast = Runnable { toast = null }

    private fun loadAdbPort(): Int? {
        val stored = prefs.getInt("adb_port", -1)
        return if (stored in 1..65535) stored else null
    }

    private fun rememberAdbPort(port: Int) {
        adbPort = port
        rootController.setPort(port)
        prefs.edit().putInt("adb_port", port).apply()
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
                    else -> "UID $uid（其他身份）"
                }
            }
            val granted = if (permission) "已授权" else "未授权"
            shizukuStatus = "无线配对：已建立 · 身份：$identity · 应用授权：$granted"
            if (permission && setupStep < SetupStep.READY) {
                setupStep = SetupStep.READY
            }
        } catch (e: Exception) {
            shizukuStatus = "服务响应异常（${e.javaClass.simpleName}）。"
        }
    }

    // ------------------------------------------------------------ navigation

    override fun selectTab(target: GsTab) {
        tab = target
    }

    override fun selectPayloadVersion(version: GsPayloadVersion) {
        payloadVersionId = version.id
        rootController.setPayloadVersion(version)
        prefs.edit().putInt("payload_version", version.id).apply()
        appendReportLine("已选择载荷：${version.label}（${version.status.label}）")
    }

    override fun openStep(step: Int) {
        sheetStep = step.coerceIn(0, SetupStep.entries.lastIndex)
        sheet = GsSheet.Step
    }

    override fun closeSheet() {
        sheet = null
    }

    override fun openSupported() {
        sheet = GsSheet.Supported
    }

    override fun openDevicePicker() {
        sheet = GsSheet.DevicePick
    }

    override fun importProfile() {
        profilePicker.launch(arrayOf("*/*"))
    }

    override fun removeProfile() {
        val release = importedProfileRelease() ?: return
        GsImportedProfile.remove(this, release)
        importedProfileKnown = false
        // The armed profile may have been the imported one; re-resolve so the
        // flow cannot start on a profile that is gone.
        applySelectedDevice()
        showToast("已删除导入的档案")
    }

    override fun openLicenses() {
        sheet = GsSheet.Licenses
    }

    override fun selectDevice(id: String?) {
        selectedDeviceId = id
        prefs.edit().putString("selected_device", id ?: "").apply()
        applySelectedDevice()
        sheet = null
    }

    /**
     * Re-arms the flow with the hand-picked device, or with the automatic
     * match when the picker was cleared.
     */
    private fun applySelectedDevice() {
        val profile = matchDeviceProfile()
        deviceProfile = profile
        rootController.setDeviceProfile(profile)
        val resolved = resolvePayloadVersion(profile, payloadVersionId)
        payloadVersionId = resolved.id
        rootController.setPayloadVersion(resolved)
        publishReport()
    }

    override fun openLink(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    override fun openTerminal() {
        sheet = GsSheet.Terminal
    }

    override fun openLog() {
        sheet = GsSheet.Log
    }

    // ----------------------------------------------------------- preparation

    override fun openWirelessSettings() {
        // The system holds its pairing dialog on top of everything, so the code
        // can only be typed from somewhere else.  The notification is that
        // somewhere else: it opens a small window over the system page.
        ensureNotificationPermission()
        PairingNotification.post(this)
        // Land on the wireless debugging page itself.  The developer options
        // list is long, and on some builds the entry sits far down in it.
        val direct = Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS")
        if (runCatching { startActivity(direct) }.isSuccess) {
            advanceTo(1)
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
        advanceTo(1)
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
        if (!pairingCodePattern.matches(code)) {
            showToast("请输入系统页面显示的 6 位数字配对码")
            return
        }
        if (!pairingInProgress.compareAndSet(false, true)) {
            showToast("请等待当前配对操作结束")
            return
        }
        appendReportLine("开始无线配对：本机端口 $port。配对码不会写入诊断报告。")
        if (!runPairingTask {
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
                        else -> "配对失败（${error?.javaClass?.simpleName ?: "未知错误"}）。"
                    }
                    appendReportLine("无线调试配对失败：$reason")
                    showToast(reason)
                }
            }
        }) {
            // The window was closed before the task could start.
            showToast("应用正在关闭，请重新打开")
        }
    }

    override fun startService() {
        val port = connectPort.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            showToast("请输入无线调试主页面的端口")
            return
        }
        if (Shizuku.pingBinder()) {
            advanceTo(SetupStep.READY)
            showToast("无线配对已建立")
            return
        }
        if (!pairingInProgress.compareAndSet(false, true)) {
            showToast("请等待当前操作结束")
            return
        }
        val binderLatch = CountDownLatch(1)
        val binderListener = Shizuku.OnBinderReceivedListener { binderLatch.countDown() }
        serviceBinderListener = binderListener
        Shizuku.addBinderReceivedListener(binderListener)
        appendReportLine("无线配对：启动本机服务；目标端口：$port。")
        if (!runPairingTask {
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
                if (serviceBinderListener === binderListener) serviceBinderListener = null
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
                            "启动失败（${error?.javaClass?.simpleName ?: "未知错误"}）。"
                    }
                    appendReportLine("无线配对失败：$detail")
                    showToast(detail)
                }
            }
        }) {
            // The window was closed before the task could start.
            showToast("应用正在关闭，请重新打开")
        }
    }

    override fun requestPermission() {
        if (!Shizuku.pingBinder()) {
            showToast("无线配对尚未建立")
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                advanceTo(SetupStep.READY)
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
            showToast("授权请求失败：${e.javaClass.simpleName}")
        }
    }

    override fun requestDeviceDetails() {
        if (hasDeviceDetailPermission()) {
            refreshDeviceDetails()
            showToast("已读取更详细的信息")
            return
        }
        deviceDetailPermission.launch(Manifest.permission.READ_PHONE_STATE)
    }

    private fun hasDeviceDetailPermission(): Boolean =
        checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    /** Reads the guarded facts, and forgets them again without the grant. */
    private fun refreshDeviceDetails() {
        deviceDetailsGranted = hasDeviceDetailPermission()
        deviceFactsExtra = if (!deviceDetailsGranted) {
            emptyList()
        } else {
            listOf(
                "序列号" to runCatching { Build.getSerial() }.getOrNull().orEmpty()
                    .ifBlank { "不可用" },
                "芯片" to listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "不可用" },
                "架构" to Build.SUPPORTED_ABIS.joinToString(", "),
            )
        }
    }

    // ------------------------------------------------------------- root flow

    override fun startRoot() {
        val profile = deviceProfile
        if (profile == null) {
            val known = supportEntry
            showToast(
                if (known != null) {
                    "该机型已收录（${known.level.label}），但 payload 尚未内置"
                } else {
                    "当前设备未收录，暂时没有可用的链"
                },
            )
            return
        }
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
            message = "将在本机运行 ${profile.name} 的 ${GsPayloadCatalogue.byId(payloadVersionId).label} 链，过程中会关闭 SELinux 强制并停用反 root 探针，重启后自动恢复。仅限你本人拥有的设备。",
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
        if (!runPairingTask {
            val lines = runCatching {
                val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
                val finished = process.waitFor(8, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    // The streams are closed with the process: a check that
                    // times out must not leave a file handle behind.
                    runCatching { process.inputStream.close() }
                    runCatching { process.errorStream.close() }
                    listOf(
                        "su 检查超时（8 秒），已停止本次检查。",
                        "结论：未确认可用的 UID 0 su 通道。",
                    )
                } else {
                    val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
                    val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
                    val exitCode = process.exitValue()
                    buildList {
                        add("su 退出码：$exitCode")
                        if (stdout.isNotBlank()) add("su 输出：$stdout")
                        if (stderr.isNotBlank()) add("su 错误：$stderr")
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
                    "无法调用 su：${it.javaClass.simpleName}。",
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
        }) {
            // The window was closed before the task could start.
            showToast("应用正在关闭，请重新打开")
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
        refreshDeviceDetails()
        // The wave is the feedback; the note lands once the wave has passed.
        toastHandler.removeCallbacks(refreshToastRunnable)
        toastHandler.postDelayed(refreshToastRunnable, 760)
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
        prefs.edit().putString("appearance", value.name).apply()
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

    private fun runDiagnostics() {
        report.setLength(0)
        // The snapshot is rebuilt in place; the history above is left alone.
        fun line(text: String) {
            report.append(text).append('\n')
        }
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        line("GsRoot ${appVersionName()}")
        line("检测时间：$stamp")
        line("")
        line("[设备]")
        line("制造商：${Build.MANUFACTURER}")
        line("品牌：${Build.BRAND}")
        line("型号：${Build.MODEL}")
        line("设备代号：${Build.DEVICE}")
        line("Android：${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        line("构建指纹：${Build.FINGERPRINT}")
        line("安全补丁：${Build.VERSION.SECURITY_PATCH}")
        line("")
        line("[内核]")
        line("内核版本：${readProperty("os.version")}")
        line("")
        line("[无线配对]")
        line(shizukuStatus)
        line("注意：UID 2000 是 ADB Shell，不是 Root。")
        line("")
        line("[适配提示]")
        val profile = deviceProfile
        line(
            if (profile != null) {
                "设备档案命中：${profile.name}（${profile.versions.size} 个构建）；执行前仍会核对设备端指纹与内核。"
            } else {
                "当前设备未命中任何设备档案；不会执行任何利用。"
            },
        )
        line("本检测只读取公开设备属性与无线配对状态，不修改系统。")

        deviceFacts = listOf(
            "型号" to "${Build.MODEL} · ${Build.DEVICE}",
            "系统" to "${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
            "内核" to readProperty("os.version"),
            "安全补丁" to Build.VERSION.SECURITY_PATCH,
            "适配" to (deviceProfile?.let { "${it.name} · ${it.versions.size} 个构建" } ?: "未适配"),
        )
        publishReport()
    }

    private fun readProperty(name: String): String =
        try {
            System.getProperty(name) ?: "不可用"
        } catch (_: Exception) {
            "不可用"
        }

    /**
     * Takes the profile the user picked and keeps it.
     *
     * The file is read here, checked, and only then kept: a file that is not
     * a profile of this chain is refused, so the app never keeps something it
     * cannot use, and never hands the chain offsets it did not check.
     */
    private fun onProfilePicked(uri: Uri) {
        val bytes = readProfileBytes(uri)
        if (bytes == null) {
            showToast("读取失败")
            return
        }
        val stored = GsImportedProfile.store(this, bytes)
        if (stored == null) {
            showToast("这不是本链可用的内核档案")
            return
        }
        importedProfileKnown = false
        // The imported profile may be the one this device needs: re-resolve
        // the armed profile now instead of on the next launch.
        applySelectedDevice()
        showToast("已导入 " + stored.release)
    }

    /** Reads the picked file, up to the size a profile can be. */
    private fun readProfileBytes(uri: Uri): ByteArray? = try {
        contentResolver.openInputStream(uri)?.use { stream ->
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (out.size() <= MAX_PROFILE_BYTES) {
                val read = stream.read(chunk)
                if (read <= 0) break
                out.write(chunk, 0, read)
            }
            out.toByteArray()
        }
    } catch (t: Throwable) {
        null
    }

    /**
     * The profile the user brought for this device's kernel, when there is one.
     *
     * The answer is kept: the interface asks for it on every frame, and the
     * file behind it only changes when the user imports or removes one.
     */
    private fun importedProfileRelease(): String? {
        if (!importedProfileKnown) {
            importedProfileReleaseCache = GsImportedProfile
                .forKernel(this, System.getProperty("os.version").orEmpty())
                ?.release
            importedProfileKnown = true
        }
        return importedProfileReleaseCache
    }

    companion object {
        private const val PREFS_NAME = "gsroot_preferences"
        /** How large a picked profile may be before it is refused. */
        private const val MAX_PROFILE_BYTES = 1024 * 1024
        /** How much of the event history a window carries. */
        private const val MAX_EVENT_LOG_CHARS = 24_000
        private const val STATE_EVENT_LOG = "event_log"
    }
}
