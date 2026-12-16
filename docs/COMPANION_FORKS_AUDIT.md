# Companion forks — first audit (2026-12-03)

> A second pass on 2026-12-16 is in [COMPANION_FORK_AUDIT.md](COMPANION_FORK_AUDIT.md) (all seven forks, exports with their permission guards, Actions status, and the X11 export fix).

Part of P1 in [FLEET_REMAINING_WORK.md](FLEET_REMAINING_WORK.md). **Read-only.** Nothing was built, signed, installed or changed.

## Method and limits

- Source: shallow (`--depth 1`) anonymous clones of each default branch under `Victorious93/`. Files were read with `grep`/`ls`; no build was run.
- **Not examined:** fork parentage, upstream divergence, release lists/tags, full history, branch protection, and any signing certificate fingerprint. The GitHub API refused these repos for the audit session, and a depth-1 clone has no history.
- The "no VictorSuite changes" conclusion rests on a keyword search for "victor" plus unchanged package IDs. It is not a diff against upstream.

## Summary table

| Repo | Package ID | `sharedUserId` | targetSdk | Latest commit | Exported components | License file |
|---|---|---|---|---|---|---|
| VictorAPI | `com.termux.api` | `${TERMUX_PACKAGE_NAME}` | 28 | 2026-11-30 | 5 | none (README: GPLv3) |
| VictorBoot | `com.termux.boot` | `com.termux` | 28 | 2026-01-20 | 0 | none (README: GPLv3) |
| VictorFloat | `com.termux.window` | `${TERMUX_PACKAGE_NAME}` | 28 | 2025-10-29 | 0 | `LICENSE.md` (GPLv3 only) |
| VictorStyling | `com.termux.styling` | `com.termux` | 28 | 2025-06-26 | 0 | `LICENSE.md` (GPLv3 only) |
| VictorWidget | `com.termux.widget` | `${TERMUX_PACKAGE_NAME}` | 28 | 2026-01-11 | 5 | `LICENSE.md` (GPLv3 only) |
| VictorGUI | `com.termux.gui` | `com.termux` | 31 / 34 | 2025-06-26 | 2 | `LICENSE` (GPLv3) |
| VictorX11 | `com.termux.x11` | `com.termux` in `sharedUid` flavor only | 34 default, 28 in `sharedUid` | 2026-12-01 | 5 (2 activities, 1 accessibility service, 2 unguarded receivers) | `LICENSE` (GPLv3) |

"Exported components" counts `android:exported="true"` in the main app manifest only. It does not say whether each one is permission-guarded. VictorAPI's two `android:permission` guards seen in the grep (`sharedfiles.READ_WRITE` and the notification-listener binding) were not mapped to specific components.

## Findings

1. **No VictorSuite identity yet.** Every fork keeps its upstream `com.termux.*` ID. Each one conflicts with the stock Termux app of the same name, so it cannot be installed beside it. The only "victor" match in any repo is `Victor-Mono` in `victorstyling/setup-nerd-fonts.sh`, a font name.
2. **Signing is not production-ready.**
   - VictorBoot, VictorAPI, VictorFloat and VictorGUI define a `debug` signing config. VictorBoot's uses `testkey_untrusted.jks` with the store/key password committed in `build.gradle`; the file name and upstream convention suggest a deliberately public key. I did not open the `.jks` files or check the other repos' keys.
   - No workflow references signing secrets. Only `GITHUB_TOKEN` appears.
   - Consequence: **do not pin or trust any certificate from these repos' default builds.** A key whose password is public proves nothing about who built an APK. This matches the pin-after-first-install design in #125, but a published, independently verifiable release key is still needed.
3. **Third-party build dependency.** VictorAPI, VictorFloat and VictorWidget depend on `com.termux.termux-app:termux-shared:8aca6dbbf4` from JitPack. That artifact is built and hosted outside this account.
4. **Staleness.** VictorFloat (2025-10-29), VictorStyling and VictorGUI (2025-06-26) have had no commit in 5 to 17 months. VictorX11 is actively updated (dependency bumps).
5. **Different SDK/UID model.** VictorGUI targets 31/34 and VictorX11's default flavor targets 34. The tracker's requirement to verify shared-user plugins against an unrelated signing certificate applies directly, since `sharedUserId="com.termux"` only installs next to an app signed by the same key. (VictorX11's `shell-loader` manifest declaring `android.uid.system` is benign: it carries the comment "This app should not be installable" and only feeds the companion package build.)
6. **Overlap with VictorSuite built-ins.**
   - VictorAPI: `termux-api-lib` vendors commit `7f2b91e`, which equals VictorAPI's current HEAD.
   - VictorBoot, VictorStyling, VictorWidget: now built into VictorSuite (#129, #130, #133).
   - The standalone repos for those four mostly serve users with a leftover APK.
   - Release and device work should focus first on **VictorX11, VictorGUI and VictorFloat**.

## VictorX11 deeper pass (2026-12-04, read-only)

- **Flavors:** `standalone` (targetSdk 34, no shared UID) and `sharedUid` (targetSdk 28, `sharedUserId="com.termux"`, every component forced into process `com.termux`; a build step fails otherwise). Only `sharedUid` can share VictorSuite's UID, and only if signed with VictorSuite's own key.
- **Signing:** `lorie-app/build.gradle` sets `buildTypes.configureEach { signingConfig signingConfigs.debug }`. Debug **and release** use `testkey_untrusted.jks` with its password committed. CI runs `assembleDebug assembleRelease` with no secrets. An APK from this repo proves nothing about who built it.
- **Build inputs:** the native build uses git submodules from third-party hosts (for example `alisw/libtirpc`, freedesktop.org `pixman`). I did not check whether the submodule commits are pinned.
- **Exported entry points with no caller check:** a grep for `getCallingUid`, `checkCallingPermission`, `getSentFromUid` found nothing in the `lorie` module. Reading the code:
  - `LoriePreferences$Receiver` (`CHANGE_PREFERENCE`): any app can list every preference (`list` extra) and set preferences. It accepts `enableAccessibilityServiceAutomatically`. **Traced (2026-12-06):** if X11 holds `WRITE_SECURE_SETTINGS` (only after the user runs the adb grant X11 itself suggests), setting it to `true` makes `MainActivity` call `KeyInterceptor.launch`, which writes X11's own service into `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` and sets `ACCESSIBILITY_ENABLED=1`; `false` disables it. So with that grant, a third-party app can toggle a system accessibility setting with no prompt. The service is X11's own and only filters keys while an X11 window has focus or keys are held; no path to code execution or key reading by the sender was found. Rated low to moderate; unaffected without the adb grant.
  - `LorieApp$Receiver`: `ACTION_START` hands in a Binder and is accepted first-come (an active connection blocks a second one, but nothing identifies the caller); `ACTION_STOP` finishes the activity.
  - I did not compare against upstream `termux/termux-x11`, so this may be inherited upstream behaviour. It still matters because VictorSuite would ship or recommend this build.
- **VictorSuite side:** `CompanionCatalog.kt` already lists `Victorious93/VictorX11` (package `com.termux.x11`, upstream `termux/termux-x11`). VictorSuite's `:stub` module is the X11 hidden-API stub built from source.

## VictorGUI deeper pass (2026-12-06, read-only)

- **Exposure is small.** Exported: the launcher activity and the app-widget receiver only. `GUIReceiver`, `GUIService`, `PendingIntentReceiver` and all other activities are `exported="false"`. They are reachable from `com.termux`'s shell because of the shared UID, which is the intended design.
- **IPC authenticates the peer.** The plugin protocol uses abstract-namespace `AF_UNIX` sockets (`Protocol.md`), and `ConnectionHandler.kt:77` rejects a connection unless `peerCredentials.uid` equals the app's own UID. Because of `sharedUserId="com.termux"`, "own UID" means any process in the Termux UID, not only this app.
- **Permissions:** `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE` (+ `SPECIAL_USE`), `WAKE_LOCK`, `POST_NOTIFICATIONS`. No dangerous runtime permissions beyond overlay.
- **Signing:** `debug` signing uses `dev_keystore.jks` with a store/key password committed in `app/build.gradle`, and it is the same password as VictorX11's test key (value deliberately not repeated here). The `release` build type has no signing config, so a release build is unsigned unless CI signs it; I did not read the workflow in detail. Same conclusion as the others: nothing from this repo's default builds can be trusted by certificate.
- **Install compatibility (unverified):** `targetSdk 34` with `sharedUserId="com.termux"` must be signed with the same key as the `com.termux` app to install at all, so it only works if VictorSuite and VictorGUI share a VictorSuite-owned key. Whether Android accepts this combination with VictorSuite's targetSdk 28 on current Android versions was not tested.
- **Dependencies:** Gson 2.9.1, AndroidX security-crypto `1.1.0-alpha03` (an alpha), protobuf-javalite 3.19.4, Material 1.6.1. These are older versions; no vulnerability check was run.

## VictorFloat deeper pass (2026-12-12, read-only)

Read from the depth-1 clone (HEAD `75352bd`): manifest, `app/build.gradle`, and the service/activity entry points. Nothing was built or run.

- **Exported surface is small.** Only `TermuxFloatActivity` (launcher, `Theme.NoDisplay`) is exported. `TermuxFloatPermissionActivity` has no intent filter and `TermuxFloatService` is `exported="false"`. The service reads intent actions only for its own start and exit intents; the activity ignores incoming extras. No caller-identity gap found, unlike VictorX11. [Likely: I read the entry points, not every line of the 1,315-line source.]
- **Shares Termux's UID.** `sharedUserId="com.termux"` with `TERMUX_PACKAGE_NAME` hard-coded to `com.termux`, so it installs only with a matching signature. It runs a Termux terminal session in-process, so it has the same file and `$PREFIX` access as Termux itself. That is by design, but it makes the signing key (below) the real trust boundary.
- **Signing.** The `debug` config uses the committed `testkey_untrusted.jks`, whose name and committed store/key passwords suggest a deliberately public key (the keystore was not opened and the password is not repeated here). The `release` build type has no `signingConfig`, so release APKs come out unsigned. Same pattern as VictorGUI.
- **`allowBackup="true"`.** VictorSuite sets it to `false`. For Float the backed-up data is the Float app's own data dir, not Termux's `$HOME`, so the exposure looks smaller than it would for Termux itself. I did not enumerate what Float stores. [Guessing: little of value.]
- **Permissions.** `SYSTEM_ALERT_WINDOW` (overlay), `INTERNET`, `VIBRATE`. The source notes that `Settings.canDrawOverlays()` always returns false, "perhaps due to sharedUserId", and works around it.
- **Dependencies.** `com.termux.termux-app:termux-shared:8aca6dbbf4` from JitPack (same third-party dependency as API and Widget); `minSdk 24`, `targetSdk 28`, `minifyEnabled true` on release.
- **Not established:** whether the app installs and the overlay works next to VictorSuite on a real device; whether VictorSuite can open the Float window at all (no bridge was found in this pass).

Assessment: lower risk than VictorX11. The main open items are the signing decision and device behaviour, not a code-level exposure.

## Suggested next steps (not started)

1. Get fork parentage and the full diff against each upstream (needs full clones or API access) to confirm there are no local changes.
2. Decide a VictorSuite-owned signing key and CI signing path before changing any package ID.
3. Audit VictorX11 first: the `shell-loader` `android.uid.system` manifest, both flavors, and which one VictorSuite expects.
4. Decide per repo whether to retire (Boot, Styling, Widget, API), refresh (Float, GUI), or keep tracking upstream (X11).
