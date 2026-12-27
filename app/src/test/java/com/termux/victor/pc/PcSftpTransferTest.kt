package com.termux.victor.pc

import com.termux.victor.pc.sftp.PcSftpPath
import com.termux.victor.pc.sftp.PcSftpTransfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcSftpTransferTest {
    @Test
    fun freeNameIsKept() {
        assertEquals("a.txt", PcSftpTransfer.uniqueLocalName("a.txt") { false })
    }

    @Test
    fun takenNamesGetCounterBeforeExtension() {
        val taken = setOf("a.tar.gz", "a.tar (2).gz")
        assertEquals("a.tar (3).gz", PcSftpTransfer.uniqueLocalName("a.tar.gz") { it in taken })
        assertEquals("notes (2)", PcSftpTransfer.uniqueLocalName("notes") { it == "notes" })
    }

    @Test
    fun dotfileLosesHiddenDotThenNumbered() {
        assertEquals("bashrc (2)", PcSftpTransfer.uniqueLocalName(".bashrc") { it == "bashrc" })
    }

    @Test
    fun unsafeRemoteNameIsCleanedFirst() {
        assertEquals("passwd", PcSftpTransfer.uniqueLocalName("../../etc/passwd") { false })
        assertEquals("download", PcSftpTransfer.uniqueLocalName("..") { false })
    }

    @Test
    fun givesUpWhenEverythingTaken() {
        assertNull(PcSftpTransfer.uniqueLocalName("a.txt") { true })
    }

    @Test
    fun longNamesStayWithinLimit() {
        val long = "n".repeat(300) + ".txt"
        val first = PcSftpTransfer.uniqueLocalName(long) { false }!!
        val second = PcSftpTransfer.uniqueLocalName(long) { it == first }!!
        assertTrue(second.length <= PcSftpPath.MAX_NAME)
        assertTrue(second != first)
    }

    @Test
    fun sizeLabels() {
        assertEquals("0 B", PcSftpTransfer.formatSize(-5))
        assertEquals("0 B", PcSftpTransfer.formatSize(0))
        assertEquals("1023 B", PcSftpTransfer.formatSize(1023))
        assertEquals("1.0 KiB", PcSftpTransfer.formatSize(1024))
        assertEquals("1.5 KiB", PcSftpTransfer.formatSize(1536))
        assertEquals("3.0 MiB", PcSftpTransfer.formatSize(3L * 1024 * 1024))
        assertEquals("8.0 EiB", PcSftpTransfer.formatSize(Long.MAX_VALUE))
    }
}
