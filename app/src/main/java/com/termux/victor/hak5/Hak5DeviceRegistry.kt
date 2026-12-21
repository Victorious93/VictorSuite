package com.termux.victor.hak5

/**
 * One list of every Hak5 device VictorSuite supports (plan D4: all Hak5 devices live in
 * VictorSuite behind the same authorized-use gate and the same audit log).
 *
 * Pure Kotlin so it can be unit tested without Android. The Hak5 screen renders one row
 * per entry; a device whose phase has not shipped shows as "planned" and opens nothing.
 *
 * Addresses are the vendor's documented defaults and are only suggestions: the user can
 * override them once the device's own screen exists.
 */
enum class Hak5Transport {
    /** JSON over HTTP to the device's management address. */
    HTTP,
    /** The device shows up as a USB Ethernet interface on the phone; nothing to command. */
    USB_NIC,
    /** SSH to the device after it shows up as a USB Ethernet interface. */
    SSH_OVER_USB_NIC
}

enum class Hak5DeviceStatus {
    /** The device's screen is built and usable in this release. */
    AVAILABLE,
    /** Planned in a later phase of docs/HAK5_COMPANION_PLAN.md; nothing to open yet. */
    PLANNED
}

data class Hak5Device(
    val id: String,
    val displayName: String,
    val transport: Hak5Transport,
    /** Vendor default management address, or null when the device has none (Plunder Bug). */
    val defaultHost: String?,
    val defaultPort: Int?,
    /** Plan phase that delivers this device (H1..H5). */
    val phase: String,
    val status: Hak5DeviceStatus,
    /** One plain sentence: what VictorSuite does with this device. */
    val role: String,
    /** True when the device can send traffic onto the network under test. */
    val canTransmit: Boolean
) {
    init {
        require(id.matches(Regex("[a-z0-9_]+"))) { "device id must be lower snake case: $id" }
        require((defaultHost == null) == (defaultPort == null)) {
            "host and port are set together or not at all: $id"
        }
        require(defaultPort == null || defaultPort in 1..65535) { "bad port for $id" }
        require(phase.matches(Regex("H[1-9]"))) { "phase must look like H1..H9: $id" }
    }

    val isOpenable: Boolean get() = status == Hak5DeviceStatus.AVAILABLE

    fun addressLabel(): String? =
        if (defaultHost != null && defaultPort != null) "$defaultHost:$defaultPort" else null
}

object Hak5DeviceRegistry {

    const val PINEAPPLE_TETRA = "pineapple_tetra"
    const val PLUNDER_BUG = "plunder_bug"
    const val LAN_TURTLE = "lan_turtle"
    const val PACKET_SQUIRREL = "packet_squirrel"

    val devices: List<Hak5Device> = listOf(
        Hak5Device(
            id = PINEAPPLE_TETRA,
            displayName = "WiFi Pineapple Tetra",
            transport = Hak5Transport.HTTP,
            defaultHost = Hak5ConfigStore.DEFAULT_HOST,
            defaultPort = Hak5ConfigStore.DEFAULT_PORT,
            phase = "H1",
            status = Hak5DeviceStatus.AVAILABLE,
            role = "Connect over Wi-Fi or LAN, check status, list modules and run confirmed actions.",
            canTransmit = true
        ),
        Hak5Device(
            id = PLUNDER_BUG,
            displayName = "Plunder Bug",
            transport = Hak5Transport.USB_NIC,
            defaultHost = null,
            defaultPort = null,
            phase = "H3",
            status = Hak5DeviceStatus.AVAILABLE,
            role = "Spot the USB tap, then start and stop a passive packet capture to a file.",
            canTransmit = false
        ),
        Hak5Device(
            id = LAN_TURTLE,
            displayName = "LAN Turtle",
            transport = Hak5Transport.SSH_OVER_USB_NIC,
            defaultHost = "172.16.84.1",
            defaultPort = 22,
            phase = "H4",
            status = Hak5DeviceStatus.AVAILABLE,
            role = "Read status and module list over SSH, read-only first.",
            canTransmit = true
        ),
        Hak5Device(
            id = PACKET_SQUIRREL,
            displayName = "Packet Squirrel Mark II",
            transport = Hak5Transport.SSH_OVER_USB_NIC,
            defaultHost = "172.16.32.1",
            defaultPort = 22,
            phase = "H5",
            status = Hak5DeviceStatus.AVAILABLE,
            role = "Read status over SSH and open the device's own web page.",
            canTransmit = true
        )
    )

    init {
        val ids = devices.map { it.id }
        require(ids.size == ids.toSet().size) { "duplicate Hak5 device id" }
    }

    fun byId(id: String): Hak5Device? = devices.firstOrNull { it.id == id }

    fun available(): List<Hak5Device> = devices.filter { it.isOpenable }

    fun planned(): List<Hak5Device> = devices.filter { !it.isOpenable }

    /** Audit-log detail for a tap on a device row; never includes secrets. */
    fun auditDetail(device: Hak5Device): String =
        "device=${device.id} status=${device.status.name.lowercase()} phase=${device.phase}"
}
