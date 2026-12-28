package com.termux.victor.pc

import com.termux.victor.pc.sftp.PcSftpBrowserState as B
import com.termux.victor.pc.sftp.PcSftpListing.Raw
import com.termux.victor.pc.sftp.PcSftpOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PcSftpBrowserStateTest {

    private val raw = listOf(Raw("docs", true, 0), Raw("a.txt", false, 5), Raw("b.txt", false, 7))

    private fun shown(dir: String = "/home/vic"): B.State =
        B.loaded(B.start(dir)!!, dir, raw)

    @Test
    fun startNormalisesAndRejectsBadDirectories() {
        assertEquals("/a/b", B.start("/a/./b/")!!.dir)
        assertTrue(B.start("/a")!!.loading)
        assertNull(B.start("relative"))
        assertNull(B.start(""))
        assertNull(B.start("/a\u0000b"))
    }

    @Test
    fun loadedShowsSortedRowsAndClearsLoading() {
        val s = shown()
        assertFalse(s.loading)
        assertNull(s.error)
        assertEquals(listOf("docs", "a.txt", "b.txt"), s.entries.map { it.name })
    }

    @Test
    fun staleListingAndStaleErrorAreIgnored() {
        val s = B.start("/new")!!
        assertSame(s, B.loaded(s, "/old", raw))
        assertSame(s, B.failed(s, "/old", "IOException"))
    }

    @Test
    fun failedKeepsOnlyTheClassNameAndEmptiesTheView() {
        val s = B.failed(shown(), "/home/vic", "SftpException")
        assertEquals("SftpException", s.error)
        assertTrue(s.entries.isEmpty())
        assertFalse(s.loading)
        assertEquals("Error", B.failed(shown(), "/home/vic", "").error)
        assertEquals(120, B.failed(shown(), "/home/vic", "X".repeat(500)).error!!.length)
    }

    @Test
    fun openOnlyAcceptsAListedDirectory() {
        val s = shown()
        val inDocs = B.open(s, "docs")
        assertEquals("/home/vic/docs", inDocs.dir)
        assertTrue(inDocs.loading)
        assertTrue(inDocs.entries.isEmpty())
        assertSame(s, B.open(s, "a.txt"))
        assertSame(s, B.open(s, ".."))
        assertSame(s, B.open(s, "../etc"))
        assertSame(s, B.open(s, "missing"))
    }

    @Test
    fun upStopsAtRoot() {
        assertEquals("/home", B.up(shown()).dir)
        val root = B.loaded(B.start("/")!!, "/", raw)
        assertSame(root, B.up(root))
    }

    @Test
    fun jumpOnlyToABreadcrumbOfTheCurrentDirectory() {
        val s = shown("/home/vic")
        assertEquals("/", B.jump(s, "/").dir)
        assertEquals("/home", B.jump(s, "/home").dir)
        assertSame(s, B.jump(s, "/home/vic"))
        assertSame(s, B.jump(s, "/etc"))
        assertSame(s, B.jump(s, "/home/vic/docs"))
        assertSame(s, B.jump(s, "/home/../etc"))
    }

    @Test
    fun refreshReloadsTheSameDirectoryAndDropsSelection() {
        val s = B.select(shown(), "a.txt")
        val r = B.refresh(s)
        assertEquals("/home/vic", r.dir)
        assertTrue(r.loading)
        assertNull(r.selected)
    }

    @Test
    fun selectNeedsAListedName() {
        val s = shown()
        assertEquals("a.txt", B.select(s, "a.txt").selected)
        assertSame(s, B.select(s, "nope"))
        assertNull(B.select(B.select(s, "a.txt"), null).selected)
    }

    @Test
    fun deleteIsHeldWithItsConfirmationText() {
        val s = B.requestDeleteSelected(B.select(shown(), "a.txt"))
        val p = s.pending as PcSftpOps.Plan.Delete
        assertEquals("/home/vic/a.txt", p.path)
        assertFalse(p.isDir)
        assertTrue(p.confirmText.contains("a.txt"))
        assertNull(s.refusal)
    }

    @Test
    fun deleteWithoutASelectionIsRefused() {
        val s = B.requestDeleteSelected(shown())
        assertNull(s.pending)
        assertEquals(PcSftpOps.Refusal.MISSING, s.refusal)
    }

    @Test
    fun renameToAnExistingNameIsRefusedAndNothingIsHeld() {
        val s = B.requestRenameSelected(B.select(shown(), "a.txt"), "b.txt")
        assertNull(s.pending)
        assertEquals(PcSftpOps.Refusal.EXISTS, s.refusal)
        val bad = B.requestRenameSelected(B.select(shown(), "a.txt"), "../x")
        assertNull(bad.pending)
        assertEquals(PcSftpOps.Refusal.BAD_NAME, bad.refusal)
    }

    @Test
    fun renameMkdirAndUploadAreHeldWhenAllowed() {
        val base = B.select(shown(), "a.txt")
        assertEquals(
            PcSftpOps.Plan.Rename("/home/vic/a.txt", "/home/vic/c.txt"),
            B.requestRenameSelected(base, "c.txt").pending
        )
        assertEquals(PcSftpOps.Plan.Mkdir("/home/vic/new"), B.requestMkdir(base, "new").pending)
        assertEquals(
            PcSftpOps.Plan.Upload("/home/vic/a (2).txt", "a (2).txt"),
            B.requestUpload(base, "a.txt").pending
        )
        assertEquals(PcSftpOps.Refusal.EXISTS, B.requestMkdir(base, "docs").refusal)
    }

    @Test
    fun aRefusalReplacesAnEarlierPendingPlan() {
        val held = B.requestMkdir(shown(), "new")
        assertTrue(held.pending != null)
        val refused = B.requestMkdir(held, "docs")
        assertNull(refused.pending)
        assertEquals(PcSftpOps.Refusal.EXISTS, refused.refusal)
    }

    @Test
    fun pendingDoesNotSurviveMovingOrANewListing() {
        val held = B.requestDeleteSelected(B.select(shown(), "docs"))
        assertTrue(held.pending is PcSftpOps.Plan.Delete)
        assertNull(B.open(held, "docs").pending)
        assertNull(B.up(held).pending)
        assertNull(B.refresh(held).pending)
        assertNull(B.loaded(held, "/home/vic", raw).pending)
        assertNull(B.failed(held, "/home/vic", "IOException").pending)
    }

    @Test
    fun clearPendingDropsPlanAndRefusal() {
        val s = B.clearPending(B.requestMkdir(shown(), "docs"))
        assertNull(s.pending)
        assertNull(s.refusal)
    }

    @Test
    fun directoryDeleteCarriesTheEmptyFolderNote() {
        val p = B.requestDeleteSelected(B.select(shown(), "docs")).pending as PcSftpOps.Plan.Delete
        assertTrue(p.isDir)
        assertTrue(p.confirmText.contains("empty folder"))
    }

    @Test
    fun hostileNamesFromThePcNeverBecomeRowsOrTargets() {
        val s = B.loaded(
            B.start("/d")!!, "/d",
            listOf(Raw("..", true, 0), Raw("x/y", false, 1), Raw("ok", false, 1))
        )
        assertEquals(listOf("ok"), s.entries.map { it.name })
        assertEquals(1, s.skipped)
        assertSame(s, B.open(s, "x/y"))
        assertSame(s, B.select(s, "x/y"))
    }
}
