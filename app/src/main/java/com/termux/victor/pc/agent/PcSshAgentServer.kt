package com.termux.victor.pc.agent

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger

/** One accepted connection, as the Unix socket layer will hand it over. */
interface PcAgentConnection : Closeable {
    val input: InputStream
    val output: OutputStream

    /** Uid of the process on the other end (`SO_PEERCRED`), or -1 when unknown. */
    val peerUid: Int
}

/** Source of connections (the Unix socket listener). [accept] returns null when the listener is closed. */
interface PcAgentListener {
    fun accept(): PcAgentConnection?
}

/**
 * The accept loop of `VictorSshAgent` (docs/REMOTE_PC_PLAN.md section 4). It owns no socket: a [PcAgentListener]
 * supplies connections and an [Executor] runs each one through a fresh [PcSshAgentSession] call. Pure JVM.
 *
 * Fail closed:
 *  - a connection whose [PcAgentConnection.peerUid] is not [ownUid] (including unknown, -1) is closed
 *    without reading a byte;
 *  - nothing is accepted into service while [isLive] is false: the connection is closed at once;
 *  - at most [maxConnections] connections are served at a time; the rest are closed unread;
 *  - a failure while serving one connection (including a rejected executor task) closes that connection and
 *    never stops the loop; a listener that throws ends [run] instead of spinning.
 */
class PcSshAgentServer(
    private val listener: PcAgentListener,
    private val session: PcSshAgentSession,
    private val ownUid: Int,
    private val isLive: () -> Boolean,
    private val executor: Executor,
    private val maxConnections: Int = DEFAULT_MAX_CONNECTIONS,
) {
    init {
        require(ownUid >= 0) { "ownUid must be known" }
        require(maxConnections in 1..MAX_ALLOWED_CONNECTIONS) { "maxConnections out of range" }
    }

    private val active = AtomicInteger(0)

    /** Number of connections currently being served. */
    fun activeConnections(): Int = active.get()

    /** Accepts until the listener returns null or throws. Blocking: run it on its own thread. */
    fun run() {
        while (true) {
            val connection = try { listener.accept() } catch (e: Exception) { return } ?: return
            admit(connection)
        }
    }

    private fun admit(connection: PcAgentConnection) {
        if (connection.peerUid != ownUid || !isLive()) {
            closeQuietly(connection)
            return
        }
        if (active.incrementAndGet() > maxConnections) {
            active.decrementAndGet()
            closeQuietly(connection)
            return
        }
        try {
            executor.execute {
                try {
                    session.serve(connection.input, connection.output)
                } catch (e: Exception) {
                    // Ends this connection only.
                } finally {
                    active.decrementAndGet()
                    closeQuietly(connection)
                }
            }
        } catch (e: Exception) {
            active.decrementAndGet()
            closeQuietly(connection)
        }
    }

    private fun closeQuietly(c: Closeable) {
        try { c.close() } catch (e: Exception) { }
    }

    companion object {
        const val DEFAULT_MAX_CONNECTIONS = 4
        const val MAX_ALLOWED_CONNECTIONS = 16
    }
}
