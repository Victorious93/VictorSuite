/*
 * VictorSuite boot runner. Port of Victorious93/VictorBoot (a fork of termux/termux-boot),
 * Copyright (C) the Termux:Boot authors and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */
package com.termux.victor.boot

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.termux.shared.termux.TermuxConstants
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_SERVICE

/** Hands one boot script to TermuxService (in this same app) to run in the background. */
class BootJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val path = params.extras.getString(SCRIPT_FILE_PATH)
        if (path == null || !BootSettings.isEnabled(this)) return false
        Log.i(TAG, "Executing job ${params.jobId}.")
        val uri = Uri.Builder().scheme("${TermuxConstants.TERMUX_PACKAGE_NAME}.file").path(path).build()
        val intent = Intent(TERMUX_SERVICE.ACTION_SERVICE_EXECUTE, uri)
        intent.setClassName(this, TermuxConstants.TERMUX_APP.TERMUX_SERVICE_NAME)
        intent.putExtra(TERMUX_SERVICE.EXTRA_BACKGROUND, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) applicationContext.startForegroundService(intent)
        else applicationContext.startService(intent)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean {
        Log.i(TAG, "Execution of job ${params.jobId} has been cancelled.")
        return false
    }

    companion object {
        const val SCRIPT_FILE_PATH = "com.termux.victor.boot.script_path"
        private const val TAG = "termux"
    }
}
