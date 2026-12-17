# termux-gui-lib

Vendored copy of the Termux:GUI app, built as a library so it runs inside the VictorSuite APK
(`applicationId` `com.termux`) instead of as the separate `com.termux.gui` app. Its `hbuffers` module is
vendored next to it as `termux-gui-hbuffers`.

- Upstream: https://github.com/termux/termux-gui (via the Victorious93/VictorGUI fork)
- Pin: Victorious93/VictorGUI `main` `50f128af2fd17ad2f3fbc4a912c3f3285730d4fd` (2026-12-12). Its app and
  `hbuffers` sources match upstream termux/termux-gui as of its last commit (2025-06-26, versionCode 8,
  versionName 1.0.0); the fork only adds docs.
- License: GPLv3 (`LICENSE` in the upstream tree)

## What differs from upstream

Every change inside an upstream file is marked `// VictorSuite add {@ ... // @}`, `// VictorSuite modify`
or `/* VictorSuite modify */`. Files added or removed as a whole are listed here.

- Build: `app/build.gradle` became `termux-gui-lib/build.gradle` (`com.android.library`, VictorSuite's
  compile/min/target SDK and NDK, Java 17). Upstream's `gen-proto-keycodes` and `ensure-sources` tasks are left
  out. `protobuf-gradle-plugin` is `0.10.1` (Gradle 9). `appcompat`, `material`, `coroutines` and
  `security-crypto` use the versions VictorSuite already ships.
- `AndroidManifest.xml`: rewritten. No `sharedUserId`, no `<application>` attributes, no launcher entry.
  Every component is `android:enabled="false"`; `TermuxGuiEmbed` enables them at runtime. Each activity names
  its theme. `GUIConfigActivity` is not exported (VictorSuite Settings opens it).
- Added: `TermuxGuiEmbed` (on/off switch, off by default), `GuiNotificationChannels`.
- `App`: no longer an `Application` subclass. `TermuxGuiEmbed` attaches VictorSuite's Application. The
  upstream default uncaught exception handler is not installed (it would hide crashes in the whole app).
- `GUIReceiver` refuses connection requests while the setting is off.
- `GUIService`: foreground notification id `100` -> `1340` (next to Termux's 1337-1339).
- Notification channels are namespaced (`termux_gui_service`, `termux_gui_script_<id>`), so scripts cannot
  post into or delete VictorSuite's own channels; "delete all notification channels" in the Termux:GUI settings
  removes only these.
- `Settings`: preferences file `settings_prefs` -> `termux_gui_settings_prefs`.
- The plugin version reported to clients is `TermuxGuiEmbed.UPSTREAM_VERSION_CODE` (8), because library
  modules have no `BuildConfig.VERSION_CODE`.
- Resources: removed the launcher icons; renamed `app_name` -> `termux_gui_app_name`,
  `ic_service_notification` -> `termux_gui_ic_service_notification`, `TermuxAlertDialogStyle` ->
  `TermuxGuiAlertDialogStyle` (VictorSuite defines the first two and a non-AppCompat version of the third).
  The widget preview uses `@drawable/termux_gui`. Task descriptions use the app's own icon.
- `consumer-rules.pro` keeps upstream's keep rules but not its global `-dontobfuscate` / `-print*` options.
- Not vendored: `externaltest`, `androidTest`, `fastlane`, the debug keystore.

## How scripts reach it

The termux-gui client libraries (Python `termuxgui`, C `termux-gui-c`, Bash `tgui-bash`) connect with
`termux-am broadcast -n com.termux.gui/.GUIReceiver --es mainSocket ... --es eventSocket ...` and fall back to
`am` only if `termux-am` fails. `termux-am` runs inside VictorSuite through the termux-am socket server, and
`com.termux.shared.shell.am.GuiBroadcastRoute` (called from `AmSocketServer`) points that target at
`com.termux/com.termux.gui.GUIReceiver` while the built-in receiver is enabled. So the libraries work without
changes. Limits:

- The termux-am socket server must be on (`run-termux-am-socket-server`, default true). The plain `am`
  fallback is not rerouted.
- The receiver is not exported. Only the app's own UID (the VictorSuite shell) can reach it, and
  `ConnectionHandler` also checks that both sockets belong to that UID, as upstream does.

## Updating from upstream

Diff upstream `app/src/main` and `hbuffers/src/main` against the previous pin, apply the changes here, and
keep every marked change above. Re-run `BuiltInGuiWiringTest`.
