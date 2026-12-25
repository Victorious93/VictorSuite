package com.termux.victor.pc

import com.termux.victor.pc.ssh.PcTerminalCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcTerminalCommandTest {
    private val prefix = "/data/data/com.termux/files/usr"
    private val home = "/data/data/com.termux/files/home"

    private fun argv(user: String = "vic", host: String = "192.168.1.5", port: Int = 22, p: String = prefix, h: String = home) =
        PcTerminalCommand.argv(user, host, port, p, h)

    @Test
    fun buildsTheLineFromThePlanWithAbsolutePaths() {
        assertEquals(
            "ssh -o IdentityAgent=$prefix/var/run/victorpc/agent.sock -o IdentitiesOnly=yes " +
                "-o UserKnownHostsFile=$home/.ssh/victorpc_known_hosts -o StrictHostKeyChecking=yes " +
                "-o PreferredAuthentications=publickey -p 22 vic@192.168.1.5",
            PcTerminalCommand.shellLine("vic", "192.168.1.5", 22, prefix, home),
        )
    }

    @Test
    fun otherPortAndTailnetNameAreCarried() {
        val a = argv(host = "pc.tail1234.ts.net", port = 2222)!!
        assertEquals("2222", a[a.indexOf("-p") + 1])
        assertEquals("vic@pc.tail1234.ts.net", a.last())
    }

    @Test
    fun hostKeyCheckingIsNeverOffAndNoPasswordIsPossible() {
        val line = PcTerminalCommand.shellLine("vic", "pc.local", 22, prefix, home)!!
        assertFalse(line.contains("StrictHostKeyChecking=no"))
        assertFalse(line.contains("accept-new"))
        assertFalse(line.contains("/dev/null"))
        assertFalse(line.contains("sshpass"))
        assertFalse(line.contains("PasswordAuthentication=yes"))
        assertTrue(line.contains("StrictHostKeyChecking=yes"))
        assertTrue(line.contains("IdentitiesOnly=yes"))
    }

    @Test
    fun anOptionLookalikeUserOrHostIsRefused() {
        assertNull(argv(user = "-oProxyCommand=id"))
        assertNull(argv(host = "-oProxyCommand=id"))
        assertNull(argv(user = "vic -p 1"))
        assertNull(argv(host = "pc.local;reboot"))
        assertNull(argv(host = "pc local"))
        assertNull(argv(user = "vic@evil", host = "pc.local"))
        assertNull(argv(user = ""))
        assertNull(argv(host = ""))
    }

    @Test
    fun badPortsAreRefused() {
        assertNull(argv(port = 0))
        assertNull(argv(port = 65536))
        assertNull(argv(port = -1))
        assertNotNull(argv(port = 65535))
        assertNotNull(argv(port = 1))
    }

    @Test
    fun unsafePathsAreRefused() {
        assertNull(argv(p = "usr"))
        assertNull(argv(p = "$prefix/"))
        assertNull(argv(p = "/data/../etc"))
        assertNull(argv(p = "/data/data/com.termux/files/usr dir"))
        assertNull(argv(h = "/home/\$HOME"))
        assertNull(argv(h = "/home/x'y"))
        assertNull(argv(h = ""))
    }

    @Test
    fun anIpv6LiteralIsAcceptedAsOneArgument() {
        val a = argv(host = "fd7a:115c:a1e0::1")!!
        assertEquals("vic@fd7a:115c:a1e0::1", a.last())
    }

    @Test
    fun noArgumentNeedsQuotingSoTheLineIsPlain() {
        val line = PcTerminalCommand.shellLine("vic", "pc.local", 22, prefix, home)!!
        assertFalse(line.contains("'"))
    }
}
