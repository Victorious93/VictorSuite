package com.termux.victor.companions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

class CompanionStreamVerifierTest {
    private val source = "hello".toByteArray()
    private val sha = MessageDigest.getInstance("SHA-256")
        .digest(source).joinToString("") { "%02x".format(it.toInt() and 0xff) }

    @Test fun acceptsExactBytesAndDigestAndReportsProgress() {
        val output = ByteArrayOutputStream()
        val progress = mutableListOf<Long>()
        assertEquals(
            5L,
            CompanionStreamVerifier.copyAndVerify(
                ByteArrayInputStream(source), output, source.size.toLong(), sha,
                onProgress = { progress.add(it) },
            ),
        )
        assertEquals("hello", output.toString("UTF-8"))
        assertTrue(progress.contains(5L))
    }

    @Test fun refusesWrongDigestOrIncompleteAsset() {
        assertThrows(IllegalStateException::class.java) {
            CompanionStreamVerifier.copyAndVerify(
                ByteArrayInputStream(source), ByteArrayOutputStream(), 5L, "a".repeat(64),
            )
        }
        assertThrows(IllegalStateException::class.java) {
            CompanionStreamVerifier.copyAndVerify(
                ByteArrayInputStream(source), ByteArrayOutputStream(), 6L, sha,
            )
        }
    }

    @Test fun refusesOverlongAssetBeforeWritingExtraBytes() {
        val output = ByteArrayOutputStream()
        assertThrows(IllegalStateException::class.java) {
            CompanionStreamVerifier.copyAndVerify(ByteArrayInputStream(source), output, 3L, sha)
        }
        assertEquals(0, output.size())
    }

    @Test fun cancellationLeavesVerificationIncomplete() {
        var cancel = false
        assertThrows(CompanionDownloadCancelled::class.java) {
            CompanionStreamVerifier.copyAndVerify(
                ByteArrayInputStream(source), ByteArrayOutputStream(), 5L, sha,
                cancelled = { cancel },
                onProgress = { cancel = true },
            )
        }
    }

    @Test fun rejectsBadMetadataBeforeStreaming() {
        assertThrows(IllegalArgumentException::class.java) {
            CompanionStreamVerifier.copyAndVerify(ByteArrayInputStream(source), ByteArrayOutputStream(), 0L, sha)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CompanionStreamVerifier.copyAndVerify(ByteArrayInputStream(source), ByteArrayOutputStream(), 5L, "not-sha")
        }
    }
}
