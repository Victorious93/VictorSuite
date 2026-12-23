package com.termux.victor.view;

import android.app.Activity;
import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.VideoView;

import androidx.annotation.RequiresApi;

import com.termux.victor.util.UUtils;
import com.termux.R;
import com.termux.victor.ftp.utils.UserSetManage;

public class VictorSuiteBackLayout extends RelativeLayout {
    private View back_color;
    private ImageView back_img;
    private CustomerVideoView back_video;
    private FrameLayout x11_view;

    public VictorSuiteBackLayout(Context context) {
        super(context);
    }

    public VictorSuiteBackLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        initLayout(context);
    }

    public VictorSuiteBackLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initLayout(context);
    }

    public VictorSuiteBackLayout(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        initLayout(context);
    }


    /**
     * VictorSuite
     */
    private void initLayout(Context mContext) {
        View viewLay = UUtils.getViewLay(R.layout.layout_victor_suite);
        back_color = viewLay.findViewById(R.id.back_color);
        back_img = viewLay.findViewById(R.id.back_img);
        back_video = viewLay.findViewById(R.id.back_video);
        x11_view = viewLay.findViewById(R.id.x11_view);
        // VictorSuite modify: the embedded X11 view (prebuilt termux-x11.aar) was removed; X11 runs in the separate X11 app.
        addView(viewLay);
    }

    public View getBackColor() {
        return back_color;
    }

    public ImageView getBackImg() {
        return back_img;
    }

    public VideoView getBackVideo() {
        return back_video;
    }

}
