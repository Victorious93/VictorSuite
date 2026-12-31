package com.termux.victor.pc.share

/**
 * The per-profile `busy` lock of `PcEnrollService` (docs/specs/VICTORPC_PAIRING.md section 6): only one
 * enroll or revoke edit of a PC's `authorized_keys` may run per profile at a time, because the edit is a
 * read, change and write of the whole file. A second request for the same profile while one is running is
 * answered with the `busy` error (see [PcEnrollRequest]) instead of waiting, so two callers cannot overwrite
 * each other's line. Other profiles are not affected.
 *
 * Pure JVM and unused: the service shell will call [tryEnter] after the checks pass and [Entry.close] in a
 * `finally`. It opens no connection and reads no clock. At most [MAX_HELD] profiles can be held at once;
 * past that [tryEnter] refuses (fail closed, answered `busy`), so a flood of made-up profile ids cannot
 * grow the table.
 */
class PcProfileBusy {
    private val held = HashSet<String>()

    /** A held lock. [close] releases it and is safe to call more than once. */
    inner class Entry internal constructor(private val profileId: String) : AutoCloseable {
        private var released = false

        override fun close() {
            synchronized(this@PcProfileBusy) {
                if (released) return
                released = true
                held.remove(profileId)
            }
        }
    }

    /** Takes the lock for [profileId], or returns null when it is empty, too long, held, or the table is full. */
    @Synchronized
    fun tryEnter(profileId: String): Entry? {
        if (profileId.isEmpty() || profileId.length > MAX_ID) return null
        if (held.size >= MAX_HELD && profileId !in held) return null
        if (!held.add(profileId)) return null
        return Entry(profileId)
    }

    @Synchronized
    fun isBusy(profileId: String): Boolean = profileId in held

    companion object {
        const val MAX_HELD = 64
        const val MAX_ID = 64
    }
}
