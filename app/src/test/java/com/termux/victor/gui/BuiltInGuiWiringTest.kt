package com.termux.victor.gui

import com.termux.gui.GuiNotificationChannels
import com.termux.gui.TermuxGuiEmbed
import com.termux.shared.shell.am.GuiBroadcastRoute
import com.termux.victor.companions.CompanionCatalog
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Built-in Termux:GUI (termux-gui-lib): routing of client broadcasts, channel namespacing and manifest wiring. */
class GuiBroadcastRouteTest {

    private fun args(vararg a: String) = arrayOf(*a)

    @Test
    fun pythonCAndBashLibraryBroadcastsAreRecognised() {
        // The exact command the termux-gui Python, C and Bash libraries send through termux-am.
        val cmd = args("broadcast", "-n", "com.termux.gui/.GUIReceiver", "--es", "mainSocket", "abc", "--es", "eventSocket", "def")
        assertTrue(GuiBroadcastRoute.targetsStandalone(cmd))
        val out = GuiBroadcastRoute.rewrite(cmd, "com.termux")
        assertArrayEquals(
            args("broadcast", "-n", "com.termux/com.termux.gui.GUIReceiver", "--es", "mainSocket", "abc", "--es", "eventSocket", "def"),
            out
        )
        // The input array is not modified.
        assertEquals("com.termux.gui/.GUIReceiver", cmd[2])
    }

    @Test
    fun protocolDocFormWithUserAndFullClassNameIsRecognised() {
        val cmd = args("broadcast", "--user", "0", "-n", "com.termux.gui/com.termux.gui.GUIReceiver", "--es", "mainSocket", "a")
        assertTrue(GuiBroadcastRoute.targetsStandalone(cmd))
        assertEquals("com.termux/com.termux.gui.GUIReceiver", GuiBroadcastRoute.rewrite(cmd, "com.termux")[4])
    }

    @Test
    fun otherCommandsAndComponentsAreLeftAlone() {
        assertFalse(GuiBroadcastRoute.targetsStandalone(args()))
        assertFalse(GuiBroadcastRoute.targetsStandalone(args("start", "-n", "com.termux.gui/.GUIReceiver")))
        assertFalse(GuiBroadcastRoute.targetsStandalone(args("broadcast", "-n", "com.termux.api/.TermuxApiReceiver")))
        assertFalse(GuiBroadcastRoute.targetsStandalone(args("broadcast", "-n")))
        assertFalse(GuiBroadcastRoute.targetsStandalone(args("broadcast", "-a", "com.termux.gui/.GUIReceiver")))
        assertFalse(GuiBroadcastRoute.targetsStandalone(args("broadcast", "-n", "com.termux.gui/.GUIReceiverX")))
        val start = args("start", "-n", "com.termux/.app.TermuxActivity")
        assertFalse(GuiBroadcastRoute.targetsStandalone(start))
    }

    @Test
    fun amSocketServerAppliesTheRouteBeforeRunning() {
        val src = repoFile("termux-shared", "src", "main", "java", "com", "termux", "shared", "shell", "am", "AmSocketServer.java").readText()
        val apply = src.indexOf("GuiBroadcastRoute.apply(localSocketManager.getContext(), amCommandArray)")
        val run = src.indexOf("runAmCommand(localSocketManager.getContext(), amCommandArray")
        assertTrue("route not applied", apply > 0)
        assertTrue("route must be applied before the command runs", apply < run)
    }
}

class GuiNotificationChannelsTest {
    @Test
    fun scriptChannelsAreNamespaced() {
        assertEquals("termux_gui_script_alerts", GuiNotificationChannels.forScript("alerts"))
        assertTrue(GuiNotificationChannels.isGuiChannel(GuiNotificationChannels.forScript("x")))
        assertTrue(GuiNotificationChannels.isGuiChannel(GuiNotificationChannels.SERVICE))
        // A script asking for the id of an app channel does not get the app channel.
        assertFalse(GuiNotificationChannels.isGuiChannel("termux_notification_channel"))
        assertFalse(GuiNotificationChannels.forScript("termux_notification_channel") == "termux_notification_channel")
    }
}

class BuiltInGuiWiringTest {

    // XML comments removed: the header comment names what was taken out (sharedUserId, launcher).
    private val manifest by lazy {
        repoFile("termux-gui-lib", "src", "main", "AndroidManifest.xml").readText().replace(Regex("<!--[\\s\\S]*?-->"), "")
    }

    private fun componentBlocks(): List<String> =
        Regex("""<(activity|receiver|service)\b[\s\S]*?(/>|</\1>)""").findAll(manifest).map { it.value }.toList()

    @Test
    fun everyComponentStartsDisabledAndBelongsToTheEmbed() {
        val blocks = componentBlocks()
        assertEquals(11, blocks.size)
        for (b in blocks) {
            assertTrue(b, b.contains("android:enabled=\"false\""))
            val name = Regex("""android:name="([^"]+)"""").find(b)!!.groupValues[1]
            assertTrue(name, TermuxGuiEmbed.isGuiComponent(name))
        }
    }

    @Test
    fun onlyTheAppWidgetReceiverIsExported() {
        val exported = componentBlocks().filter { it.contains("android:exported=\"true\"") }
        assertEquals(1, exported.size)
        assertTrue(exported[0].contains("com.termux.gui.GUIWidget"))
        assertFalse(manifest.contains("android.intent.category.LAUNCHER"))
        assertFalse(manifest.contains("sharedUserId"))
    }

    @Test
    fun dialogActivitiesUseTheRenamedAppCompatTheme() {
        // The app's own TermuxAlertDialogStyle is not an AppCompat theme; the GUI dialogs are AppCompatActivity.
        assertFalse(manifest.contains("@style/TermuxAlertDialogStyle"))
        val styles = repoFile("termux-gui-lib", "src", "main", "res", "values", "styles.xml").readText()
        assertTrue(styles.contains("<style name=\"TermuxGuiAlertDialogStyle\" parent=\"Theme.AppCompat.Dialog\">"))
    }

    @Test
    fun receiverRefusesWhileSwitchedOff() {
        val src = repoFile("termux-gui-lib", "src", "main", "java", "com", "termux", "gui", "GUIReceiver.kt").readText()
        val guard = src.indexOf("TermuxGuiEmbed.isEnabled(context)")
        assertTrue(guard > 0)
        assertTrue(guard < src.indexOf("GUIService.requests.add"))
    }

    @Test
    fun embedIsInitialisedByTheApplicationAndOffByDefault() {
        val app = repoFile("app", "src", "main", "java", "com", "termux", "app", "TermuxApplication.java").readText()
        assertTrue(app.contains("TermuxGuiEmbed.init(this);"))
        val embed = repoFile("termux-gui-lib", "src", "main", "java", "com", "termux", "gui", "TermuxGuiEmbed.kt").readText()
        assertTrue(embed.contains("getBoolean(KEY_ENABLED, false)"))
        assertEquals(8, TermuxGuiEmbed.UPSTREAM_VERSION_CODE)
    }

    @Test
    fun noProcessWideHandlersOrAppOnlyApis() {
        val dir = repoFile("termux-gui-lib", "build.gradle").parentFile.resolve("src/main/java")
        val all = dir.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.joinToString("\n") { it.readText() }
        assertFalse("would swallow crashes in the whole app", all.contains("setDefaultUncaughtExceptionHandler"))
        assertFalse("libraries have no VERSION_CODE", all.contains("BuildConfig"))
        assertFalse(all.contains("R.mipmap."))
        assertFalse(all.contains("\"settings_prefs\""))
    }

    @Test
    fun guiCompanionIsBuiltIn() {
        val gui = requireNotNull(CompanionCatalog.byId("gui"))
        assertTrue(gui.builtIn)
        assertTrue(gui.inAppTakesPrecedence)
        assertTrue(gui.summary.contains("Built into VictorSuite"))
    }

    @Test
    fun ciRequiresTheGuiNativeLibraries() {
        val script = repoFile("scripts", "ci", "verify_apk.sh").readText()
        assertTrue(script.contains("libgui.so"))
        assertTrue(script.contains("libhbuffers.so"))
    }
}

internal fun repoFile(vararg parts: String): File {
    val rel = parts.joinToString(File.separator)
    val candidates = listOf(File(rel), File("..", rel), File("../..", rel))
    return candidates.firstOrNull { it.isFile }
        ?: throw AssertionError("missing ${parts.joinToString("/")} from cwd=" + File(".").canonicalPath)
}
