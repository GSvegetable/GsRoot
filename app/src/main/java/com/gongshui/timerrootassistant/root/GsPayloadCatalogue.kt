package com.gongshui.timerrootassistant.root

/**
 * One exploit build of the TimerRoot chain for the vivo iQOO Pad 2.
 *
 * Every build is a CVE-2026-98260 payload: the timer write primitive that turns
 * into a kernel write, the fake credential that turns into uid 0.  The builds
 * differ in how far the chain was carried before it stopped, and the catalogue
 * keeps that difference visible instead of hiding it behind one "latest".
 */
data class GsPayloadVersion(
    /** The build number in the TimerRoot-vivo line. */
    val id: Int,
    /** The label the interface shows. */
    val label: String,
    /** One line about what this build changed. */
    val note: String,
    /** How far this build went on the device. */
    val status: GsPayloadStatus,
    /** Which command line the build expects. */
    val mode: GsPayloadMode,
    /** The payload file inside the package. */
    val asset: String,
    /** md5 of the payload, checked on the device before it runs. */
    val md5: String,
    /** The kernel profile the build needs, when it needs one. */
    val confAsset: String?,
    /** md5 of that profile. */
    val confMd5: String?,
    /** The file name the payload takes on the device. */
    val binary: String = "timer_vivo$id",
) {
    /** The file name the payload takes on the device. */
    val binaryName: String get() = binary
}

/** How far a build got on the device. */
enum class GsPayloadStatus {
    /** The whole chain ran and left an interactive uid 0 shell behind. */
    Verified,

    /** The build ran on the device but did not finish the chain. */
    Tested,

    /** The build was compiled but never ran on the device. */
    Built,
}

/** The command lines the app can drive. */
enum class GsPayloadMode {
    /** The in-house line: it reads a kernel profile and speaks the app handshake. */
    Protocol,

    /** The upstream line: the kernel profile is built into the binary. */
    Upstream,

    /**
     * The kernel-chain CLI: one binary and a kernel profile binary
     * chosen by the exact `uname -r`.  The root script is patched to start
     * the app's command channel before any manager late-load step.
     */
    KernelProfile,
}

/**
 * Every CVE-2026-98260 build the interface can deploy.
 *
 * The order is the order of the line itself, oldest first, so the list reads
 * as the history of the chain rather than as a menu of arbitrary choices.
 */
object GsPayloadCatalogue {

    /** The classification every build in this catalogue belongs to. */
    const val CVE = "CVE-2026-98260"

    /** The build that is verified end to end on the tablet. */
    const val VERIFIED_ID = 19

    val versions: List<GsPayloadVersion> = listOf(
        GsPayloadVersion(
            id = 12,
            label = "v12",
            note = "泄漏过滤修复",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo12",
            md5 = "abb91f6be809f6ff1579806c26135178",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 13,
            label = "v13",
            note = "real-cred 零写链",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo13",
            md5 = "d5b7c08b9096e5ed988ad0cf7894e2c0",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 14,
            label = "v14",
            note = "过渡版本",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo14",
            md5 = "a46dc41544ac5f455e022e4611c95528",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 15,
            label = "v15",
            note = "过渡版本",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo15",
            md5 = "0781314148669bc1ee14e61539c1894e",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 16,
            label = "v16",
            note = "pty / panic_on_warn / 释放",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo16",
            md5 = "2a30de46a0293607a8363c7810f0af75",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 17,
            label = "v17",
            note = "一次跑完的收尾",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo17",
            md5 = "5a2afe14f48fd72c3f35a6a2adf15d06",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 18,
            label = "v18",
            note = "压掉 vr.ko 反 root 探针",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo18",
            md5 = "4ea00930956c11f4fc38d43a36151e40",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 19,
            label = "v19.1",
            note = "实机跑通 uid=0 交互式 root",
            status = GsPayloadStatus.Verified,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo19",
            md5 = "14cad18d7895ffc2cbf35c9b262288b9",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 20,
            label = "v20",
            note = "满 capability 终局（kern 模式）",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo20",
            md5 = "63a11423bc679267b205604032736158",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 21,
            label = "v21",
            note = "修平板自动重启",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo21",
            md5 = "00bac813e46656f5b42f7a2e761c0c2d",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 22,
            label = "v22",
            note = "修瞬间重启",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo22",
            md5 = "73229c48ddd3106fb01b287916630d86",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 23,
            label = "v23",
            note = "让失败看得见",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo23",
            md5 = "924f1d2803486030993e3947692c0347",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 24,
            label = "v24",
            note = "钉死写原语机制",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo24",
            md5 = "695d9c1797ba8d820958e11f46138cb0",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 25,
            label = "v25",
            note = "修 timer 树与保险闸",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo25",
            md5 = "bb53eaad383faeda33a693db6ebcdcf3",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 26,
            label = "v26",
            note = "修日志截断与握手死锁",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo26",
            md5 = "cc5eeeca1868a3d51f9cc40f291ac8b8",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 27,
            label = "v27",
            note = "自动抓取上一轮 panic 原文",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Protocol,
            asset = "payload/timer_vivo27",
            md5 = "900c22d80df84b1105d5aa562125f82a",
            confAsset = "payload/timer.conf",
            confMd5 = "253d615fb2b1b48b5359441663fe6cc4",
        ),
        GsPayloadVersion(
            id = 28,
            label = "v28",
            note = "改用兼容实现",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo28",
            md5 = "9e67a1c296d13a9a3df03010bf34b5bd",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 29,
            label = "v29",
            note = "兼容实现 + 特权任务钩子",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo29",
            md5 = "aa1647a016a950e9918359d8903eac73",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 30,
            label = "v30",
            note = "cred leak 回归修复",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo30",
            md5 = "6850b21b90257a764fa12c37bee7375e",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 31,
            label = "v31",
            note = "单 plant 终局版",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo31",
            md5 = "b08083d7928b82c57d4c2fc2d9b16ced",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 32,
            label = "v32",
            note = "静态审计后修三个真 bug",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo32",
            md5 = "e2992a3db78c122ada2d884308e73177",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 33,
            label = "v33",
            note = "修报告之前的静默退出",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo33",
            md5 = "04c40db96ee911b80c0d48b403ef65f6",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 34,
            label = "v34",
            note = "内嵌特权任务脚本",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo34",
            md5 = "70d91641f8be56df3263779b729c5ea7",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 35,
            label = "v35",
            note = "修错误 task_struct 匹配",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo35",
            md5 = "ed5b9765bdb720c3617ac98236a4e40b",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 36,
            label = "v36",
            note = "设备自报 task_struct 尺寸",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo36",
            md5 = "e4e93c8e3a240e905f61b8b0a1a45ccc",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 37,
            label = "v37",
            note = "换 cred 后存活探针",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo37",
            md5 = "3bb42bf3a1439fcba9ad31b35bb58bea",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 38,
            label = "v38",
            note = "修 cred_req 0xb8",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo38",
            md5 = "82b3f02fbeb25781ea9cfd931dd25431",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 39,
            label = "v39",
            note = "拆分 cred_req 两个数",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo39",
            md5 = "77f32d24649c9bbddb8d3f0e018dd07a",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 40,
            label = "v40",
            note = "copy_back 防假 cred 被抹",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo40",
            md5 = "477a70e8f3968a3623bdd368b1cb34a1",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 41,
            label = "v41",
            note = "panic_on_warn 提前清零",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo41",
            md5 = "eed4419913aa7527ee988fdcfff8fc01",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 42,
            label = "v42",
            note = "plant 顺序修正",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo42",
            md5 = "0fdbcf150834bbc3f813497ad34dd7b9",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 43,
            label = "v43",
            note = "panic_on_warn 由首次 plant 清",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo43",
            md5 = "36bed174cd8b52d949dd43bd3d5e5e04",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 44,
            label = "v44",
            note = "修 panic_on_warn 地址",
            status = GsPayloadStatus.Tested,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo44",
            md5 = "c07a3c3b12031b4c57a98904928e917d",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 45,
            label = "v45",
            note = "完整 64 位 KASLR slide",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo45",
            md5 = "98f2fbb2804bdd6497762eab894f9821",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 46,
            label = "v46",
            note = "先 permissive 再假 cred",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo46",
            md5 = "2a06c992f2a755ef0d10f471d2b87be3",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 47,
            label = "v47",
            note = "假 cred 复用原始 LSM blob",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo47",
            md5 = "a5c91b453c04bfe5b7d42102684c072b",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 48,
            label = "v48",
            note = "不伪造 cred 直接改真 cred",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo48",
            md5 = "33c7b7cc2114e70f587a869a894deeb0",
            confAsset = null,
            confMd5 = null,
        ),
        GsPayloadVersion(
            id = 49,
            label = "v49",
            note = "兼容实现的最新修订",
            status = GsPayloadStatus.Built,
            mode = GsPayloadMode.Upstream,
            asset = "payload/timer_vivo49",
            md5 = "8a288d0970451d2937125a80bee83756",
            confAsset = null,
            confMd5 = null,
        ),
    )

    /** The build the app starts with. */
    val default: GsPayloadVersion = versions.first { it.id == VERIFIED_ID }

    /** The build with the given id, or the verified one. */
    fun byId(id: Int): GsPayloadVersion =
        versions.firstOrNull { it.id == id }
            ?: GsGhostLockCatalogue.version.takeIf { it.id == id }
            ?: default
}

/** The label the interface shows for a build's status. */
val GsPayloadStatus.label: String
    get() = when (this) {
        GsPayloadStatus.Verified -> "实机验证"
        GsPayloadStatus.Tested -> "实机测试"
        GsPayloadStatus.Built -> "已构建"
    }

/** How the build is invoked on the device. */
val GsPayloadMode.label: String
    get() = when (this) {
        GsPayloadMode.Protocol -> "专用配置 · 协议执行"
        GsPayloadMode.Upstream -> "内置配置 · 标准执行"
        GsPayloadMode.KernelProfile -> "内核 profile · 标准执行"
    }