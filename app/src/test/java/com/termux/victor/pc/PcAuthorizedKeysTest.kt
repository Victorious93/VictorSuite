package com.termux.victor.pc

import com.termux.victor.pc.share.PcAuthorizedKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class PcAuthorizedKeysTest {
    private val comment = "victorpc:ABCDEFGHIJKLMNOP:filemanager"
    private val other = "victorpc:ABCDEFGHIJKLMNOP:droidcommand"

    private fun ed25519(fill: Int): String {
        fun s(b: ByteArray) = byteArrayOf(0, 0, 0, b.size.toByte()) + b
        val blob = s("ssh-ed25519".toByteArray()) + s(ByteArray(32) { fill.toByte() })
        return "ssh-ed25519 " + Base64.getEncoder().encodeToString(blob)
    }

    private fun line(fill: Int, c: String = comment) = "restrict ${ed25519(fill)} $c"
    private val ownerKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIOwnerKeyOwnerKeyOwnerKeyOwnerKeyOwner me@laptop"

    @Test
    fun addsToAnEmptyFileAndEndsWithANewline() {
        val e = PcAuthorizedKeys.upsert("", comment, line(1))!!
        assertEquals(line(1) + "\n", e.text)
        assertEquals(0, e.replaced)
    }

    @Test
    fun keepsOtherLinesExactlyAndAppends() {
        val existing = "# mine\n$ownerKey\n\n${line(2, other)}\n"
        val e = PcAuthorizedKeys.upsert(existing, comment, line(1))!!
        assertEquals(existing + line(1) + "\n", e.text)
    }

    @Test
    fun addsMissingFinalNewlineBeforeAppending() {
        val e = PcAuthorizedKeys.upsert(ownerKey, comment, line(1))!!
        assertEquals("$ownerKey\n${line(1)}\n", e.text)
    }

    @Test
    fun replacesEveryLineWithTheSameComment() {
        val existing = "${line(1)}\n$ownerKey\n${line(2)}\n"
        val e = PcAuthorizedKeys.upsert(existing, comment, line(3))!!
        assertEquals(2, e.replaced)
        assertEquals("$ownerKey\n${line(3)}\n", e.text)
    }

    @Test
    fun enrollingTwiceGivesOneLine() {
        val once = PcAuthorizedKeys.upsert("", comment, line(1))!!.text
        val twice = PcAuthorizedKeys.upsert(once, comment, line(1))!!
        assertEquals(once, twice.text)
        assertEquals(1, twice.replaced)
    }

    @Test
    fun aLineThatOnlyMentionsTheCommentIsNotTouched() {
        val tricky = "ssh-ed25519 AAAA note $comment extra"
        val e = PcAuthorizedKeys.upsert("$tricky\n", comment, line(1))!!
        assertTrue(e.text.startsWith("$tricky\n"))
        assertEquals(0, e.replaced)
    }

    @Test
    fun handlesCrlfAndTrailingBlanksOnTheOldLine() {
        val e = PcAuthorizedKeys.upsert("${line(1)} \r\n$ownerKey\r\n", comment, line(2))!!
        assertEquals(1, e.replaced)
        assertEquals("$ownerKey\r\n${line(2)}\n", e.text)
    }

    @Test
    fun removeDropsOnlyThisAppsLine() {
        val existing = "$ownerKey\n${line(1)}\n${line(2, other)}\n"
        val e = PcAuthorizedKeys.remove(existing, comment)!!
        assertEquals(1, e.replaced)
        assertEquals("$ownerKey\n${line(2, other)}\n", e.text)
    }

    @Test
    fun removeWithNothingToRemoveReturnsTheFileUnchanged() {
        val existing = "$ownerKey"
        val e = PcAuthorizedKeys.remove(existing, comment)!!
        assertEquals(0, e.replaced)
        assertEquals(existing, e.text)
    }

    @Test
    fun removingTheLastLineLeavesAnEmptyFile() {
        assertEquals("", PcAuthorizedKeys.remove("${line(1)}\n", comment)!!.text)
    }

    @Test
    fun refusesCommentsThatAreNotVictorpcComments() {
        for (bad in listOf("", "me@laptop", "victorpc:abc:app", "victorpc:ABCDEFGHIJKLMNOP:", "victorpc:ABCDEFGHIJKLMNOP:a b", "victorpc:ABCDEFGHIJKLMNOP:a\nb")) {
            assertNull(bad, PcAuthorizedKeys.remove("", bad))
            assertNull(bad, PcAuthorizedKeys.upsert("", bad, line(1)))
        }
    }

    @Test
    fun refusesLinesThatAreNotOneRestrictedKeyWithThatComment() {
        val key = ed25519(1)
        val bad = listOf(
            "$key $comment",
            "restrict,pty $key $comment",
            "command=\"x\" restrict $key $comment",
            "restrict $key $other",
            "restrict $key $comment\n$ownerKey",
            "restrict $key $comment ",
            "restrict ssh-rsa AAAAB3NzaC1yc2E $comment",
            "restrict ssh-ed25519 AAAA $comment",
        )
        for (l in bad) assertNull(l, PcAuthorizedKeys.upsert("", comment, l))
    }

    @Test
    fun refusesHugeOrBinaryExistingFiles() {
        assertNull(PcAuthorizedKeys.upsert("a".repeat(PcAuthorizedKeys.MAX_BYTES + 1), comment, line(1)))
        assertNull(PcAuthorizedKeys.upsert("a\u0000b\n", comment, line(1)))
        assertNull(PcAuthorizedKeys.remove("a\u0000b\n", comment))
        assertNotNull(PcAuthorizedKeys.upsert("a".repeat(PcAuthorizedKeys.MAX_BYTES), comment, line(1)))
    }

    @Test
    fun containsFindsTheWholeLineOnly() {
        val l = line(1)
        assertTrue(PcAuthorizedKeys.contains("x\n$l\r\ny\n", l))
        assertFalse(PcAuthorizedKeys.contains("x $l\n", l))
        assertFalse(PcAuthorizedKeys.contains("", l))
    }
}
