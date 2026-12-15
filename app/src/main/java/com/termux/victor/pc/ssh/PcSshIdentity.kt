package com.termux.victor.pc.ssh

import com.jcraft.jsch.Identity
import com.termux.victor.pc.crypto.PcBase64
import com.termux.victor.pc.crypto.SshWire

/**
 * JSch identity for a victorpc key that never leaves the Android Keystore (docs/REMOTE_PC_PLAN.md §4).
 *
 * [signDer] returns the `SHA256withECDSA` DER signature of its input (a Keystore-backed
 * `java.security.Signature`); this class re-encodes it in the SSH form JSch sends. The private key is
 * never read. Any signing failure, or a request for another algorithm, gives `null`, which JSch treats
 * as a failed signature rather than a crash.
 *
 * Pure JVM; nothing calls it yet (PR 6 wires it to `PcKeyStore` and the SSH client).
 */
class PcSshIdentity(
    private val name: String,
    point: ByteArray,
    private val signDer: (ByteArray) -> ByteArray,
) : Identity {

    private val blob: ByteArray = PcBase64.decode(
        SshWire.ecdsaP256PublicKey(point).substringAfter(' ').trimEnd('='),
        urlSafe = false,
    ) ?: throw IllegalArgumentException("public key did not encode")

    override fun setPassphrase(passphrase: ByteArray?): Boolean = true

    override fun getPublicKeyBlob(): ByteArray = blob.copyOf()

    override fun getSignature(data: ByteArray): ByteArray? = sign(data)

    override fun getSignature(data: ByteArray, alg: String?): ByteArray? =
        if (alg == null || alg == ALGORITHM) sign(data) else null

    override fun getAlgName(): String = ALGORITHM

    override fun getName(): String = name

    override fun isEncrypted(): Boolean = false

    override fun clear() = Unit

    private fun sign(data: ByteArray): ByteArray? =
        runCatching { SshWire.ecdsaP256Signature(signDer(data)) }.getOrNull()

    companion object {
        const val ALGORITHM = "ecdsa-sha2-nistp256"
    }
}
