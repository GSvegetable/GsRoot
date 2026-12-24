package com.gongshui.timerrootassistant.root

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gongshui.timerrootassistant.adb.AdbKey
import com.gongshui.timerrootassistant.adb.AdbShellSession
import com.gongshui.timerrootassistant.adb.PreferenceAdbKeyStore
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPOutputStream

/**
 * Drives the whole root flow inside the app.
 *
 * The flow never talks to the kernel directly: every device side action runs
 * as the ADB shell user (uid 2000) over the wireless debugging channel that
 * the app already pairs with, and the exploit itself is the same v19.1 build
 * that was verified on the target tablet.
 */
class RootController(private val context: Context) {

    enum class Phase { IDLE, CHECK, DEPLOY, SELFCHECK, EXPLOIT, ROOTED, FAILED }

    var phase by mutableStateOf(Phase.IDLE)
    var phaseTitle by mutableStateOf("尚未开始")
    var phaseDetail by mutableStateOf("点击「开始获取 Root」，按引导完成设备自检、载荷部署与利用。")
    var rootReady by mutableStateOf(false)
    var sessionLive by mutableStateOf(false)
    var needsReboot by mutableStateOf(false)
    var terminalText by mutableStateOf("")
    var report by mutableStateOf("")
    var busy by mutableStateOf(false)

    /** The exploit build the next run deploys. */
    var payloadVersion: GsPayloadVersion = GsPayloadCatalogue.default
        private set

    /**
     * The build the running flow deployed.
     *
     * The picker can arm another build while a chain is running.  The run
     * itself must not change under its feet, so the build is locked here when
     * the flow starts and every later decision reads this one.
     */
    private var activeVersion: GsPayloadVersion? = null

    /** Arms the flow with another build of the chain. */
    fun setPayloadVersion(version: GsPayloadVersion) {
        payloadVersion = version
    }

    /**
     * The device profile this run is allowed to touch.
     *
     * The activity matches the profile before the flow starts; the executor
     * checks it again against the identity it reads through ADB, because the
     * build properties on the device are the ones that matter.
     */
    var deviceProfile: GsDeviceProfile? = null
        private set

    fun setDeviceProfile(profile: GsDeviceProfile?) {
        deviceProfile = profile
    }

    private val main = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    /** Keeps the device awake and the app in the foreground for one run. */
    private val runGuard = GsRunGuard(context)

    /** The stage the flow reached; read by [fail] to say where it stopped. */
    @Volatile
    private var stage = "准备"

    /** When the current stage began, for the timeline in the report. */
    @Volatile
    private var stageStartedAt = 0L
    private var deploySession: AdbShellSession? = null
    private var deployShell: RemoteShell? = null
    private var exploitSession: AdbShellSession? = null
    private var exploitShell: RemoteShell? = null
    private var bootstrapSent = false
    private val reportBuilder = StringBuilder()
    private val terminalBuilder = StringBuilder()
    /** Set when the user stops the session or the window goes away. */
    private val cancelled = AtomicBoolean(false)
    /** True once the controller was closed; late updates are dropped. */
    @Volatile
    private var closed = false
    /** True while the exploit session is connected. */
    private val sessionAlive = AtomicBoolean(false)
    /** The tool that takes a gzip file back apart on the device, when it has one. */
    private var unzipCommand: String? = null
    /** Whether the device was already asked about that tool. */
    private var unzipChecked = false

    fun reset() {
        phase = Phase.IDLE
        phaseTitle = "尚未开始"
        phaseDetail = "点击「开始获取 Root」，按引导完成设备自检、载荷部署与利用。"
        rootReady = false
        sessionLive = false
        needsReboot = false
        terminalBuilder.setLength(0)
        terminalText = ""
        reportBuilder.setLength(0)
        report = ""
        bootstrapSent = false
        stage = "准备"
        stageStartedAt = 0L
    }

    /** Remembers the wireless debugging port so the flow survives a restart. */
    fun setPort(port: Int) {
        currentPort = port
    }

    /** Starts the full flow. [port] is the local wireless debugging port. */
    fun start(port: Int) {
        if (busy || rootReady || sessionLive) return
        if (needsReboot) {
            phaseTitle = "先重启"
            phaseDetail = "上次运行残留需重启清理的内核状态。重启后再试。"
            return
        }
        if (executor.isShutdown) return
        // The build and the profile are read here, on the thread that owns
        // the state: a running flow must not change under its own feet.
        val profile = deviceProfile
        val version = payloadVersion
        busy = true
        reset()
        activeVersion = version
        cancelled.set(false)
        sessionAlive.set(false)
        // The screen may go off during the up-to-four-minute wait for the
        // root child; without the wake lock and the foreground service the
        // system would freeze the process and the wait would never finish.
        runGuard.begin("正在获取 Root", "执行利用链期间保持唤醒；结束或失败后自动停止。")
        stageStartedAt = System.currentTimeMillis()
        val accepted = executeTask {
            try {
                runFlow(port, profile, version)
            } catch (t: Throwable) {
                if (t is InterruptedException || Thread.currentThread().isInterrupted) {
                    // The window was closed while the flow was running:
                    // an interrupted run is not a failed run.
                    post { busy = false }
                    return@executeTask
                }
                fail("流程中断：${t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName}")
            }
        }
        if (!accepted) {
            // The controller was closed between the check and the hand-off.
            busy = false
            runGuard.end()
        }
    }

    /**
     * Hands a task to the flow thread.
     *
     * The thread belongs to the window: when the window goes away the task is
     * refused instead of throwing at the caller.
     */
    private fun executeTask(task: () -> Unit): Boolean = try {
        executor.execute(task)
        true
    } catch (_: java.util.concurrent.RejectedExecutionException) {
        false
    }

    /** Sends a line to the live root shell. */
    fun sendInput(line: String) {
        // The GhostLock chain has no interactive shell on its own session: the
        // exploit binary exits and the root child keeps the FIFO channel.  The
        // terminal therefore has to go through that channel.  The build of the
        // running flow decides which of the two it is - not the build that
        // happens to be armed in the picker right now.
        if ((activeVersion ?: payloadVersion).mode == GsPayloadMode.KernelProfile) {
            runRootCommand(line) { output ->
                appendTerminal("\n" + "$" + " " + line + "\n" + output + "\n")
            }
            return
        }
        val shell = exploitShell ?: return
        executeTask {
            try {
                shell.send(line + "\n")
            } catch (t: Throwable) {
                post { appendTerminal("\n[gsroot] 发送失败：${t.message}\n") }
            }
        }
    }

    /** Closes the root session. The root shell dies with it. */
    fun stopSession() {
        // The flag is set before the work is queued: a flow that is still
        // waiting for the chain has to notice the stop at once, and it waits
        // on the same single thread this teardown is queued behind.
        cancelled.set(true)
        runGuard.end()
        executeTask {
            try {
                exploitShell?.send("exit\n")
                Thread.sleep(400)
            } catch (_: Throwable) {
                // The session may already be gone.
            }
            exploitSession?.close()
            exploitSession = null
            exploitShell = null
            sessionAlive.set(false)
            post {
                sessionLive = false
                // The session is gone, so the interface must not say that the
                // tablet is rooted any more: the root of that session died
                // with it, and the chain may be run again from the start.
                rootReady = false
                phase = Phase.IDLE
                appendTerminal("\n[gsroot] root 会话已结束。内存态的 root 已随之失效；重启可彻底清理。\n")
            }
        }
    }

    /** Reboots the tablet through the ADB channel. */
    fun rebootDevice() {
        executeTask {
            try {
                if (currentPort <= 0) {
                    post { appendTerminal("\n[gsroot] 还没有可用的无线调试端口，无法下发重启指令。\n") }
                    return@executeTask
                }
                val shell = deployShell ?: openDeployShell(currentPort)
                shell.run("reboot", 10_000)
            } catch (t: Throwable) {
                post { appendTerminal("\n[gsroot] 重启指令失败：${t.message}\n") }
            }
        }
    }

    /** Runs a command through the persistent root channel created by the bootstrap. */
    fun runRootCommand(command: String, callback: (String) -> Unit) {
        executeTask {
            try {
                if (currentPort <= 0) {
                    post { callback("错误：还没有可用的无线调试端口。") }
                    return@executeTask
                }
                val shell = deployShell ?: openDeployShell(currentPort)
                // The channel grows in bytes and the offset is a byte count,
                // so the new part is read on the device side.  Cutting the
                // answer here would cut it at the wrong place as soon as the
                // output holds a multi byte character.
                val offset = channelSize(shell)
                if (command.length > MAX_COMMAND) {
                    post {
                        callback("错误：命令过长（${command.length} 字符），控制通道最多接受 $MAX_COMMAND 字符。")
                    }
                    return@executeTask
                }
                val quoted = shell.quote(command)
                // The command is staged in a file first, so the FIFO write is
                // a plain redirect instead of a quoting problem.  The write
                // itself is bounded by timeout: opening a FIFO for writing
                // blocks forever when the root side is gone.
                shell.run("printf '%s\\n' $quoted > ${RootPayload.CHANNEL_DIR}/cmd.txt", 15_000)
                // The FIFO write runs in the background: opening a FIFO for
                // writing blocks until the root side reads it, and that must
                // not block the control channel.
                shell.runBlock(
                    "( cat ${RootPayload.CHANNEL_DIR}/cmd.txt > ${RootPayload.CHANNEL_IN} ) >/dev/null 2>&1 &\n",
                    20_000,
                )
                val deadline = System.currentTimeMillis() + 15_000
                while (System.currentTimeMillis() < deadline) {
                    Thread.sleep(250)
                    if (channelSize(shell) > offset) break
                }
                val body = shell.run("tail -c +${offset + 1} ${RootPayload.CHANNEL_OUT} 2>/dev/null").output
                post { callback(body) }
            } catch (t: Throwable) {
                post {
                    callback("错误：${t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName}")
                }
            }
        }
    }

    /** How many bytes the root command channel holds right now. */
    private fun channelSize(shell: RemoteShell): Int =
        shell.run("wc -c < ${RootPayload.CHANNEL_OUT} 2>/dev/null || echo 0")
            .output.trim().lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0

    // ---------------------------------------------------------------- flow

    @Volatile
    private var currentPort = 0

    private fun runFlow(port: Int, profile: GsDeviceProfile?, version: GsPayloadVersion) {
        currentPort = port
        if (profile != null && profile.id == GsDeviceCatalogue.ghostLock.id) {
            runGhostLockFlow(port, profile)
            return
        }
        appendReport("GsRoot Root 流程 · ${gsVersionName()}")
        appendReport("时间：${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date())}")
        if (profile == null) {
            fail("不受支持", "当前设备未匹配任何设备档案。已停止，未执行任何特权操作。")
            return
        }
        if (profile.versions.none { it.id == version.id }) {
            fail("档案不一致", "所选构建不属于 ${profile.name} 的设备档案。已停止。")
            return
        }
        appendReport("载荷：${version.binaryName}（${version.label}）")
        appendReport("md5：${version.md5}")
        appendReport("内核：${profile.kernels.first()} · 调用方式：${version.mode.label}")
        appendReport("")

        setPhase(Phase.CHECK, "环境自检", "正在通过无线调试读取设备身份。")
        val shell = openDeployShell(port)

        val kernel = lastValue(shell.run("uname -r"))
        val model = lastValue(shell.run("getprop ro.product.model"))
        val deviceProp = lastValue(shell.run("getprop ro.product.device"))
        val sdk = lastValue(shell.run("getprop ro.build.version.sdk"))
        val fingerprint = lastValue(shell.run("getprop ro.build.fingerprint"))
        val uid = lastValue(shell.run("id -u"))
        val enforcing = lastValue(shell.run("getenforce 2>/dev/null || echo unknown"))
        val tracefs = lastValue(
            shell.run("ls -ld /sys/kernel/tracing 2>/dev/null || ls -ld /sys/kernel/debug/tracing 2>/dev/null || echo missing")
        )

        appendReport("[设备]")
        appendReport("型号：$model")
        appendReport("代号：$deviceProp")
        appendReport("内核：$kernel")
        appendReport("SDK：$sdk")
        appendReport("指纹：$fingerprint")
        appendReport("ADB shell uid：$uid")
        appendReport("SELinux：$enforcing")
        appendReport("tracefs：$tracefs")
        appendReport("")

        if (uid.trim() != "2000") {
            fail("环境不符合要求", "无线调试通道非 ADB Shell（uid 2000）。已停止。")
            return
        }
        if (!profile.matches(model, deviceProp, "", fingerprint, kernel)) {
            fail(
                "不受支持",
                "当前设备（$model / $kernel）不在 ${profile.name} 的适配范围。已停止，未执行利用。",
            )
            return
        }

        setPhase(Phase.DEPLOY, "部署载荷", "推送 ${version.label} 二进制、Kernel Profile 与引导脚本。")
        shell.run("rm -f ${RootPayload.REMOTE_LOG} ${RootPayload.REMOTE_PROOF} ${RootPayload.REMOTE_STEP}")
        shell.run("echo 16384 > /sys/kernel/tracing/buffer_size_kb 2>/dev/null || echo 16384 > /sys/kernel/debug/tracing/buffer_size_kb 2>/dev/null || true")

        pushAsset(shell, version.asset, "${RootPayload.REMOTE_DIR}/${version.binaryName}", RootPayload.BINARY_MODE)
        version.confAsset?.let { conf ->
            pushAsset(shell, conf, "${RootPayload.REMOTE_DIR}/${RootPayload.CONF_NAME}", RootPayload.TEXT_MODE)
        }
        pushAsset(shell, RootPayload.BOOTSTRAP_ASSET, "${RootPayload.REMOTE_DIR}/${RootPayload.BOOTSTRAP_NAME}", RootPayload.BINARY_MODE)

        val digest = lastValue(shell.run("md5sum ${RootPayload.REMOTE_DIR}/${version.binaryName} 2>/dev/null | cut -d' ' -f1"))
        appendReport("[载荷校验]")
        appendReport("设备端 md5：$digest")
        appendReport("期望 md5：${version.md5}")
        appendReport("")
        if (!digest.equals(version.md5, ignoreCase = true)) {
            fail("校验失败", "二进制校验失败。已停止，未执行利用。")
            return
        }
        version.confMd5?.let { expected ->
            val confDigest = lastValue(shell.run("md5sum ${RootPayload.REMOTE_DIR}/${RootPayload.CONF_NAME} 2>/dev/null | cut -d' ' -f1"))
            appendReport("Profile md5：$confDigest")
            if (!confDigest.equals(expected, ignoreCase = true)) {
                fail("校验失败", "Kernel Profile 校验失败。已停止，未执行利用。")
                return
            }
        }

        setPhase(Phase.SELFCHECK, "Profile 自检", "只读检查内核 profile 与本机是否匹配。")
        val target = shell.run(probeCommand(version))
        val selfcheck = if (version.mode == GsPayloadMode.Upstream) {
            target
        } else {
            shell.run(selfcheckCommand(version))
        }
        appendReport("[只读自检]")
        appendReport(target.output.trim())
        if (selfcheck !== target) appendReport(selfcheck.output.trim())
        appendReport("")
        val failure = Regex("(?im)^.*\\b(FAIL|FAILED|ERROR|MISMATCH)\\b.*$")
        val selfcheckFailed = selfcheck.exitCode != 0 ||
            selfcheck.output.isBlank() ||
            failure.containsMatchIn(selfcheck.output)
        val handshakeOk = when (version.mode) {
            GsPayloadMode.Protocol -> target.output.contains("protocol=${RootPayload.APP_PROTOCOL}")
            GsPayloadMode.Upstream -> target.output.isNotBlank() && !failure.containsMatchIn(target.output)
            GsPayloadMode.KernelProfile -> target.output.isNotBlank()
        }
        if (target.exitCode != 0 || !handshakeOk || selfcheckFailed) {
            appendReport(
                "[自检] target exit=${target.exitCode} · 握手=${if (handshakeOk) "通过" else "未通过"} · " +
                    "selfcheck exit=${selfcheck.exitCode}"
            )
            fail(
                "Profile 自检未通过",
                "内核 Profile 自检未通过，未执行利用。可把诊断报告分享给开发者（报告带内核串与自检输出）。",
            )
            return
        }

        setPhase(Phase.EXPLOIT, "正在执行利用链", "利用链运行中。成功后得到 uid 0 交互式 Shell。")
        val key = AdbKey(
            PreferenceAdbKeyStore(context.getSharedPreferences(KEY_PREFS, Context.MODE_PRIVATE)),
            KEY_ALIAS,
        )
        val command = "cd ${RootPayload.REMOTE_DIR} && ./${version.binaryName} " + shellArgs(version)
        val session = AdbShellSession("127.0.0.1", port, key, command)
        exploitSession = session
        val exploit = RemoteShell(session)
        exploitShell = exploit
        exploit.onText = { text -> post { appendTerminal(text) } }
        session.start(object : AdbShellSession.Listener {
            override fun onOpened() {
                sessionAlive.set(true)
                post {
                    sessionLive = true
                    appendTerminal("[gsroot] 利用会话已建立，等待利用结果。\n")
                }
                if (version.mode == GsPayloadMode.Upstream) {
                    // The upstream build opens a shell without announcing the
                    // identity, so the session is asked who it is.
                    main.postDelayed({
                        runCatching { exploitShell?.send("id\n") }
                    }, 1500)
                }
            }

            override fun onOutput(data: ByteArray) {
                exploit.onOutput(data)
            }

            override fun onClosed(reason: String) {
                sessionAlive.set(false)
                post {
                    val tail = exploit.flush()
                    if (tail.isNotEmpty()) appendTerminal(tail)
                    sessionLive = false
                    appendTerminal("\n[gsroot] 利用会话结束：$reason\n")
                }
            }
        })

        // The flow stays alive until the user closes the session; the state is
        // driven by the terminal content from here on.
        post {
            phaseTitle = if (rootReady) "已获得 Root" else "利用链运行中"
            phaseDetail = if (rootReady) {
                "Root Shell 已建立，可执行 Root 命令。内存态，重启失效。终端以 uid=0(root) 确认。"
            } else {
                "利用链运行中。成功后得到 uid 0 交互式 Shell。"
            }
            busy = false
            runGuard.end()
        }
    }

    /**
     * The kernel-chain flow: one bundled binary, one profile chosen by the exact
     * kernel string, and the patched root script that starts the app's channel.
     *
     * The chain runs as the ADB shell user, the way the upstream CLI expects,
     * so the app never depends on being able to run kernel code in its own
     * process.  Success is not guessed from a log line: the bootstrap writes
     * `rootsh/ready` and `rootsh/proof` only from the root child, and the
     * proof is the `id` output of that child.
     */
    private fun runGhostLockFlow(port: Int, profile: GsDeviceProfile) {
        val version = GsGhostLockCatalogue.version
        appendReport("GsRoot · 内核链 · ${gsVersionName()}")
        appendReport("时间：${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date())}")
        appendReport("设备档案：${profile.name}")
        appendReport("载荷：${version.asset}")
        appendReport("")

        setPhase(Phase.CHECK, "环境自检", "正在通过无线调试读取设备身份。")
        val shell = openDeployShell(port)

        val kernel = lastValue(shell.run("uname -r"))
        val model = lastValue(shell.run("getprop ro.product.model"))
        val deviceProp = lastValue(shell.run("getprop ro.product.device"))
        val fingerprint = lastValue(shell.run("getprop ro.build.fingerprint"))
        val uid = lastValue(shell.run("id -u"))
        val enforcing = lastValue(shell.run("getenforce 2>/dev/null || echo unknown"))

        appendReport("[设备]")
        appendReport("型号：$model")
        appendReport("代号：$deviceProp")
        appendReport("内核：$kernel")
        appendReport("ADB shell uid：$uid")
        appendReport("SELinux：$enforcing")
        appendReport("")

        if (uid.trim() != "2000") {
            fail("环境不符合要求", "无线调试通道非 ADB Shell（uid 2000）。已停止。")
            return
        }
        // The exact kernel is the gate.  A marketing model name is not: the
        // same build ships on several phones, and vendors put codes in
        // ro.product.model, so requiring the name would reject a device whose
        // offsets are literally in the package.
        val kernelProfile = GsGhostLockCatalogue.byKernel(kernel)
        // A profile the user brought is used when there is one.  It names the
        // kernel it was taken from, so it carries the same guarantee a
        // bundled one does, and it is the only way a kernel the upstream has
        // not published yet can be rooted.
        val imported = GsImportedProfile.forKernel(context, kernel)
        val profileBytes: ByteArray
        val profileSource: String
        if (imported != null) {
            profileBytes = imported.file.readBytes()
            profileSource = "导入档案 ${imported.release}"
        } else if (kernelProfile != null) {
            profileBytes = context.assets.open(kernelProfile.asset).use { it.readBytes() }
            profileSource = "内置档案 ${kernelProfile.release}"
        } else {
            // The exact build is the gate.  When it misses, say what the
            // package does carry on that kernel line: a family number is not a
            // build, and the user needs to send the exact uname -r or import
            // a profile of their own.
            val family = kernel.substringBefore("-android").ifBlank { kernel }
            val near = GsGhostLockCatalogue.sameFamily(kernel)
            val hint = if (near.isEmpty()) {
                "同内核家族（$family）没有内置档案。"
            } else {
                "同家族 $family 有 ${near.size} 个档案，但都要求精确的 uname -r：" +
                    near.joinToString("、") { it.release } + "。"
            }
            appendReport("[内核] 未命中：$kernel")
            appendReport("[内核] $hint")
            fail(
                "内核未内置",
                "当前内核 $kernel 没有内置 profile。$hint 可以在「设置」页导入自己提取的内核档案。" +
                    "已停止，未执行利用。",
            )
            return
        }

        setPhase(Phase.DEPLOY, "部署载荷", "推送内核链与 $profileSource。")
        shell.run("rm -rf ${RootPayload.CHANNEL_DIR} ${RootPayload.REMOTE_DIR}/.lsprivilege_root.sh ${RootPayload.REMOTE_DIR}/kernel-core ${RootPayload.REMOTE_DIR}/profile.bin ${RootPayload.ENGINE_LOG}")
        pushAsset(shell, version.asset, "${RootPayload.REMOTE_DIR}/kernel-core", RootPayload.BINARY_MODE)
        pushBytes(shell, profileBytes, "${RootPayload.REMOTE_DIR}/profile.bin", RootPayload.TEXT_MODE)
        pushAsset(shell, RootPayload.BOOTSTRAP_ASSET, "${RootPayload.REMOTE_DIR}/gsroot_bootstrap.sh", RootPayload.TEXT_MODE)
        appendReport("[部署]")
        appendReport("内核链：${version.asset}")
        appendReport("profile：$profileSource")
        appendReport("")

        setPhase(Phase.EXPLOIT, "正在执行利用链", "内核链运行中。成功后由 bootstrap 建立 root 通道。")
        val key = AdbKey(
            PreferenceAdbKeyStore(context.getSharedPreferences(KEY_PREFS, Context.MODE_PRIVATE)),
            KEY_ALIAS,
        )
        val command = "cd ${RootPayload.REMOTE_DIR} && ./kernel-core --load-prebuilt-profile ${RootPayload.REMOTE_DIR}/profile.bin"
        val session = AdbShellSession("127.0.0.1", port, key, command)
        exploitSession = session
        val exploit = RemoteShell(session)
        exploitShell = exploit
        exploit.onText = { text -> post { appendTerminal(text) } }
        session.start(object : AdbShellSession.Listener {
            override fun onOpened() {
                sessionAlive.set(true)
                post {
                    sessionLive = true
                    appendTerminal("[gsroot] 内核链会话已建立。\n")
                }
            }

            override fun onOutput(data: ByteArray) {
                exploit.onOutput(data)
            }

            override fun onClosed(reason: String) {
                sessionAlive.set(false)
                post {
                    val tail = exploit.flush()
                    if (tail.isNotEmpty()) appendTerminal(tail)
                    sessionLive = false
                    appendTerminal("\n[gsroot] 利用会话结束：$reason\n")
                }
            }
        })

        // The root child writes these two files and nothing else does.  A
        // timeout here means the chain did not reach uid 0, not that it is slow.
        val deadline = System.currentTimeMillis() + 240_000
        var ready = false
        while (System.currentTimeMillis() < deadline) {
            if (cancelled.get()) {
                fail("已取消", "内核链已停止等待 root 通道。")
                return
            }
            val marker = lastValue(shell.run("cat ${RootPayload.CHANNEL_DIR}/ready 2>/dev/null"))
            if (marker.contains("ready")) {
                ready = true
                break
            }
            if (!sessionAlive.get()) {
                // The chain died before it wrote the marker.  The binary
                // itself may exit as soon as the root child is up, so the
                // marker is read first.
                fail("未完成", "内核链会话已结束，未建立 root 通道。")
                return
            }
            Thread.sleep(1000)
        }
        if (!ready) {
            fail("未完成", "内核链未在 240 秒内建立 root 通道。已停止，未执行其它操作。")
            return
        }

        val proof = shell.run("cat ${RootPayload.CHANNEL_DIR}/proof 2>/dev/null").output.trim()
        appendReport("[结果]")
        appendReport("root 通道已建立。")
        if (proof.isNotBlank()) appendReport(proof)
        appendTerminal("\n[gsroot] root 通道已建立（$kernel）。\n")
        post {
            rootReady = true
            phase = Phase.ROOTED
            phaseTitle = "已获得 Root"
            phaseDetail = "root 通道已建立，可在终端执行 root 命令。内存态，重启即失效。"
            busy = false
            runGuard.end()
        }
    }

    /** The read only probe every build understands. */
    private fun probeCommand(version: GsPayloadVersion): String = when (version.mode) {
        GsPayloadMode.Protocol -> payloadCommand(version, "target")
        GsPayloadMode.Upstream -> payloadCommand(version, "build")
        GsPayloadMode.KernelProfile -> ""
    }

    /** The read only self check every build understands. */
    private fun selfcheckCommand(version: GsPayloadVersion): String = when (version.mode) {
        GsPayloadMode.Protocol -> payloadCommand(version, "selfcheck")
        GsPayloadMode.Upstream -> payloadCommand(version, "build")
        GsPayloadMode.KernelProfile -> ""
    }

    /** The interactive root session. */
    private fun shellArgs(version: GsPayloadVersion): String = when (version.mode) {
        GsPayloadMode.Protocol ->
            "--conf ${RootPayload.CONF_NAME} --protocol ${RootPayload.APP_PROTOCOL} shell"
        GsPayloadMode.Upstream -> "shell"
        GsPayloadMode.KernelProfile -> ""
    }

    private fun payloadCommand(version: GsPayloadVersion, verb: String): String {
        val binary = "${RootPayload.REMOTE_DIR}/${version.binaryName}"
        return when (version.mode) {
            GsPayloadMode.Protocol ->
                "$binary --conf ${RootPayload.REMOTE_DIR}/${RootPayload.CONF_NAME} --protocol ${RootPayload.APP_PROTOCOL} $verb"
            GsPayloadMode.Upstream -> "$binary $verb"
            GsPayloadMode.KernelProfile -> ""
        }
    }

    /**
     * The lines that mean the chain reached uid 0.
     *
     * The markers belong to the build of the running flow: a build that is
     * armed while another one runs must not decide what "root" means.
     */
    private val rootMarkers: List<String>
        get() = when (activeVersion?.mode) {
            GsPayloadMode.Protocol -> listOf("ROOT_SHELL_OK", "child confirmed uid=0")
            GsPayloadMode.Upstream -> listOf("uid=0(root)", "ROOT_SHELL_OK")
            GsPayloadMode.KernelProfile -> listOf("GSROOT_CHANNEL_READY", "child is root!")
            null -> emptyList()
        }

    private fun openDeployShell(port: Int): RemoteShell {
        val key = AdbKey(
            PreferenceAdbKeyStore(context.getSharedPreferences(KEY_PREFS, Context.MODE_PRIVATE)),
            KEY_ALIAS,
        )
        val session = AdbShellSession("127.0.0.1", port, key, "sh")
        val shell = RemoteShell(session)
        try {
            session.start(object : AdbShellSession.Listener {
                override fun onOutput(data: ByteArray) {
                    shell.onOutput(data)
                }

                override fun onClosed(reason: String) {
                    post { appendTerminal("\n[gsroot] 控制通道结束：$reason\n") }
                }
            })
        } catch (t: Throwable) {
            session.close()
            throw IllegalStateException(
                "无法连接无线调试端口。确认无线调试开启、端口有效、连接未断、ADB 密钥正常。",
                t,
            )
        }
        deploySession = session
        deployShell = shell
        return shell
    }

    private fun pushAsset(shell: RemoteShell, asset: String, remote: String, mode: String) {
        val bytes = context.assets.open(asset).use { it.readBytes() }
        pushBytes(shell, bytes, remote, mode)
    }

    /**
     * Writes bytes to the device.
     *
     * An asset comes out of the package; a kernel profile the user brought
     * comes out of the app's own directory.  Both travel the same way.
     */
    private fun pushBytes(shell: RemoteShell, bytes: ByteArray, remote: String, mode: String) {
        val (payload, packed) = packedBytes(shell, bytes)
        val encoded = Base64.getEncoder().encodeToString(payload)
        val b64 = "$remote.b64"
        shell.run("rm -f $b64 $b64.gz")
        var offset = 0
        var chunkIndex = 0
        val total = (encoded.length + CHUNK - 1) / CHUNK
        while (offset < encoded.length) {
            val end = minOf(encoded.length, offset + CHUNK)
            // The remote side is a pty in canonical mode: a single line longer
            // than the line discipline buffer would be truncated.  The base64
            // text is therefore wrapped the way base64 files are.
            val wrapped = encoded.substring(offset, end).chunked(BASE64_LINE).joinToString("\n")
            val block = buildString {
                append("cat >> ").append(b64).append(" <<'").append(HEREDOC).append("'\n")
                append(wrapped).append('\n')
                append(HEREDOC).append('\n')
            }
            val result = shell.runBlock(block, 120_000)
            if (result.exitCode != 0) {
                throw IllegalStateException("部署失败：必要文件未完整写入。检查无线调试后重试。")
            }
            offset = end
            chunkIndex++
            post {
                phaseDetail = "正在推送 ${remote.substringAfterLast('/')}：第 $chunkIndex/$total 块。"
            }
        }
        // The chain and its binary are a few megabytes, and the device reads
        // them one chunk at a time.  Compressing them before they are encoded
        // cuts the number of chunks by the compression ratio; the md5 that is
        // checked afterwards proves the file came back whole.
        val decode = if (packed) {
            val unpack = if (unzipCommand == "gzip") "gzip -dc" else "gunzip -c"
            shell.run(
                "base64 -d $b64 > $b64.gz && $unpack $b64.gz > $remote" +
                    " && chmod $mode $remote && rm -f $b64 $b64.gz",
            )
        } else {
            shell.run("base64 -d $b64 > $remote && chmod $mode $remote && rm -f $b64")
        }
        if (decode.exitCode != 0) {
            throw IllegalStateException("文件部署异常：解码失败，文件可能不完整。已停止，未执行利用。")
        }
    }

    /**
     * The bytes of an asset, compressed when the device can take them back.
     *
     * The compress happens in the app: the device is the one that has to read
     * the bytes, and the base64 text is what it reads them as.
     */
    private fun packedBytes(shell: RemoteShell, bytes: ByteArray): Pair<ByteArray, Boolean> {
        val tool = findUnzip(shell) ?: return bytes to false
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        val packed = out.toByteArray()
        // A file that does not get smaller is not worth the round trip.
        if (packed.size >= bytes.size) return bytes to false
        return packed to true
    }

    /**
     * The tool that takes a gzip file back apart, or null when the device has
     * none.
     *
     * Android has shipped gzip in the shell for years, but an OEM build may
     * carry a trimmed toybox, so the answer is asked once and the deploy
     * falls back to sending the bytes as they are.
     */
    private fun findUnzip(shell: RemoteShell): String? {
        if (unzipChecked) return unzipCommand
        unzipChecked = true
        for (tool in listOf("gunzip", "gzip")) {
            val answer = shell.run("command -v $tool >/dev/null 2>&1 && echo yes || echo no")
                .output.trim().lines().lastOrNull()?.trim()
            if (answer == "yes") {
                unzipCommand = tool
                return tool
            }
        }
        return null
    }

    /**
     * The log the running build writes.
     *
     * The in-house line writes its own log; the kernel chain writes the
     * engine's log, under the name the engine uses.  A failure report that
     * looked at the wrong file would show nothing at all.
     */
    private fun remoteLogPath(): String =
        when ((activeVersion ?: payloadVersion).mode) {
            GsPayloadMode.KernelProfile -> RootPayload.ENGINE_LOG
            else -> RootPayload.REMOTE_LOG
        }

    private fun lastValue(result: RemoteShell.Result): String {
        val lines = result.output.split('\n')
            .map { it.trim('\r', ' ', '\t') }
            .filter { it.isNotEmpty() }
        return lines.lastOrNull().orEmpty()
    }

    private fun setPhase(phase: Phase, title: String, detail: String) {
        val now = System.currentTimeMillis()
        val spent = if (stageStartedAt == 0L) 0L else (now - stageStartedAt) / 1000
        stageStartedAt = now
        stage = title
        // One line per stage, stamped, so a shared report reads as a timeline:
        // the reader sees where the run was and how long the stage before it took.
        appendReport("[阶段] ${clock()} $title · 上一阶段 ${spent}s")
        runGuard.update(title, detail)
        post {
            this.phase = phase
            phaseTitle = title
            phaseDetail = detail
        }
    }

    /**
     * Closes the sessions and the thread that runs them.
     *
     * The activity is rebuilt while the chain is running - a rotation, a
     * change of the appearance, "do not keep activities".  The session on the
     * device would stay alive with nobody watching it, and every rebuild
     * would leave a thread and a connection behind.
     */
    fun close() {
        closed = true
        cancelled.set(true)
        sessionAlive.set(false)
        runGuard.end()
        runCatching { exploitSession?.close() }
        runCatching { deploySession?.close() }
        exploitSession = null
        exploitShell = null
        deploySession = null
        deployShell = null
        executor.shutdownNow()
    }

    private fun fail(message: String) = fail("未完成", message)

    private fun fail(title: String, message: String) {
        runGuard.end()
        appendReport("[结果]")
        appendReport("阶段：$stage")
        appendReport("失败：$message")
        // The interface is told at once.  The log of the device is fetched
        // afterwards, on its own, because a half-open channel can hold that
        // call for a minute, and the button said "执行中" for that whole
        // minute.
        post {
            phase = Phase.FAILED
            phaseTitle = title
            phaseDetail = message
            busy = false
        }
        post { appendTerminal("\n[gsroot] $message\n") }
        val log = try {
            deployShell?.run("tail -40 ${remoteLogPath()} 2>/dev/null")?.output?.trim().orEmpty()
        } catch (_: Throwable) {
            ""
        }
        if (log.isNotBlank()) {
            appendReport("")
            appendReport("[设备端日志尾部]")
            appendReport(log)
        }
        // A failed attempt must not leave stale ADB control or exploit streams
        // alive; the next attempt starts from a clean transport state.
        runCatching { exploitSession?.close() }
        runCatching { deploySession?.close() }
        exploitSession = null
        exploitShell = null
        deploySession = null
        deployShell = null
    }

    /**
     * Appends to the terminal.
     *
     * The terminal buffer and the state behind it belong to the main thread:
     * the flow writes from its own thread, so the text is handed over
     * instead of being appended there.
     */
    private fun appendTerminal(text: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            post { appendTerminal(text) }
            return
        }
        terminalBuilder.append(text)
        if (terminalBuilder.length > MAX_TERMINAL) {
            terminalBuilder.delete(0, terminalBuilder.length - MAX_TERMINAL)
        }
        terminalText = terminalBuilder.toString()
        inspect(text)
    }

    private fun inspect(text: String) {
        if (!rootReady && rootMarkers.any { text.contains(it) }) {
            rootReady = true
            phase = Phase.ROOTED
            phaseTitle = "已获得 Root"
            phaseDetail = "root shell 已建立，可以直接执行 root 命令。root 是内存态的，重启即失效。"
            runGuard.end()
            appendReport("[结果]")
            appendReport("已取得 uid 0 shell。")
            // The GhostLock root script starts the channel itself, before the
            // manager late-load; sending the bootstrap again would be a second
            // reader on the same FIFO.
            val mode = activeVersion?.mode
            if (!bootstrapSent &&
                mode != null &&
                mode != GsPayloadMode.KernelProfile
            ) {
                bootstrapSent = true
                main.postDelayed({ sendBootstrap() }, 1500)
            }
        }
        if (!needsReboot &&
            (text.contains("holding zombie") || text.contains("parking") || text.contains("reboot required"))
        ) {
            needsReboot = true
            phaseTitle = "需要重启"
            phaseDetail = "利用未成功，可能残留失效节点或内核临时状态。需重启清理后再试；勿连续执行。"
        }
    }

    private fun sendBootstrap() {
        val shell = exploitShell ?: return
        try {
            shell.send("sh ${RootPayload.REMOTE_DIR}/${RootPayload.BOOTSTRAP_NAME}\n")
        } catch (t: Throwable) {
            appendTerminal("\n[gsroot] 引导脚本发送失败：${t.message}\n")
        }
    }

    private fun appendReport(line: String) {
        reportBuilder.append(line).append('\n')
        val text = reportBuilder.toString()
        post { report = text }
    }

    /** The version of the package, read from the manifest like the page does. */
    private fun gsVersionName(): String = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0L),
            ).versionName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }
    }.getOrNull().orEmpty().ifBlank { "未知" }

    private fun clock(): String =
        java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())

    /** Hands a piece of work to the main thread, unless the window is gone. */
    private fun post(block: () -> Unit) {
        main.post {
            if (!closed) block()
        }
    }

    companion object {
        const val KEY_PREFS = "adb_pairing_keys"
        const val KEY_ALIAS = "GsRoot"
        private const val CHUNK = 8192
        private const val BASE64_LINE = 76
        private const val MAX_COMMAND = 2000
        private const val HEREDOC = "GSROOT_EOF_MARKER"
        private const val MAX_TERMINAL = 128 * 1024
    }
}
