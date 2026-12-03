/*
 * VictorSuite in-app shortcuts widget. Port of Victorious93/VictorWidget
 * (a fork of termux/termux-widget). Copyright (C) the Termux:Widget authors
 * and the Victorious93 authors.
 * Licensed under the GNU General Public License v3.0 only; see LICENSE.md and
 * THIRD_PARTY_NOTICES.md. This program comes with ABSOLUTELY NO WARRANTY.
 */

package com.termux.victor.widget

import com.termux.shared.termux.TermuxConstants
import java.io.File

/**
 * Path policy for the in-app widget, matching Termux:Widget / VictorWidget.
 * Scripts must live under ~/.shortcuts or ~/.termux; icons under ~/.shortcuts/icons
 * or ~/.termux. Hidden names and the icons folder itself are not listed.
 */
object ShortcutCatalog {
    const val MAX_SEARCH_DEPTH = 5

    val allowedScriptDirectories: List<String> = listOf(
        TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR_PATH,
        TermuxConstants.TERMUX_DATA_HOME_DIR_PATH,
    )

    val allowedIconDirectories: List<String> = listOf(
        TermuxConstants.TERMUX_SHORTCUT_SCRIPT_ICONS_DIR_PATH,
        TermuxConstants.TERMUX_DATA_HOME_DIR_PATH,
    )

    fun isPathUnder(canonicalPath: String, directory: String, ensureUnder: Boolean): Boolean {
        val path = canonicalPath.trimEnd('/')
        val dir = directory.trimEnd('/')
        return if (ensureUnder) {
            path != dir && path.startsWith("$dir/")
        } else {
            path == dir || path.startsWith("$dir/")
        }
    }

    fun isAllowedScriptPath(canonicalPath: String): Boolean =
        allowedScriptDirectories.any { isPathUnder(canonicalPath, it, ensureUnder = true) }

    fun isAllowedIconPath(canonicalPath: String): Boolean =
        allowedIconDirectories.any { isPathUnder(canonicalPath, it, ensureUnder = true) }

    /** Background task if the immediate parent directory is named "tasks". */
    fun isBackgroundTask(canonicalPath: String): Boolean {
        val parent = File(canonicalPath).parentFile ?: return false
        return parent.name == TermuxConstants.TERMUX_SHORTCUT_TASKS_SCRIPTS_DIR_BASENAME
    }

    /**
     * Whether a file or directory should appear in the widget / shortcut picker.
     * [exists] should already follow links the way the listing does.
     */
    fun acceptListing(
        name: String,
        canonicalPath: String,
        parentCanonicalPath: String,
        exists: Boolean,
    ): Boolean {
        if (name.startsWith(".")) return false
        if (!exists) return false
        // Directories may equal an allowed root; files must be under one.
        if (!isAllowedScriptPath(canonicalPath) && canonicalPath !in allowedScriptDirectories) {
            return false
        }
        if (parentCanonicalPath == TermuxConstants.TERMUX_SHORTCUT_SCRIPTS_DIR_PATH &&
            name == TermuxConstants.TERMUX_SHORTCUT_SCRIPT_ICONS_DIR_BASENAME
        ) {
            return false
        }
        return true
    }

    fun displayLabel(path: String, depth: Int): String {
        val file = File(path)
        return if (depth > 0 && file.parentFile != null) {
            file.parentFile!!.name + "/" + file.name
        } else {
            file.name
        }
    }

    fun enumerate(dir: File, sorted: Boolean, depth: Int = 0): List<ShortcutFile> {
        if (depth > MAX_SEARCH_DEPTH) return emptyList()
        val current = dir.listFiles() ?: return emptyList()
        val filtered = current.filter { file ->
            val canonical = try {
                file.canonicalPath
            } catch (_: Exception) {
                file.absolutePath
            }
            val parentCanonical = try {
                file.parentFile?.canonicalPath ?: ""
            } catch (_: Exception) {
                file.parent ?: ""
            }
            acceptListing(file.name, canonical, parentCanonical, file.exists())
        }
        val ordered = if (sorted) {
            filtered.sortedWith { lhs, rhs ->
                if (lhs.isDirectory != rhs.isDirectory) {
                    if (lhs.isDirectory) 1 else -1
                } else {
                    NaturalOrderComparator.compare(lhs.name, rhs.name)
                }
            }
        } else {
            filtered
        }
        val out = ArrayList<ShortcutFile>()
        for (file in ordered) {
            if (file.isDirectory) {
                out.addAll(enumerate(file, sorted, depth + 1))
            } else {
                out.add(ShortcutFile(file.absolutePath, displayLabel(file.absolutePath, depth)))
            }
        }
        return out
    }
}

data class ShortcutFile(
    val path: String,
    val label: String,
)
