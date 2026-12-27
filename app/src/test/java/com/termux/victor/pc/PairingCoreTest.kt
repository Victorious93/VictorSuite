package com.termux.victor.pc

import com.termux.victor.pc.crypto.PairingTranscript
import com.termux.victor.pc.crypto.PairingTranscript.Response
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.model.PairingPayload
import java.util.Base64
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reproduces docs/specs/VICTORPC_PAIRING.md section 3.1 (throwaway example values). */
class PairingCoreTest {
    private val token = ByteArray(16) { it.toByte() }
    private val nonce = ByteArray(16) { (0xf0 + it).toByte() }
    private val id = "7Q2M4KX9TB5N"
    private val dev = "K3VQ7M2XH9PDT4WA"
    private val pub = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBHzRT5f/I7BO5T2aUM4EzzwPf1aiGZ7eCGEt4LMC1ffZH3lILMfzw26hCLv0IzCWc/694fdY2EKTG1ONGBrk7Hg="
    private val hk = "ssh-ed25519:SHA256:gHC80Ray5GnftiotQW/JWkdaUZrT2zhJoAgvVkpna9w"
    private val qr = "victorpc://pair?v=1&id=7Q2M4KX9TB5N&n=alex-ubuntu&u=alex&h=192.168.1.42,alex-ubuntu.local,100.101.7.12&p=22&hk=$hk&pp=47022&t=AAECAwQFBgcICQoLDA0ODw&x=1762755600&cap=sftp"
    private val now = 1762755000L

    private fun manual() = PairingTranscript.manualKey("h7kd-2mqx 9p")!!

    private fun reply(mac: String, hostKeys: String = hk) =
        JSONObject().put("v", 1).put("ok", true).put("hk", hostKeys).put("mac", mac).toString()

    private fun verify(line: String, key: ByteArray = token, expected: List<String>? = listOf(hk)) =
        PairingTranscript.verifyResponse(line, key, id, nonce, pub, expected)

    private fun parse(uri: String, at: Long = now) = PairingPayload.parse(uri, at)

    private fun invalidField(uri: String) = (parse(uri) as PairingPayload.Result.Invalid).field

    @Test
    fun parsesTheSpecExample() {
        val p = (parse(qr) as PairingPayload.Result.Ok).payload
        assertEquals(id, p.id)
        assertEquals("alex-ubuntu", p.name)
        assertEquals("alex", p.user)
        assertEquals(listOf("192.168.1.42", "alex-ubuntu.local", "100.101.7.12"), p.hosts)
        assertEquals(22, p.sshPort)
        assertEquals(listOf(hk), p.hostKeys)
        assertEquals(47022, p.pairPort)
        assertArrayEquals(token, p.token)
        assertEquals(1762755600L, p.expiresAtSeconds)
        assertEquals(setOf("sftp"), p.capabilities)
    }

    @Test
    fun plusStaysPlusAndPercentEncodingIsDecoded() {
        val uri = qr.replace("n=alex-ubuntu", "n=Victorious%27s+PC%20%C3%A9").replace("h=192.168.1.42", "h=[fd00::1]")
        val p = (parse("$uri&future=1") as PairingPayload.Result.Ok).payload
        assertEquals("Victorious's+PC é", p.name)
        assertEquals("[fd00::1]", p.hosts[0])
    }

    @Test
    fun refusesVersionExpiryAndDuplicates() {
        assertTrue(parse(qr.replace("v=1&", "v=2&")) === PairingPayload.Result.UnsupportedVersion)
        assertTrue(parse(qr, 1762755600L + 120) is PairingPayload.Result.Ok)
        assertTrue(parse(qr, 1762755600L + 121) === PairingPayload.Result.Expired)
        assertEquals("duplicate key", invalidField("$qr&u=root"))
    }

    @Test
    fun refusesBadFields() {
        val bad = listOf(
            "id" to qr.replace(id, "short"),
            "n" to qr.replace("n=alex-ubuntu", "n=a%0Ab"),
            "n" to qr.replace("n=alex-ubuntu", "n=%FF"),
            "u" to qr.replace("u=alex", "u=-oProxyCommand"),
            "h" to qr.replace("192.168.1.42", "999.1.1.1"),
            "h" to qr.replace("192.168.1.42", "-host"),
            "h" to qr.replace("192.168.1.42", "a b"),
            "p" to qr.replace("&p=22", "&p=0"),
            "hk" to qr.replace(hk, "ssh-ed25519:SHA256:short"),
            "pp" to qr.replace("pp=47022", "pp=22"),
            "t" to qr.replace("t=AAECAwQFBgcICQoLDA0ODw", "t=AAEC"),
            "x" to qr.replace("x=1762755600", "x=-1"),
        )
        for ((field, uri) in bad) {
            val result = parse(uri)
            assertTrue("$field accepted", result is PairingPayload.Result.Invalid)
            // Bad percent sequences are reported before the field is known.
            assertTrue((result as PairingPayload.Result.Invalid).field in setOf(field, "query"))
        }
        assertEquals("uri", invalidField("https://example.com/?v=1"))
        assertEquals("query", invalidField("$qr&broken=%2"))
    }

    @Test
    fun publicKeyFingerprintMatchesVector() {
        assertEquals("ecdsa-sha2-nistp256:SHA256:d6a1zp2bJmEDKLL7Rmm7p/5ZLuzzfyCvzWYJRMalj0U", SshWire.hostKeyForm(pub))
        assertNull(SshWire.hostKeyForm(pub.replace("ecdsa-sha2-nistp256 ", "ssh-ed25519 ")))
        val blob = Base64.getDecoder().decode(pub.substringAfter(' '))
        assertEquals(pub, SshWire.ecdsaP256PublicKey(blob.copyOfRange(blob.size - 65, blob.size)))
    }

    @Test
    fun requestMacsMatchVector() {
        for ((key, mac) in listOf(
            token to "EZgpF8_1aVPufKHG97EZPFKPf487I8fMOAojysHVZqg",
            manual() to "IWtLJhKC4B3thaW9bH8R4wLV1__ZOoSz2LpOBGzlBX8",
        )) {
            val line = PairingTranscript.requestLine(key, id, dev, "victorsuite", pub, nonce)
            assertTrue(line.endsWith("\n") && line.indexOf('\n') == line.length - 1)
            val json = JSONObject(line)
            assertEquals("8PHy8_T19vf4-fr7_P3-_w", json.getString("nc"))
            assertEquals(mac, json.getString("mac"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            PairingTranscript.requestLine(token, id, "a|b", "victorsuite", pub, nonce)
        }
    }

    @Test
    fun responseMacsMatchVector() {
        assertTrue(verify(reply("kti5v2WFSd7U0D4-fm9Ua8upVYj3r5qcH4ZRgOcUnf4")) is Response.Ok)
        val manualOk = verify(reply("RdPwUGXnXUbPMkztK91JBpJM4T11DSry4r3K2ww7vy8"), manual(), null)
        assertEquals(listOf(hk), (manualOk as Response.Ok).hostKeys)
    }

    @Test
    fun responseIsRefusedWhenItDoesNotAuthenticate() {
        val mac = "kti5v2WFSd7U0D4-fm9Ua8upVYj3r5qcH4ZRgOcUnf4"
        assertTrue(verify(reply(mac.dropLast(1) + "A")) === Response.BadMac)
        assertTrue(verify(reply(mac), manual()) === Response.BadMac)
        val other = "ssh-ed25519:SHA256:" + "A".repeat(43)
        assertTrue(verify(reply(mac, other)) === Response.BadMac)
        assertTrue(verify(reply(mac), expected = listOf(other)) === Response.HostKeyMismatch)
        assertEquals("expired", (verify("""{"v":1,"ok":false,"err":"expired"}""") as Response.Refused).code)
        for (line in listOf("", "nope", "{}", """{"v":2,"ok":true}""", """{"v":1,"ok":"true"}""", """{"v":1,"ok":true}""")) {
            assertTrue(line, verify(line) === Response.Malformed)
        }
    }

    @Test
    fun manualKeyNormalisation() {
        assertArrayEquals("H7KD2MQX9P".toByteArray(), manual())
        assertArrayEquals("OIBOIBOIBO".toByteArray(), PairingTranscript.manualKey("018-018-018-0"))
        assertNull(PairingTranscript.manualKey("short"))
        assertNull(PairingTranscript.manualKey("H7KD2MQX9!"))
    }
}
