package com.termux.victor.x11

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class X11LoaderTest {
    private val own = "67:17:C5:5A:BE:9E:0D:F8:C6:03:C9:A0:F3:F3:67:B6:CA:BD:B0:1F:3E:58:3A:4F:F6:44:E5:DF:3D:4C:31:D3"

    @Test
    fun trustsVictorSuitesOwnCertificateInAnyHexStyle() {
        assertTrue(X11Loader.isTrusted(own.replace(":", "").lowercase(), own))
    }

    @Test
    fun trustsUpstreamTermuxX11TestKey() {
        assertTrue(X11Loader.isTrusted(X11Loader.UPSTREAM_TEST_KEY_SHA256, null))
    }

    @Test
    fun refusesAnyOtherCertificateOrMissingValues() {
        assertFalse(X11Loader.isTrusted("00".repeat(32), own))
        assertFalse(X11Loader.isTrusted("", own))
        assertFalse(X11Loader.isTrusted(null, own))
        assertFalse(X11Loader.isTrusted(own, null))
    }

    @Test
    fun sha256IsUppercaseHex() {
        assertEquals("BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD", X11Loader.sha256("abc".toByteArray()))
    }
}
