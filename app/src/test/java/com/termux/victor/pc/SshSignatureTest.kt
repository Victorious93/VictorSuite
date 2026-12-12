package com.termux.victor.pc

import com.termux.victor.pc.crypto.SshWire
import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SshSignatureTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun ByteBuffer.sshString() = ByteArray(int).also { get(it) }

    /** Returns (r, s) as the raw mpint contents, checking the outer framing on the way. */
    private fun unpack(blob: ByteArray): Pair<ByteArray, ByteArray> {
        val outer = ByteBuffer.wrap(blob)
        assertEquals("ecdsa-sha2-nistp256", String(outer.sshString()))
        val inner = ByteBuffer.wrap(outer.sshString())
        assertEquals(0, outer.remaining())
        val pair = inner.sshString() to inner.sshString()
        assertEquals(0, inner.remaining())
        return pair
    }

    private fun der(r: ByteArray, s: ByteArray): ByteArray {
        val body = bytes(2, r.size) + r + bytes(2, s.size) + s
        return bytes(0x30, body.size) + body
    }

    @Test
    fun encodesAFixedSignature() {
        val blob = SshWire.ecdsaP256Signature(bytes(0x30, 0x07, 0x02, 0x01, 0x05, 0x02, 0x02, 0x00, 0x80))
        val expected = bytes(0, 0, 0, 19) + "ecdsa-sha2-nistp256".toByteArray() +
            bytes(0, 0, 0, 11) + bytes(0, 0, 0, 1, 5) + bytes(0, 0, 0, 2, 0, 0x80)
        assertArrayEquals(expected, blob)
    }

    @Test
    fun realKeySignaturesKeepTheirValuesAndStillVerify() {
        val keys = KeyPairGenerator.getInstance("EC")
            .apply { initialize(ECGenParameterSpec("secp256r1")) }
            .generateKeyPair()
        val sizes = HashSet<Int>()
        repeat(300) { i ->
            val message = "userauth $i".toByteArray()
            val signed = Signature.getInstance("SHA256withECDSA").run {
                initSign(keys.private)
                update(message)
                sign()
            }
            val (r, s) = unpack(SshWire.ecdsaP256Signature(signed)!!)
            sizes += r.size
            sizes += s.size
            assertEquals(1, BigInteger(r).signum())
            assertEquals(1, BigInteger(s).signum())
            val verified = Signature.getInstance("SHA256withECDSA").run {
                initVerify(keys.public)
                update(message)
                verify(der(r, s))
            }
            assertTrue(verified)
        }
        assertTrue("saw both padded and unpadded integers: $sizes", sizes.containsAll(listOf(32, 33)))
    }

    @Test
    fun rejectsAnythingThatIsNotStrictDer() {
        val good = der(bytes(5), bytes(7))
        val wide = ByteArray(33) { 1 }
        val bad = mapOf(
            "empty" to ByteArray(0),
            "not a sequence" to good.copyOf().also { it[0] = 0x31 },
            "truncated" to good.copyOf(good.size - 1),
            "trailing byte outside" to good + bytes(0),
            "trailing byte inside" to bytes(0x30, 7) + good.copyOfRange(2, good.size) + bytes(0),
            "long-form length" to bytes(0x30, 0x81, 6) + good.copyOfRange(2, good.size),
            "not an integer" to good.copyOf().also { it[2] = 0x04 },
            "s runs past the end" to good.copyOf().also { it[6] = 2 },
            "negative" to der(bytes(0x80), bytes(7)),
            "zero" to der(bytes(0), bytes(7)),
            "non-minimal" to der(bytes(0, 5), bytes(7)),
            "empty integer" to der(ByteArray(0), bytes(7, 7)),
            "wider than 256 bits" to der(wide, bytes(7)),
        )
        for ((name, input) in bad) assertNull(name, SshWire.ecdsaP256Signature(input))
    }
}
