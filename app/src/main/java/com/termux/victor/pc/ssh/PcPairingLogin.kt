package com.termux.victor.pc.ssh

import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session

/**
 * The login that gates saving a profile (docs/REMOTE_PC_PLAN.md and the pairing spec section 3: no
 * profile is saved before a host-key-pinned SSH login with the new key). It connects the session from
 * [PcSshSessionConfig] over one [PcConnectPlan] route, lets JSch authenticate with the victorpc key,
 * checks once more that the key the server showed is pinned, and disconnects. No channel is opened and
 * no command is run.
 *
 * [Result.Verified] is the only outcome that lets the caller save a profile. A host key that is not
 * pinned is [Result.Stopped] (hard stop, "Re-pair"); the server refusing the key is [Result.AuthFailed]
 * (the PC did not install it, or the user is wrong), which is not a reason to try another route;
 * everything else is [Result.Unreachable] and the caller tries the next attempt.
 *
 * Pure JVM apart from the socket JSch opens in [Session.connect]; nothing calls it yet. Not run against a
 * real SSH server (the tests inject the connect step and the key read).
 */
object PcPairingLogin {

    sealed class Result {
        object Verified : Result()
        class Stopped(val reason: PcHostKeyPin.Result) : Result()
        class AuthFailed(val message: String) : Result()
        class Unreachable(val cause: String) : Result()
    }

    fun verify(
        built: PcSshSessionConfig.Built,
        route: PcConnectPlan.Route,
        pinned: List<String>,
        timeoutMs: Int = PcHostKeyFetch.DEFAULT_TIMEOUT_MS,
        connect: (Session, Int) -> Unit = { s, t -> s.connect(t) },
        hostKey: (Session) -> String? = { s -> s.hostKey?.let { it.type + " " + it.key } },
        connected: (Session) -> Boolean = { it.isConnected },
    ): Result {
        require(timeoutMs in 1..120_000) { "bad timeout" }
        val session = built.session
        return try {
            session.setProxy(PcHostKeyFetch.proxyFor(route))
            session.setTimeout(timeoutMs)
            connect(session, timeoutMs)
            val key = hostKey(session) ?: return Result.Stopped(PcHostKeyPin.Result.Malformed)
            val check = PcHostKeyPin.check(pinned, key)
            when {
                check != PcHostKeyPin.Result.Pinned -> Result.Stopped(check)
                !connected(session) -> Result.AuthFailed("not authenticated")
                else -> Result.Verified
            }
        } catch (e: JSchException) {
            val stop = built.hostKeys.lastResult
            val text = e.message.orEmpty()
            when {
                stop != null && stop != PcHostKeyPin.Result.Pinned -> Result.Stopped(stop)
                text.startsWith("Auth fail") || text.startsWith("Auth cancel") -> Result.AuthFailed("key refused")
                else -> Result.Unreachable(e.javaClass.simpleName)
            }
        } catch (e: java.io.IOException) {
            Result.Unreachable(e.javaClass.simpleName)
        } finally {
            session.disconnect()
        }
    }
}
