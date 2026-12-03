/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.app.Activity
import android.os.Bundle

/** Pinned and static shortcuts can only launch an activity, not a service. */
class LaunchShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WidgetExecutor.handleShortcutIntent(this, intent, LOG_TAG)
        finish()
    }

    companion object {
        private const val LOG_TAG = "LaunchShortcutActivity"
    }
}
