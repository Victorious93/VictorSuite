package com.termux.victor.pc

import com.termux.victor.pc.sftp.PcSftpPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PcSftpPathTest {
    @Test
    fun normalizeResolvesDotsAndSlashes() {
        assertEquals("/home/vic/docs", PcSftpPath.normalize("/home//vic/./docs/"))
        assertEquals("/home", PcSftpPath.normalize("/home/vic/.."))
        assertEquals("/", PcSftpPath.normalize("/"))
    }

    @Test
    fun dotDotNeverClimbsAboveRoot() {
        assertEquals("/etc", PcSftpPath.normalize("/../../etc"))
        assertEquals("/", PcSftpPath.normalize("/a/../.."))
    }

    @Test
    fun normalizeRefusesRelativeEmptyControlAndHuge() {
        assertNull(PcSftpPath.normalize(""))
        assertNull(PcSftpPath.normalize("home/vic"))
        assertNull(PcSftpPath.normalize("~/x"))
        assertNull(PcSftpPath.normalize("/a\u0000b"))
        assertNull(PcSftpPath.normalize("/a\nb"))
        assertNull(PcSftpPath.normalize("/" + "a".repeat(PcSftpPath.MAX_PATH)))
    }

    @Test
    fun safeNameAcceptsPlainNamesOnly() {
        assertEquals("notes.txt", PcSftpPath.safeName("notes.txt"))
        assertEquals(".bashrc", PcSftpPath.safeName(".bashrc"))
        assertNull(PcSftpPath.safeName(""))
        assertNull(PcSftpPath.safeName("."))
        assertNull(PcSftpPath.safeName(".."))
        assertNull(PcSftpPath.safeName("a/b"))
        assertNull(PcSftpPath.safeName("a\\b"))
        assertNull(PcSftpPath.safeName("a\tb"))
        assertNull(PcSftpPath.safeName("x".repeat(PcSftpPath.MAX_NAME + 1)))
    }

    @Test
    fun childJoinsAndRefusesUnsafeParts() {
        assertEquals("/a/b", PcSftpPath.child("/a", "b"))
        assertEquals("/b", PcSftpPath.child("/", "b"))
        assertEquals("/a/b", PcSftpPath.child("/a/", "b"))
        assertNull(PcSftpPath.child("/a", ".."))
        assertNull(PcSftpPath.child("/a", "b/c"))
        assertNull(PcSftpPath.child("a", "b"))
    }

    @Test
    fun parentOfRootIsRoot() {
        assertEquals("/a", PcSftpPath.parent("/a/b"))
        assertEquals("/", PcSftpPath.parent("/a"))
        assertEquals("/", PcSftpPath.parent("/"))
        assertNull(PcSftpPath.parent("a"))
    }

    @Test
    fun breadcrumbsListEveryLevel() {
        assertEquals(listOf("/" to "/"), PcSftpPath.breadcrumbs("/"))
        assertEquals(
            listOf("/" to "/", "home" to "/home", "vic" to "/home/vic"),
            PcSftpPath.breadcrumbs("/home/vic/"),
        )
        assertNull(PcSftpPath.breadcrumbs("home"))
    }

    @Test
    fun localDownloadNameIsAlwaysSafe() {
        assertEquals("report.pdf", PcSftpPath.localDownloadName("report.pdf"))
        assertEquals("passwd", PcSftpPath.localDownloadName("../../etc/passwd"))
        assertEquals("bashrc", PcSftpPath.localDownloadName(".bashrc"))
        assertEquals("a_b", PcSftpPath.localDownloadName("a\nb"))
        assertEquals("download", PcSftpPath.localDownloadName(".."))
        assertEquals("download", PcSftpPath.localDownloadName(""))
        assertEquals("download", PcSftpPath.localDownloadName("dir/"))
        assertEquals(PcSftpPath.MAX_NAME, PcSftpPath.localDownloadName("x".repeat(400)).length)
    }
}
