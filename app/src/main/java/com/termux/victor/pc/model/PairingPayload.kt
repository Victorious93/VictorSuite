package com.termux.victor.pc.model

import com.termux.victor.pc.crypto.PcBase64
import com.termux.victor.pc.crypto.SshWire
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

/**
 * The `victorpc://pair` QR payload (docs/specs/VICTORPC_PAIRING.md section 2).
 * Not a data class: [token] is a secret and must not end up in a generated `toString`.
 */
class PairingPayload(
    val id: String,
    val name: String,
    val user: String,
    val hosts: List<String>,
    val sshPort: Int,
    val hostKeys: List<String>,
    val pairPort: Int,
    val token: ByteArray,
    val expiresAtSeconds: Long,
    val capabilities: Set<String>,
) {
    sealed class Result {
        class Ok(val payload: PairingPayload) : Result()
        object UnsupportedVersion : Result()
        object Expired : Result()
        /** [field] names what was wrong; it never contains a value from the input. */
        class Invalid(val field: String) : Result()
    }

    companion object {
        private const val PREFIX = "victorpc://pair?"
        private const val MAX_LENGTH = 4096
        private const val CLOCK_SKEW_SECONDS = 120L
        // The spec's example id contains '9', so this matches the listener's [A-Z0-9] rather than strict base32.
        internal val PROFILE_ID = Regex("[A-Z0-9]{12}")
        internal val USER = Regex("[a-z_][a-z0-9_-]{0,31}")
        private val DNS_LABEL = Regex("[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?")
        private val IPV6 = Regex("\\[[0-9A-Fa-f:.]{2,45}]")
        internal val KNOWN_CAPABILITIES = setOf("sftp", "adb")

        fun parse(uri: String, nowSeconds: Long): Result {
            if (uri.length > MAX_LENGTH || !uri.startsWith(PREFIX)) return Result.Invalid("uri")
            val params = HashMap<String, String>()
            for (pair in uri.substring(PREFIX.length).split("&")) {
                val eq = pair.indexOf('=')
                if (eq <= 0) return Result.Invalid("query")
                val key = percentDecode(pair.substring(0, eq)) ?: return Result.Invalid("query")
                val value = percentDecode(pair.substring(eq + 1)) ?: return Result.Invalid("query")
                if (params.put(key, value) != null) return Result.Invalid("duplicate key")
            }
            if (params["v"] == null) return Result.Invalid("v")
            if (params["v"] != "1") return Result.UnsupportedVersion

            val id = params["id"]?.takeIf { PROFILE_ID.matches(it) } ?: return Result.Invalid("id")
            val name = params["n"]?.takeIf { isDisplayName(it) } ?: return Result.Invalid("n")
            val user = params["u"]?.takeIf { USER.matches(it) } ?: return Result.Invalid("u")
            val hosts = params["h"]?.split(",") ?: return Result.Invalid("h")
            if (hosts.size > 8 || !hosts.all { isHost(it) }) return Result.Invalid("h")
            val sshPort = number(params["p"], 1, 65535) ?: return Result.Invalid("p")
            val hostKeys = params["hk"]?.split(";") ?: return Result.Invalid("hk")
            if (!hostKeys.all { SshWire.isHostKeyForm(it) }) return Result.Invalid("hk")
            val pairPort = number(params["pp"], 1024, 65535) ?: return Result.Invalid("pp")
            val token = params["t"]?.takeIf { it.length == 22 }?.let { PcBase64.decode(it, urlSafe = true) }
                ?: return Result.Invalid("t")
            val expires = params["x"]?.takeIf { it.isNotEmpty() && it.length <= 12 && it.all { c -> c in '0'..'9' } }
                ?.toLong() ?: return Result.Invalid("x")
            if (expires < nowSeconds - CLOCK_SKEW_SECONDS) return Result.Expired
            val caps = params["cap"].orEmpty().split(",").filter { it in KNOWN_CAPABILITIES }.toSet()

            return Result.Ok(
                PairingPayload(id, name, user, hosts, sshPort, hostKeys, pairPort, token, expires, caps),
            )
        }

        private fun number(text: String?, min: Int, max: Int): Int? {
            if (text == null || text.isEmpty() || text.length > 5 || !text.all { it in '0'..'9' }) return null
            return text.toInt().takeIf { it in min..max }
        }

        internal fun isDisplayName(text: String): Boolean {
            val length = text.codePointCount(0, text.length)
            return length in 1..64 && text.none { Character.isISOControl(it) }
        }

        internal fun isHost(host: String): Boolean {
            if (host.startsWith("[")) return IPV6.matches(host)
            if (host.isEmpty() || host.length > 253) return false
            val labels = host.split(".")
            // All-numeric means it must be a well-formed IPv4 literal, not a DNS name.
            if (labels.all { label -> label.isNotEmpty() && label.all { it in '0'..'9' } }) {
                return labels.size == 4 && labels.all { it.length <= 3 && it.toInt() <= 255 }
            }
            return labels.all { DNS_LABEL.matches(it) }
        }

        /** RFC 3986 percent-decoding; unlike `URLDecoder`, `+` stays `+`. Null if malformed or not UTF-8. */
        private fun percentDecode(text: String): String? {
            val bytes = ByteArrayOutputStream()
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (c == '%') {
                    if (i + 2 >= text.length) return null
                    val high = Character.digit(text[i + 1], 16)
                    val low = Character.digit(text[i + 2], 16)
                    if (high < 0 || low < 0) return null
                    bytes.write(high * 16 + low)
                    i += 3
                } else {
                    val end = if (Character.isHighSurrogate(c) && i + 1 < text.length) i + 2 else i + 1
                    val raw = text.substring(i, end).toByteArray(Charsets.UTF_8)
                    bytes.write(raw, 0, raw.size)
                    i = end
                }
            }
            return try {
                Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
            } catch (e: CharacterCodingException) {
                null
            }
        }
    }
}
