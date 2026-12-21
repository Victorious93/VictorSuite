package com.termux.victor.hak5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanTurtleStatusTest {

    @Test
    fun everyStatusCommandIsReadOnly() {
        assertTrue(LanTurtleStatus.COMMANDS.isNotEmpty())
        LanTurtleStatus.COMMANDS.forEach { assertFalse(it.shell, LanTurtleStatus.looksLikeWrite(it.shell)) }
    }

    @Test
    fun writeGuardCatchesChangingCommands() {
        listOf("rm -rf /etc", "reboot", "opkg install x", "uci set a=b", "echo x > /etc/passwd", "ls; kill 1", "sed -i s/a/b/ f")
            .forEach { assertTrue(it, LanTurtleStatus.looksLikeWrite(it)) }
        assertFalse(LanTurtleStatus.looksLikeWrite("ls /etc/turtle/modules 2>/dev/null"))
    }

    @Test
    fun fingerprintMatchesOpenSshFormat() {
        val blob = "ssh-ed25519-test-key-blob".toByteArray()
        assertEquals("SHA256:g2hJJmhWdxW06cDDa68fo3RJJwyUQr8pp1a/hWJeVis", LanTurtleStatus.fingerprint(blob))
        assertEquals(
            "SHA256:g2hJJmhWdxW06cDDa68fo3RJJwyUQr8pp1a/hWJeVis",
            LanTurtleStatus.fingerprintOfBase64Key("c3NoLWVkMjU1MTktdGVzdC1rZXktYmxvYg==")
        )
        assertNull(LanTurtleStatus.fingerprintOfBase64Key("not base64!"))
    }

    @Test
    fun keyCheckIsTrustOnFirstUseThenStrict() {
        assertEquals(LanTurtleStatus.KeyCheck.FIRST_USE, LanTurtleStatus.checkKey(null, "SHA256:a"))
        assertEquals(LanTurtleStatus.KeyCheck.MATCH, LanTurtleStatus.checkKey("SHA256:a", "SHA256:a"))
        assertEquals(LanTurtleStatus.KeyCheck.CHANGED, LanTurtleStatus.checkKey("SHA256:a", "SHA256:b"))
    }

    @Test
    fun hostValidation() {
        assertTrue(LanTurtleStatus.isValidHost("172.16.84.1"))
        assertFalse(LanTurtleStatus.isValidHost("172.16.84.1;id"))
        assertFalse(LanTurtleStatus.isValidHost(""))
    }

    @Test
    fun parseModulesKeepsPlainNames() {
        assertEquals(listOf("autossh", "dnsspoof", "nmap-scan"), LanTurtleStatus.parseModules("autossh\n\ndnsspoof\nnmap-scan\n../evil name\n"))
    }

    @Test
    fun cleanCapsAndStripsControls() {
        assertEquals("a\tb\nc", LanTurtleStatus.clean("a\tb\u001b\nc\n".toByteArray()))
        val big = ByteArray(LanTurtleStatus.MAX_OUTPUT_BYTES + 100) { 'x'.code.toByte() }
        assertEquals(LanTurtleStatus.MAX_OUTPUT_BYTES, LanTurtleStatus.clean(big).length)
    }

    @Test
    fun packetSquirrelCommandsAreReadOnly() {
        assertTrue(LanTurtleStatus.PACKET_SQUIRREL_COMMANDS.isNotEmpty())
        LanTurtleStatus.PACKET_SQUIRREL_COMMANDS.forEach { assertFalse(it.shell, LanTurtleStatus.looksLikeWrite(it.shell)) }
    }

    @Test
    fun packetSquirrelWebUrl() {
        assertEquals("http://172.16.32.1:1471/", LanTurtleStatus.webUrl("172.16.32.1"))
        assertEquals("http://[fe80::1]:1471/", LanTurtleStatus.webUrl("fe80::1"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun webUrlRejectsInjectedHost() {
        LanTurtleStatus.webUrl("172.16.32.1/evil?x=")
    }
}
