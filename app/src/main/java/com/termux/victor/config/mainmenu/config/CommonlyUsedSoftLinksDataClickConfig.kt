package com.termux.victor.config.mainmenu.config

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.View
import com.termux.victor.util.LogUtils
import com.termux.victor.util.UUtils
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.Permission
import com.hjq.permissions.XXPermissions
import com.termux.R
import com.termux.victor.dialog.SwitchDialog
import com.termux.victor.utils.FileIOUtils
import java.io.File

class CommonlyUsedSoftLinksDataClickConfig: BaseMenuClickConfig() {
    companion object {
        val TAG = CommonlyUsedSoftLinksDataClickConfig::class.simpleName
    }
    override fun getIcon(context: Context?): Drawable? {
        return context?.getDrawable(R.mipmap.link_ico)
    }

    override fun getString(context: Context?): String? {
        return UUtils.getString(R.string.commonly_used_soft_links)
    }

    override fun onClick(view: View?, context: Context?) {
        val switchDialog = SwitchDialog(mContext!!)
        switchDialog.createSwitchDialog(UUtils.getString(R.string.create_soft_links))
        switchDialog.ok?.setOnClickListener {
            switchDialog.dismiss()
            XXPermissions.with(mContext)
                .permission(Permission.WRITE_EXTERNAL_STORAGE)
                .permission(Permission.READ_EXTERNAL_STORAGE)
                .request(object : OnPermissionCallback {
                    override fun onGranted(permissions: List<String>, all: Boolean) {
                        val VictorSuiteLinkPath = FileIOUtils.getXinhaoLinkPath(UUtils.getContext())
                        val file = File(VictorSuiteLinkPath)
                        if (!file.exists()) {
                            if (!file.mkdirs()) {
                                UUtils.showMsg(UUtils.getString(R.string.create_soft_links_fail))
                                LogUtils.d(TAG, "commonShortcuts file mkdirs fail return")
                                return
                            }
                        }

                        val downLoadPath = FileIOUtils.getDownLoadPath()
                        val sdcardPath = FileIOUtils.getSdcardPath()
                        val qqDownloadPath = FileIOUtils.getQQAndroidDownloadPath()
                        val weiXinPath = FileIOUtils.getWeiXinPath()
                        val weiXinAndroidPath = FileIOUtils.getWeiXinAndroidPath()
                        FileIOUtils.setupFileSymlinks(downLoadPath, "$VictorSuiteLinkPath/download")
                        FileIOUtils.setupFileSymlinks(sdcardPath, "$VictorSuiteLinkPath/sdcard")
                        FileIOUtils.setupFileSymlinks(qqDownloadPath, "$VictorSuiteLinkPath/QQDownload")
                        FileIOUtils.setupFileSymlinks(weiXinPath, "$VictorSuiteLinkPath/WXDownload")
                        FileIOUtils.setupFileSymlinks(weiXinAndroidPath, "$VictorSuiteLinkPath/WXAndroidDownload")
                        UUtils.showMsg(UUtils.getString(R.string.vs_success))
                    }

                    override fun onDenied(permissions: List<String>, never: Boolean) {

                    }
                })
        }
        switchDialog.show()
    }
}
