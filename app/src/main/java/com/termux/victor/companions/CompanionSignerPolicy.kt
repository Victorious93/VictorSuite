package com.termux.victor.companions

/** A pinned signing certificate survives APK download/release changes. */
enum class CompanionSignerDecision {
    TRUSTED,
    REVIEW_FIRST_INSTALL,
    REJECT_SIGNER_CHANGE,
}

object CompanionSignerPolicy {
    /**
     * Existing installed apps are an Android-enforced signer trust anchor.
     * Plugins sharing VictorSuite's Android user must also match its signer.
     * A new standalone companion needs an explicit certificate review first,
     * unless it is signed with VictorSuite's own certificate (built by VictorSuite's CI).
     */
    fun decide(
        pinnedSha256: String?,
        receivedSha256: String,
        installed: Boolean,
        needsSharedUser: Boolean,
        /** True when the APK is signed with VictorSuite's own certificate. */
        signedLikeSelf: Boolean = false,
    ): CompanionSignerDecision = when {
        receivedSha256.isBlank() -> CompanionSignerDecision.REJECT_SIGNER_CHANGE
        pinnedSha256 != null && pinnedSha256 != receivedSha256 ->
            CompanionSignerDecision.REJECT_SIGNER_CHANGE
        pinnedSha256 != null || installed || needsSharedUser || signedLikeSelf -> CompanionSignerDecision.TRUSTED
        else -> CompanionSignerDecision.REVIEW_FIRST_INSTALL
    }
}
