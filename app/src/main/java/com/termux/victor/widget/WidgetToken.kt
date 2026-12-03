/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.content.Context
import java.util.UUID

/**
 * Token bound into pinned / static shortcuts so only shortcuts created by this
 * in-app widget can run. Stored in VictorSuite's own preferences, not in a
 * com.termux.widget package context (that would fail if the standalone APK is
 * absent, or collide with it if it is installed).
 */
object WidgetToken {
    const val PREFS_NAME = "victor_widget_prefs"
    const val KEY_TOKEN = "token"
    const val EXTRA_TOKEN = "com.termux.victor.widget.EXTRA_TOKEN"

    fun existingOrNew(current: String?): String {
        return if (current.isNullOrEmpty()) UUID.randomUUID().toString() else current
    }

    fun matches(stored: String?, provided: String?): Boolean {
        return !stored.isNullOrEmpty() && stored == provided
    }

    fun get(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = existingOrNew(prefs.getString(KEY_TOKEN, null))
        if (prefs.getString(KEY_TOKEN, null) != next) {
            prefs.edit().putString(KEY_TOKEN, next).apply()
        }
        return next
    }

    fun isValid(context: Context, provided: String?): Boolean = matches(get(context), provided)
}
