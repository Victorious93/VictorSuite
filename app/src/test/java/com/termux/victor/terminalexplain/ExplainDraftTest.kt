package com.termux.victor.terminalexplain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplainDraftTest {

    @Test fun parsesAllSections() {
        val d = ExplainDraft.parse(
            "EXPLANATION: The package index is stale.\nSecond line.\nCOMMAND: pkg update\nEFFECTS: Refreshes lists.\nRISKS: none"
        )!!
        assertEquals("The package index is stale.\nSecond line.", d.explanation)
        assertEquals("pkg update", d.command)
        assertEquals("Refreshes lists.", d.effects)
        assertEquals("none", d.risks)
        assertFalse(d.needsRoot)
    }

    @Test fun noSectionsIsNull() = assertNull(ExplainDraft.parse("just some chatter"))

    @Test fun commandIsSingleLineWithoutControlChars() {
        val d = ExplainDraft.parse("COMMAND: ls -l\u001b[2J\nrm -rf ~\nEXPLANATION: x")!!
        assertEquals("ls -l[2J", d.command)
        assertFalse(d.command.contains('\n'))
        assertFalse(d.command.any { it.code < 32 })
    }

    @Test fun fencedCommand() {
        val d = ExplainDraft.parse("COMMAND:\n```sh\ngit status\n```\nRISKS: none")!!
        assertEquals("git status", d.command)
    }

    @Test fun carriageReturnCannotSplitCommand() {
        val d = ExplainDraft.parse("COMMAND: echo a\rrm -rf ~")!!
        assertEquals("echo a", d.command)
    }

    @Test fun rootLabelOnly() {
        assertTrue(ExplainDraft.parse("COMMAND: sudo apt update")!!.needsRoot)
        assertTrue(ExplainDraft.parse("COMMAND: cd /x && su -c id")!!.needsRoot)
        assertFalse(ExplainDraft.parse("COMMAND: pseudo --help")!!.needsRoot)
    }

    @Test fun capsLength() {
        val d = ExplainDraft.parse("COMMAND: " + "a".repeat(5000) + "\nEXPLANATION: " + "b".repeat(5000))!!
        assertEquals(ExplainDraft.MAX_COMMAND, d.command.length)
        assertEquals(ExplainDraft.MAX_FIELD, d.explanation.length)
    }
}
