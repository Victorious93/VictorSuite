package com.termux.victor.pc.share

import com.termux.victor.pc.crypto.PcBase64
import com.termux.victor.pc.model.PairingPayload
import com.termux.victor.pc.profile.PcProfile

/**
 * Checks one `PcEnrollService` message (docs/specs/VICTORPC_PAIRING.md section 6, `MSG_ENROLL` and
 * `MSG_REVOKE`) before anything touches the PC. Pure JVM and unused: the service will pass the
 * bundle fields, the calling UID's packages and signers, a consent lookup, a profile lookup and
 * this install's device id; this returns what to do or the `error` code for the `MSG_RESULT` reply.
 *
 * It does not log in to the PC, write `authorized_keys`, check the host key, rate-limit or write the
 * audit log; `unreachable`, `host_key_mismatch`, `server_refused`, `busy` and `internal` (other
 * than a bad device id) are not produced here.
 *
 * Order: malformed fields, the caller (pin and the enroll right), consent, the profile, then the
 * key, so a caller that is not allowed or has not been approved learns nothing about which profiles
 * exist, and a key is never examined for such a caller.
 */
object PcEnrollRequest {

    const val VERSION = 1
    const val MAX_REQUEST_ID = 64

    enum class Op { ENROLL, REVOKE }

    /** The `error` values this check can produce. */
    object Error {
        const val BAD_REQUEST = "bad_request"
        const val NOT_ALLOWED = "not_allowed"
        const val CONSENT_REQUIRED = "consent_required"
        const val UNKNOWN_PROFILE = "unknown_profile"
        const val BAD_KEY = "bad_key"
        const val INTERNAL = "internal"
    }

    /**
     * [keyComment] is `victorpc:<dev>:<app>`; the app name comes from the pins table, never from the
     * request. [publicKey] is set for [Op.ENROLL] only.
     */
    data class Accepted(
        val op: Op,
        val requestId: String,
        val profile: PcProfile,
        val consumer: PcConsumerPins.Consumer,
        val publicKey: String?,
        val keyComment: String,
    )

    /** [requestId] is echoed in the reply; it is null when the request's own id was unusable. */
    sealed class Result {
        data class Ok(val accepted: Accepted) : Result()
        data class Refused(val requestId: String?, val error: String) : Result()
    }

    private val DEVICE_ID = Regex("[A-Z2-7]{16}")
    private const val ECDSA = "ecdsa-sha2-nistp256"
    private const val ED25519 = "ssh-ed25519"

    @Suppress("LongParameterList")
    fun check(
        op: Op,
        version: Int?,
        requestId: String?,
        profileId: String?,
        publicKey: String?,
        packagesForUid: List<String>,
        signerSha256: List<String>,
        hasConsent: (PcConsumerPins.Consumer) -> Boolean,
        lookup: (String) -> PcProfile?,
        deviceId: String,
    ): Result {
        val echo = requestId?.takeIf { isRequestId(it) }
        if (echo == null) return Result.Refused(null, Error.BAD_REQUEST)
        if (version != VERSION) return Result.Refused(echo, Error.BAD_REQUEST)
        if (profileId == null || !PairingPayload.PROFILE_ID.matches(profileId)) {
            return Result.Refused(echo, Error.BAD_REQUEST)
        }
        // A revoke carries no key; one sent anyway is a malformed request, not something to ignore.
        if (op == Op.ENROLL && publicKey == null) return Result.Refused(echo, Error.BAD_REQUEST)
        if (op == Op.REVOKE && publicKey != null) return Result.Refused(echo, Error.BAD_REQUEST)

        val consumer = PcConsumerPins.authorize(packagesForUid, signerSha256)
        if (consumer == null || PcConsumerPins.Right.ENROLL !in consumer.rights) {
            return Result.Refused(echo, Error.NOT_ALLOWED)
        }
        if (!hasConsent(consumer)) return Result.Refused(echo, Error.CONSENT_REQUIRED)
        val profile = lookup(profileId) ?: return Result.Refused(echo, Error.UNKNOWN_PROFILE)
        if (!DEVICE_ID.matches(deviceId)) return Result.Refused(echo, Error.INTERNAL)
        if (publicKey != null && !isPublicKey(publicKey)) return Result.Refused(echo, Error.BAD_KEY)
        val comment = "victorpc:$deviceId:${consumer.appName}"
        return Result.Ok(Accepted(op, echo, profile, consumer, publicKey, comment))
    }

    /** The `authorized_keys` line for an accepted enroll: plain `restrict`, the key, then the comment. */
    fun authorizedKeysLine(accepted: Accepted): String? {
        val key = accepted.publicKey ?: return null
        if (accepted.op != Op.ENROLL) return null
        return "restrict $key ${accepted.keyComment}"
    }

    /** 1 to [MAX_REQUEST_ID] characters, not blank, no control characters (it is echoed and logged). */
    fun isRequestId(text: String): Boolean =
        text.length in 1..MAX_REQUEST_ID && text.isNotBlank() && text.none { it.code < 0x20 || it.code == 0x7f }

    /**
     * `<keytype> <base64 blob>` with no comment: exactly one space, `ecdsa-sha2-nistp256` or
     * `ssh-ed25519`, standard base64 (padding allowed), and a blob of exactly the SSH wire shape for
     * that type. Nothing else can pass, so the key can never carry an option, a second key or a newline
     * into `authorized_keys`.
     */
    fun isPublicKey(text: String): Boolean {
        val parts = text.split(" ")
        if (parts.size != 2) return false
        val type = parts[0]
        if (type != ECDSA && type != ED25519) return false
        val encoded = parts[1]
        val unpadded = encoded.trimEnd('=')
        if (encoded.length - unpadded.length > 2 || unpadded.isEmpty()) return false
        if (encoded.length % 4 != 0 && encoded.length != unpadded.length) return false
        val blob = PcBase64.decode(unpadded, urlSafe = false) ?: return false
        // Only the canonical spelling of the blob: stray trailing bits would be a second string for one key.
        if (PcBase64.encode(blob, urlSafe = false) != unpadded) return false
        val fields = splitStrings(blob) ?: return false
        return when (type) {
            ED25519 -> fields.size == 2 && String(fields[0]) == ED25519 && fields[1].size == 32
            else -> fields.size == 3 && String(fields[0]) == ECDSA && String(fields[1]) == "nistp256" &&
                fields[2].size == 65 && fields[2][0] == 4.toByte()
        }
    }

    /** Splits SSH `string` fields (4-byte big-endian length, then bytes); null on any overrun or leftover. */
    private fun splitStrings(blob: ByteArray): List<ByteArray>? {
        val out = ArrayList<ByteArray>()
        var at = 0
        while (at < blob.size) {
            if (blob.size - at < 4) return null
            val length = ((blob[at].toInt() and 0xff) shl 24) or ((blob[at + 1].toInt() and 0xff) shl 16) or
                ((blob[at + 2].toInt() and 0xff) shl 8) or (blob[at + 3].toInt() and 0xff)
            at += 4
            if (length < 0 || length > blob.size - at) return null
            out.add(blob.copyOfRange(at, at + length))
            at += length
        }
        return out
    }
}
