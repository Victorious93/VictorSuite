package com.termux.victor.pc

import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.ProxyHTTP
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.ssh.PcConnectPlan.Route
import com.termux.victor.pc.ssh.PcHostKeyFetch
import com.termux.victor.pc.ssh.PcHostKeyPin
import com.termux.victor.pc.ssh.PcKnownHosts
import com.termux.victor.pc.ssh.PcSshIdentity
import com.termux.victor.pc.ssh.PcSshSessionConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class PcHostKeyFetchTest {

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

    @Test
    fun pinnedKeyIsReturnedAndFeedsKnownHosts() {
        val key = publicKey("ssh-ed25519", 1)
        val r = PcHostKeyFetch.read(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { key })
        assertTrue(r is PcHostKeyFetch.Result.Key)
        val full = (r as PcHostKeyFetch.Result.Key).publicKey
        assertEquals(key, full)
        assertEquals("192.168.1.20 $key\n", PcKnownHosts.line("192.168.1.20", 22, full, pins))
    }

    @Test
    fun differentKeyOfPinnedTypeIsAHardStop() {
        val r = PcHostKeyFetch.read(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { publicKey("ssh-ed25519", 2) })
        assertTrue(r is PcHostKeyFetch.Result.Stopped)
        assertEquals(PcHostKeyPin.Result.Changed, (r as PcHostKeyFetch.Result.Stopped).reason)
    }

    @Test
    fun unpinnedTypeAndMissingKeyAreStops() {
        val other = PcHostKeyFetch.read(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { publicKey("ecdsa-sha2-nistp256", 1) })
        assertEquals(PcHostKeyPin.Result.UnpinnedType, (other as PcHostKeyFetch.Result.Stopped).reason)
        val none = PcHostKeyFetch.read(built(), Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { null })
        assertEquals(PcHostKeyPin.Result.Malformed, (none as PcHostKeyFetch.Result.Stopped).reason)
    }

    @Test
    fun handshakeStoppedByTheRepositoryReportsTheStop() {
        val b = built()
        val r = PcHostKeyFetch.read(b, Route.DIRECT, pins, connect = { _, _ ->
            b.hostKeys.check("h", blob("ssh-ed25519", 9)) // what JSch does when the server shows another key
            throw JSchException("HostKey has been changed")
        })
        assertEquals(PcHostKeyPin.Result.Changed, (r as PcHostKeyFetch.Result.Stopped).reason)
    }

    @Test
    fun connectFailureIsUnreachableNotAStop() {
        val r = PcHostKeyFetch.read(built(), Route.DIRECT, pins, connect = { _, _ -> throw JSchException("timeout") })
        assertTrue(r is PcHostKeyFetch.Result.Unreachable)
        assertEquals("JSchException", (r as PcHostKeyFetch.Result.Unreachable).cause)
    }

    @Test
    fun routeSelectsTheProxy() {
        assertNull(PcHostKeyFetch.proxyFor(Route.DIRECT))
        assertTrue(PcHostKeyFetch.proxyFor(Route.USERSPACE_HTTP_PROXY) is ProxyHTTP)
        assertEquals(1055, PcHostKeyFetch.USERSPACE_PROXY_PORT)
    }

    @Test
    fun sessionIsNotLeftConnected() {
        val b = built()
        PcHostKeyFetch.read(b, Route.DIRECT, pins, connect = { _, _ -> }, hostKey = { publicKey("ssh-ed25519", 1) })
        assertFalse(b.session.isConnected)
    }

    @Test(expected = IllegalArgumentException::class)
    fun badTimeoutIsRefused() {
        PcHostKeyFetch.read(built(), Route.DIRECT, pins, timeoutMs = 0)
    }
}
