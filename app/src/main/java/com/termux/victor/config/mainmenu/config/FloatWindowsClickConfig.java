package com.termux.victor.config.mainmenu.config;

import static com.termux.victor.config.mainmenu.MainMenuConfig.CODE_BEAUTIFICATION_FUNCTION;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.view.View;

import com.termux.victor.util.UUtils;
import com.termux.R;

public class FloatWindowsClickConfig extends BaseMenuClickConfig {
    @Override
    public int getType() {
        return CODE_BEAUTIFICATION_FUNCTION;
    }

    @Override
    public Drawable getIcon(Context context) {
        return context.getDrawable(R.mipmap.xuanfu_window);
    }

    @Override
    public String getString(Context context) {
        return context.getString(R.string.vs_floating_window);
    }

    @Override
    public void onClick(View view, Context context) {
        // VictorSuite modify {@
        // Open the built-in floating terminal instead of the separate ZeroTermux float plug-in
        // ("com.zero_float.action.ENTER"), which no fleet app provides.
        try {
            Intent intent = new Intent(context, com.termux.victor.floating.FloatLauncherActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            e.printStackTrace();
            UUtils.showMsg(UUtils.getString(R.string.victor_float_open_failed));
        }
        // @}
    }
}
