package com.termux.victor.pc

import com.termux.api.apis.KeystoreAliasGuard
import com.termux.victor.pc.key.PcKeyStore
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

/** The pure half of PcKeyStore. The AndroidKeyStore half needs a device and is not covered here. */
class PcKeyStoreTest {

    /** The public key of the worked example in docs/specs/VICTORPC_PAIRING.md section 3.1. */
    private val specKey = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBHzRT5f/" +
        "I7BO5T2aUM4EzzwPf1aiGZ7eCGEt4LMC1ffZH3lILMfzw26hCLv0IzCWc/694fdY2EKTG1ONGBrk7Hg="

    private fun publicKey(x: BigInteger, y: BigInteger, curve: String = "secp256r1"): ECPublicKey {
        val params = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec(curve)) }
            .getParameterSpec(ECParameterSpec::class.java)
        return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), params)) as ECPublicKey
    }

    private fun point(sshKey: String): ByteArray =
        Base64.getDecoder().decode(sshKey.substringAfter(' ')).let { it.copyOfRange(it.size - 65, it.size) }

    @Test
    fun specVectorKeyIsEncodedExactly() {
        val point = point(specKey)
        val key = publicKey(BigInteger(1, point.copyOfRange(1, 33)), BigInteger(1, point.copyOfRange(33, 65)))
        assertEquals(specKey, PcKeyStore.sshPublicKey(key))
    }

    @Test
    fun shortAndHighBitCoordinatesAreFixedWidth() {
        // The factory does not check that the point is on the curve, so any coordinates serve here.
        val high = BigInteger.ONE.shiftLeft(255) // toByteArray() gives 33 bytes
        val encoded = point(PcKeyStore.sshPublicKey(publicKey(BigInteger.ONE, high)))
        assertArrayEquals(ByteArray(31) + byteArrayOf(1), encoded.copyOfRange(1, 33))
        assertArrayEquals(byteArrayOf(0x80.toByte()) + ByteArray(31), encoded.copyOfRange(33, 65))
    }

    @Test
    fun otherCurvesAreRefused() {
        val key = publicKey(BigInteger.ONE, BigInteger.ONE, "secp384r1")
        assertThrows(IllegalArgumentException::class.java) { PcKeyStore.sshPublicKey(key) }
    }

    @Test
    fun aliasIsPerProfileAndHiddenFromTermuxKeystore() {
        val alias = PcKeyStore.alias("7Q2M4KX9TB5N")
        assertEquals("victorpc.7Q2M4KX9TB5N.victorsuite", alias)
        assertTrue(KeystoreAliasGuard.isReserved(alias))
        for (bad in listOf("", "short", "7Q2M4KX9TB5N.filemanager", "7q2m4kx9tb5n")) {
            assertThrows(IllegalArgumentException::class.java) { PcKeyStore.alias(bad) }
        }
    }
}
