/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

/** Intent actions for the in-app widget. Distinct from com.termux.widget so the standalone APK is not involved. */
object WidgetContract {
    const val ACTION_ITEM_CLICKED = "com.termux.victor.widget.ACTION_WIDGET_ITEM_CLICKED"
    const val ACTION_REFRESH = "com.termux.victor.widget.ACTION_REFRESH_WIDGET"
    const val EXTRA_FILE_CLICKED = "com.termux.victor.widget.EXTRA_FILE_CLICKED"
}
