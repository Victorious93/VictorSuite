package com.termux.victor.prompt

import java.io.File

/**
 * Idempotent, Android-free install of the default colorful prompt.
 *
 * The prompt script lives in `$PREFIX/etc/victorsuite/prompt.bash`. A small marked block at the
 * end of `$PREFIX/etc/bash.bashrc` sources it. bash reads `~/.bashrc` after `etc/bash.bashrc`,
 * so a PS1 set by the user in `~/.bashrc` still wins. Other lines in bash.bashrc are kept.
 */
object PromptBootstrap {
    const val BLOCK_START = "# vs-prompt[start]"
    const val BLOCK_END = "# vs-prompt[end]"
    const val DEFAULT_PREFIX = "/data/data/com.termux/files/usr"

    fun bashrcFile(prefix: String = DEFAULT_PREFIX) = File(prefix, "etc/bash.bashrc")
    fun scriptFile(prefix: String = DEFAULT_PREFIX) = File(prefix, "etc/victorsuite/prompt.bash")

    fun sourceBlock(): String = listOf(
        BLOCK_START,
        "# Default colorful prompt (V-Suite@user / V-Suite@root). Turn off: touch ~/.victorsuite/no-default-prompt",
        "if [ -r \"\${PREFIX:-$DEFAULT_PREFIX}/etc/victorsuite/prompt.bash\" ]; then",
        "    . \"\${PREFIX:-$DEFAULT_PREFIX}/etc/victorsuite/prompt.bash\"",
        "fi",
        BLOCK_END,
    ).joinToString("\n")

    /** Returns the bashrc text with exactly one up-to-date prompt block at the end. */
    fun mergeBlock(existing: String): String {
        val lines = existing.replace("\r\n", "\n").split("\n").toMutableList()
        if (lines.isNotEmpty() && lines.last().isEmpty()) lines.removeAt(lines.size - 1)
        val start = lines.indexOfFirst { it.trim() == BLOCK_START }
        val end = lines.indexOfFirst { it.trim() == BLOCK_END }
        if (start >= 0 && end > start) {
            lines.subList(start, end + 1).clear()
        }
        // Drop any stray duplicate markers left by manual edits.
        lines.removeAll { it.trim() == BLOCK_START || it.trim() == BLOCK_END }
        lines.addAll(sourceBlock().lines())
        return lines.joinToString("\n") + "\n"
    }

    /**
     * Writes [script] and the source block. Returns false only when a write fails.
     * Does nothing (returns true) when the prefix etc directory does not exist yet.
     */
    fun install(prefix: File, script: String): Boolean {
        return try {
            val etc = File(prefix, "etc")
            if (!etc.isDirectory) return true
            val dest = scriptFile(prefix.absolutePath)
            dest.parentFile?.mkdirs()
            if (!dest.isFile || dest.readText() != script) dest.writeText(script)
            val bashrc = bashrcFile(prefix.absolutePath)
            val existing = if (bashrc.isFile) bashrc.readText() else ""
            val merged = mergeBlock(existing)
            if (merged != existing) bashrc.writeText(merged)
            true
        } catch (_: Exception) {
            false
        }
    }
}
