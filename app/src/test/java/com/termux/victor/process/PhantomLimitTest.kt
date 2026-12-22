package com.termux.victor.process

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhantomLimitTest {
    @Test
    fun android14AndUpAlsoTurnsOffTheMonitorSetting() {
        val cmds = PhantomLimit.commands(34)
        assertEquals("settings put global settings_enable_monitor_phantom_procs false", cmds.first())
        assertTrue(cmds.last().endsWith("max_phantom_processes 2147483647"))
        assertEquals(3, cmds.size)
    }

    @Test
    fun android12And13OnlyUseDeviceConfig() {
        listOf(31, 32, 33).forEach { sdk ->
            val cmds = PhantomLimit.commands(sdk)
            assertEquals(2, cmds.size)
            assertFalse(cmds.any { it.contains("settings put global") })
        }
    }

    @Test
    fun restoreUndoesEachLiftStep() {
        assertTrue(PhantomLimit.restoreCommands(34).contains("settings put global settings_enable_monitor_phantom_procs true"))
        assertTrue(PhantomLimit.restoreCommands(33).none { it.contains("settings put global") })
        assertTrue(PhantomLimit.restoreCommands(33).first().contains("device_config delete activity_manager max_phantom_processes"))
    }

    @Test
    fun adbCommandQuotesAllStepsInOneShell() {
        val cmd = PhantomLimit.adbCommand(34)
        assertTrue(cmd.startsWith("adb shell \"settings put global"))
        assertTrue(cmd.endsWith("2147483647\""))
        assertEquals(2, Regex("; ").findAll(cmd).count())
    }

    @Test
    fun stateWithoutRootNeverGuessesOnAndroid12And13() {
        assertEquals(PhantomLimit.State.NOT_LIMITED, PhantomLimit.stateWithoutRoot(30, null))
        assertEquals(PhantomLimit.State.UNKNOWN_WITHOUT_ROOT, PhantomLimit.stateWithoutRoot(32, "false"))
        assertEquals(PhantomLimit.State.LIFTED, PhantomLimit.stateWithoutRoot(34, "false"))
        assertEquals(PhantomLimit.State.LIMITED, PhantomLimit.stateWithoutRoot(34, null))
        assertEquals(PhantomLimit.State.LIMITED, PhantomLimit.stateWithoutRoot(35, "true"))
    }

    @Test
    fun limitOutputParsing() {
        assertEquals(true, PhantomLimit.liftedFromLimitOutput("2147483647\n"))
        assertEquals(false, PhantomLimit.liftedFromLimitOutput("32"))
        assertNull(PhantomLimit.liftedFromLimitOutput("null"))
        assertNull(PhantomLimit.liftedFromLimitOutput(null))
    }
}
