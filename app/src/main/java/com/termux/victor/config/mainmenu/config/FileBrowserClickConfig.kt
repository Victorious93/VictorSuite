package com.termux.victor.config.mainmenu.config

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Message
import android.text.TextUtils
import android.view.View
import com.termux.victor.util.LogUtils
import com.termux.victor.util.UUtils
import com.termux.R
import com.termux.app.TermuxActivity
import com.termux.victor.url.FileUrl
import com.termux.victor.engine.VsEngineManage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class FileBrowserClickConfig : BaseMenuClickConfig(){
    companion object {
        val TAG = FileBrowserClickConfig::class.simpleName
    }
    override fun getIcon(context: Context?): Drawable? {
        return context?.getDrawable(R.mipmap.filebrowser_ico)
    }

    override fun getString(context: Context?): String? {
        return UUtils.getString(R.string.vs_network_dir_linux)
    }

    override fun onClick(view: View?, context: Context?) {
        val versionName = VsEngineManage.getVersionName()
        if (TextUtils.isEmpty(versionName)) {
            UUtils.showMsg(UUtils.getString(R.string.vs_engine_not_install))
            // Do not send users to download the third-party VsEngineManage APK from an
            // upstream personal repo (untrusted binary). Feature stays unavailable.
            return
        }

        val mHandler = object :Handler() {
            override fun handleMessage(msg: Message) {
                super.handleMessage(msg)
                LogUtils.d(TAG, "handleMessage handler what: ${msg.what}")
                if (msg.what == VsEngineManage.INSTALL_COMPLETE) {
                    val smsBashrcFile = File(FileUrl.smsBashrcFile)
                    var fileString = UUtils.getFileString(smsBashrcFile)
                    // Victorious Framework: loopback-only start line (see FileBrowserLauncher).
                    fileString = com.termux.victor.utils.FileBrowserLauncher.rewrite(
                        fileString, FileUrl.mainFilesUrl, UUtils.getString(R.string.vs_filebrowser_running_local))
                    UUtils.setFileString(smsBashrcFile, fileString)
                    if (msg?.obj != null) {
                        com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal(msg!!.obj as String?)
                    }
                }
            }
        }
        GlobalScope.launch {
            installFileBrowserIo(mHandler)
        }
    }


    private suspend fun installFileBrowserIo(mHandler: Handler) {
        withContext(Dispatchers.IO) {
            VsEngineManage.installFileBrowser(mHandler)
        }
    }
}
