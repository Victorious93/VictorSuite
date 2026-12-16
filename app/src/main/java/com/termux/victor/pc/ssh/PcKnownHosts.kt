package com.termux.victor.pc.ssh

import com.termux.victor.pc.ssh.PcHostKeyPin.Result

/**
 * Builds the one-entry `~/.ssh/victorpc_known_hosts` line for the OpenSSH terminal path
 * (docs/REMOTE_PC_PLAN.md section 4). The pins are fingerprints, so the full public key must come
 * from a pinned JSch login; this refuses to write a line unless [PcHostKeyPin] says the key is one of
 * the pinned keys. Pure JVM; nothing calls it yet and no file is written here.
 */
object PcKnownHosts {

    private val HOST = Regex("[A-Za-z0-9._:-]{1,253}")

    /**
     * Returns `<host> <keytype> <base64>\n` (`[host]:port` for a port other than 22), or null when the
     * key is not pinned, is malformed, or the host or port could not be written as a literal
     * known_hosts pattern (no wildcard, negation, hash, comma, space or comment characters).
     */
    fun line(host: String, port: Int, publicKey: String, pinned: List<String>): String? {
        if (port !in 1..65535 || !HOST.matches(host)) return null
        if (PcHostKeyPin.check(pinned, publicKey) != Result.Pinned) return null
        val pattern = if (port == 22) host else "[$host]:$port"
        return "$pattern $publicKey\n"
    }
}
