package com.termux.victor.boot

import com.termux.victor.companions.CompanionCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BootWiringTest {
    private fun text(path: String) = File(path).readText()

    @Test fun settingsToggleIsWiredAndOnByDefault() {
        assertTrue(text("src/main/res/layout/activity_victor_suite_settings.xml").contains("android:id=\"@+id/boot_runner_switch\""))
        val activity = text("src/main/java/com/termux/victor/settings/VictorSuiteSettingsActivity.kt")
        assertTrue(activity.contains("BootSettings.setEnabled"))
        assertTrue(activity.contains("bootRunnerSwitch"))
        assertTrue(text("src/main/res/values/strings.xml").contains("name=\"vs_boot_settings_title\""))
        assertTrue(text("src/main/java/com/termux/victor/boot/BootSettings.kt").contains("getBoolean(KEY_ENABLED, true)"))
    }

    @Test fun manifestRegistersReceiverAndJobServiceNotExported() {
        val m = text("src/main/AndroidManifest.xml")
        val r = m.substring(m.indexOf(".victor.boot.BootReceiver"))
        assertTrue(r.substring(0, r.indexOf("</receiver>")).let {
            it.contains("android:exported=\"false\"") && it.contains("BOOT_COMPLETED")
        })
        val s = m.substring(m.indexOf(".victor.boot.BootJobService"))
        val snippet = s.substring(0, s.indexOf("/>"))
        assertTrue(snippet.contains("android:exported=\"false\""))
        assertTrue(snippet.contains("BIND_JOB_SERVICE"))
    }

    @Test fun sourcesCarryGplNotice() {
        for (f in listOf("BootSettings", "BootScripts", "BootReceiver", "BootJobService")) {
            val t = text("src/main/java/com/termux/victor/boot/$f.kt")
            assertTrue(f, t.contains("GNU General Public License v3"))
            assertTrue(f, t.contains("Termux:Boot"))
        }
        assertTrue(text("../THIRD_PARTY_NOTICES.md").contains("Termux:Boot"))
    }

    @Test fun catalogStillListsBootAndDocsMentionBuiltIn() {
        val boot = CompanionCatalog.byId("boot")
        assertNotNull(boot)
        assertEquals(listOf("com.termux.boot"), boot!!.packageIds)
        assertTrue(boot.summary.contains("Built into VictorSuite"))
        assertTrue(text("../docs/COMPANION_ECOSYSTEM.md").contains("VictorBoot is built into VictorSuite"))
        assertTrue(text("../docs/MANUAL.md").contains("## Boot scripts (`~/.termux/boot`)"))
    }
}
