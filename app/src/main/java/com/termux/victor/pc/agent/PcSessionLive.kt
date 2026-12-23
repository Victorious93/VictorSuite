package com.termux.victor.pc.agent

import java.util.concurrent.atomic.AtomicReference

/**
 * The "My PC session is live" flag that [PcSshAgentSession] asks before it answers any request
 * (docs/REMOTE_PC_PLAN.md section 4: `VictorSshAgent` runs only while a My PC session is live).
 *
 * Fail closed:
 *  - it starts closed; only [open] makes [isLive] true;
 *  - a session lasts at most [maxLifetimeMillis] (default 12 hours) from [open]; after that [isLive] is
 *    false until the owner opens a session again, so a leaked or forgotten session cannot keep the
 *    agent signing forever;
 *  - [close] ends the session at once; closing a session that is not open is a no-op;
 *  - a clock that goes backwards (now earlier than the open time) counts as expired, not as live.
 *
 * Thread safe (one [AtomicReference] holds the whole state). Pure JVM: the clock is injected; nothing here
 * touches Android, a socket or the Keystore, and nothing calls it yet.
 */
class PcSessionLive(
    private val maxLifetimeMillis: Long = DEFAULT_MAX_LIFETIME_MILLIS,
    private val now: () -> Long = System::currentTimeMillis,
) {
    init {
        require(maxLifetimeMillis in 1..MAX_ALLOWED_LIFETIME_MILLIS) { "maxLifetimeMillis out of range" }
    }

    // A holder object, not a boxed Long: compareAndSet compares references, which fails for boxed values above 127.
    private class Opened(val at: Long)

    private val openedAt = AtomicReference<Opened?>(null)

    /** Starts (or restarts) a live session from now. */
    fun open() {
        openedAt.set(Opened(now()))
    }

    /** Ends the session at once. */
    fun close() {
        openedAt.set(null)
    }

    /** True only while a session was opened, not closed, and has not outlived [maxLifetimeMillis]. */
    fun isLive(): Boolean {
        val start = openedAt.get() ?: return false
        val elapsed = now() - start.at
        if (elapsed < 0 || elapsed >= maxLifetimeMillis) {
            // Expired or clock went backwards: drop the state so it stays closed.
            openedAt.compareAndSet(start, null)
            return false
        }
        return true
    }

    companion object {
        const val DEFAULT_MAX_LIFETIME_MILLIS: Long = 12L * 60 * 60 * 1000
        const val MAX_ALLOWED_LIFETIME_MILLIS: Long = 24L * 60 * 60 * 1000
    }
}
