package com.termux.victor.pc.share

import com.termux.victor.theme.FleetThemePins
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Which pinned apps the owner allowed to use My PC (docs/specs/VICTORPC_PAIRING.md section 7.2),
 * kept as one JSON file. A grant is the pair package name + signer, so an app that later shows up
 * with a different signer is not granted. Only apps in [PcConsumerPins.CONSUMERS] can be granted,
 * and a grant whose pin was removed from the table is ignored and not listed. A decline stores
 * nothing, so it never blocks a later ask. Revoking is the My PC "Connected apps" action.
 *
 * Fail closed: [isGranted] answers false when the file is damaged; [grant] and [revoke] throw
 * [IOException] instead of replacing a damaged file. Blocking; keep off the main thread. Use one
 * instance per file. Pure JVM: nothing calls it yet (no consent screen, no provider, no service).
 */
class PcConsentStore(private val file: File) {

    /** True only if this exact package and signer were granted and are still pinned. Never throws. */
    @Synchronized
    fun isGranted(consumer: PcConsumerPins.Consumer): Boolean = try {
        stillPinned(consumer) && read().contains(key(consumer))
    } catch (e: IOException) {
        false
    }

    /** The granted apps that are still pinned, in table order (for the Connected apps list). */
    @Synchronized
    fun granted(): List<PcConsumerPins.Consumer> {
        val keys = read()
        return PcConsumerPins.CONSUMERS.filter { keys.contains(key(it)) }
    }

    /** Records "allow". Refuses (IllegalArgumentException) an app that is not a pinned consumer. */
    @Synchronized
    fun grant(consumer: PcConsumerPins.Consumer) {
        require(stillPinned(consumer)) { "not a pinned consumer" }
        val keys = read()
        if (keys.add(key(consumer))) write(keys)
    }

    /** True if a grant was removed. Removes every grant for that package, whatever its signer. */
    @Synchronized
    fun revoke(packageName: String): Boolean {
        val keys = read()
        val rest = keys.filterTo(LinkedHashSet()) { !it.startsWith("$packageName\n") }
        if (rest.size == keys.size) return false
        write(rest)
        return true
    }

    @Synchronized
    fun revokeAll() {
        read()
        if (file.exists()) write(LinkedHashSet())
    }

    private fun stillPinned(c: PcConsumerPins.Consumer): Boolean =
        PcConsumerPins.CONSUMERS.any {
            it.packageName == c.packageName &&
                FleetThemePins.normalize(it.signer) != null &&
                FleetThemePins.normalize(it.signer) == FleetThemePins.normalize(c.signer)
        }

    /** Package and normalised signer; a package name cannot contain a newline, so this is unambiguous. */
    private fun key(c: PcConsumerPins.Consumer): String = c.packageName + "\n" + FleetThemePins.normalize(c.signer)

    private fun read(): LinkedHashSet<String> {
        if (!file.exists()) return LinkedHashSet()
        try {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            if (root.getInt("schema_version") != SCHEMA_VERSION) throw IOException("unsupported consent file version")
            val array = root.getJSONArray("grants")
            val keys = LinkedHashSet<String>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val pkg = o.getString("package")
                val signer = FleetThemePins.normalize(o.getString("signer"))
                if (pkg.isEmpty() || pkg.any { it.isWhitespace() } || signer == null) throw IOException("invalid consent file")
                if (!keys.add("$pkg\n$signer")) throw IOException("invalid consent file")
            }
            return keys
        } catch (e: JSONException) {
            // The parser's message can quote the file, so it is not passed on.
            throw IOException("malformed consent file")
        }
    }

    private fun write(keys: Set<String>) {
        val grants = JSONArray()
        for (k in keys) {
            val (pkg, signer) = k.split("\n", limit = 2)
            grants.put(JSONObject().put("package", pkg).put("signer", signer))
        }
        val root = JSONObject().put("schema_version", SCHEMA_VERSION).put("grants", grants)
        val temp = File(file.path + ".tmp")
        FileOutputStream(temp).use { out ->
            out.write(root.toString().toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        // Same directory, so this is an atomic replace: a reader sees the old file or the new one.
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("could not save consent")
        }
    }

    private companion object {
        const val SCHEMA_VERSION = 1
    }
}
