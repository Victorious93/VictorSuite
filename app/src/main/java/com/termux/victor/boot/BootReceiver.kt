/*
 * VictorSuite boot runner. Port of Victorious93/VictorBoot (a fork of termux/termux-boot),
 * Copyright (C) the Termux:Boot authors and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */
package com.termux.victor.boot

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PersistableBundle
import android.util.Log
import com.termux.shared.termux.TermuxConstants
import java.io.File

/** Schedules every script in `~/.termux/boot` when the device finishes booting. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!BootScripts.shouldRun(BootSettings.isEnabled(context), isCompanionInstalled(context))) {
            Log.i(TAG, "Boot runner skipped (disabled in settings or Termux:Boot companion present)")
            return
        }
        val dir = File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".termux/boot")
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val names = StringBuilder()
        BootScripts.collect(dir).forEachIndexed { index, file ->
            if (names.isNotEmpty()) names.append(", ")
            names.append(file.name)
            BootScripts.ensureReadableAndExecutable(file)
            val extras = PersistableBundle().apply { putString(BootJobService.SCRIPT_FILE_PATH, file.absolutePath) }
            val job = JobInfo.Builder(BootScripts.JOB_ID_BASE + index, ComponentName(context, BootJobService::class.java))
                .setExtras(extras)
                .setOverrideDeadline(3000)
                .build()
            scheduler.schedule(job)
        }
        Log.i(TAG, if (names.isNotEmpty()) "Executed files at boot: $names" else "No files to execute at boot")
    }

    private fun isCompanionInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(BootScripts.COMPANION_PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        const val TAG = "termux"
    }
}
