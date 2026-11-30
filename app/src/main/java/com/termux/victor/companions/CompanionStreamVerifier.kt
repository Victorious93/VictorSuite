package com.termux.victor.companions

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

class CompanionDownloadCancelled : IOException("Download canceled by owner")

/**
 * Pure stream validation: never exposes a partial APK for installation.
 * Callers must keep a private temporary file until this returns successfully.
 */
object CompanionStreamVerifier {
    fun copyAndVerify(
        input: InputStream,
        output: OutputStream,
        expectedSize: Long,
        expectedSha256: String,
        cancelled: () -> Boolean = { false },
        onProgress: (Long) -> Unit = {},
    ): Long {
        require(expectedSize in 1..CompanionReleasePolicy.MAX_APK_SIZE) { "Invalid APK size" }
        require(expectedSha256.matches(Regex("[0-9a-f]{64}"))) { "Invalid APK digest" }
        val sha = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var length = 0L
        while (true) {
            if (cancelled()) throw CompanionDownloadCancelled()
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            length += count
            check(length <= expectedSize) { "APK exceeds declared size" }
            output.write(buffer, 0, count)
            sha.update(buffer, 0, count)
            onProgress(length)
        }
        if (cancelled()) throw CompanionDownloadCancelled()
        check(length == expectedSize) { "APK download is incomplete" }
        val actual = sha.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        check(actual == expectedSha256) { "SHA-256 mismatch" }
        return length
    }
}
