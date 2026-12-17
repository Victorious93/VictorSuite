package com.termux.gui

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentName

// VictorSuite modify {@
// Upstream App extended Application and was the Termux:GUI app's Application class. Built into VictorSuite,
// the host Application is attached by TermuxGuiEmbed instead. The upstream default uncaught exception handler
// (print and carry on) is not installed, because it would hide crashes in the whole VictorSuite process.
/**
 * Makes the Application object globally available enable the handler Threads to register Activity Lifecycle listeners.
 * Also cleans up any leftover Tasks stacks from e.g. a crash.
 */
class App private constructor() {
    companion object {
        @Volatile
        var APP: Application? = null

        fun attach(app: Application) {
            APP = app
        }

        /** Clean up any old Termux:GUI task stacks, as upstream App.onCreate did. */
        fun cleanupTasks(app: Application) {
            app.getSystemService(ActivityManager::class.java)?.let {
                for (t in it.appTasks) {
                    val c = t.taskInfo.baseIntent.component
                    if (c == ComponentName(app, GUIActivity::class.java) ||
                            c == ComponentName(app, GUIActivityDialog::class.java) ||
                            c == ComponentName(app, GUIActivityLockscreen::class.java))
                        t.finishAndRemoveTask()
                }
            }
        }
    }
}
// @}
