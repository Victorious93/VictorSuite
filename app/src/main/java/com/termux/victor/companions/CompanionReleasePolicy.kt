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

    /** Whether a release tag belongs to [spec] (its tag prefix, when it has one). */
    fun tagBelongs(spec: CompanionSpec, tag: String): Boolean {
        val prefix = spec.releaseTagPrefix ?: return tag.isNotBlank()
        return tag.startsWith(prefix) && tag.length > prefix.length
    }

    /**
     * The version a release tag carries, for display and comparison:
     * `companion-x11-v1.03.01-g1a2b3c4` gives `1.03.01`, `v0.53.0` gives `0.53.0`.
     */
    fun versionFromTag(spec: CompanionSpec, tag: String): String? {
        var rest = spec.releaseTagPrefix?.let { if (tag.startsWith(it)) tag.substring(it.length) else return null } ?: tag
        rest = rest.removePrefix("v")
        rest = rest.replace(Regex("-g[0-9a-fA-F]{7,40}$"), "")
        return rest.takeIf { it.isNotBlank() && it.first().isDigit() }
    }

    /**
     * Compares dotted numeric versions; extra text after a number is ignored.
     * Returns null when either side has no leading number to compare.
     */
    fun compareVersions(a: String, b: String): Int? {
        fun parts(v: String): List<Int>? {
            val nums = v.substringBefore('+').substringBefore('-').split('.')
                .map { it.takeWhile(Char::isDigit) }
            if (nums.isEmpty() || nums.first().isEmpty()) return null
            return nums.map { it.toIntOrNull() ?: 0 }
        }
        val x = parts(a) ?: return null
        val y = parts(b) ?: return null
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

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
        val expected = "https://github.com/" + spec.releaseRepo + "/releases/download/"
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
