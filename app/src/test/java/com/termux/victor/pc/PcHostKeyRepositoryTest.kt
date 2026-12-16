package com.termux.victor.pc

import com.jcraft.jsch.HostKeyRepository
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.ssh.PcHostKeyPin
import com.termux.victor.pc.ssh.PcHostKeyRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcHostKeyRepositoryTest {

    private fun lenPrefixed(b: ByteArray): ByteArray =
        java.nio.ByteBuffer.allocate(4).putInt(b.size).array() + b

    private fun blob(type: String, seed: Int): ByteArray =
        lenPrefixed(type.toByteArray()) + lenPrefixed(ByteArray(32) { (it + seed).toByte() })

    private fun text(type: String, seed: Int) =
        type + " " + java.util.Base64.getEncoder().encodeToString(blob(type, seed))

    private fun pin(type: String, seed: Int) = SshWire.hostKeyForm(text(type, seed))!!

    @Test
    fun aPinnedKeyIsOkWhateverTheAddress() {
        val repo = PcHostKeyRepository(listOf(pin("ssh-ed25519", 1)))
        assertEquals(HostKeyRepository.OK, repo.check("203.0.113.9", blob("ssh-ed25519", 1)))
        assertEquals(PcHostKeyPin.Result.Pinned, repo.lastResult)
        assertEquals(HostKeyRepository.OK, repo.check(null, blob("ssh-ed25519", 1)))
    }

    @Test
    fun aChangedKeyIsChanged() {
        val repo = PcHostKeyRepository(listOf(pin("ssh-ed25519", 1)))
        assertEquals(HostKeyRepository.CHANGED, repo.check("pc", blob("ssh-ed25519", 2)))
        assertEquals(PcHostKeyPin.Result.Changed, repo.lastResult)
    }

    @Test
    fun anUnpinnedTypeIsNotIncluded() {
        val repo = PcHostKeyRepository(listOf(pin("ssh-ed25519", 1)))
        assertEquals(HostKeyRepository.NOT_INCLUDED, repo.check("pc", blob("ecdsa-sha2-nistp256", 1)))
        assertEquals(PcHostKeyPin.Result.UnpinnedType, repo.lastResult)
    }

    @Test
    fun malformedBlobsAreNeverOk() {
        val repo = PcHostKeyRepository(listOf(pin("ssh-ed25519", 1)))
        val bad = listOf(
            null,
            ByteArray(0),
            byteArrayOf(0, 0, 0),
            byteArrayOf(0, 0, 0, 0),
            byteArrayOf(0, 0, 0, 99, 1, 2),
            byteArrayOf(-1, -1, -1, -1, 1, 2),
            lenPrefixed("ssh ed25519".toByteArray()),
        )
        for (b in bad) {
            assertTrue(repo.check("pc", b) != HostKeyRepository.OK)
            assertEquals(PcHostKeyPin.Result.Malformed, repo.lastResult)
        }
    }

    @Test
    fun badPinsNeverMatch() {
        assertTrue(PcHostKeyRepository(emptyList()).check("pc", blob("ssh-ed25519", 1)) != HostKeyRepository.OK)
        assertTrue(PcHostKeyRepository(listOf("junk")).check("pc", blob("ssh-ed25519", 1)) != HostKeyRepository.OK)
    }

    @Test
    fun aSessionCannotLearnOrForgetKeys() {
        val repo = PcHostKeyRepository(listOf(pin("ssh-ed25519", 1)))
        repo.add(com.jcraft.jsch.HostKey("pc", blob("ssh-ed25519", 2)), null)
        repo.remove("pc", null)
        repo.remove("pc", "ssh-ed25519", blob("ssh-ed25519", 1))
        assertEquals(HostKeyRepository.CHANGED, repo.check("pc", blob("ssh-ed25519", 2)))
        assertEquals(HostKeyRepository.OK, repo.check("pc", blob("ssh-ed25519", 1)))
        assertEquals(0, repo.getHostKey().size)
        assertEquals(0, repo.getHostKey("pc", null).size)
    }

    @Test
    fun lastResultStartsEmpty() {
        assertNull(PcHostKeyRepository(listOf(pin("ssh-ed25519", 1))).lastResult)
    }
}
