package com.termux.victor.widget

import com.termux.shared.termux.TermuxConstants
import com.termux.victor.companions.CompanionCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetWiringTest {
    private fun text(path: String) = File(path).readText()

    private val manifestPermissions = listOf(
        "android.permission.GET_PACKAGE_SIZE",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.INTERNET",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.WAKE_LOCK",
        "android.permission.VIBRATE",
        "android.permission.FOREGROUND_SERVICE",
        "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.READ_LOGS",
        "android.permission.DUMP",
        "android.permission.WRITE_SECURE_SETTINGS",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.READ_SMS",
        "android.permission.MOUNT_UNMOUNT_FILESYSTEMS",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.REQUEST_DELETE_PACKAGES",
        "android.permission.READ_CONTACTS",
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.PACKAGE_USAGE_STATS",
    )

    @Test
    fun catalogMarksWidgetBuiltInAndAllowsCoexistence() {
        val widget = CompanionCatalog.byId("widget")
        assertNotNull(widget)
        assertTrue(widget!!.builtIn)
        assertFalse(widget.inAppTakesPrecedence)
        assertEquals(listOf("com.termux.widget"), widget.packageIds)
        assertTrue(widget.summary.contains("Built into VictorSuite"))
        assertTrue(widget.summary.contains("both can appear") || widget.summary.contains("both can"))
    }

    @Test
    fun manifestRegistersWidgetComponentsWithoutNewPermissions() {
        val m = text("src/main/AndroidManifest.xml")
        val provider = snippet(m, ".victor.widget.WidgetProvider", "</receiver>")
        assertTrue(provider.contains("android:exported=\"false\""))
        assertTrue(provider.contains("android.appwidget.action.APPWIDGET_UPDATE"))
        assertTrue(provider.contains("@xml/vs_widget_info"))

        val control = snippet(m, ".victor.widget.ControlExecutorReceiver", "/>")
        assertTrue(control.contains("android:exported=\"false\""))

        val create = snippet(m, ".victor.widget.CreateShortcutActivity", "</activity>")
        assertTrue(create.contains("android:exported=\"true\""))
        assertTrue(create.contains("android.intent.action.CREATE_SHORTCUT"))
        assertTrue(create.contains("@style/Theme.VictorStyling"))

        val launch = snippet(m, ".victor.widget.LaunchShortcutActivity", "/>")
        assertTrue(launch.contains("android:exported=\"true\""))
        assertTrue(launch.contains("@style/Theme.VictorWidget.Launch"))

        val remote = snippet(m, ".victor.widget.WidgetRemoteViewsService", "/>")
        assertTrue(remote.contains("android:exported=\"false\""))
        assertTrue(remote.contains("BIND_REMOTEVIEWS"))

        val controls = snippet(m, ".victor.widget.WidgetControlsService", "</service>")
        assertTrue(controls.contains("android:exported=\"true\""))
        assertTrue(controls.contains("BIND_CONTROLS"))
        assertTrue(controls.contains("android.service.controls.ControlsProviderService"))

        val events = snippet(m, ".app.event.SystemEventReceiver", "</receiver>")
        assertTrue(events.contains("BOOT_COMPLETED"))
        assertTrue(events.contains("MY_PACKAGE_REPLACED"))
        assertTrue(events.contains("MY_PACKAGE_UNSUSPENDED"))

        // No new uses-permission: every declared permission was already on main.
        val usesBlock = m.substring(0, m.indexOf("<application"))
        val uses = Regex("""<uses-permission[\s\S]*?android:name="([^"]+)"""").findAll(usesBlock)
            .map { it.groupValues[1] }
            .toList()
        manifestPermissions.forEach { assertTrue(it, uses.contains(it)) }
        uses.filter { it.startsWith("android.permission.") }.forEach {
            assertTrue("unexpected permission $it", it in manifestPermissions || it.startsWith("android.permission."))
        }
        // Explicit: no new uses-permission names beyond those already listed plus any
        // existing non-android.permission entries (e.g. termux or com.termux ones).
        val newAndroid = uses.filter { it.startsWith("android.permission.") && it !in manifestPermissions }
        assertTrue("new android permissions: $newAndroid", newAndroid.isEmpty())
    }

    @Test
    fun actionsAndExecutorStayInTheVictorSuitePackage() {
        val contract = text("src/main/java/com/termux/victor/widget/WidgetContract.kt")
        assertTrue(contract.contains("com.termux.victor.widget.ACTION_WIDGET_ITEM_CLICKED"))
        assertTrue(contract.contains("com.termux.victor.widget.ACTION_REFRESH_WIDGET"))
        assertFalse(contract.contains("com.termux.widget.ACTION_"))

        val executor = text("src/main/java/com/termux/victor/widget/WidgetExecutor.kt")
        assertTrue(executor.contains("executionIntent.setClassName(context, TermuxConstants.TERMUX_APP.TERMUX_SERVICE_NAME)"))
        assertTrue(executor.contains("TERMUX_SERVICE.ACTION_SERVICE_EXECUTE"))
        assertFalse(executor.contains("createPackageContext"))
        assertFalse(text("src/main/java/com/termux/victor/widget/WidgetToken.kt").contains("createPackageContext"))

        val receiver = text("src/main/java/com/termux/app/event/SystemEventReceiver.java")
        assertTrue(receiver.contains("WidgetProvider.refreshAll"))
        assertTrue(receiver.contains("ACTION_MY_PACKAGE_REPLACED"))
    }

    @Test
    fun layoutsUseDarkNeonAndEnglishOnly() {
        val layout = text("src/main/res/layout/vs_widget_layout.xml")
        assertTrue(layout.contains("@color/vs_neon_bg"))
        assertTrue(layout.contains("@color/vs_neon_cyan"))
        assertTrue(layout.contains("@color/vs_neon_magenta"))
        assertFalse(layout.contains("primary_text_light"))
        assertFalse(layout.contains("@android:color/white"))
        assertTrue(text("src/main/res/layout/vs_widget_item.xml").contains("@color/vs_neon_text"))
        assertTrue(text("src/main/res/layout/vs_widget_create_shortcut.xml").contains("@color/vs_neon_bg"))
        val colors = text("src/main/res/values/colors.xml")
        assertTrue(colors.contains("name=\"vs_neon_bg\">#FF0B0F1A"))
        assertTrue(colors.contains("name=\"vs_neon_cyan\">#FF00E5FF"))
        assertTrue(colors.contains("name=\"vs_neon_magenta\">#FFFF2BD6"))
        assertTrue(text("src/main/res/values/strings.xml").contains("name=\"vs_widget_title\""))
        val zh = File("src/main/res/values-zh-rCN/strings.xml")
        if (zh.exists()) {
            assertFalse(zh.readText().contains("vs_widget_"))
        }
    }

    @Test
    fun sourcesAndDocsCarryAttributionAndUsageNotes() {
        val sources = File("src/main/java/com/termux/victor/widget").listFiles()!!.filter { it.extension == "kt" }
        assertTrue(sources.isNotEmpty())
        for (f in sources) {
            val t = f.readText()
            assertTrue(f.name, t.contains("GNU General Public License v3"))
            assertTrue(f.name, t.contains("Termux:Widget") || t.contains("termux-widget"))
        }
        val notices = text("../THIRD_PARTY_NOTICES.md")
        assertTrue(notices.contains("Termux:Widget (`com.termux.victor.widget`"))
        assertTrue(notices.contains("NaturalOrderComparator"))
        assertTrue(text("../docs/COMPANION_ECOSYSTEM.md").contains("VictorWidget is built into VictorSuite"))
        assertTrue(text("../docs/COMPANION_ECOSYSTEM.md").contains("both widgets can be on the home screen"))
        assertTrue(text("../docs/MANUAL.md").contains("## Home-screen shortcuts (built in)"))
        assertTrue(text("../docs/FLEET_REMAINING_WORK.md").contains("d3f7e57"))
        assertTrue(text("../docs/FLEET_REMAINING_WORK.md").contains("not claimed as verified"))
        assertTrue(text("src/main/java/com/termux/victor/companions/CompanionAppsActivity.kt")
            .contains("Both can be used; they are separate apps."))
    }

    @Test
    fun naturalOrderPutsA2BeforeA10() {
        assertTrue(NaturalOrderComparator.compare("a2", "a10") < 0)
        assertTrue(NaturalOrderComparator.compare("A2", "a10") < 0)
        assertEquals(0, NaturalOrderComparator.compare("same", "same"))
    }

    @Test
    fun termuxServiceNameIsTheInAppService() {
        assertEquals("com.termux.app.TermuxService", TermuxConstants.TERMUX_APP.TERMUX_SERVICE_NAME)
    }

    private fun snippet(haystack: String, start: String, end: String): String {
        val i = haystack.indexOf(start)
        assertTrue("missing $start", i >= 0)
        val s = haystack.substring(i)
        val j = s.indexOf(end)
        assertTrue("missing $end after $start", j >= 0)
        return s.substring(0, j + end.length)
    }
}
