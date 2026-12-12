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

    /** Folder (under the Termux home) for the one-time login check and its result. */
    const val CHECK_DIR = ".victorsuite_history"
    const val CHECK_SCRIPT = "filebrowser-login.sh"
    const val CHECK_DONE = "filebrowser-login-checked"
    const val CHECK_RESULT = "filebrowser-login.txt"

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
     * The line that runs the one-time login check in the background. It runs only while the
     * check script exists and has not finished; afterwards it does nothing.
     */
    fun loginCheckLine(root: String): String =
        " [ -f ~/$CHECK_DIR/$CHECK_SCRIPT ] && [ ! -f ~/$CHECK_DIR/$CHECK_DONE ] && " +
            "sh ~/$CHECK_DIR/$CHECK_SCRIPT $root > /dev/null 2>&1 & $MARKER"

    /** Tells the owner where the new password is, for as long as the result file exists. */
    const val RESULT_LINE =
        " [ -f ~/$CHECK_DIR/$CHECK_RESULT ] && echo 'File Browser has a new login: " +
            "cat ~/$CHECK_DIR/$CHECK_RESULT' $MARKER"

    /**
     * Returns [bashrc] with any File Browser lines removed and the loopback start line, the
     * login check, its result line and [notice] appended. Other lines are kept exactly, in order.
     */
    fun rewrite(bashrc: String, root: String, notice: String): String {
        val kept = bashrc.split("\n").filterNot(::isOurs).joinToString("\n").trimEnd('\n')
        val safeNotice = notice.replace("'", "")
        return kept + "\n" + startLine(root) + "\n" + loginCheckLine(root) + "\n" + RESULT_LINE +
            "\n echo '" + safeNotice + "' " + MARKER
    }

    /**
     * True if [bashrc] still has the inherited all-interfaces start line, or a start line
     * without the one-time login check.
     */
    fun needsMigration(bashrc: String): Boolean {
        val lines = bashrc.split("\n")
        if (lines.any { it.contains(BINARY) && it.contains("-a 0.0.0.0") }) return true
        return lines.any { it.contains(BINARY) } && lines.none { it.contains(CHECK_SCRIPT) }
    }

    /**
     * One-time check run from a terminal session. It stops any File Browser still listening on
     * every interface (started before the bashrc rewrite). Then, if the running File Browser still
     * accepts admin/admin, it sets a random password with File Browser's own CLI, restarts it on
     * loopback, and saves the login for the owner (file mode 600). A password that was already
     * changed is left alone. It retries on the next session if File Browser is not up yet.
     */
    fun loginCheckScript(): String = """#!/data/data/com.termux/files/usr/bin/sh
# Victorious Framework · VictorSuite: one-time File Browser login check.
# Written by VictorSuite. If File Browser still accepts admin/admin, set a random password.
# A password someone already changed is left alone.
ROOT="${'$'}1"
DIR="${'$'}HOME/$CHECK_DIR"
DONE="${'$'}DIR/$CHECK_DONE"
OUT="${'$'}DIR/$CHECK_RESULT"
FB="${'$'}HOME/.filebrowser/filebrowser"
DB="${'$'}HOME/filebrowser.db"
URL="http://$HOST:$PORT/api/login"
# A File Browser started before the fix may still listen on every interface; stop it.
command -v pkill > /dev/null 2>&1 && pkill -f '\.filebrowser/filebrowser -a 0\.0\.0\.0'
[ -f "${'$'}DONE" ] && exit 0
[ -n "${'$'}ROOT" ] && [ -x "${'$'}FB" ] && [ -f "${'$'}DB" ] || exit 0
command -v curl > /dev/null 2>&1 || exit 0
command -v pkill > /dev/null 2>&1 || exit 0
code=000
for i in 1 2 3 4 5 6 7 8 9 10; do
  code=${'$'}(curl -s -o /dev/null -w '%{http_code}' --max-time 3 -H 'Content-Type: application/json' \
    -d '{"username":"admin","password":"admin","recaptcha":""}' "${'$'}URL") || code=000
  [ "${'$'}code" != 000 ] && break
  sleep 1
done
# Not running yet: try again in the next terminal session.
[ "${'$'}code" = 000 ] && exit 0
if [ "${'$'}code" = 200 ]; then
  PASS=${'$'}(head -c 24 /dev/urandom | base64 | tr -d '/+=\n' | cut -c1-16)
  pkill -f '\.filebrowser/filebrowser -a $HOST'
  sleep 2
  "${'$'}FB" -d "${'$'}DB" users update admin --password "${'$'}PASS" > /dev/null 2>&1 || exit 1
  ( cd "${'$'}HOME" && "${'$'}FB" -a $HOST -p $PORT -d "${'$'}DB" -r "${'$'}ROOT" > /dev/null 2>&1 & )
  umask 077
  printf 'File Browser login: admin / %s\nOpen http://$HOST:$PORT on this phone. Delete this file after you save the password.\n' "${'$'}PASS" > "${'$'}OUT"
fi
mkdir -p "${'$'}DIR"
touch "${'$'}DONE"
"""

    /** Writes the check script into [home]/[CHECK_DIR]. Idempotent; returns the script file. */
    fun writeLoginCheck(home: File): File {
        val dir = File(home, CHECK_DIR)
        if (!dir.isDirectory) dir.mkdirs()
        val script = File(dir, CHECK_SCRIPT)
        val text = loginCheckScript()
        if (!script.isFile || script.readText() != text) script.writeText(text)
        return script
    }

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
