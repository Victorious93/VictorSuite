package com.termux.victor.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LegacyNameMigrationTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun historyDirAndStartupPathsAreRenamed() {
        val files = tmp.newFolder("files")
        val home = File(files, "home").also { it.mkdirs() }
        File(home, ".xinhao_history").mkdirs()
        File(home, ".xinhao_history/start_command.sh").writeText("echo (~/.xinhao_history/start_command.sh)")
        File(files, "usr/etc").mkdirs()
        val bashrc = File(files, "usr/etc/bash.bashrc")
        bashrc.writeText("x\n cd ~ > /dev/null && ./.xinhao_history/start_command.sh")

        LegacyNameMigration.migrateHistory(home)

        assertFalse(File(home, ".xinhao_history").exists())
        assertTrue(File(home, ".victorsuite_history/start_command.sh").readText().contains(".victorsuite_history"))
        assertEquals("x\n cd ~ > /dev/null && ./.victorsuite_history/start_command.sh", bashrc.readText())
    }

    @Test
    fun historyMigrationDoesNotOverwriteExistingNewDir() {
        val home = tmp.newFolder("home")
        File(home, ".xinhao_history").mkdirs()
        File(home, ".victorsuite_history").mkdirs()
        File(home, ".victorsuite_history/keep").writeText("1")

        LegacyNameMigration.migrateHistory(home)

        assertTrue(File(home, ".xinhao_history").exists())
        assertEquals("1", File(home, ".victorsuite_history/keep").readText())
    }

    @Test
    fun infoJsonIsRenamedInEveryFilesDirOnly() {
        val root = tmp.newFolder("root")
        for (n in listOf("files", "files2", "other")) {
            File(root, n).mkdirs()
            File(root, "$n/xinhao_system.infoJson").writeText(n)
        }

        LegacyNameMigration.migrateInfoJson(root)

        assertEquals("files", File(root, "files/victorsuite_system.infoJson").readText())
        assertEquals("files2", File(root, "files2/victorsuite_system.infoJson").readText())
        assertFalse(File(root, "files/xinhao_system.infoJson").exists())
        assertTrue(File(root, "other/xinhao_system.infoJson").exists())
        assertFalse(File(root, "other/victorsuite_system.infoJson").exists())
    }
}
