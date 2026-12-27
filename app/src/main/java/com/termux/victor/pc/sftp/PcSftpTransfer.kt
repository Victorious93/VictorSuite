package com.termux.victor.pc.sftp

/**
 * Naming and display helpers for the My PC SFTP browser's download and listing rows
 * (docs/REMOTE_PC_PLAN.md section 4, plan PR 7, third slice). Pure JVM; nothing calls it yet and no SFTP
 * connection or file is touched here.
 *
 * [uniqueLocalName] never overwrites: when the cleaned download name is already taken it adds ` (2)`, ` (3)` ...
 * before the extension, and gives up (null) after [MAX_ATTEMPTS] so a caller cannot loop forever.
 * [formatSize] is a short binary-unit label (KiB, MiB ...) for listing rows.
 */
object PcSftpTransfer {

    const val MAX_ATTEMPTS = 1000

    /**
     * A local file name for [remoteName] that [taken] reports as free, or null if none is found within
     * [MAX_ATTEMPTS]. [taken] is asked about the exact candidate name; the result is always at most
     * [PcSftpPath.MAX_NAME] characters.
     */
    fun uniqueLocalName(remoteName: String, taken: (String) -> Boolean): String? {
        val base = PcSftpPath.localDownloadName(remoteName)
        if (!taken(base)) return base
        val dot = base.lastIndexOf('.')
        val hasExt = dot > 0 && dot < base.length - 1 && base.length - dot <= 16
        val stem = if (hasExt) base.substring(0, dot) else base
        val ext = if (hasExt) base.substring(dot) else ""
        for (n in 2..MAX_ATTEMPTS) {
            val suffix = " ($n)$ext"
            val room = PcSftpPath.MAX_NAME - suffix.length
            if (room < 1) return null
            val candidate = stem.take(room) + suffix
            if (!taken(candidate)) return candidate
        }
        return null
    }

    /** A short size label such as `0 B`, `1.5 KiB`, `3.0 MiB`; negative sizes show as `0 B`. */
    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KiB", "MiB", "GiB", "TiB", "PiB", "EiB")
        var value = bytes.toDouble() / 1024.0
        var i = 0
        while (value >= 1024.0 && i < units.size - 1) {
            value /= 1024.0
            i++
        }
        return String.format(java.util.Locale.ROOT, "%.1f %s", value, units[i])
    }
}
