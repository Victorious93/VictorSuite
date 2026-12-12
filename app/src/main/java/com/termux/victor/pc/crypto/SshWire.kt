package com.termux.victor.pc.crypto

import java.security.MessageDigest

/** Strict unpadded base64 helpers. `java.util.Base64` is API 26+ and `android.util.Base64` is not usable in plain JVM tests. */
internal object PcBase64 {
    private const val STD = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private const val URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    fun encode(data: ByteArray, urlSafe: Boolean): String {
        val alphabet = if (urlSafe) URL else STD
        val out = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xff)
            bits += 8
            while (bits >= 6) {
                bits -= 6
                out.append(alphabet[(buffer shr bits) and 0x3f])
            }
        }
        if (bits > 0) out.append(alphabet[(buffer shl (6 - bits)) and 0x3f])
        return out.toString()
    }

    /** Returns null for any character outside the alphabet (padding included) or an impossible length. */
    fun decode(text: String, urlSafe: Boolean): ByteArray? {
        if (text.length % 4 == 1) return null
        val alphabet = if (urlSafe) URL else STD
        val out = ByteArray(text.length * 3 / 4)
        var buffer = 0
        var bits = 0
        var n = 0
        for (c in text) {
            val v = alphabet.indexOf(c)
            if (v < 0) return null
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out[n++] = ((buffer shr bits) and 0xff).toByte()
            }
        }
        return out
    }
}

/** SSH wire formats used by victorpc pairing (docs/specs/VICTORPC_PAIRING.md sections 1 and 3). */
object SshWire {
    private const val ECDSA_P256 = "ecdsa-sha2-nistp256"
    private val HOST_KEY_FORM = Regex("[a-z0-9-]+:SHA256:[A-Za-z0-9+/]{43}")

    /** `<keytype> <base64 blob>` with no comment, from an uncompressed P-256 point (0x04 || X || Y). */
    fun ecdsaP256PublicKey(point: ByteArray): String {
        require(point.size == 65 && point[0] == 4.toByte()) { "not an uncompressed P-256 point" }
        val blob = string(ECDSA_P256.toByteArray()) + string("nistp256".toByteArray()) + string(point)
        val padded = PcBase64.encode(blob, urlSafe = false).let { it + "=".repeat((4 - it.length % 4) % 4) }
        return "$ECDSA_P256 $padded"
    }

    /** Host-key form of a `<keytype> <base64 blob>` public key, or null if it is malformed. */
    fun hostKeyForm(publicKey: String): String? {
        val parts = publicKey.split(" ")
        if (parts.size != 2) return null
        val blob = PcBase64.decode(parts[1].trimEnd('='), urlSafe = false) ?: return null
        val type = parts[0].toByteArray()
        val prefix = string(type)
        if (blob.size <= prefix.size || !blob.copyOf(prefix.size).contentEquals(prefix)) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(blob)
        return "${parts[0]}:SHA256:${PcBase64.encode(digest, urlSafe = false)}"
    }

    fun isHostKeyForm(text: String): Boolean = HOST_KEY_FORM.matches(text)

    /**
     * SSH signature blob (RFC 5656 section 3.1.2) from the DER `SEQUENCE { INTEGER r, INTEGER s }` that
     * `SHA256withECDSA` returns: `string "ecdsa-sha2-nistp256" || string (mpint r || mpint s)`.
     * Null unless the input is exactly that shape: minimal, positive, at most 256-bit integers and no
     * trailing bytes. A minimal positive DER INTEGER has the same content bytes as an SSH mpint.
     */
    fun ecdsaP256Signature(der: ByteArray): ByteArray? {
        // Two 33-byte integers give at most 70 content bytes, so every DER length here is one byte.
        if (der.size < 8 || der.size > 72 || der[0] != 0x30.toByte() || der[1].toInt() != der.size - 2) return null
        val r = derInteger(der, 2) ?: return null
        val rEnd = 4 + r.size
        val s = derInteger(der, rEnd) ?: return null
        if (rEnd + 2 + s.size != der.size) return null
        return string(ECDSA_P256.toByteArray()) + string(string(r) + string(s))
    }

    private fun derInteger(der: ByteArray, at: Int): ByteArray? {
        if (at + 2 > der.size || der[at] != 0x02.toByte()) return null
        val length = der[at + 1].toInt()
        if (length < 1 || length > 33 || at + 2 + length > der.size) return null
        val value = der.copyOfRange(at + 2, at + 2 + length)
        val first = value[0].toInt()
        if (first < 0) return null // negative
        if (first == 0 && (length == 1 || value[1] >= 0)) return null // zero or non-minimal
        if (length == 33 && first != 0) return null // wider than 256 bits
        return value
    }

    private fun string(data: ByteArray): ByteArray {
        val n = data.size
        return byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte()) + data
    }
}
