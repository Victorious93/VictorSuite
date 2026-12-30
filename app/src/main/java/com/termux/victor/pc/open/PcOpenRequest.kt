package com.termux.victor.pc.open

import com.termux.victor.pc.model.PairingPayload
import com.termux.victor.pc.profile.PcProfile
import com.termux.victor.pc.sftp.PcSftpPath
import com.termux.victor.pc.share.PcConsumerPins

/**
 * Checks one `com.termux.victor.action.OPEN_PC` intent (docs/specs/VICTORPC_PAIRING.md section 7.1)
 * before anything opens. Pure JVM: the activity passes the extras, the calling package, the
 * package's signers and a profile lookup; this returns what to do or the `error` string for
 * `RESULT_CANCELED`.
 *
 * It does not check consent (section 7.2), the host key or reachability; those come later and
 * `host_key_mismatch`, `unreachable`, `consent_required` and `user_cancelled` are not produced here.
 */
object PcOpenRequest {

    enum class Mode(val wire: String) { TERMINAL("terminal"), SFTP("sftp") }

    /** The `error` extras this check can produce. */
    object Error {
        const val BAD_REQUEST = "bad_request"
        const val NOT_ALLOWED = "not_allowed"
        const val UNKNOWN_PROFILE = "unknown_profile"
        const val UNSUPPORTED_MODE = "unsupported_mode"
    }

    /** [path] is set only for [Mode.SFTP] and is already normalised; null means the user's home. */
    data class Request(val profile: PcProfile, val mode: Mode, val path: String?)

    sealed class Result {
        /**
         * Allowed to continue. [confirmFirst] is true when there was no calling package: the spec
         * then requires VictorSuite's own "Open <name> (<mode>)?" screen and a tap.
         */
        data class Accepted(val request: Request, val confirmFirst: Boolean) : Result()
        data class Refused(val error: String) : Result()
    }

    /**
     * [callingPackage] null means a plain `startActivity`: no caller identity, so [Result.Accepted]
     * asks for the confirm screen. A named caller must pass [PcConsumerPins.authorize] (single
     * package, single pinned signer) and hold [PcConsumerPins.Right.OPEN_PC].
     *
     * Order: malformed extras, `mirror` (reserved) and other modes, the caller, then the profile,
     * so a caller that is not allowed learns nothing about which profiles exist.
     */
    fun check(
        profileId: String?,
        mode: String?,
        path: String?,
        callingPackage: String?,
        callerPackages: List<String>,
        callerSigners: List<String>,
        lookup: (String) -> PcProfile?,
    ): Result {
        if (profileId == null || !PairingPayload.PROFILE_ID.matches(profileId)) return refuse(Error.BAD_REQUEST)
        val chosen = when (mode) {
            null -> return refuse(Error.BAD_REQUEST)
            Mode.TERMINAL.wire -> Mode.TERMINAL
            Mode.SFTP.wire -> Mode.SFTP
            "mirror" -> return refuse(Error.UNSUPPORTED_MODE)
            else -> return refuse(Error.BAD_REQUEST)
        }
        // The path is ignored for a terminal, but a bad one for sftp is a bad request, never a guess.
        val startPath = if (chosen == Mode.SFTP && path != null) {
            PcSftpPath.normalize(path) ?: return refuse(Error.BAD_REQUEST)
        } else {
            null
        }
        if (callingPackage != null) {
            val consumer = PcConsumerPins.authorize(callerPackages, callerSigners)
            // The package the system reports must be the one the pin matched.
            if (consumer == null || consumer.packageName != callingPackage ||
                PcConsumerPins.Right.OPEN_PC !in consumer.rights
            ) {
                return refuse(Error.NOT_ALLOWED)
            }
        }
        val profile = lookup(profileId) ?: return refuse(Error.UNKNOWN_PROFILE)
        return Result.Accepted(Request(profile, chosen, startPath), confirmFirst = callingPackage == null)
    }

    private fun refuse(error: String) = Result.Refused(error)
}
