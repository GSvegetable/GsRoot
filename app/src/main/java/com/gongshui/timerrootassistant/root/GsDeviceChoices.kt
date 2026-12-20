package com.gongshui.timerrootassistant.root

/**
 * The devices a user may pick by hand.
 *
 * Automatic matching reads the model and the kernel from the phone.  Vendors
 * put model codes in `ro.product.model`, so a real phone can fall outside the
 * name list even when its kernel is supported.  This list is the manual
 * override: it chooses which chain the app arms, and the chain still checks
 * the kernel before it runs anything.
 *
 * The rows come from the bundled kernel profiles, so every device here has an
 * offset profile inside the APK.  Devices are grouped by brand because the
 * list is now as long as upstream's.
 */
object GsDeviceChoices {

    /** One selectable device. */
    data class Choice(
        val id: String,
        val name: String,
        val profileId: String,
        /** The release when the device stands on exactly one, else null. */
        val kernel: String?,
        /** Every release this device is recorded on, newest first. */
        val kernels: List<String> = emptyList(),
    )

    /** A family of devices, shown under one heading. */
    data class Group(val title: String, val choices: List<Choice>)

    private val brandOrder = listOf(
        "vivo / iQOO",
        "Xiaomi / REDMI / POCO",
        "OPPO",
        "OnePlus",
        "Google Pixel",
        "Honor",
        "Motorola",
        "Sony",
        "MEIZU",
        "Lenovo",
        "ASUS",
        "Nothing",
        "Infinix / TECNO",
        "Sharp",
        "Red Magic",
        "Boox",
        "nubia",
        "运营商机型",
        "其他",
    )

    private fun brandOf(device: String): String = when {
        device.startsWith("vivo") || device.startsWith("iQOO") -> "vivo / iQOO"
        device.startsWith("Xiaomi") || device.startsWith("REDMI") ||
            device.startsWith("Redmi") || device.startsWith("POCO") -> "Xiaomi / REDMI / POCO"
        device.startsWith("OPPO") -> "OPPO"
        device.startsWith("OnePlus") -> "OnePlus"
        device.startsWith("Google") -> "Google Pixel"
        device.startsWith("Honor") -> "Honor"
        device.startsWith("Motorola") -> "Motorola"
        device.startsWith("Sony") -> "Sony"
        device.startsWith("MEIZU") -> "MEIZU"
        device.startsWith("Lenovo") -> "Lenovo"
        device.startsWith("ASUS") || device.startsWith("Zenfone") -> "ASUS"
        device.startsWith("Nothing") -> "Nothing"
        device.startsWith("CMF") -> "Nothing"
        device.startsWith("Infinix") || device.startsWith("TECNO") -> "Infinix / TECNO"
        device.startsWith("Sharp") -> "Sharp"
        device.startsWith("Red Magic") || device.startsWith("RedMagic") -> "Red Magic"
        device.startsWith("Boox") -> "Boox"
        device.startsWith("NX") -> "nubia"
        device.startsWith("Telekom") || device.startsWith("T-Mobile") -> "运营商机型"
        else -> "其他"
    }

    private val ghostChoices: List<Choice> =
        GsGhostLockCatalogue.profiles
            .flatMap { profile -> profile.devices.map { device -> device to profile.release } }
            .groupBy({ it.first }, { it.second })
            .map { (device, kernels) ->
                Choice(
                    id = "gl:" + device,
                    name = device,
                    profileId = "ghostlock",
                    kernel = kernels.singleOrNull(),
                    kernels = kernels,
                )
            }

    val groups: List<Group> = buildList {
        add(
            Group(
                title = "Vivo TimerRoot",
                choices = listOf(Choice("vivo:iqoo-pad2", "iQOO Pad 2", "iqoo-pad2", "6.1.172")),
            ),
        )
        val byBrand = ghostChoices.groupBy { brandOf(it.name) }
        val titles = brandOrder.filter { byBrand.containsKey(it) } +
            byBrand.keys.filter { it !in brandOrder }
        titles.forEach { title ->
            add(
                Group(
                    title = "内核链 · " + title,
                    choices = byBrand.getValue(title).sortedBy { it.name },
                ),
            )
        }
    }

    fun byId(id: String?): Choice? = id?.let { key ->
        groups.asSequence()
            .flatMap { it.choices.asSequence() }
            .firstOrNull { it.id == key }
    }

    /** The kernel line(s) for a one-line row. */
    fun kernelShort(choice: Choice): String {
        val releases = choice.kernels.ifEmpty { listOfNotNull(choice.kernel) }
        if (releases.isEmpty()) return "按内核匹配"
        val families = releases.map { it.substringBefore("-android").ifBlank { it } }.distinct()
        return when {
            families.size == 1 && releases.size == 1 -> families.first()
            families.size == 1 -> families.first() + " · " + releases.size + " 个构建"
            families.size == 2 -> families.joinToString(" / ")
            else -> families.size.toString() + " 个内核"
        }
    }
}
