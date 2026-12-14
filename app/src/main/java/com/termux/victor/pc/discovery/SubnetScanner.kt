package com.termux.victor.pc.discovery

import com.termux.victor.pc.AddrKind
import com.termux.victor.pc.PcMirrorNet
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/**
 * The fallback when mDNS finds no PC (docs/REMOTE_PC_PLAN.md section 5): a TCP scan of the Wi-Fi
 * prefix for SSH servers, run only when the user asks. It reads the server banner and sends nothing.
 *
 * A result is only a candidate. Whether it is "my PC" is decided by its host key against the pinned
 * one, which this class does not check. Blocking; callers must stay off the main thread, and may
 * interrupt the calling thread to stop early.
 */
object SubnetScanner {
    const val SSH_PORT = 22
    private const val MIN_PREFIX = 24
    private const val TIMEOUT_MILLIS = 300
    private const val PARALLEL = 32

    // RFC 4253 section 4.2: a server may send other lines before its banner; a banner is at most 255 bytes.
    private const val MAX_BANNER_BYTES = 1024

    /**
     * The addresses to try for this phone's [address]/[prefixLength]: private LAN only, never wider
     * than the /24 around the phone, without the network, broadcast and own addresses. Empty for
     * anything else (tailnet, public, loopback, malformed, /31 and /32).
     */
    fun candidates(address: String, prefixLength: Int): List<String> {
        if (PcMirrorNet.classify(address) != AddrKind.LAN || prefixLength !in 0..32) return emptyList()
        val octets = PcMirrorNet.parseIpv4(address) ?: return emptyList()
        val own = octets.fold(0) { value, octet -> (value shl 8) or octet }
        val prefix = maxOf(prefixLength, MIN_PREFIX)
        val mask = -1 shl (32 - prefix)
        val network = own and mask
        val broadcast = network or mask.inv()
        return (network + 1 until broadcast)
            .filter { it != own }
            .map { ip -> "${ip ushr 24 and 255}.${ip ushr 16 and 255}.${ip ushr 8 and 255}.${ip and 255}" }
            // A prefix shorter than the private range itself must not reach outside it.
            .filter { PcMirrorNet.classify(it) == AddrKind.LAN }
    }

    /** The [hosts] that greet with an SSH 2.0 banner on [port], in the order given. */
    fun scan(
        hosts: List<String>,
        port: Int = SSH_PORT,
        timeoutMillis: Int = TIMEOUT_MILLIS,
        parallel: Int = PARALLEL,
    ): List<String> {
        require(PcMirrorNet.isValidPort(port) && timeoutMillis > 0 && parallel > 0)
        if (hosts.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(minOf(parallel, hosts.size))
        try {
            val results = pool.invokeAll(hosts.map { host -> Callable { isSshServer(host, port, timeoutMillis) } })
            return hosts.filterIndexed { i, _ ->
                try {
                    results[i].get()
                } catch (e: ExecutionException) {
                    false
                }
            }
        } catch (e: InterruptedException) {
            // Cancelled: report nothing rather than a partial list that looks complete.
            Thread.currentThread().interrupt()
            return emptyList()
        } finally {
            pool.shutdownNow()
        }
    }

    /** Connecting and reading the banner each get [timeoutMillis]; a slow trickle cannot extend it. */
    private fun isSshServer(host: String, port: Int, timeoutMillis: Int): Boolean {
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMillis)
                val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
                val input = socket.getInputStream()
                val received = StringBuilder()
                val buffer = ByteArray(256)
                while (received.length < MAX_BANNER_BYTES) {
                    val left = (deadline - System.nanoTime()) / 1_000_000L
                    if (left <= 0) return false
                    socket.soTimeout = left.toInt()
                    val n = input.read(buffer)
                    if (n < 0) return false
                    received.append(String(buffer, 0, n, Charsets.ISO_8859_1))
                    // Only complete lines count.
                    if (received.substring(0, received.lastIndexOf("\n") + 1).lineSequence()
                            .any { it.startsWith("SSH-2.0-") }
                    ) {
                        return true
                    }
                }
                return false
            }
        } catch (e: IOException) {
            return false
        }
    }
}
