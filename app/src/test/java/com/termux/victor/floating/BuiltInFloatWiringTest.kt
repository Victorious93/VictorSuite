package com.termux.victor.floating

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Source-level checks for the built-in floating terminal vendored from VictorFloat: nothing new is
 * exported, no permission is added, the drawer entry opens it, and it never needs the standalone
 * com.termux.window package.
 */
class BuiltInFloatWiringTest {
    private fun file(path: String) = File("../$path").let { if (it.exists()) it else File(path) }
    private fun text(path: String) = file(path).readText()

    private val manifest get() = text("app/src/main/AndroidManifest.xml")
    private val sources: List<File>
        get() = file("app/src/main/java/com/termux/victor/floating").listFiles { f -> f.extension == "java" }!!.toList()

    private fun componentTag(name: String): String {
        val match = Regex("<(activity|service)\\s+android:name=\"\\.victor\\.floating\\.$name\"[^>]*/>", RegexOption.DOT_MATCHES_ALL)
            .find(manifest)
        assertTrue("$name not declared", match != null)
        return match!!.value
    }

    @Test
    fun componentsAreDeclaredAndNotExported() {
        for (name in listOf("FloatLauncherActivity", "TermuxFloatPermissionActivity", "TermuxFloatService")) {
            val tag = componentTag(name)
            assertTrue("$name must be exported=false", tag.contains("android:exported=\"false\""))
            assertFalse("$name must have no intent filter", tag.contains("intent-filter"))
        }
    }

    @Test
    fun overlayPermissionWasAlreadyDeclaredOnce() {
        assertEquals(1, Regex("android\\.permission\\.SYSTEM_ALERT_WINDOW").findAll(manifest).count())
    }

    @Test
    fun drawerEntryOpensTheBuiltInWindow() {
        val click = text("app/src/main/java/com/termux/victor/config/mainmenu/config/FloatWindowsClickConfig.java")
        assertTrue(click.contains("com.termux.victor.floating.FloatLauncherActivity"))
        assertFalse(click.contains("setAction(\"com.zero_float.action.ENTER\")"))
        for (lang in listOf("en", "cn")) {
            assertTrue(lang, text("app/src/main/assets/mainmenu/$lang/zt_menu_config.xml")
                .contains("java:com.termux.victor.config.mainmenu.config.FloatWindowsClickConfig"))
        }
    }

    @Test
    fun neverNeedsTheStandalonePackage() {
        for (source in sources) {
            val code = source.readText()
            assertFalse(source.name, code.contains("package com.termux.window"))
            assertFalse(source.name, code.contains("TermuxFloatAppSharedPreferences.build(getContext()"))
            assertFalse(source.name, code.contains("TermuxFloatApplication"))
        }
        assertTrue(text("app/src/main/java/com/termux/victor/floating/TermuxFloatView.java")
            .contains("TermuxFloatAppSharedPreferences.buildForThisApp(getContext())"))
        assertTrue(text("termux-shared/src/main/java/com/termux/shared/termux/settings/preferences/TermuxFloatAppSharedPreferences.java")
            .contains("public static TermuxFloatAppSharedPreferences buildForThisApp("))
    }

    @Test
    fun layoutUsesTheVendoredViewAndPrefixedIds() {
        val layout = text("app/src/main/res/layout/victor_float_window.xml")
        assertTrue(layout.contains("<com.termux.victor.floating.TermuxFloatView"))
        for (id in listOf("victor_float_window_controls", "victor_float_minimize_button", "victor_float_exit_button", "victor_float_terminal_view")) {
            assertTrue(id, layout.contains("@+id/$id"))
        }
    }

    @Test
    fun everyStringHasAChineseTranslation() {
        val names = Regex("<string name=\"(victor_float_[a-z_]+)\"").findAll(text("app/src/main/res/values/strings.xml")).map { it.groupValues[1] }.toSet()
        val zh = Regex("<string name=\"(victor_float_[a-z_]+)\"").findAll(text("app/src/main/res/values-zh-rCN/strings.xml")).map { it.groupValues[1] }.toSet()
        assertTrue(names.isNotEmpty())
        assertEquals(names, zh)
    }

    @Test
    fun everyVendoredFileNamesItsSource() {
        for (source in sources) {
            assertTrue(source.name, source.readText().lineSequence().first().contains("VictorFloat"))
        }
    }
}
