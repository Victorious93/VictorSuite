package com.termux.victor.pc

import com.termux.victor.pc.share.PcEnrollGuard
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcEnrollGuardTest {
    private var clock = 1_000_000L
    private fun limit() = PcEnrollGuard.RateLimit(now = { clock })

    @Test
    fun fiveRequestsPassAndTheSixthInTheSameMinuteIsRefused() {
        val l = limit()
        repeat(5) { assertTrue("request ${it + 1}", l.tryAcquire("ai.droidcommand.app")) }
        assertFalse(l.tryAcquire("ai.droidcommand.app"))
        clock += 59_999
        assertFalse(l.tryAcquire("ai.droidcommand.app"))
    }

    @Test
    fun theWindowSlidesAndRefusedRequestsAreNotCounted() {
        val l = limit()
        repeat(5) { assertTrue(l.tryAcquire("a")) }
        repeat(20) { clock += 1_000; assertFalse(l.tryAcquire("a")) }
        clock += 40_000 // 60 s after the first five were accepted
        assertTrue(l.tryAcquire("a"))
    }

    @Test
    fun eachCallerHasItsOwnCount() {
        val l = limit()
        repeat(5) { assertTrue(l.tryAcquire("a")) }
        assertFalse(l.tryAcquire("a"))
        assertTrue(l.tryAcquire("b"))
    }

    @Test
    fun anEmptyOrHugePackageNameIsRefused() {
        val l = limit()
        assertFalse(l.tryAcquire(""))
        assertFalse(l.tryAcquire("x".repeat(PcEnrollGuard.MAX_PACKAGE + 1)))
        assertTrue(l.tryAcquire("x".repeat(PcEnrollGuard.MAX_PACKAGE)))
    }

    @Test
    fun aFloodOfMadeUpCallersCannotGrowTheTableOrEvictARealCaller() {
        val l = limit()
        repeat(5) { assertTrue(l.tryAcquire("real.app")) }
        for (i in 0 until PcEnrollGuard.MAX_CALLERS * 3) l.tryAcquire("fake.$i")
        assertFalse("table is full: a new caller is refused", l.tryAcquire("fake.new"))
        assertFalse("the real caller is still at its limit", l.tryAcquire("real.app"))
        clock += 60_000
        assertTrue("callers age out and the table frees up", l.tryAcquire("fake.new"))
        assertTrue(l.tryAcquire("real.app"))
    }

    @Test
    fun anAuditLineIsOneJsonObjectWithTheSixSpecFieldsInOrder() {
        val line = PcEnrollGuard.AuditLine.of(1234L, "ai.droidcommand.app", "AB".repeat(32), "enroll", "7Q2M4KX9TB5N", "ok")
        assertFalse(line.contains('\n'))
        val o = JSONObject(line)
        assertEquals(1234L, o.getLong("time"))
        assertEquals("ai.droidcommand.app", o.getString("caller"))
        assertEquals("AB".repeat(32), o.getString("cert"))
        assertEquals("enroll", o.getString("op"))
        assertEquals("7Q2M4KX9TB5N", o.getString("profile"))
        assertEquals("ok", o.getString("result"))
        assertEquals(6, o.length())
        val keys = Regex("\"(\\w+)\":").findAll(line).map { it.groupValues[1] }.toList()
        assertEquals(listOf("time", "caller", "cert", "op", "profile", "result"), keys)
    }

    @Test
    fun hostileTextCannotBreakTheLineOrInjectAField() {
        val evil = "x\",\"result\":\"ok\"}\n{\"time\":0"
        val line = PcEnrollGuard.AuditLine.of(1L, evil, "c\r\nd\u2028e", "unknown", evil, "bad_request")
        assertFalse(line.contains('\n') || line.contains('\r') || line.contains('\u2028'))
        val o = JSONObject(line)
        assertEquals(6, o.length())
        assertEquals("bad_request", o.getString("result"))
        assertEquals(evil.replace('\n', '?'), o.getString("caller"))
    }

    @Test
    fun missingValuesAndLongTextAreWrittenAsEmptyOrCut() {
        val o = JSONObject(PcEnrollGuard.AuditLine.of(1L, "p", null, "unknown", null, "bad_request"))
        assertEquals("", o.getString("cert"))
        assertEquals("", o.getString("profile"))
        val long = JSONObject(PcEnrollGuard.AuditLine.of(1L, "y".repeat(5000), null, "enroll", null, "ok"))
        assertEquals(PcEnrollGuard.AuditLine.MAX_FIELD, long.getString("caller").length)
    }
}
