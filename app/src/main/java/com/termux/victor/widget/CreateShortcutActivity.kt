/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import android.content.Intent
import android.content.pm.ShortcutManager
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.termux.R
import com.termux.shared.logger.Logger
import com.termux.shared.termux.TermuxConstants
import java.io.File

class CreateShortcutActivity : AppCompatActivity() {

    private lateinit var listView: ListView
    private var currentDirectory: File = TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR
    private var currentFiles: Array<File> = emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.vs_widget_create_shortcut)
        listView = findViewById(R.id.vs_widget_shortcut_list)
        supportActionBar?.setTitle(R.string.vs_widget_create_title)
    }

    override fun onResume() {
        super.onResume()
        TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR.mkdirs()
        updateList(TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR)
        listView.setOnItemClickListener { _, _, position, _ ->
            val clicked = currentFiles[position]
            if (clicked.isDirectory) {
                updateList(clicked)
            } else {
                createShortcut(clicked)
                finish()
            }
        }
    }

    private fun updateList(directory: File) {
        currentDirectory = directory
        val listed = directory.listFiles()?.filter { file ->
            val canonical = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
            val parent = try { file.parentFile?.canonicalPath ?: "" } catch (_: Exception) { file.parent ?: "" }
            ShortcutCatalog.acceptListing(file.name, canonical, parent, file.exists())
        }?.sortedBy { it.name }?.toTypedArray() ?: emptyArray()
        currentFiles = listed

        val isTop = directory.canonicalPath == TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR.canonicalPath
        supportActionBar?.setDisplayHomeAsUpEnabled(!isTop)

        if (isTop && listed.isEmpty()) {
            AlertDialog.Builder(this, R.style.Theme_VictorStyling_Dialog)
                .setMessage(R.string.vs_widget_no_scripts)
                .setOnDismissListener { finish() }
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }

        val values = listed.map { it.name + if (it.isDirectory) "/" else "" }
        listView.adapter = ArrayAdapter(this, R.layout.vs_style_list_item, values)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            updateList(currentDirectory.parentFile ?: currentDirectory)
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun createShortcut(file: File) {
        val shortcut = ShortcutFile(file.absolutePath, file.name)
        try {
            val canPin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                (getSystemService(ShortcutManager::class.java)?.isRequestPinShortcutSupported == true)
            if (canPin) {
                requestPinned(shortcut)
            } else {
                setResult(RESULT_OK, staticShortcutIntent(shortcut))
            }
        } catch (e: Exception) {
            Logger.logErrorAndShowToast(
                this,
                LOG_TAG,
                getString(R.string.vs_widget_create_failed, shortcut.path) + ": " + e.message,
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun requestPinned(shortcut: ShortcutFile) {
        val manager = getSystemService(ShortcutManager::class.java) ?: return
        Logger.showToast(this, getString(R.string.vs_widget_request_pin, shortcut.path), true)
        manager.requestPinShortcut(shortcutInfo(shortcut), null)
    }

    @RequiresApi(Build.VERSION_CODES.N_MR1)
    private fun shortcutInfo(shortcut: ShortcutFile): android.content.pm.ShortcutInfo {
        val builder = android.content.pm.ShortcutInfo.Builder(this, shortcut.path)
            .setIntent(WidgetExecutor.executionIntent(this, shortcut.path))
            .setShortLabel(shortcut.label)
        val icon = WidgetExecutor.iconFile(this, shortcut.path, true)
        if (icon != null) {
            val drawable = Drawable.createFromPath(icon.absolutePath) as? BitmapDrawable
            if (drawable?.bitmap != null) {
                builder.setIcon(android.graphics.drawable.Icon.createWithBitmap(drawable.bitmap))
            } else {
                builder.setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
            }
        } else {
            builder.setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
        }
        return builder.build()
    }

    private fun staticShortcutIntent(shortcut: ShortcutFile): Intent {
        val intent = Intent()
        intent.putExtra(Intent.EXTRA_SHORTCUT_INTENT, WidgetExecutor.executionIntent(this, shortcut.path))
        intent.putExtra(Intent.EXTRA_SHORTCUT_NAME, shortcut.label)
        val icon = WidgetExecutor.iconFile(this, shortcut.path, true)
        if (icon != null) {
            val drawable = Drawable.createFromPath(icon.absolutePath) as? BitmapDrawable
            if (drawable?.bitmap != null) {
                intent.putExtra(Intent.EXTRA_SHORTCUT_ICON, drawable.bitmap)
            } else {
                intent.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource.fromContext(this, R.mipmap.ic_launcher))
            }
        } else {
            intent.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource.fromContext(this, R.mipmap.ic_launcher))
        }
        return intent
    }

    companion object {
        private const val LOG_TAG = "CreateShortcutActivity"
    }
}
