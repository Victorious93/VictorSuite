/*
 * VictorSuite boot runner. Port of Victorious93/VictorBoot (a fork of termux/termux-boot),
 * Copyright (C) the Termux:Boot authors and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */
package com.termux.victor.boot

import java.io.File

/** Pure, Android-free helpers so the boot runner can be unit tested on the JVM. */
object BootScripts {
    /** Companion Termux:Boot / VictorBoot package. If it is installed it already runs the scripts. */
    const val COMPANION_PACKAGE = "com.termux.boot"

    /** First job id; one id per script, as in upstream Termux:Boot. */
    const val JOB_ID_BASE = 1000

    /** Regular files in [dir], sorted by name so the order is repeatable. Missing dir gives an empty list. */
    @JvmStatic
    fun collect(dir: File): List<File> =
        (dir.listFiles() ?: emptyArray<File>()).filter { it.isFile }.sortedBy { it.name }

    /** The runner acts only when the toggle is on and the standalone companion is not also doing it. */
    @JvmStatic
    fun shouldRun(enabled: Boolean, companionInstalled: Boolean): Boolean = enabled && !companionInstalled

    /** Make a script readable and executable if the user forgot to. */
    @JvmStatic
    fun ensureReadableAndExecutable(file: File) {
        if (!file.canRead()) file.setReadable(true)
        if (!file.canExecute()) file.setExecutable(true)
    }
}
