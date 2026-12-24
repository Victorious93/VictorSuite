package com.termux.victor.config.mainmenu.config;

import static com.termux.victor.config.mainmenu.MainMenuConfig.CODE_VS_FEATURES;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import android.view.View;
import com.termux.R;
import com.termux.victor.url.FileUrl;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Copy the developer kit on explicit selection. Never submit text to a terminal session. */
public class ExtensionKitClickConfig extends BaseMenuClickConfig {
    @Override public int getType() { return CODE_VS_FEATURES; }
    @Override public Drawable getIcon(Context context) { return context.getDrawable(R.mipmap.code_view); }
    @Override public String getString(Context context) { return "VictorExtensions"; }

    @Override public void onClick(View view, Context context) {
        Context app = context.getApplicationContext();
        new Thread(() -> {
            String message;
            try {
                File home = new File(FileUrl.INSTANCE.getMainHomeUrl());
                File kit = new File(home, "victor-extensions");
                if (!home.isDirectory()) {
                    message = "Finish terminal setup first.";
                } else if (!kit.mkdir()) {
                    message = kit.exists() ? "~/victor-extensions exists. No files replaced."
                        : "Could not create ~/victor-extensions.";
                } else {
                    for (String name : new String[]{"victor_extensions.py", "README.md", "publisher.py", "vext.py"}) {
                        File target = new File(kit, name);
                        if (!target.createNewFile()) throw new IOException("File exists");
                        try (InputStream in = app.getAssets().open("victor-extensions/" + name);
                             FileOutputStream out = new FileOutputStream(target)) {
                            byte[] buffer = new byte[8192];
                            int n;
                            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                        }
                    }
                    message = "Kit ready. Run python ~/victor-extensions/vext.py --help";
                }
            } catch (IOException | SecurityException e) {
                message = "Incomplete kit. Check storage and move ~/victor-extensions before retrying.";
            }
            String result = message;
            new Handler(Looper.getMainLooper()).post(() ->
                Toast.makeText(app, result, Toast.LENGTH_LONG).show());
        }, "ExtensionKitCopy").start();
    }
}
