# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Also read [`ARCHITECTURE.md`](ARCHITECTURE.md) (modules, inbound/outbound surfaces, trust model) and [`ROADMAP.md`](ROADMAP.md) (ordered phase queue).

## Build commands

```sh
# Debug APK (all ABIs)
./gradlew :app:assembleDebug --stacktrace

# Single-module build
./gradlew :termux-shared:assembleDebug

# Unit tests (JVM only — no device required). App and terminal modules both have suites.
./gradlew :app:testDebugUnitTest :terminal-emulator:testDebugUnitTest --continue

# Script regressions (temporary fixtures; no model calls or privileged device commands)
python3 -m unittest discover -s tests/ai-agents -p 'test_*.py' -v
python3 -m unittest discover -s tests/ci -p 'test_*.py' -v
bash tests/ai-agents/test_vsphone_gate.sh
bash tests/pc/test_victor_pc_setup.sh

# Instrumented tests (requires a connected device or emulator; termux-shared/src/androidTest)
./gradlew :termux-shared:connectedAndroidTest

# Full clean
./gradlew clean
```

The `TERMUX_PACKAGE_VARIANT` env var selects the bootstrap variant baked into the APK (`apt-android-7` by default, or `apt-android-5`). The NDK version is set in `gradle.properties` (`ndkVersion`) and can be overridden at build time via `JITPACK_NDK_VERSION`.

Checkstyle: `config/android-checkstyle.gradle` defines a `checkstyle` task (`ignoreFailures = true`), but as of 2026-10-15 no build file applies it, so `./gradlew checkstyle` is probably not available (not run to confirm).

SDK levels (`gradle.properties`): minSdk 23, **targetSdk 28 (intentional: keeps Termux exec / `$PREFIX` working; do not raise it)**, compileSdk 36, NDK 29.0.14206865. App version `0.118.3.64` (versionCode 126) in `app/build.gradle`.

CI (`.github/workflows/android.yml`, "Build") runs `:app:assembleDebug --stacktrace`, both JVM suites, and the Python/shell regressions on push to `main`, PRs targeting `main`, and manual dispatch, using JDK 17, Android SDK platform-36 / build-tools-36.0.0, NDK 29.0.14206865. The JUnit XML gates cover both modules, and APK checks require the embedded API helper and core libraries for every supported ABI. Lint and instrumented tests are not run in CI. APK upload is `continue-on-error` so artifact quota can't fail the job. A second job, `release`, depends on successful build validation and runs on push to `main` and manual dispatch, building signed release APKs only if the repo secrets `SIGNING_KEYSTORE_BASE64`, `KEY_ALIAS`, `KEY_PASSWORD` and `STORE_PASSWORD` are set. On a push to `main` it also creates the pre-release `v<versionName>` with the APKs attached, using the `versionName` in `app/build.gradle`; if that release already exists it skips, so **bump `versionName`/`versionCode` to publish a new release**. Manual dispatch builds and uploads the 14-day artifact but never publishes. See `docs/STABILITY_REPAIRS.md` for the latest local validation and its runtime limits.

## Architecture overview

Product direction (`docs/SUITE_PLAN.md`, planning only): VictorSuite and RootForge OS (`Victorious93/rootforge-os`) stay **two separate APKs** in one suite (shared Kotlin library, shared JSON command schema, deep-link handoff). `docs/MERGE_PLAN.md` (one-APK plan) is superseded/stub. `docs/AI_CLIS.md` documents `scripts/ai-cli-setup.sh` (not yet run on a real device).

VictorSuite is a Termux fork (keeps `applicationId com.termux` and the `RUN_COMMAND` contract) built on top of an inherited Termux-derived codebase. It is a five-module Android Gradle project:

| Module | Role |
|---|---|
| `terminal-emulator` | Pure-Java/JNI VT100/xterm terminal state machine; no Android UI dependencies. |
| `terminal-view` | Android `View` that renders a `TerminalEmulator` and handles input. Depends on `:terminal-emulator`. |
| `termux-shared` | Shared utilities used by both `:app` and companion Termux apps (file utils, logger, settings, crash handling, JNI helpers, local Unix socket). |
| `termux-api-lib` | Vendored copy of the Termux:API app (`termux/termux-api` via Victorious93/VictorAPI `7f2b91e8`, GPLv3) built as a library so it runs inside the `com.termux` APK. See "Embedded Termux:API" below and `termux-api-lib/UPSTREAM.md`. |
| `termux-gui-lib`, `termux-gui-hbuffers` | Vendored copy of the Termux:GUI app (`termux/termux-gui` via Victorious93/VictorGUI `50f128a`, GPLv3) built as libraries, off by default. See "Built-in Termux:GUI" below and `termux-gui-lib/UPSTREAM.md`. |
| `app` | The main application. Contains all VictorSuite additions under `com.termux.victor`. |

### `app` source layout

Under `app/src/main/java/com/termux/`:

- **`app/`** — upstream Termux entry points (`TermuxApplication`, `TermuxActivity`, settings fragments, terminal I/O, broadcast/event handling). Minimal VictorSuite changes here.
- **`victor/`** — all inherited and VictorSuite additions. Organised by feature area (see below).
- **`filepicker/`** — file-picker Activity.
- **`test/`** — small utility class used from unit tests.

### `victor` feature areas

- **`config/mainmenu/`** — drawer menu registration. `MainMenuConfig.init()` builds `MainMenuCategoryData` lists from individual `*ClickConfig` objects. To add a menu item, create a `MainMenuClickConfig` impl and register it here.
- **`config/ztcommand/`** — `VsSocketService` runs a loopback-only TCP server on port 19951 that accepts JSON command packets. Every request must start with the per-install token in `~/.termux/zt.token` (`VsCommandAuth`); the bundled `zt` helper sends it, and older clients that omit it are refused. Commands are dispatched through `VsConfig` impls (each has a numeric `getId()` and returns a shell command string). `VsCommandConfigStore` persists command definitions.
- **`engine/`** — `VsEngineManage` is a no-op stub for an optional engine add-on (none is shipped). If that APK is absent the engine calls fail silently; the rest of the app continues working.
- **`plugin/`** — plugin framework (see `PLUGINS.md`). Key files: `PluginRegistry`, `PluginManifest`, `PluginConfigStore` (encrypted SharedPreferences), `PluginLogger` (JSONL audit log), `PluginProcessLauncher`. Enable path: `register → acknowledgeAuthorizedUse → enable`; both registry and launcher enforce the invariant independently.
- **`deepseek/markdown/`** — `MarkDownAPI` (plus link-resolver helpers) used by `TermuxActivity` to render markdown in the info sidebar. The former in-app DeepSeek/Claude chat, key/settings screens, and API clients were removed. The drawer AI button and Settings AI entry launch DroidCommand AI via `victor/droidcommand/DroidCommandAi` (`ai.droidcommand.app`).
- **`back/`** — backup/restore UI (`BackViewModel`, `RestoreViewModel`). Supports `.tar.gz`, `.tar.bz2`, `.tar.xz`, `.tar.Z` archives.
- **`theme/`** — read-only fleet theme client for VictorLaunch's `content://com.victorious.launch.theme/current` (spec: `Victorious93/victorlaunch` `docs/specs/FLEET_THEME.md`). `FleetThemeClient` verifies the provider owner + cert pin (`FleetThemePins`) before and after each query, listens with a ContentObserver + runtime exported receiver, and falls back to the built-in theme on any failure. `FleetThemeApplier` recolours only View/XML chrome (both drawers, `VsSettingsActivity`, `VictorSuiteSettingsActivity`, stock `SettingsActivity` action bar), never terminal colours. Pure logic (`FleetThemeParser`, `FleetThemePins`, `FleetThemeRoleMap`) has JVM tests in `app/src/test/.../theme/`.
- **`pc/`** — "My PC" (PC mirrors and controls this phone with scrcpy over wireless ADB on Wi-Fi/Tailscale). `MyPcActivity` is a guidance screen behind a mandatory warning; it opens no listener, and `PcMirrorNet`/`PcMirrorCommands` only accept private-LAN or Tailscale IPv4 addresses. It is the opposite direction of the in-app `scrcpy/` viewer ("ADB Remote Connection") and shares no classes or ports with it. The rest of the Remote PC plan (`docs/REMOTE_PC_PLAN.md`) is still unimplemented. The Ubuntu side is `pc/victor-pc-setup.sh` (`--scrcpy` is opt-in; tests in `tests/pc/`).
- **`floating/`** — built-in floating terminal, vendored from Victorious93/VictorFloat (termux/termux-float) @ `c01283f`. Opened by the drawer's Floating Window entry (`FloatWindowsClickConfig` → `FloatLauncherActivity` → `TermuxFloatService`). Window position, size and font size live in VictorSuite's own data via `TermuxFloatAppSharedPreferences.buildForThisApp` (a VictorSuite add in `termux-shared`); nothing is exported and it needs no new permission. Resources are prefixed `victor_float_`. Source checks: `app/src/test/.../floating/BuiltInFloatWiringTest.kt`. Not tried on a device.
- **`http/`** — `NanoHttpdServer`. **`otg/`** — `OTGManager`. Other dirs not listed here exist too (`shell/`, `zip/`, `developer/`, `keybord/`, `bosybox/`, etc.); inspect before assuming.
- **`ftp/`** — embedded FTP server: `new_ftp/` (Apache FtpServer via `FtpService`). The old SwiFTP-based `FsService` was removed (it was never started and had an always-true guest-login check).
- **`http_service/`** — embedded HTTP/ttyd service.
- **`scrcpy/`** — scrcpy screen-mirroring integration.
- **`utermux_windows/qemu/`** — QEMU/UTermux Windows (x86 VM) integration.
- **`settings/`** — VictorSuite-specific settings activities (X11, timers, online server, install/uninstall).
- **`adb/`** — wireless ADB shell integration.
- **`libsu/`** — root shell integration via `libsu` (topjohnwu).

### Embedded Termux:API

`:termux-api-lib` replaces the separate `com.termux.api` app. Facts that are easy to get wrong:

- Off by default. Every component in its manifest is `android:enabled="false"`. `TermuxApiEmbed.setEnabled()` (`com.termux.api`) stores the setting, enables or disables all `com.termux.api.*` components through `PackageManager`, and starts `SocketListener`. `TermuxApplication.onCreate()` calls `TermuxApiEmbed.init()`.
- The switch is in `VictorSuiteSettingsActivity` ("Termux:API (built in)"). The stock Settings "Termux:API" row still targets the companion app and stays hidden without it; `TermuxUtils.isTermuxAPIAppInstalled()` still means the companion app, not the embed.
- `TermuxApiReceiver` and `SocketListener` refuse requests while the setting is off.
- Upstream's launcher/main/settings activities and `TermuxAPIApplication` were removed. Local changes are marked `// VictorSuite add {@` / `modify {@`; to update from upstream, follow `termux-api-lib/UPSTREAM.md`.
- The manifest merges Termux:API's 33 permissions (SMS send, call, camera, mic, location, all-files, ...) into the APK whether or not the switch is on. Not Play-compatible.
- Helper: after `pkg install termux-api`, enabling the embed installs the APK's customized `libtermux-api-helper.so` executable into `$PREFIX/libexec`. Its receiver target is the embedded `com.termux` component, including the Android 14+ broadcast path. `buildTermuxApiHelper` is an explicit dependency of each app variant's JNI source merge, and APK checks require its output in every ABI. The standalone companion app is not the embedded helper's target.
- Build/JVM/packaging validation does not establish that embedded API commands work on a device. Device execution is still unverified; see `docs/STABILITY_REPAIRS.md`.

### Built-in Termux:GUI

`:termux-gui-lib` (with `:termux-gui-hbuffers`) replaces the separate `com.termux.gui` app.

- Off by default, same pattern as the Termux:API embed: every `com.termux.gui.*` component is `android:enabled="false"`, `TermuxGuiEmbed` (`com.termux.gui`) switches them, `TermuxApplication.onCreate()` calls `TermuxGuiEmbed.init()`, and the switch plus a "Termux:GUI settings" row are in `VictorSuiteSettingsActivity`.
- Scripts are not changed. The client libraries send `termux-am broadcast -n com.termux.gui/.GUIReceiver`; `GuiBroadcastRoute` (`termux-shared`, called from `AmSocketServer`) rewrites that target to `com.termux/com.termux.gui.GUIReceiver` while the built-in receiver is enabled. The plain `am` fallback is not rerouted.
- Builds two native libraries (`libgui.so`, `libhbuffers.so`) with CMake and generates protocol classes with protoc (`protobuf-gradle-plugin` in the root `build.gradle`). APK checks require both libraries in every ABI.
- Notification channels made by scripts are namespaced (`GuiNotificationChannels`). Do not rename resources back to upstream names: `app_name`, `ic_service_notification` and `TermuxAlertDialogStyle` clash with the app's.
- Device behaviour is unverified: nothing here has been run on a phone.

### Remote JSON manifests

`remote/` holds three JSON files served via `raw.githubusercontent.com`:

- `remote/plugins/main.json` — plugin catalogue consumed by the plugin framework.
- `remote/repository/main.json` — module/bootstrap repository listing.
- `remote/on_line_sh/main.json` — online script catalogue.

All three follow the same envelope: `{ "code": 200, "data": [...], "ip": "<raw base URL>", ... }`. Edits to these files are the normal path for publishing new plugins, modules, or scripts — no code change needed.

## Upstream Termux sync

Base: Termux 0.118.x via ZeroTermux. Last sync against `termux/termux-app` `master` at `29e2f15` (2026-12-11), 2026-12-15. Ported bug and security fixes only: `2375652` (declare MANAGE_EXTERNAL_STORAGE), `3b66f87` (RunCommandService result before allow-external-apps check), `b4a2c32`, `084d709`, `30ebb2d`, `401bbe5`, `47c473f`, `74ab512`, `4584488`, `5b507a8` (terminal output delayed after long use), `72b82e6` (line-wrap reset only), `73ad780`, `1021b58`, `8b72226`. Already present: `4de0caa` (hiddenapibypass 6.1, Android 16 QPR1 crash), `da3a0ac`, `a988383`, `7d87ed7`, `ef4775b`. Not taken: terminal bitmaps/Sixel/iTerm images and the OSC fast path (`3b27013`, `fd2ab4f`, `5dbc6ec`, `29e2f15`, `432440c`: features), the 2026.02.12 bootstrap update (`5f578d5`: changes every installed package; needs its own PR and device test), Gradle/AGP and CI bumps, `0a60d2d` (Android 5 only; minSdk is 23), `3f0dec3` (extractNativeLibs; kept as is). Next sync: `git log 29e2f15..master` upstream.

## Code conventions

VictorSuite changes to upstream Termux files are wrapped in comment markers so they are easy to identify and revert:

```java
// VictorSuite add {@
... new code ...
// @}

// VictorSuite modify {@
... changed code ...
// @}
```

The codebase is mixed Java and Kotlin. New `victor` features should be written in Kotlin; existing Java files can stay Java unless there is a reason to convert.

`app/build.gradle` bundles `scripts/ai-cli-setup.sh` as an app asset (see `assets.srcDirs`). Changes to `scripts/` are picked up automatically at the next build.

## Gotchas
- `allowBackup` is `false`: Android backup (Auto Backup / `adb backup`) would otherwise copy `$HOME` (SSH keys, `zt.token`). The in-app backup/restore under `victor/back/` is unaffected.
- `applicationId` is `com.termux`: VictorSuite cannot be installed alongside upstream Termux. **Decision (2026-12-15, owner left it to Claude): keep `com.termux`.** The bootstrap (`downloadBootstraps` in `app/build.gradle`) and every package in the Termux apt repos are compiled with the prefix `/data/data/com.termux/files/usr`. A different package id would need the whole bootstrap and every package rebuilt from termux-packages for the new prefix and a self-hosted apt repo, and it would break `RUN_COMMAND` callers and Termux plugin apps that use `com.termux`. Revisit only together with a plan for that package repo.
- Signing: debug builds use the committed `app/victorsuite-debug.keystore` (public `android` passwords, deliberately not a secret, so debug fingerprints are stable across machines/CI). Release builds sign only when `SIGNING_KEYSTORE_FILE` or `SIGNING_KEYSTORE_BASE64` plus `KEY_ALIAS`, `KEY_PASSWORD`, `STORE_PASSWORD` are set in the environment; otherwise release APKs are unsigned. Never commit real release keys or passwords.

## Victorious's standing rules (apply to every change)
- Work on a branch and open a PR. Never push to `main`.
- Never merge a PR, and never ask to merge one, until every test/check on the PR passes.
- Never commit secrets (API keys, tokens, keystore passwords, `.env` files, credentials).
- Don't claim something works unless it was actually tested; say what was and wasn't run.

## Standing documentation rule

Whenever you add a feature, add new code, or merge a PR that changes behavior in this repo, you MUST:

1. Update this repo's README to mirror the change, so a reader knows what the project does now.
2. Record the change for the Fleet Guide handbook (the offline fleet to-do manual maintained by the Fleet Guide bot), so the handbook stays current.

Shared fleet standard: [victorious-fleet CLAUDE.md](https://github.com/Victorious93/victorious-fleet/blob/main/CLAUDE.md) and [fleet-manifest ROADMAP.md](https://github.com/Victorious93/fleet-manifest/blob/main/ROADMAP.md).
