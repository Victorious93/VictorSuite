package com.termux.victor.styling

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Properties

class StyleCatalogTest {

    @Test
    fun colorListPutsNeonFirstThenDefaultThenSortedRest() {
        val entries = StyleCatalog.colorEntries(
            listOf(
                "Solarized-Dark.properties",
                "Victorious-Neon.properties",
                "Ayu.properties",
                "readme.txt",
            )
        )
        assertEquals(
            listOf("Victorious Neon", "Default (built-in colours)", "Ayu", "Solarized Dark"),
            entries.map { it.displayName },
        )
        assertTrue(entries[0].isNeon)
        assertTrue(entries[1].isDefault)
        assertEquals(StyleCatalog.DEFAULT_FILENAME, entries[1].fileName)
        assertEquals(StyleCatalog.NEON_FILENAME, entries[0].fileName)
    }

    @Test
    fun fontListPutsDefaultFirstThenSortedNames() {
        val entries = StyleCatalog.fontEntries(
            listOf("Source-Code-Pro.ttf", "Hack.ttf", "Hack.txt")
        )
        assertEquals(
            listOf("Default (built-in font)", "Hack", "Source Code Pro"),
            entries.map { it.displayName },
        )
        assertTrue(entries[0].isDefault)
    }

    @Test
    fun displayNameAndLicensePaths() {
        assertEquals("Fira Code", StyleCatalog.displayNameFor("Fira-Code.ttf"))
        assertEquals("Victorious Neon", StyleCatalog.displayNameFor("Victorious-Neon.properties"))
        val neon = StyleCatalog.Entry(StyleCatalog.NEON_FILENAME, "Victorious Neon", isNeon = true)
        assertEquals("styling/colors/Victorious-Neon.properties", StyleCatalog.assetPath(neon, true))
        assertEquals("styling/colors/Victorious-Neon.txt", StyleCatalog.licenseAssetPath(neon, true))
        val default = StyleCatalog.Entry(StyleCatalog.DEFAULT_FILENAME, "Default", isDefault = true)
        assertEquals(null, StyleCatalog.licenseAssetPath(default, true))
    }
}

class StyleWriterTest {

    @Test
    fun defaultColorWritesUpstreamMarkerAndNamedCopiesBytes() {
        val dir = File.createTempFile("vs-style", "dir").also {
            it.delete()
            assertTrue(it.mkdirs())
        }
        try {
            val default = StyleCatalog.Entry(StyleCatalog.DEFAULT_FILENAME, "Default", isDefault = true)
            val written = StyleWriter.write(dir, default, colors = true, assetBytes = null)
            assertEquals(File(dir, "colors.properties").canonicalFile, written)
            assertEquals(StyleCatalog.DEFAULT_COLOR_MARKER, written.readText())

            val named = StyleCatalog.Entry("Victorious-Neon.properties", "Victorious Neon", isNeon = true)
            val payload = "background=#0B0F1A\n".toByteArray()
            StyleWriter.write(dir, named, colors = true, assetBytes = payload)
            assertEquals("background=#0B0F1A\n", File(dir, "colors.properties").readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun defaultFontWritesEmptyMarkerAndNamedWritesTtfBytes() {
        val dir = File.createTempFile("vs-style-font", "dir").also {
            it.delete()
            assertTrue(it.mkdirs())
        }
        try {
            val default = StyleCatalog.Entry(StyleCatalog.DEFAULT_FILENAME, "Default", isDefault = true)
            val written = StyleWriter.write(dir, default, colors = false, assetBytes = null)
            assertEquals(File(dir, "font.ttf").canonicalFile, written)
            assertEquals(0, written.length())

            val named = StyleCatalog.Entry("Hack.ttf", "Hack")
            StyleWriter.write(dir, named, colors = false, assetBytes = byteArrayOf(0, 1, 2, 3))
            assertEquals(listOf<Byte>(0, 1, 2, 3), File(dir, "font.ttf").readBytes().toList())
        } finally {
            dir.deleteRecursively()
        }
    }
}

class StyleAssetsTest {

    private fun stylingRoot(): File {
        val candidates = listOf(
            File("src/main/assets/styling"),
            File("app/src/main/assets/styling"),
            File("../app/src/main/assets/styling"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: throw AssertionError("styling assets not found from cwd=" + File(".").canonicalPath)
    }

    @Test
    fun neonSchemeHasRequiredKeysAndExactBrandColors() {
        val file = File(stylingRoot(), "colors/Victorious-Neon.properties")
        assertTrue("missing " + file.absolutePath, file.isFile)
        val props = Properties()
        file.inputStream().use { props.load(it) }
        assertEquals("#0B0F1A", props.getProperty("background"))
        assertEquals("#00E5FF", props.getProperty("color6"))
        assertEquals("#FF2BD6", props.getProperty("color5"))
        assertEquals("#00E5FF", props.getProperty("cursor"))
        for (i in 0..15) {
            assertFalse(props.getProperty("color$i").isNullOrBlank())
        }
        assertFalse(props.getProperty("foreground").isNullOrBlank())
    }

    @Test
    fun everyBundledFontHasALicenseSidecarAndOnlyTheSixChosenFontsArePresent() {
        val fonts = File(stylingRoot(), "fonts")
        val ttf = fonts.listFiles { _, name -> name.endsWith(".ttf") }?.map { it.name }?.toSet() ?: emptySet()
        val expected = setOf(
            "CascadiaCode.ttf",
            "Fira-Code.ttf",
            "Hack.ttf",
            "JetBrains-Mono.ttf",
            "Source-Code-Pro.ttf",
            "Ubuntu-Mono.ttf",
        )
        assertEquals(expected, ttf)
        for (name in ttf) {
            val txt = File(fonts, name.removeSuffix(".ttf") + ".txt")
            assertTrue("missing licence sidecar for $name", txt.isFile && txt.length() > 0)
        }
        assertFalse(File(fonts, "Meslo.ttf").exists())
        assertFalse(File(fonts, "Victor-Mono.ttf").exists())
        assertFalse(File(fonts, "Iosevka.ttf").exists())
    }

    @Test
    fun colorListFromAssetsStartsWithNeon() {
        val names = File(stylingRoot(), "colors").list()?.toList() ?: emptyList()
        val entries = StyleCatalog.colorEntries(names)
        assertTrue(entries.size > 3)
        assertEquals(StyleCatalog.NEON_FILENAME, entries[0].fileName)
        assertTrue(entries[0].isNeon)
        assertTrue(entries[1].isDefault)
        assertTrue(names.contains("Victorious-Neon.properties"))
    }
}

class StyleCatalogCompanionTest {

    @Test
    fun stylingIsBuiltInAndTakesPrecedence() {
        val styling = com.termux.victor.companions.CompanionCatalog.byId("styling")
        requireNotNull(styling)
        assertTrue(styling.builtIn)
        assertTrue(styling.inAppTakesPrecedence)
        assertTrue(styling.summary.contains("Built into VictorSuite"))
        assertFalse(styling.summary.contains("if standalone", ignoreCase = true))
        val boot = com.termux.victor.companions.CompanionCatalog.byId("boot")
        requireNotNull(boot)
        assertFalse(boot.inAppTakesPrecedence)
    }
}
