package com.termux.victor.pc

import com.termux.victor.pc.share.PcConsentStore
import com.termux.victor.pc.share.PcConsumerPins
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PcConsentStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val files = PcConsumerPins.CONSUMERS.first { it.packageName == "ai.victorious.filemanager" }
    private val droid = PcConsumerPins.CONSUMERS.first { it.packageName == "ai.droidcommand.app" }

    private fun file() = File(folder.root, "consent.json")

    @Test
    fun nothingIsGrantedByDefaultAndADeclineStoresNothing() {
        val store = PcConsentStore(file())
        assertFalse(store.isGranted(files))
        assertEquals(emptyList<PcConsumerPins.Consumer>(), store.granted())
        assertFalse(file().exists())
    }

    @Test
    fun aGrantSurvivesANewInstanceAndOnlyCoversThatApp() {
        PcConsentStore(file()).grant(files)
        val again = PcConsentStore(file())
        assertTrue(again.isGranted(files))
        assertFalse(again.isGranted(droid))
        assertEquals(listOf(files), again.granted())
    }

    @Test
    fun grantingTwiceKeepsOneGrant() {
        val store = PcConsentStore(file())
        store.grant(files)
        store.grant(files)
        assertEquals(1, store.granted().size)
    }

    @Test
    fun aDifferentSignerIsNotGrantedEvenForAGrantedPackage() {
        val store = PcConsentStore(file())
        store.grant(files)
        assertFalse(store.isGranted(files.copy(signer = droid.signer)))
        assertFalse(store.isGranted(files.copy(signer = "")))
    }

    @Test
    fun signerFormattingDoesNotMatterButTheValueDoes() {
        val store = PcConsentStore(file())
        store.grant(files.copy(signer = files.signer.lowercase().replace(":", "")))
        assertTrue(store.isGranted(files))
    }

    @Test
    fun onlyPinnedConsumersCanBeGranted() {
        val store = PcConsentStore(file())
        assertThrows(IllegalArgumentException::class.java) {
            store.grant(PcConsumerPins.Consumer("evil.app", files.signer, "filemanager", files.rights))
        }
        assertThrows(IllegalArgumentException::class.java) { store.grant(files.copy(signer = "00")) }
        assertThrows(IllegalArgumentException::class.java) { store.grant(files.copy(signer = droid.signer)) }
        assertFalse(file().exists())
    }

    @Test
    fun revokeRemovesOnlyThatPackageAndReportsWhetherAnythingChanged() {
        val store = PcConsentStore(file())
        store.grant(files)
        store.grant(droid)
        assertTrue(store.revoke("ai.victorious.filemanager"))
        assertFalse(store.revoke("ai.victorious.filemanager"))
        assertFalse(store.revoke("unknown.app"))
        val again = PcConsentStore(file())
        assertFalse(again.isGranted(files))
        assertTrue(again.isGranted(droid))
    }

    @Test
    fun revokeAllClearsEveryGrant() {
        val store = PcConsentStore(file())
        store.grant(files)
        store.grant(droid)
        store.revokeAll()
        assertEquals(emptyList<PcConsumerPins.Consumer>(), PcConsentStore(file()).granted())
    }

    @Test
    fun aGrantForAnAppNoLongerInTheTableIsIgnoredAndNotListed() {
        file().writeText(
            """{"schema_version":1,"grants":[{"package":"removed.app","signer":"${files.signer}"},""" +
                """{"package":"ai.victorious.filemanager","signer":"${files.signer}"}]}""",
        )
        val store = PcConsentStore(file())
        assertEquals(listOf(files), store.granted())
        assertFalse(store.isGranted(files.copy(packageName = "removed.app")))
    }

    @Test
    fun damagedFilesDenyAndAreRefusedAndLeftAlone() {
        val damaged = listOf(
            "not json",
            """{"schema_version":2,"grants":[]}""",
            """{"schema_version":1}""",
            """{"schema_version":1,"grants":[{"package":"ai.victorious.filemanager","signer":"zz"}]}""",
            """{"schema_version":1,"grants":[{"package":"","signer":"${files.signer}"}]}""",
            """{"schema_version":1,"grants":[{"package":"a b","signer":"${files.signer}"}]}""",
            """{"schema_version":1,"grants":[{"package":"ai.victorious.filemanager","signer":"${files.signer}"},""" +
                """{"package":"ai.victorious.filemanager","signer":"${files.signer}"}]}""",
        )
        for (text in damaged) {
            file().writeText(text)
            val store = PcConsentStore(file())
            assertFalse(text, store.isGranted(files))
            assertThrows(text, IOException::class.java) { store.granted() }
            assertThrows(text, IOException::class.java) { store.grant(files) }
            assertThrows(text, IOException::class.java) { store.revoke("ai.victorious.filemanager") }
            assertThrows(text, IOException::class.java) { store.revokeAll() }
            assertEquals(text, text, file().readText())
        }
    }

    @Test
    fun theParserMessageIsNotPassedOn() {
        file().writeText("SECRET-TEXT {")
        val e = assertThrows(IOException::class.java) { PcConsentStore(file()).granted() }
        assertFalse(e.message.orEmpty().contains("SECRET"))
    }
}
