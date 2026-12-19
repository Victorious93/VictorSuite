package com.termux.victor.hak5

import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Plan phase H2: spot a Hak5 device that shows up as a USB Ethernet interface.
 *
 * Read-only. It lists `/sys/class/net`, keeps interfaces whose `device` link points at a USB
 * device, reads that device's `idVendor`/`idProduct`, and looks at the interface's IPv4
 * addresses. It never brings an interface up, sends a packet or needs root.
 *
 * Matching is a best guess and is labelled as one in the UI:
 * - an IPv4 address in 172.16.84.0/24 (the LAN Turtle's documented management network)
 *   means "likely LAN Turtle";
 * - an ASIX AX88772B/C (0b95:772b, the chip Hak5 documents for the Plunder Bug) with no
 *   address on that network means "likely Plunder Bug";
 * - any other USB Ethernet interface is listed as "USB Ethernet" so the user can still pick it.
 * Which chip the LAN Turtle shows to the phone is not confirmed yet, so it is matched by its
 * address, not by USB id.
 */
data class UsbNicSnapshot(
    val name: String,
    /** Four lower-case hex digits, or null when sysfs would not say. */
    val usbVendorId: String?,
    val usbProductId: String?,
    val ipv4: List<String>,
    /** Contents of `operstate`, such as "up", "down" or "unknown". */
    val operState: String?
)

enum class UsbNicGuess { LIKELY_LAN_TURTLE, LIKELY_PLUNDER_BUG, USB_ETHERNET }

data class UsbNicMatch(
    val snapshot: UsbNicSnapshot,
    val guess: UsbNicGuess,
    /** Registry id of the device this most likely is, or null for a plain USB Ethernet adapter. */
    val deviceId: String?
) {
    fun usbIdLabel(): String? {
        val v = snapshot.usbVendorId ?: return null
        val p = snapshot.usbProductId ?: return null
        return "$v:$p"
    }
}

object Hak5UsbNicClassifier {

    const val ASIX_VENDOR = "0b95"
    /** AX88772B and AX88772C report the same product id. */
    const val ASIX_AX88772B_C = "772b"
    const val LAN_TURTLE_SUBNET_PREFIX = "172.16.84."

    fun classify(s: UsbNicSnapshot): UsbNicMatch {
        if (s.ipv4.any { it.startsWith(LAN_TURTLE_SUBNET_PREFIX) }) {
            return UsbNicMatch(s, UsbNicGuess.LIKELY_LAN_TURTLE, Hak5DeviceRegistry.LAN_TURTLE)
        }
        if (s.usbVendorId == ASIX_VENDOR && s.usbProductId == ASIX_AX88772B_C) {
            return UsbNicMatch(s, UsbNicGuess.LIKELY_PLUNDER_BUG, Hak5DeviceRegistry.PLUNDER_BUG)
        }
        return UsbNicMatch(s, UsbNicGuess.USB_ETHERNET, null)
    }

    /** Hak5-looking matches first, then the rest by interface name. */
    fun classifyAll(snapshots: List<UsbNicSnapshot>): List<UsbNicMatch> =
        snapshots.map(::classify).sortedWith(compareBy({ it.guess.ordinal }, { it.snapshot.name }))

    /** sysfs gives ids like "0b95\n"; keep exactly four hex digits or drop the value. */
    fun normalizeUsbId(raw: String?): String? {
        val t = raw?.trim()?.lowercase() ?: return null
        return if (t.matches(Regex("[0-9a-f]{4}"))) t else null
    }

    /** Audit-log detail: interface, usb id and guess. No addresses. */
    fun auditDetail(m: UsbNicMatch): String =
        "if=${m.snapshot.name} usb=${m.usbIdLabel() ?: "unknown"} guess=${m.guess.name.lowercase()}"
}

/**
 * Reads USB Ethernet interfaces from sysfs. [sysRoot] and [ipv4Of] are parameters so tests
 * can point at a fake tree.
 */
class SysfsUsbNicReader(
    private val sysRoot: File = File("/sys"),
    private val ipv4Of: (String) -> List<String> = ::systemIpv4
) {
    fun read(): List<UsbNicSnapshot> {
        val netDir = File(sysRoot, "class/net")
        val names = netDir.list()?.sorted() ?: return emptyList()
        return names.mapNotNull { name -> snapshot(netDir, name) }
    }

    private fun snapshot(netDir: File, name: String): UsbNicSnapshot? {
        if (!name.matches(Regex("[A-Za-z0-9_.@-]{1,32}"))) return null
        val ifDir = File(netDir, name)
        val device = File(ifDir, "device")
        if (!device.exists()) return null
        val resolved = try { device.canonicalFile } catch (_: Exception) { return null }
        if (!resolved.path.contains("/usb")) return null
        // device -> the USB interface (e.g. 1-1:1.0); the USB device that owns the ids is its parent.
        val usbDevice = resolved.parentFile ?: return null
        val vendor = Hak5UsbNicClassifier.normalizeUsbId(readSmall(File(usbDevice, "idVendor")))
        val product = Hak5UsbNicClassifier.normalizeUsbId(readSmall(File(usbDevice, "idProduct")))
        val oper = readSmall(File(ifDir, "operstate"))?.trim()?.takeIf { it.isNotEmpty() }
        return UsbNicSnapshot(name, vendor, product, ipv4Of(name), oper)
    }

    private fun readSmall(f: File): String? = try {
        if (f.isFile && f.canRead()) f.readText().take(64) else null
    } catch (_: Exception) {
        null
    }

    companion object {
        fun systemIpv4(name: String): List<String> = try {
            NetworkInterface.getByName(name)?.inetAddresses?.toList()
                ?.filterIsInstance<Inet4Address>()
                ?.mapNotNull { it.hostAddress }
                ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
