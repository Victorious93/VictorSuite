package com.termux.victor.pc

import com.termux.victor.pc.discovery.PcServiceFilter.Target
import com.termux.victor.pc.ssh.PcConnectPlan
import com.termux.victor.pc.ssh.PcConnectPlan.Attempt
import com.termux.victor.pc.ssh.PcConnectPlan.Network
import com.termux.victor.pc.ssh.PcConnectPlan.Route
import org.junit.Assert.assertEquals
import org.junit.Test

class PcConnectPlanTest {

    private val off = Network(officialTailscaleVpnUp = false, userspaceTailscaleRunning = false)
    private val vpn = Network(officialTailscaleVpnUp = true, userspaceTailscaleRunning = true)
    private val userspace = Network(officialTailscaleVpnUp = false, userspaceTailscaleRunning = true)

    private val lan = Target("192.168.1.20", 22)
    private val tailIp = Target("100.101.102.103", 22)
    private val tailName = Target("pc.tail1234.ts.net", 22)

    @Test
    fun lanComesFirstAndNeedsNoTailscale() {
        val plan = PcConnectPlan.plan(listOf(tailIp, lan), off)
        assertEquals(listOf(Attempt("192.168.1.20", 22, Route.DIRECT)), plan)
    }

    @Test
    fun officialVpnIsReachedDirectlyEvenIfUserspaceIsAlsoRunning() {
        val plan = PcConnectPlan.plan(listOf(lan, tailIp, tailName), vpn)
        assertEquals(
            listOf(
                Attempt("192.168.1.20", 22, Route.DIRECT),
                Attempt("100.101.102.103", 22, Route.DIRECT),
                Attempt("pc.tail1234.ts.net", 22, Route.DIRECT),
            ),
            plan,
        )
    }

    @Test
    fun userspaceTailscaleGoesThroughTheProxy() {
        val plan = PcConnectPlan.plan(listOf(tailIp, lan), userspace)
        assertEquals(
            listOf(
                Attempt("192.168.1.20", 22, Route.DIRECT),
                Attempt("100.101.102.103", 22, Route.USERSPACE_HTTP_PROXY),
            ),
            plan,
        )
    }

    @Test
    fun publicAddressesAndBadPortsAreNeverTried() {
        val plan = PcConnectPlan.plan(
            listOf(Target("8.8.8.8", 22), Target("127.0.0.1", 22), Target("10.0.0.5", 0), Target("", 22)),
            vpn,
        )
        assertEquals(emptyList<Attempt>(), plan)
    }

    @Test
    fun dotLocalIsLanAndOtherNamesGoLastWithoutDuplicates() {
        val plan = PcConnectPlan.plan(
            listOf(Target("mybox", 22), Target("Box.LOCAL.", 2222), tailIp, lan, lan),
            userspace,
        )
        assertEquals(
            listOf(
                Attempt("Box.LOCAL.", 2222, Route.DIRECT),
                Attempt("192.168.1.20", 22, Route.DIRECT),
                Attempt("100.101.102.103", 22, Route.USERSPACE_HTTP_PROXY),
                Attempt("mybox", 22, Route.DIRECT),
            ),
            plan,
        )
    }
}
