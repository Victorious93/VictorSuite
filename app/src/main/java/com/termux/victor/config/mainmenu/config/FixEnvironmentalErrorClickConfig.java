package com.termux.victor.config.mainmenu.config;

import static com.termux.victor.config.mainmenu.MainMenuConfig.CODE_X11_FEATURES;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.View;

import com.termux.victor.util.UUtils;
import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.victor.url.FileUrl;
import com.zp.z_file.util.ZFileUUtils;

import java.io.File;

public class FixEnvironmentalErrorClickConfig extends BaseMenuClickConfig {
    @Override
    public int getType() {
        return CODE_X11_FEATURES;
    }

    @Override
    public Drawable getIcon(Context context) {
        return context.getDrawable(R.mipmap.x11_so_install);
    }

    @Override
    public String getString(Context context) {
        return context.getString(R.string.x11_so_install);
    }

    @Override
    public void onClick(View view, Context context) {
        // VictorSuite modify {@ reinstall the termux-x11 scripts (the loader lives in VictorSuite's APK now)
        UUtils.runOnThread(() -> {
            String failed = com.termux.victor.x11.X11Scripts.INSTANCE.install();
            UUtils.runOnUIThread(() -> UUtils.showMsg(context.getString(
                failed == null ? R.string.x11_so_install_ok : R.string.x11_so_install_error)));
        });
        // @}
    }
}
