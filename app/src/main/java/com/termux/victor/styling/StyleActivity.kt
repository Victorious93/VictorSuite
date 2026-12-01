package com.termux.victor.styling

import android.content.Intent
import android.os.Bundle
import android.text.SpannableString
import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.termux.R
import com.termux.shared.logger.Logger
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY
import java.io.IOException

/**
 * In-app colour and font picker, ported from Termux:Styling / VictorStyling
 * (GPLv3). Lives in VictorSuite so Style never depends on `com.termux.styling`.
 */
class StyleActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_style)

        val colorButton = findViewById<Button>(R.id.color_spinner)
        val fontButton = findViewById<Button>(R.id.font_spinner)

        val colorEntries = StyleCatalog.colorEntries(assetNames(StyleCatalog.COLORS_DIR))
        val fontEntries = StyleCatalog.fontEntries(assetNames(StyleCatalog.FONTS_DIR))

        bindPicker(colorButton, colorEntries, colors = true)
        bindPicker(fontButton, fontEntries, colors = false)
    }

    private fun assetNames(folder: String): List<String> {
        return try {
            assets.list("${StyleCatalog.ASSET_ROOT}/$folder")?.toList() ?: emptyList()
        } catch (e: IOException) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Cannot list styling assets in $folder", e)
            emptyList()
        }
    }

    private fun bindPicker(button: Button, entries: List<StyleCatalog.Entry>, colors: Boolean) {
        val adapter = ArrayAdapter(this, R.layout.vs_style_list_item, entries.map { it.displayName })
        button.setOnClickListener {
            val dialog = AlertDialog.Builder(this, R.style.Theme_VictorStyling_Dialog)
                .setAdapter(adapter) { _, which -> applyEntry(entries[which], colors) }
                .create()
            dialog.setOnShowListener {
                dialog.listView.setOnItemLongClickListener { _, _, position, _ ->
                    showLicense(entries[position], colors)
                    true
                }
            }
            dialog.show()
        }
    }

    private fun showLicense(entry: StyleCatalog.Entry, colors: Boolean) {
        val path = StyleCatalog.licenseAssetPath(entry, colors)
        if (path == null) {
            Toast.makeText(this, R.string.vs_style_no_license, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            assets.open(path).use { input ->
                val text = SpannableString(input.readBytes().toString(Charsets.UTF_8))
                Linkify.addLinks(text, Linkify.ALL)
                val dialog = AlertDialog.Builder(this, R.style.Theme_VictorStyling_Dialog)
                    .setTitle(entry.displayName)
                    .setMessage(text)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
                (dialog.findViewById<View>(android.R.id.message) as? TextView)
                    ?.movementMethod = LinkMovementMethod.getInstance()
            }
        } catch (e: IOException) {
            Toast.makeText(this, R.string.vs_style_no_license, Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyEntry(entry: StyleCatalog.Entry, colors: Boolean) {
        try {
            val bytes = if (entry.isDefault) {
                null
            } else {
                assets.open(StyleCatalog.assetPath(entry, colors)).use { it.readBytes() }
            }
            val termuxDir = StyleWriter.termuxDirFromHome(StyleWriter.defaultHomeDir())
            StyleWriter.write(termuxDir, entry, colors, bytes)

            val intent = Intent(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE)
            intent.putExtra(
                TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE,
                if (colors) StyleCatalog.RELOAD_COLORS else StyleCatalog.RELOAD_FONT,
            )
            sendBroadcast(intent)
            Toast.makeText(
                this,
                if (colors) R.string.vs_style_applied_colors else R.string.vs_style_applied_font,
                Toast.LENGTH_SHORT,
            ).show()
        } catch (e: Exception) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to write style file", e)
            Toast.makeText(
                this,
                getString(R.string.vs_style_writing_failed) + e.message,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    companion object {
        private const val LOG_TAG = "StyleActivity"
    }
}
