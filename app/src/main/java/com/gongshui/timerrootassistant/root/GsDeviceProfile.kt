package com.gongshui.timerrootassistant.root

/**
 * One device a chain has been tested on.
 *
 * A profile is the unit of support.  It says which devices the chain may run
 * on, which kernel lines it understands, and which builds belong to it; the
 * executor no longer knows any model or kernel by heart.  Adding a device is
 * adding a profile and its payloads, not teaching the flow a new name.
 */
data class GsDeviceProfile(
    val id: String,
    val name: String,
    /** Model, device or product names that identify the device. */
    val models: List<String>,
    /** Kernel releases this chain was built for; a "-4k" page variant is accepted. */
    val kernels: List<String>,
    /** What the profile is, in one line for the interface. */
    val note: String,
    /** The builds this chain has, oldest first. */
    val versions: List<GsPayloadVersion>,
) {
    /** The build that is verified end to end, if there is one. */
    val verified: GsPayloadVersion
        get() = versions.firstOrNull { it.status == GsPayloadStatus.Verified } ?: versions.first()

    /**
     * Whether the identity read from the device belongs to this profile.
     *
     * The model side is deliberately loose: a vendor may put the same tablet
     * under a model, a device and a product name that do not match each other.
     * The kernel side is strict: an offset table built for one kernel line is
     * not safe on another.
     */
    fun matches(
        model: String,
        device: String,
        product: String,
        fingerprint: String,
        kernel: String,
    ): Boolean {
        val identity = listOf(model, device, product, fingerprint)
        val modelHit = models.any { needle ->
            needle.isNotBlank() && identity.any { it.contains(needle, ignoreCase = true) }
        }
        val kernelHit = kernels.any { line ->
            line.isNotBlank() && (kernel == line || kernel == "$line-4k" || kernel.startsWith("$line-"))
        }
        return modelHit && kernelHit
    }
}

/**
 * Every profile this build knows.
 *
 * Two families today: the in-house vivo chain, and the GhostLock kernel
 * profiles whose payload is bundled.  The list is the extension point: a new
 * device arrives with its own payloads, its own kernel lines and its own note.
 */
object GsDeviceCatalogue {

    val iqooPad2 = GsDeviceProfile(
        id = "iqoo-pad2",
        name = "iQOO Pad 2",
        models = listOf("iPA2453", "DPD2345", "iQOO Pad2"),
        kernels = listOf("6.1.172-android14-11-maybe-dirty"),
        note = "V19.1 已在实机取得 uid=0；v12–v49 是同一条 CVE-2026-98260 链的版本目录。",
        versions = GsPayloadCatalogue.versions,
    )

    /**
     * The kernel chain through its CLI.
     *
     * The kernel list is the profile table itself: a device is inside this
     * profile only when its exact `uname -r` has a bundled offset profile.
     */
    val ghostLock = GsDeviceProfile(
        id = "ghostlock",
        name = "内核链",
        models = GsGhostLockCatalogue.profiles.flatMap { it.devices }.distinct(),
        kernels = GsGhostLockCatalogue.releases,
        note = "CVE-2026-43499；按 uname -r 选择内置 profile，root 后由 bootstrap 建立命令通道。",
        versions = listOf(GsGhostLockCatalogue.version),
    )

    val profiles: List<GsDeviceProfile> = listOf(iqooPad2, ghostLock)

    fun byId(id: String): GsDeviceProfile? = profiles.firstOrNull { it.id == id }

    /**
     * The first profile whose identity and kernel both match.
     *
     * The GhostLock profile falls back to the kernel alone: its unit of
     * support is the exact build, and vendors put model codes rather than
     * marketing names in `ro.product.model`.  A kernel without a bundled
     * profile still returns null, so the fallback never widens the set of
     * kernels the app will run.
     *
     * [imported] says the user brought a profile for this exact kernel.  That
     * profile carries the same header a bundled one does and the flow checks
     * it again against `uname -r` before it runs, so the kernel chain is
     * usable for a build the package does not ship.  Without the flag the
     * answer stays null, exactly as before.
     */
    fun match(
        model: String,
        device: String,
        product: String,
        fingerprint: String,
        kernel: String,
        imported: Boolean = false,
    ): GsDeviceProfile? = profiles.firstOrNull {
        it.matches(model, device, product, fingerprint, kernel)
    } ?: ghostLock.takeIf { imported || GsGhostLockCatalogue.byKernel(kernel) != null }
}
