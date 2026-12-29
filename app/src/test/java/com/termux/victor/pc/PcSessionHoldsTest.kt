package com.termux.victor.pc

import com.termux.victor.pc.agent.PcSessionHolds
import com.termux.victor.pc.agent.PcSessionLive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcSessionHoldsTest {
    private var clock = 1_000_000L
    private val live = PcSessionLive(1000L) { clock }
    private val holds = PcSessionHolds(live)

    @Test fun closedUntilFirstHold() {
        assertFalse(live.isLive())
        holds.acquire()
        assertTrue(live.isLive())
    }

    @Test fun lastReleaseClosesNotTheFirst() {
        val a = holds.acquire(); val b = holds.acquire()
        a.release(); assertTrue(live.isLive()); assertEquals(1, holds.holdCount())
        b.release(); assertFalse(live.isLive()); assertEquals(0, holds.holdCount())
    }

    @Test fun releaseTwiceCountsOnce() {
        val a = holds.acquire(); val b = holds.acquire()
        a.release(); a.release()
        assertEquals(1, holds.holdCount())
        assertTrue(live.isLive())
        b.release()
        assertFalse(live.isLive())
    }

    @Test fun closeAllClosesAndDeactivatesHolds() {
        val a = holds.acquire(); val b = holds.acquire()
        holds.closeAll()
        assertFalse(live.isLive()); assertFalse(a.isActive()); assertFalse(b.isActive())
        assertEquals(0, holds.holdCount())
    }

    @Test fun staleHoldReleaseAfterCloseAllCannotUndercountNewSession() {
        val old = holds.acquire()
        holds.closeAll()
        val fresh = holds.acquire()
        old.release()
        assertEquals(1, holds.holdCount())
        assertTrue(live.isLive()); assertTrue(fresh.isActive()); assertFalse(old.isActive())
    }

    @Test fun joiningDoesNotExtendTheSession() {
        holds.acquire()
        clock += 900
        holds.acquire()
        clock += 100
        assertFalse(live.isLive())
    }

    @Test fun expiredSessionMakesHoldsInactive() {
        val a = holds.acquire()
        clock += 1000
        assertFalse(a.isActive())
    }

    @Test fun reacquireAfterAllReleasedStartsFreshSession() {
        val a = holds.acquire(); clock += 900; a.release()
        clock += 500
        val b = holds.acquire()
        clock += 900
        assertTrue(b.isActive())
    }

    @Test fun releaseWithNoHoldsIsHarmless() {
        val a = holds.acquire(); a.release(); a.release()
        assertEquals(0, holds.holdCount())
        assertFalse(live.isLive())
    }
}
