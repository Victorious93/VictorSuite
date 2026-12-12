package com.termux.victor.pc

import com.termux.api.apis.KeystoreAliasGuard
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `termux-keystore` must not reach the My PC keys. AndroidKeyStore is not available on the JVM. */
class KeystoreAliasGuardTest {

    @Test
    fun reservesOnlyTheVictorPcPrefix() {
        assertTrue(KeystoreAliasGuard.isReserved("victorpc.7Q2M4KX9TB5N.victorsuite"))
        assertTrue(KeystoreAliasGuard.isReserved("victorpc."))
        assertFalse(KeystoreAliasGuard.isReserved("victorpc"))
        assertFalse(KeystoreAliasGuard.isReserved("my.victorpc.key"))
        assertFalse(KeystoreAliasGuard.isReserved("VictorPC.x")) // a different Keystore alias
        assertFalse(KeystoreAliasGuard.isReserved(""))
        assertFalse(KeystoreAliasGuard.isReserved(null))
    }

    /** Source check: list, generate, delete, sign and verify each consult the guard. */
    @Test
    fun everyKeystoreOperationConsultsTheGuard() {
        val relative = "termux-api-lib/src/main/java/com/termux/api/apis/KeystoreAPI.java"
        val file = listOf(File(relative), File("../$relative")).first { it.isFile }
        val source = file.readText()
        for (method in listOf("listKeys", "generateKey", "deleteKey", "signData", "verifyData")) {
            val body = source.substringAfter("private static void $method(").substringBefore("\n    /**")
            assertEquals(method, 1, body.split("KeystoreAliasGuard.isReserved(alias)").size - 1)
        }
    }
}
