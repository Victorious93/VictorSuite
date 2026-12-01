package com.termux.victor.styling

import com.termux.shared.termux.TermuxConstants
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Writes `colors.properties` or `font.ttf` under `~/.termux/`, matching
 * Termux:Styling / VictorStyling semantics (write via a sibling temp file,
 * follow symlink, fix permissions). File I/O is here so tests can use a
 * temp directory without Android's AtomicFile.
 */
object StyleWriter {

    const val COLORS_FILE = "colors.properties"
    const val FONT_FILE = "font.ttf"

    fun termuxDirFromHome(homeDir: File): File = File(homeDir, ".termux")

    /** Production home: `/data/data/com.termux/files/home`. */
    fun defaultHomeDir(): File = File(TermuxConstants.TERMUX_HOME_DIR_PATH)

    fun destination(termuxDir: File, colors: Boolean): File =
        File(termuxDir, if (colors) COLORS_FILE else FONT_FILE)

    fun payload(entry: StyleCatalog.Entry, colors: Boolean, assetBytes: ByteArray?): ByteArray {
        return when {
            entry.isDefault && colors ->
                StyleCatalog.DEFAULT_COLOR_MARKER.toByteArray(StandardCharsets.UTF_8)
            entry.isDefault && !colors -> ByteArray(0)
            assetBytes != null -> assetBytes
            else -> throw IllegalArgumentException("No bytes for " + entry.fileName)
        }
    }

    /** @return the written file (canonical, symlink followed) */
    fun write(termuxDir: File, entry: StyleCatalog.Entry, colors: Boolean, assetBytes: ByteArray?): File {
        if (!(termuxDir.isDirectory || termuxDir.mkdirs())) {
            throw IllegalStateException("Cannot create termux dir=" + termuxDir.absolutePath)
        }
        val destinationFile = File(termuxDir, if (colors) COLORS_FILE else FONT_FILE).canonicalFile
        destinationFile.setWritable(true)
        destinationFile.parentFile?.setWritable(true)
        destinationFile.parentFile?.setExecutable(true)

        val bytes = payload(entry, colors, assetBytes)
        val tmp = File(destinationFile.parentFile, destinationFile.name + ".tmp")
        tmp.outputStream().use { it.write(bytes) }
        if (destinationFile.exists() && !destinationFile.delete()) {
            tmp.delete()
            throw IllegalStateException("Cannot replace " + destinationFile.absolutePath)
        }
        if (!tmp.renameTo(destinationFile)) {
            tmp.inputStream().use { input ->
                destinationFile.outputStream().use { input.copyTo(it) }
            }
            tmp.delete()
        }
        return destinationFile
    }
}
