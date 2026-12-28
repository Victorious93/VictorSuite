package com.termux.victor.pc.sftp

/**
 * The screen state of the My PC SFTP browser as plain data plus pure transitions
 * (docs/REMOTE_PC_PLAN.md section 4, plan PR 7, seventh slice). Pure JVM; nothing calls it yet, no SFTP
 * connection is made and no screen exists. The future `SftpBrowserActivity` holds one [State], asks these functions
 * for the next one, and does the listing and the writes itself.
 *
 * Fail closed:
 * - Only an entry that is in the current listing and is a directory can be opened; any other name leaves the
 *   state unchanged. `..` and typed paths are never accepted: moving up goes through [PcSftpPath.parent], jumping
 *   only to a breadcrumb of the current directory.
 * - A listing or error that answers a directory other than the one now shown (a slow reply after the owner moved
 *   on) is ignored, so an old reply cannot overwrite the current view.
 * - A listing error keeps only the exception class name, never the server's message.
 * - A write plan is held in [State.pending] only when [PcSftpOps] did not refuse it, and any move to another
 *   directory or a new listing clears it, so a delete confirmation cannot outlive the folder it was shown for.
 * - Selection is cleared whenever the listing changes.
 */
object PcSftpBrowserState {

    data class State(
        val dir: String,
        val entries: List<PcSftpListing.Entry> = emptyList(),
        val skipped: Int = 0,
        val truncated: Boolean = false,
        val loading: Boolean = true,
        /** Exception class name of the last failed listing for [dir], else null. */
        val error: String? = null,
        /** Name of the selected entry in [entries], else null. */
        val selected: String? = null,
        /** A write plan waiting for the owner (a delete waits for its confirmation text), else null. */
        val pending: PcSftpOps.Plan? = null,
        /** The reason the last write request was refused, else null. */
        val refusal: PcSftpOps.Refusal? = null
    )

    /** The first state for [dir], still loading; null if [dir] is not a valid absolute remote path. */
    fun start(dir: String): State? {
        val d = PcSftpPath.normalize(dir) ?: return null
        return State(dir = d)
    }

    /** Opens the directory entry called [name] in the shown listing; unchanged if there is no such directory. */
    fun open(state: State, name: String): State {
        val entry = state.entries.firstOrNull { it.name == name && it.isDir } ?: return state
        return moved(state, entry.path)
    }

    /** Goes to the parent directory; unchanged at `/`. */
    fun up(state: State): State {
        val parent = PcSftpPath.parent(state.dir) ?: return state
        return if (parent == state.dir) state else moved(state, parent)
    }

    /** Jumps to [path] only if it is one of the breadcrumbs of the current directory; unchanged otherwise. */
    fun jump(state: State, path: String): State {
        val crumbs = PcSftpPath.breadcrumbs(state.dir) ?: return state
        val target = crumbs.firstOrNull { it.second == path }?.second ?: return state
        return if (target == state.dir) state else moved(state, target)
    }

    /** Asks for the current directory to be listed again. */
    fun refresh(state: State): State = moved(state, state.dir)

    /** Shows the listing the PC returned for [forDir]; ignored if the owner has moved on since. */
    fun loaded(state: State, forDir: String, raw: List<PcSftpListing.Raw>): State {
        if (forDir != state.dir) return state
        val result = PcSftpListing.build(state.dir, raw)
            ?: return state.copy(loading = false, error = "InvalidDirectory", entries = emptyList(), selected = null, pending = null)
        return state.copy(
            entries = result.entries,
            skipped = result.skipped,
            truncated = result.truncated,
            loading = false,
            error = null,
            selected = null,
            pending = null,
            refusal = null
        )
    }

    /** Records that listing [forDir] failed with an exception of class [errorClass]; ignored if stale. */
    fun failed(state: State, forDir: String, errorClass: String): State {
        if (forDir != state.dir) return state
        return state.copy(
            entries = emptyList(),
            skipped = 0,
            truncated = false,
            loading = false,
            error = errorClass.take(MAX_ERROR_CLASS).ifEmpty { "Error" },
            selected = null,
            pending = null
        )
    }

    /** Selects the entry called [name], or clears the selection for null; unchanged if [name] is not listed. */
    fun select(state: State, name: String?): State {
        if (name == null) return state.copy(selected = null)
        if (state.entries.none { it.name == name }) return state
        return state.copy(selected = name)
    }

    /** The names now listed, for [PcSftpOps]. */
    fun existingNames(state: State): Set<String> = state.entries.mapTo(HashSet()) { it.name }

    /** Plans deleting the selected entry; a refused plan is not held, its reason is recorded in [State.refusal]. */
    fun requestDeleteSelected(state: State): State {
        val name = state.selected ?: return state.copy(pending = null, refusal = PcSftpOps.Refusal.MISSING)
        val entry = state.entries.firstOrNull { it.name == name }
            ?: return state.copy(pending = null, selected = null, refusal = PcSftpOps.Refusal.MISSING)
        return hold(state, PcSftpOps.delete(state.dir, entry.name, entry.isDir, existingNames(state)))
    }

    /** Plans renaming the selected entry to [newName]. */
    fun requestRenameSelected(state: State, newName: String): State {
        val name = state.selected ?: return state.copy(pending = null, refusal = PcSftpOps.Refusal.MISSING)
        return hold(state, PcSftpOps.rename(state.dir, name, newName, existingNames(state)))
    }

    /** Plans a new folder called [name] in the current directory. */
    fun requestMkdir(state: State, name: String): State =
        hold(state, PcSftpOps.mkdir(state.dir, name, existingNames(state)))

    /** Plans uploading a local file called [localName] into the current directory. */
    fun requestUpload(state: State, localName: String): State =
        hold(state, PcSftpOps.upload(state.dir, localName, existingNames(state)))

    /** Drops the waiting plan and any refusal (the owner cancelled or the write finished). */
    fun clearPending(state: State): State = state.copy(pending = null, refusal = null)

    private const val MAX_ERROR_CLASS = 120

    private fun hold(state: State, plan: PcSftpOps.Plan): State = when (plan) {
        is PcSftpOps.Plan.Refused -> state.copy(pending = null, refusal = plan.reason)
        else -> state.copy(pending = plan, refusal = null)
    }

    private fun moved(state: State, dir: String): State = State(dir = dir)
}
