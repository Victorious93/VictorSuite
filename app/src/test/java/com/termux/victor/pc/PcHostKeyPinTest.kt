package com.termux.victor.pc

import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.ssh.PcHostKeyPin
import com.termux.victor.pc.ssh.PcHostKeyPin.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class PcHostKeyPinTest {

    private fun lenPrefixed(b: ByteArray): ByteArray =
        java.nio.ByteBuffer.allocate(4).putInt(b.size).array() + b

    private fun key(type: String, seed: Int): String {
        val name = type.toByteArray()
        val body = ByteArray(32) { (it + seed).toByte() }
        val blob = lenPrefixed(name) + lenPrefixed(body)
        return type + " " + java.util.Base64.getEncoder().encodeToString(blob)
    }

    private fun pin(publicKey: String) = SshWire.hostKeyForm(publicKey)!!

    @Test
    fun aPinnedKeyIsAccepted() {
        val k = key("ssh-ed25519", 1)
        assertEquals(Result.Pinned, PcHostKeyPin.check(listOf(pin(key("ssh-rsa", 9)), pin(k)), k))
    }

    @Test
    fun aDifferentKeyOfAPinnedTypeIsAHardStop() {
        val pins = listOf(pin(key("ssh-ed25519", 1)))
        assertEquals(Result.Changed, PcHostKeyPin.check(pins, key("ssh-ed25519", 2)))
    }

    @Test
    fun aTypeWithNoPinIsRefused() {
        val pins = listOf(pin(key("ssh-ed25519", 1)))
        assertEquals(Result.UnpinnedType, PcHostKeyPin.check(pins, key("ecdsa-sha2-nistp256", 1)))
    }

    @Test
    fun malformedInputIsRefused() {
        val pins = listOf(pin(key("ssh-ed25519", 1)))
        assertEquals(Result.Malformed, PcHostKeyPin.check(pins, "ssh-ed25519"))
        assertEquals(Result.Malformed, PcHostKeyPin.check(pins, "ssh-ed25519 !!!"))
        assertEquals(Result.Malformed, PcHostKeyPin.check(emptyList(), key("ssh-ed25519", 1)))
        assertEquals(Result.Malformed, PcHostKeyPin.check(listOf("junk"), key("ssh-ed25519", 1)))
    }

    @Test
    fun algorithmsFollowThePinnedTypes() {
        val pins = listOf(pin(key("ssh-ed25519", 1)), pin(key("ssh-ed25519", 2)), pin(key("ssh-rsa", 3)))
        assertEquals(
            listOf("ssh-ed25519", "rsa-sha2-512", "rsa-sha2-256", "ssh-rsa"),
            PcHostKeyPin.algorithms(pins),
        )
    }
}
