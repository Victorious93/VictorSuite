package com.termux.victor.pc.ssh

import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.UserInfo
import com.termux.victor.pc.crypto.PcBase64

/**
 * JSch [HostKeyRepository] that accepts exactly the host keys pinned at pairing and nothing else
 * (docs/REMOTE_PC_PLAN.md section 4; the decision is [PcHostKeyPin]). The address is ignored: identity is
 * the key, never the host name or IP (docs/specs/VICTORPC_PAIRING.md section 1).
 *
 * Fail closed: JSch only continues when [check] returns [HostKeyRepository.OK]. A changed key, an
 * unpinned key type or an unparseable key all stop the login. [add] and [remove] do nothing, so a
 * session can never learn or forget a key; only pairing changes the pins. [lastResult] tells the screen
 * why the last check stopped (the "Re-pair" hard-stop screen).
 *
 * Pure JVM; nothing calls it yet (PR 6 wires it into the SSH client together with
 * [PcHostKeyPin.algorithms], so the server offers a key type we hold a pin for).
 */
class PcHostKeyRepository(private val pinned: List<String>) : HostKeyRepository {

    @Volatile
    var lastResult: PcHostKeyPin.Result? = null
        private set

    override fun check(host: String?, key: ByteArray?): Int {
        val result = resultFor(key)
        lastResult = result
        return when (result) {
            PcHostKeyPin.Result.Pinned -> HostKeyRepository.OK
            PcHostKeyPin.Result.Changed -> HostKeyRepository.CHANGED
            else -> HostKeyRepository.NOT_INCLUDED
        }
    }

    private fun resultFor(key: ByteArray?): PcHostKeyPin.Result {
        if (key == null) return PcHostKeyPin.Result.Malformed
        val type = keyType(key) ?: return PcHostKeyPin.Result.Malformed
        return PcHostKeyPin.check(pinned, type + " " + PcBase64.encode(key, urlSafe = false))
    }

    /** The key type is the first length-prefixed string of an SSH public-key blob. */
    private fun keyType(blob: ByteArray): String? {
        if (blob.size < 4) return null
        val len = ((blob[0].toInt() and 0xff) shl 24) or ((blob[1].toInt() and 0xff) shl 16) or
            ((blob[2].toInt() and 0xff) shl 8) or (blob[3].toInt() and 0xff)
        if (len <= 0 || len > blob.size - 4 || len > MAX_TYPE_LENGTH) return null
        val name = String(blob, 4, len, Charsets.US_ASCII)
        return if (name.all { it in '!'..'~' }) name else null
    }

    override fun add(hostkey: HostKey?, ui: UserInfo?) { /* pins change only by pairing */ }

    override fun remove(host: String?, type: String?) { /* pins change only by pairing */ }

    override fun remove(host: String?, type: String?, key: ByteArray?) { /* pins change only by pairing */ }

    override fun getKnownHostsRepositoryID(): String = "victorpc-pins"

    override fun getHostKey(): Array<HostKey> = emptyArray()

    override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()

    private companion object {
        const val MAX_TYPE_LENGTH = 64
    }
}
