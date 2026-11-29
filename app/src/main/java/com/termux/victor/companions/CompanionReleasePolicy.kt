package com.termux.victor.companions

/**
 * Accept release APKs only from the owner's exact GitHub repository, with an
 * explicit SHA-256 digest. A GitHub asset link alone is not install verification.
 */
data class VerifiedReleaseAsset(
    val name: String,
    val url: String,
    val sha256: String,
    val size: Long,
)

object CompanionReleasePolicy {
    const val MAX_APK_SIZE: Long = 512L * 1024 * 1024

    /** Drafts are never downloadable; prereleases need explicit opt-in. */
    fun includesRelease(draft: Boolean, prerelease: Boolean, includePrereleases: Boolean): Boolean =
        !draft && (includePrereleases || !prerelease)

    fun validatedAsset(
        spec: CompanionSpec,
        name: String,
        url: String,
        digest: String?,
        size: Long,
        supportedAbis: Set<String>,
    ): VerifiedReleaseAsset? {
        if (!name.endsWith(".apk", ignoreCase = true) || name.contains('/') || name.contains('\\')) return null
        if (size <= 0 || size > MAX_APK_SIZE) return null
        val sha256 = digest?.takeIf { it.matches(Regex("sha256:[0-9a-fA-F]{64}")) }
            ?.removePrefix("sha256:")?.lowercase() ?: return null
        val expected = "https://github.com/" + spec.forkRepo + "/releases/download/"
        if (!url.startsWith(expected) || url.substring(expected.length).isBlank()) return null
        if (url.contains('#') || url.contains('?') || url.contains('\\')) return null

        // Only select an ABI-specific APK if this phone actually supports the ABI.
        // Unqualified/universal APKs are checked by Android during installation.
        val abiHints = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        val declared = abiHints.filter { abi ->
            Regex("(^|[^a-zA-Z0-9_])" + Regex.escape(abi) + "([^a-zA-Z0-9_]|$)", RegexOption.IGNORE_CASE)
                .containsMatchIn(name)
        }
        if (declared.isNotEmpty() && declared.none { it in supportedAbis }) return null
        return VerifiedReleaseAsset(name, url, sha256, size)
    }
}
