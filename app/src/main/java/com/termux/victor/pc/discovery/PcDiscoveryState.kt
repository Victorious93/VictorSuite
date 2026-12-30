package com.termux.victor.pc.discovery

import com.termux.victor.pc.AddrKind
import com.termux.victor.pc.PcMirrorNet
import com.termux.victor.pc.discovery.PcServiceFilter.Found
import com.termux.victor.pc.discovery.PcServiceFilter.Target
import com.termux.victor.pc.profile.PcProfile

/** How far a My PC list row has been checked. Reachable only means a TCP/SSH answer, not "my PC". */
enum class PcReach { UNKNOWN, CHECKING, REACHABLE, UNREACHABLE }

/** One row of the My PC list: where to try, and what is known about it. */
data class PcDiscoveryRow(val target: Target, val reach: PcReach)

/**
 * What the My PC list knows while discovery runs (docs/REMOTE_PC_PLAN.md section 5), kept free of
 * Android types and of any network code. Immutable: every change returns a new state, so the screen
 * can hold one value and drop a late reply instead of applying it.
 *
 * Nothing here decides that a host is "my PC"; that is the host key against the pin. A record only
 * says where to try.
 */
data class PcDiscoveryState(
    val found: List<Found> = emptyList(),
    val scanning: Boolean = false,
    val scanId: Int = 0,
    val reach: Map<Target, PcReach> = emptyMap(),
) {
    /**
     * Adds one usable mDNS or scan record. The same host and port is kept once; a `_victorpc._tcp`
     * record (it names a profile) replaces a plain SSH record for it, never the other way round.
     * Once [MAX_FOUND] hosts are held, new ones are dropped so a noisy network cannot grow the list.
     */
    fun withFound(record: Found): PcDiscoveryState {
        val at = found.indexOfFirst { it.host == record.host && it.port == record.port }
        if (at < 0) {
            return if (found.size >= MAX_FOUND) this else copy(found = found + record)
        }
        val old = found[at]
        if (old.profileId != null || record.profileId == null) return this
        return copy(found = found.toMutableList().also { it[at] = record })
    }

    /** Starts a scan: a new id, and the earlier scan's late answer will no longer match. */
    fun startScan(): PcDiscoveryState = copy(scanning = true, scanId = scanId + 1)

    /**
     * The scan's answer. Ignored unless it is for the scan now running. Only private LAN IPv4
     * addresses are taken, whatever the scanner returned; each becomes a plain SSH record on port 22.
     */
    fun scanResult(id: Int, hosts: List<String>): PcDiscoveryState {
        if (!scanning || id != scanId) return this
        val added = hosts
            .filter { PcMirrorNet.classify(it) == AddrKind.LAN }
            .fold(this) { state, host -> state.withFound(Found(host, SubnetScanner.SSH_PORT)) }
        return added.copy(scanning = false)
    }

    /** The scan stopped without an answer (cancelled, no Wi-Fi). Ignored unless it is the current scan. */
    fun scanStopped(id: Int): PcDiscoveryState =
        if (scanning && id == scanId) copy(scanning = false) else this

    /** Records how far [target] has been checked. */
    fun withReach(target: Target, value: PcReach): PcDiscoveryState =
        copy(reach = reach + (target to value))

    /** The rows for [profile], best first as `PcServiceFilter.targets` orders them. */
    fun rowsFor(profile: PcProfile): List<PcDiscoveryRow> =
        PcServiceFilter.targets(profile, found).map { PcDiscoveryRow(it, reach[it] ?: PcReach.UNKNOWN) }

    companion object {
        const val MAX_FOUND = 64
    }
}
