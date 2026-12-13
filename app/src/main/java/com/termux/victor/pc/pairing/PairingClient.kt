package com.termux.victor.pc.pairing

import com.termux.victor.pc.crypto.PairingTranscript
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom

/**
 * The network half of enrollment (docs/specs/VICTORPC_PAIRING.md section 3): one request line, one reply line.
 * Blocking; callers must stay off the main thread.
 */
object PairingClient {
    private const val MAX_LINE = 8192

    sealed class Outcome {
        /** Authenticated success from [host]. Nothing may be saved until a host-key-pinned SSH login works. */
        class Paired(val host: String, val hostKeys: List<String>) : Outcome()

        /** The PC, or whatever answered, said no or could not be authenticated. Discard everything. */
        class Rejected(val response: PairingTranscript.Response) : Outcome()

        /** No host accepted a connection, so nothing was sent. */
        object Unreachable : Outcome()

        /** The request went out but no full reply came back: the PC may or may not have added the key. */
        object NoReply : Outcome()
    }

    /**
     * Tries [hosts] in order until one accepts a connection. The request is sent to that host only: the
     * token is single use, so a lost reply is reported rather than retried elsewhere.
     * [expectedHostKeys] is the QR `hk` list, or null in manual mode.
     */
    fun enroll(
        hosts: List<String>,
        port: Int,
        key: ByteArray,
        id: String,
        deviceId: String,
        app: String,
        publicKey: String,
        expectedHostKeys: List<String>?,
        nonce: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) },
        connectTimeoutMillis: Int = 5_000,
        replyTimeoutMillis: Int = 15_000,
    ): Outcome {
        val request = PairingTranscript.requestLine(key, id, deviceId, app, publicKey, nonce).toByteArray(Charsets.UTF_8)
        for (host in hosts) {
            val socket = Socket()
            try {
                try {
                    socket.connect(InetSocketAddress(host.removeSurrounding("[", "]"), port), connectTimeoutMillis)
                } catch (e: IOException) {
                    continue
                }
                val line = try {
                    socket.getOutputStream().apply { write(request) }.flush()
                    readLine(socket, replyTimeoutMillis)
                } catch (e: IOException) {
                    null
                } ?: return Outcome.NoReply
                return when (val response = PairingTranscript.verifyResponse(line, key, id, nonce, publicKey, expectedHostKeys)) {
                    is PairingTranscript.Response.Ok -> Outcome.Paired(host, response.hostKeys)
                    else -> Outcome.Rejected(response)
                }
            } finally {
                try {
                    socket.close()
                } catch (ignored: IOException) {
                }
            }
        }
        return Outcome.Unreachable
    }

    /** One `\n`-terminated line within [timeoutMillis] overall and [MAX_LINE] bytes; null otherwise. */
    private fun readLine(socket: Socket, timeoutMillis: Int): String? {
        val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
        val input = socket.getInputStream()
        val line = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (line.size() <= MAX_LINE) {
            val left = (deadline - System.nanoTime()) / 1_000_000L
            if (left <= 0) return null
            socket.soTimeout = left.toInt()
            val n = input.read(buffer)
            if (n < 0) return null
            for (i in 0 until n) {
                if (buffer[i] == '\n'.code.toByte()) {
                    line.write(buffer, 0, i)
                    return if (line.size() <= MAX_LINE) line.toString("UTF-8") else null
                }
            }
            line.write(buffer, 0, n)
        }
        return null
    }
}
