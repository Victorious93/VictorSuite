/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.controls.Control
import android.service.controls.ControlsProviderService
import android.service.controls.DeviceTypes
import android.service.controls.actions.CommandAction
import android.service.controls.actions.ControlAction
import android.service.controls.templates.StatelessTemplate
import android.graphics.drawable.Icon
import androidx.annotation.RequiresApi
import com.termux.R
import com.termux.shared.termux.TermuxConstants
import java.io.File
import java.util.concurrent.Flow
import java.util.function.Consumer

/**
 * Android 11+ Device Controls for ~/.shortcuts. Compile-time API 30; the service
 * is only useful on devices running Android 11 or later (VictorSuite minSdk is 23).
 * Implemented with [Flow] so we do not pull in RxJava.
 */
@RequiresApi(Build.VERSION_CODES.R)
class WidgetControlsService : ControlsProviderService() {

    override fun createPublisherForAllAvailable(): Flow.Publisher<Control> {
        val controls = shortcutFiles().map { selectable(it) }
        return listPublisher(controls)
    }

    override fun createPublisherFor(controlIds: List<String>): Flow.Publisher<Control> {
        val controls = controlIds.map { id ->
            val file = File(id)
            val canonical = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
            if (!file.isFile || !ShortcutCatalog.isAllowedScriptPath(canonical)) {
                invalid(file)
            } else {
                valid(file)
            }
        }
        return listPublisher(controls)
    }

    override fun performControlAction(controlId: String, action: ControlAction, consumer: Consumer<Int>) {
        consumer.accept(ControlAction.RESPONSE_OK)
        if (action is CommandAction) {
            val file = File(controlId)
            val canonical = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
            if (file.isFile && ShortcutCatalog.isAllowedScriptPath(canonical)) {
                val intent = Intent(this, ControlExecutorReceiver::class.java)
                intent.putExtra(WidgetToken.EXTRA_TOKEN, WidgetToken.get(this))
                intent.data = android.net.Uri.Builder()
                    .scheme(com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_SERVICE.URI_SCHEME_SERVICE_EXECUTE)
                    .path(canonical)
                    .build()
                sendBroadcast(intent)
            }
        }
    }

    private fun shortcutFiles(): List<File> {
        TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR.mkdirs()
        return ShortcutCatalog.enumerate(TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR, sorted = true)
            .map { File(it.path) }
    }

    private fun selectable(file: File): Control {
        return Control.StatelessBuilder(file.absolutePath, noopPending())
            .setTitle(file.name)
            .setSubtitle(file.parentFile?.name ?: "")
            .setCustomIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setDeviceType(DeviceTypes.TYPE_UNKNOWN)
            .build()
    }

    private fun valid(file: File): Control {
        return Control.StatefulBuilder(file.absolutePath, noopPending())
            .setTitle(file.name)
            .setSubtitle(file.parentFile?.name ?: "")
            .setCustomIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setControlTemplate(StatelessTemplate("vs-widget"))
            .setDeviceType(DeviceTypes.TYPE_UNKNOWN)
            .setStatus(Control.STATUS_OK)
            .build()
    }

    private fun invalid(file: File): Control {
        return Control.StatefulBuilder(file.absolutePath, noopPending())
            .setTitle(file.name)
            .setSubtitle(file.parentFile?.name ?: "")
            .setCustomIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setDeviceType(DeviceTypes.TYPE_UNKNOWN)
            .setStatus(Control.STATUS_NOT_FOUND)
            .build()
    }

    private fun noopPending(): PendingIntent {
        var flags = PendingIntent.FLAG_IMMUTABLE
        if (Build.VERSION.SDK_INT < 23) flags = 0
        return PendingIntent.getActivity(this, 1, Intent(), flags)
    }

    private fun listPublisher(controls: List<Control>): Flow.Publisher<Control> {
        return Flow.Publisher { subscriber ->
            subscriber.onSubscribe(object : Flow.Subscription {
                override fun request(n: Long) {
                    for (control in controls) subscriber.onNext(control)
                    subscriber.onComplete()
                }
                override fun cancel() {}
            })
        }
    }
}
