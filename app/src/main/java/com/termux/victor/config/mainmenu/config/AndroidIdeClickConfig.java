package com.termux.victor.config.mainmenu.config;


import static com.termux.victor.config.mainmenu.MainMenuConfig.CODE_VS_FEATURES;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.view.View;

import com.termux.R;

/** Opens the built-in VictorSuite workspace. */
public class AndroidIdeClickConfig extends BaseMenuClickConfig {


    @Override
    public int getType() {
        return CODE_VS_FEATURES;
    }

    @Override
    public Drawable getIcon(Context context) {
        return context.getDrawable(R.mipmap.code_view);
    }

    @Override
    public String getString(Context context) {
        return context.getString(R.string.vs_menu_android_ide);
    }

    @Override
    public void onClick(View view, Context context) {
        Intent intent = new Intent(context, com.termux.victor.studio.StudioActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }
}
