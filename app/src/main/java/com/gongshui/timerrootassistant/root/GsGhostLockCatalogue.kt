package com.gongshui.timerrootassistant.root

/**
 * 内核档案表。
 *
 * 一款内核一份偏移档案，按 uname -r 精确匹配后交给内核链执行。档案由
 * LSPosed/LSPrivilege（GPL-3.0-or-later）的 release 导出，内核链二进制由本项目
 * 的 CI 编译，两者都随 APK 分发。
 *
 * 档案本身与它对应的机型表由 scripts/sync_kernel_profiles.py 从上游
 * release 生成：上游新增一款内核，这里就多一份档案，不必再手工维护一份
 * 会慢慢落下的清单。生成的文件是 GsGhostLockProfiles.kt。
 */
object GsGhostLockCatalogue {

    /** One upstream kernel profile, keyed by the release string it supports. */
    data class KernelProfile(
        val release: String,
        val devices: List<String>,
        /** The profile binary inside the APK. */
        val asset: String,
    )

    /**
     * The bundled profiles, newest kernel line first.
     *
     * Several devices share a kernel, and several devices ship more than one
     * build: the same phone appears on two rows when upstream recorded both.
     */
    val profiles: List<KernelProfile> get() = GsGhostLockProfiles.profiles

    /**
     * Model codes that vendors put in ro.product.model.
     *
     * A phone reports V2408A, not iQOO 13, so the marketing name has to be
     * matched through the code as well.
     */
    val aliases: Map<String, List<String>> get() = GsGhostLockProfiles.aliases

    /** The profile for a device kernel, or null when it is not bundled. */
    fun byKernel(kernel: String): KernelProfile? =
        profiles.firstOrNull { it.release == kernel.trim() }

    /**
     * The bundled profiles on the same kernel line (the part before
     * `-android`) as [kernel].
     *
     * A family number is not a build: these rows are hints for the report and
     * never let the flow run.  They tell the user which exact `uname -r`
     * strings the package already knows when nothing matches.
     */
    fun sameFamily(kernel: String): List<KernelProfile> {
        val trimmed = kernel.trim()
        val family = trimmed.substringBefore("-android")
        if (family.isBlank() || family == trimmed) return emptyList()
        return profiles.filter { it.release.substringBefore("-android") == family }
    }

    /** Every release string the APK can drive. */
    val releases: List<String> get() = profiles.map { it.release }

    /** The single build the sidebar shows for this chain. */
    val version: GsPayloadVersion = GsPayloadVersion(
        id = 1,
        label = "内核链",
        note = "CVE-2026-43499 · " + profiles.size + " 个内置内核档案",
        status = GsPayloadStatus.Built,
        mode = GsPayloadMode.KernelProfile,
        asset = "payload/kernel-core",
        md5 = "",
        confAsset = null,
        confMd5 = null,
        binary = "kernel-core",
    )
}
