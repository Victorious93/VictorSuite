package com.termux.victor.pc

import com.termux.victor.pc.discovery.PcServiceFilter
import com.termux.victor.pc.discovery.PcServiceFilter.Found
import com.termux.victor.pc.discovery.PcServiceFilter.Target
import com.termux.victor.pc.profile.PcProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PcServiceFilterTest {

    private val id = "ABCDEF234567"

    private fun txt(v: String?, profileId: String?): Map<String, ByteArray?> =
        mapOf("v" to v?.toByteArray(), "id" to profileId?.toByteArray())

    private fun accept(
        type: String = "_victorpc._tcp",
        address: String = "192.168.1.20",
        port: Int = 22,
        txt: Map<String, ByteArray?> = txt("1", id),
    ) = PcServiceFilter.accept(type, address, port, txt)

    @Test
    fun aVictorPcRecordCarriesItsProfileIdWithOrWithoutDots() {
        val expected = Found("192.168.1.20", 22, id)
        assertEquals(expected, accept())
        assertEquals(expected, accept(type = "._victorpc._tcp"))
        assertEquals(expected, accept(type = "_victorpc._tcp."))
    }

    @Test
    fun anSshRecordNeedsNoTxtAndNeverClaimsAProfile() {
        assertEquals(Found("10.0.0.5", 2222), accept(type = "_ssh._tcp.", address = "10.0.0.5", port = 2222))
    }

    @Test
    fun unusableRecordsAreRefused() {
        assertNull(accept(type = "_http._tcp"))
        for (address in listOf("8.8.8.8", "100.64.0.1", "127.0.0.1", "fe80::1", "pc.local", "")) {
            assertNull(address, accept(address = address))
        }
        assertNull(accept(port = 0))
        assertNull(accept(port = 65536))
        assertNull(accept(txt = emptyMap()))
        assertNull(accept(txt = txt("2", id)))
        assertNull(accept(txt = txt("1", null)))
        assertNull(accept(txt = txt("1", "abc")))
    }

    @Test
    fun targetsPreferThisPcsRecordsThenTheLastSeenHostAndSkipOtherProfiles() {
        val profile = PcProfile(
            id, "PC", "alex", listOf("192.168.1.10", "pc.example.ts.net"), 2200, listOf("unused"),
            emptySet(), 1, lastSeenHost = "pc.example.ts.net", lastSeenAtMillis = 2,
        )
        val found = listOf(
            Found("192.168.1.99", 22),
            Found("192.168.1.30", 22, "ZZZZZZ234567"),
            Found("192.168.1.20", 22, id),
            Found("192.168.1.10", 2200),
        )
        assertEquals(
            listOf(
                Target("192.168.1.20", 22),
                Target("pc.example.ts.net", 2200),
                Target("192.168.1.10", 2200),
                Target("192.168.1.99", 22),
            ),
            PcServiceFilter.targets(profile, found),
        )
    }
}
