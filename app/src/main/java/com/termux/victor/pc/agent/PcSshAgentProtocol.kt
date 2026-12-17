package com.termux.victor.pc.agent

/**
 * The message layer of `VictorSshAgent` (docs/REMOTE_PC_PLAN.md section 4): answers one ssh-agent request
 * (draft-miller-ssh-agent) for the single victorpc key. It owns no socket and no key; [signDer] is the
 * Keystore-backed `SHA256withECDSA` signer and [toSshSignature] re-encodes its DER output (both injected,
 * so this class is pure JVM and testable).
 *
 * Fail closed. It answers only two requests: list identities (the one key) and sign. A sign request is
 * honoured only when all of these hold, otherwise the answer is `SSH_AGENT_FAILURE` and [signDer] is not called:
 *  - the key blob is the victorpc key and no flags are set (ECDSA has none);
 *  - the data is exactly an SSH_MSG_USERAUTH_REQUEST for the allowed user, service `ssh-connection`,
 *    method `publickey`, with the signature flag set, the algorithm `ecdsa-sha2-nistp256` and the same
 *    key blob, preceded by a plausible session id, with no trailing bytes.
 * That shape is what the OpenSSH client signs to log in, so a local app that can reach the socket cannot
 * get a signature over arbitrary data (a certificate, another protocol's challenge, a git commit).
 * Add, remove, lock and every extension request are refused.
 *
 * Nothing calls it yet; the Unix socket server and the session lifetime are the next slice. Not run
 * against a real OpenSSH client.
 */
class PcSshAgentProtocol(
    private val publicKeyBlob: ByteArray,
    private val comment: String,
    private val allowedUser: String,
    private val signDer: (ByteArray) -> ByteArray,
    private val toSshSignature: (ByteArray) -> ByteArray?,
) {
    init {
        require(publicKeyBlob.isNotEmpty() && allowedUser.isNotEmpty()) { "key and user are required" }
    }

    /** [request] is one message without its 4-byte length; the result is the reply without its length. */
    fun handle(request: ByteArray): ByteArray {
        if (request.isEmpty() || request.size > MAX_MESSAGE) return FAILURE
        return when (request[0].toInt() and 0xff) {
            REQUEST_IDENTITIES -> if (request.size == 1) identities() else FAILURE
            SIGN_REQUEST -> sign(request)
            else -> FAILURE
        }
    }

    private fun identities(): ByteArray =
        byteArrayOf(IDENTITIES_ANSWER.toByte()) + u32(1) + string(publicKeyBlob) + string(comment.toByteArray(Charsets.UTF_8))

    private fun sign(request: ByteArray): ByteArray {
        val r = Reader(request, 1)
        val key = r.string() ?: return FAILURE
        val data = r.string() ?: return FAILURE
        val flags = r.u32() ?: return FAILURE
        if (!r.done() || flags != 0L || !key.contentEquals(publicKeyBlob) || !isLoginRequest(data)) return FAILURE
        val signature = runCatching { toSshSignature(signDer(data)) }.getOrNull() ?: return FAILURE
        return byteArrayOf(SIGN_RESPONSE.toByte()) + string(signature)
    }

    /** RFC 4252 section 7: the exact bytes a client signs for public-key authentication. */
    private fun isLoginRequest(data: ByteArray): Boolean {
        val r = Reader(data, 0)
        val sessionId = r.string() ?: return false
        if (sessionId.size !in MIN_SESSION_ID..MAX_SESSION_ID) return false
        if (r.byte() != USERAUTH_REQUEST) return false
        val user = r.string() ?: return false
        val service = r.string() ?: return false
        val method = r.string() ?: return false
        val hasSignature = r.byte() ?: return false
        val algorithm = r.string() ?: return false
        val offered = r.string() ?: return false
        return r.done() &&
            user.contentEquals(allowedUser.toByteArray(Charsets.UTF_8)) &&
            service.contentEquals(SERVICE) &&
            method.contentEquals(METHOD) &&
            hasSignature == 1 &&
            algorithm.contentEquals(ALGORITHM) &&
            offered.contentEquals(publicKeyBlob)
    }

    private class Reader(private val data: ByteArray, private var at: Int) {
        fun byte(): Int? = if (at < data.size) data[at++].toInt() and 0xff else null

        fun u32(): Long? {
            if (data.size - at < 4) return null
            var v = 0L
            repeat(4) { v = (v shl 8) or (data[at++].toLong() and 0xff) }
            return v
        }

        fun string(): ByteArray? {
            val n = u32() ?: return null
            if (n > data.size - at) return null
            val out = data.copyOfRange(at, at + n.toInt())
            at += n.toInt()
            return out
        }

        fun done(): Boolean = at == data.size
    }

    companion object {
        const val MAX_MESSAGE = 8192
        private const val MIN_SESSION_ID = 16
        private const val MAX_SESSION_ID = 64
        private const val USERAUTH_REQUEST = 50
        private const val REQUEST_IDENTITIES = 11
        private const val SIGN_REQUEST = 13
        private const val IDENTITIES_ANSWER = 12
        private const val SIGN_RESPONSE = 14
        private const val AGENT_FAILURE = 5
        private val FAILURE = byteArrayOf(AGENT_FAILURE.toByte())
        private val SERVICE = "ssh-connection".toByteArray()
        private val METHOD = "publickey".toByteArray()
        private val ALGORITHM = "ecdsa-sha2-nistp256".toByteArray()

        private fun u32(v: Int): ByteArray =
            byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

        private fun string(d: ByteArray): ByteArray = u32(d.size) + d
    }
}
