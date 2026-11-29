package com.termux.victor.url

import android.os.Environment
import com.termux.shared.termux.TermuxConstants
import java.io.File


/**
 *
 * 路径管理
 *
 *
 */
object FileUrl {

    //主目录
    public val mainFilesUrl = TermuxConstants.TERMUX_FILES_DIR_PATH
    public val mainAppUrl = TermuxConstants.TERMUX_INTERNAL_PRIVATE_APP_DATA_DIR_PATH
    public val mainHomeUrl = TermuxConstants.TERMUX_FILES_DIR_PATH + "/home"
    public val mainBinUrl = TermuxConstants.TERMUX_FILES_DIR_PATH + "/usr/bin"
    public val mainConfigUrl = TermuxConstants.TERMUX_FILES_DIR_PATH + "/home/.termux/"
    public val mainConfigImg = TermuxConstants.TERMUX_FILES_DIR_PATH + "/home/.img/"


    // Shared-storage folder name. Older builds used "xinhao".
    private const val LEGACY_HOME_NAME = "xinhao"

    /**
     * One-time move of the old shared-storage folder to the VictorSuite folder so existing
     * backups, VM images and fonts are kept. Does nothing if the old folder is absent or the
     * new one already exists. Needs storage permission; returns true only if it renamed.
     */
    @JvmStatic
    fun migrateLegacyHome(): Boolean {
        return try {
            val legacy = File(Environment.getExternalStorageDirectory(), LEGACY_HOME_NAME)
            legacy.isDirectory && !victorSuiteHome.exists() && legacy.renameTo(victorSuiteHome)
        } catch (e: SecurityException) {
            false
        }
    }

    //主目录
    public val victorSuiteHome = File(Environment.getExternalStorageDirectory(), "/VictorSuite/")
    //恢复目录
    public val victorSuiteData = File(Environment.getExternalStorageDirectory(), "/VictorSuite/data/")
    //APK目录
    public val victorSuiteApk = File(Environment.getExternalStorageDirectory(), "/VictorSuite/apk/")
    //windows目录
    public val victorSuiteWindows = File(Environment.getExternalStorageDirectory(), "/VictorSuite/windows/")
   //命令目录
    public val victorSuiteCommand = File(Environment.getExternalStorageDirectory(), "/VictorSuite/command/")
   //字体目录
    public val victorSuiteFont = File(Environment.getExternalStorageDirectory(), "/VictorSuite/font")
   //iso目录
    public val victorSuiteIso = File(Environment.getExternalStorageDirectory(), "/VictorSuite/iso")
   //mysql目录
    public val victorSuiteMysql = File(Environment.getExternalStorageDirectory(), "/VictorSuite/mysql")
    //online_system 目录
    public val victorSuiteOnlineSystem = File(Environment.getExternalStorageDirectory(), "/VictorSuite/online_system")
   //qemu目录
    public val victorSuiteQemu = File(Environment.getExternalStorageDirectory(), "/VictorSuite/qemu")
   //插件安装目录 (see com.termux.victor.plugin) - each plugin gets a subdirectory named by its id
    public val victorSuitePlugins = File(Environment.getExternalStorageDirectory(), "/VictorSuite/plugins")
   //server目录
    public val victorSuiteServer = File(Environment.getExternalStorageDirectory(), "/VictorSuite/server")
   //share目录
    public val victorSuiteShare = File(Environment.getExternalStorageDirectory(), "/VictorSuite/share")
    //system目录
    public val victorSuiteSystem = File(Environment.getExternalStorageDirectory(), "/VictorSuite/system")
    //web_config
    public val victorSuiteWebConfig = File(Environment.getExternalStorageDirectory(), "/VictorSuite/web_config")
    //模块包目录
    public val victorSuiteModule = File(Environment.getExternalStorageDirectory(), "/VictorSuite/module")
     val victorSuiteWindowsConfig = File(Environment.getExternalStorageDirectory(), "/VictorSuite/windows_config/")

    //官方 sources 路径[源路径]
    public val sourcesUrl = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/etc/apt/sources.list"
    //官方 science 路径[源路径]
    public val scienceUrl = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/etc/apt/sources.list.d/science.list"
    //官方 game 路径[源路径]
    public val gameUrl = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/etc/apt/sources.list.d/game.list"
    //短信工具目录
    public val smsUrl = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/bin/smsread"
    //通讯录工具目录
    public val phoneUrl = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/bin/readcontacts"

    //打开左边工具
    public val openLeft = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/bin/openleftwindow"
    //打开右边工具
    public val openRight = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/bin/openrightwindow"
    //zt通用工具
    public val zt = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/bin/zt"
    //通道文件APK
    public val aislePathAPK = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/libexec/termux-x11/loader.apk"
    public val aislePathAPKPath = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/libexec/termux-x11"
    //通道文件执行脚本
    public val aislePathSh = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/bin/termux-x11"
    //通道文件执行脚本
    public val aislePreferencePathSh = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/bin/termux-x11-preference"
    //通道二进制文
    public val aislePathSo = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/lib/libXlorie.so"
    //定时器目录
    public val timerTermuxDir = "${mainHomeUrl}/.timerdir"
    public val timerTermuxFile = "${mainHomeUrl}/.timerdir/termux_timer.sh"

    public val timerShellDir = "${mainHomeUrl}/.timerdir"
    public val timerShellFile = "${mainHomeUrl}/.timerdir/shell_timer.sh"
    public val timerShellLogDir = "${mainHomeUrl}/.timerdir/log"
    public val timerShellExecDir = "${mainFilesUrl}"
    public val timerShellExecFile = "${mainFilesUrl}/execTermuxEnv.sh"


    //获取短信的目录
    public val smsUrlFile = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/home/sms.txt"
    public val phoneUrlFile = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/home/phone.txt"
    //系统启动脚本目录
    ///data/data/com.termux/files/usr/etc/bash.bashrc  .victorsuite_history
    public val smsBashrcFile = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/etc/bash.bashrc"
    public val smsMotdFile = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/usr/etc/motd"
    // System script directory
    public val smsVsBashrcFileD = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/home/.victorsuite_history"
    //Zero系统脚本
    public val smsVsBashrcFile = "${TermuxConstants.TERMUX_FILES_DIR_PATH}/home/.victorsuite_history/start_command.sh"

    //Headscale / tailnet client directory and scripts
    public val headscaleDir = "${mainHomeUrl}/.headscale"
    public val headscaleConnectScript = "${headscaleDir}/connect.sh"
    public val headscaleDisconnectScript = "${headscaleDir}/disconnect.sh"
    public val headscaleStatusScript = "${headscaleDir}/status.sh"

}
