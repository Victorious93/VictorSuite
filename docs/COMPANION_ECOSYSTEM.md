# VictorSuite companion ecosystem

VictorSuite can work with seven optional companion apps, which are Victorious forks of the Termux plugin apps.
**None of them is required.** VictorSuite works fully without them, and each companion is its own app.

| Companion | Fork repo | Upstream | Package id we look for | Shares VictorSuite's user id |
|---|---|---|---|---|
| VictorX11 | `Victorious93/VictorX11` | termux/termux-x11 | `com.termux.x11` | No |
| VictorGUI (also built in, see below) | `Victorious93/VictorGUI` | termux/termux-gui | `com.termux.gui` | Yes |
| VictorFloat | `Victorious93/VictorFloat` | termux/termux-float | `com.termux.window` | Yes |
| VictorWidget (also built in, see below) | `Victorious93/VictorWidget` | termux/termux-widget | `com.termux.widget` | Yes |
| VictorBoot (also built in, see below) | `Victorious93/VictorBoot` | termux/termux-boot | `com.termux.boot` | Yes |
| VictorStyling (also built in, see below) | `Victorious93/VictorStyling` | termux/termux-styling | `com.termux.styling` | Yes |
| VictorAPI (also built in, see below) | `Victorious93/VictorAPI` | termux/termux-api | `com.termux.api` | Yes |

VictorTasker isn't on this list. It's built into DroidCommand AI (`core-tasker`) instead of being a Termux:Tasker fork.
It still runs scripts from the Termux:Tasker folder `~/.termux/tasker/` through VictorSuite's `RUN_COMMAND`.

## What's in this repo

- `app/src/main/java/com/termux/victor/companions/CompanionCatalog.kt` lists the seven companions.
- `CompanionDetector` tells, for each companion, whether it's **not installed**, **ready** (same signing key, so the shared-user plugin link works), **signed with a different key**, or **installed standalone** (X11 doesn't need the shared user).
- `AndroidPackageLookup` is the PackageManager-backed lookup.
- `app/src/test/java/com/termux/victor/companions/CompanionDetectorTest.kt` holds JVM unit tests run by CI.

This PR doesn't add a screen. The status logic is meant to be shown later from the main menu or Settings.
That wiring is left out on purpose so it doesn't collide with the in-flight terminals and shell-broker work (draft PR #114 touches `MainMenuConfig`).

## Signing

The Termux plugin model needs a companion that shares `sharedUserId="com.termux"` to be signed with **the same key as VictorSuite**.
A companion signed with another key shows up as *signed with a different key*, and Android refuses to install it next to VictorSuite.
Keys stay out of the repos, as GitHub Actions secrets.

## Status

- None of the seven fork repos existed under `Victorious93` when this was written (Nov 24, 2026). The owner creates and renames the forks.
- The package ids above are the upstream ids. If a fork renames its id, add the new id **first** in that companion's `packageIds`.
- Not yet tested on a device.

## VictorBoot is built into VictorSuite

The `~/.termux/boot` runner from VictorBoot (GPLv3, derived from Termux:Boot) is ported into VictorSuite as `com.termux.victor.boot`.

- `BootReceiver` listens for `BOOT_COMPLETED` and schedules one job per regular file in `~/.termux/boot`, in name order. `BootJobService` hands each to the in-app `TermuxService` as a background command.
- **Settings toggle:** VictorSuite settings, "Run boot scripts (~/.termux/boot)". **On by default.**
- **No double runs:** if the standalone VictorBoot app (`com.termux.boot`) is installed, the built-in runner steps aside and leaves the job to it.
- The standalone companion stays optional and stays in the catalog.
- Licence: GPLv3, see `LICENSE.md` and `THIRD_PARTY_NOTICES.md`.

## VictorStyling is built into VictorSuite

The colour and font picker from VictorStyling (GPLv3, derived from Termux:Styling) is ported into VictorSuite as `com.termux.victor.styling`.

- Long-press the terminal and choose **Style** to open the in-app picker. Victorious Neon (`#0B0F1A` background, `#00E5FF` cyan, `#FF2BD6` magenta) is the default selection in the colour list. Choosing it writes `~/.termux/colors.properties`. Choosing a font writes `~/.termux/font.ttf`. VictorSuite then reloads the style the same way Termux:Styling does.
- **In-app always wins:** if the standalone Termux:Styling or VictorStyling app (`com.termux.styling`) is installed, the in-app picker is still used. There is no second launch path and no web-page fallback.
- The standalone companion stays optional and stays in the catalog so a leftover APK can still be detected; it is not required.
- Six fonts are vendored under `app/src/main/assets/styling/fonts/` (Cascadia Code, Fira Code, Hack, JetBrains Mono, Source Code Pro, Ubuntu Mono), each with a licence sidecar. The picker also has a Default (built-in font) option. Meslo and Victor Mono are left out because their licences were unclear or not clearly redistributable; other upstream fonts are left out to keep the APK smaller. See `THIRD_PARTY_NOTICES.md`.
- Licence: GPLv3 for the picker, plus the font licences in `THIRD_PARTY_NOTICES.md`.

## VictorAPI is built into VictorSuite

The Termux:API implementation is vendored as `:termux-api-lib` (`com.termux.api.*`) and runs inside the VictorSuite APK. A separate Termux:API or VictorAPI APK is not required.

- **Settings toggle:** VictorSuite settings, **Termux:API (built in)**. **Off by default.** Turning it on enables the embedded components and starts the socket listener. Android still asks for each permission the first time a command needs it.
- **Scripts:** install the `termux-api` package (`pkg install termux-api`) so the `termux-*` commands are on the PATH. VictorSuite installs its own helper into `$PREFIX/libexec` and retargets broadcasts to `com.termux/com.termux.api.TermuxApiReceiver` (Android 14+ compatible). Reopen VictorSuite after updating the package.
- **In-app helper wins:** if a leftover `com.termux.api` APK is installed, the shell helper still talks to the embed inside VictorSuite.
- The embed is currently pinned to Victorious93/VictorAPI `7f2b91e8` (from the historical `v0.53.0` / `6c8eaa22` pin). See `termux-api-lib/UPSTREAM.md`.
- The standalone companion stays in the catalog so a leftover APK can still be detected; it is not required.
- Licence: GPLv3 (upstream states GPLv3 in its README and does not ship a LICENSE file). See `THIRD_PARTY_NOTICES.md`.

## VictorWidget is built into VictorSuite

The home-screen shortcut widget from VictorWidget (GPLv3, derived from Termux:Widget) is ported into VictorSuite as `com.termux.victor.widget`.

- Add the **VictorSuite shortcuts** widget from your launcher, or use the system shortcut picker / pin a shortcut. Scripts live in `~/.shortcuts`. Scripts in `~/.shortcuts/tasks` run in the background via VictorSuite's own `TermuxService`. Optional icons go in `~/.shortcuts/icons/<name>.png`.
- Execution is refused unless the canonical path is under `~/.shortcuts` or `~/.termux`, the file is a regular readable and executable file, and (for pinned or static shortcuts) the intent carries a token issued by VictorSuite.
- Widgets refresh on boot, when VictorSuite is updated or unsuspended, and when you tap the refresh button on the widget.
- On Android 11 or later, the same scripts can also appear in Device Controls (the power-menu controls sheet). This is compiled against API 30 and has no effect on older devices. VictorSuite's `minSdk` is 23 and `targetSdk` is 28; the service is still declared so Android 11+ devices can bind it.
- **Coexistence:** if the standalone Termux:Widget or VictorWidget app (`com.termux.widget`) is installed, both widgets can be on the home screen. They are separate `AppWidgetProvider`s in different packages and do not share shortcut tokens. You do not need the standalone APK.
- The standalone companion stays in the catalog so a leftover APK can still be detected; it is not required.
- Licence: GPLv3, see `LICENSE.md` and `THIRD_PARTY_NOTICES.md`.

## Built-in Termux:GUI

The Termux:GUI plugin is vendored as `:termux-gui-lib` and `:termux-gui-hbuffers` (`com.termux.gui.*`) and runs
inside the VictorSuite APK, off by default. Turn it on in VictorSuite Settings ("Termux:GUI (built in)") and install
a client library in the terminal (for example `pip install termuxgui`). Existing termux-gui scripts work without
changes: their `termux-am broadcast -n com.termux.gui/.GUIReceiver` is sent to the built-in receiver while it is on.
A separate Termux:GUI or VictorGUI APK is not required. See `termux-gui-lib/UPSTREAM.md`. Not tested on a device yet.
