package com.termux.victor.pc

import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.ssh.PcConnectPlan.Route
import com.termux.victor.pc.ssh.PcHostKeyPin
import com.termux.victor.pc.ssh.PcPairingLogin
import com.termux.victor.pc.ssh.PcSshIdentity
import com.termux.victor.pc.ssh.PcSshSessionConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class PcPairingLoginTest {

    private fun lenPrefixed(b: ByteArray): ByteArray =
        java.nio.ByteBuffer.allocate(4).putInt(b.size).array() + b

    private fun blob(type: String, seed: Int): ByteArray =
        lenPrefixed(type.toByteArray()) + lenPrefixed(ByteArray(32) { (it + seed).toByte() })

    private fun publicKey(type: String, seed: Int) =
        type + " " + Base64.getEncoder().encodeToString(blob(type, seed))

    private fun pin(type: String, seed: Int) = SshWire.hostKeyForm(publicKey(type, seed))!!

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

    private val pins = listOf(pin("ssh-ed25519", 1))

    private fun built() = PcSshSessionConfig.build(JSch(), "victor", "192.168.1.20", 22, pins, identity())

    private val goodKey = publicKey("ssh-ed25519", 1)

    @Test
    fun pinnedKeyAndAuthenticatedSessionIsVerified() {
        val r = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { goodKey }, connected = { true })
        assertTrue(r is PcPairingLogin.Result.Verified)
    }

    @Test
    fun differentKeyOfPinnedTypeIsAHardStopEvenIfConnected() {
        val r = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { publicKey("ssh-ed25519", 2) }, connected = { true })
        assertEquals(PcHostKeyPin.Result.Changed, (r as PcPairingLogin.Result.Stopped).reason)
    }

    @Test
    fun missingKeyIsAStop() {
        val r = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { null }, connected = { true })
        assertEquals(PcHostKeyPin.Result.Malformed, (r as PcPairingLogin.Result.Stopped).reason)
    }

    @Test
    fun serverRefusingTheKeyIsAuthFailedNotUnreachable() {
        val r = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> throw JSchException("Auth fail for methods 'publickey'") })
        assertTrue(r is PcPairingLogin.Result.AuthFailed)
        val cancelled = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> throw JSchException("Auth cancel for methods 'publickey'") })
        assertTrue(cancelled is PcPairingLogin.Result.AuthFailed)
    }

    @Test
    fun notAuthenticatedAfterConnectIsNeverVerified() {
        val r = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { goodKey }, connected = { false })
        assertTrue(r is PcPairingLogin.Result.AuthFailed)
    }

    @Test
    fun handshakeStoppedByTheRepositoryReportsTheStopNotAuthFailure() {
        val b = built()
        val r = PcPairingLogin.verify(b, Route.DIRECT, pins, connect = { _, _ ->
            b.hostKeys.check("h", blob("ssh-ed25519", 9))
            throw JSchException("HostKey has been changed")
        })
        assertEquals(PcHostKeyPin.Result.Changed, (r as PcPairingLogin.Result.Stopped).reason)
    }

    @Test
    fun otherConnectFailuresAreUnreachable() {
        val r = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> throw JSchException("timeout") })
        assertEquals("JSchException", (r as PcPairingLogin.Result.Unreachable).cause)
        val io = PcPairingLogin.verify(built(), Route.DIRECT, pins, connect = { _, _ -> throw java.io.IOException("reset") })
        assertTrue(io is PcPairingLogin.Result.Unreachable)
    }

    @Test
    fun sessionIsNotLeftConnected() {
        val b = built()
        PcPairingLogin.verify(b, Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { goodKey }, connected = { true })
        assertFalse(b.session.isConnected)
    }

    @Test(expected = IllegalArgumentException::class)
    fun badTimeoutIsRefused() {
        PcPairingLogin.verify(built(), Route.DIRECT, pins, timeoutMs = 0)
    }
}
