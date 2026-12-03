/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Runs a Device Controls command without opening an activity. */
class ControlExecutorReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        WidgetExecutor.handleShortcutIntent(context, intent, LOG_TAG)
    }

    companion object {
        private const val LOG_TAG = "ControlExecutorReceiver"
    }
}
