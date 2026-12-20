package com.termux.victor.hak5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Hak5DeviceRegistryTest {

    @Test
    fun listsAllFourHak5Devices() {
        val ids = Hak5DeviceRegistry.devices.map { it.id }
        assertEquals(
            listOf(
                Hak5DeviceRegistry.PINEAPPLE_TETRA,
                Hak5DeviceRegistry.PLUNDER_BUG,
                Hak5DeviceRegistry.LAN_TURTLE,
                Hak5DeviceRegistry.PACKET_SQUIRREL
            ),
            ids
        )
    }

    @Test
    fun onlyPacketSquirrelIsStillPlannedAfterH4() {
        assertEquals(
            listOf(Hak5DeviceRegistry.PINEAPPLE_TETRA, Hak5DeviceRegistry.PLUNDER_BUG, Hak5DeviceRegistry.LAN_TURTLE),
            Hak5DeviceRegistry.available().map { it.id }
        )
        assertEquals(listOf(Hak5DeviceRegistry.PACKET_SQUIRREL), Hak5DeviceRegistry.planned().map { it.id })
    }

    @Test
    fun pineappleUsesTheSavedConfigDefaults() {
        val p = Hak5DeviceRegistry.byId(Hak5DeviceRegistry.PINEAPPLE_TETRA)!!
        assertEquals("172.16.42.1:1471", p.addressLabel())
        assertEquals(Hak5Transport.HTTP, p.transport)
    }

    @Test
    fun plunderBugHasNoAddressAndCannotTransmit() {
        val bug = Hak5DeviceRegistry.byId(Hak5DeviceRegistry.PLUNDER_BUG)!!
        assertNull(bug.addressLabel())
        assertFalse(bug.canTransmit)
        assertEquals(Hak5Transport.USB_NIC, bug.transport)
    }

    @Test
    fun sshDevicesUseVendorDefaultAddresses() {
        assertEquals("172.16.84.1:22", Hak5DeviceRegistry.byId(Hak5DeviceRegistry.LAN_TURTLE)!!.addressLabel())
        assertEquals("172.16.32.1:22", Hak5DeviceRegistry.byId(Hak5DeviceRegistry.PACKET_SQUIRREL)!!.addressLabel())
    }

    @Test
    fun phasesFollowThePlanOrder() {
        assertEquals(listOf("H1", "H3", "H4", "H5"), Hak5DeviceRegistry.devices.map { it.phase })
    }

    @Test
    fun unknownIdIsNull() {
        assertNull(Hak5DeviceRegistry.byId("mark7"))
        assertNotNull(Hak5DeviceRegistry.byId(Hak5DeviceRegistry.LAN_TURTLE))
    }

    @Test
    fun auditDetailCarriesNoAddressOrSecret() {
        val detail = Hak5DeviceRegistry.auditDetail(Hak5DeviceRegistry.byId(Hak5DeviceRegistry.LAN_TURTLE)!!)
        assertEquals("device=lan_turtle status=available phase=H4", detail)
        assertFalse(detail.contains("172.16"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHostWithoutPort() {
        Hak5Device("x", "X", Hak5Transport.HTTP, "10.0.0.1", null, "H2", Hak5DeviceStatus.PLANNED, "r", true)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBadId() {
        Hak5Device("Bad Id", "X", Hak5Transport.USB_NIC, null, null, "H2", Hak5DeviceStatus.PLANNED, "r", false)
    }

    @Test
    fun noRootForgeDependencyRemains() {
        val names = Hak5DeviceRegistry.devices.joinToString { it.role + it.displayName }
        assertTrue(!names.contains("RootForge"))
    }
}
