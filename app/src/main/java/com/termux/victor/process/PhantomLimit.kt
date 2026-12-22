// Copyright (C) 2026 Daryan Kamaran Karim
// Modified for VictorSuite by Victorious93, 2026: split into pure helpers for unit tests,
// SDK level passed in, restore command list exposed.
// Originally from Tessera (https://github.com/daryan044/tessera-linux),
// app/src/main/java/com/daryan/tessera/container/PhantomLimit.kt at release 0.9.0.
// SPDX-License-Identifier: GPL-3.0-or-later

package com.termux.victor.process

import android.content.Context
import android.os.Build
import android.provider.Settings
import java.util.concurrent.TimeUnit

/**
 * Android 12+ kills apps whose child processes number more than 32 ("phantom processes"),
 * which a Linux session with a desktop app easily reaches. Android 14 added a global setting to
 * turn the monitor off; 12 and 13 only have the activity_manager device_config limit.
 *
 * Nothing here runs on its own: [lift] and [restore] go through su only when the user taps them
 * in Settings, and [state] never calls su.
 */
object PhantomLimit {
    const val SETTING = "settings_enable_monitor_phantom_procs"
    const val UNLIMITED = 2147483647
    private const val LIFTED_AT_LEAST = 1000L

    enum class State { NOT_LIMITED, LIFTED, LIMITED, UNKNOWN_WITHOUT_ROOT }

    /** What lifts it, run once from adb (no root) or through su. */
    fun commands(sdk: Int = Build.VERSION.SDK_INT): List<String> = buildList {
        if (sdk >= 34) add("settings put global $SETTING false")
        add("/system/bin/device_config set_sync_disabled_for_tests persistent")
        add("/system/bin/device_config put activity_manager max_phantom_processes $UNLIMITED")
    }

    /** What puts Android's own limit back. */
    fun restoreCommands(sdk: Int = Build.VERSION.SDK_INT): List<String> = buildList {
        add("/system/bin/device_config delete activity_manager max_phantom_processes")
        add("/system/bin/device_config set_sync_disabled_for_tests none")
        if (sdk >= 34) add("settings put global $SETTING true")
    }

    /** One line to paste into a computer's terminal; needs no root. */
    fun adbCommand(sdk: Int = Build.VERSION.SDK_INT): String =
        "adb shell \"" + commands(sdk).joinToString("; ") + "\""

    /**
     * What can be told without root. [globalSetting] is Settings.Global's value for [SETTING]
     * (null when unset). On Android 12 and 13 the limit lives in device_config, which an app
     * can't read without root, so that case is [State.UNKNOWN_WITHOUT_ROOT].
     */
    fun stateWithoutRoot(sdk: Int, globalSetting: String?): State = when {
        sdk < 31 -> State.NOT_LIMITED
        sdk >= 34 && globalSetting == "false" -> State.LIFTED
        sdk >= 34 -> State.LIMITED
        else -> State.UNKNOWN_WITHOUT_ROOT
    }

    /** Reads `device_config get activity_manager max_phantom_processes` output; null if unreadable. */
    fun liftedFromLimitOutput(output: String?): Boolean? =
        output?.trim()?.toLongOrNull()?.let { it >= LIFTED_AT_LEAST }

    fun state(context: Context): State = stateWithoutRoot(
        Build.VERSION.SDK_INT,
        Settings.Global.getString(context.contentResolver, SETTING),
    )

    /** Asks su once whether the device_config limit is lifted; null when su refused or failed. */
    fun liftedWithRoot(su: String = "su"): Boolean? =
        liftedFromLimitOutput(runSu(su, "/system/bin/device_config get activity_manager max_phantom_processes"))

    /** Lifts the limit through [su]; true when it worked. */
    fun lift(su: String = "su"): Boolean = runSu(su, commands().joinToString("; ")) != null

    /** Puts Android's limit back through [su]; true when it worked. */
    fun restore(su: String = "su"): Boolean = runSu(su, restoreCommands().joinToString("; ")) != null

    /** [command]'s output, or null when it failed, timed out or su was refused. */
    private fun runSu(su: String, command: String): String? = runCatching {
        val p = ProcessBuilder(su, "-c", command).redirectErrorStream(true).start()
        p.outputStream.close()
        val out = StringBuilder()
        val reader = Thread { runCatching { out.append(p.inputStream.bufferedReader().readText()) } }
        reader.start()
        if (!p.waitFor(20, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            null
        } else {
            reader.join(2_000)
            out.toString().takeIf { p.exitValue() == 0 }
        }
    }.getOrNull()
}
