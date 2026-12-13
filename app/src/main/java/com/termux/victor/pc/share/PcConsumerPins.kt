package com.termux.victor.pc.share

import com.termux.victor.theme.FleetThemePins

/**
 * The apps allowed to use My PC, copied from the table in `docs/specs/VICTORPC_PAIRING.md` §8.
 * A package that is not listed, or whose pin is blank, never authorizes; removing a row revokes it.
 * There is no "next" key in v1.
 *
 * The certificate values were reported by those apps' bots and are **not** verified against their
 * APKs. Run `apksigner verify --print-certs` on each before anything calls this (plan PR 8).
 *
 * Pure JVM: the caller supplies the packages of the calling UID and that package's signers.
 */
object PcConsumerPins {

    enum class Right { READ_PROFILES, ENROLL, OPEN_PC }

    /** [appName] is what goes in the comment of the key enrolled for that app. */
    data class Consumer(val packageName: String, val signer: String, val appName: String, val rights: Set<Right>)

    private val ALL = setOf(Right.READ_PROFILES, Right.ENROLL, Right.OPEN_PC)

    val CONSUMERS: List<Consumer> = listOf(
        // Debug key. No release pin is published. Holds no key of its own, so no ENROLL.
        Consumer(
            "ai.droidcommand.app",
            "88:00:51:A6:D9:5D:38:DD:8D:81:E1:93:1E:17:05:48:03:87:D5:93:C3:09:43:53:99:68:E6:EF:11:A0:C8:4D",
            "droidcommand",
            setOf(Right.READ_PROFILES, Right.OPEN_PC),
        ),
        Consumer(
            "ai.victorious.filemanager",
            "7C:6E:37:61:21:9D:81:9A:66:B3:17:93:C7:AB:E6:25:A5:B7:DC:10:67:16:FB:0D:6C:48:56:BF:72:26:CB:3C",
            "filemanager",
            ALL,
        ),
        Consumer(
            "ai.victorious.filemanager.debug",
            "8C:1F:E3:C9:E5:34:F2:71:05:C0:68:8F:45:28:D7:7E:47:11:AE:0A:79:DD:08:D1:E8:59:30:B9:E9:48:85:F2",
            "filemanager",
            ALL,
        ),
    )

    /**
     * The consumer for a caller, or null. [packagesForUid] must be exactly one package (a shared
     * UID is refused) and [signerSha256] exactly one signer matching that package's pin.
     */
    fun authorize(packagesForUid: List<String>, signerSha256: List<String>): Consumer? {
        val name = packagesForUid.singleOrNull() ?: return null
        val signer = FleetThemePins.normalize(signerSha256.singleOrNull()) ?: return null
        return CONSUMERS.firstOrNull { it.packageName == name && FleetThemePins.normalize(it.signer) == signer }
    }
}
