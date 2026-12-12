package com.termux.victor.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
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
        assertEquals(1, once.split("\n").count { it.contains("echo '$notice'") })
        assertEquals(1, once.split("\n").count { it.contains(FileBrowserLauncher.CHECK_SCRIPT) })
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

    @Test
    fun rewriteAddsTheOneTimeLoginCheckAndItsResultLine() {
        val after = FileBrowserLauncher.rewrite("x", root, "n")
        val lines = after.split("\n")
        val check = lines.single { it.contains(FileBrowserLauncher.CHECK_SCRIPT) }
        assertEquals(FileBrowserLauncher.loginCheckLine(root), check)
        assertTrue(check.contains("[ ! -f ~/.victorsuite_history/filebrowser-login-checked ]"))
        assertTrue(check.contains("> /dev/null 2>&1 &"))
        assertTrue(lines.contains(FileBrowserLauncher.RESULT_LINE))
        // Every line after "x" and the start line carries the marker.
        lines.drop(2).forEach { assertTrue(it, it.trimEnd().endsWith(FileBrowserLauncher.MARKER)) }
    }

    @Test
    fun aStartLineWithoutTheLoginCheckStillNeedsMigration() {
        val withoutCheck = "x\n" + FileBrowserLauncher.startLine(root)
        assertTrue(FileBrowserLauncher.needsMigration(withoutCheck))
        assertFalse(FileBrowserLauncher.needsMigration(FileBrowserLauncher.rewrite(withoutCheck, root, "n")))
    }

    @Test
    fun loginCheckScriptOnlyReplacesTheDefaultLogin() {
        val script = FileBrowserLauncher.loginCheckScript()
        assertFalse("unresolved template", script.contains("\${"))
        assertTrue(script.contains("\"password\":\"admin\""))
        assertTrue(script.contains("if [ \"\$code\" = 200 ]; then"))
        assertTrue(script.contains("users update admin --password \"\$PASS\""))
        assertTrue(script.contains("-a 127.0.0.1 -p 19957 "))
        assertTrue(script.contains("umask 077"))
        // 0.0.0.0 appears only in the pattern that stops an old all-interfaces File Browser.
        assertEquals(1, script.split("0\\.0\\.0\\.0").size - 1)
        assertFalse(script.contains("-a 0.0.0.0 -p"))
    }

    @Test
    fun writeLoginCheckIsIdempotent() {
        val home = tmp.newFolder("home")
        val script = FileBrowserLauncher.writeLoginCheck(home)
        assertEquals(File(home, ".victorsuite_history/filebrowser-login.sh"), script)
        assertEquals(FileBrowserLauncher.loginCheckScript(), script.readText())
        val stamp = script.lastModified()
        FileBrowserLauncher.writeLoginCheck(home)
        assertEquals(stamp, script.lastModified())
    }

    /** Runs the real script with stub curl, pkill and File Browser binaries. */
    private fun runCheck(home: File, curlCode: String): String {
        val bin = File(home.parentFile, "bin").apply { mkdirs() }
        fun stub(name: String, body: String) =
            File(bin, name).apply { writeText("#!/bin/sh\n$body\n"); setExecutable(true) }
        stub("curl", "printf '%s' '$curlCode'")
        stub("pkill", "echo \"pkill \$*\" >> \"\$HOME/log\"; exit 1")
        stub("sleep", ":")
        File(home, ".filebrowser").mkdirs()
        File(home, ".filebrowser/filebrowser").apply {
            writeText("#!/bin/sh\necho \"fb \$*\" >> \"\$HOME/log\"\n"); setExecutable(true)
        }
        File(home, "filebrowser.db").createNewFile()
        val script = FileBrowserLauncher.writeLoginCheck(home)
        val pb = ProcessBuilder("/bin/sh", script.path, root).redirectErrorStream(true)
        pb.environment()["HOME"] = home.path
        pb.environment()["PATH"] = bin.path + ":/usr/bin:/bin"
        val p = pb.start()
        p.inputStream.readBytes()
        assertEquals(0, p.waitFor())
        return File(home, "log").takeIf { it.isFile }?.readText() ?: ""
    }

    @Test
    fun theScriptReplacesAdminAdminOnceAndSavesTheLogin() {
        assumeTrue(File("/bin/sh").canExecute())
        val home = tmp.newFolder("h1", "home")
        val log = runCheck(home, "200")
        assertTrue(log, log.contains("users update admin --password "))
        assertTrue(log, log.contains("fb -a 127.0.0.1 -p 19957 "))
        val result = File(home, ".victorsuite_history/filebrowser-login.txt").readText()
        assertTrue(Regex("admin / [A-Za-z0-9]{16}").containsMatchIn(result))
        assertTrue(File(home, ".victorsuite_history/filebrowser-login-checked").isFile)
        File(home, "log").delete()
        assertFalse(runCheck(home, "200").contains("users update"))
    }

    @Test
    fun theScriptLeavesAChangedPasswordAlone() {
        assumeTrue(File("/bin/sh").canExecute())
        val home = tmp.newFolder("h2", "home")
        assertFalse(runCheck(home, "403").contains("users update"))
        assertFalse(File(home, ".victorsuite_history/filebrowser-login.txt").exists())
        assertTrue(File(home, ".victorsuite_history/filebrowser-login-checked").isFile)
    }

    @Test
    fun theScriptRetriesLaterWhenFileBrowserIsNotRunning() {
        assumeTrue(File("/bin/sh").canExecute())
        val home = tmp.newFolder("h3", "home")
        assertFalse(runCheck(home, "000").contains("users update"))
        assertFalse(File(home, ".victorsuite_history/filebrowser-login-checked").exists())
    }
}
