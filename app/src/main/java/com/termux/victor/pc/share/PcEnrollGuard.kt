package com.termux.victor.pc.share

import org.json.JSONObject

/**
 * The two bookkeeping rules of `PcEnrollService` (docs/specs/VICTORPC_PAIRING.md section 6): "5 requests
 * per caller per minute" and "every request is written to the My PC audit log (JSONL: time, caller package,
 * cert SHA-256, op, profile, result)". Pure JVM and unused: the service shell will call [RateLimit.tryAcquire]
 * before [PcEnrollRequest.check] and append [AuditLine.of] for every request, answered or refused. This file
 * writes no file and reads no clock of its own (the clock is passed in).
 */
object PcEnrollGuard {

    /**
     * Sliding window per caller package. A refused request is not counted, so a caller that keeps asking is
     * allowed again one minute after its fifth accepted request. At most [MAX_CALLERS] callers are tracked;
     * when the table is full of callers still inside their window, a new caller is refused (fail closed), so
     * a flood of made-up package names cannot grow memory or push out a real caller's count.
     */
    class RateLimit(
        private val limit: Int = LIMIT,
        private val windowMs: Long = WINDOW_MS,
        private val now: () -> Long,
    ) {
        private val seen = LinkedHashMap<String, ArrayDeque<Long>>()

        @Synchronized
        fun tryAcquire(callerPackage: String): Boolean {
            if (callerPackage.isEmpty() || callerPackage.length > MAX_PACKAGE) return false
            val t = now()
            val mine = seen[callerPackage]
            if (mine != null) {
                trim(mine, t)
                if (mine.size >= limit) return false
                mine.addLast(t)
                return true
            }
            if (seen.size >= MAX_CALLERS) {
                seen.entries.removeAll { trim(it.value, t); it.value.isEmpty() }
                if (seen.size >= MAX_CALLERS) return false
            }
            seen[callerPackage] = ArrayDeque<Long>().also { it.addLast(t) }
            return true
        }

        private fun trim(q: ArrayDeque<Long>, t: Long) {
            while (q.isNotEmpty() && t - q.first() >= windowMs) q.removeFirst()
        }
    }

    /** One JSONL line, no trailing newline. Fields in fixed order; text is cut to a safe length and escaped. */
    object AuditLine {
        const val MAX_FIELD = 128

        /**
         * [op] is `enroll`, `revoke` or `unknown` (when the request was not understood); [profileId] and
         * [certSha256] may be null or unusable and are then written as empty text; [result] is `ok` or the
         * `error` code returned. The public key and the request id are never written.
         */
        fun of(timeMs: Long, callerPackage: String, certSha256: String?, op: String, profileId: String?, result: String): String =
            "{\"time\":" + timeMs +
                ",\"caller\":" + q(callerPackage) +
                ",\"cert\":" + q(certSha256) +
                ",\"op\":" + q(op) +
                ",\"profile\":" + q(profileId) +
                ",\"result\":" + q(result) + "}"

        private fun q(raw: String?): String = JSONObject.quote(clean(raw))

        private fun clean(raw: String?): String {
            val s = (raw ?: "").take(MAX_FIELD)
            return s.map { if (it.isISOControl() || it == '\u2028' || it == '\u2029') '?' else it }.joinToString("")
        }
    }

    const val LIMIT = 5
    const val WINDOW_MS = 60_000L
    const val MAX_CALLERS = 64
    const val MAX_PACKAGE = 256
}
