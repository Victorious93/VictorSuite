package com.termux.victor.pc.share

/**
 * The text edit `PcEnrollService` makes to the PC's `~/.ssh/authorized_keys`
 * (docs/specs/VICTORPC_PAIRING.md section 6): add `restrict <key> victorpc:<dev>:<app>` "replacing a
 * line with the same comment", and on `MSG_REVOKE` remove the caller's `victorpc:<dev>:<app>` line.
 * Pure JVM and unused: the service shell will read the file over SFTP, pass the text here, write the
 * result back and read it again to verify with [contains]. This reads and writes no file and opens no
 * SSH connection.
 *
 * Only lines whose last field is exactly the given `victorpc:` comment are replaced or removed, so
 * the owner's other keys, comments and blank lines are kept as they were, byte for byte. Every
 * refusal returns null and the file must then be left alone.
 */
object PcAuthorizedKeys {

    /** A file this large is not a normal `authorized_keys`; refuse to rewrite it. */
    const val MAX_BYTES = 256 * 1024

    private val COMMENT = Regex("victorpc:[A-Z2-7]{16}:[A-Za-z0-9_-]{1,32}")

    /** [text] is the new file content; [replaced] is how many old lines with this comment it dropped. */
    data class Edit(val text: String, val replaced: Int)

    fun isComment(text: String): Boolean = COMMENT.matches(text)

    /**
     * Adds [line] (as built by `PcEnrollRequest.authorizedKeysLine`, ending in [comment]) at the end,
     * after dropping every existing line that ends in the same comment. Null when [comment] is not a
     * `victorpc:<dev>:<app>` comment, [line] is not exactly `restrict <type> <blob> <comment>` on one
     * line, or [existing] is over [MAX_BYTES] or contains a NUL.
     */
    fun upsert(existing: String, comment: String, line: String): Edit? {
        if (!isComment(comment) || !isEnrollLine(line, comment) || !editable(existing)) return null
        val (kept, dropped) = split(existing, comment)
        return Edit(join(kept + line), dropped)
    }

    /** Drops every line that ends in [comment]; [Edit.replaced] 0 means there was nothing to remove. */
    fun remove(existing: String, comment: String): Edit? {
        if (!isComment(comment) || !editable(existing)) return null
        val (kept, dropped) = split(existing, comment)
        return Edit(if (dropped == 0) existing else join(kept), dropped)
    }

    /** True when exactly [line] is present as a whole line (the read-back check after a write). */
    fun contains(text: String, line: String): Boolean = text.split("\n").any { it.trimEnd('\r') == line }

    private fun isEnrollLine(line: String, comment: String): Boolean {
        if (line.any { it.code < 0x20 || it.code == 0x7f }) return false
        val parts = line.split(" ")
        return parts.size == 4 && parts[0] == "restrict" && parts[3] == comment &&
            PcEnrollRequest.isPublicKey(parts[1] + " " + parts[2])
    }

    private fun editable(text: String): Boolean =
        text.length <= MAX_BYTES && text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES && '\u0000' !in text

    /** Lines without the dropped ones, and how many were dropped. A trailing newline makes no empty line. */
    private fun split(existing: String, comment: String): Pair<List<String>, Int> {
        val lines = existing.split("\n").let { if (it.last().isEmpty()) it.dropLast(1) else it }
        var dropped = 0
        val kept = lines.filter { line ->
            val last = line.trimEnd('\r', ' ', '\t').split(' ', '\t').last()
            (last != comment).also { if (!it) dropped++ }
        }
        return kept to dropped
    }

    private fun join(lines: List<String>): String = if (lines.isEmpty()) "" else lines.joinToString("\n") + "\n"
}
