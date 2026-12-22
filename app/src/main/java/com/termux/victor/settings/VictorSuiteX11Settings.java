package com.termux.victor.settings;

import android.content.Intent;
import android.os.Bundle;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.termux.victor.util.UUtils;
import com.termux.R;
import com.termux.app.TermuxService;
import com.termux.victor.x11.X11Companion; // VictorSuite modify: X11 runs in the separate X11 app
import com.termux.victor.x11.X11Scripts;
import com.termux.victor.activity.SwitchActivity;
import com.termux.victor.bean.VsUserBean;
import com.termux.victor.dialog.LoadingDialog;
import com.termux.victor.dialog.SwitchDialog;
import com.termux.victor.ftp.utils.UserSetManage;
import com.termux.victor.url.FileUrl;
import com.termux.victor.utils.UUUtils;
import com.zp.z_file.util.ZFileUUtils;

import java.io.File;

public class VictorSuiteX11Settings extends AppCompatActivity {
    // 内部通道
    private CardView internal_passage;
    // 外部通道
    private CardView external_channels;
    private TextView x11_settings_title;
    private TextView x11_settings_summary;
    private TextView msg_title;
    private CardView msg_title_code_view;
    private ImageView x11_settings_img;
    private CardView vs_termux_x11_settings;
    private boolean mIsEnable = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_victor_suite_x11_settings);
        internal_passage = findViewById(R.id.internal_passage);
        external_channels = findViewById(R.id.external_channels);
        x11_settings_title = findViewById(R.id.x11_settings_title);
        x11_settings_summary = findViewById(R.id.x11_settings_summary);
        x11_settings_img = findViewById(R.id.x11_settings_img);
        vs_termux_x11_settings = findViewById(R.id.vs_termux_x11_settings);
        msg_title = findViewById(R.id.msg_title);
        msg_title_code_view = findViewById(R.id.msg_title_code_view);
        // VictorSuite modify {@ The embedded ("internal channel") X11 was a prebuilt library with no
        // source and has been removed (docs/TESSERA_PLAN.md, T2a). X11 always runs in the separate X11 app.
        internal_passage.setVisibility(View.GONE);
        VsUserBean migrate = UserSetManage.Companion.get().getVsUserBean();
        if (migrate.isInternalPassage()) {
            migrate.setInternalPassage(false);
            UserSetManage.Companion.get().setVsUserBean(migrate);
        }
        switchAisle(false);
        external_channels.setOnClickListener(view -> installAisleFile((isSes) -> {
            UUtils.runOnUIThread(() -> {
                if (isSes) {
                    showCloseDialog();
                }
            });
        }));

        vs_termux_x11_settings.setOnClickListener(view -> {
            if (!X11Companion.INSTANCE.openPreferences(this)) {
                UUtils.showMsg(getString(R.string.x11_install_apk_not));
            }
        });
        // @}
    }

    // VictorSuite modify {@ install the termux-x11 scripts that run the loader inside VictorSuite's APK
    private void installAisleFile(RunnableBoolean runnable) {
        LoadingDialog loadingDialog = new LoadingDialog(this);
        loadingDialog.show();
        UUtils.runOnThread(() -> {
            String failed = X11Scripts.INSTANCE.install();
            UUtils.runOnUIThread(() -> {
                loadingDialog.dismiss();
                if (failed != null) {
                    showInstallLog(getString(R.string.x11_environment_error_x11) + " (" + failed + ")");
                }
            });
            runnable.run(failed == null);
        });
    }
    // @}

    private void showInstallLog(String s) {
        if (msg_title_code_view.getVisibility() == View.GONE) {
            msg_title_code_view.setVisibility(View.VISIBLE);
        }
        msg_title.setText(msg_title.getText() + "\n" + s);
    }
    private void setX11SettingsEnable(boolean isEnable) {
        if (isEnable) {
            x11_settings_title.setTextColor(getColor(R.color.color_ffffff));
            x11_settings_summary.setTextColor(getColor(R.color.color_ffffff));
            mIsEnable = true;
            x11_settings_img.setVisibility(View.VISIBLE);
        } else {
            x11_settings_title.setTextColor(getColor(R.color.color_553E3E3E));
            x11_settings_summary.setTextColor(getColor(R.color.color_553E3E3E));
            x11_settings_img.setVisibility(View.INVISIBLE);
            mIsEnable = false;
        }
    }

    private void switchAisle(boolean isInternalPassage) {
        internal_passage.setCardBackgroundColor(getColor(R.color.color_55000000));
        external_channels.setCardBackgroundColor(getColor(R.color.color_55000000));
        if (isInternalPassage) {
            internal_passage.setCardBackgroundColor(getColor(R.color.color_5548baf3));
            setX11SettingsEnable(true);
        } else {
            external_channels.setCardBackgroundColor(getColor(R.color.color_5548baf3));
            setX11SettingsEnable(true); // VictorSuite modify: the X11 app's own preferences screen
        }
    }

    private void showCloseDialog() {
        SwitchDialog switchDialog = new SwitchDialog(this);
        switchDialog.createSwitchDialog(getString(R.string.x11_dialog_reset));
        switchDialog.getOk().setOnClickListener(view -> {
            new Intent(VictorSuiteX11Settings.this, TermuxService.class).setAction("com.termux.service_stop");
            System.exit(0);
            finish();
        });
        switchDialog.show();
    }

    interface RunnableBoolean {
        void run(boolean isSes);
    }
}
