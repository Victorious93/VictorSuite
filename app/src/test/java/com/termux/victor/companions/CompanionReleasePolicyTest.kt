package com.termux.victor.companions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class CompanionReleasePolicyTest {
    @Test fun stableOnlyByDefaultAndPrereleasesRequireOptIn() {
        val policy = CompanionReleasePolicy
        org.junit.Assert.assertTrue(policy.includesRelease(false, false, false))
        org.junit.Assert.assertFalse(policy.includesRelease(true, false, false))
        org.junit.Assert.assertFalse(policy.includesRelease(false, true, false))
        org.junit.Assert.assertTrue(policy.includesRelease(false, true, true))
        org.junit.Assert.assertFalse(policy.includesRelease(true, true, true))
    }

    private val spec = CompanionCatalog.byId("x11")!!
    private val sha = "sha256:" + "a".repeat(64)
    private val url = "https://github.com/Victorious93/VictorX11/releases/download/v1/app-arm64-v8a.apk"

    @Test fun acceptsOwnerSignedMetadataForSupportedArchitecture() {
        val asset = CompanionReleasePolicy.validatedAsset(spec, "app-arm64-v8a.apk", url, sha, 1000L, setOf("arm64-v8a"))
        assertNotNull(asset)
        assertEquals("a".repeat(64), asset!!.sha256)
    }

    @Test fun rejectsMissingIntegrityMetadata() {
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app-arm64-v8a.apk", url, null, 1000L, setOf("arm64-v8a")))
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app-arm64-v8a.apk", url, "sha256:xyz", 1000L, setOf("arm64-v8a")))
    }

    @Test fun rejectsWrongRepositoryOrUntrustedScheme() {
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app-arm64-v8a.apk", url.replace("Victorious93", "SomeoneElse"), sha, 1000L, setOf("arm64-v8a")))
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app-arm64-v8a.apk", url.replace("https:", "http:"), sha, 1000L, setOf("arm64-v8a")))
    }

    @Test fun rejectsWrongAbiAndUnsafeFiles() {
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app-arm64-v8a.apk", url, sha, 1000L, setOf("x86_64")))
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "../app.apk", url, sha, 1000L, setOf("arm64-v8a")))
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app.exe", url, sha, 1000L, setOf("arm64-v8a")))
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app.apk", url, sha, -1, setOf("arm64-v8a")))
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app.apk", url, sha, CompanionReleasePolicy.MAX_APK_SIZE + 1, setOf("arm64-v8a")))
    }

    @Test fun genericApkIsAllowedForAndroidToValidateAtInstallTime() {
        assertNotNull(CompanionReleasePolicy.validatedAsset(spec, "universal.apk",
            url.replace("app-arm64-v8a.apk", "universal.apk"), sha, 2048L, setOf("x86_64")))
    }
}
