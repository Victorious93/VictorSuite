package com.termux.victor.pc.ssh

import com.termux.victor.pc.crypto.SshWire

/**
 * Pure check of an SSH server's host key against the keys pinned at pairing (docs/specs/VICTORPC_PAIRING.md
 * section 1: identity is the host-key fingerprint, never the address). A pin is `<keytype>:SHA256:<base64>`.
 * Any answer other than [Result.Pinned] means stop: there is no override (docs/REMOTE_PC_PLAN.md section 4).
 *
 * The pins are fingerprints, not full public keys, so this is meant for a host-key callback (JSch or
 * the OpenSSH wrapper), not for writing a known_hosts file.
 */
object PcHostKeyPin {

    sealed class Result {
        /** The offered key is one of the pinned keys. */
        object Pinned : Result()

        /** A key of this type is pinned and the server offered a different one: hard stop, only "Re-pair". */
        object Changed : Result()

        /** Nothing of this key type is pinned, so the server cannot be tied to the pairing. Also a stop. */
        object UnpinnedType : Result()

        /** The offered key could not be parsed. */
        object Malformed : Result()
    }

    /** [publicKey] is `<keytype> <base64 blob>` (a comment, if any, must be removed by the caller). */
    fun check(pinned: List<String>, publicKey: String): Result {
        val offered = SshWire.hostKeyForm(publicKey) ?: return Result.Malformed
        if (pinned.isEmpty() || !pinned.all { SshWire.isHostKeyForm(it) }) return Result.Malformed
        if (offered in pinned) return Result.Pinned
        val type = offered.substringBefore(':')
        return if (pinned.any { it.substringBefore(':') == type }) Result.Changed else Result.UnpinnedType
    }

    /**
     * The host-key algorithm names to offer the server, so it presents a key we hold a pin for. An
     * `ssh-rsa` pin also covers the SHA-2 signature names, which carry the same key.
     */
    fun algorithms(pinned: List<String>): List<String> =
        pinned.map { it.substringBefore(':') }.distinct().flatMap {
            if (it == "ssh-rsa") listOf("rsa-sha2-512", "rsa-sha2-256", "ssh-rsa") else listOf(it)
        }
}
