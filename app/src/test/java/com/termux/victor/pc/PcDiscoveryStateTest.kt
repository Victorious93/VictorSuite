package com.termux.victor.pc

import com.termux.victor.pc.discovery.PcDiscoveryRow
import com.termux.victor.pc.discovery.PcDiscoveryState
import com.termux.victor.pc.discovery.PcReach
import com.termux.victor.pc.discovery.PcServiceFilter.Found
import com.termux.victor.pc.discovery.PcServiceFilter.Target
import com.termux.victor.pc.profile.PcProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcDiscoveryStateTest {

    private val id = "ABCDEF234567"

    private fun profile(lastSeen: String? = null, hosts: List<String> = emptyList()) = PcProfile(
        id = id, name = "pc", user = "me", hosts = hosts, sshPort = 22, hostKeys = emptyList(),
        capabilities = emptySet(), pairedAtMillis = 1L, lastSeenHost = lastSeen,
    )

    @Test
    fun theSameHostAndPortIsKeptOnce() {
        val s = PcDiscoveryState().withFound(Found("192.168.1.5", 22)).withFound(Found("192.168.1.5", 22))
        assertEquals(listOf(Found("192.168.1.5", 22)), s.found)
        val other = s.withFound(Found("192.168.1.5", 2222))
        assertEquals(2, other.found.size)
    }

    @Test
    fun aProfileRecordReplacesAPlainOneButNeverTheOtherWayRound() {
        val plain = Found("192.168.1.5", 22)
        val named = Found("192.168.1.5", 22, id)
        assertEquals(listOf(named), PcDiscoveryState().withFound(plain).withFound(named).found)
        assertEquals(listOf(named), PcDiscoveryState().withFound(named).withFound(plain).found)
        val another = Found("192.168.1.5", 22, "ZZZZZZ234567")
        assertEquals(listOf(named), PcDiscoveryState().withFound(named).withFound(another).found)
    }

    @Test
    fun theListStopsGrowingAtTheCap() {
        var s = PcDiscoveryState()
        for (i in 1..PcDiscoveryState.MAX_FOUND + 10) s = s.withFound(Found("10.0.0.$i", 22))
        assertEquals(PcDiscoveryState.MAX_FOUND, s.found.size)
        // A record for a host already held can still upgrade at the cap.
        val upgraded = s.withFound(Found("10.0.0.1", 22, id))
        assertEquals(id, upgraded.found.first { it.host == "10.0.0.1" }.profileId)
        assertEquals(PcDiscoveryState.MAX_FOUND, upgraded.found.size)
    }

    @Test
    fun aScanResultAddsLanHostsOnPort22AndEndsTheScan() {
        val s = PcDiscoveryState().startScan()
        assertTrue(s.scanning)
        val done = s.scanResult(s.scanId, listOf("192.168.1.7", "8.8.8.8", "100.64.1.2", "127.0.0.1", "nonsense"))
        assertFalse(done.scanning)
        assertEquals(listOf(Found("192.168.1.7", 22)), done.found)
    }

    @Test
    fun aLateOrUnrequestedScanAnswerIsIgnored() {
        val first = PcDiscoveryState().startScan()
        val second = first.startScan()
        assertEquals(second, second.scanResult(first.scanId, listOf("192.168.1.7")))
        assertEquals(second, second.scanStopped(first.scanId))
        val idle = PcDiscoveryState()
        assertEquals(idle, idle.scanResult(0, listOf("192.168.1.7")))
        val done = second.scanResult(second.scanId, emptyList())
        assertEquals(done, done.scanResult(second.scanId, listOf("192.168.1.7")))
    }

    @Test
    fun aStoppedScanEndsWithoutAddingHosts() {
        val s = PcDiscoveryState().startScan()
        val stopped = s.scanStopped(s.scanId)
        assertFalse(stopped.scanning)
        assertTrue(stopped.found.isEmpty())
    }

    @Test
    fun rowsFollowTheTargetOrderAndCarryReachability() {
        val s = PcDiscoveryState()
            .withFound(Found("192.168.1.9", 22))
            .withFound(Found("192.168.1.5", 22, id))
            .withReach(Target("192.168.1.5", 22), PcReach.REACHABLE)
            .withReach(Target("192.168.1.8", 22), PcReach.UNREACHABLE)
        val rows = s.rowsFor(profile(lastSeen = "192.168.1.8"))
        assertEquals(
            listOf(
                PcDiscoveryRow(Target("192.168.1.5", 22), PcReach.REACHABLE),
                PcDiscoveryRow(Target("192.168.1.8", 22), PcReach.UNREACHABLE),
                PcDiscoveryRow(Target("192.168.1.9", 22), PcReach.UNKNOWN),
            ),
            rows,
        )
    }

    @Test
    fun aRecordNamingAnotherProfileIsNotARowForThisOne() {
        val s = PcDiscoveryState().withFound(Found("192.168.1.5", 22, "ZZZZZZ234567"))
        assertTrue(s.rowsFor(profile()).isEmpty())
    }
}
