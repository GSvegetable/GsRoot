package com.gongshui.timerrootassistant.root

/**
 * The kernel profiles bundled from LSPosed/LSPrivilege (Apache-2.0).
 *
 * The payload is one arm64 binary; the offsets are not.  A profile is chosen
 * by the exact uname -r string and passed to the binary with
 * --load-prebuilt-profile, because an offset table built for one build is
 * wrong for another build of the same phone, let alone another phone.
 *
 * Every profile of the upstream release ships in this APK (84 builds, snapshot
 * 2026-12-07).  The device names below are copied from upstream's
 * docs/kernel_profiles/SUPPORTED_DEVICES.md; a row that lists several phones
 * under one build is split into one name each, so the picker can show the
 * phones a user actually owns.  A phone whose kernel is in this table runs even
 * when no row names it: the flow matches on uname -r, never on a model name.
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
     * Several devices share a kernel, and several devices ship more than one
     * build: the same phone appears on two rows when upstream recorded both.
     */
    val profiles: List<KernelProfile> = listOf(
        profile(
            "6.12.38-android16-5-gb575a0b6e647-ab14355190-4k",
            "TECNO POVA 7 4G（TECNO LJ6）",
        ),
        profile(
            "6.12.38-android16-5-g844001fb8721-ab14552068-4k",
            "OnePlus 15T",
        ),
        profile(
            "6.12.38-android16-5-g74ad46052215-ab14494108-4k",
            "Lenovo Legion Y700 Wuji",
        ),
        profile(
            "6.12.38-android16-5-g665eafb62659-ab14778838-4k",
            "NX809J",
            "NX888J",
        ),
        profile(
            "6.12.38-android16-5-g3c4da6410bcb-ab13872285-4k",
            "Xiaomi 13T",
        ),
        profile(
            "6.12.38-android16-5-g1d46253471dd-ab15048002-4k",
            "Motorola Razr Fold",
        ),
        profile(
            "6.12.30-android16-5-g6e872b4863d6-ab13847919-4k",
            "REDMI Note 15 4G",
            "POCO M6 Pro 4G",
        ),
        profile(
            "6.12.30-android16-5-g1750f757fabe-ab13938768-4k",
            "Lenovo Legion Tab Gen 5 (China)",
        ),
        profile(
            "6.12.23-android16-5-gf1bdb13583da-ab13761046-4k",
            "Red Magic 11 Pro",
            "Red Magic Tablet 5 Pro",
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
            "6.12.23-android16-5-g82efd98459a2-ab14457512-4k",
            "OPPO Find X9",
            "OPPO Find X9 Pro",
        ),
        profile(
            "6.12.23-android16-5-g75e9b1c7ae7c-abogki463945075-4k",
            "Xiaomi 17",
            "Xiaomi 17 Pro",
            "Xiaomi 17 Pro Max",
            "Xiaomi 17 Ultra",
        ),
        profile(
            "6.12.23-android16-5-g16e473de48a3-abogki462654244-4k",
            "REDMI K90 Pro Max",
        ),
        profile(
            "6.6.127-android15-8-gb947b5758b2a-ab15580855-4k",
            "Motorola Edge 40",
        ),
        profile(
            "6.6.118-android15-8-o-ga031df45165f-4k",
            "OPPO A78 5G",
        ),
        profile(
            "6.6.118-android15-8-o-g178752722809-4k",
            "OPPO A78 5G",
        ),
        profile(
            "6.6.118-android15-8-gebdfad32d749-ab15099304-4k",
            "OPPO Find X8",
            "OPPO Find X8 Pro",
        ),
        profile(
            "6.6.118-android15-8-ge58033dc8ea6-abogki498046332-4k",
            "OPPO Pad 5",
            "OnePlus Pad 2",
            "OPPO Find X8s",
        ),
        profile(
            "6.6.118-android15-8-ge56cf6b09cca-ab15511674-4k",
            "REDMI K90 Ultra",
            "POCO F7",
            "Redmi Note 13 5G",
        ),
        profile(
            "6.6.118-android15-8-gc44b714366cc-abogki519650608-4k",
            "REDMI K80 Pro",
            "REDMI Turbo 5 Max",
            "POCO X8 Pro Max",
            "Xiaomi Pad 7 Ultra",
            "Xiaomi 15",
        ),
        profile(
            "6.6.118-android15-8-gbf8cd367de7a-ab15314822-4k",
            "Motorola Razr 60 Ultra",
        ),
        profile(
            "6.6.118-android15-8-g93e223c276e7-abogki500782043-4k",
            "OPPO Find X8 Ultra",
            "OnePlus 13",
            "OnePlus ACE 5 Pro",
        ),
        profile(
            "6.6.118-android15-8-g608a629fedf7-ab15154340-4k",
            "REDMI K90 Ultra",
        ),
        profile(
            "6.6.118-android15-8-g2e6b9c3812c5-ab15114928-4k",
            "OPPO Find N5",
        ),
        profile(
            "6.6.118-android15-8-g21be90ecfb5e-ab15480137-4k",
            "Honor Magic V5 (10.0.0.105)",
        ),
        profile(
            "6.6.102-android15-8-gfe76d1bc97fd-ab14689815-4k",
            "Xiaomi 17T",
        ),
        profile(
            "6.6.102-android15-8-gb01b41c2647c-ab15574720-4k",
            "Xiaomi 17T",
        ),
        profile(
            "6.6.102-android15-8-gab8eb70a71b8-ab14350911-4k",
            "Nothing Phone 3",
        ),
        profile(
            "6.6.98-android15-8-g8bbec8bf8976-ab14106085-4k",
            "Telekom T-Phone 3",
            "T-Mobile REVVL 8",
        ),
        profile(
            "6.6.92-android15-8-g3637f4904cf5-ab13944661-4k",
            "Red Magic Tablet 3 Pro",
            "Red Magic 10 Pro",
            "Red Magic 11 Air",
        ),
        profile(
            "6.6.89-android15-8-gf4dc45704e54-abogki446052083-4k",
            "OnePlus 13",
        ),
        profile(
            "6.6.89-android15-8-gb99b4586a3ee-ab13754593-4k",
            "Honor Magic V5 (9.0.1.160)",
        ),
        profile(
            "6.6.89-android15-8-g8e4be6b47e40-ab14134548-4k",
            "POCO X8 Pro",
        ),
        profile(
            "6.6.89-android15-8-g6bf8136549d7-abogki463261049-4k",
            "iQOO 13",
        ),
        profile(
            "6.6.89-android15-8-g5a0ffb447c1d-ab13771415-4k",
            "Redmi 15C 4G",
            "POCO C85 4G",
        ),
        profile(
            "6.6.89-android15-8-g42db9ecb036b-ab14487600-4k",
            "Honor Magic V5 (10.0.0.164)",
        ),
        profile(
            "6.6.89-android15-8-g096cdb6ecefc-ab14358676-4k",
            "OPPO Pad 4 Pro",
        ),
        profile(
            "6.6.89-android15-8-g0889fe95bb10-ab14402178-4k",
            "POCO X8 Pro Max",
        ),
        profile(
            "6.6.82-android15-8-g076ac12bde16-ab13715361-4k",
            "Lenovo Xiaoxin Pro GT 13",
        ),
        profile(
            "6.6.77-android15-8-gca30f3b4bef6-abogki440974771-4k",
            "Xiaomi 15 Pro",
            "REDMI K80 Pro",
            "REDMI K80 Ultra",
        ),
        profile(
            "6.6.77-android15-8-g63ce7556864c-ab13994517-4k",
            "Xiaomi 15",
        ),
        profile(
            "6.6.77-android15-8-g4a507830d890-ab13636293-4k",
            "Xiaomi Civi 5 Pro",
            "REDMI K90",
            "REDMI 4 Turbo",
            "POCO F7",
        ),
        profile(
            "6.6.30-android15-8-g6b55ce738535-4k",
            "Redmi 13c",
        ),
        profile(
            "6.6.30-android15-8-g54dcbfbef792-ab12368803-4k",
            "Red Magic Tablet 3 Pro",
        ),
        profile(
            "6.6.30-android15-8-g24ffe62b0a0e-abogki387229724-4k",
            "vivo X200 Pro",
        ),
        profile(
            "6.1.162-android14-11-gce140c0e5bf5-ab15450923",
            "Zenfone 11 Ultra",
        ),
        profile(
            "6.1.162-android14-11-g752d9c17787d-ab15574904",
            "Google Pixel 9 Pro",
            "Google Pixel 9 Pro Fold",
        ),
        profile(
            "6.1.162-android14-11-g65896c4edca1-ab15242664",
            "CMF Phone 2 Pro",
        ),
        profile(
            "6.1.162-android14-11-g5e8b0cffebd1-ab15202165",
            "Google Pixel 9a",
        ),
        profile(
            "6.1.157-android14-11-gbd23337e42e7-ab14791245",
            "Google Pixel 9a",
            "Google Pixel 7",
        ),
        profile(
            "6.1.157-android14-11-ga8b0b542991e-ab15601211",
            "Infinix GT 30 Pro",
            "TECNO Camon 40 Pro",
        ),
        profile(
            "6.1.157-android14-11-g82d681c9b06b-ab14634535",
            "Nothing Phone (3a) Pro (A059P)",
        ),
        profile(
            "6.1.157-android14-11-g27b608536f86-ab14702606",
            "Sharp AQUOS sense10 (SH-M33)",
        ),
        profile(
            "6.1.145-android14-11-geaa643a2c0ee-ab14763719",
            "Motorola Razr 50 Ultra",
            "Motorola Razr+ 2024",
        ),
        profile(
            "6.1.145-android14-11-g9b69cc399ae1-ab14819715",
            "Motorola Edge 60 Fusion",
        ),
        profile(
            "6.1.145-android14-11-g74d1702dab4d-ab14669069",
            "vivo T4",
            "iQOO 12",
        ),
        profile(
            "6.1.145-android14-11-g11c274d0441f-ab14259673",
            "RedMagic 9(S) Pro (REDMAGICOS11.0.5MR1_GB)",
        ),
        profile(
            "6.1.145-android14-11-g09f1c0074ad7-ab14226177",
            "Infinix Note 50s 5G",
            "Infinix GT 30",
        ),
        profile(
            "6.1.138-android14-11-g965475777129-mi",
            "REDMI K80",
        ),
        profile(
            "6.1.138-android14-11-g7b9e94e37cfa-mi",
            "Xiaomi Pad 7 Pro",
        ),
        profile(
            "6.1.138-android14-11-g6ab8c9a86a33-ab14396278",
            "POCO X6 Pro",
        ),
        profile(
            "6.1.138-android14-11-g51f8c580613d-ab13911623",
            "Redmi Note 14 Pro 5G",
            "POCO X7",
        ),
        profile(
            "6.1.138-android14-11-g44bda9e8f6e9-ab13792638",
            "POCO X6 Pro",
        ),
        profile(
            "6.1.138-android14-11-g2ecae636cf9b-ab14676408",
            "Lenovo Yoga Tab Plus (TB520FU)",
        ),
        profile(
            "6.1.138-android14-11-g151cf2b6bfbe-ab13719792",
            "Lenovo Xiaoxin Pad Pro 12.7 (TB375FC)",
        ),
        profile(
            "6.1.138-android14-11-g0c3d559bcd85-ab14529422",
            "Xiaomi 14",
        ),
        profile(
            "6.1.134-android14-11-maybe-dirty",
            "Boox Onyx NoteAir6C",
        ),
        profile(
            "6.1.118-android14-11-gca0ef6d17716-ab13624819",
            "Xiaomi 14",
        ),
        profile(
            "6.1.118-android14-11-ga3b9c44908dd-ab13320413",
            "Redmi Note 15 Pro+",
        ),
        profile(
            "6.1.115-android14-11-ga2521ca27699-ab13294383",
            "POCO X6 Pro",
        ),
        profile(
            "6.1.78-android14-11-gb6577b760481-ab12075023",
            "Redmi Note 14 Pro 5G",
        ),
        profile(
            "6.1.25-android14-11-maybe-dirty",
            "MEIZU 21",
            "MEIZU 21 Pro",
        ),
        profile(
            "5.15.206-android13-8-00056-g3f87b8704e9e-ab15683575",
            "ASUS Zenfone 10",
        ),
        profile(
            "5.15.194-android13-8-00019-gf4321180a397-ab15212794",
            "Xiaomi MIX Fold 3",
        ),
        profile(
            "5.15.189-android13-8-00016-g51bba4309aac-ab14546557",
            "Sony Xperia 1 V",
        ),
        profile(
            "5.15.189-android13-8-00004-g1c3825f8ac0a-ab14110541",
            "Sony Xperia 1 V",
        ),
        profile(
            "5.15.180-android13-8-00018-g9b2308ac0ad6-ab14563692",
            "Honor 400 (DNY-NX9)",
        ),
        profile(
            "5.15.178-android13-8-00025-g7feb0b0b7cd8-ab14134651",
            "Sharp AQUOS R8 SH-R80",
        ),
        profile(
            "5.15.178-android13-8-00021-g6f2f96be86b9-ab13729987",
            "Xiaomi MIX Fold 3",
        ),
        profile(
            "5.15.167-android13-8-00017-gb1f32b310a30-ab12826353",
            "Red Magic 8 Pro",
        ),
        profile(
            "5.15.119-android13-8-g6ff5097ee32a-ab1764665171",
            "MEIZU 21 Note",
        ),
        profile(
            "5.15.41-android13-8-g8dc4c75ab7d8-ab1673212412",
            "MEIZU 20 Pro · 推荐Shizuku",
        ),
        profile(
            "5.10.236-android12-9-00014-gb97c62c4e7d1-ab13436420",
            "Sony Xperia 5 IV",
        ),
    )

    /**
     * Model codes that vendors put in ro.product.model.
     *
     * A phone reports V2408A, not iQOO 13, so the marketing name has to be
     * matched through the code as well.
     */
    val aliases: Map<String, List<String>> = mapOf(
        "iQOO 13" to listOf("V2408A", "PD2408"),
        "Sony Xperia 5 IV" to listOf("SO-54C", "PDX-224"),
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
        note = "CVE-2026-43499 · 84 个内核 profile，按 uname -r 选",
        status = GsPayloadStatus.Built,
        mode = GsPayloadMode.KernelProfile,
        asset = "payload/lsprivilege",
        md5 = "",
        confAsset = null,
        confMd5 = null,
        binary = "lsprivilege",
    )
}
