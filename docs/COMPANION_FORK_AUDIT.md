# Companion fork audit (2026-12-15/16)

Second-pass, read-only audit of the seven Termux companion forks (the first pass, 2026-12-03, is [COMPANION_FORKS_AUDIT.md](COMPANION_FORKS_AUDIT.md)) for `docs/FLEET_REMAINING_WORK.md` P1, item "Audit
each fork". Checked at each fork's default branch on 2026-12-16. Nothing here was run on a device.

## Summary

Every fork is an unchanged upstream mirror plus a `CLAUDE.md` (Dec 12). The six Termux plug-ins declare
`sharedUserId="com.termux"` and sign debug builds with the key committed upstream (Termux's
`testkey_untrusted.jks`, or `dev_keystore.jks` for GUI). Android installs a shared-user app only when its
signer matches VictorSuite's, so **none of these standalone APKs installs beside VictorSuite as built**.
That is why the useful ones are built into VictorSuite instead. GitHub Actions has never run on six of
the seven forks (GitHub leaves workflows off on a new fork until the owner turns them on).

| Fork | Upstream | App id | Shared user | min / target SDK | Exported, no permission | Actions runs | In VictorSuite |
|---|---|---|---|---|---|---|---|
| VictorAPI | termux/termux-api | `com.termux.api` | `com.termux` | 24 / 28 | 3 activities (launcher, main, settings) | 8 (green) | Built in: `termux-api-lib` @ `7f2b91e8` |
| VictorBoot | termux/termux-boot | `com.termux.boot` | `com.termux` | 21 / 28 | none | 0 | Built in: `victor/boot` (#129) |
| VictorStyling | termux/termux-styling | `com.termux.styling` | `com.termux` | 21 / 28 | none | 0 | Built in: `victor/styling` (#130) |
| VictorWidget | termux/termux-widget | `com.termux.widget` | `com.termux` | 24 / 28 | 4 activities (launcher, main, create/launch shortcut) | 0 | Built in: `victor/widget` |
| VictorFloat | termux/termux-float | `com.termux.window` | `com.termux` | 24 / 28 | none | 0 | Built in: `victor/floating` (#162) |
| VictorGUI | termux/termux-gui | `com.termux.gui` | `com.termux` | 24 / **34** | `GUIConfigActivity`, `GUIWidget` receiver | 0 | Built in: `termux-gui-lib` @ `50f128a` (Dec 17) |
| VictorX11 | termux/termux-x11 | `com.termux.x11` | none | 24 / 34 | `MainActivity`, `LoriePreferences`, two receivers | 0 | Bundled as prebuilt `app/libs/termux-x11.aar` |

Licences: all GPLv3 (upstream). Components guarded by a system permission (accessibility,
notification listener, device controls, the API share provider) are left out of the "no permission"
column.

## Findings

1. **X11 preference receiver (fixed in this PR).** The bundled `termux-x11.aar` exports
   `com.termux.x11.LoriePreferences$Receiver` (action `com.termux.x11.CHANGE_PREFERENCE`) and
   `com.termux.x11.DemoActivity` with no permission. Through VictorSuite's merged manifest, any installed
   app could change Termux:X11 settings and read every setting back through the receiver's `list` reply.
   VictorSuite only opens `LoriePreferences` itself, by explicit intent, so both are now overridden to
   `exported="false"` (`X11ExportOverrideTest`). Same-UID callers (VictorSuite's own shell) are unaffected.
2. **VictorGUI targets SDK 34** while VictorSuite stays on 28 on purpose. Dec 17: the owner chose to build it
   in. `termux-gui-lib` builds with VictorSuite's SDK levels, off by default; existing scripts reach it through
   termux-am (`GuiBroadcastRoute`), so the standalone app and its release key are no longer needed.
3. **VictorX11 source vs the bundled aar.** `termux-x11.aar` is a modified build (embeddable `MainActivity`
   view) with no version, no licence text and no corresponding source found, so it cannot simply be rebuilt
   from VictorX11. Details and options: [LICENSE_AUDIT.md](LICENSE_AUDIT.md#termux-x11aar).
4. **Standalone releases.** A signed standalone companion needs (a) Actions turned on in that fork and
   (b) VictorSuite's release key as that fork's secrets, because of the shared user. Both are owner
   steps. Until then, built-in is the supported path.

## How this was checked

`AndroidManifest.xml` and `build.gradle` of each fork read directly (exports parsed per component, with
the `android:permission` guard); Actions run counts from the GitHub API; `termux-x11.aar` unpacked and
its manifest read.
