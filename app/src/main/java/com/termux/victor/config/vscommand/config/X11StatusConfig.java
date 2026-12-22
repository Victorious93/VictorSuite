package com.termux.victor.config.vscommand.config;

import static com.termux.victor.config.vscommand.config.VsKeyConstants.VS_ID_X11_STATUS;

import android.content.Context;

import com.termux.victor.util.UUtils;
import com.termux.R;
import com.termux.victor.x11.X11Companion;
import com.termux.victor.config.vscommand.VsSocketService;

public class X11StatusConfig extends BaseOkJsonConfig {
    @Override
    public String getCommand(Context context, String command) {
        return null;
    }

    @Override
    public int getId() {
        return VS_ID_X11_STATUS;
    }

    @Override
    public void sendSocketMessage(VsSocketService.ClientHandler clientHandler, Context context) {
        UUtils.runOnUIThread(() -> {
            // VictorSuite modify: X11 runs in the separate X11 app, whose connection state VictorSuite can't
            // read, so this reports whether that app is installed (code 0) or not (code 1).
            boolean installed = X11Companion.INSTANCE.isInstalled(context);
            String json = getJson(installed ? 0 : 1,
                installed ? UUtils.getString(R.string.x11_app_installed) : UUtils.getString(R.string.x11_install_apk_not), "");
            UUtils.runOnThread(() -> {
                clientHandler.sendSocketMessage(json);
            });
        });
    }
}
