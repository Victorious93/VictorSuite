package com.termux.victor.pc

import com.termux.victor.pc.crypto.PairingTranscript.Response
import com.termux.victor.pc.pairing.PairingClient
import com.termux.victor.pc.pairing.PairingClient.Outcome
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** PairingClient against a loopback stand-in for the PC listener, using the spec 3.1 values. */
class PairingClientTest {
    private val token = ByteArray(16) { it.toByte() }
    private val nonce = ByteArray(16) { (0xf0 + it).toByte() }
    private val id = "7Q2M4KX9TB5N"
    private val dev = "K3VQ7M2XH9PDT4WA"
    private val pub = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBHzRT5f/I7BO5T2aUM4EzzwPf1aiGZ7eCGEt4LMC1ffZH3lILMfzw26hCLv0IzCWc/694fdY2EKTG1ONGBrk7Hg="
    private val hk = "ssh-ed25519:SHA256:gHC80Ray5GnftiotQW/JWkdaUZrT2zhJoAgvVkpna9w"
    private val goodReply = JSONObject().put("v", 1).put("ok", true).put("hk", hk)
        .put("mac", "kti5v2WFSd7U0D4-fm9Ua8upVYj3r5qcH4ZRgOcUnf4").toString() + "\n"

    /** Accepts one connection, records the request line, then writes [reply] and closes (or stalls). */
    private class FakePc(private val reply: String, private val stall: Boolean = false) : AutoCloseable {
        private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val port: Int = server.localPort
        val requests = LinkedBlockingQueue<String>()

        init {
            Thread {
                try {
                    server.accept().use { socket ->
                        requests.add(socket.getInputStream().bufferedReader().readLine())
                        socket.getOutputStream().apply { write(reply.toByteArray()) }.flush()
                        if (stall) Thread.sleep(3_000)
                    }
                } catch (ignored: IOException) {
                }
            }.apply { isDaemon = true }.start()
        }

        override fun close() = server.close()
    }

    private fun enroll(port: Int, hosts: List<String> = listOf("127.0.0.1"), expected: List<String>? = listOf(hk)) =
        PairingClient.enroll(
            hosts, port, token, id, dev, "victorsuite", pub, expected,
            nonce = nonce, connectTimeoutMillis = 2_000, replyTimeoutMillis = 500,
        )

    @Test
    fun sendsTheSpecRequestAndAcceptsTheSpecReply() {
        FakePc(goodReply).use { pc ->
            val outcome = enroll(pc.port) as Outcome.Paired
            assertEquals("127.0.0.1", outcome.host)
            assertEquals(listOf(hk), outcome.hostKeys)
            val request = JSONObject(pc.requests.poll(2, TimeUnit.SECONDS)!!)
            assertEquals("EZgpF8_1aVPufKHG97EZPFKPf487I8fMOAojysHVZqg", request.getString("mac"))
            assertEquals(pub, request.getString("pub"))
        }
    }

    @Test
    fun movesOnFromAHostThatDoesNotAcceptTheConnection() {
        FakePc(goodReply).use { pc ->
            val outcome = enroll(pc.port, listOf("no-such-host.invalid", "127.0.0.1")) as Outcome.Paired
            assertEquals("127.0.0.1", outcome.host)
        }
    }

    @Test
    fun nothingListeningIsUnreachable() {
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        assertTrue(enroll(port) === Outcome.Unreachable)
    }

    @Test
    fun rejectsErrorsBadMacsAndChangedHostKeys() {
        val refused = FakePc("{\"v\":1,\"ok\":false,\"err\":\"used\"}\n").use { enroll(it.port) as Outcome.Rejected }
        assertEquals("used", (refused.response as Response.Refused).code)
        val badMac = FakePc(goodReply.replace("kti5", "AAAA")).use { enroll(it.port) as Outcome.Rejected }
        assertTrue(badMac.response === Response.BadMac)
        val other = "ssh-ed25519:SHA256:" + "A".repeat(43)
        val changed = FakePc(goodReply).use { enroll(it.port, expected = listOf(other)) as Outcome.Rejected }
        assertTrue(changed.response === Response.HostKeyMismatch)
    }

    @Test
    fun aLostOrOversizedReplyIsNoReply() {
        assertTrue(FakePc("").use { enroll(it.port) } === Outcome.NoReply)
        assertTrue(FakePc("{\"v\":1", stall = true).use { enroll(it.port) } === Outcome.NoReply)
        assertTrue(FakePc("x".repeat(9000) + "\n").use { enroll(it.port) } === Outcome.NoReply)
    }
}
