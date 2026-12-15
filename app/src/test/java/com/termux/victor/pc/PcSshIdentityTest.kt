package com.termux.victor.pc

import com.jcraft.jsch.JSch
import com.jcraft.jsch.jce.SignatureECDSA256
import com.termux.victor.pc.crypto.PcBase64
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.ssh.PcSshIdentity
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

class PcSshIdentityTest {

    private fun keyPair(): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    private fun unsigned32(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        val out = ByteArray(32)
        if (raw.size > 32) System.arraycopy(raw, raw.size - 32, out, 0, 32)
        else System.arraycopy(raw, 0, out, 32 - raw.size, raw.size)
        return out
    }

    private fun xy(pair: KeyPair): Pair<ByteArray, ByteArray> {
        val w = (pair.public as ECPublicKey).w
        return unsigned32(w.affineX) to unsigned32(w.affineY)
    }

    private fun identity(pair: KeyPair): PcSshIdentity {
        val (x, y) = xy(pair)
        return PcSshIdentity("victorpc.test.victorsuite", byteArrayOf(4) + x + y) { data ->
            Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(data); sign() }
        }
    }

    @Test
    fun jschVerifiesTheSignatures() {
        repeat(50) { i ->
            val pair = keyPair()
            val (x, y) = xy(pair)
            val data = "userauth request $i".toByteArray()
            val sig = identity(pair).getSignature(data, PcSshIdentity.ALGORITHM)!!
            val verifier = SignatureECDSA256().apply { init(); setPubKey(x, y); update(data) }
            assertTrue("signature $i", verifier.verify(sig))
        }
    }

    @Test
    fun signatureForOtherDataDoesNotVerify() {
        val pair = keyPair()
        val (x, y) = xy(pair)
        val sig = identity(pair).getSignature("one".toByteArray())!!
        val verifier = SignatureECDSA256().apply { init(); setPubKey(x, y); update("two".toByteArray()) }
        assertFalse(verifier.verify(sig))
    }

    @Test
    fun publicKeyBlobMatchesSshWire() {
        val pair = keyPair()
        val (x, y) = xy(pair)
        val text = SshWire.ecdsaP256PublicKey(byteArrayOf(4) + x + y)
        val expected = PcBase64.decode(text.substringAfter(' ').trimEnd('='), urlSafe = false)
        assertArrayEquals(expected, identity(pair).publicKeyBlob)
        assertEquals("ecdsa-sha2-nistp256", identity(pair).algName)
        assertFalse(identity(pair).isEncrypted)
    }

    @Test
    fun refusesOtherAlgorithms() {
        assertNull(identity(keyPair()).getSignature("x".toByteArray(), "rsa-sha2-256"))
    }

    @Test
    fun signerFailureGivesNullNotACrash() {
        val (x, y) = xy(keyPair())
        val failing = PcSshIdentity("victorpc.fail", byteArrayOf(4) + x + y) { throw IllegalStateException("locked") }
        assertNull(failing.getSignature("x".toByteArray()))
        val garbage = PcSshIdentity("victorpc.garbage", byteArrayOf(4) + x + y) { byteArrayOf(1, 2, 3) }
        assertNull(garbage.getSignature("x".toByteArray()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAPointThatIsNotP256() {
        PcSshIdentity("victorpc.bad", ByteArray(33)) { it }
    }

    @Test
    fun jschAcceptsTheIdentity() {
        val jsch = JSch()
        jsch.addIdentity(identity(keyPair()), null)
        assertEquals(listOf("victorpc.test.victorsuite"), jsch.identityNames.toList())
    }
}
