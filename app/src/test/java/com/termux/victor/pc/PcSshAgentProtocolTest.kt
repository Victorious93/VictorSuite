package com.termux.victor.pc

import com.termux.victor.pc.agent.PcSshAgentProtocol
import com.termux.victor.pc.crypto.PcBase64
import com.termux.victor.pc.crypto.SshWire
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

class PcSshAgentProtocolTest {

    private fun u32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
    private fun str(d: ByteArray) = u32(d.size) + d
    private fun str(s: String) = str(s.toByteArray())

    private fun fixed32(v: BigInteger): ByteArray {
        val raw = v.toByteArray()
        val out = ByteArray(32)
        if (raw.size > 32) System.arraycopy(raw, raw.size - 32, out, 0, 32) else System.arraycopy(raw, 0, out, 32 - raw.size, raw.size)
        return out
    }

    private val pair: KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    private val blob: ByteArray = run {
        val w = (pair.public as ECPublicKey).w
        val text = SshWire.ecdsaP256PublicKey(byteArrayOf(4) + fixed32(w.affineX) + fixed32(w.affineY))
        PcBase64.decode(text.substringAfter(' ').trimEnd('='), urlSafe = false)!!
    }

    private var signCalls = 0

    private fun agent(user: String = "victor") = PcSshAgentProtocol(
        publicKeyBlob = blob,
        comment = "victorpc",
        allowedUser = user,
        signDer = { data ->
            signCalls++
            Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(data); sign() }
        },
        toSshSignature = { SshWire.ecdsaP256Signature(it) },
    )

    private val session = ByteArray(32) { it.toByte() }

    private fun loginData(
        sessionId: ByteArray = session,
        type: Int = 50,
        user: String = "victor",
        service: String = "ssh-connection",
        method: String = "publickey",
        flag: Int = 1,
        algorithm: String = "ecdsa-sha2-nistp256",
        key: ByteArray = blob,
        trailing: ByteArray = ByteArray(0),
    ) = str(sessionId) + byteArrayOf(type.toByte()) + str(user) + str(service) + str(method) +
        byteArrayOf(flag.toByte()) + str(algorithm) + str(key) + trailing

    private fun signRequest(data: ByteArray, key: ByteArray = blob, flags: Int = 0, trailing: ByteArray = ByteArray(0)) =
        byteArrayOf(13) + str(key) + str(data) + u32(flags) + trailing

    private val failure = byteArrayOf(5)

    @Test
    fun listsTheOneKeyWithItsComment() {
        val reply = agent().handle(byteArrayOf(11))
        assertArrayEquals(byteArrayOf(12) + u32(1) + str(blob) + str("victorpc"), reply)
    }

    @Test
    fun identityRequestWithTrailingBytesIsRefused() {
        assertArrayEquals(failure, agent().handle(byteArrayOf(11, 0)))
    }

    @Test
    fun signsALoginRequestAndTheSignatureVerifies() {
        val data = loginData()
        val reply = agent().handle(signRequest(data))
        assertEquals(14, reply[0].toInt())
        // reply = 14 || string(signature blob); signature blob = string alg || string(string r || string s)
        val sigBlob = reply.copyOfRange(5, reply.size)
        assertArrayEquals(u32(sigBlob.size), reply.copyOfRange(1, 5))
        val alg = "ecdsa-sha2-nistp256".length
        val inner = sigBlob.copyOfRange(4 + alg + 4, sigBlob.size)
        val rLen = java.nio.ByteBuffer.wrap(inner, 0, 4).int
        val r = BigInteger(inner.copyOfRange(4, 4 + rLen))
        val sLen = java.nio.ByteBuffer.wrap(inner, 4 + rLen, 4).int
        val s = BigInteger(inner.copyOfRange(8 + rLen, 8 + rLen + sLen))
        val der = derSequence(r, s)
        val ok = Signature.getInstance("SHA256withECDSA").run { initVerify(pair.public); update(data); verify(der) }
        assertTrue(ok)
        assertEquals(1, signCalls)
    }

    private fun derInt(v: BigInteger): ByteArray = v.toByteArray().let { byteArrayOf(2, it.size.toByte()) + it }

    private fun derSequence(r: BigInteger, s: BigInteger): ByteArray =
        (derInt(r) + derInt(s)).let { byteArrayOf(0x30, it.size.toByte()) + it }

    private fun assertRefused(request: ByteArray, a: PcSshAgentProtocol = agent()) {
        val before = signCalls
        assertArrayEquals(failure, a.handle(request))
        assertEquals("signer must not be called", before, signCalls)
    }

    @Test
    fun refusesArbitraryData() {
        assertRefused(signRequest("any text a local app wants signed".toByteArray()))
        assertRefused(signRequest(ByteArray(0)))
    }

    @Test
    fun refusesLoginRequestsThatDifferInAnyField() {
        assertRefused(signRequest(loginData(type = 51)))
        assertRefused(signRequest(loginData(user = "root")))
        assertRefused(signRequest(loginData(service = "ssh-userauth")))
        assertRefused(signRequest(loginData(method = "password")))
        assertRefused(signRequest(loginData(flag = 0)))
        assertRefused(signRequest(loginData(algorithm = "ssh-ed25519")))
        assertRefused(signRequest(loginData(key = blob.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() })))
        assertRefused(signRequest(loginData(trailing = byteArrayOf(0))))
    }

    @Test
    fun refusesImplausibleSessionIds() {
        assertRefused(signRequest(loginData(sessionId = ByteArray(0))))
        assertRefused(signRequest(loginData(sessionId = ByteArray(15))))
        assertRefused(signRequest(loginData(sessionId = ByteArray(65))))
    }

    @Test
    fun refusesWrongKeyFlagsAndTrailingBytes() {
        val data = loginData()
        assertRefused(signRequest(data, key = ByteArray(blob.size)))
        assertRefused(signRequest(data, flags = 2))
        assertRefused(signRequest(data, flags = 4))
        assertRefused(signRequest(data, trailing = byteArrayOf(0)))
    }

    @Test
    fun refusesTruncatedAndOversizedRequests() {
        val good = signRequest(loginData())
        for (n in 0 until good.size) assertRefused(good.copyOf(n))
        // a length field larger than the message
        assertRefused(byteArrayOf(13) + u32(0x7fffffff) + ByteArray(8))
        assertRefused(ByteArray(PcSshAgentProtocol.MAX_MESSAGE + 1) { 13 })
    }

    @Test
    fun refusesEveryOtherRequestType() {
        for (type in 0..255) if (type != 11 && type != 13) assertRefused(byteArrayOf(type.toByte()) + ByteArray(40))
    }

    @Test
    fun signerFailureOrBadDerGivesFailure() {
        val throwing = PcSshAgentProtocol(blob, "c", "victor", { error("keystore gone") }, { it })
        assertArrayEquals(failure, throwing.handle(signRequest(loginData())))
        val badDer = PcSshAgentProtocol(blob, "c", "victor", { byteArrayOf(1, 2, 3) }, { SshWire.ecdsaP256Signature(it) })
        assertArrayEquals(failure, badDer.handle(signRequest(loginData())))
    }
}
