// Adapted for VictorSuite from Termux:X11's shell loader
// (https://github.com/termux/termux-x11, shell-loader/src/main/java/com/termux/x11/Loader.java,
// via Victorious93/VictorX11), GPL-3.0. Changes: lives inside the VictorSuite APK instead of a separate
// loader.apk, and trusts the X11 app by full SHA-256 certificate fingerprint (VictorSuite's own signing
// certificate, or the upstream Termux:X11 test key) instead of a baked-in int hash.
package com.termux.victor.x11;

import java.security.MessageDigest;
import java.util.Locale;

/**
 * Command-line entry point for {@code termux-x11}, started by {@code app_process} with VictorSuite's own
 * APK on CLASSPATH (see assets/x11/termux-x11).
 * <ol>
 * <li>Check that the X11 companion app ({@link #X11_PACKAGE}) is installed.</li>
 * <li>Check that it carries exactly one signing certificate, and that it is VictorSuite's own certificate
 * (a VictorX11 sharedUid build) or the upstream Termux:X11 test key, so a replaced APK can't run code
 * as the terminal user.</li>
 * <li>Load the companion's {@code CmdEntryPoint} with a {@code PathClassLoader} and run its main.</li>
 * </ol>
 */
public final class X11Loader {
    public static final String X11_PACKAGE = "com.termux.x11";
    public static final String HOST_PACKAGE = "com.termux";
    public static final String DEFAULT_CLASS = "com.termux.x11.CmdEntryPoint";
    /** Upstream termux/termux-x11 lorie-app/testkey_untrusted.jks; nightly releases are signed with it. */
    public static final String UPSTREAM_TEST_KEY_SHA256 =
        "B6DA01480EEFD5FBF2CD3771B8D1021EC791304BDD6C4BF41D3FAABAD48EE5E1";
    private static final String TAG = "VictorSuite:X11 loader";

    private X11Loader() {}

    public static void main(String[] args) {
        String cls = System.getenv("TERMUX_X11_LOADER_OVERRIDE_CMDENTRYPOINT_CLASS");
        cls = cls != null ? cls : DEFAULT_CLASS;
        try {
            android.content.pm.PackageInfo target = packageInfo(X11_PACKAGE);
            if (target == null) {
                System.err.println("The X11 app (" + X11_PACKAGE + ") is not installed.\n"
                    + "Install VictorX11 from VictorSuite's Companion Apps screen, then try again.");
                return;
            }
            android.content.pm.PackageInfo host = packageInfo(HOST_PACKAGE);
            String hostCert = host != null && host.signatures != null && host.signatures.length == 1
                ? sha256(host.signatures[0].toByteArray()) : null;
            if (target.signatures == null || target.signatures.length != 1
                || !isTrusted(sha256(target.signatures[0].toByteArray()), hostCert)) {
                System.err.println("The installed " + X11_PACKAGE + " app is not signed with VictorSuite's key "
                    + "or the upstream Termux:X11 key, so it was not started.\n"
                    + "Reinstall VictorX11 from VictorSuite's Companion Apps screen.");
                return;
            }
            android.util.Log.i(TAG, "loading " + target.applicationInfo.sourceDir + "::" + cls + "::main");
            Class<?> targetClass = Class.forName(cls, true,
                new dalvik.system.PathClassLoader(target.applicationInfo.sourceDir, null, ClassLoader.getSystemClassLoader()));
            targetClass.getMethod("main", String[].class).invoke(null, (Object) args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            e.getCause().printStackTrace(System.err);
        } catch (Throwable e) {
            android.util.Log.e(TAG, "Loader error", e);
            e.printStackTrace(System.err);
        }
    }

    @SuppressWarnings("deprecation")
    private static android.content.pm.PackageInfo packageInfo(String pkg) throws Exception {
        return android.os.Build.VERSION.SDK_INT <= 32
            ? android.app.ActivityThread.getPackageManager().getPackageInfo(pkg, android.content.pm.PackageManager.GET_SIGNATURES, 0)
            : android.app.ActivityThread.getPackageManager().getPackageInfo(pkg, (long) android.content.pm.PackageManager.GET_SIGNATURES, 0);
    }

    /** Whether an X11 app certificate (SHA-256 hex) may be loaded, given VictorSuite's own (may be null). */
    public static boolean isTrusted(String targetSha256, String hostSha256) {
        if (targetSha256 == null || targetSha256.isEmpty()) return false;
        String t = normalize(targetSha256);
        return t.equals(UPSTREAM_TEST_KEY_SHA256) || (hostSha256 != null && t.equals(normalize(hostSha256)));
    }

    static String normalize(String hex) {
        return hex.replace(":", "").trim().toUpperCase(Locale.ROOT);
    }

    public static String sha256(byte[] data) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder sb = new StringBuilder(d.length * 2);
        for (byte b : d) sb.append(String.format(Locale.ROOT, "%02X", b));
        return sb.toString();
    }
}
