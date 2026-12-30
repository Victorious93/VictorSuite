package com.termux.victor.terminalexplain

/**
 * Lifecycle of one "Explain this" request (plan AI-T1), tied to the terminal tab it came from.
 *
 * Pure Kotlin, no Android APIs, no model call: it only holds the state and says what is allowed next.
 * Rules it enforces:
 * - the text that may be sent is always the redacted text; an edit by the user is redacted again and
 *   clears both the "reviewed" flag and any cloud consent, so consent never outlives the text it covered;
 * - submitting goes through [ExplainRequest.decide] (local by default, no silent fallback to cloud);
 * - switching to another tab, cancelling, or finishing drops the request; a late reply for a request
 *   that is no longer waiting is ignored, so it can not show up in the wrong tab;
 * - a draft is never submitted or run from here.
 * Not thread-safe: call it from the UI thread.
 */
class ExplainSession private constructor(val tabId: String) {

    enum class Phase { REVIEWING, WAITING, DRAFTED, FAILED, CANCELLED }

    var phase: Phase = Phase.REVIEWING
        private set

    /** Redacted text the user is looking at (and the only text that can be sent). */
    var text: String = ""
        private set

    /** How many secrets the redactor masked in [text]. */
    var maskedCount: Int = 0
        private set

    var reviewed: Boolean = false
        private set

    var cloudConsent: Boolean = false
        private set

    var draft: ExplainDraft? = null
        private set

    var refusal: ExplainRequest.Reason? = null
        private set

    /** Bumped for every request that goes out; a reply must carry the number it was sent with. */
    var requestId: Long = 0
        private set

    var route: ExplainRequest.Route? = null
        private set

    /** Prompt of the request currently waiting, for the caller that makes the model call. */
    var prompt: String? = null
        private set

    private fun open() = phase == Phase.REVIEWING

    /** The user changed the text. It is redacted again; review and cloud consent start over. */
    fun edit(newText: String): Boolean {
        if (!open()) return false
        val r = TerminalSelectionRedactor.redact(newText)
        text = r.text
        maskedCount = r.count
        reviewed = false
        cloudConsent = false
        refusal = null
        return true
    }

    /** The user confirms they read exactly the text now shown. */
    fun confirmReviewed(): Boolean {
        if (!open() || text.isBlank()) return false
        reviewed = true
        return true
    }

    /** Consent to send this reviewed text to the cloud, for this request only. */
    fun grantCloudConsent(): Boolean {
        if (!open() || !reviewed) return false
        cloudConsent = true
        return true
    }

    /**
     * Asks to send. Returns the request id to attach to the model call, or null when refused
     * ([refusal] says why) or when the session is not in review.
     */
    fun submit(preferred: ExplainRequest.Route, localAvailable: Boolean): Long? {
        if (!open()) return null
        val d = ExplainRequest.decide(text, reviewed, preferred, localAvailable, cloudConsent)
        return when (d) {
            is ExplainRequest.Decision.Refused -> {
                refusal = d.reason
                null
            }
            is ExplainRequest.Decision.Ready -> {
                refusal = null
                route = d.route
                prompt = d.prompt
                phase = Phase.WAITING
                // Consent covers this one send; it is spent here.
                cloudConsent = false
                ++requestId
            }
        }
    }

    /**
     * The model answered. Ignored unless it is for the request now waiting. An unreadable reply
     * ends in [Phase.FAILED]; nothing is retried, and no other route is tried.
     */
    fun onReply(id: Long, reply: String?): Boolean {
        if (phase != Phase.WAITING || id != requestId) return false
        prompt = null
        val parsed = reply?.let { ExplainDraft.parse(it) }
        if (parsed == null) {
            phase = Phase.FAILED
        } else {
            draft = parsed
            phase = Phase.DRAFTED
        }
        return true
    }

    /** The model call itself failed (offline, engine missing). Same ending as an unreadable reply. */
    fun onError(id: Long): Boolean = onReply(id, null)

    /** The user cancelled. Works in any phase that is not already over. */
    fun cancel(): Boolean {
        if (phase == Phase.CANCELLED) return false
        phase = Phase.CANCELLED
        prompt = null
        draft = null
        cloudConsent = false
        return true
    }

    /** The active tab changed. A request for another tab is dropped; the same tab is left alone. */
    fun onActiveTab(activeTabId: String?): Boolean {
        if (activeTabId == tabId) return false
        return cancel()
    }

    companion object {
        /** Starts a session from the raw selection of [tabId]. The text kept is already redacted. */
        fun start(tabId: String, rawSelection: String): ExplainSession {
            val s = ExplainSession(tabId)
            s.edit(rawSelection)
            return s
        }
    }
}
