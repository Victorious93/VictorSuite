package com.termux.victor.pc.ssh

import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.Identity
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.termux.victor.pc.crypto.SshWire

/**
 * Builds an unconnected JSch [Session] for a paired PC with the pinned-key settings the plan requires
 * (docs/REMOTE_PC_PLAN.md section 4): the server may only present a host-key type we hold a pin for,
 * [PcHostKeyRepository] is the only authority on host keys, `StrictHostKeyChecking` is `yes`, and the
 * only way to log in is the Keystore-backed public key. No password is ever set and no other
 * authentication method is offered.
 *
 * Fail closed: pins that are empty or not in the `type:SHA256:...` form, or an empty user or host,
 * throw [IllegalArgumentException] instead of producing a session that would trust more than intended.
 *
 * Pure JVM and does not open a socket (the caller calls `connect`, with the connect timeout and the
 * route from [PcConnectPlan]); nothing calls it yet. Not run against a real SSH server.
 */
object PcSshSessionConfig {

    /** The one authentication method offered. */
    const val AUTH_METHODS = "publickey"

    class Built(val session: Session, val hostKeys: PcHostKeyRepository)

    fun build(
        jsch: JSch,
        user: String,
        host: String,
        port: Int,
        pinnedHostKeys: List<String>,
        identity: Identity,
    ): Built {
        require(user.isNotBlank() && user.none { it.isWhitespace() || it.isISOControl() }) { "bad user" }
        require(host.isNotBlank() && host.none { it.isWhitespace() || it.isISOControl() }) { "bad host" }
        require(port in 1..65535) { "bad port" }
        require(pinnedHostKeys.isNotEmpty() && pinnedHostKeys.all { SshWire.isHostKeyForm(it) }) {
            "pinned host keys missing or malformed"
        }
        val algorithms = PcHostKeyPin.algorithms(pinnedHostKeys)
        require(algorithms.isNotEmpty()) { "no host key algorithm to offer" }

        val repository = PcHostKeyRepository(pinnedHostKeys)
        jsch.setHostKeyRepository(repository)
        jsch.addIdentity(identity, null)

        val session = jsch.getSession(user, host, port)
        session.setHostKeyRepository(repository)
        session.setConfig("StrictHostKeyChecking", "yes")
        session.setConfig("server_host_key", algorithms.joinToString(","))
        session.setConfig("PubkeyAcceptedAlgorithms", identity.algName)
        session.setConfig("PreferredAuthentications", AUTH_METHODS)
        return Built(session, repository)
    }

    /** True when [repository] is the pinned one, for a caller that wants to assert the wiring. */
    fun usesPins(session: Session): Boolean = session.hostKeyRepository is PcHostKeyRepository
}
