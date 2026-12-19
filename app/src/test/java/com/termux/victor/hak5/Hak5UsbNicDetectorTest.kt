package com.termux.victor.hak5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class Hak5UsbNicDetectorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun snap(name: String, v: String?, p: String?, ip: List<String> = emptyList()) =
        UsbNicSnapshot(name, v, p, ip, "up")

    @Test
    fun asixAx88772cWithoutTurtleAddressIsLikelyPlunderBug() {
        val m = Hak5UsbNicClassifier.classify(snap("eth0", "0b95", "772b"))
        assertEquals(UsbNicGuess.LIKELY_PLUNDER_BUG, m.guess)
        assertEquals(Hak5DeviceRegistry.PLUNDER_BUG, m.deviceId)
    }

    @Test
    fun turtleSubnetWinsOverUsbId() {
        val m = Hak5UsbNicClassifier.classify(snap("eth1", "0b95", "772b", listOf("172.16.84.152")))
        assertEquals(UsbNicGuess.LIKELY_LAN_TURTLE, m.guess)
        assertEquals(Hak5DeviceRegistry.LAN_TURTLE, m.deviceId)
    }

    @Test
    fun otherAdapterIsPlainUsbEthernet() {
        val m = Hak5UsbNicClassifier.classify(snap("eth0", "0bda", "8153", listOf("192.168.1.20")))
        assertEquals(UsbNicGuess.USB_ETHERNET, m.guess)
        assertNull(m.deviceId)
    }

    @Test
    fun nearbySubnetIsNotTurtle() {
        val m = Hak5UsbNicClassifier.classify(snap("eth0", null, null, listOf("172.16.8.4")))
        assertEquals(UsbNicGuess.USB_ETHERNET, m.guess)
    }

    @Test
    fun classifyAllPutsHak5MatchesFirst() {
        val out = Hak5UsbNicClassifier.classifyAll(
            listOf(snap("eth9", "0bda", "8153"), snap("eth2", "0b95", "772b"), snap("eth3", null, null, listOf("172.16.84.10")))
        )
        assertEquals(listOf("eth3", "eth2", "eth9"), out.map { it.snapshot.name })
    }

    @Test
    fun normalizeUsbIdKeepsOnlyFourHexDigits() {
        assertEquals("0b95", Hak5UsbNicClassifier.normalizeUsbId("0B95\n"))
        assertNull(Hak5UsbNicClassifier.normalizeUsbId("0b9"))
        assertNull(Hak5UsbNicClassifier.normalizeUsbId("zzzz"))
        assertNull(Hak5UsbNicClassifier.normalizeUsbId(null))
    }

    @Test
    fun auditDetailHasNoAddress() {
        val d = Hak5UsbNicClassifier.auditDetail(
            Hak5UsbNicClassifier.classify(snap("eth1", "0b95", "772b", listOf("172.16.84.152")))
        )
        assertEquals("if=eth1 usb=0b95:772b guess=likely_lan_turtle", d)
        assertFalse(d.contains("172.16"))
    }

    // --- sysfs reader against a fake tree ---------------------------------------------------

    private fun fakeUsbNic(sys: File, name: String, vendor: String, product: String) {
        val usbDev = File(sys, "devices/platform/soc/a600000.usb/usb1/1-1").apply { mkdirs() }
        File(usbDev, "idVendor").writeText("$vendor\n")
        File(usbDev, "idProduct").writeText("$product\n")
        val usbIf = File(usbDev, "1-1:1.0").apply { mkdirs() }
        val ifDir = File(sys, "class/net/$name").apply { mkdirs() }
        File(ifDir, "operstate").writeText("up\n")
        Files.createSymbolicLink(File(ifDir, "device").toPath(), usbIf.toPath())
    }

    @Test
    fun readerFindsUsbNicAndSkipsOthers() {
        val sys = tmp.newFolder("sys")
        fakeUsbNic(sys, "eth0", "0B95", "772b")
        // Wi-Fi: device link to a non-USB bus.
        val pci = File(sys, "devices/platform/soc/wlan").apply { mkdirs() }
        val wlan = File(sys, "class/net/wlan0").apply { mkdirs() }
        Files.createSymbolicLink(File(wlan, "device").toPath(), pci.toPath())
        // Loopback: no device link at all.
        File(sys, "class/net/lo").mkdirs()

        val out = SysfsUsbNicReader(sys) { if (it == "eth0") listOf("10.0.0.5") else emptyList() }.read()
        assertEquals(1, out.size)
        val e = out[0]
        assertEquals("eth0", e.name)
        assertEquals("0b95", e.usbVendorId)
        assertEquals("772b", e.usbProductId)
        assertEquals(listOf("10.0.0.5"), e.ipv4)
        assertEquals("up", e.operState)
    }

    @Test
    fun readerReturnsEmptyWhenSysfsIsUnreadable() {
        val out = SysfsUsbNicReader(File(tmp.root, "missing")) { emptyList() }.read()
        assertTrue(out.isEmpty())
    }
}
