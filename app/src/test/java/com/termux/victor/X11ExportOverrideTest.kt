package com.termux.victor

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The bundled termux-x11.aar exports its preference receiver and demo activity with no permission.
 * VictorSuite's manifest must keep overriding both to exported=false (see the comment there).
 */
class X11ExportOverrideTest {
    private fun file(path: String) = File("../$path").let { if (it.exists()) it else File(path) }
    private val manifest get() = file("app/src/main/AndroidManifest.xml").readText()

    private fun overridden(kind: String, name: String) {
        val tag = Regex("<$kind\\s+android:name=\"${Regex.escape(name)}\"[^>]*/>", RegexOption.DOT_MATCHES_ALL).find(manifest)
        assertTrue("$name override missing", tag != null)
        val text = tag!!.value
        assertTrue(name, text.contains("android:exported=\"false\""))
        assertTrue(name, text.contains("tools:replace=\"android:exported\""))
    }

    @Test
    fun preferenceReceiverStaysInApp() = overridden("receiver", "com.termux.x11.LoriePreferences\$Receiver")

    @Test
    fun demoActivityStaysInApp() = overridden("activity", "com.termux.x11.DemoActivity")
}
