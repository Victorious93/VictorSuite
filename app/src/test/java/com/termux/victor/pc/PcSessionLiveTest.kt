package com.termux.victor.pc

import com.termux.victor.pc.agent.PcSessionLive
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcSessionLiveTest {
    private var clock = 1_000_000L
    private fun live(max: Long = 1000L) = PcSessionLive(max) { clock }

    @Test fun startsClosed() = assertFalse(live().isLive())

    @Test fun openMakesLiveAndCloseEndsIt() {
        val l = live()
        l.open(); assertTrue(l.isLive())
        l.close(); assertFalse(l.isLive())
    }

    @Test fun closeWhenNotOpenIsNoOp() {
        val l = live(); l.close(); assertFalse(l.isLive())
    }

    @Test fun expiresAtMaxLifetime() {
        val l = live(1000L); l.open()
        clock += 999; assertTrue(l.isLive())
        clock += 1; assertFalse(l.isLive())
    }

    @Test fun expiredStaysClosedEvenIfClockRewinds() {
        val l = live(1000L); l.open()
        clock += 5000; assertFalse(l.isLive())
        clock -= 5000; assertFalse(l.isLive())
    }

    @Test fun clockGoingBackwardsBeforeOpenIsNotLive() {
        val l = live(1000L); l.open()
        clock -= 1; assertFalse(l.isLive())
    }

    @Test fun reopenRestartsTheWindow() {
        val l = live(1000L); l.open()
        clock += 900; l.open()
        clock += 900; assertTrue(l.isLive())
    }

    @Test fun rejectsBadLifetime() {
        for (bad in listOf(0L, -1L, PcSessionLive.MAX_ALLOWED_LIFETIME_MILLIS + 1)) {
            try { PcSessionLive(bad) { 0L }; throw AssertionError("accepted $bad") } catch (e: IllegalArgumentException) { }
        }
    }

    @Test fun defaultIsTwelveHours() {
        assertTrue(PcSessionLive.DEFAULT_MAX_LIFETIME_MILLIS == 12L * 3600 * 1000)
    }
}
