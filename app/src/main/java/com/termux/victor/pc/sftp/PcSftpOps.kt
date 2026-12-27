package com.termux.victor.pc.sftp

/**
 * Plans the write operations of the My PC SFTP browser: rename, new folder, delete and upload
 * (docs/REMOTE_PC_PLAN.md section 4, plan PR 7, fourth slice). Pure JVM; nothing calls it yet and no SFTP
 * connection is made here. The caller (the future browser) only runs a plan this object returned.
 *
 * Fail closed: a typed name must pass [PcSftpPath.safeName]; the directory must be a valid absolute path; a target
 * that already exists in the listing is refused rather than overwritten (SFTP rename can replace or fail depending
 * on the server). A delete never covers `/`, and a directory delete is a non-recursive rmdir, so a non-empty
 * directory is refused by the server instead of being emptied by the phone. Every delete needs the
 * confirmation text returned in [Delete.confirmText] to be shown to the owner first.
 *
 * [existing] is the set of names currently listed in the directory (exact, case-sensitive: the PC is POSIX).
 */
object PcSftpOps {

    enum class Refusal { BAD_DIRECTORY, BAD_NAME, UNCHANGED, EXISTS, MISSING, ROOT }

    sealed class Plan {
        data class Rename(val from: String, val to: String) : Plan()
        data class Mkdir(val path: String) : Plan()
        data class Delete(val path: String, val isDir: Boolean, val confirmText: String) : Plan()
        data class Upload(val remotePath: String, val remoteName: String) : Plan()
        data class Refused(val reason: Refusal) : Plan()
    }

    fun rename(dir: String, oldName: String, newName: String, existing: Set<String>): Plan {
        val base = PcSftpPath.normalize(dir) ?: return Plan.Refused(Refusal.BAD_DIRECTORY)
        val from = PcSftpPath.child(base, oldName) ?: return Plan.Refused(Refusal.BAD_NAME)
        val target = PcSftpPath.safeName(newName) ?: return Plan.Refused(Refusal.BAD_NAME)
        if (oldName !in existing) return Plan.Refused(Refusal.MISSING)
        if (target == oldName) return Plan.Refused(Refusal.UNCHANGED)
        if (target in existing) return Plan.Refused(Refusal.EXISTS)
        val to = PcSftpPath.child(base, target) ?: return Plan.Refused(Refusal.BAD_NAME)
        return Plan.Rename(from, to)
    }

    fun mkdir(dir: String, name: String, existing: Set<String>): Plan {
        val base = PcSftpPath.normalize(dir) ?: return Plan.Refused(Refusal.BAD_DIRECTORY)
        val safe = PcSftpPath.safeName(name) ?: return Plan.Refused(Refusal.BAD_NAME)
        if (safe in existing) return Plan.Refused(Refusal.EXISTS)
        val path = PcSftpPath.child(base, safe) ?: return Plan.Refused(Refusal.BAD_NAME)
        return Plan.Mkdir(path)
    }

    fun delete(dir: String, name: String, isDir: Boolean, existing: Set<String>): Plan {
        val base = PcSftpPath.normalize(dir) ?: return Plan.Refused(Refusal.BAD_DIRECTORY)
        val path = PcSftpPath.child(base, name) ?: return Plan.Refused(Refusal.BAD_NAME)
        if (path == "/") return Plan.Refused(Refusal.ROOT)
        if (name !in existing) return Plan.Refused(Refusal.MISSING)
        val what = if (isDir) "the folder" else "the file"
        val tail = if (isDir) " Only an empty folder can be deleted." else ""
        return Plan.Delete(path, isDir, "Delete $what \"$name\" from the PC? This cannot be undone.$tail")
    }

    /**
     * The remote name for uploading a local file called [localName]: the cleaned name if free, else
     * ` (2)`, ` (3)` ... before the extension. Never overwrites; refused as [Refusal.EXISTS] when none is free.
     */
    fun upload(dir: String, localName: String, existing: Set<String>): Plan {
        val base = PcSftpPath.normalize(dir) ?: return Plan.Refused(Refusal.BAD_DIRECTORY)
        val name = PcSftpTransfer.uniqueLocalName(localName) { it in existing }
            ?: return Plan.Refused(Refusal.EXISTS)
        val safe = PcSftpPath.safeName(name) ?: return Plan.Refused(Refusal.BAD_NAME)
        val path = PcSftpPath.child(base, safe) ?: return Plan.Refused(Refusal.BAD_NAME)
        return Plan.Upload(path, safe)
    }
}
