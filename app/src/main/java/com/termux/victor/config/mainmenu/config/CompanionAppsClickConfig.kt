package com.termux.victor.config.mainmenu.config

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.view.View
import com.termux.R
import com.termux.victor.companions.CompanionAppsActivity
import com.termux.victor.config.mainmenu.MainMenuConfig

/** Left drawer -> Companion Apps. Only verified, owner-published APKs may be offered for installation. */
class CompanionAppsClickConfig : BaseMenuClickConfig() {
    override fun getType(): Int = MainMenuConfig.CODE_COMMON_FUNCTIONS

    override fun getIcon(context: Context?): Drawable? =
        context?.getDrawable(R.mipmap.link_ico)

    override fun getString(context: Context?): String = "Companion Apps"

    override fun onClick(view: View?, context: Context?) {
        if (context == null) return
        context.startActivity(
            Intent(context, CompanionAppsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
