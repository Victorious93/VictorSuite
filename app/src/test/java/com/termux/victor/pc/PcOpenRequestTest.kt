package com.termux.victor.pc

import com.termux.victor.pc.open.PcOpenRequest
import com.termux.victor.pc.open.PcOpenRequest.Error
import com.termux.victor.pc.open.PcOpenRequest.Mode
import com.termux.victor.pc.open.PcOpenRequest.Result
import com.termux.victor.pc.profile.PcProfile
import com.termux.victor.pc.share.PcConsumerPins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcOpenRequestTest {

    private val id = "ABCDEF234567"
    private val profile = PcProfile(
        id = id, name = "pc", user = "me", hosts = emptyList(), sshPort = 22, hostKeys = emptyList(),
        capabilities = emptySet(), pairedAtMillis = 1L,
    )
    private val lookup: (String) -> PcProfile? = { if (it == id) profile else null }

    private val fm = PcConsumerPins.CONSUMERS.first { it.packageName == "ai.victorious.filemanager" }
    private val dc = PcConsumerPins.CONSUMERS.first { it.packageName == "ai.droidcommand.app" }

    private fun open(
        profileId: String? = id,
        mode: String? = "terminal",
        path: String? = null,
        caller: String? = fm.packageName,
        packages: List<String> = listOf(fm.packageName),
        signers: List<String> = listOf(fm.signer),
        find: (String) -> PcProfile? = lookup,
    ) = PcOpenRequest.check(profileId, mode, path, caller, packages, signers, find)

    private fun refused(r: Result) = (r as Result.Refused).error
    private fun accepted(r: Result) = (r as Result.Accepted)

    @Test fun pinnedCallerOpeningTerminalIsAcceptedWithoutConfirmScreen() {
        val a = accepted(open())
        assertEquals(Mode.TERMINAL, a.request.mode)
        assertEquals(profile, a.request.profile)
        assertFalse(a.confirmFirst)
    }

    @Test fun noCallingPackageNeedsTheConfirmScreen() {
        val a = accepted(open(caller = null, packages = emptyList(), signers = emptyList()))
        assertTrue(a.confirmFirst)
    }

    @Test fun missingOrMalformedExtrasAreBadRequests() {
        assertEquals(Error.BAD_REQUEST, refused(open(profileId = null)))
        assertEquals(Error.BAD_REQUEST, refused(open(profileId = "abc")))
        assertEquals(Error.BAD_REQUEST, refused(open(profileId = "abcdef234567")))
        assertEquals(Error.BAD_REQUEST, refused(open(mode = null)))
        assertEquals(Error.BAD_REQUEST, refused(open(mode = "Terminal")))
        assertEquals(Error.BAD_REQUEST, refused(open(mode = "shell")))
        assertEquals(Error.BAD_REQUEST, refused(open(mode = "")))
    }

    @Test fun mirrorIsReservedInV1() {
        assertEquals(Error.UNSUPPORTED_MODE, refused(open(mode = "mirror")))
    }

    @Test fun sftpPathIsNormalisedAndNeverClimbsAboveRoot() {
        assertEquals("/home/me/docs", accepted(open(mode = "sftp", path = "/home/me/./docs/")).request.path)
        assertEquals("/etc", accepted(open(mode = "sftp", path = "/../../etc")).request.path)
        assertEquals(null, accepted(open(mode = "sftp", path = null)).request.path)
    }

    @Test fun badSftpPathIsABadRequest() {
        assertEquals(Error.BAD_REQUEST, refused(open(mode = "sftp", path = "docs")))
        assertEquals(Error.BAD_REQUEST, refused(open(mode = "sftp", path = "")))
        assertEquals(Error.BAD_REQUEST, refused(open(mode = "sftp", path = "/a\u0000b")))
        assertEquals(Error.BAD_REQUEST, refused(open(mode = "sftp", path = "/" + "a".repeat(5000))))
    }

    @Test fun pathIsIgnoredForTerminal() {
        assertEquals(null, accepted(open(mode = "terminal", path = "/home/me")).request.path)
        assertEquals(null, accepted(open(mode = "terminal", path = "relative")).request.path)
    }

    @Test fun callerThatIsNotPinnedIsNotAllowed() {
        assertEquals(Error.NOT_ALLOWED, refused(open(caller = "evil.app", packages = listOf("evil.app"))))
        assertEquals(Error.NOT_ALLOWED, refused(open(signers = listOf("00:11"))))
        assertEquals(Error.NOT_ALLOWED, refused(open(signers = emptyList())))
        assertEquals(Error.NOT_ALLOWED, refused(open(signers = listOf(fm.signer, fm.signer))))
    }

    @Test fun sharedUidIsNotAllowed() {
        assertEquals(Error.NOT_ALLOWED, refused(open(packages = listOf(fm.packageName, "other.app"))))
    }

    @Test fun callingPackageMustBeTheOneThePinMatched() {
        // Pin matches the file manager, but the activity reports another caller name.
        assertEquals(Error.NOT_ALLOWED, refused(open(caller = dc.packageName)))
    }

    @Test fun droidcommandMayOpenButIsStillCheckedAgainstItsOwnPin() {
        val ok = open(caller = dc.packageName, packages = listOf(dc.packageName), signers = listOf(dc.signer))
        assertEquals(Mode.TERMINAL, accepted(ok).request.mode)
        val wrong = open(caller = dc.packageName, packages = listOf(dc.packageName), signers = listOf(fm.signer))
        assertEquals(Error.NOT_ALLOWED, refused(wrong))
    }

    @Test fun unknownProfileOnlyReachesAnAllowedCaller() {
        assertEquals(Error.UNKNOWN_PROFILE, refused(open(profileId = "ZZZZZZ234567")))
        val denied = open(profileId = "ZZZZZZ234567", caller = "evil.app", packages = listOf("evil.app"))
        assertEquals(Error.NOT_ALLOWED, refused(denied))
    }

    @Test fun lookupIsNotCalledWhenEarlierChecksFail() {
        var calls = 0
        val counting: (String) -> PcProfile? = { calls++; profile }
        open(mode = "mirror", find = counting)
        open(profileId = "bad", find = counting)
        open(caller = "evil.app", packages = listOf("evil.app"), find = counting)
        assertEquals(0, calls)
    }
}
