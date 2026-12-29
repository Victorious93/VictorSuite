package com.termux.victor.pc.agent

/**
 * Keeps [PcSessionLive] open exactly while at least one My PC session (the one-tap terminal, the SFTP
 * browser) is in use, so the screens do not each call `open`/`close` and cannot leave it open by mistake
 * (docs/REMOTE_PC_PLAN.md section 4).
 *
 *  - [acquire] returns a [Hold]; the first live hold opens [live].
 *  - [Hold.release] is idempotent; releasing the last live hold closes [live] at once.
 *  - [closeAll] force-closes every hold (the owner pressed stop, or the app is leaving) and closes [live].
 *  - A hold taken before [closeAll] stays released afterwards; it cannot reopen the flag.
 *  - Acquiring never extends an open session: [PcSessionLive.open] is only called when the count goes
 *    from 0 to 1, so the 12-hour cap of [PcSessionLive] still counts from the first hold.
 *  - Once [live] has expired on its own, [Hold.isActive] is false for every hold and [acquire] starts
 *    a fresh session only after the owner released all of them (count back to 0).
 *
 * Thread safe (one lock). Pure JVM; nothing calls it yet and it touches no socket or Android API.
 */
class PcSessionHolds(private val live: PcSessionLive) {
    private val lock = Any()
    private var generation = 0L
    private var count = 0

    inner class Hold internal constructor(private val gen: Long) {
        private var released = false

        /** True while this hold is unreleased, was not force-closed, and the session has not expired. */
        fun isActive(): Boolean = synchronized(lock) { !released && gen == generation } && live.isLive()

        /** Releases this hold; the last release closes the session. Safe to call more than once. */
        fun release() {
            synchronized(lock) {
                if (released) return
                released = true
                if (gen != generation) return // already force-closed; the count was reset
                count--
                if (count == 0) live.close()
            }
        }
    }

    /** Takes a hold. The first one opens the session; later ones join it without extending it. */
    fun acquire(): Hold = synchronized(lock) {
        if (count == 0) live.open()
        count++
        Hold(generation)
    }

    /** Ends every hold and closes the session at once. */
    fun closeAll() {
        synchronized(lock) {
            generation++
            count = 0
            live.close()
        }
    }

    /** Number of unreleased holds (for tests and a status line). */
    fun holdCount(): Int = synchronized(lock) { count }
}
