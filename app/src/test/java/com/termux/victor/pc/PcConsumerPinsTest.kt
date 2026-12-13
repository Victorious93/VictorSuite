package com.termux.victor.pc

import com.termux.victor.pc.share.PcConsumerPins
import com.termux.victor.pc.share.PcConsumerPins.Right
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PcConsumerPinsTest {

    private fun pin(name: String) = PcConsumerPins.CONSUMERS.single { it.packageName == name }.signer

    @Test
    fun eachListedAppAuthorizesWithItsOwnSigner() {
        for (c in PcConsumerPins.CONSUMERS) {
            assertEquals(c, PcConsumerPins.authorize(listOf(c.packageName), listOf(c.signer)))
            val bare = c.signer.replace(":", "").lowercase()
            assertNotNull(PcConsumerPins.authorize(listOf(c.packageName), listOf(bare)))
        }
    }

    @Test
    fun droidcommandMayReadAndOpenButNeverEnroll() {
        val c = PcConsumerPins.authorize(listOf("ai.droidcommand.app"), listOf(pin("ai.droidcommand.app")))!!
        assertEquals(setOf(Right.READ_PROFILES, Right.OPEN_PC), c.rights)
    }

    @Test
    fun anythingElseIsRefused() {
        val name = "ai.victorious.filemanager"
        val good = pin(name)
        val other = pin("ai.droidcommand.app")
        assertNull(PcConsumerPins.authorize(listOf(name), listOf(other)))
        assertNull(PcConsumerPins.authorize(listOf(name), listOf(pin("$name.debug"))))
        assertNull(PcConsumerPins.authorize(listOf(name), listOf("")))
        assertNull(PcConsumerPins.authorize(listOf(name), emptyList()))
        assertNull(PcConsumerPins.authorize(listOf(name), listOf(good, other)))
        assertNull(PcConsumerPins.authorize(emptyList(), listOf(good)))
        assertNull(PcConsumerPins.authorize(listOf(name, "com.example"), listOf(good)))
        assertNull(PcConsumerPins.authorize(listOf("com.example"), listOf(good)))
        // The debug build of DroidCommand under its own package name is not pinned (spec §8, open item).
        assertNull(PcConsumerPins.authorize(listOf("ai.droidcommand.app.debug"), listOf(other)))
    }

    /** Source check: the pins are exactly the ones in the spec table. */
    @Test
    fun pinsMatchTheSpecTable() {
        val relative = "docs/specs/VICTORPC_PAIRING.md"
        val spec = listOf(File(relative), File("../$relative")).first { it.isFile }.readText()
        val row = Regex("\\| `([a-z.]+)` \\| [a-z ]+ \\| `((?:[0-9A-F]{2}:){31}[0-9A-F]{2})` \\|")
        val table = row.findAll(spec.substringAfter("## 8.").substringBefore("## 9."))
            .associate { it.groupValues[1] to it.groupValues[2] }
        assertEquals(table, PcConsumerPins.CONSUMERS.associate { it.packageName to it.signer })
    }
}
