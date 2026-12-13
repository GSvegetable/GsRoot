package com.gongshui.timerrootassistant.device

import android.Manifest
import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.Display
import androidx.core.content.ContextCompat
import java.io.File
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * One line of the device page.
 *
 * A line that needs a permission the app does not hold says so instead of
 * pretending to know the value.
 */
data class DeviceRow(
    val label: String,
    val value: String,
    /** The value is only available once the user grants the permission. */
    val needsPermission: Boolean = false,
)

/** A group of lines under one heading. */
data class DeviceSection(
    val title: String,
    val rows: List<DeviceRow>,
    val footer: String? = null,
)

/**
 * Everything the device is willing to say about itself.
 *
 * The collector reads public platform APIs, the kernel's own files and the
 * system's own properties. Nothing here changes the device: every line is a
 * reading. The one thing it cannot read without help - the telephone
 * identity and the wireless names - is marked instead of guessed.
 */
object DeviceInspector {

    /** The permissions the deeper lines need. */
    val wantedPermissions = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_PHONE_NUMBERS,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )

    /**
     * The name this phone answers to.
     *
     * The owner may have given the phone a name of its own; that name is the
     * one the settings of the system show.  The model is only the fallback.
     */
    fun deviceName(context: Context): String =
        setting(context, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
            ?: setting(context, "bluetooth_name")?.takeIf { it.isNotBlank() }
            ?: Build.MODEL

    /** Collects every section. Meant to run off the main thread. */
    fun collect(context: Context): List<DeviceSection> {
        val sections = mutableListOf<DeviceSection>()
        sections += overview(context)
        sections += identity(context)
        sections += system(context)
        sections += hardware(context)
        sections += display(context)
        sections += storage(context)
        sections += battery(context)
        sections += network(context)
        sections += telephony(context)
        sections += sensors(context)
        sections += runtime(context)
        return sections.filter { it.rows.isNotEmpty() }
    }

    /** Which of the wanted permissions are still missing. */
    fun missingPermissions(context: Context): List<String> =
        wantedPermissions.filter { !hasPermission(context, it) }

    // -------------------------------------------------------------- overview

    private fun overview(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        rows.add("设备名称", setting(context, "device_name"))
        rows.add("型号", Build.MODEL + " · " + Build.DEVICE)
        rows.add("系统", "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
        rows.add("平台", firstOf(prop("ro.soc.model"), prop("ro.board.platform"), prop("ro.hardware")))
        rows.add("内核", kernelRelease())
        rows.add("运行时长", formatDuration(SystemClock.elapsedRealtime()))
        rows.add("开机时间", formatTime(System.currentTimeMillis() - SystemClock.elapsedRealtime()))
        rows.add("Root 通道", rootChannel(context))
        rows.add("无线调试", wirelessState(context))
        return DeviceSection("概览", rows)
    }

    // -------------------------------------------------------------- identity

    private fun identity(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        rows.add("制造商", Build.MANUFACTURER)
        rows.add("品牌", Build.BRAND)
        rows.add("型号", Build.MODEL)
        rows.add("设备代号", Build.DEVICE)
        rows.add("产品名", Build.PRODUCT)
        rows.add("硬件", Build.HARDWARE)
        rows.add("主板", Build.BOARD)
        rows.add("引导器", Build.BOOTLOADER)
        rows.add("变体", prop("ro.build.variant"))
        rows.add("标签", Build.TAGS)
        rows.add("描述", Build.DISPLAY)
        rows.add("构建 ID", Build.ID)
        rows.add("增量版本", Build.VERSION.INCREMENTAL)
        rows.add("构建指纹", Build.FINGERPRINT)
        rows.add("构建时间", formatTime(Build.TIME))
        rows.add("支持 ABI", Build.SUPPORTED_ABIS.joinToString(", "))
        rows.add("64 位进程", if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) "支持" else "不支持")
        rows.add("Android ID", androidId(context))
        rows.add("硬件序列号", prop("ro.serialno"))
        if (hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
            rows.add("序列号", runCatching { Build.getSerial() }.getOrNull())
        } else {
            rows.add("序列号", "需要「电话」权限", needsPermission = true)
        }
        return DeviceSection("设备标识", rows)
    }

    // ---------------------------------------------------------------- system

    private fun system(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        rows.add("Android 版本", Build.VERSION.RELEASE)
        rows.add("API 级别", Build.VERSION.SDK_INT.toString())
        rows.add("预览版 SDK", Build.VERSION.PREVIEW_SDK_INT.toString())
        rows.add("安全补丁", patchSummary())
        rows.add("构建类型", prop("ro.build.type"))
        rows.add("SELinux", selinuxState())
        rows.add("Verified Boot", prop("ro.boot.verifiedbootstate"))
        rows.add("启动原因", prop("ro.boot.bootreason"))
        rows.add("加密状态", firstOf(prop("ro.crypto.state"), prop("ro.crypto.type")))
        rows.add("动态分区", prop("ro.boot.dynamic_partitions"))
        rows.add("VNDK", prop("ro.vndk.version"))
        rows.add("Treble", prop("ro.treble.enabled"))
        rows.add("语言", Locale.getDefault().toLanguageTag())
        rows.add("时区", TimeZone.getDefault().id)
        rows.add("时制", setting(context, Settings.System.TIME_12_24))
        rows.add("国家码", Locale.getDefault().country)
        return DeviceSection("系统与安全", rows)
    }

    // -------------------------------------------------------------- hardware

    private fun hardware(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val cpuInfo = readText("/proc/cpuinfo") ?: ""
        rows.add("SoC", firstOf(prop("ro.soc.model"), prop("ro.board.platform"), prop("ro.hardware")))
        rows.add("CPU", cpuInfo.lineValue("Hardware") ?: cpuInfo.lineValue("model name"))
        rows.add("核心数", Runtime.getRuntime().availableProcessors().toString())
        rows.add("架构", Build.SUPPORTED_ABIS.firstOrNull())
        rows.add("最高频率", cpuFrequency("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq"))
        rows.add("最低频率", cpuFrequency("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_min_freq"))
        rows.add("当前频率", averageCpuFrequency())
        rows.add("温度", thermalSummary())
        val memory = memoryInfo(context)
        rows.add("内存总量", memory.first)
        rows.add("内存可用", memory.second)
        val memInfo = readText("/proc/meminfo") ?: ""
        rows.add("MemAvailable", memInfo.lineValue("MemAvailable"))
        rows.add("Swap", memInfo.lineValue("SwapTotal"))
        return DeviceSection("处理器与内存", rows)
    }

    // --------------------------------------------------------------- display

    private fun display(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val metrics = context.resources.displayMetrics
        rows.add("分辨率", metrics.widthPixels.toString() + " × " + metrics.heightPixels)
        rows.add("密度", metrics.densityDpi.toString() + " dpi")
        rows.add("缩放", "%.2f".format(Locale.US, metrics.density))
        val display = displayOf(context)
        display?.let {
            rows.add("刷新率", "%.1f Hz".format(Locale.US, it.refreshRate))
            rows.add("HDR", if (it.isHdr) "支持" else "不支持")
            rows.add("显示模式", it.supportedModes.size.toString() + " 种")
        }
        rows.add(
            "宽高比",
            "%.2f:1".format(Locale.US, metrics.widthPixels.toFloat() / metrics.heightPixels),
        )
        return DeviceSection("显示", rows)
    }

    // --------------------------------------------------------------- storage

    private fun storage(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val data = statOf(Environment.getDataDirectory().path)
        if (data != null) {
            rows.add("系统分区总量", formatBytes(data.first))
            rows.add("系统分区可用", formatBytes(data.second))
        }
        val user = statOf(Environment.getExternalStorageDirectory().path)
        if (user != null) {
            rows.add("用户存储总量", formatBytes(user.first))
            rows.add("用户存储可用", formatBytes(user.second))
        }
        val mounts = mountPoints()
        if (mounts.isNotEmpty()) {
            rows.add("挂载点", mounts.size.toString() + " 个")
            rows.add("分区清单", mounts.joinToString("\n"))
        }
        return DeviceSection("存储", rows)
    }

    // --------------------------------------------------------------- battery

    private fun battery(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (intent == null) return DeviceSection("电池", rows)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) rows.add("电量", (level * 100 / scale).toString() + "%")
        rows.add("状态", batteryStatus(intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)))
        rows.add("健康", batteryHealth(intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)))
        val temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        if (temperature != 0) {
            rows.add("温度", "%.1f °C".format(Locale.US, temperature / 10f))
        }
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        if (voltage != 0) rows.add("电压", "%.2f V".format(Locale.US, voltage / 1000f))
        val battery = context.getSystemService(BatteryManager::class.java)
        val current = batteryProperty(battery, BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (current != 0) rows.add("电流", "%.0f mA".format(Locale.US, current / 1000f))
        if (current != 0 && voltage != 0) {
            rows.add("瞬时功率", "%.2f W".format(Locale.US, current / 1_000_000f * voltage / 1000f))
        }
        val chargeCounter = batteryProperty(battery, BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        if (chargeCounter != 0) {
            rows.add("充电计数", "%.0f mAh".format(Locale.US, chargeCounter / 1000f))
        }
        rows.add("电池技术", intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY))
        return DeviceSection("电池", rows)
    }

    // ---------------------------------------------------------------- network

    private fun network(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val network = manager?.activeNetwork
        val capabilities = network?.let { manager.getNetworkCapabilities(it) }
        if (capabilities != null) {
            rows.add("连接类型", transportOf(capabilities))
            rows.add("按流量计费", if (manager.isActiveNetworkMetered) "是" else "否")
            rows.add("下行带宽", capabilities.linkDownstreamBandwidthKbps.toString() + " kbps")
            rows.add("上行带宽", capabilities.linkUpstreamBandwidthKbps.toString() + " kbps")
            rows.add(
                "已验证",
                if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "是" else "否",
            )
            rows.add("DNS", manager.getLinkProperties(network)?.dnsServers?.joinToString(", "))
        }
        val interfaces = networkInterfaces()
        rows.add("IP 地址", interfaces.first)
        rows.add("MAC 地址", interfaces.second)
        wifi(context)?.let { rows.addAll(it) }
        bluetooth(context)?.let { rows.addAll(it) }
        return DeviceSection("网络", rows)
    }

    private fun wifi(context: Context): List<DeviceRow>? {
        val wifi = context.getSystemService(WifiManager::class.java) ?: return null
        val info = runCatching { wifi.connectionInfo }.getOrNull() ?: return null
        val rows = mutableListOf<DeviceRow>()
        val ssid = info.ssid?.trim('"').orEmpty()
        if (ssid.isEmpty() || ssid == "<unknown ssid>") {
            rows.add("Wi-Fi", "未连接")
            return rows
        }
        if (hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
            rows.add("Wi-Fi", ssid)
            rows.add("BSSID", info.bssid)
            rows.add("频段", frequencyOf(info.frequency))
            rows.add("信号强度", info.rssi.toString() + " dBm")
            rows.add("链路速率", info.linkSpeed.toString() + " Mbps")
        } else {
            rows.add("Wi-Fi", "已连接（需要「位置」权限以读取名称）", needsPermission = true)
        }
        return rows
    }

    private fun bluetooth(context: Context): List<DeviceRow>? {
        val manager = context.getSystemService(BluetoothManager::class.java) ?: return null
        val adapter = manager.adapter ?: return null
        val rows = mutableListOf<DeviceRow>()
        if (!hasPermission(context, Manifest.permission.BLUETOOTH_CONNECT)) {
            rows.add("蓝牙", "需要「附近设备」权限", needsPermission = true)
            return rows
        }
        rows.add("蓝牙", adapter.name ?: "未命名")
        rows.add("蓝牙状态", if (adapter.isEnabled) "已开启" else "已关闭")
        rows.add("已配对设备", runCatching { adapter.bondedDevices.size.toString() }.getOrNull())
        return rows
    }

    // -------------------------------------------------------------- telephony

    private fun telephony(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val telephony = context.getSystemService(TelephonyManager::class.java)
        if (telephony == null) return DeviceSection("电话与 SIM", rows)
        if (!hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
            rows.add("电话信息", "需要「电话」权限", needsPermission = true)
            rows.add("SIM 状态", "需要「电话」权限", needsPermission = true)
            rows.add("网络制式", "需要「电话」权限", needsPermission = true)
            return DeviceSection("电话与 SIM", rows)
        }
        rows.add("运营商", telephony.networkOperatorName)
        rows.add("网络制式", networkTypeName(telephony.networkType))
        rows.add("SIM 状态", simStateName(telephony.simState))
        rows.add("SIM 卡数量", telephony.phoneCount.toString())
        rows.add("网络国家码", telephony.networkCountryIso)
        rows.add("SIM 国家码", telephony.simCountryIso)
        if (hasPermission(context, Manifest.permission.READ_PHONE_NUMBERS)) {
            rows.add("手机号", telephony.line1Number)
        } else {
            rows.add("手机号", "需要「电话」权限", needsPermission = true)
        }
        rows.add("IMEI", "系统未向第三方应用开放")
        return DeviceSection("电话与 SIM", rows)
    }

    // --------------------------------------------------------------- sensors

    private fun sensors(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val manager = context.getSystemService(SensorManager::class.java)
        val list = manager?.getSensorList(Sensor.TYPE_ALL) ?: emptyList()
        rows.add("传感器数量", list.size.toString())
        rows.add("传感器", list.take(10).joinToString("\n") { it.name })
        val cameras = context.getSystemService(CameraManager::class.java)
        runCatching {
            val ids = cameras?.cameraIdList ?: emptyArray()
            rows.add("相机数量", ids.size.toString())
            ids.firstOrNull()?.let { id ->
                val info = cameras?.getCameraCharacteristics(id)
                val focal = info?.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                val aperture = info?.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                if (focal != null && focal.isNotEmpty()) {
                    rows.add("主摄焦距", focal.joinToString(", ") + " mm")
                }
                if (aperture != null && aperture.isNotEmpty()) {
                    rows.add("光圈", aperture.joinToString(", "))
                }
            }
        }
        return DeviceSection("传感器与相机", rows)
    }

    // --------------------------------------------------------------- runtime

    private fun runtime(context: Context): DeviceSection {
        val rows = mutableListOf<DeviceRow>()
        val info: PackageInfo? = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        if (info != null) {
            rows.add("应用版本", info.versionName)
            rows.add("版本号", info.longVersionCode.toString())
            rows.add("包名", context.packageName)
            val appInfo = info.applicationInfo
            rows.add("最低 SDK", appInfo?.minSdkVersion?.toString())
            rows.add("目标 SDK", appInfo?.targetSdkVersion?.toString())
            rows.add("安装时间", formatTime(info.firstInstallTime))
            rows.add("更新时间", formatTime(info.lastUpdateTime))
        }
        rows.add("Root 通道", rootChannel(context))
        rows.add("Shizuku", shizukuState())
        rows.add("当前时间", formatTime(System.currentTimeMillis()))
        return DeviceSection("应用与运行时", rows)
    }

    // --------------------------------------------------------------- helpers

    /** A battery property, or zero when the platform does not publish it. */
    private fun batteryProperty(battery: BatteryManager?, property: Int): Int {
        val value = runCatching { battery?.getIntProperty(property) }.getOrNull() ?: Int.MIN_VALUE
        return if (value == Int.MIN_VALUE) 0 else value
    }

    private fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun setting(context: Context, name: String): String? =
        runCatching {
            Settings.Global.getString(context.contentResolver, name)
                ?: Settings.Secure.getString(context.contentResolver, name)
                ?: Settings.System.getString(context.contentResolver, name)
        }.getOrNull()

    private fun androidId(context: Context): String? =
        runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()

    /**
     * Every system property, read once.
     *
     * `getprop` is a normal platform program and it answers for the whole
     * table in one process.  The hidden `SystemProperties` accessor is only
     * the second choice: a release build may refuse it, and a page whose
     * lines quietly disappeared is worse than one that asks a program.
     */
    private val properties: Map<String, String> by lazy { readProperties() }

    private fun readProperties(): Map<String, String> = try {
        val process = ProcessBuilder("/system/bin/getprop")
            .redirectErrorStream(true)
            .start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor(2, TimeUnit.SECONDS)
        process.destroy()
        val table = mutableMapOf<String, String>()
        text.lineSequence().forEach { line ->
            val separator = line.indexOf('=')
            if (separator > 0) {
                val value = line.substring(separator + 1).trim()
                if (value.isNotEmpty() && value != "unknown" && value != "null") {
                    table[line.substring(0, separator).trim()] = value
                }
            }
        }
        table
    } catch (error: Throwable) {
        emptyMap()
    }

    private fun prop(name: String): String? =
        properties[name] ?: try {
            val method = Class.forName("android.os.SystemProperties").getMethod("get", String::class.java)
            (method.invoke(null, name) as? String)?.trim()?.ifEmpty { null }
        } catch (error: Throwable) {
            null
        }

    private fun firstOf(vararg values: String?): String? =
        values.firstOrNull {
            !it.isNullOrBlank() &&
                !it.equals("unknown", true) &&
                it != "null" &&
                it != "<unknown>"
        }

    private fun readText(path: String): String? = try {
        val file = File(path)
        if (file.isFile && file.canRead()) file.readText() else null
    } catch (error: Throwable) {
        null
    }

    /** The value of the first line that starts with the given key. */
    private fun String.lineValue(key: String): String? =
        lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith(key, ignoreCase = true) }
            ?.substringAfter(':', "")
            ?.trim()
            ?.ifEmpty { null }

    private fun exec(vararg command: String): String? = try {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor(3, TimeUnit.SECONDS)
        process.destroy()
        text.trim().ifEmpty { null }
    } catch (error: Throwable) {
        null
    }

    private fun kernelRelease(): String? =
        firstOf(
            readText("/proc/version")?.lineSequence()?.firstOrNull(),
            prop("os.version"),
        )

    private fun selinuxState(): String? = firstOf(exec("/system/bin/getenforce"), prop("ro.build.selinux"))

    private fun rootChannel(context: Context): String {
        val su = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/debug_ramdisk/su",
            "/system/app/Superuser.apk",
        ).firstOrNull { File(it).exists() }
        if (su != null) return "存在 su：" + su
        val packages = listOf(
            "com.topjohnwu.magisk",
            "me.weishu.kernelsu",
            "me.bmax.apatch",
            "me.sukisu.ultra",
        )
        val found = packages.firstOrNull {
            runCatching { context.packageManager.getPackageInfo(it, 0) }.isSuccess
        }
        return if (found != null) "检测到 " + found else "未发现 su 或已知的 Root 方案"
    }

    private fun shizukuState(): String = try {
        if (rikka.shizuku.Shizuku.pingBinder()) "已连接" else "未连接"
    } catch (error: Throwable) {
        "不可用"
    }

    private fun wirelessState(context: Context): String {
        val wifi = runCatching {
            Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 1
        }.getOrDefault(false)
        val usb = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        return when {
            wifi -> "无线调试已开启"
            usb -> "USB 调试已开启"
            else -> "未开启"
        }
    }

    private fun patchSummary(): String? {
        val patch = Build.VERSION.SECURITY_PATCH
        if (patch.isBlank()) return null
        val days = runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(patch)
            (System.currentTimeMillis() - parsed.time) / (24L * 60L * 60L * 1000L)
        }.getOrNull() ?: return patch
        return if (days > 0) patch + "（已过期 " + days + " 天）" else patch
    }

    private fun cpuFrequency(path: String): String? {
        val raw = readText(path)?.trim()?.toLongOrNull() ?: return null
        return if (raw > 100000) {
            "%.2f GHz".format(Locale.US, raw / 1_000_000.0)
        } else {
            raw.toString() + " kHz"
        }
    }

    private fun averageCpuFrequency(): String? {
        val values = File("/sys/devices/system/cpu").list()
            ?.filter { it.startsWith("cpu") && it.substring(3).all(Char::isDigit) }
            ?.mapNotNull { cpu ->
                readText("/sys/devices/system/cpu/" + cpu + "/cpufreq/scaling_cur_freq")
                    ?.trim()?.toLongOrNull()
            }
            ?.filter { it > 0 }
            .orEmpty()
        if (values.isEmpty()) return null
        return "%.2f GHz".format(Locale.US, values.average() / 1_000_000.0)
    }

    private fun thermalSummary(): String? {
        val zones = File("/sys/class/thermal").list()
            ?.filter { it.startsWith("thermal_zone") }
            ?.mapNotNull { zone ->
                val type = readText("/sys/class/thermal/" + zone + "/type")?.trim()
                val temp = readText("/sys/class/thermal/" + zone + "/temp")?.trim()?.toDoubleOrNull()
                if (type.isNullOrBlank() || temp == null) null
                else type + " %.1f °C".format(Locale.US, temp / 1000.0)
            }
            ?.take(4)
            .orEmpty()
        return if (zones.isEmpty()) null else zones.joinToString("\n")
    }

    private fun memoryInfo(context: Context): Pair<String?, String?> {
        val manager = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo()
        manager?.getMemoryInfo(info)
        return formatBytes(info.totalMem) to formatBytes(info.availMem)
    }

    private fun statOf(path: String): Pair<Long, Long>? = try {
        val stat = StatFs(path)
        val total = stat.blockCountLong * stat.blockSizeLong
        val free = stat.availableBlocksLong * stat.blockSizeLong
        total to free
    } catch (error: Throwable) {
        null
    }

    private fun mountPoints(): List<String> {
        val pseudo = setOf(
            "proc", "sys", "dev", "cgroup", "cgroup2", "tmpfs", "selinuxfs", "debugfs",
            "tracefs", "configfs", "pstore", "bpf", "functionfs", "fusectl", "hugetlbfs",
            "mqueue", "securityfs", "devpts", "binfmt_misc", "none", "rootfs", "ramfs",
            "overlay", "squashfs", "adb",
        )
        return readText("/proc/mounts")
            ?.lineSequence()
            ?.map { it.trim().split(" ") }
            ?.filter { it.size >= 3 }
            ?.mapNotNull { parts ->
                val point = parts[1]
                val fs = parts[2]
                if (point in pseudo || fs in pseudo) {
                    null
                } else {
                    val stat = statOf(point) ?: return@mapNotNull null
                    point + " · " + formatBytes(stat.first) + " / " + formatBytes(stat.second) + " 可用"
                }
            }
            ?.take(12)
            ?.toList()
            .orEmpty()
    }

    private fun networkInterfaces(): Pair<String?, String?> {
        val addresses = mutableListOf<String>()
        val macs = mutableListOf<String>()
        runCatching {
            val all = NetworkInterface.getNetworkInterfaces()
            while (all != null && all.hasMoreElements()) {
                val item = all.nextElement()
                val list = item.inetAddresses
                while (list != null && list.hasMoreElements()) {
                    list.nextElement().hostAddress?.let { addresses.add(it) }
                }
                item.hardwareAddress?.let { mac ->
                    macs.add(mac.joinToString(":") { "%02X".format(it.toInt() and 0xFF) })
                }
            }
        }
        return addresses.distinct().joinToString(", ").ifEmpty { null } to
            macs.distinct().joinToString(", ").ifEmpty { null }
    }

    private fun displayOf(context: Context): Display? = try {
        val manager = context.getSystemService(android.hardware.display.DisplayManager::class.java)
        manager?.getDisplay(Display.DEFAULT_DISPLAY)
    } catch (error: Throwable) {
        null
    }

    private fun transportOf(capabilities: NetworkCapabilities): String = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "蜂窝"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "以太网"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "蓝牙"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        else -> "其他"
    }

    private fun frequencyOf(mhz: Int): String = when {
        mhz <= 0 -> "未知"
        mhz < 3000 -> mhz.toString() + " MHz（2.4 GHz）"
        mhz < 6000 -> mhz.toString() + " MHz（5 GHz）"
        else -> mhz.toString() + " MHz（6 GHz）"
    }

    private fun batteryStatus(status: Int): String = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "充电中"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "放电中"
        BatteryManager.BATTERY_STATUS_FULL -> "已充满"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "未充电"
        else -> "未知"
    }

    private fun batteryHealth(health: Int): String = when (health) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "良好"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "过热"
        BatteryManager.BATTERY_HEALTH_DEAD -> "失效"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "过压"
        BatteryManager.BATTERY_HEALTH_COLD -> "过冷"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "未指定故障"
        else -> "未知"
    }

    private fun simStateName(state: Int): String = when (state) {
        TelephonyManager.SIM_STATE_READY -> "已就绪"
        TelephonyManager.SIM_STATE_ABSENT -> "无卡"
        TelephonyManager.SIM_STATE_PIN_REQUIRED -> "需要 PIN"
        TelephonyManager.SIM_STATE_PUK_REQUIRED -> "需要 PUK"
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "网络锁定"
        else -> "未知"
    }

    private fun networkTypeName(type: Int): String = when (type) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP -> "3G HSPA+"
        TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
        TelephonyManager.NETWORK_TYPE_EDGE -> "2G EDGE"
        TelephonyManager.NETWORK_TYPE_GPRS -> "2G GPRS"
        else -> "未知"
    }

    private fun formatBytes(bytes: Long): String? {
        if (bytes <= 0) return null
        val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024 && index < units.lastIndex) {
            value /= 1024
            index++
        }
        return if (index <= 1) {
            "%.0f %s".format(Locale.US, value, units[index])
        } else {
            "%.2f %s".format(Locale.US, value, units[index])
        }
    }

    private fun formatDuration(millis: Long): String {
        val totalMinutes = millis / 60_000
        val days = totalMinutes / (60 * 24)
        val hours = (totalMinutes % (60 * 24)) / 60
        val minutes = totalMinutes % 60
        return buildString {
            if (days > 0) append(days).append(" 天 ")
            if (days > 0 || hours > 0) append(hours).append(" 小时 ")
            append(minutes).append(" 分钟")
        }
    }

    private fun formatTime(millis: Long): String? {
        if (millis <= 0) return null
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(millis))
    }

    /** Adds a row when the value is worth showing. */
    private fun MutableList<DeviceRow>.add(label: String, value: String?, needsPermission: Boolean = false) {
        val text = value?.trim().orEmpty()
        // A property that is absent, "unknown" or "null" is not a reading: it
        // would only put an empty line under a label.
        if (text.isEmpty() || text.equals("unknown", true) || text == "null" || text == "<unknown>") return
        add(DeviceRow(label, text, needsPermission))
    }
}
