package com.termux.victor.pc.ssh

import com.termux.victor.pc.AddrKind
import com.termux.victor.pc.PcMirrorNet
import com.termux.victor.pc.discovery.PcServiceFilter.Target

/**
 * Which hosts to try, and through what, when connecting to a paired PC
 * (docs/REMOTE_PC_PLAN.md section 5). Pure logic: no sockets, no DNS, no Android types.
 *
 * Order: LAN first (never depends on Tailscale), then tailnet hosts directly if the official
 * Tailscale VPN is up, else through the built-in userspace `tailscaled` HTTP proxy if it is running.
 * A routable (public) IPv4 address is never attempted. This only decides where to try; the pinned
 * host key ([PcHostKeyPin]) still decides whether the answering machine is the PC.
 */
object PcConnectPlan {

    enum class Route { DIRECT, USERSPACE_HTTP_PROXY }

    data class Attempt(val host: String, val port: Int, val route: Route)

    /** What the phone currently offers, measured by the caller. */
    data class Network(val officialTailscaleVpnUp: Boolean, val userspaceTailscaleRunning: Boolean)

    private enum class HostClass { LAN, TAILNET, OTHER, REFUSED }

    private fun classify(host: String): HostClass {
        val h = host.lowercase().trimEnd('.')
        if (h.isEmpty()) return HostClass.REFUSED
        if (PcMirrorNet.parseIpv4(h) != null) {
            return when (PcMirrorNet.classify(h)) {
                AddrKind.LAN -> HostClass.LAN
                AddrKind.TAILSCALE -> HostClass.TAILNET
                else -> HostClass.REFUSED
            }
        }
        return when {
            h.endsWith(".ts.net") -> HostClass.TAILNET
            h.endsWith(".local") -> HostClass.LAN
            // Other DNS names and IPv6 literals: no way to tell where they point, so they go last.
            else -> HostClass.OTHER
        }
    }

    /** [targets] in the caller's preferred order (see `PcServiceFilter.targets`). Duplicates are dropped. */
    fun plan(targets: List<Target>, network: Network): List<Attempt> {
        val lan = ArrayList<Attempt>()
        val tail = ArrayList<Attempt>()
        val other = ArrayList<Attempt>()
        for (t in targets) {
            if (!PcMirrorNet.isValidPort(t.port)) continue
            when (classify(t.host)) {
                HostClass.LAN -> lan += Attempt(t.host, t.port, Route.DIRECT)
                HostClass.TAILNET -> when {
                    network.officialTailscaleVpnUp -> tail += Attempt(t.host, t.port, Route.DIRECT)
                    network.userspaceTailscaleRunning ->
                        tail += Attempt(t.host, t.port, Route.USERSPACE_HTTP_PROXY)
                }
                HostClass.OTHER -> other += Attempt(t.host, t.port, Route.DIRECT)
                HostClass.REFUSED -> Unit
            }
        }
        return (lan + tail + other).distinct()
    }
}
