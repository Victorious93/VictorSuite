package com.termux.victor.pc.ssh

import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Proxy
import com.jcraft.jsch.ProxyHTTP
import com.jcraft.jsch.Session

/**
 * Connects the session from [PcSshSessionConfig] over one [PcConnectPlan] route and reads the server's
 * full host key once, for [PcKnownHosts] (docs/REMOTE_PC_PLAN.md section 4: the pins are fingerprints,
 * so the OpenSSH terminal path needs the full key from a pinned JSch login).
 *
 * The key is returned only when [PcHostKeyPin] says it is pinned. [PcHostKeyRepository] already stops
 * JSch from finishing the handshake on any other key; the second check here guards the read itself.
 * The session is always disconnected before returning. No channel is opened and no command is run.
 *
 * Pure JVM apart from the socket JSch opens in [Session.connect]; nothing calls it yet. Not run against a
 * real SSH server (the tests inject the connect step and the key read).
 */
object PcHostKeyFetch {

    const val DEFAULT_TIMEOUT_MS = 8000

    /** Built-in userspace `tailscaled` HTTP proxy (docs/REMOTE_PC_PLAN.md section 5; not a fleet contract). */
    const val USERSPACE_PROXY_HOST = "127.0.0.1"
    const val USERSPACE_PROXY_PORT = 1055

    sealed class Result {
        /** `<keytype> <base64>`, pinned; feed it to [PcKnownHosts.line]. */
        class Key(val publicKey: String) : Result()

        /** The server answered with a key that is not pinned (or none): hard stop, only "Re-pair". */
        class Stopped(val reason: PcHostKeyPin.Result) : Result()

        /** No usable answer (refused, timed out, proxy down, authentication failed). Try the next attempt. */
        class Unreachable(val cause: String) : Result()
    }

    /** `null` means connect directly. */
    fun proxyFor(route: PcConnectPlan.Route): Proxy? = when (route) {
        PcConnectPlan.Route.DIRECT -> null
        PcConnectPlan.Route.USERSPACE_HTTP_PROXY -> ProxyHTTP(USERSPACE_PROXY_HOST, USERSPACE_PROXY_PORT)
    }

    fun read(
        built: PcSshSessionConfig.Built,
        route: PcConnectPlan.Route,
        pinned: List<String>,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        connect: (Session, Int) -> Unit = { s, t -> s.connect(t) },
        hostKey: (Session) -> String? = { s -> s.hostKey?.let { it.type + " " + it.key } },
    ): Result {
        require(timeoutMs in 1..120_000) { "bad timeout" }
        val session = built.session
        return try {
            session.setProxy(proxyFor(route))
            session.setTimeout(timeoutMs)
            connect(session, timeoutMs)
            val key = hostKey(session) ?: return Result.Stopped(PcHostKeyPin.Result.Malformed)
            when (val check = PcHostKeyPin.check(pinned, key)) {
                PcHostKeyPin.Result.Pinned -> Result.Key(key)
                else -> Result.Stopped(check)
            }
        } catch (e: JSchException) {
            val stop = built.hostKeys.lastResult
            if (stop != null && stop != PcHostKeyPin.Result.Pinned) Result.Stopped(stop)
            else Result.Unreachable(e.javaClass.simpleName)
        } catch (e: java.io.IOException) {
            Result.Unreachable(e.javaClass.simpleName)
        } finally {
            session.disconnect()
        }
    }
}
