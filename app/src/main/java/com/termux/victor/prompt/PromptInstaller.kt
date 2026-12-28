package com.termux.victor.prompt

import android.content.Context
import com.termux.shared.termux.TermuxConstants
import java.io.File

/**
 * Copies the default prompt script into the Termux prefix and hooks it into etc/bash.bashrc.
 * Safe to call on every app start.
 */
object PromptInstaller {
    private const val ASSET_PROMPT = "prompt/vs-prompt.bash"

    @JvmStatic
    fun install(context: Context) {
        val prefix = File(TermuxConstants.TERMUX_PREFIX_DIR_PATH)
        if (!prefix.isDirectory) return
        try {
            val script = context.assets.open(ASSET_PROMPT).bufferedReader().use { it.readText() }
            PromptBootstrap.install(prefix, script)
        } catch (_: Exception) {
            // Prefix may be mid-bootstrap; a later start will retry.
        }
    }
}
