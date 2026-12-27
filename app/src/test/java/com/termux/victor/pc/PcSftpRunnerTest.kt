package com.termux.victor.pc

import com.termux.victor.pc.sftp.PcSftpChannel
import com.termux.victor.pc.sftp.PcSftpListing
import com.termux.victor.pc.sftp.PcSftpOps
import com.termux.victor.pc.sftp.PcSftpOps.Plan
import com.termux.victor.pc.sftp.PcSftpRunner
import com.termux.victor.pc.sftp.PcSftpRunner.Outcome
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PcSftpRunnerTest {

    private class Fake(val present: MutableSet<String> = mutableSetOf(), val failWith: Exception? = null) : PcSftpChannel {
        val calls = mutableListOf<String>()
        private fun rec(s: String) { calls.add(s); failWith?.let { throw it } }
        override fun list(path: String): List<PcSftpListing.Raw> = emptyList()
        override fun exists(path: String) = path in present
        override fun rename(from: String, to: String) = rec("rename $from $to")
        override fun mkdir(path: String) = rec("mkdir $path")
        override fun rm(path: String) = rec("rm $path")
        override fun rmdir(path: String) = rec("rmdir $path")
        override fun put(data: InputStream, remotePath: String) = rec("put $remotePath")
        var content = ByteArray(0)
        override fun get(remotePath: String, out: OutputStream) { rec("get $remotePath"); out.write(content) }
    }

    private val data get() = ByteArrayInputStream(byteArrayOf(1))

    @Test
    fun renameMkdirAndUploadRunWhenTargetIsFree() {
        val f = Fake()
        assertEquals(Outcome.Done, PcSftpRunner.run(f, Plan.Rename("/h/a", "/h/b")))
        assertEquals(Outcome.Done, PcSftpRunner.run(f, Plan.Mkdir("/h/new")))
        assertEquals(Outcome.Done, PcSftpRunner.run(f, Plan.Upload("/h/u.txt", "u.txt"), uploadData = data))
        assertEquals(listOf("rename /h/a /h/b", "mkdir /h/new", "put /h/u.txt"), f.calls)
    }

    @Test
    fun targetThatAppearedAfterTheListingIsNeverOverwritten() {
        val f = Fake(present = mutableSetOf("/h/b", "/h/new", "/h/u.txt"))
        assertEquals(Outcome.TargetExists, PcSftpRunner.run(f, Plan.Rename("/h/a", "/h/b")))
        assertEquals(Outcome.TargetExists, PcSftpRunner.run(f, Plan.Mkdir("/h/new")))
        assertEquals(Outcome.TargetExists, PcSftpRunner.run(f, Plan.Upload("/h/u.txt", "u.txt"), uploadData = data))
        assertTrue(f.calls.isEmpty())
    }

    @Test
    fun deleteNeedsConfirmationAndUsesRmOrRmdir() {
        val f = Fake()
        val file = Plan.Delete("/h/a", false, "x")
        val dir = Plan.Delete("/h/d", true, "x")
        assertEquals(Outcome.NeedsConfirmation, PcSftpRunner.run(f, file))
        assertTrue(f.calls.isEmpty())
        assertEquals(Outcome.Done, PcSftpRunner.run(f, file, confirmedDelete = true))
        assertEquals(Outcome.Done, PcSftpRunner.run(f, dir, confirmedDelete = true))
        assertEquals(listOf("rm /h/a", "rmdir /h/d"), f.calls)
    }

    @Test
    fun rootAndNonCanonicalPathsAreNeverRun() {
        val f = Fake()
        assertEquals(Outcome.Refused(PcSftpOps.Refusal.ROOT), PcSftpRunner.run(f, Plan.Delete("/", true, "x"), confirmedDelete = true))
        assertEquals(Outcome.Refused(PcSftpOps.Refusal.ROOT), PcSftpRunner.run(f, Plan.Delete("/h/../x", false, "x"), confirmedDelete = true))
        assertEquals(Outcome.Refused(PcSftpOps.Refusal.BAD_NAME), PcSftpRunner.run(f, Plan.Rename("/h/a", "/h/../b")))
        assertEquals(Outcome.Refused(PcSftpOps.Refusal.BAD_NAME), PcSftpRunner.run(f, Plan.Mkdir("rel")))
        assertTrue(f.calls.isEmpty())
    }

    @Test
    fun refusedPlanIsReportedAndNotRun() {
        val f = Fake()
        assertEquals(
            Outcome.Refused(PcSftpOps.Refusal.EXISTS),
            PcSftpRunner.run(f, Plan.Refused(PcSftpOps.Refusal.EXISTS)),
        )
        assertTrue(f.calls.isEmpty())
    }

    @Test
    fun uploadWithoutDataDoesNothing() {
        val f = Fake()
        assertEquals(Outcome.MissingUploadData, PcSftpRunner.run(f, Plan.Upload("/h/u", "u")))
        assertTrue(f.calls.isEmpty())
    }

    @Test
    fun serverErrorTextNeverLeaksOnlyTheClassName() {
        val f = Fake(failWith = IllegalStateException("secret /home/v/x\u0007"))
        val out = PcSftpRunner.run(f, Plan.Mkdir("/h/n"))
        assertEquals(Outcome.Failed("IllegalStateException"), out)
    }

    @Test
    fun downloadWritesTheFileAndStopsAtTheLimit() {
        val f = Fake()
        f.content = ByteArray(10) { it.toByte() }
        val ok = ByteArrayOutputStream()
        assertEquals(Outcome.Done, PcSftpRunner.download(f, "/h/a.bin", ok, maxBytes = 10))
        assertEquals(10, ok.size())
        val cut = ByteArrayOutputStream()
        assertEquals(Outcome.TooLarge, PcSftpRunner.download(f, "/h/a.bin", cut, maxBytes = 9))
        assertTrue(cut.size() <= 9)
    }

    @Test
    fun downloadRefusesRootAndNonCanonicalPathsAndReportsOnlyTheErrorClass() {
        val f = Fake()
        val out = ByteArrayOutputStream()
        assertEquals(Outcome.Refused(PcSftpOps.Refusal.BAD_NAME), PcSftpRunner.download(f, "/", out))
        assertEquals(Outcome.Refused(PcSftpOps.Refusal.BAD_NAME), PcSftpRunner.download(f, "/h/../x", out))
        assertTrue(f.calls.isEmpty())
        val bad = Fake(failWith = IllegalStateException("secret /path"))
        assertEquals(Outcome.Failed("IllegalStateException"), PcSftpRunner.download(bad, "/h/a", out))
    }
}
