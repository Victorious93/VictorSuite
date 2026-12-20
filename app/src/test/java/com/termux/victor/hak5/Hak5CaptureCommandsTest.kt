package com.termux.victor.hak5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class Hak5CaptureCommandsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val dir = File("/data/data/com.termux/files/home/captures")
    // 2026-12-19 16:58:23 UTC
    private val t = 1_797_699_503_000L

    @Test
    fun fileNameIsUtcAndValid() {
        val name = Hak5CaptureCommands.fileName(t, "eth0")
        assertEquals("plunderbug-20261219-165823-eth0.pcap", name)
        assertTrue(Hak5CaptureCommands.isCaptureFileName(name))
    }

    @Test
    fun startScriptExecsTcpdumpWithQuotedArgs() {
        val out = File(dir, Hak5CaptureCommands.fileName(t, "eth0"))
        val s = Hak5CaptureCommands.startScript("/data/data/com.termux/files/usr/bin/tcpdump", "eth0", out, File(dir, ".capture.pid"))
        assertEquals(
            "echo \$\$ > '/data/data/com.termux/files/home/captures/.capture.pid'; " +
                "exec '/data/data/com.termux/files/usr/bin/tcpdump' -i 'eth0' -n -U -s 0 " +
                "-w '/data/data/com.termux/files/home/captures/plunderbug-20261219-165823-eth0.pcap'",
            s
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInterfaceWithShellCharacters() {
        Hak5CaptureCommands.fileName(t, "eth0;reboot")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsQuoteInPath() {
        val out = File("/sdcard/it's", Hak5CaptureCommands.fileName(t, "eth0"))
        Hak5CaptureCommands.startScript("/system/bin/tcpdump", "eth0", out, File("/tmp/p"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutputThatIsNotACaptureFile() {
        Hak5CaptureCommands.startScript("/system/bin/tcpdump", "eth0", File(dir, "notes.txt"), File(dir, ".p"))
    }

    @Test
    fun stopScriptSignalsAndHandsFileToApp() {
        val out = File(dir, Hak5CaptureCommands.fileName(t, "eth1"))
        assertEquals(
            "kill -INT 4242; sleep 1; chown 10123:10123 '${out.path}'; chmod 600 '${out.path}'",
            Hak5CaptureCommands.stopScript("4242", out, 10123)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun stopScriptRejectsBadPid() {
        Hak5CaptureCommands.stopScript("1; rm -rf /", File(dir, Hak5CaptureCommands.fileName(t, "eth0")), 10123)
    }

    @Test
    fun parsePid() {
        assertEquals("812", Hak5CaptureCommands.parsePid("812\n"))
        assertNull(Hak5CaptureCommands.parsePid("0"))
        assertNull(Hak5CaptureCommands.parsePid("abc"))
        assertNull(Hak5CaptureCommands.parsePid(null))
    }

    @Test
    fun capsStopAtSizeOrTime() {
        assertFalse(Hak5CaptureCommands.overCap(10, 0, 1000))
        assertTrue(Hak5CaptureCommands.overCap(Hak5CaptureCommands.MAX_BYTES, 0, 1000))
        assertTrue(Hak5CaptureCommands.overCap(0, 0, Hak5CaptureCommands.MAX_DURATION_MS))
    }

    @Test
    fun listKeepsOnlyCapturesNewestFirst() {
        val d = tmp.newFolder("captures")
        File(d, "plunderbug-20261219-100000-eth0.pcap").writeText("a")
        File(d, "plunderbug-20261219-120000-eth0.pcap").writeText("b")
        File(d, ".capture.pid").writeText("1")
        File(d, "other.pcap").writeText("c")
        assertEquals(
            listOf("plunderbug-20261219-120000-eth0.pcap", "plunderbug-20261219-100000-eth0.pcap"),
            Hak5CaptureCommands.list(d).map { it.name }
        )
    }

    @Test
    fun tcpdumpSearchOrderPrefersTermux() {
        assertEquals("/p/bin/tcpdump", Hak5CaptureCommands.tcpdumpCandidates("/p").first())
    }
}
