package com.termux.victor.pc.sftp

/**
 * Remote path and file-name rules for the My PC SFTP browser (docs/REMOTE_PC_PLAN.md section 4, plan PR 7).
 * Pure JVM; nothing calls it yet, and no SFTP connection is made here.
 *
 * Remote paths are absolute POSIX paths. [normalize] resolves `.` and `..` segments and repeated slashes and never
 * lets `..` climb above `/`. Names typed for rename, new folder or upload, and names the PC reports in a listing,
 * go through [safeName]: one path segment, no control characters, no `/`, never `.` or `..`. [localDownloadName]
 * turns a remote name into a name that is safe to create in a local download folder.
 *
 * Fail closed: anything that is not clearly a plain path or name returns null.
 */
object PcSftpPath {

    const val MAX_PATH = 4096
    const val MAX_NAME = 255

    /** The absolute, normalised form of [path], or null if it is empty, relative, too long or has a NUL/control char. */
    fun normalize(path: String): String? {
        if (path.isEmpty() || path.length > MAX_PATH || !path.startsWith("/")) return null
        if (path.any { it.isISOControl() }) return null
        val out = ArrayList<String>()
        for (seg in path.split('/')) {
            when (seg) {
                "", "." -> Unit
                ".." -> if (out.isNotEmpty()) out.removeAt(out.size - 1)
                else -> out.add(seg)
            }
        }
        return "/" + out.joinToString("/")
    }

    /** [name] if it is a single safe path segment, else null. */
    fun safeName(name: String): String? {
        if (name.isEmpty() || name.length > MAX_NAME) return null
        if (name == "." || name == "..") return null
        if (name.any { it == '/' || it == '\\' || it.isISOControl() }) return null
        return name
    }

    /** [dir] plus one child [name], normalised; null if either part is unsafe. */
    fun child(dir: String, name: String): String? {
        val d = normalize(dir) ?: return null
        val n = safeName(name) ?: return null
        return normalize(if (d == "/") "/$n" else "$d/$n")
    }

    /** The parent of [path]; `/` is its own parent. Null if [path] is not valid. */
    fun parent(path: String): String? {
        val p = normalize(path) ?: return null
        if (p == "/") return "/"
        val i = p.lastIndexOf('/')
        return if (i <= 0) "/" else p.substring(0, i)
    }

    /** Breadcrumb entries from `/` down to [path] as (label, absolute path); null if [path] is not valid. */
    fun breadcrumbs(path: String): List<Pair<String, String>>? {
        val p = normalize(path) ?: return null
        val out = ArrayList<Pair<String, String>>()
        out.add("/" to "/")
        if (p == "/") return out
        var acc = ""
        for (seg in p.substring(1).split('/')) {
            acc = "$acc/$seg"
            out.add(seg to acc)
        }
        return out
    }

    /**
     * A name safe to create in a local download folder: the last segment of [remoteName] with control characters
     * and path separators replaced by `_`, a leading dot removed so the file is not hidden, and a fixed fallback for
     * an empty or dot-only result. Never returns `.`, `..` or an empty string.
     */
    fun localDownloadName(remoteName: String): String {
        val last = remoteName.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = buildString {
            for (c in last) append(if (c.isISOControl() || c == '/' || c == '\\') '_' else c)
        }.trimStart('.').trim()
        val capped = if (cleaned.length > MAX_NAME) cleaned.substring(0, MAX_NAME) else cleaned
        return if (capped.isEmpty()) "download" else capped
    }
}
