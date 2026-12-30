package com.termux.victor.pc

import com.termux.victor.pc.profile.PcProfile
import com.termux.victor.pc.share.PcConsumerPins
import com.termux.victor.pc.share.PcProfileRows
import com.termux.victor.pc.share.PcProfileRows.Access
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcProfileRowsTest {

    private val fm = PcConsumerPins.CONSUMERS.first { it.packageName == "ai.victorious.filemanager" }

    private fun profile(id: String, paired: Long, seen: Pair<String, Long>? = null) = PcProfile(
        id = id, name = "pc-$id", user = "me", hosts = listOf("192.168.1.2", "pc.local"), sshPort = 22,
        hostKeys = listOf("ssh-ed25519:SHA256:aaa", "ssh-rsa:SHA256:bbb"), capabilities = setOf("sftp", "adb"),
        pairedAtMillis = paired, lastSeenHost = seen?.first, lastSeenAtMillis = seen?.second,
    )

    private val a = profile("AAAAAAAAAAAA", 200L)
    private val b = profile("BBBBBBBBBBBB", 100L, "pc.local" to 150L)
    private val granted = Access.Granted(fm)

    private fun rows(access: Access, only: String? = null, reach: (String) -> Boolean? = { null }, enrolled: (String) -> Boolean = { false }) =
        PcProfileRows.rows(access, listOf(a, b), only, reach, enrolled)

    private fun access(packages: List<String> = listOf(fm.packageName), signers: List<String> = listOf(fm.signer), consent: Boolean = true) =
        PcProfileRows.access(packages, signers) { consent }

    @Test fun pinnedCallerWithConsentIsGranted() {
        assertEquals(Access.Granted(fm), access())
        assertEquals("granted", PcProfileRows.consentStatus(access()))
    }

    @Test fun pinnedCallerWithoutConsentGetsRequiredAndNoRows() {
        val x = access(consent = false)
        assertEquals(Access.ConsentRequired(fm), x)
        assertEquals("required", PcProfileRows.consentStatus(x))
        assertTrue(rows(x).isEmpty())
    }

    @Test fun unpinnedCallerIsDeniedAndConsentIsNeverAsked() {
        var asked = false
        val x = PcProfileRows.access(listOf("evil.app"), listOf(fm.signer)) { asked = true; true }
        assertEquals(Access.Denied, x)
        assertNull(PcProfileRows.consentStatus(x))
        assertTrue(!asked)
        assertEquals(Access.Denied, access(signers = listOf("00:11")))
        assertEquals(Access.Denied, access(packages = listOf(fm.packageName, "other")))
        assertEquals(Access.Denied, access(signers = listOf(fm.signer, fm.signer)))
        assertTrue(rows(Access.Denied).isEmpty())
    }

    @Test fun columnsMatchTheSpecOrderAndEveryRowFitsThem() {
        assertEquals(13, PcProfileRows.COLUMNS.size)
        assertEquals("schema_version", PcProfileRows.COLUMNS.first())
        assertEquals("caller_enrolled", PcProfileRows.COLUMNS.last())
        assertTrue(rows(granted).all { it.size == PcProfileRows.COLUMNS.size })
    }

    @Test fun rowsAreOldestPairingFirst() {
        assertEquals(listOf("BBBBBBBBBBBB", "AAAAAAAAAAAA"), rows(granted).map { it[1] })
    }

    @Test fun equalPairingTimesBreakTiesById() {
        val x = profile("ZZZZZZZZZZZZ", 5L)
        val y = profile("CCCCCCCCCCCC", 5L)
        val out = PcProfileRows.rows(granted, listOf(x, y), null, { null }, { false })
        assertEquals(listOf("CCCCCCCCCCCC", "ZZZZZZZZZZZZ"), out.map { it[1] })
    }

    @Test fun rowValuesFollowTheSpec() {
        val r = rows(granted, only = "BBBBBBBBBBBB", reach = { true }, enrolled = { true }).single()
        assertEquals(
            listOf<Any?>(
                1, "BBBBBBBBBBBB", "pc-BBBBBBBBBBBB", "me", "192.168.1.2,pc.local", 22,
                "ssh-ed25519:SHA256:aaa;ssh-rsa:SHA256:bbb", "adb,sftp", 100L, "pc.local", 150L, 1, 1,
            ),
            r,
        )
    }

    @Test fun neverSeenProfileHasNullLastSeenColumns() {
        val r = rows(granted, only = "AAAAAAAAAAAA").single()
        assertNull(r[9])
        assertNull(r[10])
    }

    @Test fun reachableIsOneZeroOrUnknown() {
        fun reach(v: Boolean?) = rows(granted, only = "AAAAAAAAAAAA", reach = { v }).single()[11]
        assertEquals(1, reach(true))
        assertEquals(0, reach(false))
        assertEquals(-1, reach(null))
    }

    @Test fun callerEnrolledIsPerProfile() {
        val out = rows(granted, enrolled = { it == "AAAAAAAAAAAA" })
        assertEquals(listOf(0, 1), out.map { it[12] })
    }

    @Test fun itemQueryGivesOneRowOrNone() {
        assertEquals(1, rows(granted, only = "AAAAAAAAAAAA").size)
        assertTrue(rows(granted, only = "CCCCCCCCCCCC").isEmpty())
        assertTrue(rows(granted, only = "aaaaaaaaaaaa").isEmpty())
        assertTrue(rows(granted, only = "A' OR 1=1").isEmpty())
        assertTrue(rows(granted, only = "").isEmpty())
    }
}
