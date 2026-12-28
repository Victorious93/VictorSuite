package com.termux.victor.pc.sftp

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * The seam between the SFTP browser and a real SFTP connection (docs/REMOTE_PC_PLAN.md section 4, plan PR 7,
 * fifth slice). [PcSftpJsch] is the JSch `ChannelSftp` adapter; tests use a fake. Paths are absolute remote paths
 * that already passed [PcSftpPath].
 */
interface PcSftpChannel {
    fun list(path: String): List<PcSftpListing.Raw>
    fun exists(path: String): Boolean
    fun rename(from: String, to: String)
    fun mkdir(path: String)
    fun rm(path: String)
    fun rmdir(path: String)
    /** Writes [data] to [remotePath]; the caller has already checked that the path is free. */
    fun put(data: InputStream, remotePath: String)
    /** Streams the file at [remotePath] into [out]; the caller closes [out]. */
    fun get(remotePath: String, out: OutputStream)
}

/**
 * Runs one [PcSftpOps.Plan] on a [PcSftpChannel]. Pure JVM; nothing calls it yet and it has not run against a real
 * SFTP server.
 *
 * Fail closed: a refused plan is never run; a delete only runs when the owner confirmed the text from
 * [PcSftpOps.Plan.Delete.confirmText]; the target of a rename, new folder or upload is checked again just before
 * the write ([PcSftpChannel.exists]) so a file that appeared after the listing is not overwritten; paths are
 * re-validated and `/` is never a delete target. A server error becomes [Outcome.Failed] carrying only the
 * exception class name, never the server's text (the PC is not trusted and the text could hold a path or control
 * characters).
 */
object PcSftpRunner {

    sealed class Outcome {
        object Done : Outcome()
        object NeedsConfirmation : Outcome()
        object MissingUploadData : Outcome()
        data class Refused(val reason: PcSftpOps.Refusal) : Outcome()
        /** The target appeared since the listing; nothing was written. */
        object TargetExists : Outcome()
        /** A download went past the byte limit and was stopped; the caller must delete what it wrote. */
        object TooLarge : Outcome()
        data class Failed(val errorClass: String) : Outcome()
    }

    fun run(
        channel: PcSftpChannel,
        plan: PcSftpOps.Plan,
        confirmedDelete: Boolean = false,
        uploadData: InputStream? = null,
    ): Outcome {
        return try {
            when (plan) {
                is PcSftpOps.Plan.Refused -> Outcome.Refused(plan.reason)
                is PcSftpOps.Plan.Rename -> {
                    if (!valid(plan.from) || !valid(plan.to)) return Outcome.Refused(PcSftpOps.Refusal.BAD_NAME)
                    if (channel.exists(plan.to)) return Outcome.TargetExists
                    channel.rename(plan.from, plan.to)
                    Outcome.Done
                }
                is PcSftpOps.Plan.Mkdir -> {
                    if (!valid(plan.path)) return Outcome.Refused(PcSftpOps.Refusal.BAD_NAME)
                    if (channel.exists(plan.path)) return Outcome.TargetExists
                    channel.mkdir(plan.path)
                    Outcome.Done
                }
                is PcSftpOps.Plan.Delete -> {
                    if (plan.path == "/" || !valid(plan.path)) return Outcome.Refused(PcSftpOps.Refusal.ROOT)
                    if (!confirmedDelete) return Outcome.NeedsConfirmation
                    if (plan.isDir) channel.rmdir(plan.path) else channel.rm(plan.path)
                    Outcome.Done
                }
                is PcSftpOps.Plan.Upload -> {
                    val data = uploadData ?: return Outcome.MissingUploadData
                    if (!valid(plan.remotePath)) return Outcome.Refused(PcSftpOps.Refusal.BAD_NAME)
                    if (channel.exists(plan.remotePath)) return Outcome.TargetExists
                    channel.put(data, plan.remotePath)
                    Outcome.Done
                }
            }
        } catch (e: Exception) {
            Outcome.Failed(e.javaClass.simpleName)
        }
    }

    /** Default cap for one download: 2 GiB. */
    const val MAX_DOWNLOAD_BYTES: Long = 2L * 1024 * 1024 * 1024

    /**
     * Downloads [remotePath] into [out], stopping with [Outcome.TooLarge] once more than [maxBytes] would be
     * written (the stream is cut off at the limit, so at most [maxBytes] reach [out]). The path must be canonical
     * and not `/`. [out] is not closed here, and the caller picks the local file name (see [PcSftpTransfer]) and
     * removes a partial file on any outcome other than [Outcome.Done].
     */
    fun download(
        channel: PcSftpChannel,
        remotePath: String,
        out: OutputStream,
        maxBytes: Long = MAX_DOWNLOAD_BYTES,
    ): Outcome {
        if (remotePath == "/" || !valid(remotePath) || maxBytes < 0) return Outcome.Refused(PcSftpOps.Refusal.BAD_NAME)
        val limited = LimitedOutputStream(out, maxBytes)
        return try {
            channel.get(remotePath, limited)
            Outcome.Done
        } catch (e: Exception) {
            if (limited.exceeded) Outcome.TooLarge else Outcome.Failed(e.javaClass.simpleName)
        }
    }

    private class LimitedOutputStream(private val out: OutputStream, private val max: Long) : OutputStream() {
        private var written = 0L
        var exceeded = false
            private set

        override fun write(b: Int) {
            check(1)
            out.write(b)
            written++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            check(len.toLong())
            out.write(b, off, len)
            written += len
        }

        override fun flush() = out.flush()

        private fun check(n: Long) {
            if (written + n > max) {
                exceeded = true
                throw IOException("limit")
            }
        }
    }

    private fun valid(path: String): Boolean = PcSftpPath.normalize(path) == path
}
