package com.termux.victor.pc

import com.termux.victor.pc.sftp.PcSftpOps
import com.termux.victor.pc.sftp.PcSftpOps.Plan
import com.termux.victor.pc.sftp.PcSftpOps.Refusal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PcSftpOpsTest {
    private val ex = setOf("a.txt", "docs", "b.txt")

    private fun refused(p: Plan, r: Refusal) = assertEquals(Plan.Refused(r), p)

    @Test
    fun renamePlansFullPaths() {
        assertEquals(Plan.Rename("/home/v/a.txt", "/home/v/c.txt"), PcSftpOps.rename("/home/v/", "a.txt", "c.txt", ex))
        assertEquals(Plan.Rename("/a.txt", "/z"), PcSftpOps.rename("/", "a.txt", "z", ex))
    }

    @Test
    fun renameRefusals() {
        refused(PcSftpOps.rename("rel", "a.txt", "c", ex), Refusal.BAD_DIRECTORY)
        refused(PcSftpOps.rename("/h", "a.txt", "../c", ex), Refusal.BAD_NAME)
        refused(PcSftpOps.rename("/h", "a.txt", "", ex), Refusal.BAD_NAME)
        refused(PcSftpOps.rename("/h", "..", "c", ex), Refusal.BAD_NAME)
        refused(PcSftpOps.rename("/h", "nope", "c", ex), Refusal.MISSING)
        refused(PcSftpOps.rename("/h", "a.txt", "a.txt", ex), Refusal.UNCHANGED)
        refused(PcSftpOps.rename("/h", "a.txt", "b.txt", ex), Refusal.EXISTS)
    }

    @Test
    fun mkdirPlanAndRefusals() {
        assertEquals(Plan.Mkdir("/h/new"), PcSftpOps.mkdir("/h", "new", ex))
        refused(PcSftpOps.mkdir("/h", "docs", ex), Refusal.EXISTS)
        refused(PcSftpOps.mkdir("/h", "a/b", ex), Refusal.BAD_NAME)
        refused(PcSftpOps.mkdir("", "x", ex), Refusal.BAD_DIRECTORY)
    }

    @Test
    fun deleteNeedsConfirmationText() {
        val f = PcSftpOps.delete("/h", "a.txt", false, ex) as Plan.Delete
        assertEquals("/h/a.txt", f.path)
        assertTrue(f.confirmText.contains("a.txt") && f.confirmText.contains("cannot be undone"))
        val d = PcSftpOps.delete("/h", "docs", true, ex) as Plan.Delete
        assertTrue(d.isDir && d.confirmText.contains("empty folder"))
    }

    @Test
    fun deleteRefusals() {
        refused(PcSftpOps.delete("/h", "nope", false, ex), Refusal.MISSING)
        refused(PcSftpOps.delete("/h", "..", true, setOf("..")), Refusal.BAD_NAME)
        refused(PcSftpOps.delete("/h", "a/b", false, ex), Refusal.BAD_NAME)
        refused(PcSftpOps.delete("x", "a", false, ex), Refusal.BAD_DIRECTORY)
    }

    @Test
    fun uploadNeverOverwritesAndCleansName() {
        assertEquals(Plan.Upload("/h/new.txt", "new.txt"), PcSftpOps.upload("/h", "new.txt", ex))
        assertEquals(Plan.Upload("/h/a (2).txt", "a (2).txt"), PcSftpOps.upload("/h", "a.txt", ex))
        assertEquals(Plan.Upload("/h/passwd", "passwd"), PcSftpOps.upload("/h", "../../passwd", ex))
        refused(PcSftpOps.upload("/h", "a.txt", ex + (2..1000).map { "a ($it).txt" }), Refusal.EXISTS)
        refused(PcSftpOps.upload("nope", "a", ex), Refusal.BAD_DIRECTORY)
    }
}
