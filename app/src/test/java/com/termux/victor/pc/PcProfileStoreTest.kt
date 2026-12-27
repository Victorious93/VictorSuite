package com.termux.victor.pc

import com.termux.victor.pc.profile.PcProfile
import com.termux.victor.pc.profile.PcProfileStore
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PcProfileStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val hk = "ssh-ed25519:SHA256:gHC80Ray5GnftiotQW/JWkdaUZrT2zhJoAgvVkpna9w"
    private val profile = PcProfile(
        id = "7Q2M4KX9TB5N",
        name = "Desk \"PC\"",
        user = "alex",
        hosts = listOf("192.168.1.10", "pc.local", "[fd7a::1]"),
        sshPort = 22,
        hostKeys = listOf(hk),
        capabilities = setOf("sftp", "adb"),
        pairedAtMillis = 2_000,
    )

    private fun file(): File = File(folder.root, "profiles.json")

    @Test
    fun missingFileIsEmpty() {
        assertEquals(emptyList<PcProfile>(), PcProfileStore(file()).all())
        assertNull(PcProfileStore(file()).get(profile.id))
    }

    @Test
    fun roundTripsThroughANewInstanceInPairingOrder() {
        val older = profile.copy(id = "AAAAAAAAAAAA", pairedAtMillis = 1_000, capabilities = emptySet())
        PcProfileStore(file()).apply {
            put(profile)
            put(older)
        }
        assertEquals(listOf(older, profile), PcProfileStore(file()).all())
        assertFalse(File(file().path + ".tmp").exists())
    }

    @Test
    fun rePairingReplacesAndRemoveDeletes() {
        val store = PcProfileStore(file())
        store.put(profile)
        store.put(profile.copy(name = "New name"))
        assertEquals(listOf("New name"), store.all().map { it.name })
        assertTrue(store.remove(profile.id))
        assertFalse(store.remove(profile.id))
        assertEquals(emptyList<PcProfile>(), store.all())
    }

    @Test
    fun markSeenOnlyAcceptsKnownHosts() {
        val store = PcProfileStore(file())
        store.put(profile)
        assertFalse(store.markSeen(profile.id, "10.0.0.1", 5))
        assertFalse(store.markSeen("BBBBBBBBBBBB", "pc.local", 5))
        assertNull(store.get(profile.id)!!.lastSeenHost)
        assertTrue(store.markSeen(profile.id, "pc.local", 5))
        val seen = store.get(profile.id)!!
        assertEquals("pc.local", seen.lastSeenHost)
        assertEquals(5L, seen.lastSeenAtMillis)
    }

    @Test
    fun invalidProfilesAreNotSaved() {
        val store = PcProfileStore(file())
        val invalid = listOf(
            profile.copy(id = "short"),
            profile.copy(user = "Alex;rm"),
            profile.copy(hosts = emptyList()),
            profile.copy(hosts = listOf("a b")),
            profile.copy(sshPort = 0),
            profile.copy(hostKeys = emptyList()),
            profile.copy(hostKeys = listOf("ssh-ed25519:abc")),
            profile.copy(capabilities = setOf("root")),
            profile.copy(lastSeenHost = "pc.local"),
        )
        for (bad in invalid) {
            assertThrows(IllegalArgumentException::class.java) { store.put(bad) }
        }
        assertFalse(file().exists())
    }

    @Test
    fun damagedFilesAreRefusedAndLeftAlone() {
        PcProfileStore(file()).put(profile)
        val good = file().readText()
        val damaged = listOf(
            "",
            good.dropLast(5),
            good.replace("\"schema_version\":1", "\"schema_version\":2"),
            good.replace("\"alex\"", "\"Not Valid\""),
            good.replace("\"port\":22", "\"port\":\"x\""),
        )
        for (text in damaged) {
            assertFalse(text == good)
            file().writeText(text)
            val store = PcProfileStore(file())
            assertThrows(IOException::class.java) { store.all() }
            assertThrows(IOException::class.java) { store.put(profile) }
            assertThrows(IOException::class.java) { store.remove(profile.id) }
            assertEquals(text, file().readText())
        }
    }
}
