package com.termux.victor.pc.crypto

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.json.JSONException
import org.json.JSONObject

/** The one-shot enrollment transcript (docs/specs/VICTORPC_PAIRING.md section 3). No I/O. */
object PairingTranscript {
    private const val MAX_LINE = 8192
    private val MANUAL_KEY = Regex("[A-Z0-9]{10}")

    sealed class Response {
        /** Authenticated success. In manual mode the caller MUST show [hostKeys] to the user before saving. */
        class Ok(val hostKeys: List<String>) : Response()
        /** Error replies are unauthenticated: they only mean "stop". */
        class Refused(val code: String) : Response()
        object Malformed : Response()
        object BadMac : Response()
        object HostKeyMismatch : Response()
    }

    /** Spec 2.1 normalisation; returns the HMAC key bytes, or null if the result is not a manual key. */
    fun manualKey(input: String): ByteArray? {
        val normalized = input.uppercase(java.util.Locale.ROOT).filterNot { it == '-' || it == ' ' }
            .replace('0', 'O').replace('1', 'I').replace('8', 'B')
        return if (MANUAL_KEY.matches(normalized)) normalized.toByteArray(Charsets.US_ASCII) else null
    }

    /** The newline-terminated request line. [nonce] is 16 fresh random bytes. */
    fun requestLine(key: ByteArray, id: String, deviceId: String, app: String, publicKey: String, nonce: ByteArray): String {
        require(nonce.size == 16) { "nonce must be 16 bytes" }
        val nc = PcBase64.encode(nonce, urlSafe = true)
        val mac = hmac(key, transcript("victorpc-v1", "c", id, deviceId, app, publicKey, nc))
        return JSONObject()
            .put("v", 1).put("id", id).put("dev", deviceId).put("app", app)
            .put("pub", publicKey).put("nc", nc).put("mac", mac)
            .toString() + "\n"
    }

    /**
     * Checks the PC's reply to [requestLine]. [expectedHostKeys] is the QR `hk` list, or null in manual mode.
     * A [Response.Ok] is still not enough to save a profile: the spec requires a pinned SSH login first.
     */
    fun verifyResponse(
        line: String,
        key: ByteArray,
        id: String,
        nonce: ByteArray,
        publicKey: String,
        expectedHostKeys: List<String>?,
    ): Response {
        if (line.length > MAX_LINE) return Response.Malformed
        val json = try {
            JSONObject(line)
        } catch (e: JSONException) {
            return Response.Malformed
        }
        if (json.opt("v") != 1) return Response.Malformed
        when (json.opt("ok")) {
            false -> return Response.Refused(json.opt("err") as? String ?: "unknown")
            true -> Unit
            else -> return Response.Malformed
        }
        val hk = json.opt("hk") as? String ?: return Response.Malformed
        val mac = json.opt("mac") as? String ?: return Response.Malformed
        val hostKeys = hk.split(";")
        if (!hostKeys.all { SshWire.isHostKeyForm(it) }) return Response.Malformed
        val fingerprint = SshWire.hostKeyForm(publicKey) ?: return Response.Malformed
        val nc = PcBase64.encode(nonce, urlSafe = true)
        val expected = hmac(key, transcript("victorpc-v1", "s", id, nc, fingerprint, hk))
        if (!MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), mac.toByteArray(Charsets.UTF_8))) {
            return Response.BadMac
        }
        if (expectedHostKeys != null && expectedHostKeys.toSet() != hostKeys.toSet()) {
            return Response.HostKeyMismatch
        }
        return Response.Ok(hostKeys)
    }

    private fun transcript(vararg fields: String): String {
        require(fields.all { f -> f.isNotEmpty() && f.all { it.code in 0x20..0x7e && it != '|' } }) {
            "field is empty, not printable ASCII, or contains '|'"
        }
        return fields.joinToString("|")
    }

    private fun hmac(key: ByteArray, message: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return PcBase64.encode(mac.doFinal(message.toByteArray(Charsets.US_ASCII)), urlSafe = true)
    }
}
