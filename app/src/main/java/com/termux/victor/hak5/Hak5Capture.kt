package com.termux.victor.hak5

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Plan phase H3: Plunder Bug packet capture to a file. The pure parts live in [Hak5CaptureCommands] so they are unit
 * tested; [Hak5CaptureController] runs them through `su`.
 *
 * What it does and does not do:
 * - Starts only when the user taps Start and confirms; stops on Stop, on the size cap or on the time cap.
 * - Runs `tcpdump` as root on one interface, writing a pcap under `~/captures`. It never sends a packet itself.
 * - It does not mute the Plunder Bug: Hak5's mute script has not been checked on Android yet, so the screen warns
 *   that Android may itself send traffic (for example asking for an address) out of an unmuted tap.
 */
object Hak5CaptureCommands {

    const val MAX_BYTES = 200L * 1024 * 1024
    const val MAX_DURATION_MS = 60L * 60 * 1000
    const val FILE_PREFIX = "plunderbug-"
    const val FILE_SUFFIX = ".pcap"

    private val IFACE = Regex("[A-Za-z0-9_.-]{1,15}")
    private val NAME = Regex("${FILE_PREFIX}[0-9]{8}-[0-9]{6}-[A-Za-z0-9_.-]{1,15}\\${FILE_SUFFIX}")
    private val PID = Regex("[1-9][0-9]{0,9}")

    /** Where tcpdump is looked for, in order: Termux's package, then the ROM. */
    fun tcpdumpCandidates(termuxPrefix: String): List<String> =
        listOf("$termuxPrefix/bin/tcpdump", "/system/xbin/tcpdump", "/system/bin/tcpdump")

    fun isValidInterface(name: String): Boolean = IFACE.matches(name)

    /** File name for a capture started at [epochMs] on [iface], in UTC so names sort by time. */
    fun fileName(epochMs: Long, iface: String): String {
        require(isValidInterface(iface)) { "bad interface name" }
        val f = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return "$FILE_PREFIX${f.format(Date(epochMs))}-$iface$FILE_SUFFIX"
    }

    fun isCaptureFileName(name: String): Boolean = NAME.matches(name)

    /**
     * The root shell script that starts the capture. It writes its own PID to [pidFile] and then `exec`s tcpdump, so
     * that PID is tcpdump's and [stopScript] can signal it. Every argument is checked and single-quoted.
     */
    fun startScript(tcpdump: String, iface: String, outFile: File, pidFile: File): String {
        require(isValidInterface(iface)) { "bad interface name" }
        require(isCaptureFileName(outFile.name)) { "bad capture file name" }
        require(tcpdump.startsWith("/") && !tcpdump.contains("..")) { "bad tcpdump path" }
        return "echo \$\$ > ${q(pidFile.path)}; exec ${q(tcpdump)} -i ${q(iface)} -n -U -s 0 -w ${q(outFile.path)}"
    }

    /** Stops tcpdump with SIGINT (it flushes and closes the file), then hands the file to the app's user. */
    fun stopScript(pid: String, outFile: File, uid: Int): String {
        require(PID.matches(pid)) { "bad pid" }
        require(isCaptureFileName(outFile.name)) { "bad capture file name" }
        require(uid > 0) { "bad uid" }
        return "kill -INT $pid; sleep 1; chown $uid:$uid ${q(outFile.path)}; chmod 600 ${q(outFile.path)}"
    }

    fun parsePid(raw: String?): String? = raw?.trim()?.takeIf { PID.matches(it) }

    /** True once a running capture should be stopped by the caps. */
    fun overCap(bytes: Long, startedAtMs: Long, nowMs: Long): Boolean =
        bytes >= MAX_BYTES || nowMs - startedAtMs >= MAX_DURATION_MS

    /** Capture files in [dir], newest first. Anything not named like a capture is ignored. */
    fun list(dir: File): List<File> =
        (dir.listFiles() ?: emptyArray()).filter { it.isFile && isCaptureFileName(it.name) }.sortedByDescending { it.name }

    /** Audit-log detail without paths beyond the file name. */
    fun auditDetail(iface: String, file: File): String = "if=$iface file=${file.name}"

    private fun q(s: String): String {
        require(!s.contains('\'') && !s.contains('\n') && !s.contains('\u0000')) { "unsafe shell argument" }
        return "'$s'"
    }
}

/**
 * Runs one capture at a time through `su`. Not thread-safe on its own; the activity calls it from one executor.
 */
class Hak5CaptureController(
    private val capturesDir: File,
    private val termuxPrefix: String,
    private val appUid: Int,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class Running(val iface: String, val file: File, val pid: String, val startedAtMs: Long)

    sealed interface StartResult {
        data class Started(val running: Running) : StartResult
        data class Failed(val reason: String) : StartResult
    }

    var running: Running? = null
        private set

    private var process: Process? = null

    fun findTcpdump(): String? = Hak5CaptureCommands.tcpdumpCandidates(termuxPrefix).firstOrNull { File(it).canExecute() }

    fun start(iface: String): StartResult {
        if (running != null) return StartResult.Failed("A capture is already running")
        if (!Hak5CaptureCommands.isValidInterface(iface)) return StartResult.Failed("Bad interface name")
        val tcpdump = findTcpdump()
            ?: return StartResult.Failed("tcpdump not found. Install it in the terminal with: pkg install tcpdump")
        if (!capturesDir.isDirectory && !capturesDir.mkdirs()) return StartResult.Failed("Could not create ${capturesDir.path}")
        val now = clock()
        val out = File(capturesDir, Hak5CaptureCommands.fileName(now, iface))
        val pidFile = File(capturesDir, ".capture.pid").apply { delete() }
        val script = Hak5CaptureCommands.startScript(tcpdump, iface, out, pidFile)
        val p = try {
            ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
        } catch (e: Exception) {
            return StartResult.Failed("Root is not available")
        }
        var pid: String? = null
        val deadline = clock() + 5_000
        while (clock() < deadline) {
            pid = Hak5CaptureCommands.parsePid(runCatching { pidFile.readText() }.getOrNull())
            if (pid != null || !alive(p)) break
            Thread.sleep(100)
        }
        if (pid == null || !alive(p)) {
            val msg = runCatching { p.inputStream.bufferedReader().readText().take(200) }.getOrDefault("")
            p.destroy()
            return StartResult.Failed(if (msg.isBlank()) "Capture did not start (root denied?)" else msg.trim())
        }
        process = p
        val r = Running(iface, out, pid, now)
        running = r
        return StartResult.Started(r)
    }

    /** Stops the running capture, if any, and returns its file. */
    fun stop(): File? {
        val r = running ?: return null
        try {
            ProcessBuilder("su", "-c", Hak5CaptureCommands.stopScript(r.pid, r.file, appUid))
                .redirectErrorStream(true).start().waitFor()
        } catch (_: Exception) {
            // fall through: destroy the su process below so nothing keeps running from our side
        }
        process?.destroy()
        process = null
        running = null
        File(capturesDir, ".capture.pid").delete()
        return r.file
    }

    /** Called on a timer: stops at the size or time cap. Returns true if it stopped the capture. */
    fun enforceCaps(): Boolean {
        val r = running ?: return false
        val p = process
        if (p != null && !alive(p)) {
            stop()
            return true
        }
        if (Hak5CaptureCommands.overCap(r.file.length(), r.startedAtMs, clock())) {
            stop()
            return true
        }
        return false
    }

    /** `Process.isAlive` needs API 26; VictorSuite runs from API 23. */
    private fun alive(p: Process): Boolean = try {
        p.exitValue()
        false
    } catch (_: IllegalThreadStateException) {
        true
    }
}
