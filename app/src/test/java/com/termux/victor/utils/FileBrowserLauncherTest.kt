package com.termux.victor.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Victorious Framework: File Browser listens on loopback only and off the zt port. */
class FileBrowserLauncherTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val root = "/data/data/com.termux/files"
    private val oldLines =
        "\n cd ~ > /dev/null && ./.filebrowser/filebrowser -a 0.0.0.0 -p 19951 -r $root & > /dev/null" +
            "\n echo 'filebrowser is running, port 19951, account: admin password: admin'"

    @Test
    fun startLineBindsLoopbackOnItsOwnPort() {
        val line = FileBrowserLauncher.startLine(root)
        assertTrue(line.contains("-a 127.0.0.1 "))
        assertTrue(line.contains("-p 19957 "))
        assertFalse(line.contains("0.0.0.0"))
        assertFalse(line.contains("19951"))
        assertTrue(line.trimEnd().endsWith("> /dev/null 2>&1 &"))
    }

    @Test
    fun rewriteReplacesTheOldLinesAndKeepsEverythingElse() {
        val before = "export A=1\nalias ll='ls -l'$oldLines\nexport B=2"
        val after = FileBrowserLauncher.rewrite(before, root, "File Browser on this phone only")
        assertFalse(after.contains("0.0.0.0"))
        assertFalse(after.contains("19951"))
        assertFalse(after.contains("admin password"))
        assertTrue(after.startsWith("export A=1\nalias ll='ls -l'\nexport B=2\n"))
        assertTrue(after.contains(FileBrowserLauncher.startLine(root)))
        assertTrue(after.endsWith(" echo 'File Browser on this phone only' # victorsuite-filebrowser"))
    }

    @Test
    fun rewriteIsIdempotent() {
        // The real notice says "File Browser" (with a space), so the marker is what finds it again.
        val notice = "File Browser runs on this phone only: http://127.0.0.1:19957"
        val once = FileBrowserLauncher.rewrite("x$oldLines", root, notice)
        assertEquals(once, FileBrowserLauncher.rewrite(once, root, notice))
        assertEquals(1, once.split("\n").count { it.contains("echo '") })
    }

    @Test
    fun aQuoteInTheNoticeCannotBreakTheEchoLine() {
        val after = FileBrowserLauncher.rewrite("x", root, "it's local")
        assertTrue(after.endsWith(" echo 'its local' # victorsuite-filebrowser"))
    }

    @Test
    fun migrateRewritesOnlyTheOldLine() {
        val bashrc = tmp.newFile("bash.bashrc")
        bashrc.writeText("x$oldLines")
        assertTrue(FileBrowserLauncher.migrate(bashrc, root, "n"))
        assertFalse(bashrc.readText().contains("0.0.0.0"))
        assertFalse(FileBrowserLauncher.migrate(bashrc, root, "n"))
    }

    @Test
    fun migrateLeavesAFileWithoutFileBrowserAlone() {
        val bashrc = tmp.newFile("bash.bashrc")
        bashrc.writeText("export A=1\n")
        assertFalse(FileBrowserLauncher.migrate(bashrc, root, "n"))
        assertEquals("export A=1\n", bashrc.readText())
        assertFalse(FileBrowserLauncher.migrate(File(tmp.root, "missing"), root, "n"))
    }
}
