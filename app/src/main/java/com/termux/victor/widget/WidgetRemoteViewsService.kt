/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.termux.R
import com.termux.shared.termux.TermuxConstants

class WidgetRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        return Factory(applicationContext, id)
    }

    class Factory(private val context: android.content.Context, private val appWidgetId: Int) : RemoteViewsFactory {
        private val files = ArrayList<ShortcutFile>()

        override fun onCreate() {}

        override fun onDestroy() {
            files.clear()
        }

        override fun getCount(): Int = files.size

        override fun getViewAt(position: Int): RemoteViews {
            val file = files[position]
            val views = RemoteViews(context.packageName, R.layout.vs_widget_item)
            views.setTextViewText(R.id.vs_widget_item, file.label)
            val fill = Intent().putExtra(WidgetContract.EXTRA_FILE_CLICKED, file.path)
            views.setOnClickFillInIntent(R.id.vs_widget_item_layout, fill)
            return views
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = true

        override fun onDataSetChanged() {
            files.clear()
            TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR.mkdirs()
            files.addAll(ShortcutCatalog.enumerate(TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR, sorted = true))
        }
    }
}
