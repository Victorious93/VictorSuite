package com.termux.victor.pc.agent

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/**
 * The framing loop of one `VictorSshAgent` connection (docs/REMOTE_PC_PLAN.md section 4). It reads
 * length-prefixed ssh-agent messages from [input], hands each to [PcSshAgentProtocol.handle] and writes the
 * length-prefixed reply to [output]. It owns no socket: the Unix socket server (next slice) passes the
 * accepted connection's streams in. Pure JVM.
 *
 * Fail closed:
 *  - a length of 0 or above [PcSshAgentProtocol.MAX_MESSAGE] ends the connection before the body is read,
 *    so a local app cannot make the agent buffer megabytes;
 *  - a truncated header or body ends the connection without a reply;
 *  - [isLive] is checked before every request is answered (the agent runs only while a My PC session is
 *    live); when it is false the connection ends without signing or listing anything;
 *  - an exception from the protocol layer ends the connection.
 */
class PcSshAgentSession(
    private val protocol: PcSshAgentProtocol,
    private val isLive: () -> Boolean,
) {
    enum class End { CLOSED_BY_PEER, SESSION_NOT_LIVE, BAD_LENGTH, TRUNCATED, ERROR }

    /** Serves requests until the peer closes or a rule above ends it. Returns why; [answered] counts replies written. */
    fun serve(input: InputStream, output: OutputStream): Result {
        var answered = 0
        while (true) {
            val header = ByteArray(4)
            val first = try { input.read(header, 0, 1) } catch (e: java.io.IOException) { return Result(End.ERROR, answered) }
            if (first < 0) return Result(End.CLOSED_BY_PEER, answered)
            try {
                readFully(input, header, 1, 3)
            } catch (e: EOFException) {
                return Result(End.TRUNCATED, answered)
            } catch (e: java.io.IOException) {
                return Result(End.ERROR, answered)
            }
            val length = ((header[0].toLong() and 0xff) shl 24) or ((header[1].toLong() and 0xff) shl 16) or
                ((header[2].toLong() and 0xff) shl 8) or (header[3].toLong() and 0xff)
            if (length < 1 || length > PcSshAgentProtocol.MAX_MESSAGE) return Result(End.BAD_LENGTH, answered)
            val body = ByteArray(length.toInt())
            try {
                readFully(input, body, 0, body.size)
            } catch (e: EOFException) {
                return Result(End.TRUNCATED, answered)
            } catch (e: java.io.IOException) {
                return Result(End.ERROR, answered)
            }
            if (!isLive()) return Result(End.SESSION_NOT_LIVE, answered)
            val reply = try { protocol.handle(body) } catch (e: Exception) { return Result(End.ERROR, answered) }
            try {
                output.write(u32(reply.size) + reply)
                output.flush()
            } catch (e: java.io.IOException) {
                return Result(End.ERROR, answered)
            }
            answered++
        }
    }

    data class Result(val end: End, val answered: Int)

    private fun readFully(input: InputStream, buf: ByteArray, offset: Int, count: Int) {
        var done = 0
        while (done < count) {
            val n = input.read(buf, offset + done, count - done)
            if (n < 0) throw EOFException()
            done += n
        }
    }

    private fun u32(v: Int): ByteArray =
        byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
}
