package com.termux.victor.pc.sftp

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.SftpException
import java.io.InputStream
import java.io.OutputStream

/**
 * [PcSftpChannel] over a connected JSch [ChannelSftp] (docs/REMOTE_PC_PLAN.md section 4, plan PR 7, fifth slice).
 * The caller opens the session with [com.termux.victor.pc.ssh.PcSshSessionConfig] and the `sftp` channel; this class
 * only forwards. Compile-checked only: not run against a real SFTP server or a device.
 *
 * [put] uses `ChannelSftp.OVERWRITE` only after [PcSftpRunner] has checked that the path is free; a symlink is
 * reported as a link and never followed here (`lstat`).
 */
class PcSftpJsch(private val channel: ChannelSftp) : PcSftpChannel {

    override fun list(path: String): List<PcSftpListing.Raw> {
        val out = ArrayList<PcSftpListing.Raw>()
        for (e in channel.ls(path)) {
            val a = e.attrs
            out.add(PcSftpListing.Raw(e.filename, a.isDir, a.size, a.isLink))
        }
        return out
    }

    override fun exists(path: String): Boolean = try {
        channel.lstat(path)
        true
    } catch (e: SftpException) {
        if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) false else throw e
    }

    override fun rename(from: String, to: String) = channel.rename(from, to)

    override fun mkdir(path: String) = channel.mkdir(path)

    override fun rm(path: String) = channel.rm(path)

    override fun rmdir(path: String) = channel.rmdir(path)

    override fun put(data: InputStream, remotePath: String) = channel.put(data, remotePath, ChannelSftp.OVERWRITE)

    override fun get(remotePath: String, out: OutputStream) = channel.get(remotePath, out)
}
