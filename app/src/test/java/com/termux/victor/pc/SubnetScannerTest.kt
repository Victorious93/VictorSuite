package com.termux.victor.pc

import com.termux.victor.pc.discovery.SubnetScanner
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubnetScannerTest {

    /** Accepts connections on one loopback address, writes [greeting] and keeps the socket open. */
    private class FakeServer(ip: String, port: Int, greeting: String) : AutoCloseable {
        private val server = ServerSocket(port, 8, InetAddress.getByName(ip))
        val port: Int = server.localPort
        private val accepted = java.util.concurrent.CopyOnWriteArrayList<java.net.Socket>()

        init {
            Thread {
                try {
                    while (true) {
                        val socket = server.accept()
                        accepted.add(socket)
                        socket.getOutputStream().apply { write(greeting.toByteArray()) }.flush()
                    }
                } catch (ignored: IOException) {
                }
            }.apply { isDaemon = true }.start()
        }

        override fun close() {
            server.close()
            accepted.forEach { it.close() }
        }
    }

    @Test
    fun aSlash24IsTheWholeRangeWithoutTheEndsAndThePhone() {
        val hosts = SubnetScanner.candidates("192.168.1.42", 24)
        assertEquals(253, hosts.size)
        assertEquals("192.168.1.1", hosts.first())
        assertEquals("192.168.1.254", hosts.last())
        assertFalse("192.168.1.42" in hosts)
        assertFalse("192.168.1.0" in hosts)
        assertFalse("192.168.1.255" in hosts)
    }

    @Test
    fun aWiderPrefixIsCutToTheSlash24AroundThePhone() {
        assertEquals(SubnetScanner.candidates("10.20.30.40", 24), SubnetScanner.candidates("10.20.30.40", 8))
        assertEquals(SubnetScanner.candidates("172.16.5.9", 24), SubnetScanner.candidates("172.16.5.9", 0))
    }

    @Test
    fun aNarrowerPrefixIsKept() {
        assertEquals(listOf("192.168.1.129", "192.168.1.130", "192.168.1.132", "192.168.1.133", "192.168.1.134"),
            SubnetScanner.candidates("192.168.1.131", 29))
        assertEquals(emptyList<String>(), SubnetScanner.candidates("192.168.1.131", 31))
        assertEquals(emptyList<String>(), SubnetScanner.candidates("192.168.1.131", 32))
    }

    @Test
    fun onlyPrivateLanAddressesAreEverScanned() {
        for (address in listOf("8.8.8.8", "100.101.7.12", "127.0.0.1", "169.254.1.1", "alex-ubuntu.local", "", "1.2.3")) {
            assertEquals(address, emptyList<String>(), SubnetScanner.candidates(address, 24))
        }
        assertEquals(emptyList<String>(), SubnetScanner.candidates("192.168.1.42", -1))
        assertEquals(emptyList<String>(), SubnetScanner.candidates("192.168.1.42", 33))
    }

    @Test
    fun onlyServersThatGreetWithSsh2AreReported() {
        FakeServer("127.0.0.1", 0, "SSH-2.0-OpenSSH_9.6p1 Ubuntu\r\n").use { ssh ->
            FakeServer("127.0.0.2", ssh.port, "220 ftp ready\r\n").use {
                FakeServer("127.0.0.3", ssh.port, "welcome\r\nSSH-2.0-other\r\n").use {
                    FakeServer("127.0.0.4", ssh.port, "SSH-2.0-never-ends").use {
                        // Nothing listens on 127.0.0.5.
                        val hosts = (1..5).map { "127.0.0.$it" }
                        assertEquals(listOf("127.0.0.1", "127.0.0.3"), SubnetScanner.scan(hosts, ssh.port))
                    }
                }
            }
        }
    }

    @Test
    fun aSilentOrEndlessServerDoesNotHoldTheScan() {
        FakeServer("127.0.0.1", 0, "").use { silent ->
            FakeServer("127.0.0.2", silent.port, "x".repeat(4096)).use {
                val started = System.nanoTime()
                assertEquals(emptyList<String>(), SubnetScanner.scan(listOf("127.0.0.1", "127.0.0.2"), silent.port))
                assertTrue((System.nanoTime() - started) / 1_000_000L < 5_000)
            }
        }
    }

    @Test
    fun anInterruptedScanReportsNothingAndStaysInterrupted() {
        FakeServer("127.0.0.1", 0, "SSH-2.0-x\r\n").use { ssh ->
            Thread.currentThread().interrupt()
            assertEquals(emptyList<String>(), SubnetScanner.scan(listOf("127.0.0.1"), ssh.port))
            assertTrue(Thread.interrupted())
        }
    }
}
