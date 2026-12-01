package com.termux.victor.boot

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootScriptsTest {
    private fun tmp(): File = Files.createTempDirectory("vsboot").toFile().apply { deleteOnExit() }

    @Test fun collectSortsRegularFilesByName() {
        val d = tmp()
        File(d, "20-b").writeText("x"); File(d, "10-a").writeText("x"); File(d, "30-c").writeText("x")
        File(d, "subdir").mkdir()
        assertEquals(listOf("10-a", "20-b", "30-c"), BootScripts.collect(d).map { it.name })
    }

    @Test fun missingOrEmptyDirGivesNothing() {
        assertTrue(BootScripts.collect(File(tmp(), "nope")).isEmpty())
        assertTrue(BootScripts.collect(tmp()).isEmpty())
    }

    @Test fun shouldRunOnlyWhenEnabledAndNoCompanion() {
        assertTrue(BootScripts.shouldRun(enabled = true, companionInstalled = false))
        assertFalse(BootScripts.shouldRun(enabled = false, companionInstalled = false))
        assertFalse(BootScripts.shouldRun(enabled = true, companionInstalled = true))
        assertFalse(BootScripts.shouldRun(enabled = false, companionInstalled = true))
    }

    @Test fun ensureExecutableSetsBits() {
        val f = File(tmp(), "s").apply { writeText("#!/bin/sh\n"); setExecutable(false) }
        BootScripts.ensureReadableAndExecutable(f)
        assertTrue(f.canExecute())
    }

    @Test fun jobIdsAndCompanionPackageMatchUpstream() {
        assertEquals(1000, BootScripts.JOB_ID_BASE)
        assertEquals("com.termux.boot", BootScripts.COMPANION_PACKAGE)
    }
}
