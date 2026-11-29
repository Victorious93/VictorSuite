package com.termux.app;

import com.termux.victor.util.OtherPrefs;
import androidx.activity.OnBackPressedCallback;
import static com.termux.victor.config.vscommand.VsSocketService.VS_COMMAND_ACTIVITY_ACTION;
import static com.termux.victor.config.vscommand.VsSocketService.VS_COMMAND_SERVICES_ACTION;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.hardware.usb.UsbManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.text.TextUtils;
import android.util.Log;
import android.view.ContextMenu;
import android.view.ContextMenu.ContextMenuInfo;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import com.billy.android.swipe.SmartSwipe;
import com.billy.android.swipe.SmartSwipeWrapper;
import com.billy.android.swipe.SwipeConsumer;
import com.billy.android.swipe.consumer.DrawerConsumer;
import com.billy.android.swipe.consumer.SlidingConsumer;
// VictorSuite add {@
import com.termux.victor.victorfiles.VictorFilesPanel;
import com.termux.victor.theme.FleetThemeBinding; // VictorSuite add: fleet theme
// @}
import com.billy.android.swipe.listener.SimpleSwipeListener;
import com.termux.victor.util.BaseHttpUtils;
import com.termux.victor.util.HttpResponseListenerBase;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.termux.victor.util.LogUtils;
import com.termux.victor.util.UUtils;
import com.google.gson.Gson;
import com.hjq.permissions.OnPermissionCallback;
import com.hjq.permissions.Permission;
import com.hjq.permissions.XXPermissions;
import com.lzy.okgo.model.Response;
import com.termux.R;
import com.termux.filepicker.TermuxFileReceiverActivity;
import com.termux.app.terminal.TermuxActivityRootView;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.app.terminal.io.TermuxTerminalExtraKeys;
import com.termux.shared.activities.ReportActivity;

import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.data.DataUtils;
import com.termux.shared.data.IntentUtils;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY;
import com.termux.app.activities.HelpActivity;
import com.termux.app.activities.SettingsActivity;

import com.termux.app.terminal.TermuxSessionsListViewController;
import com.termux.app.terminal.io.TerminalToolbarViewPager;
import com.termux.app.terminal.TermuxTerminalViewClient;

import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxUtils;
import com.termux.shared.termux.crash.TermuxCrashUtils;
import com.termux.shared.termux.extrakeys.ExtraKeysView;
import com.termux.shared.termux.interact.TextInputDialogUtils;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
import com.termux.shared.termux.theme.TermuxThemeUtils;
import com.termux.shared.theme.NightMode;
import com.termux.shared.view.KeyboardUtils;
import com.termux.shared.view.ViewUtils;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalRenderer;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;
import com.termux.x11.MainActivity;
import com.termux.victor.activity.EditTextActivity;
import com.termux.victor.background.FireworkView;
import com.termux.victor.bean.EditPromptBean;
import com.termux.victor.bean.ZDYDataBean;
import com.termux.victor.bean.VsUserBean;
import com.termux.victor.broadcast.LocalReceiver;
import com.termux.victor.code.CodeString;
import com.termux.victor.config.VsLinks;
import com.termux.victor.config.mainmenu.MainMenuConfig;
import com.termux.victor.config.mainmenu.config.CompanionAppsClickConfig;
import com.termux.victor.config.mainmenu.config.MainMenuClickConfig;
import com.termux.victor.config.mainmenu.XMLMainMenuConfig;
import com.termux.victor.config.mainmenu.data.MainMenuCategoryData;
import com.termux.victor.config.mainmenu.view.adapter.MainMenuAdapter;
import com.termux.victor.config.other.VsGitHubVersion;
import com.termux.victor.config.vscommand.config.XmlMenuConfig;
// VictorSuite modify {@ the in-app AI chat was replaced by the DroidCommand AI app
import com.termux.victor.droidcommand.DroidCommandAi;
// @}
import com.termux.victor.deepseek.markdown.MarkDownAPI;
import com.termux.victor.dialog.BeautifySettingDialog;
import com.termux.victor.dialog.CommonCommandsDialog;
import com.termux.victor.dialog.DownLoadDialogBoom;
import com.termux.victor.dialog.LoadingDialog;
import com.termux.victor.dialog.ProtocolDialog;
import com.termux.victor.dialog.SwitchDialog;
import com.termux.victor.ftp.utils.UserSetManage;
import com.termux.victor.otg.OTGManager;
import com.termux.victor.settings.VsSettingsActivity;
import com.termux.victor.config.vscommand.VsSocketService;
import com.termux.victor.config.vscommand.config.VsKeyConstants;
import com.termux.victor.url.FileUrl;
import com.termux.victor.utils.FileHttpUtils;
import com.termux.victor.utils.FileIOUtils;
import com.termux.victor.utils.IsInstallCommand;
import com.termux.victor.utils.PhoneUtils;
import com.termux.victor.utils.SingletonCommunicationUtils;
import com.termux.victor.utils.SmsUtils;
import com.termux.victor.utils.UUUtils;
import com.termux.victor.utils.VideoUtils;
import com.termux.victor.utils.WindowUtils;
import com.termux.victor.view.BoomWindow;
import com.termux.victor.engine.VsEngineManage;
import com.zp.z_file.ui.ZFileListFragment;
import com.zp.z_file.victor.VsFileConfig;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import io.noties.markwon.Markwon;

/**
 * A terminal emulator activity.
 * <p/>
 * See
 * <ul>
 * <li>http://www.mongrel-phones.com.au/default/how_to_make_a_local_service_and_bind_to_it_in_android</li>
 * <li>https://code.google.com/p/android/issues/detail?id=6426</li>
 * </ul>
 * about memory leaks.
 */
 // VictorSuite add {@
 //public final class TermuxActivity extends AppCompatActivity implements ServiceConnection {
public final class TermuxActivity extends AppCompatActivity implements ServiceConnection, View.OnClickListener, TerminalView.DoubleClickListener, SingletonCommunicationUtils.SingletonCommunicationListener {
 //@}
    /**
     * The connection to the {@link TermuxService}. Requested in {@link #onCreate(Bundle)} with a call to
     * {@link #bindService(Intent, ServiceConnection, int)}, and obtained and stored in
     * {@link #onServiceConnected(ComponentName, IBinder)}.
     */
    TermuxService mTermuxService;

    /**
     * The {@link TerminalView} shown in  {@link TermuxActivity} that displays the terminal.
     */
    TerminalView mTerminalView;

    /**
     *  The {@link TerminalViewClient} interface implementation to allow for communication between
     *  {@link TerminalView} and {@link TermuxActivity}.
     */
    TermuxTerminalViewClient mTermuxTerminalViewClient;

    /**
     * The {@link TerminalSessionClient} interface implementation to allow for communication between
     * {@link TerminalSession} and {@link TermuxActivity}.
     */
	// VictorSuite modify {@
    public TermuxTerminalSessionActivityClient mTermuxTerminalSessionActivityClient;
	// @}

    /**
     * Termux app shared preferences manager.
     */
    private TermuxAppSharedPreferences mPreferences;

    /**
     * Termux app SharedProperties loaded from termux.properties
     */
    private TermuxAppSharedProperties mProperties;

    /**
     * The root view of the {@link TermuxActivity}.
     */
    TermuxActivityRootView mTermuxActivityRootView;

    /**
     * The space at the bottom of {@link @mTermuxActivityRootView} of the {@link TermuxActivity}.
     */
    View mTermuxActivityBottomSpaceView;

    /**
     * The terminal extra keys view.
     */
    ExtraKeysView mExtraKeysView;

    /**
	 * The client for the {@link #mExtraKeysView}.
     */
    TermuxTerminalExtraKeys mTermuxTerminalExtraKeys;

    /**
     * The termux sessions list controller.
     */
    TermuxSessionsListViewController mTermuxSessionListViewController;

    /**
     * The {@link TermuxActivity} broadcast receiver for various things like terminal style configuration changes.
     */
    private final BroadcastReceiver mTermuxActivityBroadcastReceiver = new TermuxActivityBroadcastReceiver();

    /**
     * The last toast shown, used cancel current toast before showing new in {@link #showToast(String, boolean)}.
     */
    Toast mLastToast;

    /**
     * If between onResume() and onStop(). Note that only one session is in the foreground of the terminal view at the
     * time, so if the session causing a change is not in the foreground it should probably be treated as background.
     */
    private boolean mIsVisible;

    /**
     * If onResume() was called after onCreate().
     */
    private boolean mIsOnResumeAfterOnCreate = false;

    /**
     * If activity was restarted like due to call to {@link #recreate()} after receiving
     * {@link TERMUX_ACTIVITY#ACTION_RELOAD_STYLE}, system dark night mode was changed or activity
     * was killed by android.
     */
    private boolean mIsActivityRecreated = false;

    /**
     * The {@link TermuxActivity} is in an invalid state and must not be run.
     */
    private boolean mIsInvalidState;

    private int mNavBarHeight;
	// VictorSuite modify {@
	//  private float mTerminalToolbarDefaultHeight;
    private int mTerminalToolbarDefaultHeight;
    public boolean mInternalPassage;
	// @}


    private static final int CONTEXT_MENU_SELECT_URL_ID = 0;
    private static final int CONTEXT_MENU_SHARE_TRANSCRIPT_ID = 1;
    private static final int CONTEXT_MENU_SHARE_SELECTED_TEXT = 10;
    private static final int CONTEXT_MENU_AUTOFILL_USERNAME = 11;
    private static final int CONTEXT_MENU_AUTOFILL_PASSWORD = 2;
    private static final int CONTEXT_MENU_RESET_TERMINAL_ID = 3;
    private static final int CONTEXT_MENU_KILL_PROCESS_ID = 4;
    private static final int CONTEXT_MENU_STYLING_ID = 5;
    private static final int CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON = 6;
    private static final int CONTEXT_MENU_HELP_ID = 7;
    private static final int CONTEXT_MENU_SETTINGS_ID = 8;
    private static final int CONTEXT_MENU_REPORT_ID = 9;


    private static final String ARG_TERMINAL_TOOLBAR_TEXT_INPUT = "terminal_toolbar_text_input";
    private static final String ARG_ACTIVITY_RECREATED = "activity_recreated";

    private static final String LOG_TAG = "TermuxActivity";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Logger.logDebug(LOG_TAG, "onCreate");
        mIsOnResumeAfterOnCreate = true;

        if (savedInstanceState != null)
            mIsActivityRecreated = savedInstanceState.getBoolean(ARG_ACTIVITY_RECREATED, false);

        // Delete ReportInfo serialized object files from cache older than 14 days
        ReportActivity.deleteReportInfoFilesOlderThanXDays(this, 14, false);

        // Load Termux app SharedProperties from disk
        mProperties = TermuxAppSharedProperties.getProperties();
        reloadProperties();

        setActivityTheme();

        super.onCreate(savedInstanceState);
        getOnBackPressedDispatcher().addCallback(this, mBackCallback); // VictorSuite add

        setContentView(R.layout.activity_termux);

        // Load termux shared preferences
        // This will also fail if TermuxConstants.TERMUX_PACKAGE_NAME does not equal applicationId
        mPreferences = TermuxAppSharedPreferences.build(this, true);
        if (mPreferences == null) {
            // An AlertDialog should have shown to kill the app, so we don't continue running activity code
            mIsInvalidState = true;
            return;
        }

        setMargins();

        mTermuxActivityRootView = findViewById(R.id.activity_termux_root_view);
        mTermuxActivityRootView.setActivity(this);
        mTermuxActivityBottomSpaceView = findViewById(R.id.activity_termux_bottom_space_view);
        mTermuxActivityRootView.setOnApplyWindowInsetsListener(new TermuxActivityRootView.WindowInsetsListener());

        View content = findViewById(android.R.id.content);
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            mNavBarHeight = insets.getSystemWindowInsetBottom();
            return insets;
        });

        if (mProperties.isUsingFullScreen()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }

        setTermuxTerminalViewAndClients();

        setTerminalToolbarView(savedInstanceState);

        // VictorSuite add {@
        initVictorSuite();
        // @}
        setSettingsButtonView();

        setNewSessionButtonView();

        setToggleKeyboardView();

        registerForContextMenu(mTerminalView);

        TermuxFileReceiverActivity.updateReceiverComponentsState(this);

        try {
            // Start the {@link TermuxService} and make it run regardless of who is bound to it
            Intent serviceIntent = new Intent(this, TermuxService.class);
            startService(serviceIntent);

            // Attempt to bind to the service, this will call the {@link #onServiceConnected(ComponentName, IBinder)}
            // callback if it succeeds.
            if (!bindService(serviceIntent, this, 0))
                throw new RuntimeException("bindService() failed");
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG,"TermuxActivity failed to start TermuxService", e);
            Logger.showToast(this,
                getString(e.getMessage() != null && e.getMessage().contains("app is in background") ?
                    R.string.error_termux_service_start_failed_bg : R.string.error_termux_service_start_failed_general),
                true);
            mIsInvalidState = true;
            return;
        }

        // Send the {@link TermuxConstants#BROADCAST_TERMUX_OPENED} broadcast to notify apps that Termux
        // app has been opened.
        TermuxUtils.sendTermuxOpenedBroadcast(this);
    }

    @Override
    public void onStart() {
        super.onStart();

        Logger.logDebug(LOG_TAG, "onStart");

        if (mIsInvalidState) return;

        mIsVisible = true;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStart();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onStart();

        if (mPreferences.isTerminalMarginAdjustmentEnabled())
            addTermuxActivityRootViewGlobalLayoutListener();

        registerTermuxActivityBroadcastReceiver();
        // VictorSuite add {@ fleet theme (drawers only, never terminal colours)
        if (mFleetThemeBinding != null) mFleetThemeBinding.onStart();
        // @}
    }

    @Override
    public void onResume() {
        super.onResume();

        Logger.logVerbose(LOG_TAG, "onResume");

        if (mIsInvalidState) return;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onResume();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onResume();

        configureViewVisibility(R.id.terminal_monetbackground, mPreferences.isMonetBackgroundEnabled());
        configureExtraKeysBackground();

        // Check if a crash happened on last run of the app or if a plugin crashed and show a
        // notification with the crash details if it did
        TermuxCrashUtils.notifyAppCrashFromCrashLogFile(this, LOG_TAG);

        mIsOnResumeAfterOnCreate = false;
        // VictorSuite add OTG{@
        onResumeInit();
		// @}

    }

    /** Show or hide the view with the given id. Used for the Monet dynamic-color background toggle. */
    private void configureViewVisibility(int viewId, boolean isVisible) {
        View view = findViewById(viewId);
        if (view != null)
            view.setVisibility(isVisible ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onStop() {
        super.onStop();

        Logger.logDebug(LOG_TAG, "onStop");

        if (mIsInvalidState) return;

        mIsVisible = false;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStop();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onStop();

        removeTermuxActivityRootViewGlobalLayoutListener();

        unregisterTermuxActivityBroadcastReceiver();
        // VictorSuite add {@ fleet theme
        if (mFleetThemeBinding != null) mFleetThemeBinding.onStop();
        // @}
        // VictorSuite add {@
        //getDrawer().closeDrawers();
        getDrawer().smoothClose();
        // @}
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        Logger.logDebug(LOG_TAG, "onDestroy");

        if (mIsInvalidState) return;

        if (mTermuxService != null) {
            // Do not leave service and session clients with references to activity.
            mTermuxService.unsetTermuxTerminalSessionClient();
            mTermuxService = null;
        }

        try {
            unbindService(this);
        } catch (Exception e) {
            // ignore.
        }
        // VictorSuite add {@
        onDestroyInit();
        //  unregisterReceiver(mUsbReceiver);
		// @}
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle savedInstanceState) {
        Logger.logVerbose(LOG_TAG, "onSaveInstanceState");

        super.onSaveInstanceState(savedInstanceState);
        saveTerminalToolbarTextInput(savedInstanceState);
        savedInstanceState.putBoolean(ARG_ACTIVITY_RECREATED, true);
    }


    /**
     * Part of the {@link ServiceConnection} interface. The service is bound with
     * {@link #bindService(Intent, ServiceConnection, int)} in {@link #onCreate(Bundle)} which will cause a call to this
     * callback method.
     */
    @Override
    public void onServiceConnected(ComponentName componentName, IBinder service) {
        Logger.logDebug(LOG_TAG, "onServiceConnected");

        mTermuxService = ((TermuxService.LocalBinder) service).service;

        setTermuxSessionsListView();
        // VictorSuite add {@
        fragmentManager(0);
        locaBroadcast();
		// @}
        final Intent intent = getIntent();
        setIntent(null);

        if (mTermuxService.isTermuxSessionsEmpty()) {
            if (mIsVisible) {
                TermuxInstaller.setupBootstrapIfNeeded(TermuxActivity.this, () -> {
                    if (mTermuxService == null) return; // Activity might have been destroyed.
                    // VictorSuite add {@
                    initCommand();
                    com.termux.victor.dialog.VsTipsDialog.maybeShowFirstLaunch(TermuxActivity.this);
                    // @}
                    try {
                        boolean launchFailsafe = false;
                        if (intent != null && intent.getExtras() != null) {
                            launchFailsafe = intent.getExtras().getBoolean(TERMUX_ACTIVITY.EXTRA_FAILSAFE_SESSION, false);
                        }
                        mTermuxTerminalSessionActivityClient.addNewSession(launchFailsafe, null);
                    } catch (WindowManager.BadTokenException e) {
                        // Activity finished - ignore.
                    }
                });
            } else {
                // The service connected while not in foreground - just bail out.
                finishActivityIfNotFinishing();
            }
        } else {
            // If termux was started from launcher "New session" shortcut and activity is recreated,
            // then the original intent will be re-delivered, resulting in a new session being re-added
            // each time.
            if (!mIsActivityRecreated && intent != null && Intent.ACTION_RUN.equals(intent.getAction())) {
                // Android 7.1 app shortcut from res/xml/shortcuts.xml.
                boolean isFailSafe = intent.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_FAILSAFE_SESSION, false);
                mTermuxTerminalSessionActivityClient.addNewSession(isFailSafe, null);
            } else {
                mTermuxTerminalSessionActivityClient.setCurrentSession(mTermuxTerminalSessionActivityClient.getCurrentStoredSessionOrLast());
            }
        }

        // Update the {@link TerminalSession} and {@link TerminalEmulator} clients.
        mTermuxService.setTermuxTerminalSessionClient(mTermuxTerminalSessionActivityClient);
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        Logger.logDebug(LOG_TAG, "onServiceDisconnected");

        // Respect being stopped from the {@link TermuxService} notification action.
        finishActivityIfNotFinishing();
    }






    private void reloadProperties() {
        mProperties.loadTermuxPropertiesFromDisk();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onReloadProperties();
    }



    private void setActivityTheme() {
        // Update NightMode.APP_NIGHT_MODE
        TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());

        // Set activity night mode. If NightMode.SYSTEM is set, then android will automatically
        // trigger recreation of activity when uiMode/dark mode configuration is changed so that
        // day or night theme takes affect.
        AppCompatActivityUtils.setNightMode(this, NightMode.getAppNightMode().getName(), true);
    }

    private void setMargins() {
        RelativeLayout relativeLayout = findViewById(R.id.activity_termux_root_relative_layout);
        int marginHorizontal = mProperties.getTerminalMarginHorizontal();
        int marginVertical = mProperties.getTerminalMarginVertical();
        ViewUtils.setLayoutMarginsInDp(relativeLayout, marginHorizontal, marginVertical, marginHorizontal, marginVertical);
    }



    public void addTermuxActivityRootViewGlobalLayoutListener() {
        getTermuxActivityRootView().getViewTreeObserver().addOnGlobalLayoutListener(getTermuxActivityRootView());
    }

    public void removeTermuxActivityRootViewGlobalLayoutListener() {
        if (getTermuxActivityRootView() != null)
            getTermuxActivityRootView().getViewTreeObserver().removeOnGlobalLayoutListener(getTermuxActivityRootView());
    }



    private void setTermuxTerminalViewAndClients() {
        // Set termux terminal view and session clients
        mTermuxTerminalSessionActivityClient = new TermuxTerminalSessionActivityClient(this);
        mTermuxTerminalViewClient = new TermuxTerminalViewClient(this, mTermuxTerminalSessionActivityClient);

        // Set termux terminal view
        mTerminalView = findViewById(R.id.terminal_view);
        mTerminalView.setTerminalViewClient(mTermuxTerminalViewClient);

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onCreate();
		// VictorSuite add {@
        if (mTermuxTerminalViewClient != null) {
            mTermuxTerminalViewClient.setKeyUpDown(key -> {
                if (UserSetManage.Companion.get()
                    .getVsUserBean().isResetVolume()) {
                    return;
                }
                if (getDrawer().isOpened()) {
                    getDrawer().smoothClose();
                    return;
                }
                if (key == KeyEvent.KEYCODE_VOLUME_UP) {
                    getDrawer().smoothLeftOpen();
                    return;
                }

                if (key == KeyEvent.KEYCODE_VOLUME_DOWN) {
                    getDrawer().smoothRightOpen();
                    return;
                }
            });
			// @}
        }

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onCreate();
    }

    private void setTermuxSessionsListView() {
        ListView termuxSessionsListView = findViewById(R.id.terminal_sessions_list);
        mTermuxSessionListViewController = new TermuxSessionsListViewController(this, mTermuxService.getTermuxSessions());
        termuxSessionsListView.setAdapter(mTermuxSessionListViewController);
        termuxSessionsListView.setOnItemClickListener(mTermuxSessionListViewController);
        termuxSessionsListView.setOnItemLongClickListener(mTermuxSessionListViewController);
    }



    private void setTerminalToolbarView(Bundle savedInstanceState) {
        mTermuxTerminalExtraKeys = new TermuxTerminalExtraKeys(this, mTerminalView,
            mTermuxTerminalViewClient, mTermuxTerminalSessionActivityClient);

        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (mPreferences.shouldShowTerminalToolbar()) terminalToolbarViewPager.setVisibility(View.VISIBLE);

        ViewGroup.LayoutParams layoutParams = terminalToolbarViewPager.getLayoutParams();
        mTerminalToolbarDefaultHeight = layoutParams.height;

        setTerminalToolbarHeight();

        String savedTextInput = null;
        if (savedInstanceState != null)
            savedTextInput = savedInstanceState.getString(ARG_TERMINAL_TOOLBAR_TEXT_INPUT);

        terminalToolbarViewPager.setAdapter(new TerminalToolbarViewPager.PageAdapter(this, savedTextInput));
        terminalToolbarViewPager.addOnPageChangeListener(new TerminalToolbarViewPager.OnPageChangeListener(this, terminalToolbarViewPager));
    }

    private void setTerminalToolbarHeight() {
        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (terminalToolbarViewPager == null) return;

        ViewGroup.LayoutParams layoutParams = terminalToolbarViewPager.getLayoutParams();
        layoutParams.height = Math.round(mTerminalToolbarDefaultHeight *
            (mTermuxTerminalExtraKeys.getExtraKeysInfo() == null ? 0 : mTermuxTerminalExtraKeys.getExtraKeysInfo().getMatrix().length) *
            mProperties.getTerminalToolbarHeightScaleFactor());
        terminalToolbarViewPager.setLayoutParams(layoutParams);

        View extraKeysBackgroundBlur = findViewById(R.id.extrakeys_backgroundblur);
        if (extraKeysBackgroundBlur != null) {
            ViewGroup.LayoutParams blurLayoutParams = extraKeysBackgroundBlur.getLayoutParams();
            blurLayoutParams.height = layoutParams.height;
            extraKeysBackgroundBlur.setLayoutParams(blurLayoutParams);
        }
        View extraKeysBackground = findViewById(R.id.extrakeys_background);
        if (extraKeysBackground != null) {
            ViewGroup.LayoutParams backgroundLayoutParams = extraKeysBackground.getLayoutParams();
            backgroundLayoutParams.height = layoutParams.height;
            extraKeysBackground.setLayoutParams(backgroundLayoutParams);
        }
    }

    /** Show or hide the blur/background plate behind the extra keys toolbar based on the
     * "Extra Keys Blur Background" style preference and whether the toolbar itself is shown. */
    private void configureExtraKeysBackground() {
        View extraKeysBackground = findViewById(R.id.extrakeys_background);
        View extraKeysBackgroundBlur = findViewById(R.id.extrakeys_backgroundblur);
        if (extraKeysBackground == null || extraKeysBackgroundBlur == null) return;

        if (!mPreferences.shouldShowTerminalToolbar()) {
            extraKeysBackgroundBlur.setVisibility(View.GONE);
            extraKeysBackground.setVisibility(View.GONE);
            return;
        }

        if (mPreferences.isExtraKeysBlurEnabled()) {
            extraKeysBackgroundBlur.setVisibility(View.VISIBLE);
            extraKeysBackground.setAlpha(0.80f);
        } else {
            extraKeysBackgroundBlur.setVisibility(View.GONE);
            extraKeysBackground.setAlpha(1.0f);
        }
        extraKeysBackground.setVisibility(View.VISIBLE);
    }

    public void toggleTerminalToolbar() {
        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (terminalToolbarViewPager == null) return;

        final boolean showNow = mPreferences.toogleShowTerminalToolbar();
        Logger.showToast(this, (showNow ? getString(R.string.msg_enabling_terminal_toolbar) : getString(R.string.msg_disabling_terminal_toolbar)), true);
        terminalToolbarViewPager.setVisibility(showNow ? View.VISIBLE : View.GONE);
        configureExtraKeysBackground();
        if (showNow && isTerminalToolbarTextInputViewSelected()) {
            // Focus the text input view if just revealed.
            findViewById(R.id.terminal_toolbar_text_input).requestFocus();
        }
    }

    private void saveTerminalToolbarTextInput(Bundle savedInstanceState) {
        if (savedInstanceState == null) return;

        final EditText textInputView = findViewById(R.id.terminal_toolbar_text_input);
        if (textInputView != null) {
            String textInput = textInputView.getText().toString();
            if (!textInput.isEmpty()) savedInstanceState.putString(ARG_TERMINAL_TOOLBAR_TEXT_INPUT, textInput);
        }
    }



    private void setSettingsButtonView() {
        ImageButton settingsButton = findViewById(R.id.settings_button);
        settingsButton.setOnClickListener(v -> {
            ActivityUtils.startActivity(this, new Intent(this, SettingsActivity.class));
        });
    }

    private void setNewSessionButtonView() {
        View newSessionButton = findViewById(R.id.new_session_button);
        newSessionButton.setOnClickListener(v -> mTermuxTerminalSessionActivityClient.addNewSession(false, null));
        newSessionButton.setOnLongClickListener(v -> {
            TextInputDialogUtils.textInput(TermuxActivity.this, R.string.title_create_named_session, null,
                R.string.action_create_named_session_confirm, text -> mTermuxTerminalSessionActivityClient.addNewSession(false, text),
                R.string.action_new_session_failsafe, text -> mTermuxTerminalSessionActivityClient.addNewSession(true, text),
                -1, null, null);
            return true;
        });
    }

    private void setToggleKeyboardView() {
        findViewById(R.id.toggle_keyboard_button).setOnClickListener(v -> {
		  // VictorSuite add {@
          /*  mTermuxTerminalViewClient.onToggleSoftKeyboardRequest();
            getDrawer().closeDrawers();*/
            openFileManager();
			// @}
        });

        findViewById(R.id.key_bord_button).setOnLongClickListener(v -> {
            toggleTerminalToolbar();
            return true;
        });
		  // VictorSuite add {@
        findViewById(R.id.select_new_session_button).setOnClickListener(v -> {
            indexSwitch(1);
        });
        findViewById(R.id.droidcommand_ai).setOnClickListener(view -> DroidCommandAi.launch(this));
		// @}
    }


    // VictorSuite modify {@
    // Was an onBackPressed() override without the super call (lint MissingSuperCall). Same
    // behavior via the dispatcher: close the drawer if open, otherwise finish the activity.
    // (Calling super.onBackPressed() instead would change behavior: on Android 12+ the system
    // moves a root activity to the back rather than finishing it.)
    private final OnBackPressedCallback mBackCallback = new OnBackPressedCallback(true) {
        @Override
        public void handleOnBackPressed() {
           // if (getDrawer().isDrawerOpen(Gravity.LEFT)) {
           //     getDrawer().closeDrawers();
            if (getDrawer().isOpened()) {
                getDrawer().smoothClose();
            } else {
                finishActivityIfNotFinishing();
            }
        }
    };
    // @}

    public void finishActivityIfNotFinishing() {
        // prevent duplicate calls to finish() if called from multiple places
        if (!TermuxActivity.this.isFinishing()) {
            finish();
        }
    }

    /** Show a toast and dismiss the last one if still visible. */
    public void showToast(String text, boolean longDuration) {
        if (text == null || text.isEmpty()) return;
        if (mLastToast != null) mLastToast.cancel();
        mLastToast = Toast.makeText(TermuxActivity.this, text, longDuration ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
        mLastToast.setGravity(Gravity.TOP, 0, 0);
        mLastToast.show();
    }



    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenuInfo menuInfo) {
        TerminalSession currentSession = getCurrentSession();
        if (currentSession == null) return;

        boolean autoFillEnabled = mTerminalView.isAutoFillEnabled();

        menu.add(Menu.NONE, CONTEXT_MENU_SELECT_URL_ID, Menu.NONE, R.string.action_select_url);
        menu.add(Menu.NONE, CONTEXT_MENU_SHARE_TRANSCRIPT_ID, Menu.NONE, R.string.action_share_transcript);
        if (!DataUtils.isNullOrEmpty(mTerminalView.getStoredSelectedText()))
            menu.add(Menu.NONE, CONTEXT_MENU_SHARE_SELECTED_TEXT, Menu.NONE, R.string.action_share_selected_text);
        if (autoFillEnabled)
            menu.add(Menu.NONE, CONTEXT_MENU_AUTOFILL_USERNAME, Menu.NONE, R.string.action_autofill_username);
        if (autoFillEnabled)
            menu.add(Menu.NONE, CONTEXT_MENU_AUTOFILL_PASSWORD, Menu.NONE, R.string.action_autofill_password);
        menu.add(Menu.NONE, CONTEXT_MENU_RESET_TERMINAL_ID, Menu.NONE, R.string.action_reset_terminal);
        menu.add(Menu.NONE, CONTEXT_MENU_KILL_PROCESS_ID, Menu.NONE, getResources().getString(R.string.action_kill_process, getCurrentSession().getPid())).setEnabled(currentSession.isRunning());
        menu.add(Menu.NONE, CONTEXT_MENU_STYLING_ID, Menu.NONE, R.string.action_style_terminal);
        menu.add(Menu.NONE, CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON, Menu.NONE, R.string.action_toggle_keep_screen_on).setCheckable(true).setChecked(mPreferences.shouldKeepScreenOn());
        menu.add(Menu.NONE, CONTEXT_MENU_HELP_ID, Menu.NONE, R.string.action_open_help);
        menu.add(Menu.NONE, CONTEXT_MENU_SETTINGS_ID, Menu.NONE, R.string.action_open_settings);
        menu.add(Menu.NONE, CONTEXT_MENU_REPORT_ID, Menu.NONE, R.string.action_report_issue);
    }

    /** Hook system menu to show context menu instead. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        mTerminalView.showContextMenu();
        return false;
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        TerminalSession session = getCurrentSession();

        switch (item.getItemId()) {
            case CONTEXT_MENU_SELECT_URL_ID:
                mTermuxTerminalViewClient.showUrlSelection();
                return true;
            case CONTEXT_MENU_SHARE_TRANSCRIPT_ID:
                mTermuxTerminalViewClient.shareSessionTranscript();
                return true;
            case CONTEXT_MENU_SHARE_SELECTED_TEXT:
                mTermuxTerminalViewClient.shareSelectedText();
                return true;
            case CONTEXT_MENU_AUTOFILL_USERNAME:
                mTerminalView.requestAutoFillUsername();
                return true;
            case CONTEXT_MENU_AUTOFILL_PASSWORD:
                mTerminalView.requestAutoFillPassword();
                return true;
            case CONTEXT_MENU_RESET_TERMINAL_ID:
                onResetTerminalSession(session);
                return true;
            case CONTEXT_MENU_KILL_PROCESS_ID:
                showKillSessionDialog(session);
                return true;
            case CONTEXT_MENU_STYLING_ID:
                showStylingDialog();
                return true;
            case CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON:
                toggleKeepScreenOn();
                return true;
            case CONTEXT_MENU_HELP_ID:
                ActivityUtils.startActivity(this, new Intent(this, HelpActivity.class));
                return true;
            case CONTEXT_MENU_SETTINGS_ID:
                ActivityUtils.startActivity(this, new Intent(this, SettingsActivity.class));
                return true;
            case CONTEXT_MENU_REPORT_ID:
                mTermuxTerminalViewClient.reportIssueFromTranscript();
                return true;
            default:
                return super.onContextItemSelected(item);
        }
    }

    @Override
    public void onContextMenuClosed(Menu menu) {
        super.onContextMenuClosed(menu);
        // onContextMenuClosed() is triggered twice if back button is pressed to dismiss instead of tap for some reason
        mTerminalView.onContextMenuClosed(menu);
    }

    private void showKillSessionDialog(TerminalSession session) {
        if (session == null) return;

        final AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setIcon(android.R.drawable.ic_dialog_alert);
        b.setMessage(R.string.title_confirm_kill_process);
        b.setPositiveButton(android.R.string.yes, (dialog, id) -> {
            dialog.dismiss();
            session.finishIfRunning();
        });
        b.setNegativeButton(android.R.string.no, null);
        b.show();
    }

    private void onResetTerminalSession(TerminalSession session) {
        if (session != null) {
            session.reset();
            showToast(getResources().getString(R.string.msg_terminal_reset), true);

            if (mTermuxTerminalSessionActivityClient != null)
                mTermuxTerminalSessionActivityClient.onResetTerminalSession();
        }
    }

    private void showStylingDialog() {
        Intent stylingIntent = new Intent();
        stylingIntent.setClassName(TermuxConstants.TERMUX_STYLING_PACKAGE_NAME, TermuxConstants.TERMUX_STYLING_APP.TERMUX_STYLING_ACTIVITY_NAME);
        try {
            startActivity(stylingIntent);
        } catch (ActivityNotFoundException | IllegalArgumentException e) {
            // The startActivity() call is not documented to throw IllegalArgumentException.
            // However, crash reporting shows that it sometimes does, so catch it here.
            new AlertDialog.Builder(this).setMessage(getString(R.string.vs_styling_notes_message))
                .setPositiveButton(R.string.vs_styling_notes_open,
                    (dialog, which) -> ActivityUtils.startActivity(this, new Intent(Intent.ACTION_VIEW, Uri.parse(VsLinks.STYLING))))
                .setNegativeButton(android.R.string.cancel, null).show();
        }
    }
    private void toggleKeepScreenOn() {
        if (mTerminalView.getKeepScreenOn()) {
            mTerminalView.setKeepScreenOn(false);
            mPreferences.setKeepScreenOn(false);
        } else {
            mTerminalView.setKeepScreenOn(true);
            mPreferences.setKeepScreenOn(true);
        }
    }



    /**
     * For processes to access primary external storage (/sdcard, /storage/emulated/0, ~/storage/shared),
     * termux needs to be granted legacy WRITE_EXTERNAL_STORAGE or MANAGE_EXTERNAL_STORAGE permissions
     * if targeting targetSdkVersion 30 (android 11) and running on sdk 30 (android 11) and higher.
     */
    public void requestStoragePermission(boolean isPermissionCallback) {
        new Thread() {
            @Override
            public void run() {
                // Do not ask for permission again
                int requestCode = isPermissionCallback ? -1 : PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION;

                // If permission is granted, then also setup storage symlinks.
                if(PermissionUtils.checkAndRequestLegacyOrManageExternalStoragePermission(
                    TermuxActivity.this, requestCode, !isPermissionCallback)) {
                    if (isPermissionCallback)
                        Logger.logInfoAndShowToast(TermuxActivity.this, LOG_TAG,
                            getString(com.termux.shared.R.string.msg_storage_permission_granted_on_request));

                    TermuxInstaller.setupStorageSymlinks(TermuxActivity.this);
                } else {
                    if (isPermissionCallback)
                        Logger.logInfoAndShowToast(TermuxActivity.this, LOG_TAG,
                            getString(com.termux.shared.R.string.msg_storage_permission_not_granted_on_request));
                }
            }
        }.start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Logger.logVerbose(LOG_TAG, "onActivityResult: requestCode: " + requestCode + ", resultCode: "  + resultCode + ", data: "  + IntentUtils.getIntentString(data));
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) {
            requestStoragePermission(true);
        }
        // VictorSuite add {@
        onActivityResultVsInit(requestCode, resultCode, data);
        // @}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        Logger.logVerbose(LOG_TAG, "onRequestPermissionsResult: requestCode: " + requestCode + ", permissions: "  + Arrays.toString(permissions) + ", grantResults: "  + Arrays.toString(grantResults));
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) {
            requestStoragePermission(true);
        }
    }



    public int getNavBarHeight() {
        return mNavBarHeight;
    }

    public TermuxActivityRootView getTermuxActivityRootView() {
        return mTermuxActivityRootView;
    }

    public View getTermuxActivityBottomSpaceView() {
        return mTermuxActivityBottomSpaceView;
    }

    public ExtraKeysView getExtraKeysView() {
        return mExtraKeysView;
    }

    public TermuxTerminalExtraKeys getTermuxTerminalExtraKeys() {
        return mTermuxTerminalExtraKeys;
    }

    public void setExtraKeysView(ExtraKeysView extraKeysView) {
        mExtraKeysView = extraKeysView;
    }

    // VictorSuite add {@
    public SlidingConsumer getDrawer() {
        return mSlidingConsumer;
    }
	// @}


    public ViewPager getTerminalToolbarViewPager() {
        return (ViewPager) findViewById(R.id.terminal_toolbar_view_pager);
    }

    public float getTerminalToolbarDefaultHeight() {
        return mTerminalToolbarDefaultHeight;
    }

    public boolean isTerminalViewSelected() {
        return getTerminalToolbarViewPager().getCurrentItem() == 0;
    }

    public boolean isTerminalToolbarTextInputViewSelected() {
        return getTerminalToolbarViewPager().getCurrentItem() == 1;
    }


    public void termuxSessionListNotifyUpdated() {
        mTermuxSessionListViewController.notifyDataSetChanged();

    }

    public boolean isVisible() {
        return mIsVisible;
    }

    public boolean isOnResumeAfterOnCreate() {
        return mIsOnResumeAfterOnCreate;
    }

    public boolean isActivityRecreated() {
        return mIsActivityRecreated;
    }


    public TermuxService getTermuxService() {
        return mTermuxService;
    }

    public TerminalView getTerminalView() {
        return mTerminalView;
    }

    public TermuxTerminalViewClient getTermuxTerminalViewClient() {
        return mTermuxTerminalViewClient;
    }

    public TermuxTerminalSessionActivityClient getTermuxTerminalSessionClient() {
        return mTermuxTerminalSessionActivityClient;
    }

    @Nullable
    public TerminalSession getCurrentSession() {
        if (mTerminalView != null)
            return mTerminalView.getCurrentSession();
        else
            return null;
    }

    public TermuxAppSharedPreferences getPreferences() {
        return mPreferences;
    }

    public TermuxAppSharedProperties getProperties() {
        return mProperties;
    }


    public static void updateTermuxActivityStyling(Context context, boolean recreateActivity) {
        // Make sure that terminal styling is always applied.
        Intent stylingIntent = new Intent(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        stylingIntent.putExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, recreateActivity);
        context.sendBroadcast(stylingIntent);
    }

    private void registerTermuxActivityBroadcastReceiver() {
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH);
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);

        registerReceiver(mTermuxActivityBroadcastReceiver, intentFilter);
    }

    private void unregisterTermuxActivityBroadcastReceiver() {
        unregisterReceiver(mTermuxActivityBroadcastReceiver);
    }

	// VictorSuite modify {@
    //    private void fixTermuxActivityBroadcastReceiverIntent(Intent intent) {
    //    if (intent == null) return;
	private boolean fixTermuxActivityBroadcastReceiverIntent(Intent intent) {
        if (intent == null) return false;
	//@}
        String extraReloadStyle = intent.getStringExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE);
        if ("storage".equals(extraReloadStyle)) {
            intent.removeExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE);
            intent.setAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);
        }
		// VictorSuite add {@
        resBroadcastReceiever(extraReloadStyle);

        if ("readsms".equals(extraReloadStyle) || "contactperson".equals(extraReloadStyle)) {
            return true;
        }

        return false;
		// @}
    }

    @Override
    public String getTextToTerminal() {
        return this.getTerminalView().getText555();
    }

    class TermuxActivityBroadcastReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;

            if (mIsVisible) {
				// VictorSuite modify {@
				//fixTermuxActivityBroadcastReceiverIntent(intent);
                if (fixTermuxActivityBroadcastReceiverIntent(intent)) {
                    return;
                }
				//@}

                switch (intent.getAction()) {
                    case TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH:
                        Logger.logDebug(LOG_TAG, "Received intent to notify app crash");
                        TermuxCrashUtils.notifyAppCrashFromCrashLogFile(context, LOG_TAG);
                        return;
                    case TERMUX_ACTIVITY.ACTION_RELOAD_STYLE:
                        Logger.logDebug(LOG_TAG, "Received intent to reload styling");
                        reloadActivityStyling(intent.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, true));
                        return;
                    case TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS:
                        Logger.logDebug(LOG_TAG, "Received intent to request storage permissions");
                        requestStoragePermission(false);
                        return;
                    default:
                }
            }
        }
    }

    private void reloadActivityStyling(boolean recreateActivity) {
        if (mProperties != null) {
            reloadProperties();

            if (mExtraKeysView != null) {
                mExtraKeysView.setButtonTextAllCaps(mProperties.shouldExtraKeysTextBeAllCaps());
                mExtraKeysView.reload(mTermuxTerminalExtraKeys.getExtraKeysInfo(), mTerminalToolbarDefaultHeight);
            }

            // Update NightMode.APP_NIGHT_MODE
            TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());
        }

        setMargins();
        setTerminalToolbarHeight();

        TermuxFileReceiverActivity.updateReceiverComponentsState(this);

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onReloadActivityStyling();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onReloadActivityStyling();

        // To change the activity and drawer theme, activity needs to be recreated.
        // It will destroy the activity, including all stored variables and views, and onCreate()
        // will be called again. Extra keys input text, terminal sessions and transcripts will be preserved.
        if (recreateActivity) {
            Logger.logDebug(LOG_TAG, "Recreating activity");
            // VictorSuite TODO 目前重新创建当前activity会导致页面被finish掉，暂时注掉此处，后续版本分析详细原因
            // {@
            // TermuxActivity.this.recreate();
            restartActivity();
            // @}
        }
    }


    public static void startTermuxActivity(@NonNull final Context context) {
        ActivityUtils.startActivity(context, newInstance(context));
    }

    public static Intent newInstance(@NonNull final Context context) {
        Intent intent = new Intent(context, TermuxActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    /***************************************** VICTOR SUITE START ******************************************/
    // 以下是VictorSuite 新增内容

    // VictorSuite add {@
    private MainMenuAdapter mMainMenuAdapter;
    private ScrollView scrollView_main;
    private LinearLayout file_layout;
    private CardView main_card;
    private CardView data_card;
    private ImageView open_image_data;
    private CardView data_info_card;
    private TextView data_info_content;
    private CardView ip_card;
    private ImageView open_image;
    private CardView info_card;
    private TextView version;
    private TextView error_msg;
    private TextView eg_tv;
    private LinearLayout key_bord;
    private TextView service_status;
    private TextView service_eg;
    private TextView msg_tv;
    private TextView ip_status;
    private TextView qq_group_tv;
    private TextView telegram_group_tv;
    private TextView vs_new;
    public FrameLayout xue_fragment;
    public FireworkView firework_view;
    private View back_color;
    private ImageView back_img;
    private VideoView back_video;
    private MainActivity mMainActivity;
    private FrameLayout frame_file;
    private RelativeLayout session_rl;
    private RelativeLayout mGuideLayout;
    private RecyclerView mMainMenuList;
    private Button mKeyBordButton;
	private SlidingConsumer mSlidingConsumer;
    // VictorSuite add: fleet theme (View/XML drawers only)
    private FleetThemeBinding mFleetThemeBinding;
    private View mLayoutMenuAll;
    private View mIncludeRightMenu;
    private TextView mGuideContent;
    LocalBroadcastManager localBroadcastManager;
    LocalReceiver localReceiver;

    private void initVsView() {
        mMainMenuList = findViewById(R.id.main_menu_list);
        scrollView_main = findViewById(R.id.scrollView_main);
        file_layout = findViewById(R.id.file_layout);
        main_card = findViewById(R.id.main_card);
        ip_card = findViewById(R.id.ip_card);
        open_image = findViewById(R.id.open_image);
        info_card = findViewById(R.id.info_card);
        frame_file = findViewById(R.id.frame_file);
        session_rl = findViewById(R.id.session_rl);
        telegram_group_tv = findViewById(R.id.telegram_group_tv);
        qq_group_tv = findViewById(R.id.qq_group_tv);
        version = findViewById(R.id.version);
        eg_tv = findViewById(R.id.eg_tv);
        key_bord = findViewById(R.id.key_bord);
        service_status = findViewById(R.id.service_status);
        service_eg = findViewById(R.id.service_eg);
        msg_tv = findViewById(R.id.msg_tv);
        xue_fragment = findViewById(R.id.xue_fragment);
        firework_view = findViewById(R.id.firework_view);
        ip_status = findViewById(R.id.ip_status);
        data_card = findViewById(R.id.data_card);
        vs_new = findViewById(R.id.vs_new);
        open_image_data = findViewById(R.id.open_image_data);
        error_msg = findViewById(R.id.error_msg);
        data_info_card = findViewById(R.id.data_info_card);
        data_info_content = findViewById(R.id.data_info_content);
        mKeyBordButton = findViewById(R.id.key_bord_button);
        mGuideLayout = findViewById(R.id.guide_layout);
        mGuideContent = findViewById(R.id.guide_content);
        back_color = mTermuxActivityRootView.getBack_color();
        back_img = mTermuxActivityRootView.getBack_img();
        back_video = mTermuxActivityRootView.getBack_video();
        mMainActivity = mTermuxActivityRootView.getMainActivity();
        qq_group_tv.setOnClickListener(this);
        mKeyBordButton.setOnClickListener(v -> {
            showKeyBord();
        });
        vs_new.setOnClickListener(v -> {
            Intent intent = new Intent();
            intent.setData(Uri.parse(VsLinks.RELEASES));//Url 就是你要打开的网址
            intent.setAction(Intent.ACTION_VIEW);
            startActivity(intent); //启动浏览器
        });
        // INFO card: "Issues" (qq_group_tv) and "Source" (telegram_group_tv) links, both from VsLinks.
        telegram_group_tv.setOnClickListener(this);
        VsGitHubVersion.create().initVsVersionVisible(vs_new);

        mTerminalView.setDoubleClickListener(this);
        String xieyi = OtherPrefs.getStringOther("xieyi");
        if (xieyi == null || xieyi.isEmpty() || xieyi.equals("def")) {
            ProtocolDialog protocolDialog = new ProtocolDialog(this);
            protocolDialog.show();
            protocolDialog.setCancelable(false);
        }
        getServiceVs();
        main_card.setOnClickListener(
            v -> startActivity(new Intent(TermuxActivity.this, VsSettingsActivity.class)));
        /*findViewById(R.id.settings).setOnClickListener(
            v -> startActivity(new Intent(TermuxActivity.this, VsSettingsActivity.class)));*/

        ip_card.setOnClickListener(v -> {
            if (info_card.getVisibility() == View.GONE) {
                info_card.setVisibility(View.VISIBLE);
                open_image.setRotation(180);
            } else {
                info_card.setVisibility(View.GONE);
                open_image.setRotation(0);
            }
        });
        boolean hideGuideLayout = UserSetManage.Companion.get().getVsUserBean().isHideGuideLayout();
        if (hideGuideLayout) {
            mGuideLayout.setVisibility(View.GONE);
        }
        mGuideContent.setOnLongClickListener(v -> {
            mGuideLayout.setVisibility(View.GONE);
            VsUserBean vsUserBean = UserSetManage.Companion.get().getVsUserBean();
            vsUserBean.setHideGuideLayout(true);
            UserSetManage.Companion.get().setVsUserBean(vsUserBean);
            return true;
        });
        initDataMsgInfo();
        setEgInstallStatus();
    }

    private void showKeyBord() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0);
        getDrawer().smoothClose();
    }
    // 读取数据包信息
    public void initDataMsgInfo() {
        String dataMessageFileString = FileIOUtils.INSTANCE.getDataMessageFileString();
        if (TextUtils.isEmpty(dataMessageFileString)) {
            LogUtils.e(TAG, "initDataMsgInfo is null.");
            data_card.setVisibility(View.GONE);
            data_info_card.setVisibility(View.GONE);
            return;
        }
        data_card.setVisibility(View.VISIBLE);
        data_card.setOnClickListener(v -> {
            if (data_info_card.getVisibility() == View.GONE) {
                data_info_card.setVisibility(View.VISIBLE);
                open_image_data.setRotation(180);
            } else {
                data_info_card.setVisibility(View.GONE);
                open_image_data.setRotation(0);
            }
        });
        Markwon.Builder builder = Markwon.builder(this);
        builder.usePlugin(MarkDownAPI.create(this)).build().setMarkdown(data_info_content, dataMessageFileString);
    }

    private void setEgInstallStatus() {
        version.setText(UUtils.getString(R.string.vs_version) + " : " + UUtils.getVersionName(UUtils.getContext()));
        String versionName = VsEngineManage.getVersionName();
        if (!TextUtils.isEmpty(versionName)) {
            eg_tv.setText(UUtils.getString(R.string.engine_vision) + " : " + versionName);
        } else {
            eg_tv.setText(UUtils.getString(R.string.engine_vision) + " : " + UUtils.getString(R.string.engine_not_install));
        }
    }

    /**
     * 刷新状态
     */

    private void initStatue() {
        mTerminalView.setOneClickListener(() -> {
            if (UserSetManage.Companion.get().getVsUserBean().isInputMethodTriggerClose() && !(getDrawer().isClosed())) {
                getDrawer().smoothClose();
                com.zp.z_file.util.LogUtils.e(TAG, "setOneClickListener Drawer is close." );
            }
        });
        if (mInternalPassage) {
            VsUserBean vsUserBeanShow = UserSetManage.Companion.get().getVsUserBean();
            Log.i(TAG, "initStatuexxxxxxxx vsUserBeanShow.isShowCommand(): " + vsUserBeanShow.isShowCommand());
            mTerminalView.setVisibility(vsUserBeanShow.isShowCommand() ? View.VISIBLE : View.INVISIBLE);
            back_color.setVisibility(vsUserBeanShow.isShowCommand() ? View.VISIBLE : View.INVISIBLE);

            mHandler.sendEmptyMessageDelayed(0, 1000);
        }
    }

    // VictorSuite modify {@
    //private void setExtraKeysViewVisible(boolean visible) {
    public void setExtraKeysViewVisible(boolean visible) {
        // @}
        if (getExtraKeysView() != null && getTerminalToolbarViewPager() != null) {
            getExtraKeysView().setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
            getTerminalToolbarViewPager().setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
        }
    }

    @Override
    public void onClick(View v) {
        // VictorSuite modify {@
        // The two INFO-card links open the project's issue tracker and repository.
        if (v.getId() == R.id.qq_group_tv || v.getId() == R.id.telegram_group_tv) {
            Intent intent1 = new Intent();
            intent1.setData(Uri.parse(v.getId() == R.id.qq_group_tv
                ? VsLinks.ISSUES
                : VsLinks.REPO));
            intent1.setAction(Intent.ACTION_VIEW);
            this.startActivity(intent1);
        }
        // @}
    }

    private void setImageBackground(File file) {
        LogUtils.e(TAG, "setImageBackground: " + file.getAbsolutePath() + " ,back_img: " + back_img);
        back_video.setVisibility(View.GONE);
        back_img.setVisibility(View.VISIBLE);
        Glide.with(TermuxActivity.this).load(file).diskCacheStrategy(DiskCacheStrategy.NONE).skipMemoryCache(true).into(back_img);
    }

    public void x11KeyboardGone() {
        if (MainActivity.isConnected()) {
            mMainActivity.setTerminalToolbarViewVisible(false);
        } else {
            UUtils.showMsg(getString(R.string.x11_not_connect));
        }
    }
    public void x11KeyboardVisible() {
        if (MainActivity.isConnected()) {
            mMainActivity.setTerminalToolbarViewVisible(true);
        } else {
            UUtils.showMsg(getString(R.string.x11_not_connect));
        }
    }
    public void showTermuxView() {
        VsUserBean vsUserBeanShow = UserSetManage.Companion.get().getVsUserBean();
        vsUserBeanShow.setShowCommand(true);
        if (MainActivity.isConnected()) {
            mTerminalView.setVisibility(View.VISIBLE);
            setExtraKeysViewVisible(true);
            if (mMainActivity != null) {
                mMainActivity.setTerminalToolbarViewVisible(false);
            }
            setSummaryVisible();
            initColorConfig();
            back_color.setVisibility(View.VISIBLE);
        } else {
            if (mTerminalView.getVisibility() == View.INVISIBLE) {
                mTerminalView.setVisibility(View.VISIBLE);
                UUtils.showMsg(getString(R.string.x11_msg_error));
            } else {
                UUtils.showMsg(getString(R.string.x11_not_connect));
            }
        }
        UserSetManage.Companion.get().setVsUserBean(vsUserBeanShow);
    }
    public void hideTermuxView() {
        VsUserBean vsUserBeanHide = UserSetManage.Companion.get().getVsUserBean();
        vsUserBeanHide.setShowCommand(false);
        if (MainActivity.isConnected()) {
            mTerminalView.setVisibility(View.INVISIBLE);
            setExtraKeysViewVisible(false);
            if (mMainActivity != null) {
                mMainActivity.setTerminalToolbarViewVisible(true);
            }
            back_color.setVisibility(View.GONE);
            back_img.setVisibility(View.GONE);
            back_video.setVisibility(View.GONE);
        } else {
            if (mTerminalView.getVisibility() == View.INVISIBLE) {
                mTerminalView.setVisibility(View.VISIBLE);
                UUtils.showMsg(getString(R.string.x11_msg_error));
            } else {
                UUtils.showMsg(getString(R.string.x11_not_connect));
            }
        }

        UserSetManage.Companion.get().setVsUserBean(vsUserBeanHide);
    }


    @Override
    protected void onPause() {
        super.onPause();
        VideoUtils.getInstance().pause();
        getDrawer().smoothClose();
        if(mInternalPassage && mMainActivity != null) {
            mMainActivity.onPause();
        }
    }

    private SwitchDialog switchDialogShow(String title, String msg) {
        SwitchDialog switchDialog = new SwitchDialog(this);
        switchDialog.getTitle().setText(title);
        switchDialog.getMsg().setText(msg);
        switchDialog.getOther().setVisibility(View.GONE);
        switchDialog.getOk().setText(UUtils.getString(R.string.vs_determine));
        switchDialog.getCancel().setText(UUtils.getString(R.string.vs_cancel));
        switchDialog.show();
        return switchDialog;
    }


    @Override
    public void doubleClicke(float x) {
        int width = getWindow().getWindowManager().getDefaultDisplay().getWidth();
        if (x <= 100) {
            getDrawer().smoothLeftOpen();
            return;
        }
        if (x >= width - 100) {
            getDrawer().smoothRightOpen();
            return;
        }
        BoomWindow.SWITCH = false;
        hideKeyboard();
        UUtils.getHandler().postDelayed(() -> showBoomDialog(), 100);
    }

    private void showBoomDialog() {
        final PopupWindow[] popupWindow = {new PopupWindow()};
        final BoomWindow[] boomWindow = {new BoomWindow()};
        popupWindow[0].setContentView(boomWindow[0].getView(() -> popupWindow[0].dismiss(), TermuxActivity.this, popupWindow[0]));
        popupWindow[0].setOutsideTouchable(true);
        popupWindow[0].setWidth(ViewGroup.LayoutParams.MATCH_PARENT);
        popupWindow[0].setHeight(ViewGroup.LayoutParams.WRAP_CONTENT);
        popupWindow[0].showAsDropDown(mTerminalView, 0, -boomWindow[0].getHigh());
        popupWindow[0].setOnDismissListener(() -> boomWindow[0] = null);
        boomWindow[0].popu_windows_huihua.setOnClickListener(v -> {
            mTermuxTerminalSessionActivityClient.addNewSession(false, null);
            popupWindow[0].dismiss();

        });
        boomWindow[0].popu_windows_jianpan.setOnClickListener(v -> {
            showKeyBord();
            popupWindow[0].dismiss();
        });
    }

    public void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Activity.INPUT_METHOD_SERVICE);
        // 获取当前焦点 View
        View view = getCurrentFocus();
        if (view == null) {
            view = new View(this);
        }
        imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    //判断短消息是否正在读取
    private boolean isPhoneRun = false;

    private void resBroadcastReceiever(String msg) {
        Logger.logDebug(LOG_TAG, "resBroadcastReceiever start:" + msg);
        if (msg == null) {
            return;
        }

        if (msg.equals("readsms")) {
            boolean vim = IsInstallCommand.INSTANCE.isInstall(this, "vim", CodeString.INSTANCE.getRunsmsInstallSh());
            if (vim) {

                XXPermissions.with(this)
                    .permission(Permission.READ_SMS)
                    .request(new OnPermissionCallback() {

                        @Override
                        public void onGranted(List<String> permissions, boolean all) {
                            if (all) {
                                // UUtils.showMsg("获取录音和日历权限成功");
                                String smsInPhone = SmsUtils.getSmsInPhone();
                                UUtils.setFileString(new File(FileUrl.INSTANCE.getSmsUrlFile()), smsInPhone);
                                UUtils.sleepSetRunMm(() -> SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("cd ~ && cd ~ && vim sms.txt \n"), 100);

                            } else {
                                // UUtils.showMsg(("获取部分权限成功，但部分权限未正常授予"));
                                com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("echo " + UUtils.getString(R.string.vs_no_permission_to_read) + "! \n");
                            }
                        }

                        @Override
                        public void onDenied(List<String> permissions, boolean never) {
                            if (never) {
                                com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("echo " + UUtils.getString(R.string.vs_no_permission_to_read) + "! \n");
                                // 如果是被永久拒绝就跳转到应用权限系统设置页面
                                XXPermissions.startPermissionActivity(TermuxActivity.this, permissions);
                            } else {
                                com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("echo " + UUtils.getString(R.string.vs_no_permission_to_read) + "! \n");
                            }
                        }
                    });
            }
        }

        //联系人
        if (msg.equals("contactperson")) {
            if (!isPhoneRun) {
                synchronized (TermuxActivity.class) {
                    isPhoneRun = true;
                    boolean vim = IsInstallCommand.INSTANCE.isInstall(this, "vim", CodeString.INSTANCE.getRunsmsInstallSh());
                    if (vim) {
                        XXPermissions.with(this)
                            .permission(Permission.READ_CONTACTS)
                            .request(new OnPermissionCallback() {
                                @Override
                                public void onGranted(List<String> permissions, boolean all) {
                                    if (all) {
                                        LoadingDialog loadingDialog = new LoadingDialog(TermuxActivity.this);
                                        loadingDialog.show();
                                        new Thread(() -> {
                                            String allContacts = PhoneUtils.getAllContacts(UUtils.getContext());
                                            UUtils.setFileString(new File(FileUrl.INSTANCE.getPhoneUrlFile()), allContacts);
                                            UUtils.sleepSetRunMm(() -> TermuxActivity.this.runOnUiThread(new Runnable() {
                                                @Override
                                                public void run() {
                                                    isPhoneRun = false;
                                                    loadingDialog.dismiss();
                                                    com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("cd ~ && cd ~ && vim phone.txt \n");
                                                }
                                            }), 100);
                                        }).start();

                                    } else {
                                        isPhoneRun = false;
                                        // UUtils.showMsg(("获取部分权限成功，但部分权限未正常授予"));
                                        com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("echo " + UUtils.getString(R.string.vs_no_permission_to_read) + "! \n");
                                    }
                                }

                                @Override
                                public void onDenied(List<String> permissions, boolean never) {
                                    isPhoneRun = false;
                                    if (never) {
                                        com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("echo " + UUtils.getString(R.string.vs_no_permission_to_read) + "! \n");
                                        // 如果是被永久拒绝就跳转到应用权限系统设置页面
                                        XXPermissions.startPermissionActivity(TermuxActivity.this, permissions);
                                    } else {
                                        com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("echo " + UUtils.getString(R.string.vs_no_permission_to_read) + "! \n");
                                    }
                                }
                            });
                    } else {
                        isPhoneRun = false;
                    }
                }
            } else {
                com.termux.victor.utils.SingletonCommunicationUtils.getInstance().getmSingletonCommunicationListener().sendTextToTerminal("echo " + UUtils.getString(R.string.vs_please_wait) + "! \n");
            }
        }
        if (msg.equals("left")) {
            getDrawer().smoothLeftOpen();
        }
        if (msg.equals("right")) {
            getDrawer().smoothRightOpen();
        }
    }

    //创建目录
    private void createFiles() {

        // VictorSuite add {@
        // Move the old /sdcard/xinhao folder to /sdcard/VictorSuite (keeps user data).
        FileUrl.migrateLegacyHome();
        // @}

        if (!FileUrl.INSTANCE.getVictorSuiteHome().exists()) {
            /**
             *
             * 防止某些手机重复显示此Dialog
             *
             *
             */
            String sdcard_victorsuite = OtherPrefs.getStringOther("sdcard_victorsuite");
            if (sdcard_victorsuite == null || sdcard_victorsuite.isEmpty() || sdcard_victorsuite.equals("def")) {
                OtherPrefs.saveStringOther("sdcard_victorsuite", "true");
                SwitchDialog switchDialog2 = switchDialogShow(UUtils.getString(R.string.vs_warning), UUtils.getString(R.string.vs_need_your_internal_storage_permissions_t));
                switchDialog2.getCancel().setOnClickListener(v -> {
                    switchDialog2.dismiss();
                    finish();
                });
                switchDialog2.setCancelable(false);
                switchDialog2.getOk().setOnClickListener(v -> {
                    switchDialog2.dismiss();
                    XXPermissions.with(TermuxActivity.this)
                        .permission(Permission.WRITE_EXTERNAL_STORAGE)
                        .permission(Permission.READ_EXTERNAL_STORAGE)
                        .request(new OnPermissionCallback() {

                            @Override
                            public void onGranted(List<String> permissions, boolean all) {
                                if (all) {

                                    if (!FileUrl.INSTANCE.getVictorSuiteHome().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteHome().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteData().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteData().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteApk().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteApk().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteWindows().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteWindows().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteCommand().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteCommand().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteFont().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteFont().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteIso().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteIso().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteMysql().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteMysql().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteOnlineSystem().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteOnlineSystem().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteQemu().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteQemu().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteServer().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteServer().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteShare().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteShare().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteSystem().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteSystem().mkdirs();
                                    }
                                    if (!FileUrl.INSTANCE.getVictorSuiteWebConfig().exists()) {
                                        FileUrl.INSTANCE.getVictorSuiteWebConfig().mkdirs();
                                    }
                                    UUtils.showMsg("ok");
                                } else {

                                    UUtils.showMsg("No permission");
                                }
                            }

                            @Override
                            public void onDenied(List<String> permissions, boolean never) {
                                if (never) {
                                    UUtils.showMsg("No permission");
                                    // 如果是被永久拒绝就跳转到应用权限系统设置页面
                                    XXPermissions.startPermissionActivity(TermuxActivity.this, permissions);
                                } else {
                                    UUtils.showMsg("No permission");
                                }
                            }
                        });
                });
            } else {
            }
        }
    }


    /**
     * 连接到服务器
     */

    public void startHttp(String ip) {
        String ip_save = OtherPrefs.getStringOther("ip_save");
        if (ip_save == null || ip_save.isEmpty() || ip_save.equals("def")) {
            ArrayList<EditPromptBean.EditPromptData> arrayList = new ArrayList<>();
            EditPromptBean.EditPromptData editPromptData = new EditPromptBean.EditPromptData();
            editPromptData.setIp(ip);
            editPromptData.setConnection(0);
            arrayList.add(editPromptData);
            EditPromptBean editPromptBean = new EditPromptBean();
            editPromptBean.setArrayList(arrayList);
            String s = new Gson().toJson(editPromptBean);
            UUtils.showLog("Edit box saved [first]: " + s);
            OtherPrefs.saveStringOther("ip_save", s);
        } else {
            try {
                EditPromptBean editPromptBean = new Gson().fromJson(ip_save, EditPromptBean.class);
                ArrayList<EditPromptBean.EditPromptData> arrayList = editPromptBean.getArrayList();
                EditPromptBean.EditPromptData editPromptData = new EditPromptBean.EditPromptData();
                editPromptData.setIp(ip);
                editPromptData.setConnection(0);
                arrayList.add(editPromptData);
                ArrayList<EditPromptBean.EditPromptData> arrayList1 = UUUtils.removeDuplicate_2(arrayList);
                editPromptBean.setArrayList(arrayList1);
                String s = new Gson().toJson(editPromptBean);
                UUtils.showLog("Edit box saved [repeat]: " + s);
                OtherPrefs.saveStringOther("ip_save", s);
            } catch (Exception e) {
                e.printStackTrace();
                OtherPrefs.saveStringOther("ip_save", "def");
            }
        }
        LoadingDialog loadingDialog = new LoadingDialog(TermuxActivity.this);
        loadingDialog.getMsg().setText(UUtils.getString(R.string.vs_connecting_to_custom_server));
        loadingDialog.show();
        new BaseHttpUtils().getUrl(ip + "/repository/main.json", new HttpResponseListenerBase() {
            @Override
            public void onSuccessful(@NotNull Message msg, int mWhat) {
                loadingDialog.dismiss();
                try {
                    ZDYDataBean zdyDataBean = new Gson().fromJson((String) msg.obj, ZDYDataBean.class);

                    DownLoadDialogBoom downLoadDialogBoom = new DownLoadDialogBoom(TermuxActivity.this);
                    downLoadDialogBoom.setIP(ip + "/repository/main.json");
                    downLoadDialogBoom.show();
                    downLoadDialogBoom.setCancelable(true);
                } catch (Exception e) {
                    e.printStackTrace();
                    UUtils.showMsg(UUtils.getString(R.string.vs_server_data_format_is_incorrect));
                }
            }

            @Override
            public void onFailure(@org.jetbrains.annotations.Nullable Response<String> response, @NotNull String msg, int mWhat) {
                loadingDialog.dismiss();
                UUtils.showMsg(UUtils.getString(R.string.vs_unable_to_connect_to_custom_server));
            }
        }, new HashMap<>(), 5555);
    }
    /**
     * 连接到服务器
     */

    public void startHttp1(String url) {
        XXPermissions.with(TermuxActivity.this)
            .permission(Permission.WRITE_EXTERNAL_STORAGE)
            .permission(Permission.READ_EXTERNAL_STORAGE)
            .request(new OnPermissionCallback() {
                @Override
                public void onGranted(List<String> permissions, boolean all) {
                    if (all) {
                        LoadingDialog loadingDialog = new LoadingDialog(TermuxActivity.this);
                        loadingDialog.getMsg().setText(UUtils.getString(R.string.vs_connecting_to_download_station_server));
                        loadingDialog.show();
                        new BaseHttpUtils().getUrl(url, new HttpResponseListenerBase() {
                            @Override
                            public void onSuccessful(@NotNull Message msg, int mWhat) {
                                loadingDialog.dismiss();
                                try {
                                    ZDYDataBean zdyDataBean = new Gson().fromJson((String) msg.obj, ZDYDataBean.class);
                                    DownLoadDialogBoom downLoadDialogBoom = new DownLoadDialogBoom(TermuxActivity.this);
                                    downLoadDialogBoom.setIP(url);
                                    downLoadDialogBoom.show();
                                    downLoadDialogBoom.setCancelable(true);
                                } catch (Exception e) {
                                    e.printStackTrace();
                                    UUtils.showMsg(UUtils.getString(R.string.vs_server_data_format_is_incorrect));
                                }
                            }
                            @Override
                            public void onFailure(@org.jetbrains.annotations.Nullable Response<String> response, @NotNull String msg, int mWhat) {
                                loadingDialog.dismiss();
                                UUtils.showMsg(UUtils.getString(R.string.vs_unable_to_connect_to_the_download_statio));
                            }
                        }, new HashMap<>(), 5555);
                    } else {
                        UUtils.showMsg(UUtils.getString(R.string.vs_without_memory_permissions_the_download));
                    }
                }

                @Override
                public void onDenied(List<String> permissions, boolean never) {
                    if (never) {
                        UUtils.showMsg(UUtils.getString(R.string.vs_without_memory_permissions_the_download));
                        // 如果是被永久拒绝就跳转到应用权限系统设置页面
                        XXPermissions.startPermissionActivity(TermuxActivity.this, permissions);
                    } else {
                        UUtils.showMsg(UUtils.getString(R.string.vs_without_memory_permissions_the_download));
                    }
                }
            });
    }

    /**
     * 连接服务器获取版本
     */

    private void getServiceVs() {
        ip_status.setText(UUtils.getHostIP());
        new BaseHttpUtils().getUrl(VsLinks.FEED_REPOSITORY, new HttpResponseListenerBase() {
            @Override
            public void onSuccessful(@NotNull Message msg, int mWhat) {
                LogUtils.d(TAG, "getServiceVs onSuccessful connection succeeded");
                try {
                    ZDYDataBean zdyDataBean = new Gson().fromJson((String) msg.obj, ZDYDataBean.class);
                    service_status.setText(zdyDataBean.getVersionName());
                    service_eg.setText(zdyDataBean.getEngineName());

                    if (zdyDataBean.getMsg() != null && !(zdyDataBean.getMsg().isEmpty())) {
                        msg_tv.setText(zdyDataBean.getMsg());
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    service_status.setText(UUtils.getString(R.string.vs_not_connected));
                    LogUtils.d(TAG, "getServiceVs connection error:" + e.toString());
                }
            }

            @Override
            public void onFailure(@org.jetbrains.annotations.Nullable Response<String> response, @NotNull String msg, int mWhat) {
                service_status.setText(UUtils.getString(R.string.vs_not_connected));
                service_eg.setText(UUtils.getString(R.string.vs_not_connected));
                LogUtils.d(TAG, "getServiceVs data error:" + response.getException());
            }
        }, new HashMap<>(), 5555);
    }

    private void initCommand() {
        File mainFile = new File(FileUrl.INSTANCE.getMainBinUrl());
        File zt = new File(FileUrl.INSTANCE.getZt());
        if (mainFile.exists()) {
            // VictorSuite modify {@
            // Always refresh: older copies of the helper do not send the ZT socket token.
            UUtils.writerFile("runcommand/zt", zt);
            UUtils.chmod(zt);
            // @}
            // VictorSuite add {@ terminal assistant (??)
            try {
                com.termux.victor.assistant.AssistantInstaller.install(this);
            } catch (Exception ignored) {
            }
            // @}
        }
        //写入主菜单信息
        writerMainMenuConfig(false);

        //写入icon
        File mainEditMenuIconPathFile = FileIOUtils.INSTANCE.getMainEditMenuIconPathFile();
        if (!mainEditMenuIconPathFile.exists()) {
            UUtils.writerFile("mainmenu/icon/edit_menu.png", mainEditMenuIconPathFile);
        }
        XMLMainMenuConfig.setXMLErrorMessageListener(msg -> {
            error_msg.setVisibility(View.VISIBLE);
            mMainMenuList.setVisibility(View.GONE);
            error_msg.setText(msg);
        });
        error_msg.setOnClickListener(v -> {
            Intent intent = new Intent(this, EditTextActivity.class);
            intent.putExtra("edit_path", FileIOUtils.INSTANCE.getMainMenuXmlPathFile().getAbsolutePath());
            startActivity(intent);
        });
        initMenu();
    }

    private void initMenu() {
        writerMainMenuConfig(false);
        VsUserBean vsUserBean = UserSetManage.Companion.get().getVsUserBean();
        if (vsUserBean.isDisableMainConfigMenu()) {
            initListMenu(MainMenuConfig.getMainMenuCategoryDatas());
        } else {
            initListMenu(XMLMainMenuConfig.getXmlMainMenuCategoryDatas(this));
        }
    }

    private void writerMainMenuConfig(boolean cover) {
        File mainMenuXmlPathFile = FileIOUtils.INSTANCE.getMainMenuXmlPathFile();
        Locale systemLocale = getResources().getConfiguration().locale;
        String language = systemLocale.getLanguage();
        // English is the default; the Chinese menu is only used for a zh locale.
        String targetLang = (!TextUtils.isEmpty(language) && language.equals("zh")) ? "cn" : "en";

        if (!mainMenuXmlPathFile.exists() || cover) {
            Log.i(TAG, "writerMainMenuConfig create new file for language: " + targetLang);
            if ("en".equals(targetLang)) {
                UUtils.writerFile("mainmenu/en/zt_menu_config.xml", mainMenuXmlPathFile);
            } else {
                UUtils.writerFile("mainmenu/cn/zt_menu_config.xml", mainMenuXmlPathFile);
            }
        } else {
            Log.i(TAG, "writerMainMenuConfig smart update for language: " + targetLang);
            try {
                com.termux.victor.utils.XMLMergeUtils.smartUpdateMenuLanguage(this, targetLang);
            } catch (Throwable e) {
                Log.e(TAG, "Critical Error: XMLMergeUtils failed!", e);
                e.printStackTrace();
            }
        }
        // VictorSuite add {@
        // Offer default entries added in newer app versions (once each) to a menu file that already exists.
        com.termux.victor.utils.MenuDefaultsMerger.apply(this, targetLang);
        // @}
    }

    /**
     * OTG 设备广播  暂时无法使用
     */
    BroadcastReceiver mUsbReceiver = new BroadcastReceiver() {
        public void onReceive(Context context, Intent intent) {
            if (mOTGManager == null) {
                mOTGManager = new OTGManager();
            }
            //  mOTGManager.initOtg(TermuxActivity.this, intent);
        }
    };

    //监听菜单键
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        Log.i(TAG, "handleKey xxxxxxmain: ");
        if ((keyCode == KeyEvent.KEYCODE_MENU)) {
            if (getDrawer().isOpened()) {
                getDrawer().smoothClose();
            } else {
                getDrawer().smoothLeftOpen();
            }
            return false;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void indexSwitch(int index) {
        frame_file.setVisibility(View.INVISIBLE);
        session_rl.setVisibility(View.INVISIBLE);
        switch (index) {
            case 0:
                frame_file.setVisibility(View.VISIBLE);
                break;
            case 1:
                session_rl.setVisibility(View.VISIBLE);
                break;
        }
    }

    // VictorSuite add {@
    /**
     * "File Manager" drawer button handler. Victorious File Manager
     * (<a href="https://github.com/Victorious93/File-Manager">Victorious93/File-Manager</a>,
     * {@code ai.victorious.filemanager}) is a standalone app — not a library — so it is launched,
     * never embedded. If it is not installed, falls back to the existing in-app
     * {@code ZFileListFragment} (the {@code z_file.aar} browser this button opened before) so the
     * button still works for someone without it.
     */
    private void openFileManager() {
        // VictorFiles' right-edge sheet replaces the built-in file window when it is installed.
        if (VictorFilesPanel.isActive(this) && VictorFilesPanel.launch(this)) {
            return;
        }
        if (VictorFilesPanel.launchApp(this) == VictorFilesPanel.LaunchResult.STARTED) {
            return;
        }
        Toast.makeText(this, R.string.victorious_file_manager_not_installed, Toast.LENGTH_SHORT).show();
        indexSwitch(0);
        fragmentManager(0);
    }

    // @}

    // VictorSuite add {@
    /**
     * Swiping the right drawer open on its file tab pulls out VictorFiles' sheet in place of the
     * built-in file window. The drawer stays open underneath, so dismissing the sheet reveals the
     * tab buttons (sessions, AI) again. Detects the right drawer by what is on screen rather than
     * by the swipe direction constant, so a left-menu swipe never triggers it.
     */
    private void openVictorFilesPanelIfRightDrawerShowsFiles() {
        // frame_file is also visible on the AI tab; the placeholder is only there on the file tab.
        if (frame_file.getVisibility() != View.VISIBLE
            || frame_file.findViewWithTag(VictorFilesPanel.PLACEHOLDER_TAG) == null
            || !VictorFilesPanel.isActive(this)) {
            return;
        }
        Rect visible = new Rect();
        boolean shown = mIncludeRightMenu.getGlobalVisibleRect(visible)
            && visible.width() >= mIncludeRightMenu.getWidth() * 0.9f;
        if (shown) {
            VictorFilesPanel.launch(this);
        }
    }
    // @}

    private void fragmentManager(int index) {
        FragmentTransaction fragmentTransaction = getSupportFragmentManager()
            .beginTransaction();

        LogUtils.e(TAG, "fragmentManager fragmentTransaction is: " + fragmentTransaction);

        // 1. 先移除可能存在的所有 Fragment
        Fragment fileListFragment = getSupportFragmentManager()
            .findFragmentByTag("ZFileListFragment");

        if (fileListFragment != null) {
            fragmentTransaction.remove(fileListFragment);
            LogUtils.e(TAG, "Removed existing ZFileListFragment");
        }

        // 2. 立即提交移除操作，确保状态被清理
        try {
            fragmentTransaction.commitNowAllowingStateLoss();
        } catch (Exception e) {
            LogUtils.e(TAG, "Error in commitNowAllowingStateLoss: " + e.getMessage());
            // 如果 commitNow 失败，使用普通 commit
            fragmentTransaction.commitAllowingStateLoss();
            getSupportFragmentManager().executePendingTransactions();
        }

        // VictorSuite add {@
        View victorFilesPlaceholder = frame_file.findViewWithTag(VictorFilesPanel.PLACEHOLDER_TAG);
        if (victorFilesPlaceholder != null) {
            frame_file.removeView(victorFilesPlaceholder);
        }
        // @}

        switch (index) {
            case 0:
                // VictorSuite add {@
                if (VictorFilesPanel.isActive(this)) {
                    frame_file.addView(VictorFilesPanel.buildPlaceholder(this, v -> openFileManager()));
                    break;
                }
                // @}
                LogUtils.e(TAG, "fragmentManager switch ZFileListFragment. ");
                fragmentTransaction.replace(R.id.frame_file, ZFileListFragment.newInstance(), "ZFileListFragment")
                    .commitAllowingStateLoss();
                LogUtils.e(TAG, "fragmentManager switch ZFileListFragment deno. ");
                break;
        }
        VsFileConfig.INSTANCE.setCloseListener(() -> getDrawer().smoothClose());
    }

    private void locaBroadcast() {
       localBroadcastManager  = LocalBroadcastManager.getInstance(this);
        IntentFilter intentFilter = new IntentFilter("localbroadcast");
        localReceiver = new LocalReceiver();
        localBroadcastManager.registerReceiver(localReceiver,intentFilter);
    }
    // 发送消息到 Service
    private void sendMessageToService(String message) {
        Intent intent = new Intent(VS_COMMAND_SERVICES_ACTION);
        intent.putExtra("message", message);
        localBroadcastManager.sendBroadcast(intent);
    }
 // @}
    private void initListMenu(ArrayList<MainMenuCategoryData> mainMenuCategoryDatas) {
        // VictorSuite: make this core entry available in both the built-in menu and
        // the on-disk, user-edited XML menu. Do not overwrite the user's menu file.
        boolean hasCompanionApps = false;
        for (MainMenuCategoryData category : mainMenuCategoryDatas) {
            if (category.mClickArrayList == null) continue;
            for (MainMenuClickConfig item : category.mClickArrayList) {
                if (item instanceof CompanionAppsClickConfig) {
                    hasCompanionApps = true;
                    break;
                }
            }
            if (hasCompanionApps) break;
        }
        if (!hasCompanionApps) {
            ArrayList<MainMenuClickConfig> companionClicks = new ArrayList<>();
            companionClicks.add(new CompanionAppsClickConfig());
            mainMenuCategoryDatas.add(0, new MainMenuCategoryData(
                "Companion Apps", MainMenuConfig.CODE_COMMON_FUNCTIONS, companionClicks));
        }
        mMainMenuAdapter = new MainMenuAdapter(this, mainMenuCategoryDatas);
        mMainMenuList.setLayoutManager(new LinearLayoutManager(getApplicationContext()));
        mMainMenuList.setAdapter(mMainMenuAdapter);
    }
    // 美化设置
    public void beautifySettings() {
        if (UserSetManage.Companion.get().getVsUserBean().isStyleTriggerOff()) {
            getDrawer().smoothClose();
            com.zp.z_file.util.LogUtils.e(TAG, "onClick beautify Drawer is Close.");
        }
        BeautifySettingDialog mBeautifySettingDialog = new BeautifySettingDialog(this);
        mBeautifySettingDialog.setBackColorChange(new BeautifySettingDialog.BackColorChange() {
            @Override
            public void onColorChange(int color) {
                back_color.setBackgroundColor(color);
            }

            @Override
            public void onColorApChange(int ap) {

            }
        });

        mBeautifySettingDialog.setOnChangeImageFile(mFile -> setImageBackground(mFile));

        mBeautifySettingDialog.setOnChangeTextView(change -> {
            Logger.logDebug(LOG_TAG, "change:" + change);
            if (change) {
                back_color.setAlpha(0.3f);
            } else {
                back_color.setAlpha(1f);
            }
        });
        mBeautifySettingDialog.setFontColorChange(new BeautifySettingDialog.FontColorChange() {
            @Override
            public void onColorChange(int color) {
                TerminalRenderer.COLOR_TEXT = color;
                ExtraKeysView.DEFAULT_BUTTON_TEXT_COLOR = color;
                mTerminalView.invalidate();
                if (mExtraKeysView != null) {
                    mExtraKeysView.setColorButton();
                    mExtraKeysView.invalidate();
                }
            }

            @Override
            public void onColorApChange(int color) {
                TerminalRenderer.COLOR_TEXT = color;
                ExtraKeysView.DEFAULT_BUTTON_TEXT_COLOR = color;
                mTerminalView.invalidate();
                if (mExtraKeysView != null) {
                    mExtraKeysView.setColorButton();
                    mExtraKeysView.invalidate();
                }

            }
        });
        mBeautifySettingDialog.show();
        mBeautifySettingDialog.setCancelable(true);
    }

    // VictorSuite add {@
    private static final String TAG = "TermuxActivity";
    private OTGManager mOTGManager;
    private Handler mHandler = new Handler() {
        @SuppressLint("HandlerLeak")
        @Override
        public void handleMessage(@NonNull Message msg) {
            super.handleMessage(msg);
            if (!MainActivity.isConnected()) {
                mTerminalView.setVisibility(View.VISIBLE);
                VsUserBean vsUserBeanShow = UserSetManage.Companion.get().getVsUserBean();
                vsUserBeanShow.setShowCommand(true);
                UserSetManage.Companion.get().setVsUserBean(vsUserBeanShow);
            } else {
                VsUserBean vsUserBeanShow = UserSetManage.Companion.get().getVsUserBean();
                if (!vsUserBeanShow.isShowCommand()) {
                    back_img.setVisibility(View.GONE);
                    back_video.setVisibility(View.GONE);
                    setExtraKeysViewVisible(false);
                    if (mMainActivity != null) {
                        mMainActivity.setTerminalToolbarViewVisible(true);
                    }
                }
            }
        }
    };
    private BroadcastReceiver messageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String message = intent.getStringExtra("message");
            LogUtils.d(TAG, "message：" + message);
            if (TextUtils.isEmpty(message)) {
                LogUtils.d(TAG, "message is null，return：" + message);
                return;
            }
            switch (message) {
                // 调用本页面 VIEW 不可写到 Config 当中，否则可能造成内存泄漏
                case VsKeyConstants.VS_COMMAND_LEFT:
                case VsKeyConstants.VS_COMMAND_LEFT_1:
                    getDrawer().close();
                    getDrawer().smoothLeftOpen();
                    break;
                case VsKeyConstants.VS_COMMAND_RIGHT:
                case VsKeyConstants.VS_COMMAND_RIGHT_1:
                    getDrawer().close();
                    getDrawer().smoothRightOpen();
                    break;
                case VsKeyConstants.VS_COMMAND_X11_COMMAND_SHOW:
                case VsKeyConstants.VS_COMMAND_X11_COMMAND_SHOW_1:
                    showTermuxView();
                    break;
                case VsKeyConstants.VS_COMMAND_X11_COMMAND_HIDE:
                case VsKeyConstants.VS_COMMAND_X11_COMMAND_HIDE_1:
                    hideTermuxView();
                    break;
                case VsKeyConstants.VS_COMMAND_X11_KEYBOARD_SHOW:
                case VsKeyConstants.VS_COMMAND_X11_KEYBOARD_SHOW_1:
                    x11KeyboardVisible();
                    break;
                case VsKeyConstants.VS_COMMAND_X11_KEYBOARD_HIDE:
                case VsKeyConstants.VS_COMMAND_X11_KEYBOARD_HIDE_1:
                    x11KeyboardGone();
                    break;
                case VsKeyConstants.VS_COMMAND_BACKGROUND_IMAGE:
                case VsKeyConstants.VS_COMMAND_BACKGROUND_IMAGE_1:
                    setImageBackground(new File(FileUrl.INSTANCE.getMainConfigImg() + "/back.jpg"));
                    break;
                case XmlMenuConfig.MENU_UPDATE:
                    refreshMainMenu();
                    break;
                case XmlMenuConfig.MENU_RESET:
                    writerMainMenuConfig(true);
                    refreshMainMenu();
                    break;
            }
        }
    };

    private void refreshMainMenu() {
        error_msg.setVisibility(View.GONE);
        mMainMenuList.setVisibility(View.VISIBLE);
        if (mMainMenuAdapter != null) {
            mMainMenuAdapter.release();
            mMainMenuAdapter = null;
        }
        initListMenu(XMLMainMenuConfig.getXmlMainMenuCategoryDatas(TermuxActivity.this));
    }

    private void initVictorSuite() {
        mInternalPassage = UserSetManage.Companion.get().getVsUserBean().isInternalPassage();
        initSmartSwipe();
        mOTGManager = new OTGManager();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        WindowUtils.setImmersionBar(TermuxActivity.this, 0.1f);
        TermuxUtils.sendTermuxOpenedBroadcast(this);
        VsEngineManage.initEngineManage();
        createFiles();
        initVsView();
        initColorConfig();
        initStatue();
        initListener();
        initStatusBarHeight();
        initMenu();
        if(mInternalPassage && mMainActivity != null) {
            mMainActivity.init();
            regMainViewKeyDown();
        }
        try {
            startService(new Intent(this, VsSocketService.class));
        } catch (Exception e) {
            e.printStackTrace();
        }

        localBroadcastManager = LocalBroadcastManager.getInstance(this);
        // 注册接收器
        IntentFilter filter = new IntentFilter(VS_COMMAND_ACTIVITY_ACTION);
        localBroadcastManager.registerReceiver(messageReceiver, filter);
        SingletonCommunicationUtils.getInstance().setSingletonCommunicationListener(this);
    }
	// VictorSuite add {@
    private void initStatusBarHeight() {
        int statusBarHeight = UUtils.getStatusBarHeight(this);
        int navigationBarHeight = UUtils.getNavigationBarHeight(this);
        ViewGroup.LayoutParams layoutParams = scrollView_main.getLayoutParams();
        if (layoutParams != null) {
            LinearLayout.LayoutParams ll = (LinearLayout.LayoutParams) layoutParams;
            ll.topMargin = statusBarHeight + 10;
            ll.bottomMargin = navigationBarHeight + 10;
            scrollView_main.setLayoutParams(ll);
        }
        ViewGroup.LayoutParams layoutParams1 = file_layout.getLayoutParams();
        if (layoutParams1 != null) {
            LinearLayout.LayoutParams ll = (LinearLayout.LayoutParams) layoutParams1;
            ll.topMargin = statusBarHeight + 10;
            ll.bottomMargin = navigationBarHeight + 10;
            file_layout.setLayoutParams(ll);
        }

    }
    @Override
    public <T extends View> T findViewById(int id) {
        T viewById = super.findViewById(id);
        if (viewById == null) {
            viewById = mLayoutMenuAll.findViewById(id);
        }
        if (viewById == null) {
            viewById = mIncludeRightMenu.findViewById(id);
        }
        return viewById;
    }

    private void initSmartSwipe() {
        mLayoutMenuAll = UUtils.getViewLay(R.layout.layout_menu_all);
        mIncludeRightMenu = UUtils.getViewLay(R.layout.include_right_menu);
        int size = SmartSwipe.dp2px(300, this);
        // VictorSuite add {@ fleet theme for the left and right drawers
        mFleetThemeBinding = new FleetThemeBinding(this, false,
            () -> java.util.Arrays.asList(mLayoutMenuAll, mIncludeRightMenu));
        // @}
        mLayoutMenuAll.setLayoutParams(new ViewGroup.LayoutParams(size, ViewGroup.LayoutParams.MATCH_PARENT));
        mIncludeRightMenu.setLayoutParams(new ViewGroup.LayoutParams(size, ViewGroup.LayoutParams.MATCH_PARENT));
        SmartSwipeWrapper leftHorizontalMenuWrapper = SmartSwipe.wrap(mLayoutMenuAll).addConsumer(new DrawerConsumer()).enableVertical().getWrapper();
        SmartSwipeWrapper rightHorizontalMenuWrapper = SmartSwipe.wrap(mIncludeRightMenu).addConsumer(new DrawerConsumer()).enableVertical().getWrapper();
        SimpleSwipeListener listener = new SimpleSwipeListener() {
            @Override
            public void onSwipeOpened(SmartSwipeWrapper wrapper, SwipeConsumer consumer, int direction) {
                super.onSwipeOpened(wrapper, consumer, direction);
                mTerminalView.clearFocus();
                // VictorSuite add {@ fleet theme: cover rows bound since the last theme change
                if (mFleetThemeBinding != null) mFleetThemeBinding.reapply();
                // @}
                // VictorSuite add {@
                mIncludeRightMenu.post(TermuxActivity.this::openVictorFilesPanelIfRightDrawerShowsFiles);
                // @}
                if (!UserSetManage.Companion.get().getVsUserBean().isHideGuideLayout()) {
                    mGuideLayout.setVisibility(View.GONE);
                    VsUserBean vsUserBean = UserSetManage.Companion.get().getVsUserBean();
                    vsUserBean.setHideGuideLayout(true);
                    UserSetManage.Companion.get().setVsUserBean(vsUserBean);
                }
            }

            @Override
            public void onSwipeClosed(SmartSwipeWrapper wrapper, SwipeConsumer consumer, int direction) {
                super.onSwipeClosed(wrapper, consumer, direction);
                mTerminalView.requestFocus();
            }
        };

         mSlidingConsumer = new SlidingConsumer()
            .setDrawerExpandable(true)
            //horizontal menu
            // .setHorizontalDrawerView(horizontalMenuWrapper)
            .setLeftDrawerView(leftHorizontalMenuWrapper)
            .setRightDrawerView(rightHorizontalMenuWrapper)
            .showScrimAndShadowOutsideContentView()
            //set the translucent color of scrim (default is 0:transparent)
            .setScrimColor(0xFFFFFF)
            .setShadowSize(SmartSwipe.dp2px(10, this))
            .setShadowColor(0xFFFFFF)
            .addListener(listener)
            //set edge size to swipe to 20dp (default is 0: whole range of the contentView bounds)
            .setEdgeSize(SmartSwipe.dp2px(20, this))
            .as(SlidingConsumer.class);
        mSlidingConsumer.setRelativeMoveFactor(100);
        SmartSwipe.wrap(this)
            //add new consumer to this activity wrapper
            .addConsumer(mSlidingConsumer).enableVertical();
    }

    private void initListener() {
        mTerminalView.getTextSelectionCursorControllerView().setAddCommend(edit -> {
            if (!TextUtils.isEmpty(edit)) {
                UUtils.showMsg(UUtils.getString(R.string.add_commend_msg_ok));
                FileIOUtils.INSTANCE.commendSave(edit, edit, false);
            } else {
                UUtils.showMsg(UUtils.getString(R.string.add_commend_msg_fail));
            }

        });

        mTerminalView.setActionPointer2ClickListener(() -> openToolDialog(true, 0, -1));
    }

    private void openToolDialog(boolean isShowToolDialog, int index, int findKey) {
        if (isShowToolDialog) {
            if (UserSetManage.Companion.get().getVsUserBean().isToolShow()) {
                return;
            }
        }
        CommonCommandsDialog mCommonCommandsDialog = new CommonCommandsDialog(TermuxActivity.this);
        mCommonCommandsDialog.show();
        mCommonCommandsDialog.setCancelable(true);
        mCommonCommandsDialog.setFindKey(findKey);
    }
    // VictorSuite add {@
    private void regMainViewKeyDown() {
        if (mMainActivity != null) {
            mMainActivity.setMainActivityOnKeyDown((keyCode, keyEvent) -> {
                Log.i(TAG, "handleKey keyCode termux: " + keyCode);
                if (UserSetManage.Companion.get()
                    .getVsUserBean().isResetVolume()) {
                    return false;
                }
                Log.i(TAG, "handleKey keyCode getDrawer().isOpened(): " + getDrawer().isOpened());
                if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                    if (getDrawer().isOpened()) {
                        getDrawer().smoothClose();
                    } else {
                        getDrawer().smoothRightOpen();
                    }
                } else if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                    if (getDrawer().isOpened()) {
                        getDrawer().smoothClose();
                    } else {
                        getDrawer().smoothLeftOpen();
                    }
                } else if (keyCode == KeyEvent.FLAG_KEEP_TOUCH_MODE) {
                    finish();
                }
                return true;
            });
            if (mInternalPassage) {
                mMainActivity.setSettingsClick(() -> startActivity(new Intent(TermuxActivity.this, VsSettingsActivity.class)));
            }
        }
    }
    // @}
    private LoadingDialog mLoadingDialog;
    public void showDialog(boolean b) {
        if (b) {
            mLoadingDialog = new LoadingDialog(TermuxActivity.this);
            mLoadingDialog.show();
        } else {
            if (mLoadingDialog != null && mLoadingDialog.isShowing()) {
                mLoadingDialog.dismiss();
            }
        }
    }

    public void vShell(@NonNull ArrayList<String> environment, @NonNull ArrayList<String> processArgs) {
        if (environment == null || processArgs == null) {
            return;
        }
        mTerminalView.sendTextToTerminal(UUtils.arrayListToStringShell(processArgs) + "\n");
    }

    public void setKeyBordView(View mView) {
        if (mView == null) {
            LogUtils.d(TAG, "key View is null, return.");
            return;
        }
        if (key_bord.getChildCount() > 0) {
            key_bord.removeAllViews();
            getTerminalToolbarViewPager().setVisibility(View.VISIBLE);
            mTerminalView.stopTextSelectionMode();

            KeyboardUtils.clearDisableSoftKeyboardFlags(TermuxActivity.this);
            KeyboardUtils.toggleSoftKeyboard(TermuxActivity.this);
        } else {
            try {
                key_bord.addView(mView);
                getTerminalToolbarViewPager().setVisibility(View.GONE);
            } catch (Exception e) {
                e.printStackTrace();
                key_bord.removeAllViews();
            }

            KeyboardUtils.disableSoftKeyboard(TermuxActivity.this, mTerminalView);
        }
    }
    public void setVideoBack(File file) {
        VideoUtils.getInstance().setVideoView(back_video);
        VideoUtils.getInstance().start(file);
        back_video.setVisibility(View.VISIBLE);
        back_img.setVisibility(View.GONE);
        LogUtils.d(TAG, "BackVideo set file is :" + file.getAbsolutePath());
    }

    public void clear() {
        VideoUtils.getInstance().onDestroy();
        back_video.setVisibility(View.GONE);
        back_img.setVisibility(View.GONE);
        back_color.setVisibility(View.GONE);
        TerminalRenderer.COLOR_TEXT = Color.parseColor("#ffffff");
        ExtraKeysView.DEFAULT_BUTTON_TEXT_COLOR = Color.parseColor("#ffffff");
        mTerminalView.invalidate();
        if (mExtraKeysView != null) {
            mExtraKeysView.setColorButton();
            mExtraKeysView.invalidate();
        }
    }

    public void initColorConfig() {
        Log.i(TAG, "initStatuexxxxxxxx initColorConfig....: ");
        String font_color = OtherPrefs.getStringOther("font_color");
        String back_color = OtherPrefs.getStringOther("back_color");
        String change_text = OtherPrefs.getStringOther("change_text");

        if (!(font_color == null || font_color.isEmpty() || font_color.equals("def"))) {
            try {
                int color = Integer.parseInt(font_color);
                TerminalRenderer.COLOR_TEXT = color;
                ExtraKeysView.DEFAULT_BUTTON_TEXT_COLOR = color;
                mTerminalView.invalidate();
                UUtils.showLog("Test:111111");
                if (mExtraKeysView != null) {
                    mExtraKeysView.setColorButton();
                    mExtraKeysView.invalidate();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if (!(back_color == null || back_color.isEmpty() || back_color.equals("def"))) {
            try {
                int color = Integer.parseInt(back_color);
                this.back_color.setBackgroundColor(color);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if ((change_text == null || change_text.isEmpty() || change_text.equals("def"))) {
            this.back_color.setAlpha(1f);
        } else {
            this.back_color.setAlpha(0.3f);
        }

        setSummaryVisible();
        if (FileIOUtils.INSTANCE.isPathVideo()) {
            //有视频
            String pathVideo = FileIOUtils.INSTANCE.getPathVideo();
            if (!TextUtils.isEmpty(pathVideo)) {
                File file = new File(pathVideo);
                if (file.exists()) {
                    VideoUtils.getInstance().setVideoView(back_video);
                    VideoUtils.getInstance().start(file);
                    back_video.setVisibility(View.VISIBLE);
                    back_img.setVisibility(View.GONE);
                }
            }
        } else {
            //没有视频
            File file = new File(FileUrl.INSTANCE.getMainConfigImg() + "/back.jpg");
            if (file.exists()) {
                Glide.with(TermuxActivity.this).load(file).diskCacheStrategy(DiskCacheStrategy.NONE).skipMemoryCache(true).into(back_img);
                back_video.setVisibility(View.GONE);
                back_img.setVisibility(View.VISIBLE);
            }
        }
		// @}
    }

    private void setSummaryVisible() {
        // Background tips overlay removed; nothing to toggle (see VsTipsDialog).
    }
    // @}

    private void onResumeInit() {
        //初始化VictorSuite 引擎
        Logger.logVerbose(LOG_TAG, "onResume");
        // VictorSuite add {@
        VideoUtils.getInstance().onResume();
        initUserData();
        if (mInternalPassage && mMainActivity != null) {
            mMainActivity.onResume();
        }
        // @}
        IntentFilter filter = new IntentFilter();
        filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        filter.addAction(OTGManager.OTGManagerConstant.INSTANCE.getACTION_USB_PERMISSION());
        registerReceiver(mUsbReceiver, filter);
    }

	 // VictorSuite add {@
    private void initUserData() {
        VsUserBean vsUserBean = UserSetManage.Companion.get().getVsUserBean();
        if (vsUserBean.isOpenDownloadFileServices()) {
            new Thread(() -> {
               if (!FileHttpUtils.Companion.get().isServicesRun()) {
                   FileHttpUtils.Companion.get().bootHttp();
               }
            }).start();
        }
    }
    //@}

  // VictorSuite add {@
    @Override
    protected void onRestart() {
        super.onRestart();
    }
	// @}

    private void onDestroyInit() {
        if (SingletonCommunicationUtils.isSingletonCommunicationListenerNull) {
            SingletonCommunicationUtils.getInstance().setSingletonCommunicationListener(null);
        }
        SingletonCommunicationUtils.isSingletonCommunicationListenerNull = true;
        unregisterReceiver(mUsbReceiver);
        if (localBroadcastManager!= null) {
            localBroadcastManager.unregisterReceiver(localReceiver);
            localBroadcastManager.unregisterReceiver(messageReceiver);
        }
        MainMenuAdapter adapter = mMainMenuAdapter;
        if (adapter != null) {
            adapter.release();
        }
        mMainMenuAdapter = null;
        VideoUtils.getInstance().onDestroy();
        if (mInternalPassage && mMainActivity != null) {
            mMainActivity.onDestroy(this);
        }
        MarkDownAPI.create(this).release();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (mInternalPassage && mMainActivity != null) {
            mMainActivity.onWindowFocusChanged(hasFocus);
        }
    }


    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (mInternalPassage && mMainActivity != null) {
            mMainActivity.onConfigurationChanged(newConfig);
        }
    }

    private void onActivityResultVsInit(int requestCode, int resultCode, @Nullable Intent data) {
        //导入SSH密钥
        if (requestCode == com.termux.victor.view.BoomWindow.REQUEST_CODE_IMPORT_KEY && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                String alias = com.termux.victor.view.BoomWindow.PENDING_IMPORT_ALIAS;
                if (TextUtils.isEmpty(alias)) {
                    UUtils.showMsg(UUtils.getString(R.string.vs_ssh_improt_fail));
                    return;
                }
                try {
                    File targetKeyFile = com.termux.victor.utils.SSHKeyUtils.getKeyFile(alias);
                    File sshDir = targetKeyFile.getParentFile();
                    if (!sshDir.exists()) sshDir.mkdirs();

                    InputStream is = getContentResolver().openInputStream(uri);
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(targetKeyFile);

                    byte[] buffer = new byte[4096];
                    int length;
                    while ((length = is.read(buffer)) > 0) {
                        fos.write(buffer, 0, length);
                    }
                    fos.flush();
                    fos.close();
                    is.close();
                    try {
                        android.system.Os.chmod(targetKeyFile.getAbsolutePath(), 0600);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    UUtils.showMsg(UUtils.getString(R.string.vs_ssh_improt_success) + targetKeyFile.getName());
                } catch (Exception e) {
                    UUtils.showMsg(UUtils.getString(R.string.vs_ssh_improt_fail_error) + e.getMessage());
                    e.printStackTrace();
                }
            }
        }
    }

    public void restartActivity() {
        SingletonCommunicationUtils.isSingletonCommunicationListenerNull = false;
        if (!isFinishing()) {
            UUtils.showMsg(UUtils.getString(R.string.vs_recreate));
            Intent intent = new Intent(this, TermuxActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            overridePendingTransition(0, 0);
        }
    }


    @Override
    public void sendTextToTerminal(String command) {
        LogUtils.i(TAG, "sendTextToTerminal command: " + command);
        getTerminalView().sendTextToTerminal(command);
    }

    @Override
    public void sendTextToTerminalAlt(String command, boolean isAlt) {
        LogUtils.i(TAG, "sendTextToTerminal command: " + command + " ,isAlt: " + isAlt);
        getTerminalView().sendTextToTerminalAlt(command, isAlt);
    }

    @Override
    public void sendTextToTerminalCtrl(String command, boolean isCtrl) {
        LogUtils.i(TAG, "sendTextToTerminal command: " + command + " ,isAlt: " + isCtrl);
        getTerminalView().sendTextToTerminalCtrl(command, isCtrl);
    }

    @Override
    public void onTerminalExtraKeyButtonClick(String key) {
        LogUtils.i(TAG, "onTerminalExtraKeyButtonClick key: " + key);
        mTermuxTerminalExtraKeys.onTerminalExtraKeyButtonClick(null, key, false ,false ,false , false);

    }

    /***************************************** VICTOR SUITE END ******************************************/
}
