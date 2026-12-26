package com.termux.victor.pc.sftp

/**
 * Turns the raw directory listing a PC reports into the rows the My PC SFTP browser shows
 * (docs/REMOTE_PC_PLAN.md section 4, plan PR 7). Pure JVM; nothing calls it yet and no SFTP connection is made here.
 *
 * The PC is not trusted: every reported name goes through [PcSftpPath.safeName], so an entry named `..`, one
 * containing `/` or a control character, or an over-long one is dropped and counted in [Result.skipped] instead of
 * being shown or later joined into a path. `.` and `..` entries (which SFTP servers normally include) are dropped
 * silently. Directories sort before files, then names compare case-insensitively with the exact name as tie-break,
 * so the order is stable. A listing is capped at [MAX_ENTRIES]; anything past the cap sets [Result.truncated].
 */
object PcSftpListing {

    const val MAX_ENTRIES = 5000

    data class Raw(val name: String, val isDir: Boolean, val size: Long, val isLink: Boolean = false)

    data class Entry(val name: String, val path: String, val isDir: Boolean, val size: Long, val isLink: Boolean)

    data class Result(val entries: List<Entry>, val skipped: Int, val truncated: Boolean)

    /** The shown rows for the directory [dir]; null if [dir] is not a valid absolute remote path. */
    fun build(dir: String, raw: List<Raw>): Result? {
        val base = PcSftpPath.normalize(dir) ?: return null
        var skipped = 0
        val seen = HashSet<String>()
        val rows = ArrayList<Entry>()
        for (r in raw) {
            if (r.name == "." || r.name == "..") continue
            val name = PcSftpPath.safeName(r.name)
            val path = name?.let { PcSftpPath.child(base, it) }
            if (name == null || path == null || !seen.add(name)) {
                skipped++
                continue
            }
            rows.add(Entry(name, path, r.isDir, r.size.coerceAtLeast(0L), r.isLink))
        }
        val sorted = rows.sortedWith(
            compareByDescending<Entry> { it.isDir }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.name }
        )
        val truncated = sorted.size > MAX_ENTRIES
        return Result(if (truncated) sorted.subList(0, MAX_ENTRIES).toList() else sorted, skipped, truncated)
    }
}
