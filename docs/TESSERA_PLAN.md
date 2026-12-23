# Tessera features plan — VictorSuite

Victorious Framework · written 2026-12-22 from a review of
[daryan044/tessera-linux](https://github.com/daryan044/tessera-linux) release 0.9.0
(GPL-3.0-or-later, by Daryan Kamaran Karim). VictorSuite is GPLv3, so Tessera code can be
adapted here if its copyright lines are kept and the project is credited in
`THIRD_PARTY_NOTICES.md`. Roadmap rows: `ROADMAP.md` T1–T6. Build in order; nothing here has
been run on a phone.

## T1 · Background process limit (small) — in progress

Done in the PR that adds this file: `victor/process/PhantomLimit.kt` and Settings →
Background process limit. Root only after the user confirms. Phone checks still open:

- Android 12/13 rooted: Check with root shows "on", Lift with root, check again shows "lifted",
  Restore puts it back.
- Android 14+ without root: the card reads the global setting correctly before and after the
  copied adb command is run from a computer.

## T2 · A window and Recents card per Linux app (medium, several PRs)

What Tessera does: each GUI app gets its own X server (`:N` socket), and each main X window gets
its own Android task and Recents card. It relies on its Termux:X11 fork (`daryan044/termux-x11`,
branch `linuxlauncher`): 8 commits, about 330 changed lines on top of upstream, including
"Several windows per server", "Hand the display connection to a view on another display" and
"Allow embedding hosts that extract native libs". That fork is 89 commits behind upstream
Termux:X11 as of 2026-12-22.

Blocker found while planning: VictorSuite ships `app/libs/termux-x11.aar`, a modified build with
**no corresponding source** (`THIRD_PARTY_NOTICES.md` item 4, `docs/LICENSE_AUDIT.md`). Window
work has to change that library, so the first slice replaces it with one built from source.

| Slice | Work | Verify |
|---|---|---|
| T2a | Replace the prebuilt with Termux:X11 built from source, shipped as the VictorX11 `sharedUid` companion app (decision below). Debug: VictorX11 signs with VictorSuite's public debug keystore; VictorSuite opens the companion's activity instead of the embedded view, and drops the prebuilt aar, loader and `libXlorie.so`. | APK builds; X11 desktop still opens on a phone. **Owner phone test before the VictorSuite side merges.** |
| T2b | Port Tessera's 8 fork commits onto VictorX11 with credit. | Unit and build checks; second window of one app opens on a phone. |
| T2c | Per-app sessions: start one X server per Linux app inside proot-distro, open it in its own task with the app's name and icon in Recents. | Two apps side by side in Recents; closing a card stops only that app. |
| T2d | Home-screen shortcuts for Linux apps (reuse the built-in Widget/shortcut code). | Pinned shortcut starts the app. |

### T2a findings (2026-12-22)

Checked against Victorious93/VictorX11 `main` (same as upstream as of 2026-12-12):

- Upstream now ships the X server as an Android library module, `lorie/`, that a host app can depend on.
  Its manifest sets `android:name=".LorieApp"` on `<application>`, and `LorieApp` handles the server's
  start and connection intents. VictorSuite's application is `TermuxApplication`, so embedding means making
  `TermuxApplication` extend `LorieApp` (an upstream Termux file) or reproducing its intent handling.
- Upstream's `MainActivity` is an activity, not the embeddable view VictorSuite uses today
  (`VictorSuiteBackLayout`, about 20 call sites in `TermuxActivity`, `TermuxActivityRootView`,
  `X11StatusConfig`). Those paths would move to opening the activity, which upstream already gives a
  Recents card per window (`MainActivity$MainActivityTagged`, `documentLaunchMode="intoExisting"`).
- `lorie` needs minSdk 24 (VictorSuite is 23) and pulls kotlin-stdlib 2.4.x (VictorSuite builds with
  Kotlin 2.2.0), so the app would need `tools:overrideLibrary` with an Android 6 guard and a stdlib pin.
- The command-line loader (`assets/x11/aisle_x11_loader.apk`, also prebuilt) loads
  `com.termux.x11.CmdEntryPoint` from package `com.termux.x11` and checks a signing-certificate hash
  baked in at build time. A source build must set the target package and the matching certificate.
- The native server builds from about 16 freedesktop submodules with CMake; CI would need recursive
  submodule checkout and longer build time.

Two ways forward:

1. **Companion app (recommended):** ship VictorX11's existing `sharedUid` build (`com.termux.x11`,
   `sharedUserId="com.termux"`) as a separate APK through the Companion Apps manager, and have VictorSuite
   open its activity instead of the embedded view. Stays close to upstream (VictorX11 rule 1), uses
   upstream's loader as is, and gets per-window Recents cards from upstream. Costs: a second APK, and the
   companion must be signed with VictorSuite's key (debug keystore for debug builds; the release key as a
   VictorX11 CI secret, which only the owner can add). Overlaps roadmap item C1.
2. **Embedded:** vendor `lorie` into VictorSuite as a module. One APK, but changes `TermuxApplication`,
   rebuilds the loader with VictorSuite's certificate, and adds the native build to every VictorSuite CI run.

### T2a decision (2026-12-22)

**Companion app (option 1).** The owner left the choice to Claude ("You choose. You decide").
Order of work:

1. VictorX11: sign debug builds with VictorSuite's committed debug keystore, so the `sharedUid` debug APK
   installs beside a VictorSuite debug build and upstream's loader checks the right certificate.
2. VictorSuite: open the companion's `MainActivity` instead of the embedded view, point the Companion
   Apps manager at the VictorX11 build, and remove `app/libs/termux-x11.aar`, the prebuilt loader APKs and
   `libXlorie.so`. Held for the owner's phone test before merge.
   Built in VictorSuite PR #181: `termux-x11` now runs `com.termux.victor.x11.X11Loader` from VictorSuite's
   own APK (it trusts the X11 app only if signed with VictorSuite's certificate or the upstream Termux:X11
   test key), the internal-channel mode and the embedded view are gone, "Hide terminal" brings the X11
   app's window forward, and X11 Settings opens the X11 app's own preferences.
3. Then T2b–T2d on top of upstream's per-window tasks.

**Pending owner item:** release builds need VictorSuite's release signing key added to VictorX11's CI
secrets (the same key VictorSuite's release workflow uses). Only the owner can add it. Debug work does not
wait on it.

## T3 · Flathub apps without root (large, after T2)

Tessera runs Flatpak inside its Debian container without bubblewrap or user namespaces and adds a
store UI. VictorSuite's distros come from `proot-distro` (`docs/DISTRO_INSTALLERS.md`), so the
first slice is a Debian-based proof that `flatpak install` runs under VictorSuite's PRoot, then
the store screen, then windows through T2.

## T4–T6 (queued)

T4 phone colors on GTK/Qt (could take colors from the fleet theme client), T5 per-app
permissions in chroot mode (needs root), T6 Turnip + Zink GPU build (Adreno only; Mesa is MIT,
Tessera's scripts are GPL-3.0-or-later). Details in `ROADMAP.md`.

---
_Victorious Framework · VictorSuite_
