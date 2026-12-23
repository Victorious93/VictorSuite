package com.termux.victor.x11

import android.system.Os
import com.termux.victor.url.FileUrl
import com.zp.z_file.util.ZFileUUtils
import java.io.File

/**
 * Installs VictorSuite's `termux-x11` and `termux-x11-preference` scripts into $PREFIX/bin. Both run
 * [X11Loader] from VictorSuite's own APK; no loader.apk or native library is copied any more.
 */
object X11Scripts {
    private val SCRIPTS = listOf(
        "x11/termux-x11" to FileUrl.aislePathSh,
        "x11/termux-x11-preference" to FileUrl.aislePreferencePathSh,
    )

    /** Null on success, otherwise the path that could not be written. Runs file IO; call off the UI thread. */
    fun install(): String? {
        for ((asset, path) in SCRIPTS) {
            val file = File(path)
            file.parentFile?.mkdirs()
            if (file.exists() && !file.delete()) return path
            if (!ZFileUUtils.writerFile(asset, file)) return path
            try {
                Os.chmod(file.absolutePath, 0b111_101_101) // 0755
            } catch (e: Exception) {
                return path
            }
        }
        return null
    }
}
