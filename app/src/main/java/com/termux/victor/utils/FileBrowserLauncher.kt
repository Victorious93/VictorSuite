package com.termux.victor.utils

import java.io.File

/**
 * Victorious Framework: the one place that writes File Browser's start line into bash.bashrc.
 *
 * The inherited start line ran `filebrowser -a 0.0.0.0 -p 19951` from every new shell, which
 * listened on every network interface (anyone on the same Wi-Fi could reach the files) and took
 * the loopback `zt` socket's port (VsSocketService, 19951). File Browser now listens on loopback
 * only, on its own port, with an explicit database path.
 *
 * Pure string logic plus one file helper, so it is JVM-testable.
 */
object FileBrowserLauncher {
    const val PORT = 19957
    const val HOST = "127.0.0.1"
    private const val BINARY = "./.filebrowser/filebrowser"
    /** Trailing comment on the notice line, so a later rewrite can find and replace it. */
    const val MARKER = "# victorsuite-filebrowser"

    /** The line every new shell runs. Starts only if the binary is installed; output is discarded. */
    fun startLine(root: String): String =
        " cd ~ > /dev/null && [ -x $BINARY ] && $BINARY -a $HOST -p $PORT -d ~/filebrowser.db " +
            "-r $root > /dev/null 2>&1 &"

    /** Lines this launcher (or the inherited code) wrote: the start line and its notice. */
    private fun isOurs(line: String): Boolean {
        if (line.contains(BINARY) || line.trimEnd().endsWith(MARKER)) return true
        val t = line.trim()
        return t.startsWith("echo '") && t.contains("filebrowser", ignoreCase = true) &&
            (t.contains("19951") || t.contains("$PORT"))
    }

    /**
     * Returns [bashrc] with any File Browser lines removed and the loopback start line and
     * [notice] appended. Other lines are kept exactly, in order.
     */
    fun rewrite(bashrc: String, root: String, notice: String): String {
        val kept = bashrc.split("\n").filterNot(::isOurs).joinToString("\n").trimEnd('\n')
        val safeNotice = notice.replace("'", "")
        return kept + "\n" + startLine(root) + "\n echo '" + safeNotice + "' " + MARKER
    }

    /** True if [bashrc] still has the inherited all-interfaces start line. */
    fun needsMigration(bashrc: String): Boolean =
        bashrc.split("\n").any { it.contains(BINARY) && it.contains("-a 0.0.0.0") }

    /**
     * Startup step: rewrites [bashrc] only if it still holds the all-interfaces line.
     * Idempotent; returns true if the file was changed. Errors are left to the caller.
     */
    fun migrate(bashrc: File, root: String, notice: String): Boolean {
        if (!bashrc.isFile) return false
        val text = bashrc.readText()
        if (!needsMigration(text)) return false
        bashrc.writeText(rewrite(text, root, notice))
        return true
    }
}
