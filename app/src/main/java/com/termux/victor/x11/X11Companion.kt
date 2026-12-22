package com.termux.victor.x11

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * VictorSuite's X11 now runs in the separate X11 app ([X11Loader.X11_PACKAGE]: VictorX11's sharedUid build,
 * or upstream Termux:X11), replacing the prebuilt embedded library (docs/TESSERA_PLAN.md, T2a).
 * Nothing here starts the X server; `termux-x11 :0` in the terminal does that through [X11Loader].
 */
object X11Companion {
    const val PACKAGE = X11Loader.X11_PACKAGE

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Opens the X11 display window; false when the app isn't installed or refused to start. */
    fun openDisplay(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Opens the X11 app's own preferences screen. */
    fun openPreferences(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN)
            .setComponent(ComponentName(PACKAGE, "$PACKAGE.LoriePreferences"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
