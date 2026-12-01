/*
 * VictorSuite boot runner. Port of Victorious93/VictorBoot (a fork of termux/termux-boot),
 * Copyright (C) the Termux:Boot authors and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */
package com.termux.victor.boot

import android.content.Context

/** Settings for the built-in boot runner (`~/.termux/boot`). On by default. */
object BootSettings {
    private const val PREFS = "victorsuite_boot"
    private const val KEY_ENABLED = "enabled"

    @JvmStatic
    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    @JvmStatic
    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }
}
