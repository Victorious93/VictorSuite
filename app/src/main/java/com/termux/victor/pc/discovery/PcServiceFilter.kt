package com.termux.victor.pc.discovery

import com.termux.victor.pc.AddrKind
import com.termux.victor.pc.PcMirrorNet
import com.termux.victor.pc.model.PairingPayload
import com.termux.victor.pc.profile.PcProfile

/**
 * What to make of an mDNS answer (docs/REMOTE_PC_PLAN.md section 5), kept free of Android types.
 *
 * Anything on the Wi-Fi can advertise anything, so a result only says where to try. Whether a host is
 * "my PC" is decided by its host key against the pinned one, which this object does not check.
 */
object PcServiceFilter {
    const val VICTORPC_TYPE = "_victorpc._tcp"
    const val SSH_TYPE = "_ssh._tcp"

    /** [profileId] is set only for a `_victorpc._tcp` record. */
    data class Found(val host: String, val port: Int, val profileId: String? = null)

    data class Target(val host: String, val port: Int)

    /**
     * One resolved service, or null if it is not usable: unknown type, not a private LAN IPv4
     * address, bad port, or a victorpc record without TXT `v=1` and a well-formed `id`.
     */
    fun accept(serviceType: String, address: String, port: Int, txt: Map<String, ByteArray?>): Found? {
        if (PcMirrorNet.classify(address) != AddrKind.LAN || !PcMirrorNet.isValidPort(port)) return null
        // NsdManager adds a leading or trailing dot to the type on some Android versions.
        return when (serviceType.trim('.')) {
            SSH_TYPE -> Found(address, port)
            VICTORPC_TYPE -> {
                if (text(txt["v"]) != "1") return null
                val id = text(txt["id"])?.takeIf { PairingPayload.PROFILE_ID.matches(it) } ?: return null
                Found(address, port, id)
            }
            else -> null
        }
    }

    /**
     * Where to look for [profile] on the LAN, best first: its own victorpc records, the last seen
     * host, the paired hosts, then other SSH servers. Records naming another profile are left out.
     */
    fun targets(profile: PcProfile, found: List<Found>): List<Target> {
        val own = found.filter { it.profileId == profile.id }.map { Target(it.host, it.port) }
        val stored = (listOfNotNull(profile.lastSeenHost) + profile.hosts).map { Target(it, profile.sshPort) }
        val others = found.filter { it.profileId == null }.map { Target(it.host, it.port) }
        return (own + stored + others).distinct()
    }

    private fun text(value: ByteArray?): String? = value?.toString(Charsets.UTF_8)
}
