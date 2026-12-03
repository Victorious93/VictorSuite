/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.widget.Toast
import com.termux.R
import com.termux.shared.file.FileUtils
import com.termux.shared.logger.Logger
import com.termux.shared.shell.ShellUtils
import com.termux.shared.shell.command.ExecutionCommand
import com.termux.shared.shell.command.ExecutionCommand.Runner
import com.termux.shared.shell.command.result.ResultData
import com.termux.shared.termux.TermuxConstants
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_SERVICE
import com.termux.shared.termux.TermuxUtils
import com.termux.shared.termux.file.TermuxFileUtils
import java.io.File

/**
 * Runs a shortcut script through VictorSuite's own [com.termux.app.TermuxService].
 * Security checks follow Termux:Widget / VictorWidget: token (for shortcut
 * intents), path under the allowed directories, regular readable+executable file.
 */
object WidgetExecutor {
    private const val LOG_TAG = "WidgetExecutor"

    fun handleShortcutIntent(context: Context, intent: Intent?, logTag: String) {
        if (intent == null) return
        val token = intent.getStringExtra(WidgetToken.EXTRA_TOKEN)
        if (!WidgetToken.isValid(context, token)) {
            Logger.logWarn(logTag, "Invalid token for shortcut intent")
            Toast.makeText(context, R.string.vs_widget_bad_token, Toast.LENGTH_LONG).show()
            return
        }
        val path = intent.data?.path
        execute(context, path, logTag)
    }

    fun execute(context: Context, shortcutFilePath: String?, logTag: String = LOG_TAG) {
        val tag = logTag.ifBlank { LOG_TAG }
        val errmsg = TermuxUtils.isTermuxAppAccessible(context)
        if (errmsg != null) {
            Logger.logErrorAndShowToast(context, tag, errmsg)
            return
        }
        if (shortcutFilePath.isNullOrEmpty()) {
            Logger.logErrorAndShowToast(context, tag, context.getString(R.string.vs_widget_error_empty_executable))
            return
        }

        val canonical = FileUtils.getCanonicalPath(shortcutFilePath, null)
        if (!ShortcutCatalog.isAllowedScriptPath(canonical)) {
            val dirs = TermuxFileUtils.getUnExpandedTermuxPaths(ShortcutCatalog.allowedScriptDirectories)
            val message = context.getString(R.string.vs_widget_error_path_not_allowed, dirs.joinToString(", ")) +
                "\n" + context.getString(R.string.vs_widget_msg_absolute_path, canonical)
            Logger.logErrorAndShowToast(context, tag, message)
            return
        }

        val error = FileUtils.validateRegularFileExistenceAndPermissions(
            "executable",
            canonical,
            TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR_PATH,
            FileUtils.APP_EXECUTABLE_FILE_PERMISSIONS,
            true,
            true,
            false,
        )
        if (error != null) {
            error.appendMessage("\n" + context.getString(R.string.vs_widget_msg_absolute_path, canonical))
            val command = ExecutionCommand(-1)
            command.executable = canonical
            command.setStateFailed(error)
            Logger.logErrorAndShowToast(context, tag, ResultData.getErrorsListMinimalString(command.resultData))
            return
        }

        val background = ShortcutCatalog.isBackgroundTask(canonical)
        val runner = if (background) Runner.APP_SHELL.name else Runner.TERMINAL_SESSION.name
        if (background) {
            val toast = Toast.makeText(
                context,
                context.getString(R.string.vs_widget_executing_task, ShellUtils.getExecutableBasename(canonical)),
                Toast.LENGTH_SHORT,
            )
            toast.setGravity(Gravity.TOP, 0, 0)
            toast.show()
        }

        val uri = Uri.Builder()
            .scheme(TERMUX_SERVICE.URI_SCHEME_SERVICE_EXECUTE)
            .path(canonical)
            .build()
        val executionIntent = Intent(TERMUX_SERVICE.ACTION_SERVICE_EXECUTE, uri)
        executionIntent.setClassName(context, TermuxConstants.TERMUX_APP.TERMUX_SERVICE_NAME)
        executionIntent.putExtra(TERMUX_SERVICE.EXTRA_RUNNER, runner)
        executionIntent.putExtra(TERMUX_SERVICE.EXTRA_BACKGROUND, background)
        executionIntent.putExtra(
            TERMUX_SERVICE.EXTRA_PLUGIN_API_HELP,
            context.getString(R.string.vs_widget_plugin_api_help),
        )
        Logger.logDebug(tag, "Executing \"$canonical\" runner=$runner")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(executionIntent)
            } else {
                context.startService(executionIntent)
            }
        } catch (e: Exception) {
            Logger.logErrorAndShowToast(context, tag, "Failed to start TermuxService: " + e.message)
            Logger.logStackTraceWithMessage(tag, "Failed to start TermuxService", e)
        }
    }

    fun executionIntent(context: Context, path: String): Intent {
        val uri = Uri.Builder()
            .scheme(TERMUX_SERVICE.URI_SCHEME_SERVICE_EXECUTE)
            .path(path)
            .build()
        val intent = Intent(context, LaunchShortcutActivity::class.java)
        intent.action = TERMUX_SERVICE.ACTION_SERVICE_EXECUTE
        intent.data = uri
        intent.putExtra(WidgetToken.EXTRA_TOKEN, WidgetToken.get(context))
        return intent
    }

    fun iconFile(context: Context, shortcutPath: String, showToast: Boolean): File? {
        val iconPath = TermuxConstants.TERMUX_SHORTCUT_SCRIPT_ICONS_DIR_PATH +
            "/" + ShellUtils.getExecutableBasename(shortcutPath) + ".png"
        val canonical = FileUtils.getCanonicalPath(iconPath, null)
        val type = FileUtils.getFileType(canonical, true)
        if (type != com.termux.shared.file.filesystem.FileType.REGULAR) {
            if (type != com.termux.shared.file.filesystem.FileType.NO_EXIST) {
                Logger.logErrorAndShowToast(
                    context,
                    LOG_TAG,
                    context.getString(R.string.vs_widget_error_icon_not_regular, type.name) +
                        "\n" + context.getString(R.string.vs_widget_msg_icon_path, canonical),
                )
            }
            return null
        }
        if (!ShortcutCatalog.isAllowedIconPath(canonical)) {
            Logger.logErrorAndShowToast(
                context,
                LOG_TAG,
                context.getString(R.string.vs_widget_error_icon_path_not_allowed) +
                    "\n" + context.getString(R.string.vs_widget_msg_icon_path, canonical),
            )
            return null
        }
        if (showToast) {
            Logger.showToast(context, context.getString(R.string.vs_widget_icon_used, canonical), true)
        }
        return File(canonical)
    }
}
