package com.termux.victor.pc.key

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.annotation.RequiresApi
import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.model.PairingPayload
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.ProviderException
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

/**
 * VictorSuite's own SSH key for each paired PC: a non-exportable EC P-256 key in Android Keystore
 * (docs/specs/VICTORPC_PAIRING.md section 4, docs/REMOTE_PC_PLAN.md section 4). Only the public half
 * ever leaves this class. Blocking; callers must stay off the main thread.
 */
class PcKeyStore {

    private val keyStore: KeyStore by lazy { KeyStore.getInstance(PROVIDER).apply { load(null) } }

    /**
     * The OpenSSH public key (no comment) for [profileId], generating the key only if there is none.
     * An existing key is reused, so a re-pairing that fails part-way cannot destroy the key that the
     * PC already trusts.
     */
    @Synchronized
    fun getOrCreate(profileId: String): String = publicKey(profileId) ?: generate(alias(profileId))

    /** Null if there is no key for [profileId]. */
    @Synchronized
    fun publicKey(profileId: String): String? {
        val certificate = keyStore.getCertificate(alias(profileId)) ?: return null
        return sshPublicKey(certificate.publicKey as ECPublicKey)
    }

    /** Removes the key, if any. Call this when a profile is removed or a first pairing fails. */
    @Synchronized
    fun delete(profileId: String) = keyStore.deleteEntry(alias(profileId))

    /**
     * StrongBox first, then the TEE, both usable only while the device is unlocked (API 28+). If the
     * device refuses that, or is older, the key is made without those two options.
     */
    private fun generate(alias: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            for (strongBox in booleanArrayOf(true, false)) {
                try {
                    return generate(hardened(alias, strongBox))
                } catch (ignored: ProviderException) {
                    // StrongBoxUnavailableException is a ProviderException; try the next option.
                }
            }
        }
        return generate(base(alias).build())
    }

    private fun generate(spec: KeyGenParameterSpec): String {
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, PROVIDER)
        generator.initialize(spec)
        return sshPublicKey(generator.generateKeyPair().public as ECPublicKey)
    }

    private fun base(alias: String): KeyGenParameterSpec.Builder =
        KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)

    @RequiresApi(Build.VERSION_CODES.P)
    private fun hardened(alias: String, strongBox: Boolean): KeyGenParameterSpec =
        base(alias).setIsStrongBoxBacked(strongBox).setUnlockedDeviceRequired(true).build()

    companion object {
        private const val PROVIDER = "AndroidKeyStore"

        /** Inside the `victorpc.` prefix that the embedded `termux-keystore` refuses to touch. */
        fun alias(profileId: String): String {
            require(PairingPayload.PROFILE_ID.matches(profileId)) { "invalid profile id" }
            return "victorpc.$profileId.victorsuite"
        }

        /** [key] as `ecdsa-sha2-nistp256 <base64>`. */
        fun sshPublicKey(key: ECPublicKey): String {
            require(key.params.curve.field.fieldSize == 256) { "not a P-256 key" }
            return SshWire.ecdsaP256PublicKey(byteArrayOf(4) + fixed32(key.w.affineX) + fixed32(key.w.affineY))
        }

        /** A coordinate as exactly 32 bytes: BigInteger drops leading zeros and may add a sign byte. */
        private fun fixed32(value: BigInteger): ByteArray {
            val bytes = value.toByteArray().let { if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
            require(value.signum() >= 0 && bytes.size <= 32) { "coordinate out of range" }
            return ByteArray(32 - bytes.size) + bytes
        }
    }
}
