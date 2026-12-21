package com.termux.victor.hak5

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.UserInfo
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import com.termux.victor.pc.crypto.PcBase64

/**
 * Plan phase H4: read the LAN Turtle's status over SSH. Read-only by construction: the only commands it can run are
 * the fixed ones in [LanTurtleStatus.COMMANDS]; there is no field for a command of the user's own.
 *
 * Host keys are trusted on first use, and only after the user has seen and confirmed the fingerprint: the first
 * connect stops at the key, before any password is sent, and returns [LanTurtleClient.Result.NeedsTrust]. Later
 * connects accept only that pinned key; a different key stops with [LanTurtleClient.Result.KeyChanged].
 */
object LanTurtleStatus {

    data class Command(val label: String, val shell: String)

    /** Fixed read-only commands. Module folder path is the usual one on Hak5 firmware and is not confirmed. */
    val COMMANDS: List<Command> = listOf(
        Command("System", "uname -a"),
        Command("Uptime", "uptime"),
        Command("Addresses", "ip -4 addr show 2>/dev/null || ifconfig"),
        Command("Modules", "ls /etc/turtle/modules 2>/dev/null"),
    )

    const val MAX_OUTPUT_BYTES = 16 * 1024

    private val WRITE_WORDS = Regex("""(^|[\s;|&])(rm|mv|cp|dd|kill|reboot|poweroff|halt|opkg|chmod|chown|mkdir|touch|tee|sed\s+-i|uci\s+set|uci\s+commit|wget|curl|nc|sh\s+-c)(\s|$)""")
    private val REDIRECT_TO_FILE = Regex(""">\s*/(?!dev/null)""")

    /** True if a command could change the device. Used as a guard on [COMMANDS] and in tests. */
    fun looksLikeWrite(shell: String): Boolean = WRITE_WORDS.containsMatchIn(shell) || REDIRECT_TO_FILE.containsMatchIn(shell)

    /**
     * Packet Squirrel Mark II (plan H5): SSH on port 22 at 172.16.32.1 in Arming and Configuration mode, reached from
     * its Target Ethernet port. Same read-only rules as the LAN Turtle.
     */
    val PACKET_SQUIRREL_COMMANDS: List<Command> = listOf(
        Command("System", "uname -a"),
        Command("Uptime", "uptime"),
        Command("Addresses", "ip -4 addr show 2>/dev/null || ifconfig"),
        Command("Storage", "df -h"),
    )

    init {
        require((COMMANDS + PACKET_SQUIRREL_COMMANDS).none { looksLikeWrite(it.shell) }) {
            "Hak5 SSH status commands must be read-only"
        }
    }

    const val PACKET_SQUIRREL_WEB_PORT = 1471

    /** The Packet Squirrel's own web page; only for a host that passed [isValidHost]. */
    fun webUrl(host: String, port: Int = PACKET_SQUIRREL_WEB_PORT): String {
        require(isValidHost(host)) { "bad host" }
        require(port in 1..65535) { "bad port" }
        val h = if (host.contains(':')) "[$host]" else host
        return "http://$h:$port/"
    }

    /** OpenSSH-style fingerprint, `SHA256:` + unpadded base64 of the SHA-256 of the key blob. */
    fun fingerprint(keyBlob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(keyBlob)
        return "SHA256:" + PcBase64.encode(digest, urlSafe = false)
    }

    fun fingerprintOfBase64Key(base64Key: String): String? =
        PcBase64.decode(base64Key.trim().trimEnd('='), urlSafe = false)?.let(::fingerprint)

    enum class KeyCheck { FIRST_USE, MATCH, CHANGED }

    fun checkKey(pinnedFingerprint: String?, seenFingerprint: String): KeyCheck = when {
        pinnedFingerprint.isNullOrBlank() -> KeyCheck.FIRST_USE
        pinnedFingerprint == seenFingerprint -> KeyCheck.MATCH
        else -> KeyCheck.CHANGED
    }

    fun isValidHost(host: String): Boolean = host.matches(Regex("[A-Za-z0-9.:-]{1,253}"))

    /** Module names from `ls`, one per line, blank lines and odd characters dropped. */
    fun parseModules(ls: String): List<String> =
        ls.lineSequence().map { it.trim() }.filter { it.matches(Regex("[A-Za-z0-9_.-]{1,64}")) }.toList()

    /** Caps output and strips control characters other than newline and tab. */
    fun clean(raw: ByteArray): String {
        val text = String(raw, 0, minOf(raw.size, MAX_OUTPUT_BYTES), Charsets.UTF_8)
        return text.filter { it == '\n' || it == '\t' || !it.isISOControl() }.trimEnd()
    }
}

class LanTurtleClient(
    /** The only commands this client will run. Defaults to the LAN Turtle's; the Packet Squirrel passes its own. */
    private val commands: List<LanTurtleStatus.Command> = LanTurtleStatus.COMMANDS,
    private val connectTimeoutMs: Int = 8_000,
    private val commandTimeoutMs: Long = 8_000,
) {
    sealed interface Result {
        /** First connect: show [fingerprint] to the user and call again with it pinned once they confirm. */
        data class NeedsTrust(val fingerprint: String) : Result
        /** The device's key differs from the pinned one: stop, do not log in. */
        data class KeyChanged(val pinned: String, val seen: String) : Result
        data class Ok(val sections: List<Pair<String, String>>, val modules: List<String>) : Result
        data class Failed(val reason: String) : Result
    }

    /** Records the key the server shows and accepts it only if it matches [pinned]. */
    private class PinRepository(private val pinned: String?) : HostKeyRepository {
        var seen: String? = null

        override fun check(host: String?, key: ByteArray?): Int {
            if (key == null) return HostKeyRepository.NOT_INCLUDED
            val fp = LanTurtleStatus.fingerprint(key)
            seen = fp
            return when (LanTurtleStatus.checkKey(pinned, fp)) {
                LanTurtleStatus.KeyCheck.MATCH -> HostKeyRepository.OK
                LanTurtleStatus.KeyCheck.CHANGED -> HostKeyRepository.CHANGED
                LanTurtleStatus.KeyCheck.FIRST_USE -> HostKeyRepository.NOT_INCLUDED
            }
        }

        override fun add(hostkey: HostKey?, ui: UserInfo?) {}
        override fun remove(host: String?, type: String?) {}
        override fun remove(host: String?, type: String?, key: ByteArray?) {}
        override fun getKnownHostsRepositoryID(): String = "victorsuite-hak5-pins"
        override fun getHostKey(): Array<HostKey> = emptyArray()
        override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
    }

    fun readStatus(host: String, port: Int, user: String, password: CharArray?, pinnedFingerprint: String?): Result {
        if (!LanTurtleStatus.isValidHost(host)) return Result.Failed("Bad address")
        if (port !in 1..65535) return Result.Failed("Bad port")
        if (user.isBlank() || user.any { it.isWhitespace() || it.isISOControl() }) return Result.Failed("Bad user name")
        val repo = PinRepository(pinnedFingerprint)
        val jsch = JSch().apply { setHostKeyRepository(repo) }
        val session = jsch.getSession(user, host, port)
        session.setHostKeyRepository(repo)
        session.setConfig("StrictHostKeyChecking", "yes")
        session.setConfig("PreferredAuthentications", "password")
        // Before trust there is no password to send: the key check fails first and nothing reaches the device.
        if (!pinnedFingerprint.isNullOrBlank() && password != null) session.setPassword(String(password))
        return try {
            session.connect(connectTimeoutMs)
            require(commands.none { LanTurtleStatus.looksLikeWrite(it.shell) }) { "read-only commands only" }
            val sections = commands.map { c -> c.label to run(session, c.shell) }
            val modules = LanTurtleStatus.parseModules(sections.firstOrNull { it.first == "Modules" }?.second ?: "")
            Result.Ok(sections.filter { it.first != "Modules" }, modules)
        } catch (e: JSchException) {
            val seen = repo.seen
            when {
                seen != null && pinnedFingerprint.isNullOrBlank() -> Result.NeedsTrust(seen)
                seen != null && pinnedFingerprint != seen -> Result.KeyChanged(pinnedFingerprint!!, seen)
                (e.message ?: "").contains("Auth", ignoreCase = true) -> Result.Failed("Wrong user name or password")
                else -> Result.Failed("Could not reach the LAN Turtle")
            }
        } catch (e: java.io.IOException) {
            Result.Failed("Could not reach the LAN Turtle")
        } finally {
            session.disconnect()
        }
    }

    private fun run(session: com.jcraft.jsch.Session, shell: String): String {
        require(commands.any { it.shell == shell }) { "only fixed status commands may run" }
        val ch = session.openChannel("exec") as ChannelExec
        val out = ByteArrayOutputStream()
        ch.setCommand(shell)
        ch.outputStream = null
        ch.setErrStream(ByteArrayOutputStream())
        val input = ch.inputStream
        ch.connect(connectTimeoutMs)
        val deadline = System.currentTimeMillis() + commandTimeoutMs
        val buf = ByteArray(4096)
        try {
            while (System.currentTimeMillis() < deadline && out.size() < LanTurtleStatus.MAX_OUTPUT_BYTES) {
                while (input.available() > 0) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                if (ch.isClosed && input.available() == 0) break
                Thread.sleep(50)
            }
        } finally {
            ch.disconnect()
        }
        return LanTurtleStatus.clean(out.toByteArray())
    }
}
