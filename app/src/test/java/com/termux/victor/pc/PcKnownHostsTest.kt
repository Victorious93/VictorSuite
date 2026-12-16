package com.termux.victor.pc

import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.ssh.PcKnownHosts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PcKnownHostsTest {

    private fun lenPrefixed(b: ByteArray): ByteArray =
        java.nio.ByteBuffer.allocate(4).putInt(b.size).array() + b

    private fun key(type: String, seed: Int): String {
        val body = ByteArray(32) { (it + seed).toByte() }
        val blob = lenPrefixed(type.toByteArray()) + lenPrefixed(body)
        return type + " " + java.util.Base64.getEncoder().encodeToString(blob)
    }

    private val good = key("ssh-ed25519", 1)
    private val pins = listOf(SshWire.hostKeyForm(good)!!)

    @Test
    fun pinnedKeyOnDefaultPortGivesPlainHost() {
        assertEquals("192.168.1.5 $good\n", PcKnownHosts.line("192.168.1.5", 22, good, pins))
    }

    @Test
    fun otherPortUsesBracketForm() {
        assertEquals("[pc.local]:2222 $good\n", PcKnownHosts.line("pc.local", 2222, good, pins))
    }

    @Test
    fun unpinnedOrChangedKeyWritesNothing() {
        assertNull(PcKnownHosts.line("pc.local", 22, key("ssh-ed25519", 2), pins))
        assertNull(PcKnownHosts.line("pc.local", 22, key("ssh-rsa", 1), pins))
    }

    @Test
    fun keyWithCommentOrJunkIsRefused() {
        assertNull(PcKnownHosts.line("pc.local", 22, "$good me@host", pins))
        assertNull(PcKnownHosts.line("pc.local", 22, "nonsense", pins))
    }

    @Test
    fun hostsThatCouldChangeTheMeaningOfTheLineAreRefused() {
        for (h in listOf("", "a b", "a,b", "*.lan", "!pc", "|1|x|y", "pc\nother", "#pc", "[pc]", "pc/x")) {
            assertNull("host '$h'", PcKnownHosts.line(h, 22, good, pins))
        }
        assertNull(PcKnownHosts.line("pc.local", 0, good, pins))
        assertNull(PcKnownHosts.line("pc.local", 70000, good, pins))
    }
}
