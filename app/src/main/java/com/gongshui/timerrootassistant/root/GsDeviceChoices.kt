package com.gongshui.timerrootassistant.root

/**
 * The devices a user may pick by hand.
 *
 * Automatic matching reads the model and the kernel from the phone.  Vendors
 * put model codes in `ro.product.model`, so a real phone can fall outside the
 * name list even when its kernel is supported.  This list is the manual
 * override: it chooses which chain the app arms, and the chain still checks
 * the kernel before it runs anything.
 */
object GsDeviceChoices {

    /** One selectable device. */
    data class Choice(
        val id: String,
        val name: String,
        val profileId: String,
        /** The first kernel the profile lists for this device, for display only. */
        val kernel: String?,
    )

    /** A family of devices, shown under one heading. */
    data class Group(val title: String, val choices: List<Choice>)

    val groups: List<Group> = listOf(
        Group(
            title = "Vivo TimerRoot",
            choices = listOf(
                Choice("vivo:iqoo-pad2", "iQOO Pad 2", "iqoo-pad2", "6.1.172"),
            ),
        ),
        Group(
            title = "GhostLock · LSPrivilege",
            choices = GsGhostLockCatalogue.profiles
                .flatMap { profile ->
                    profile.devices.map { device ->
                        Choice("gl:$device", device, "ghostlock", profile.release)
                    }
                }
                .distinctBy { it.name }
                .sortedBy { it.name },
        ),
    )

    fun byId(id: String?): Choice? = id?.let { key ->
        groups.asSequence()
            .flatMap { it.choices.asSequence() }
            .firstOrNull { it.id == key }
    }

    /** A kernel string cut to the release, for a one-line row. */
    fun kernelShort(kernel: String?): String {
        if (kernel == null) return "多个内核"
        return kernel.substringBefore("-android").ifBlank { kernel }
    }
}
