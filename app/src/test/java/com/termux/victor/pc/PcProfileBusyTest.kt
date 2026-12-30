package com.termux.victor.pc

import com.termux.victor.pc.share.PcProfileBusy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcProfileBusyTest {
    @Test
    fun secondEntryForTheSameProfileIsRefusedUntilTheFirstCloses() {
        val b = PcProfileBusy()
        val first = b.tryEnter("p1")
        assertNotNull(first)
        assertTrue(b.isBusy("p1"))
        assertNull(b.tryEnter("p1"))
        first!!.close()
        assertFalse(b.isBusy("p1"))
        assertNotNull(b.tryEnter("p1"))
    }

    @Test
    fun otherProfilesAreNotAffected() {
        val b = PcProfileBusy()
        assertNotNull(b.tryEnter("p1"))
        assertNotNull(b.tryEnter("p2"))
    }

    @Test
    fun closeIsIdempotentAndAStaleEntryCannotReleaseANewHolder() {
        val b = PcProfileBusy()
        val old = b.tryEnter("p1")!!
        old.close()
        val fresh = b.tryEnter("p1")!!
        old.close()
        assertTrue(b.isBusy("p1"))
        fresh.close()
        assertFalse(b.isBusy("p1"))
    }

    @Test
    fun emptyAndOverlongIdsAreRefused() {
        val b = PcProfileBusy()
        assertNull(b.tryEnter(""))
        assertNull(b.tryEnter("x".repeat(PcProfileBusy.MAX_ID + 1)))
        assertNotNull(b.tryEnter("x".repeat(PcProfileBusy.MAX_ID)))
    }

    @Test
    fun theTableIsCappedAndFreesUpOnClose() {
        val b = PcProfileBusy()
        val entries = (0 until PcProfileBusy.MAX_HELD).map { b.tryEnter("p$it")!! }
        assertNull(b.tryEnter("extra"))
        entries[0].close()
        assertNotNull(b.tryEnter("extra"))
    }

    @Test
    fun useInTryFinallyReleasesOnException() {
        val b = PcProfileBusy()
        try {
            b.tryEnter("p1")!!.use { throw IllegalStateException("x") }
        } catch (_: IllegalStateException) {
        }
        assertFalse(b.isBusy("p1"))
    }
}
