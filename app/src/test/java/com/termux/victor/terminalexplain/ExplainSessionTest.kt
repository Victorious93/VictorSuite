package com.termux.victor.terminalexplain

import com.termux.victor.terminalexplain.ExplainRequest.Reason
import com.termux.victor.terminalexplain.ExplainRequest.Route
import com.termux.victor.terminalexplain.ExplainSession.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplainSessionTest {

    private val reply = "EXPLANATION: disk is full\nCOMMAND: df -h\nEFFECTS: none\nRISKS: none"

    private fun s(text: String = "error: no space left") = ExplainSession.start("tab1", text)

    @Test fun startRedactsAndWaitsForReview() {
        val x = s("export API_KEY=hunter2hunter2\nboom")
        assertEquals(Phase.REVIEWING, x.phase)
        assertFalse(x.text.contains("hunter2hunter2"))
        assertTrue(x.maskedCount >= 1)
        assertFalse(x.reviewed)
    }

    @Test fun cannotSubmitBeforeReview() {
        val x = s()
        assertNull(x.submit(Route.LOCAL, true))
        assertEquals(Reason.NOT_REVIEWED, x.refusal)
        assertEquals(Phase.REVIEWING, x.phase)
    }

    @Test fun localHappyPath() {
        val x = s()
        assertTrue(x.confirmReviewed())
        val id = x.submit(Route.LOCAL, true)
        assertNotNull(id)
        assertEquals(Phase.WAITING, x.phase)
        assertEquals(Route.LOCAL, x.route)
        assertTrue(x.prompt!!.contains("no space left"))
        assertTrue(x.onReply(id!!, reply))
        assertEquals(Phase.DRAFTED, x.phase)
        assertEquals("df -h", x.draft!!.command)
        assertNull(x.prompt)
    }

    @Test fun editRedactsAgainAndClearsReviewAndConsent() {
        val x = s()
        x.confirmReviewed()
        assertTrue(x.grantCloudConsent())
        assertTrue(x.edit("password=letmein12345 failed"))
        assertFalse(x.text.contains("letmein12345"))
        assertFalse(x.reviewed)
        assertFalse(x.cloudConsent)
        assertNull(x.submit(Route.CLOUD, true))
        assertEquals(Reason.NOT_REVIEWED, x.refusal)
    }

    @Test fun cloudNeedsReviewThenConsentAndConsentIsSpentOnSend() {
        val x = s()
        assertFalse(x.grantCloudConsent())
        x.confirmReviewed()
        assertNull(x.submit(Route.CLOUD, true))
        assertEquals(Reason.CLOUD_NOT_CONSENTED, x.refusal)
        assertTrue(x.grantCloudConsent())
        val id = x.submit(Route.CLOUD, true)
        assertNotNull(id)
        assertEquals(Route.CLOUD, x.route)
        assertFalse(x.cloudConsent)
    }

    @Test fun localUnavailableDoesNotFallBackToCloudEvenWithConsent() {
        val x = s()
        x.confirmReviewed()
        x.grantCloudConsent()
        assertNull(x.submit(Route.LOCAL, false))
        assertEquals(Reason.LOCAL_UNAVAILABLE, x.refusal)
        assertEquals(Phase.REVIEWING, x.phase)
    }

    @Test fun blankSelectionCannotBeConfirmed() {
        val x = s("   ")
        assertFalse(x.confirmReviewed())
    }

    @Test fun tabSwitchDropsRequestAndLateReplyIsIgnored() {
        val x = s()
        x.confirmReviewed()
        val id = x.submit(Route.LOCAL, true)!!
        assertFalse(x.onActiveTab("tab1"))
        assertTrue(x.onActiveTab("tab2"))
        assertEquals(Phase.CANCELLED, x.phase)
        assertFalse(x.onReply(id, reply))
        assertNull(x.draft)
    }

    @Test fun closedTabWithNoActiveTabCancels() {
        val x = s()
        assertTrue(x.onActiveTab(null))
        assertEquals(Phase.CANCELLED, x.phase)
    }

    @Test fun cancelWhileWaitingIgnoresReply() {
        val x = s()
        x.confirmReviewed()
        val id = x.submit(Route.LOCAL, true)!!
        assertTrue(x.cancel())
        assertFalse(x.cancel())
        assertFalse(x.onReply(id, reply))
        assertEquals(Phase.CANCELLED, x.phase)
    }

    @Test fun wrongRequestIdIgnored() {
        val x = s()
        x.confirmReviewed()
        val id = x.submit(Route.LOCAL, true)!!
        assertFalse(x.onReply(id + 1, reply))
        assertEquals(Phase.WAITING, x.phase)
    }

    @Test fun unreadableReplyAndErrorEndInFailedWithoutRetry() {
        val a = s(); a.confirmReviewed()
        assertTrue(a.onReply(a.submit(Route.LOCAL, true)!!, "no labels here"))
        assertEquals(Phase.FAILED, a.phase)
        assertNull(a.submit(Route.LOCAL, true))
        val b = s(); b.confirmReviewed()
        assertTrue(b.onError(b.submit(Route.LOCAL, true)!!))
        assertEquals(Phase.FAILED, b.phase)
    }

    @Test fun noEditsOrSendsAfterSubmit() {
        val x = s()
        x.confirmReviewed()
        x.submit(Route.LOCAL, true)
        assertFalse(x.edit("other"))
        assertFalse(x.confirmReviewed())
        assertFalse(x.grantCloudConsent())
        assertNull(x.submit(Route.LOCAL, true))
    }
}
