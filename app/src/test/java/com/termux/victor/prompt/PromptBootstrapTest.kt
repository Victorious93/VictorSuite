package com.termux.victor.prompt

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PromptBootstrapTest {

    @get:Rule val tmp = TemporaryFolder()

    private val script = File("src/main/assets/prompt/vs-prompt.bash").readText()

    private fun prefix(): File {
        val p = tmp.newFolder()
        File(p, "etc").mkdirs()
        return p
    }

    @Test fun scriptHasRootAndUserLabels() {
        assertTrue(script.contains("V-Suite@root"))
        assertTrue(script.contains("V-Suite@user"))
        assertFalse(script.contains("VictorSuite@"))
    }

    @Test fun installWritesScriptAndAppendsBlockKeepingOtherLines() {
        val p = prefix()
        val bashrc = File(p, "etc/bash.bashrc")
        bashrc.writeText("PS1='x'\n# VictorSuite[Start]\n# vs-ask[start]\n# vs-ask[end]\n# VictorSuite[End]\n")
        assertTrue(PromptBootstrap.install(p, script))
        val text = bashrc.readText()
        assertTrue(text.startsWith("PS1='x'\n"))
        assertTrue(text.contains("# vs-ask[start]"))
        assertTrue(text.contains(PromptBootstrap.BLOCK_START))
        assertTrue(text.trimEnd().endsWith(PromptBootstrap.BLOCK_END))
        assertEquals(script, PromptBootstrap.scriptFile(p.absolutePath).readText())
    }

    @Test fun installIsIdempotent() {
        val p = prefix()
        File(p, "etc/bash.bashrc").writeText("echo hi\n")
        assertTrue(PromptBootstrap.install(p, script))
        val once = File(p, "etc/bash.bashrc").readText()
        assertTrue(PromptBootstrap.install(p, script))
        assertTrue(PromptBootstrap.install(p, script))
        val text = File(p, "etc/bash.bashrc").readText()
        assertEquals(once, text)
        assertEquals(1, Regex(Regex.escape(PromptBootstrap.BLOCK_START)).findAll(text).count())
    }

    @Test fun installRefreshesAnOutdatedBlock() {
        val p = prefix()
        File(p, "etc/bash.bashrc").writeText("echo hi\n# vs-prompt[start]\nold line\n# vs-prompt[end]\n")
        assertTrue(PromptBootstrap.install(p, script))
        val text = File(p, "etc/bash.bashrc").readText()
        assertFalse(text.contains("old line"))
        assertTrue(text.contains("echo hi"))
        assertEquals(1, Regex(Regex.escape(PromptBootstrap.BLOCK_END)).findAll(text).count())
    }

    @Test fun installSkipsWhenPrefixIsNotBootstrapped() {
        val p = tmp.newFolder()
        assertTrue(PromptBootstrap.install(p, script))
        assertFalse(PromptBootstrap.bashrcFile(p.absolutePath).exists())
    }

    @Test fun assetBashrcAndActivityInstallThePrompt() {
        assertTrue(File("src/main/assets/bash.bashrc").readText().contains(PromptBootstrap.BLOCK_START))
        assertTrue(File("src/main/java/com/termux/app/TermuxActivity.java").readText().contains("PromptInstaller.install"))
    }
}
