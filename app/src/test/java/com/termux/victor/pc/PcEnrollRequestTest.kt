package com.termux.victor.pc

import com.termux.victor.pc.crypto.PcBase64
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.profile.PcProfile
import com.termux.victor.pc.share.PcConsumerPins
import com.termux.victor.pc.share.PcEnrollRequest
import com.termux.victor.pc.share.PcEnrollRequest.Error
import com.termux.victor.pc.share.PcEnrollRequest.Op
import com.termux.victor.pc.share.PcEnrollRequest.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcEnrollRequestTest {

    private val id = "ABCDEF234567"
    private val device = "K3VQ7M2XH7PDT4WA"
    private val profile = PcProfile(
        id = id, name = "pc", user = "me", hosts = emptyList(), sshPort = 22, hostKeys = emptyList(),
        capabilities = emptySet(), pairedAtMillis = 1L,
    )
    private val fm = PcConsumerPins.CONSUMERS.first { it.packageName == "ai.victorious.filemanager" }
    private val dc = PcConsumerPins.CONSUMERS.first { it.packageName == "ai.droidcommand.app" }

    private fun string(data: ByteArray) =
        byteArrayOf((data.size ushr 24).toByte(), (data.size ushr 16).toByte(), (data.size ushr 8).toByte(), data.size.toByte()) + data

    private fun b64(blob: ByteArray) = PcBase64.encode(blob, urlSafe = false)
    private val ecdsa = SshWire.ecdsaP256PublicKey(byteArrayOf(4) + ByteArray(64) { it.toByte() })
    private val ed25519 = "ssh-ed25519 " + b64(string("ssh-ed25519".toByteArray()) + string(ByteArray(32) { 7 }))

    private fun enroll(
        op: Op = Op.ENROLL,
        version: Int? = 1,
        requestId: String? = "req-1",
        profileId: String? = id,
        key: String? = ecdsa,
        packages: List<String> = listOf(fm.packageName),
        signers: List<String> = listOf(fm.signer),
        consent: (PcConsumerPins.Consumer) -> Boolean = { true },
        find: (String) -> PcProfile? = { if (it == id) profile else null },
        dev: String = device,
    ) = PcEnrollRequest.check(op, version, requestId, profileId, if (op == Op.REVOKE) null else key, packages, signers, consent, find, dev)

    private fun refused(r: Result) = r as Result.Refused

    @Test fun pinnedApprovedCallerIsAcceptedWithCommentFromThePinsTable() {
        val ok = (enroll() as Result.Ok).accepted
        assertEquals("victorpc:$device:filemanager", ok.keyComment)
        assertEquals("req-1", ok.requestId)
        assertEquals(profile, ok.profile)
        assertEquals("restrict $ecdsa victorpc:$device:filemanager", PcEnrollRequest.authorizedKeysLine(ok))
    }

    @Test fun ed25519KeyIsAccepted() {
        assertTrue(enroll(key = ed25519) is Result.Ok)
    }

    @Test fun revokeNeedsNoKeyAndHasNoAuthorizedKeysLine() {
        val ok = (enroll(op = Op.REVOKE) as Result.Ok).accepted
        assertNull(ok.publicKey)
        assertNull(PcEnrollRequest.authorizedKeysLine(ok))
    }

    @Test fun revokeWithAKeyAndEnrollWithoutOneAreBadRequests() {
        val r = PcEnrollRequest.check(Op.REVOKE, 1, "r", id, ecdsa, listOf(fm.packageName), listOf(fm.signer), { true }, { profile }, device)
        assertEquals(Error.BAD_REQUEST, refused(r).error)
        assertEquals(Error.BAD_REQUEST, refused(enroll(key = null)).error)
    }

    @Test fun malformedFieldsAreBadRequestsAndEchoOnlyAUsableRequestId() {
        assertEquals(Error.BAD_REQUEST, refused(enroll(version = 2)).error)
        assertEquals(Error.BAD_REQUEST, refused(enroll(version = null)).error)
        assertEquals(Error.BAD_REQUEST, refused(enroll(profileId = null)).error)
        assertEquals(Error.BAD_REQUEST, refused(enroll(profileId = "abcdef234567")).error)
        assertEquals("req-1", refused(enroll(version = 2)).requestId)
        for (bad in listOf(null, "", "   ", "a\nb", "x".repeat(65), "tab\there")) {
            val r = refused(enroll(requestId = bad))
            assertEquals(Error.BAD_REQUEST, r.error)
            assertNull(r.requestId)
        }
        assertTrue(enroll(requestId = "x".repeat(64)) is Result.Ok)
    }

    @Test fun unpinnedOrWrongSignerOrSharedUidIsNotAllowed() {
        assertEquals(Error.NOT_ALLOWED, refused(enroll(packages = listOf("evil.app"))).error)
        assertEquals(Error.NOT_ALLOWED, refused(enroll(signers = listOf(dc.signer))).error)
        assertEquals(Error.NOT_ALLOWED, refused(enroll(packages = listOf(fm.packageName, "other"))).error)
        assertEquals(Error.NOT_ALLOWED, refused(enroll(packages = emptyList())).error)
    }

    @Test fun appWithoutTheEnrollRightIsNotAllowedEvenWhenApproved() {
        val r = enroll(packages = listOf(dc.packageName), signers = listOf(dc.signer))
        assertEquals(Error.NOT_ALLOWED, refused(r).error)
    }

    @Test fun missingConsentIsConsentRequiredAndTheProfileIsNotLookedUp() {
        var looked = false
        val r = enroll(consent = { false }, find = { looked = true; profile })
        assertEquals(Error.CONSENT_REQUIRED, refused(r).error)
        assertFalse(looked)
    }

    @Test fun consentIsNotAskedForACallerThatFailedThePin() {
        var asked = false
        enroll(packages = listOf("evil.app"), consent = { asked = true; true })
        assertFalse(asked)
    }

    @Test fun unknownProfileIsReportedOnlyToAnApprovedCaller() {
        assertEquals(Error.UNKNOWN_PROFILE, refused(enroll(find = { null })).error)
        assertEquals(Error.CONSENT_REQUIRED, refused(enroll(consent = { false }, find = { null })).error)
        assertEquals(Error.NOT_ALLOWED, refused(enroll(packages = listOf("evil.app"), find = { null })).error)
    }

    @Test fun aBadKeyIsReportedOnlyAfterTheCallerAndProfileChecks() {
        assertEquals(Error.BAD_KEY, refused(enroll(key = "ssh-rsa AAAA")).error)
        assertEquals(Error.NOT_ALLOWED, refused(enroll(key = "junk", packages = listOf("evil.app"))).error)
        assertEquals(Error.UNKNOWN_PROFILE, refused(enroll(key = "junk", find = { null })).error)
    }

    @Test fun aBadDeviceIdIsInternalNotAWrittenComment() {
        assertEquals(Error.INTERNAL, refused(enroll(dev = "short")).error)
        assertEquals(Error.INTERNAL, refused(enroll(dev = "k3vq7m2xh7pdt4wa")).error)
    }

    @Test fun publicKeyRulesRejectEverythingButTheTwoExactShapes() {
        val padded = ecdsa
        assertTrue(PcEnrollRequest.isPublicKey(padded))
        assertTrue(PcEnrollRequest.isPublicKey(ed25519))
        val blob = ed25519.substringAfter(' ')
        val bad = listOf(
            "", "ssh-ed25519", "$ed25519 comment", "$ed25519\n", " $ed25519", "ssh-ed25519  $blob",
            "ssh-ed25519 $blob\nssh-ed25519 $blob", "restrict $ed25519", "ssh-rsa $blob", "ecdsa-sha2-nistp384 $blob",
            "ssh-ed25519 ", "ssh-ed25519 ====", "ssh-ed25519 ${blob}A", "ssh-ed25519 ${blob.dropLast(2)}",
            "ssh-ed25519 " + b64(string("ssh-ed25519".toByteArray()) + string(ByteArray(31))),
            "ssh-ed25519 " + b64(string("ssh-ed25519".toByteArray()) + string(ByteArray(32)) + byteArrayOf(0)),
            "ssh-ed25519 " + b64(string("ssh-rsa".toByteArray()) + string(ByteArray(32))),
            "ssh-ed25519 " + b64(string("ssh-ed25519".toByteArray()) + byteArrayOf(0, 0, 0, 99, 1)),
            "ecdsa-sha2-nistp256 " + b64(string("ecdsa-sha2-nistp256".toByteArray()) + string("nistp384".toByteArray()) + string(byteArrayOf(4) + ByteArray(64))),
            "ecdsa-sha2-nistp256 " + b64(string("ecdsa-sha2-nistp256".toByteArray()) + string("nistp256".toByteArray()) + string(byteArrayOf(2) + ByteArray(64))),
            "ecdsa-sha2-nistp256 " + b64(string("ecdsa-sha2-nistp256".toByteArray()) + string("nistp256".toByteArray()) + string(byteArrayOf(4) + ByteArray(32))),
        )
        for (text in bad) assertFalse(text, PcEnrollRequest.isPublicKey(text))
    }

    @Test fun nonCanonicalBase64SpellingIsRefused() {
        // The 104-byte ECDSA blob ends in "=": the last character's two spare bits must be zero.
        val blob = ecdsa.substringAfter(' ')
        assertTrue(blob.endsWith("="))
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val body = blob.trimEnd('=')
        val other = alphabet[alphabet.indexOf(body.last()) xor 1]
        assertFalse(PcEnrollRequest.isPublicKey("ecdsa-sha2-nistp256 " + body.dropLast(1) + other + "="))
    }

    @Test fun requestIdRules() {
        assertTrue(PcEnrollRequest.isRequestId("a"))
        assertTrue(PcEnrollRequest.isRequestId("3f2a-uuid:with.chars and spaces"))
        assertFalse(PcEnrollRequest.isRequestId(""))
        assertFalse(PcEnrollRequest.isRequestId("a\u0000b"))
        assertFalse(PcEnrollRequest.isRequestId("a\u007fb"))
        assertFalse(PcEnrollRequest.isRequestId("x".repeat(65)))
    }
}
