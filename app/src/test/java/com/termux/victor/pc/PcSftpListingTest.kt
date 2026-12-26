package com.termux.victor.pc

import com.termux.victor.pc.sftp.PcSftpListing
import com.termux.victor.pc.sftp.PcSftpListing.Raw
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcSftpListingTest {
    @Test
    fun directoriesFirstThenCaseInsensitiveNames() {
        val r = PcSftpListing.build(
            "/home/vic",
            listOf(Raw("b.txt", false, 3), Raw("Zeta", true, 0), Raw("alpha", true, 0), Raw("A.txt", false, 9))
        )!!
        assertEquals(listOf("alpha", "Zeta", "A.txt", "b.txt"), r.entries.map { it.name })
        assertEquals("/home/vic/alpha", r.entries[0].path)
        assertEquals(0, r.skipped)
        assertFalse(r.truncated)
    }

    @Test
    fun dotEntriesDroppedSilentlyUnsafeNamesCounted() {
        val r = PcSftpListing.build(
            "/",
            listOf(
                Raw(".", true, 0), Raw("..", true, 0), Raw("ok", false, 1),
                Raw("a/b", false, 1), Raw("x\ny", false, 1), Raw("", false, 1), Raw("n".repeat(300), false, 1)
            )
        )!!
        assertEquals(listOf("ok"), r.entries.map { it.name })
        assertEquals("/ok", r.entries[0].path)
        assertEquals(4, r.skipped)
    }

    @Test
    fun duplicateNamesKeepFirstAndCountTheRest() {
        val r = PcSftpListing.build("/d", listOf(Raw("f", false, 1), Raw("f", true, 2)))!!
        assertEquals(1, r.entries.size)
        assertFalse(r.entries[0].isDir)
        assertEquals(1, r.skipped)
    }

    @Test
    fun negativeSizeBecomesZeroAndLinkFlagKept() {
        val r = PcSftpListing.build("/d", listOf(Raw("l", false, -5, isLink = true)))!!
        assertEquals(0L, r.entries[0].size)
        assertTrue(r.entries[0].isLink)
    }

    @Test
    fun invalidDirectoryReturnsNull() {
        assertNull(PcSftpListing.build("relative", emptyList()))
        assertNull(PcSftpListing.build("", emptyList()))
    }

    @Test
    fun listingIsCappedAndFlagged() {
        val raw = (0 until PcSftpListing.MAX_ENTRIES + 3).map { Raw("f%05d".format(it), false, 1) }
        val r = PcSftpListing.build("/big", raw)!!
        assertEquals(PcSftpListing.MAX_ENTRIES, r.entries.size)
        assertTrue(r.truncated)
        assertEquals("f00000", r.entries[0].name)
    }
}
