# Companion forks — first audit (2026-12-03)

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
| VictorX11 | `com.termux.x11` | `com.termux` in `sharedUid` flavor; `android.uid.system` in `shell-loader` manifest | 34 default, 28 in `sharedUid` | 2026-12-01 | 0 in `lorie-app` main manifest | `LICENSE` (GPLv3) |

"Exported components" counts `android:exported="true"` in the main app manifest only. It does not say whether each one is permission-guarded. VictorAPI's two `android:permission` guards seen in the grep (`sharedfiles.READ_WRITE` and the notification-listener binding) were not mapped to specific components.

## Findings

1. **No VictorSuite identity yet.** Every fork keeps its upstream `com.termux.*` ID. Each one conflicts with the stock Termux app of the same name, so it cannot be installed beside it. The only "victor" match in any repo is `Victor-Mono` in `victorstyling/setup-nerd-fonts.sh`, a font name.
2. **Signing is not production-ready.**
   - VictorBoot, VictorAPI, VictorFloat and VictorGUI define a `debug` signing config. VictorBoot's uses `testkey_untrusted.jks` with the store/key password committed in `build.gradle`; the file name and upstream convention suggest a deliberately public key. I did not open the `.jks` files or check the other repos' keys.
   - No workflow references signing secrets. Only `GITHUB_TOKEN` appears.
   - Consequence: **do not pin or trust any certificate from these repos' default builds.** A key whose password is public proves nothing about who built an APK. This matches the pin-after-first-install design in #125, but a published, independently verifiable release key is still needed.
3. **Third-party build dependency.** VictorAPI, VictorFloat and VictorWidget depend on `com.termux.termux-app:termux-shared:8aca6dbbf4` from JitPack. That artifact is built and hosted outside this account.
4. **Staleness.** VictorFloat (2025-10-29), VictorStyling and VictorGUI (2025-06-26) have had no commit in 5 to 17 months. VictorX11 is actively updated (dependency bumps).
5. **Different SDK/UID model.** VictorGUI targets 31/34 and VictorX11's default flavor targets 34. The tracker's requirement to verify shared-user plugins against an unrelated signing certificate applies directly, since `sharedUserId="com.termux"` only installs next to an app signed by the same key. VictorX11's `shell-loader` manifest also declares `android.uid.system`; its role was not investigated.
6. **Overlap with VictorSuite built-ins.**
   - VictorAPI: `termux-api-lib` vendors commit `7f2b91e`, which equals VictorAPI's current HEAD.
   - VictorBoot, VictorStyling, VictorWidget: now built into VictorSuite (#129, #130, #133).
   - The standalone repos for those four mostly serve users with a leftover APK.
   - Release and device work should focus first on **VictorX11, VictorGUI and VictorFloat**.

## Suggested next steps (not started)

1. Get fork parentage and the full diff against each upstream (needs full clones or API access) to confirm there are no local changes.
2. Decide a VictorSuite-owned signing key and CI signing path before changing any package ID.
3. Audit VictorX11 first: the `shell-loader` `android.uid.system` manifest, both flavors, and which one VictorSuite expects.
4. Decide per repo whether to retire (Boot, Styling, Widget, API), refresh (Float, GUI), or keep tracking upstream (X11).
