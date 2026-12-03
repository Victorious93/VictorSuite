/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import com.termux.R
import com.termux.shared.file.FileUtils
import com.termux.shared.file.filesystem.FileType
import com.termux.shared.logger.Logger
import com.termux.shared.termux.TermuxUtils

/**
 * Home-screen list widget for scripts in ~/.shortcuts.
 * Port of Termux:Widget / VictorWidget (GPLv3).
 */
class WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        if (appWidgetIds.isEmpty()) return
        for (id in appWidgetIds) {
            updateRemoteViews(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        Logger.logDebug(LOG_TAG, "onReceive(): $action")
        when (action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                if (!TermuxUtils.isTermuxAppAccessible(context).isNullOrEmpty()) {
                    // Still allow the system to create the widget chrome; listing may be empty.
                }
                refresh(context, intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS), true)
            }
            WidgetContract.ACTION_ITEM_CLICKED -> {
                val path = intent.getStringExtra(WidgetContract.EXTRA_FILE_CLICKED)
                if (path.isNullOrEmpty()) return
                if (FileUtils.getFileType(path, true) == FileType.DIRECTORY) return
                WidgetExecutor.execute(context, path, LOG_TAG)
            }
            WidgetContract.ACTION_REFRESH -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val ids = if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    intArrayOf(id)
                } else {
                    AppWidgetManager.getInstance(context)
                        .getAppWidgetIds(ComponentName(context, WidgetProvider::class.java))
                }
                val updated = refresh(context, ids, updateRemoteViews = id == AppWidgetManager.INVALID_APPWIDGET_ID)
                if (updated != null) {
                    Logger.logDebugAndShowToast(
                        context,
                        LOG_TAG,
                        context.getString(R.string.vs_widget_refreshed, updated.toString()),
                    )
                }
            }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private const val LOG_TAG = "VsWidgetProvider"

        fun mutableFlags(): Int {
            var flags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= 31) {
                flags = flags or PendingIntent.FLAG_MUTABLE
            }
            return flags
        }

        @SuppressLint("UnspecifiedImmutableFlag")
        fun updateRemoteViews(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
            val views = RemoteViews(context.packageName, R.layout.vs_widget_layout)
            views.setEmptyView(R.id.vs_widget_list, R.id.vs_widget_empty)
            views.setTextViewText(R.id.vs_widget_empty, context.getString(R.string.vs_widget_no_scripts))

            val serviceIntent = Intent(context, WidgetRemoteViewsService::class.java)
            serviceIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            serviceIntent.data = Uri.parse(serviceIntent.toUri(Intent.URI_INTENT_SCHEME))
            views.setRemoteAdapter(R.id.vs_widget_list, serviceIntent)

            val refreshIntent = Intent(context, WidgetProvider::class.java)
            refreshIntent.action = WidgetContract.ACTION_REFRESH
            refreshIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            refreshIntent.data = Uri.parse(refreshIntent.toUri(Intent.URI_INTENT_SCHEME))
            val refreshPending = PendingIntent.getBroadcast(context, 0, refreshIntent, mutableFlags())
            views.setOnClickPendingIntent(R.id.vs_widget_refresh, refreshPending)

            val clickIntent = Intent(context, WidgetProvider::class.java)
            clickIntent.action = WidgetContract.ACTION_ITEM_CLICKED
            clickIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            clickIntent.data = Uri.parse(clickIntent.toUri(Intent.URI_INTENT_SCHEME))
            val clickPending = PendingIntent.getBroadcast(context, 0, clickIntent, mutableFlags())
            views.setPendingIntentTemplate(R.id.vs_widget_list, clickPending)

            manager.updateAppWidget(appWidgetId, views)
        }

        fun refresh(context: Context, appWidgetIds: IntArray?, updateRemoteViews: Boolean): List<Int>? {
            if (appWidgetIds == null || appWidgetIds.isEmpty()) return null
            val manager = AppWidgetManager.getInstance(context)
            val updated = ArrayList<Int>()
            for (id in appWidgetIds) {
                if (id == AppWidgetManager.INVALID_APPWIDGET_ID) continue
                updated.add(id)
                if (updateRemoteViews) updateRemoteViews(context, manager, id)
                manager.notifyAppWidgetViewDataChanged(id, R.id.vs_widget_list)
            }
            return if (updated.isEmpty()) null else updated
        }

        @JvmStatic
        fun refreshAll(context: Context) {
            val intent = Intent(WidgetContract.ACTION_REFRESH)
            intent.setClass(context, WidgetProvider::class.java)
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            try {
                context.sendBroadcast(intent)
            } catch (e: Exception) {
                Logger.logStackTraceWithMessage(LOG_TAG, "Failed to refresh widgets", e)
            }
        }
    }
}
