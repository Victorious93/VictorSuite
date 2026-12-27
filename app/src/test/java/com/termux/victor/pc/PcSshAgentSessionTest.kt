package com.termux.victor.pc

import com.termux.victor.pc.agent.PcSshAgentProtocol
import com.termux.victor.pc.agent.PcSshAgentSession
import com.termux.victor.pc.agent.PcSshAgentSession.End
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

class PcSshAgentSessionTest {
    private fun u32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
    private fun frame(body: ByteArray) = u32(body.size) + body

    private var signCalls = 0
    private val blob = byteArrayOf(1, 2, 3, 4)
    private val protocol = PcSshAgentProtocol(blob, "victorpc", "alex", { signCalls++; byteArrayOf(9) }, { byteArrayOf(9) })
    private val failure = frame(byteArrayOf(5))
    private val identities = frame(byteArrayOf(12) + u32(1) + u32(blob.size) + blob + u32(8) + "victorpc".toByteArray())

    private fun run(input: ByteArray, live: () -> Boolean = { true }): Triple<PcSshAgentSession.Result, ByteArray, Int> {
        val out = ByteArrayOutputStream()
        val r = PcSshAgentSession(protocol, live).serve(ByteArrayInputStream(input), out)
        return Triple(r, out.toByteArray(), signCalls)
    }

    @Test fun answersTwoRequestsThenPeerClose() {
        val (r, out, _) = run(frame(byteArrayOf(11)) + frame(byteArrayOf(99)))
        assertEquals(End.CLOSED_BY_PEER, r.end)
        assertEquals(2, r.answered)
        assertArrayEquals(identities + failure, out)
    }

    @Test fun zeroLengthEndsWithoutReply() {
        val (r, out, _) = run(u32(0))
        assertEquals(End.BAD_LENGTH, r.end); assertEquals(0, out.size)
    }

    @Test fun oversizeLengthEndsBeforeReadingBody() {
        val (r, out, _) = run(u32(PcSshAgentProtocol.MAX_MESSAGE + 1) + ByteArray(10))
        assertEquals(End.BAD_LENGTH, r.end); assertEquals(0, out.size)
    }

    @Test fun hugeLengthWithHighBitIsRejected() {
        val (r, _, _) = run(byteArrayOf(0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte()))
        assertEquals(End.BAD_LENGTH, r.end)
    }

    @Test fun truncatedHeaderAndBodyEndWithoutReply() {
        val (r1, o1, _) = run(byteArrayOf(0, 0))
        assertEquals(End.TRUNCATED, r1.end); assertEquals(0, o1.size)
        val (r2, o2, _) = run(u32(5) + byteArrayOf(11, 0))
        assertEquals(End.TRUNCATED, r2.end); assertEquals(0, o2.size)
    }

    @Test fun notLiveAnswersNothingAndNeverSigns() {
        val (r, out, signs) = run(frame(byteArrayOf(11)), live = { false })
        assertEquals(End.SESSION_NOT_LIVE, r.end); assertEquals(0, out.size); assertEquals(0, signs)
    }

    @Test fun sessionEndingMidConnectionStopsAnswering() {
        var calls = 0
        val (r, out, _) = run(frame(byteArrayOf(11)) + frame(byteArrayOf(11)), live = { calls++ < 1 })
        assertEquals(End.SESSION_NOT_LIVE, r.end); assertEquals(1, r.answered); assertArrayEquals(identities, out)
    }

    @Test fun handlesInputThatReturnsOneByteAtATime() {
        val data = frame(byteArrayOf(11))
        val slow = object : InputStream() {
            var i = 0
            override fun read(): Int = if (i < data.size) data[i++].toInt() and 0xff else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                val c = read(); if (c < 0) return -1; b[off] = c.toByte(); return 1
            }
        }
        val out = ByteArrayOutputStream()
        val r = PcSshAgentSession(protocol) { true }.serve(slow, out)
        assertEquals(1, r.answered); assertArrayEquals(identities, out.toByteArray())
    }

    @Test fun failedWriteEndsConnection() {
        val boom = PcSshAgentProtocol(blob, "c", "alex", { throw IllegalStateException() }, { byteArrayOf() })
        val bad = object : java.io.OutputStream() { override fun write(b: Int) { throw java.io.IOException() } }
        val r = PcSshAgentSession(boom) { true }.serve(ByteArrayInputStream(frame(byteArrayOf(11))), bad)
        assertEquals(End.ERROR, r.end); assertEquals(0, r.answered)
    }
}
