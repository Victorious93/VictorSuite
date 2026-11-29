package com.termux.victor.utils

import android.content.Context
import com.termux.victor.url.FileUrl
import java.io.File

/**
 * One-time upgrade step for installs made before the "xinhao" names were replaced.
 * Each step is idempotent and swallows its own errors, so a failure can never stop the app starting.
 */
object LegacyNameMigration {
    private const val OLD_PREFS = "xinhao"
    private const val NEW_PREFS = "victorsuite"
    private const val OLD_HISTORY = ".xinhao_history"
    private const val NEW_HISTORY = ".victorsuite_history"
    private const val OLD_INFO = "xinhao_system.infoJson"
    private const val NEW_INFO = "victorsuite_system.infoJson"

    @JvmStatic
    fun run(context: Context) {
        try { migratePrefs(context) } catch (e: Exception) { e.printStackTrace() }
        try { migrateHistory(File(FileUrl.mainHomeUrl)) } catch (e: Exception) { e.printStackTrace() }
        try { migrateInfoJson(File(FileUrl.mainFilesUrl).parentFile) } catch (e: Exception) { e.printStackTrace() }
        try { removeOldLink(File(FileUrl.mainHomeUrl)) } catch (e: Exception) { e.printStackTrace() }
    }

    /** Copies the old settings file into the new one (only if the new one is empty), then clears the old. */
    internal fun migratePrefs(context: Context) {
        val old = context.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE)
        val new = context.getSharedPreferences(NEW_PREFS, Context.MODE_PRIVATE)
        val all = old.all
        if (all.isEmpty() || new.all.isNotEmpty()) return
        val edit = new.edit()
        for ((k, v) in all) {
            when (v) {
                is String -> edit.putString(k, v)
                is Boolean -> edit.putBoolean(k, v)
                is Int -> edit.putInt(k, v)
                is Long -> edit.putLong(k, v)
                is Float -> edit.putFloat(k, v)
                is Set<*> -> edit.putStringSet(k, v.filterIsInstance<String>().toSet())
            }
        }
        if (edit.commit()) old.edit().clear().commit()
    }

    /** Renames ~/.xinhao_history and fixes the paths the shell startup files point at. */
    internal fun migrateHistory(home: File) {
        val old = File(home, OLD_HISTORY)
        val new = File(home, NEW_HISTORY)
        if (old.isDirectory && !new.exists()) old.renameTo(new)
        val files = listOf(
            File(new, "start_command.sh"),
            File(home.parentFile, "usr/etc/bash.bashrc"),
        )
        for (f in files) {
            if (!f.isFile) continue
            val text = f.readText()
            if (text.contains(OLD_HISTORY)) f.writeText(text.replace(OLD_HISTORY, NEW_HISTORY))
        }
    }

    /** Renames the per-system marker file in every files* directory under /data/data/com.termux. */
    internal fun migrateInfoJson(dataRoot: File?) {
        val dirs = dataRoot?.listFiles() ?: return
        for (d in dirs) {
            if (!d.isDirectory || !d.name.startsWith("files")) continue
            val old = File(d, OLD_INFO)
            val new = File(d, NEW_INFO)
            if (old.isFile && !new.exists()) old.renameTo(new)
        }
    }

    /** ~/ztlink/xinhao pointed at the old shared folder; drop it so the new link can be created. */
    internal fun removeOldLink(home: File) {
        val link = File(home, "ztlink/xinhao")
        if (java.nio.file.Files.isSymbolicLink(link.toPath())) link.delete()
    }
}
