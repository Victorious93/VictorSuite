package com.termux.shared.shell.am;

// VictorSuite add {@
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;

/**
 * Sends Termux:GUI connection broadcasts to the Termux:GUI built into VictorSuite.
 *
 * The termux-gui client libraries (Python, C and Bash) connect by running
 * {@code termux-am broadcast -n com.termux.gui/.GUIReceiver --es mainSocket ... --es eventSocket ...}.
 * That component belongs to the standalone Termux:GUI app. While the built-in copy is switched on
 * (its {@code com.termux.gui.GUIReceiver} component is enabled in this package), this rewrites the
 * {@code -n} target of such a broadcast to the built-in receiver, so existing scripts and libraries
 * work without changes. Nothing else is touched: other commands, other components, and the same
 * broadcast while the built-in copy is off are passed through as they came.
 */
public final class GuiBroadcastRoute {

    /** Class name of the receiver, the same in the standalone app and the built-in copy. */
    public static final String RECEIVER_CLASS = "com.termux.gui.GUIReceiver";

    private static final String STANDALONE_SHORT = "com.termux.gui/.GUIReceiver";
    private static final String STANDALONE_FULL = "com.termux.gui/" + RECEIVER_CLASS;

    private GuiBroadcastRoute() {}

    /** Returns the command to run: {@code args} itself, or a rewritten copy when the built-in copy is on. */
    @NonNull
    public static String[] apply(@NonNull Context context, @NonNull String[] args) {
        if (!targetsStandalone(args)) return args;
        if (!isBuiltInEnabled(context)) return args;
        return rewrite(args, context.getPackageName());
    }

    /** True for {@code broadcast} commands whose {@code -n} target is the standalone Termux:GUI receiver. */
    public static boolean targetsStandalone(@NonNull String[] args) {
        if (args.length == 0 || !"broadcast".equals(args[0])) return false;
        for (int i = 1; i < args.length - 1; i++) {
            if ("-n".equals(args[i]) && isStandaloneComponent(args[i + 1])) return true;
        }
        return false;
    }

    /** Copy of {@code args} with every standalone Termux:GUI {@code -n} target pointed at {@code ownPackage}. */
    @NonNull
    public static String[] rewrite(@NonNull String[] args, @NonNull String ownPackage) {
        String[] out = args.clone();
        for (int i = 1; i < out.length - 1; i++) {
            if ("-n".equals(out[i]) && isStandaloneComponent(out[i + 1])) {
                out[i + 1] = ownPackage + "/" + RECEIVER_CLASS;
            }
        }
        return out;
    }

    static boolean isStandaloneComponent(String value) {
        return STANDALONE_SHORT.equals(value) || STANDALONE_FULL.equals(value);
    }

    private static boolean isBuiltInEnabled(@NonNull Context context) {
        try {
            return context.getPackageManager().getComponentEnabledSetting(
                new ComponentName(context.getPackageName(), RECEIVER_CLASS))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        } catch (IllegalArgumentException e) {
            return false; // no such component in this build
        }
    }
}
// @}
