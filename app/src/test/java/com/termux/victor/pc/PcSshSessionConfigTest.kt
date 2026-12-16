package com.termux.victor.pc

import com.jcraft.jsch.JSch
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.ssh.PcSshIdentity
import com.termux.victor.pc.ssh.PcSshSessionConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

class PcSshSessionConfigTest {

    private fun lenPrefixed(b: ByteArray): ByteArray =
        java.nio.ByteBuffer.allocate(4).putInt(b.size).array() + b

    private fun pin(type: String, seed: Int): String {
        val blob = lenPrefixed(type.toByteArray()) + lenPrefixed(ByteArray(32) { (it + seed).toByte() })
        return SshWire.hostKeyForm(type + " " + java.util.Base64.getEncoder().encodeToString(blob))!!
    }

    private fun u32(v: BigInteger): ByteArray {
        val raw = v.toByteArray()
        val out = ByteArray(32)
        if (raw.size > 32) System.arraycopy(raw, raw.size - 32, out, 0, 32)
        else System.arraycopy(raw, 0, out, 32 - raw.size, raw.size)
        return out
    }

    private fun identity(): PcSshIdentity {
        val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val w = (pair.public as ECPublicKey).w
        return PcSshIdentity("victorpc.test", byteArrayOf(4) + u32(w.affineX) + u32(w.affineY)) { data ->
            Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(data); sign() }
        }
    }

    private fun build(pins: List<String>, user: String = "victor", host: String = "192.168.1.20", port: Int = 22) =
        PcSshSessionConfig.build(JSch(), user, host, port, pins, identity())

    @Test
    fun sessionOffersOnlyPinnedTypesAndOnlyPublicKeyAuth() {
        val built = build(listOf(pin("ssh-ed25519", 1)))
        val s = built.session
        assertEquals("yes", s.getConfig("StrictHostKeyChecking"))
        assertEquals("ssh-ed25519", s.getConfig("server_host_key"))
        assertEquals("publickey", s.getConfig("PreferredAuthentications"))
        assertEquals(PcSshIdentity.ALGORITHM, s.getConfig("PubkeyAcceptedAlgorithms"))
        assertEquals("victor", s.userName)
        assertEquals("192.168.1.20", s.host)
        assertEquals(22, s.port)
        assertTrue(PcSshSessionConfig.usesPins(s))
        assertFalse(s.isConnected)
    }

    @Test
    fun rsaPinAlsoOffersTheSha2Names() {
        val built = build(listOf(pin("ssh-rsa", 3), pin("ssh-ed25519", 1)))
        assertEquals("ssh-rsa,rsa-sha2-512,rsa-sha2-256,ssh-ed25519".split(',').sorted(),
            built.session.getConfig("server_host_key").split(',').sorted())
    }

    @Test
    fun badInputsFailClosed() {
        val good = listOf(pin("ssh-ed25519", 1))
        val cases = listOf<() -> Unit>(
            { build(emptyList()) },
            { build(listOf("ssh-ed25519 AAAA")) },
            { build(good + "not-a-pin") },
            { build(good, user = "") },
            { build(good, user = "a b") },
            { build(good, host = " ") },
            { build(good, host = "h\nost") },
            { build(good, port = 0) },
            { build(good, port = 65536) },
        )
        cases.forEachIndexed { i, c ->
            try { c(); fail("case $i should have been refused") } catch (e: IllegalArgumentException) { assertNotNull(e.message) }
        }
    }
}
