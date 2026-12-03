package com.termux.victor.api

import com.termux.victor.companions.CompanionCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TermuxApiCatalogTest {

    @Test
    fun apiIsBuiltInAndTakesPrecedence() {
        val api = CompanionCatalog.byId("api")
        requireNotNull(api)
        assertTrue(api.builtIn)
        assertTrue(api.inAppTakesPrecedence)
        assertTrue(api.summary.contains("Built into VictorSuite"))
        assertTrue(api.packageIds.contains("com.termux.api"))
        assertEquals("com.termux.api", api.packageIds.first())
    }
}

class ResultReturnerSourceTest {

    private fun resultReturnerSource(): String {
        val candidates = listOf(
            File("termux-api-lib/src/main/java/com/termux/api/util/ResultReturner.java"),
            File("../termux-api-lib/src/main/java/com/termux/api/util/ResultReturner.java"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("ResultReturner.java not found from cwd=" + File(".").canonicalPath)
        return file.readText()
    }

    @Test
    fun startTimeExtraIsReadAndCopiedAsLong() {
        val src = resultReturnerSource()
        // 62f9628: api_server_starttime must be read with getLongExtra, not getIntExtra.
        assertTrue(src.contains("getLongExtra(API_SERVER_STARTTIME_EXTRA"))
        assertFalse(src.contains("getIntExtra(API_SERVER_STARTTIME_EXTRA"))
        assertTrue(src.contains("putExtra(API_SERVER_STARTTIME_EXTRA, origIntent.getLongExtra(API_SERVER_STARTTIME_EXTRA, -1))"))
        assertTrue(src.contains("public static String getApiMethodLabel(Intent intent)"))
        assertTrue(src.contains("public static String getApiServerLabel(Intent intent)"))
    }
}

class TermuxApiManifestAndSourcesTest {

    private fun repoFile(vararg parts: String): File {
        val candidates = listOf(
            File(parts.joinToString(File.separator)),
            File("..", parts.joinToString(File.separator)),
            File("../..", parts.joinToString(File.separator)),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError(
                "missing ${parts.joinToString("/")} from cwd=" + File(".").canonicalPath
            )
    }

    @Test
    fun locationServiceIsDeclaredDisabledAndNoNewPermissions() {
        val manifest = repoFile("termux-api-lib", "src", "main", "AndroidManifest.xml").readText()
        val token = "com.termux.api.apis.LocationAPI\$LocationService"
        assertTrue("LocationService missing from manifest", manifest.contains(token))
        val i = manifest.indexOf(token)
        val window = manifest.substring(i, minOf(i + 280, manifest.length))
        assertTrue(window, window.contains("android:enabled=\"false\""))
        assertTrue(window, window.contains("android:exported=\"false\""))
    }

    @Test
    fun receiverKeepsEmbedGuardsAndUpstreamErrorPath() {
        val src = repoFile(
            "termux-api-lib", "src", "main", "java",
            "com", "termux", "api", "TermuxApiReceiver.java"
        ).readText()
        assertTrue(src.contains("TermuxApiEmbed.isEnabled"))
        assertTrue(src.contains("// TermuxAPIApplication.setLogConfig(context, false);"))
        assertTrue(src.contains("ResultReturner.getApiMethodLabel"))
        assertTrue(src.contains("MarkdownUtils.getMarkdownCodeForString"))
        assertFalse(
            Regex("""onReceive\([\s\S]*?TermuxAPIApplication\.setLogConfig\(context, false\);""")
                .containsMatchIn(src.replace("// TermuxAPIApplication.setLogConfig(context, false);", ""))
        )
    }

    @Test
    fun locationApiAndProcessUtilsKeepComTermuxApiPackage() {
        assertEquals("com.termux.api.apis", Class.forName("com.termux.api.apis.LocationAPI").packageName)
        assertEquals("com.termux.api.util", Class.forName("com.termux.api.util.ProcessUtils").packageName)
        assertEquals("com.termux.api.util", Class.forName("com.termux.api.util.ResultReturner").packageName)
        Class.forName("com.termux.api.apis.LocationAPI\$LocationService")
        Class.forName("com.termux.api.TermuxApiEmbed")
    }
}
