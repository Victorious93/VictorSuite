package com.termux.victor.pc.share

import com.termux.victor.pc.model.PairingPayload
import com.termux.victor.pc.profile.PcProfile

/**
 * What `PcProfileProvider` returns (docs/specs/VICTORPC_PAIRING.md section 5), without Android
 * types: the access decision for one call, the fixed column list and the rows.
 *
 * The profile store holds no secret, and this adds none: a row carries only the columns below
 * (no token, private key, password, agent socket path or proxy address).
 *
 * Pure JVM and unused: the provider will pass the calling UID's packages and signers, whether the
 * user has approved that app, and cached reachability and enrollment lookups. Nothing here probes
 * the network or reads a file.
 */
object PcProfileRows {

    const val SCHEMA_VERSION = 1

    /** Column order of every row, exactly as in the spec table. */
    val COLUMNS: List<String> = listOf(
        "schema_version", "profile_id", "name", "user", "hosts", "port", "host_keys", "caps",
        "paired_at", "last_seen_host", "last_seen_at", "reachable", "caller_enrolled",
    )

    /** The `reachable` column when the host has not been checked this session. */
    const val REACHABLE_UNKNOWN = -1

    /** What one provider call may do. [Denied] is a `SecurityException` for every method. */
    sealed class Access {
        object Denied : Access()

        /** Pinned app without the user's approval: `query` returns zero rows, never an exception. */
        data class ConsentRequired(val consumer: PcConsumerPins.Consumer) : Access()

        data class Granted(val consumer: PcConsumerPins.Consumer) : Access()
    }

    /**
     * Pin check first (one package, one signer, listed, and holding the read right), then consent.
     * [hasConsent] is asked only for an app that passed the pin check.
     */
    fun access(
        packagesForUid: List<String>,
        signerSha256: List<String>,
        hasConsent: (PcConsumerPins.Consumer) -> Boolean,
    ): Access {
        val consumer = PcConsumerPins.authorize(packagesForUid, signerSha256) ?: return Access.Denied
        if (PcConsumerPins.Right.READ_PROFILES !in consumer.rights) return Access.Denied
        return if (hasConsent(consumer)) Access.Granted(consumer) else Access.ConsentRequired(consumer)
    }

    /** The `consent_status` call's value: `granted` or `required`; null for a caller that is denied. */
    fun consentStatus(access: Access): String? = when (access) {
        is Access.Denied -> null
        is Access.ConsentRequired -> "required"
        is Access.Granted -> "granted"
    }

    /**
     * Rows for `content://.../profiles` ([onlyId] null) or `.../profiles/<id>` ([onlyId] set).
     * Anything but [Access.Granted] gives no rows. Order is `paired_at` ascending, ties by id, so it
     * does not depend on the input order. An item id that is not a profile id gives no rows.
     *
     * [reachable]: true, false or null for unknown; [callerEnrolled]: whether the calling app has its
     * own key enrolled for that profile id. Both are cached values supplied by the caller.
     */
    fun rows(
        access: Access,
        profiles: List<PcProfile>,
        onlyId: String?,
        reachable: (String) -> Boolean?,
        callerEnrolled: (String) -> Boolean,
    ): List<List<Any?>> {
        if (access !is Access.Granted) return emptyList()
        if (onlyId != null && !PairingPayload.PROFILE_ID.matches(onlyId)) return emptyList()
        return profiles
            .filter { onlyId == null || it.id == onlyId }
            .sortedWith(compareBy({ it.pairedAtMillis }, { it.id }))
            .map { row(it, reachable(it.id), callerEnrolled(it.id)) }
    }

    private fun row(p: PcProfile, reachable: Boolean?, enrolled: Boolean): List<Any?> = listOf(
        SCHEMA_VERSION,
        p.id,
        p.name,
        p.user,
        p.hosts.joinToString(","),
        p.sshPort,
        // The host key list of section 1: joined with `;`, no spaces.
        p.hostKeys.joinToString(";"),
        p.capabilities.sorted().joinToString(","),
        p.pairedAtMillis,
        p.lastSeenHost,
        p.lastSeenAtMillis,
        when (reachable) {
            true -> 1
            false -> 0
            null -> REACHABLE_UNKNOWN
        },
        if (enrolled) 1 else 0,
    )
}
