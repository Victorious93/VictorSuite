package com.termux.victor.companions

import org.junit.Assert.assertEquals
import org.junit.Test

class CompanionSignerPolicyTest {
    @Test fun newStandaloneAppRequiresCertificateReview() {
        assertEquals(
            CompanionSignerDecision.REVIEW_FIRST_INSTALL,
            CompanionSignerPolicy.decide(null, "a".repeat(64), installed = false, needsSharedUser = false),
        )
    }

    @Test fun matchingPinAllowsUpdateButDifferentSignerFailsClosed() {
        val current = "a".repeat(64)
        assertEquals(
            CompanionSignerDecision.TRUSTED,
            CompanionSignerPolicy.decide(current, current, installed = false, needsSharedUser = false),
        )
        assertEquals(
            CompanionSignerDecision.REJECT_SIGNER_CHANGE,
            CompanionSignerPolicy.decide(current, "b".repeat(64), installed = true, needsSharedUser = false),
        )
    }

    @Test fun installedAppAndSharedUserPluginHaveExistingTrustAnchors() {
        val key = "c".repeat(64)
        assertEquals(
            CompanionSignerDecision.TRUSTED,
            CompanionSignerPolicy.decide(null, key, installed = true, needsSharedUser = false),
        )
        assertEquals(
            CompanionSignerDecision.TRUSTED,
            CompanionSignerPolicy.decide(null, key, installed = false, needsSharedUser = true),
        )
    }

    @Test fun emptySignerAndMismatchAreRejectedEvenForPreviouslyInstalledApps() {
        assertEquals(
            CompanionSignerDecision.REJECT_SIGNER_CHANGE,
            CompanionSignerPolicy.decide(null, "", installed = true, needsSharedUser = true),
        )
        assertEquals(
            CompanionSignerDecision.REJECT_SIGNER_CHANGE,
            CompanionSignerPolicy.decide("a".repeat(64), "b".repeat(64), installed = false, needsSharedUser = true),
        )
    }

    @Test fun newStandaloneAppSignedLikeVictorSuiteNeedsNoReview() {
        assertEquals(
            CompanionSignerDecision.TRUSTED,
            CompanionSignerPolicy.decide(null, "a".repeat(64), installed = false, needsSharedUser = false, signedLikeSelf = true),
        )
        assertEquals(
            CompanionSignerDecision.REJECT_SIGNER_CHANGE,
            CompanionSignerPolicy.decide("b".repeat(64), "a".repeat(64), installed = false, needsSharedUser = false, signedLikeSelf = true),
        )
    }
}
