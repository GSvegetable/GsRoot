package com.gongshui.timerrootassistant.root

/** How much evidence stands behind a support entry. */
enum class GsSupportLevel(val label: String) {
    /** Verified on hardware by the project that ships the chain. */
    Verified("已验证"),

    /** Several independent users report success on the same build. */
    Community("社区验证"),

    /** The chain builds, but no hardware result is recorded. */
    Experimental("实验性"),

    /** A documented method outside this app (PC, fastboot, boot patch). */
    External("外部方案"),
}

/**
 * One row of the support catalogue.
 *
 * The catalogue is the honest answer to "which devices can this app root?":
 * a device is only executable when its exact build, kernel and bundled payload
 * all line up.  A row can be known and still not bundled; that is shown, not
 * hidden behind a wildcard.
 */
data class GsSupportEntry(
    val family: String,
    val device: String,
    val build: String? = null,
    val kernel: String? = null,
    /** Other kernels the same device has shipped with, when upstream lists more. */
    val alsoKernels: List<String> = emptyList(),
    val aliases: List<String> = emptyList(),
    val level: GsSupportLevel,
    /** The payload is inside this APK and can run from the app. */
    val bundled: Boolean,
    val source: String,
    val license: String,
    val note: String = "",
) {
    /** Every kernel string this row stands for. */
    val kernels: List<String>
        get() = listOfNotNull(kernel) + alsoKernels
}

/**
 * The support catalogue: what the app knows, what it can run, and where the
 * evidence came from.
 *
 * GhostLock rows come from two upstreams.  xyxdaily/pixel-ksu-root-cve
 * (Apache-2.0) maps 18 Pixel models / 19 builds to five offset payloads and
 * records panther as hardware-verified.  LSPosed/LSPrivilege (Apache-2.0) is
 * the broader kernel-profile list: 94 builds, keyed by the exact `uname -r`,
 * which is the only thing a kernel exploit can safely match on.
 *
 * Every profile of the LSPrivilege release (snapshot 2026-12-07, 84 builds)
 * ships in the APK, so the GhostLock rows are the devices that release names.
 * The vivo and Samsung rows the user asked about have no public profile yet,
 * so they stay listed but not runnable.
 */
object GsSupportCatalogue {

    private data class PixelTarget(
        val codename: String,
        val build: String,
        val kernel: String,
        val payload: String,
    )

    private val pixelTargets = listOf(
        PixelTarget("akita", "CP2A.260805.005", "6.1.157-android14-11", "android14-6.1-akita"),
        PixelTarget("blazer", "CP2A.260705.006", "6.6.118-android15", "android15-6.6"),
        PixelTarget("bluejay", "CP1A.260405.005", "6.1.145-android14-11", "android14-6.1-cp1a"),
        PixelTarget("bluejay", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("caiman", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("cheetah", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("comet", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("frankel", "CP2A.260705.006", "6.6.118-android15", "android15-6.6"),
        PixelTarget("husky", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("komodo", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-b"),
        PixelTarget("lynx", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("mustang", "CP2A.260705.006", "6.6.118-android15", "android15-6.6"),
        PixelTarget("oriole", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("panther", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("rango", "CP2A.260705.006", "6.6.118-android15", "android15-6.6"),
        PixelTarget("raven", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("shiba", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-a"),
        PixelTarget("tegu", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-b"),
        PixelTarget("tokay", "CP2A.260705.006", "6.1.157-android14-11", "android14-6.1-b"),
    )

    private const val LS_PRIVILEGE = "https://github.com/LSPosed/LSPrivilege"

    /**
     * The GhostLock rows, one per device an upstream profile names.
     *
     * A device can stand on several builds; the newest is the primary kernel
     * and the rest travel as alternatives, so the picker and the sheet show a
     * phone once instead of once per build.
     */
    private val ghostEntries: List<GsSupportEntry> =
        GsGhostLockCatalogue.profiles
            .flatMap { profile -> profile.devices.map { device -> device to profile.release } }
            .groupBy({ it.first }, { it.second })
            .map { (device, kernels) ->
                GsSupportEntry(
                    family = "GhostLock · LSPrivilege",
                    device = device,
                    kernel = kernels.first(),
                    alsoKernels = kernels.drop(1),
                    aliases = GsGhostLockCatalogue.aliases[device].orEmpty(),
                    level = GsSupportLevel.Community,
                    bundled = true,
                    source = LS_PRIVILEGE,
                    license = "Apache-2.0",
                    note = "执行链已内置：LSPrivilege + 该内核的 profile，按 uname -r 精确匹配。",
                )
            }

    /**
     * Devices the user asked about that no public profile covers yet.
     *
     * They stay in the catalogue so the interface can say "known, but not
     * supported" instead of pretending the kernel family is enough.  A kernel
     * family (6.6.89, 6.6.127) is not a build: the offsets are per build.
     */
    private data class UncoveredTarget(
        val device: String,
        val familyKernel: String,
        val note: String,
    )

    private val uncoveredTargets = listOf(
        UncoveredTarget(
            device = "OnePlus Ace 6T",
            familyKernel = "6.12.38",
            note = "上游只收录 OnePlus 15T 的 6.12.38；Ace 6T 即使家族号相同也没有对应 profile，需要设备上的完整 uname -r。",
        ),
        UncoveredTarget(
            device = "iQOO Neo 11",
            familyKernel = "6.6.89",
            note = "公开 profile 表未收录该机型；6.6.89 / 6.6.127 只是内核家族，需要设备上的完整 uname -r。",
        ),
        UncoveredTarget(
            device = "iQOO Z10 Turbo Pro",
            familyKernel = "6.6.89",
            note = "公开 profile 表未收录该机型；6.6.89 只是内核家族，需要设备上的完整 uname -r。",
        ),
        UncoveredTarget(
            device = "vivo X200 Ultra",
            familyKernel = "6.6.127",
            note = "公开 profile 表只收录了 X200 Pro（6.6.30）；X200 Ultra 的 6.6.127 尚未有 profile。",
        ),
        UncoveredTarget(
            device = "iQOO 13（6.6.127）",
            familyKernel = "6.6.127",
            note = "已收录 6.6.89 的 iQOO 13；国行 6.6.127 固件未收录，需要完整 uname -r。",
        ),
        UncoveredTarget(
            device = "iQOO Z9 5G",
            familyKernel = "5.15.178",
            note = "公开 profile 表未收录；需要设备上的完整 uname -r。",
        ),
        UncoveredTarget(
            device = "iQOO Neo9S Pro+",
            familyKernel = "6.1.172",
            note = "公开 profile 表未收录；需要设备上的完整 uname -r。",
        ),
        UncoveredTarget(
            device = "iQOO Neo10 Pro+",
            familyKernel = "6.1",
            note = "公开 profile 表未收录；6.1.x 只是内核家族，需要完整 uname -r。",
        ),
        UncoveredTarget(
            device = "vivo X200",
            familyKernel = "6.6.89",
            note = "表内只收录 X200 Pro（6.6.30）；X200 的 6.6.89 未收录。",
        ),
        UncoveredTarget(
            device = "vivo X200 Pro（6.6.89）",
            familyKernel = "6.6.89",
            note = "已收录 6.6.30 的 X200 Pro；6.6.89 固件未收录。",
        ),
        UncoveredTarget(
            device = "vivo X Fold3 Pro",
            familyKernel = "6.1.124",
            note = "公开 profile 表未收录；需要设备上的完整 uname -r。",
        ),
        UncoveredTarget(
            device = "Samsung Galaxy S24 Ultra",
            familyKernel = "6.1.145",
            note = "公开 profile 表未收录三星机型。",
        ),
        UncoveredTarget(
            device = "Samsung Galaxy S24+",
            familyKernel = "6.1.157",
            note = "公开 profile 表未收录三星机型。",
        ),
        UncoveredTarget(
            device = "Samsung Galaxy S25 Ultra",
            familyKernel = "6.6.98",
            note = "公开 profile 表未收录三星机型。",
        ),
        UncoveredTarget(
            device = "Samsung Galaxy S25 / S25+ / S25 Edge",
            familyKernel = "6.6.98",
            note = "公开 profile 表未收录三星机型。",
        ),
        UncoveredTarget(
            device = "Samsung Galaxy A56 5G",
            familyKernel = "6.6.102",
            note = "公开 profile 表未收录三星机型。",
        ),
        UncoveredTarget(
            device = "Samsung Galaxy A36 5G",
            familyKernel = "6.6.46",
            note = "公开 profile 表未收录三星机型。",
        ),
    )

    val entries: List<GsSupportEntry> = buildList {
        add(
            GsSupportEntry(
                family = "Vivo TimerRoot",
                device = "iQOO Pad 2",
                kernel = "6.1.172-android14-11-maybe-dirty",
                aliases = listOf("iPA2453", "DPD2345", "iQOO Pad2"),
                level = GsSupportLevel.Verified,
                bundled = true,
                source = "https://github.com/GSvegetable/TimerRoot-vivo",
                license = "自有链",
                note = "V19.1 实机取得 uid=0；v12–v49 为同一条链的版本目录。",
            ),
        )
        ghostEntries.forEach { add(it) }
        uncoveredTargets.forEach { target ->
            add(
                GsSupportEntry(
                    family = "GhostLock · 待收录",
                    device = target.device,
                    kernel = target.familyKernel,
                    level = GsSupportLevel.Experimental,
                    bundled = false,
                    source = LS_PRIVILEGE,
                    license = "Apache-2.0",
                    note = target.note,
                ),
            )
        }
        pixelTargets.forEach { target ->
            val verified = target.codename == "panther" && target.build == "CP2A.260705.006"
            add(
                GsSupportEntry(
                    family = "GhostLock",
                    device = target.codename,
                    build = target.build,
                    kernel = target.kernel,
                    level = if (verified) GsSupportLevel.Verified else GsSupportLevel.Experimental,
                    bundled = false,
                    source = "https://github.com/xyxdaily/pixel-ksu-root-cve",
                    license = "Apache-2.0",
                    note = if (verified) {
                        "上游在 panther 实机验证；payload 组 ${target.payload}。"
                    } else {
                        "上游仅构建验证；需要先接入 payload 并实测。"
                    },
                ),
            )
        }
        add(
            GsSupportEntry(
                family = "KSU late-load",
                device = "Redmi K70 Pro (manet)",
                aliases = listOf("manet"),
                level = GsSupportLevel.External,
                bundled = false,
                source = "https://github.com/Berge520/redmik70pro",
                license = "AGPL-3.0",
                note = "PC + fastboot 工具，不内置；AGPL 源码不并入闭源 App。",
            ),
        )
        add(
            GsSupportEntry(
                family = "Boot 修补",
                device = "通用（需解锁 BL）",
                level = GsSupportLevel.External,
                bundled = false,
                source = "https://github.com/tiann/KernelSU",
                license = "GPL-2.0 / Apache-2.0",
                note = "Magisk / KernelSU 的 boot 镜像流程，需要 PC 与 fastboot。",
            ),
        )
    }

    /** A short line for the settings row. */
    fun summary(): String {
        val verified = entries.count { it.level == GsSupportLevel.Verified }
        val community = entries.count { it.level == GsSupportLevel.Community }
        val experimental = entries.count { it.level == GsSupportLevel.Experimental }
        val external = entries.count { it.level == GsSupportLevel.External }
        return "$verified 已验证 · $community 社区 · $experimental 实验性 · $external 外部"
    }

    /**
     * A device row matches the kernel read from the device.
     *
     * The comparison is a prefix test, never a "family" guess: 6.6.89 is not
     * a build, and an offset table built for one build is wrong for another.
     */
    private fun kernelMatches(entryKernel: String, kernel: String): Boolean =
        kernel == entryKernel ||
            kernel.startsWith("$entryKernel-") ||
            kernel.startsWith("$entryKernel.")

    /**
     * The entry for a device, if one is known.  The build and kernel have to
     * line up; a model name alone is not enough for a kernel exploit.
     *
     * When several rows match, the longest device name wins: "Xiaomi 17 Pro
     * Max" must not be answered by the "Xiaomi 17" row that shares its kernel.
     */
    fun match(
        model: String,
        device: String,
        fingerprint: String,
        buildId: String,
        kernel: String,
    ): GsSupportEntry? {
        val identity = listOf(model, device, fingerprint)
        val hits = entries.filter { entry ->
            val idHit = entry.aliases.any { alias ->
                identity.any { it.contains(alias, ignoreCase = true) }
            } || identity.any { it.contains(entry.device, ignoreCase = true) }
            val buildHit = entry.build == null ||
                buildId.startsWith(entry.build) ||
                fingerprint.contains(entry.build, ignoreCase = true)
            val kernelHit = entry.kernels.any { kernelMatches(it, kernel) }
            idHit && buildHit && kernelHit
        }
        return hits.maxByOrNull { it.device.length }
    }
}
