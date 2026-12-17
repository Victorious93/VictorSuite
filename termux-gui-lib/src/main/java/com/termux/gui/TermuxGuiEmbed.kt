package com.termux.gui

// VictorSuite add {@
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ComponentInfo
import android.content.pm.PackageManager
import android.util.Log

/**
 * On/off switch for the Termux:GUI code built into VictorSuite.
 *
 * Every `com.termux.gui.*` manifest component is declared `android:enabled="false"`. Turning the feature on
 * enables them; turning it off disables them again and stops the service. The setting defaults to off.
 *
 * Scripts reach the receiver through VictorSuite's termux-am socket server, which sends broadcasts aimed at the
 * standalone app (`com.termux.gui/.GUIReceiver`) to the built-in receiver while it is enabled
 * (`com.termux.shared.shell.am.GuiBroadcastRoute`). The termux-gui Python, C and Bash libraries all try
 * termux-am first, so they work unchanged.
 */
object TermuxGuiEmbed {

    private const val LOG_TAG = "TermuxGuiEmbed"

    private const val PREFS_NAME = "termux_gui_embed"
    private const val KEY_ENABLED = "enabled"

    /** All built-in components live under this package, so they can be found without a list. */
    private const val COMPONENT_PACKAGE_PREFIX = "com.termux.gui."

    /**
     * Version code of the upstream Termux:GUI release these sources match (termux/termux-gui versionCode 8,
     * versionName 1.0.0). Reported to clients that ask for the plugin version.
     */
    const val UPSTREAM_VERSION_CODE = 8

    @JvmStatic
    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    /** Call from `Application.onCreate()`. Brings component state in line with the setting. */
    @JvmStatic
    @Synchronized
    fun init(app: Application) {
        App.attach(app)
        val enabled = isEnabled(app)
        if (isReceiverEnabled(app) != enabled) {
            applyComponentState(app, enabled)
        }
        if (enabled) start(app)
    }

    @JvmStatic
    @Synchronized
    fun setEnabled(context: Context, enabled: Boolean) {
        val app = context.applicationContext as Application
        App.attach(app)
        prefs(app).edit().putBoolean(KEY_ENABLED, enabled).commit()
        applyComponentState(app, enabled)
        if (enabled) {
            start(app)
        } else {
            app.stopService(Intent(app, GUIService::class.java))
        }
    }

    private fun start(app: Application) {
        Settings.instance.load(app)
        App.cleanupTasks(app)
    }

    private fun isReceiverEnabled(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(ComponentName(context, GUIReceiver::class.java)) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    @Suppress("DEPRECATION")
    private fun applyComponentState(context: Context, enabled: Boolean) {
        val pm = context.packageManager
        val pkg = context.packageName
        val state = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        try {
            // GET_DISABLED_COMPONENTS is needed so components that are currently disabled are listed.
            val info = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES or PackageManager.GET_RECEIVERS or
                PackageManager.GET_SERVICES or PackageManager.GET_DISABLED_COMPONENTS)
            var count = 0
            count += setState(pm, pkg, info.activities, state)
            count += setState(pm, pkg, info.receivers, state)
            count += setState(pm, pkg, info.services, state)
            Log.i(LOG_TAG, "Termux:GUI components " + (if (enabled) "enabled" else "disabled") + ": " + count)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.e(LOG_TAG, "Failed to list components of $pkg", e)
        }
    }

    private fun setState(pm: PackageManager, pkg: String, components: Array<out ComponentInfo>?, state: Int): Int {
        if (components == null) return 0
        var count = 0
        for (component in components) {
            if (isGuiComponent(component.name)) {
                pm.setComponentEnabledSetting(ComponentName(pkg, component.name), state, PackageManager.DONT_KILL_APP)
                count++
            }
        }
        return count
    }

    /** True for component class names that belong to the built-in Termux:GUI. */
    @JvmStatic
    fun isGuiComponent(className: String): Boolean = className.startsWith(COMPONENT_PACKAGE_PREFIX)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
// @}
