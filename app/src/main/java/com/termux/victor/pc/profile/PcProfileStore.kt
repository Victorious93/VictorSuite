package com.termux.victor.pc.profile

import com.termux.victor.pc.crypto.SshWire
import com.termux.victor.pc.model.PairingPayload
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * One paired PC (docs/specs/VICTORPC_PAIRING.md section 4). Public data only: there is deliberately
 * no field for the pairing token, a private key or a password.
 */
data class PcProfile(
    val id: String,
    val name: String,
    val user: String,
    val hosts: List<String>,
    val sshPort: Int,
    val hostKeys: List<String>,
    val capabilities: Set<String>,
    val pairedAtMillis: Long,
    val lastSeenHost: String? = null,
    val lastSeenAtMillis: Long? = null,
) {
    /** The same field rules as the QR payload, so nothing enters the store that pairing would refuse. */
    fun isValid(): Boolean =
        PairingPayload.PROFILE_ID.matches(id) &&
            PairingPayload.isDisplayName(name) &&
            PairingPayload.USER.matches(user) &&
            hosts.size in 1..8 && hosts.all { PairingPayload.isHost(it) } &&
            sshPort in 1..65535 &&
            hostKeys.isNotEmpty() && hostKeys.all { SshWire.isHostKeyForm(it) } &&
            PairingPayload.KNOWN_CAPABILITIES.containsAll(capabilities) &&
            pairedAtMillis >= 0 &&
            (lastSeenHost == null) == (lastSeenAtMillis == null) &&
            (lastSeenHost == null || lastSeenHost in hosts)
}

/**
 * The paired PCs, kept as one JSON file. Every method that reads throws [IOException] if the file is
 * unreadable, malformed or from another version, so a damaged file is never silently replaced by an
 * empty list. Blocking; callers must stay off the main thread. Use one instance per file.
 */
class PcProfileStore(private val file: File) {

    /** All profiles, oldest pairing first (the provider order, spec section 5). */
    @Synchronized
    fun all(): List<PcProfile> = read().sortedBy { it.pairedAtMillis }

    @Synchronized
    fun get(id: String): PcProfile? = read().firstOrNull { it.id == id }

    /** Adds the profile, or replaces the one with the same id (re-pairing). */
    @Synchronized
    fun put(profile: PcProfile) {
        require(profile.isValid()) { "invalid profile" }
        write(read().filter { it.id != profile.id } + profile)
    }

    /** True if a profile was removed. The caller still has to delete its Keystore key. */
    @Synchronized
    fun remove(id: String): Boolean {
        val profiles = read()
        val rest = profiles.filter { it.id != id }
        if (rest.size == profiles.size) return false
        write(rest)
        return true
    }

    /** Records that [host] answered with a pinned key. False for an unknown profile or host. */
    @Synchronized
    fun markSeen(id: String, host: String, atMillis: Long): Boolean {
        val profile = get(id) ?: return false
        if (host !in profile.hosts) return false
        put(profile.copy(lastSeenHost = host, lastSeenAtMillis = atMillis))
        return true
    }

    private fun read(): List<PcProfile> {
        if (!file.exists()) return emptyList()
        try {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            if (root.getInt("schema_version") != SCHEMA_VERSION) throw IOException("unsupported profile file version")
            val array = root.getJSONArray("profiles")
            val profiles = (0 until array.length()).map { fromJson(array.getJSONObject(it)) }
            if (!profiles.all { it.isValid() } || profiles.map { it.id }.toSet().size != profiles.size) {
                throw IOException("invalid profile file")
            }
            return profiles
        } catch (e: JSONException) {
            // The parser's message can quote the file, so it is not passed on.
            throw IOException("malformed profile file")
        }
    }

    private fun write(profiles: List<PcProfile>) {
        val root = JSONObject()
            .put("schema_version", SCHEMA_VERSION)
            .put("profiles", JSONArray(profiles.map { toJson(it) }))
        val temp = File(file.path + ".tmp")
        FileOutputStream(temp).use { out ->
            out.write(root.toString().toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        // Same directory, so this is an atomic replace: a reader sees the old file or the new one.
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("could not save profiles")
        }
    }

    private fun toJson(p: PcProfile): JSONObject = JSONObject()
        .put("profile_id", p.id)
        .put("name", p.name)
        .put("user", p.user)
        .put("hosts", JSONArray(p.hosts))
        .put("port", p.sshPort)
        .put("host_keys", JSONArray(p.hostKeys))
        .put("caps", JSONArray(p.capabilities.sorted()))
        .put("paired_at", p.pairedAtMillis)
        .put("last_seen_host", p.lastSeenHost)
        .put("last_seen_at", p.lastSeenAtMillis)

    private fun fromJson(o: JSONObject): PcProfile = PcProfile(
        id = o.getString("profile_id"),
        name = o.getString("name"),
        user = o.getString("user"),
        hosts = strings(o.getJSONArray("hosts")),
        sshPort = o.getInt("port"),
        hostKeys = strings(o.getJSONArray("host_keys")),
        capabilities = strings(o.getJSONArray("caps")).toSet(),
        pairedAtMillis = o.getLong("paired_at"),
        lastSeenHost = if (o.has("last_seen_host")) o.getString("last_seen_host") else null,
        lastSeenAtMillis = if (o.has("last_seen_at")) o.getLong("last_seen_at") else null,
    )

    private fun strings(array: JSONArray): List<String> = (0 until array.length()).map { array.getString(it) }

    private companion object {
        const val SCHEMA_VERSION = 1
    }
}
