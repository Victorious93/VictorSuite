package com.termux.victor.pc.ssh

/**
 * Builds the OpenSSH command line the one-tap My PC terminal types into a Termux session
 * (docs/REMOTE_PC_PLAN.md section 4). Pure JVM; nothing calls it yet and nothing is run or written here.
 *
 * The line always carries the options the plan names: the agent socket of `VictorSshAgent` as the only identity
 * source, `IdentitiesOnly`, the pinned `victorpc_known_hosts` file and `StrictHostKeyChecking=yes`. It adds
 * `PreferredAuthentications=publickey` so a password is never offered. It never contains a password, never turns
 * host-key checking off and never points known_hosts at /dev/null. Paths are absolute, so no `~` or `$PREFIX`
 * has to be expanded by the shell.
 *
 * Fail closed: a user, host, port or path that could change what the line means returns null.
 */
object PcTerminalCommand {

    private val USER = Regex("[A-Za-z0-9._][A-Za-z0-9._-]{0,63}")
    private val HOST = Regex("[A-Za-z0-9._:][A-Za-z0-9._:-]{0,252}")
    private val ABS_DIR = Regex("/[A-Za-z0-9._/+-]{1,200}")
    private val SHELL_SAFE = Regex("[A-Za-z0-9_@%+=:,./-]+")

    const val AGENT_SOCKET_SUFFIX = "var/run/victorpc/agent.sock"
    const val KNOWN_HOSTS_SUFFIX = ".ssh/victorpc_known_hosts"

    /**
     * The argument list, starting with `ssh`, or null when an input is not safe. [prefix] is Termux's `$PREFIX`
     * and [home] its `$HOME`, both absolute without a trailing slash or `..` segment.
     */
    fun argv(user: String, host: String, port: Int, prefix: String, home: String): List<String>? {
        if (!USER.matches(user) || !HOST.matches(host) || port !in 1..65535) return null
        if (!dirOk(prefix) || !dirOk(home)) return null
        return listOf(
            "ssh",
            "-o", "IdentityAgent=$prefix/$AGENT_SOCKET_SUFFIX",
            "-o", "IdentitiesOnly=yes",
            "-o", "UserKnownHostsFile=$home/$KNOWN_HOSTS_SUFFIX",
            "-o", "StrictHostKeyChecking=yes",
            "-o", "PreferredAuthentications=publickey",
            "-p", port.toString(),
            "$user@$host",
        )
    }

    /** [argv] as one POSIX shell line: an argument with anything but plain characters is single-quoted. */
    fun shellLine(user: String, host: String, port: Int, prefix: String, home: String): String? =
        argv(user, host, port, prefix, home)?.joinToString(" ") { quote(it) }

    private fun dirOk(p: String) = ABS_DIR.matches(p) && !p.endsWith("/") && p.split('/').none { it == ".." || it == "." }

    private fun quote(a: String) = if (SHELL_SAFE.matches(a)) a else "'" + a.replace("'", "'\\''") + "'"
}
