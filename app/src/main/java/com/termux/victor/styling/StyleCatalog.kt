package com.termux.victor.styling

/**
 * Names and ordering for the in-app Style picker (derived from Termux:Styling /
 * VictorStyling). Pure logic so unit tests do not need Android.
 */
object StyleCatalog {
    const val ASSET_ROOT = "styling"
    const val COLORS_DIR = "colors"
    const val FONTS_DIR = "fonts"
    const val COLOR_EXT = ".properties"
    const val FONT_EXT = ".ttf"
    const val LICENSE_EXT = ".txt"

    /** Sentinel used by upstream for "leave the built-in theme/font". */
    const val DEFAULT_FILENAME = "Default"

    const val NEON_FILENAME = "Victorious-Neon.properties"
    const val NEON_DISPLAY_NAME = "Victorious Neon"

    const val DEFAULT_COLOR_MARKER = "# Using default color theme."

    const val RELOAD_COLORS = "colors"
    const val RELOAD_FONT = "font"

    data class Entry(
        val fileName: String,
        val displayName: String,
        val isDefault: Boolean = false,
        val isNeon: Boolean = false,
    )

    fun displayNameFor(fileName: String): String {
        if (fileName == DEFAULT_FILENAME) return DEFAULT_FILENAME
        if (fileName.equals(NEON_FILENAME, ignoreCase = true) ||
            fileName.equals("Victorious-Neon", ignoreCase = true)
        ) {
            return NEON_DISPLAY_NAME
        }
        var name = fileName.replace('-', ' ')
        val dot = name.lastIndexOf('.')
        if (dot != -1) name = name.substring(0, dot)
        return capitalizeWords(name)
    }

    fun capitalizeWords(str: String): String {
        var lastWhitespace = true
        val chars = str.toCharArray()
        for (i in chars.indices) {
            if (Character.isLetter(chars[i])) {
                if (lastWhitespace) chars[i] = Character.toUpperCase(chars[i])
                lastWhitespace = false
            } else {
                lastWhitespace = Character.isWhitespace(chars[i])
            }
        }
        return String(chars)
    }

    /**
     * Colour list: Victorious Neon first (the default selection), then the
     * built-in "Default", then the rest in display-name order.
     */
    fun colorEntries(assetNames: Iterable<String>): List<Entry> {
        val named = assetNames
            .filter { it.endsWith(COLOR_EXT) }
            .map { file ->
                Entry(
                    fileName = file,
                    displayName = displayNameFor(file),
                    isNeon = file.equals(NEON_FILENAME, ignoreCase = true),
                )
            }
        val neon = named.filter { it.isNeon }
        val rest = named.filter { !it.isNeon }.sortedBy { it.displayName.lowercase() }
        val default = Entry(
            fileName = DEFAULT_FILENAME,
            displayName = "Default (built-in colours)",
            isDefault = true,
        )
        return neon + listOf(default) + rest
    }

    fun fontEntries(assetNames: Iterable<String>): List<Entry> {
        val default = Entry(
            fileName = DEFAULT_FILENAME,
            displayName = "Default (built-in font)",
            isDefault = true,
        )
        val named = assetNames
            .filter { it.endsWith(FONT_EXT) }
            .map { file -> Entry(fileName = file, displayName = displayNameFor(file)) }
            .sortedBy { it.displayName.lowercase() }
        return listOf(default) + named
    }

    fun licenseAssetPath(entry: Entry, colors: Boolean): String? {
        if (entry.isDefault) return null
        var base = entry.fileName
        val dot = base.lastIndexOf('.')
        if (dot != -1) base = base.substring(0, dot)
        val folder = if (colors) COLORS_DIR else FONTS_DIR
        return "$ASSET_ROOT/$folder/$base$LICENSE_EXT"
    }

    fun assetPath(entry: Entry, colors: Boolean): String {
        val folder = if (colors) COLORS_DIR else FONTS_DIR
        return "$ASSET_ROOT/$folder/${entry.fileName}"
    }
}
