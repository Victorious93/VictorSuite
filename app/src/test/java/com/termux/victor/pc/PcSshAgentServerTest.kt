package com.termux.victor.pc

import com.termux.victor.pc.agent.PcAgentConnection
import com.termux.victor.pc.agent.PcAgentListener
import com.termux.victor.pc.agent.PcSshAgentProtocol
import com.termux.victor.pc.agent.PcSshAgentServer
import com.termux.victor.pc.agent.PcSshAgentSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

class PcSshAgentServerTest {
    private class Conn(override val peerUid: Int, data: ByteArray = ByteArray(0)) : PcAgentConnection {
        override val input: InputStream = ByteArrayInputStream(data)
        override val output = ByteArrayOutputStream()
        var closed = false
        override fun close() { closed = true }
    }

    private class Queue(vararg c: PcAgentConnection) : PcAgentListener {
        private val items = ArrayDeque(c.toList())
        override fun accept(): PcAgentConnection? = items.removeFirstOrNull()
    }

    private fun u32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
    private fun frame(b: ByteArray) = u32(b.size) + b

    private val protocol = PcSshAgentProtocol(byteArrayOf(1, 2, 3, 4), "victorpc", "alex", { byteArrayOf(9) }, { byteArrayOf(9) })
    private val session = PcSshAgentSession(protocol) { true }
    private val direct = Executor { it.run() }

    private fun server(l: PcAgentListener, live: () -> Boolean = { true }, ex: Executor = direct, max: Int = 4) =
        PcSshAgentServer(l, session, 10001, live, ex, max)

    @Test fun servesSameUidConnectionAndClosesIt() {
        val c = Conn(10001, frame(byteArrayOf(99)))
        server(Queue(c)).run()
        assertTrue(c.closed)
        assertEquals(frame(byteArrayOf(5)).toList(), c.output.toByteArray().toList())
    }

    @Test fun otherOrUnknownUidIsClosedUnread() {
        val a = Conn(10002, frame(byteArrayOf(11)))
        val b = Conn(-1, frame(byteArrayOf(11)))
        server(Queue(a, b)).run()
        assertTrue(a.closed && b.closed)
        assertEquals(0, a.output.size()); assertEquals(0, b.output.size())
    }

    @Test fun notLiveClosesWithoutServing() {
        val c = Conn(10001, frame(byteArrayOf(11)))
        server(Queue(c), live = { false }).run()
        assertTrue(c.closed); assertEquals(0, c.output.size())
    }

    @Test fun overLimitConnectionsAreClosedUnread() {
        val held = mutableListOf<Runnable>()
        val a = Conn(10001, frame(byteArrayOf(11))); val b = Conn(10001, frame(byteArrayOf(11)))
        val s = server(Queue(a, b), ex = { held.add(it) }, max = 1)
        s.run()
        assertEquals(1, s.activeConnections())
        assertTrue(b.closed); assertEquals(0, b.output.size()); assertFalse(a.closed)
        held.single().run()
        assertEquals(0, s.activeConnections()); assertTrue(a.closed)
        assertTrue(a.output.size() > 0)
    }

    @Test fun rejectedExecutorClosesConnectionAndKeepsLoopRunning() {
        val a = Conn(10001); val b = Conn(10001)
        val s = server(Queue(a, b), ex = { throw RejectedExecutionException() })
        s.run()
        assertTrue(a.closed && b.closed); assertEquals(0, s.activeConnections())
    }

    @Test fun streamFailureEndsOnlyThatConnection() {
        val bad = object : PcAgentConnection {
            override val peerUid = 10001
            override val input: InputStream = object : InputStream() { override fun read(): Int = throw IOException("x") }
            override val output: OutputStream = ByteArrayOutputStream()
            var closed = false
            override fun close() { closed = true }
        }
        val good = Conn(10001, frame(byteArrayOf(99)))
        val s = server(Queue(bad, good))
        s.run()
        assertTrue(bad.closed && good.closed); assertTrue(good.output.size() > 0); assertEquals(0, s.activeConnections())
    }

    @Test fun throwingListenerEndsRun() {
        var calls = 0
        server(object : PcAgentListener { override fun accept(): PcAgentConnection? { calls++; throw IOException() } }).run()
        assertEquals(1, calls)
    }

    @Test(expected = IllegalArgumentException::class) fun unknownOwnUidRejected() {
        PcSshAgentServer(Queue(), session, -1, { true }, direct)
    }
}
