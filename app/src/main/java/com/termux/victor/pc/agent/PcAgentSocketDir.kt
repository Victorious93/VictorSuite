package com.termux.victor.pc.agent

import com.termux.victor.pc.ssh.PcTerminalCommand

/**
 * Decides how to prepare the directory and socket path of `VictorSshAgent` before it binds
 * (docs/REMOTE_PC_PLAN.md section 4: a Unix socket in `$PREFIX/var/run/victorpc/`). Pure JVM; nothing calls it
 * yet and it reads and writes no file: the caller reads a [PathState] for each path and carries out the [Plan].
 *
 * The agent signs for the My PC key, so only this app may reach the socket. The directory must be a real
 * directory (never a symlink) owned by the app, closed to everyone else (mode 0700), and the only thing the agent
 * deletes is a stale socket at its own path. Anything else found there (a file, a directory, a link, a socket of
 * another user) is left alone and the agent does not start.
 */
object PcAgentSocketDir {
    /** `sun_path` of a Unix socket holds at most 108 bytes including the final NUL. */
    const val MAX_SOCKET_PATH_BYTES = 107
    const val DIR_MODE = 448 // 0700

    /** What the caller saw at a path. [mode] holds the permission bits only (for example 0o700 = 448). */
    data class PathState(
        val exists: Boolean,
        val isSymlink: Boolean = false,
        val isDirectory: Boolean = false,
        val isSocket: Boolean = false,
        val ownerUid: Int = -1,
        val mode: Int = 0,
    ) {
        companion object {
            val MISSING = PathState(exists = false)
        }
    }

    sealed class Step {
        /** Create the directory with mode [DIR_MODE] (the parent already exists). */
        object CreateDir : Step()
        /** Set the directory's mode to [DIR_MODE]. */
        object TightenDir : Step()
        /** Delete the leftover socket file of an earlier run, so the new one can bind. */
        object RemoveStaleSocket : Step()
    }

    sealed class Plan {
        /** Do these steps in order (possibly none), then bind and set the socket's mode to 0600. */
        data class Run(val steps: List<Step>) : Plan()
        /** Do not start the agent, and change nothing. [reason] is plain English with no path in it. */
        data class Refuse(val reason: String) : Plan()
    }

    /** `<prefix>/var/run/victorpc/agent.sock`, or null when [prefix] is not a safe absolute directory or the path is too long. */
    fun socketPath(prefix: String): String? {
        if (!safeDir(prefix)) return null
        val path = "$prefix/${PcTerminalCommand.AGENT_SOCKET_SUFFIX}"
        return path.takeIf { it.toByteArray(Charsets.UTF_8).size <= MAX_SOCKET_PATH_BYTES }
    }

    /** The directory that holds [socketPath], or null when there is none. */
    fun socketDir(prefix: String): String? = socketPath(prefix)?.substringBeforeLast('/')

    /**
     * [parent] is `<prefix>/var/run`, [dir] the victorpc directory and [socket] the socket path inside it.
     * [appUid] is this app's uid.
     */
    fun plan(appUid: Int, parent: PathState, dir: PathState, socket: PathState): Plan {
        if (appUid < 0) return Plan.Refuse("The app's user id is not known.")
        if (!parent.exists || parent.isSymlink || !parent.isDirectory) {
            return Plan.Refuse("The agent's parent folder is missing or is not a plain folder.")
        }
        if (parent.ownerUid != appUid) return Plan.Refuse("The agent's parent folder belongs to another user.")

        val steps = ArrayList<Step>(2)
        if (!dir.exists) {
            // A new directory has no socket in it, whatever the caller saw for the socket path.
            steps += Step.CreateDir
            return Plan.Run(steps)
        }
        if (dir.isSymlink || !dir.isDirectory) return Plan.Refuse("The agent's folder is not a plain folder.")
        if (dir.ownerUid != appUid) return Plan.Refuse("The agent's folder belongs to another user.")
        if (dir.mode and 0x1FF != DIR_MODE) steps += Step.TightenDir

        if (socket.exists) {
            if (socket.isSymlink || !socket.isSocket) return Plan.Refuse("Something that is not a socket is at the agent's socket path.")
            if (socket.ownerUid != appUid) return Plan.Refuse("The agent's socket path holds a socket of another user.")
            steps += Step.RemoveStaleSocket
        }
        return Plan.Run(steps)
    }

    private fun safeDir(p: String) =
        Regex("/[A-Za-z0-9._/+-]{1,200}").matches(p) && !p.endsWith("/") && p.split('/').none { it == ".." || it == "." }
}
