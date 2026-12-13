package com.gongshui.timerrootassistant.root

/**
 * The kernel profiles bundled from LSPosed/LSPrivilege (Apache-2.0).
 *
 * The payload is one arm64 binary; the offsets are not.  A profile is chosen
 * by the exact `uname -r` string and passed to the binary with
 * `--load-prebuilt-profile`, because an offset table built for one build is
 * wrong for another build of the same phone, let alone another phone.
 *
 * The devices here are the ones whose kernel string upstream lists and whose
 * profile binary ships in this APK.  Everything else stays in
 * [GsSupportCatalogue] as known-but-not-runnable.
 */
object GsGhostLockCatalogue {

    /** One upstream kernel profile, keyed by the release string it supports. */
    data class KernelProfile(
        val release: String,
        val devices: List<String>,
        /** The profile binary inside the APK. */
        val asset: String,
    )

    private fun profile(release: String, vararg devices: String) = KernelProfile(
        release = release,
        devices = devices.toList(),
        asset = "payload/profiles/$release.bin",
    )

    /**
     * The bundled profiles, newest kernel line first.
     *
     * Several devices share a kernel: the K80 Pro and K80 Ultra ship the same
     * 6.6.77 build, and Xiaomi 15 / K80 Pro also appear on 6.6.118.  Both are
     * listed, because which one a phone runs depends on its firmware.
     */
    val profiles: List<KernelProfile> = listOf(
        profile(
            "6.12.38-android16-5-g844001fb8721-ab14552068-4k",
            "OnePlus 15T", "OnePlus Ace 6T",
        ),
        profile(
            "6.12.23-android16-5-g82efd98459a2-ab14457512-4k",
            "OPPO Find X9", "OPPO Find X9 Pro",
        ),
        profile(
            "6.12.23-android16-5-gb2a876903b49-ab14541642-4k",
            "OnePlus 15",
        ),
        profile(
            "6.12.23-android16-5-ga8f88ad96df3-ab13929693-4k",
            "OnePlus 15",
        ),
        profile(
            "6.6.118-android15-8-gebdfad32d749-ab15099304-4k",
            "OPPO Find X8", "OPPO Find X8 Pro",
        ),
        profile(
            "6.6.89-android15-8-g096cdb6ecefc-ab14358676-4k",
            "OPPO Pad 4 Pro",
        ),
        profile(
            "6.6.89-android15-8-g6bf8136549d7-abogki463261049-4k",
            "iQOO 13",
        ),
        profile(
            "6.6.30-android15-8-g24ffe62b0a0e-abogki387229724-4k",
            "vivo X200 Pro",
        ),
        profile(
            "6.12.23-android16-5-g75e9b1c7ae7c-abogki463945075-4k",
            "Xiaomi 17", "Xiaomi 17 Pro", "Xiaomi 17 Pro Max", "Xiaomi 17 Ultra",
        ),
        profile(
            "6.12.23-android16-5-g16e473de48a3-abogki462654244-4k",
            "REDMI K90 Pro Max",
        ),
        profile(
            "6.6.118-android15-8-gc44b714366cc-abogki519650608-4k",
            "Xiaomi 15", "Xiaomi 15 Pro", "REDMI K80 Pro", "REDMI K80 Ultra",
        ),
        profile(
            "6.6.118-android15-8-g93e223c276e7-abogki500782043-4k",
            "OnePlus 13",
        ),
        profile(
            "6.6.118-android15-8-ge56cf6b09cca-ab15511674-4k",
            "REDMI K90",
        ),
        profile(
            "6.6.89-android15-8-gf4dc45704e54-abogki446052083-4k",
            "OnePlus 13",
        ),
        profile(
            "6.6.77-android15-8-gca30f3b4bef6-abogki440974771-4k",
            "Xiaomi 15 Pro", "REDMI K80 Pro", "REDMI K80 Ultra",
        ),
        profile(
            "6.6.77-android15-8-g63ce7556864c-ab13994517-4k",
            "Xiaomi 15",
        ),
        profile(
            "6.6.77-android15-8-g4a507830d890-ab13636293-4k",
            "REDMI K90",
        ),
        profile(
            "6.1.138-android14-11-g965475777129-mi",
            "REDMI K80",
        ),
        profile(
            "6.1.138-android14-11-g6ab8c9a86a33-ab14396278",
            "POCO X6 Pro",
        ),
        profile(
            "6.1.138-android14-11-g44bda9e8f6e9-ab13792638",
            "POCO X6 Pro",
        ),
        profile(
            "6.1.138-android14-11-g0c3d559bcd85-ab14529422",
            "Xiaomi 14",
        ),
        profile(
            "6.1.118-android14-11-gca0ef6d17716-ab13624819",
            "Xiaomi 14",
        ),
        profile(
            "6.1.115-android14-11-ga2521ca27699-ab13294383",
            "POCO X6 Pro",
        ),
    )

    /** The profile for a device kernel, or null when it is not bundled. */
    fun byKernel(kernel: String): KernelProfile? =
        profiles.firstOrNull { it.release == kernel.trim() }

    /** Every release string the APK can drive. */
    val releases: List<String> get() = profiles.map { it.release }

    /** The single build the sidebar shows for this chain. */
    val version = GsPayloadVersion(
        id = 1,
        label = "LSPrivilege",
        note = "CVE-2026-43499 · 按 uname -r 选内核 profile",
        status = GsPayloadStatus.Built,
        mode = GsPayloadMode.KernelProfile,
        asset = "payload/lsprivilege",
        md5 = "",
        confAsset = null,
        confMd5 = null,
        binary = "lsprivilege",
    )
}
