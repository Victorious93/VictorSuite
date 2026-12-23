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
    private val url = "https://github.com/Victorious93/VictorSuite/releases/download/companion-x11-v1.0.0-g1234567/app-arm64-v8a.apk"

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

    @Test fun companionApksAreTakenFromVictorSuiteReleasesNotTheForks() {
        assertNull(CompanionReleasePolicy.validatedAsset(spec, "app.apk",
            "https://github.com/Victorious93/VictorX11/releases/download/v1/app.apk", sha, 1000L, setOf("arm64-v8a")))
        val gui = CompanionCatalog.byId("gui")!!
        assertEquals("Victorious93/VictorGUI", gui.releaseRepo)
    }

    @Test fun onlyTagsWithTheCompanionPrefixBelongToIt() {
        val float = CompanionCatalog.byId("float")!!
        org.junit.Assert.assertTrue(CompanionReleasePolicy.tagBelongs(spec, "companion-x11-v1.03.01-g1a2b3c4"))
        org.junit.Assert.assertFalse(CompanionReleasePolicy.tagBelongs(spec, "v0.118.3.65"))
        org.junit.Assert.assertFalse(CompanionReleasePolicy.tagBelongs(spec, "companion-float-v0.17.0-g1a2b3c4"))
        org.junit.Assert.assertFalse(CompanionReleasePolicy.tagBelongs(float, "companion-float-"))
        org.junit.Assert.assertTrue(CompanionReleasePolicy.tagBelongs(CompanionCatalog.byId("gui")!!, "v0.1.6"))
    }

    @Test fun versionIsReadFromTheTag() {
        assertEquals("1.03.01", CompanionReleasePolicy.versionFromTag(spec, "companion-x11-v1.03.01-g1a2b3c4"))
        assertEquals("0.17.0", CompanionReleasePolicy.versionFromTag(CompanionCatalog.byId("float")!!, "companion-float-v0.17.0-gabcdef0"))
        assertNull(CompanionReleasePolicy.versionFromTag(spec, "v0.118.3.65"))
        assertEquals("0.53.0", CompanionReleasePolicy.versionFromTag(CompanionCatalog.byId("gui")!!, "v0.53.0"))
        assertNull(CompanionReleasePolicy.versionFromTag(CompanionCatalog.byId("gui")!!, "nightly"))
    }

    @Test fun versionsCompareNumerically() {
        assertEquals(1, CompanionReleasePolicy.compareVersions("1.10.0", "1.9.9"))
        assertEquals(0, CompanionReleasePolicy.compareVersions("0.17.0", "0.17"))
        assertEquals(-1, CompanionReleasePolicy.compareVersions("0.17.0", "0.17.1+abc"))
        assertEquals(0, CompanionReleasePolicy.compareVersions("1.03.01", "1.03.01-debug"))
        assertNull(CompanionReleasePolicy.compareVersions("nightly", "1.0"))
    }
}
