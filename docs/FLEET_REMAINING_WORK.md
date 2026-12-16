# VictorSuite — remaining companion and fleet work

**Status snapshot:** 2026-12-02. **Master cross-repo tracker:** [DroidCommand-AI FLEET_REMAINING_WORK.md](https://github.com/Victorious93/droidcommand-AI/blob/main/docs/FLEET_REMAINING_WORK.md).

## Completed / merged (do not rebuild)

- [x] Companion Apps manager with real GitHub release queries, checksum/package/ABI checks, manually confirmed installation and uninstall — [PR #119](https://github.com/Victorious93/VictorSuite/pull/119).
- [x] Check All releases, optional prerelease channel, system-confirmed uninstall — [#120](https://github.com/Victorious93/VictorSuite/pull/120), [#121](https://github.com/Victorious93/VictorSuite/pull/121), [#122](https://github.com/Victorious93/VictorSuite/pull/122).
- [x] Caller UID and scoped signing-identity permission reporting from the AIDL shell broker — [#123](https://github.com/Victorious93/VictorSuite/pull/123).
- [x] Signing-certificate first-install review/pinning for standalone companions and explicit pin reset — [#125](https://github.com/Victorious93/VictorSuite/pull/125).
- [x] Existing phone-side shell broker requires a trusted caller and per-request owner approval; DroidCommand's routing merged in [DroidCommand-AI #380](https://github.com/Victorious93/droidcommand-AI/pull/380).
- [x] VictorBoot `~/.termux/boot` runner built into VictorSuite (`com.termux.victor.boot`), Settings toggle on by default, standalone `com.termux.boot` takes precedence to avoid double runs — [PR #129](https://github.com/Victorious93/VictorSuite/pull/129), merged as `293a9d9`. Device boot runs are not claimed as verified here.
- [x] VictorStyling colour and font picker built into VictorSuite (`com.termux.victor.styling`); long-press Style uses the in-app picker even if `com.termux.styling` is installed — [PR #130](https://github.com/Victorious93/VictorSuite/pull/130), merged as `41f4925`. Six fonts are bundled (Cascadia Code, Fira Code, Hack, JetBrains Mono, Source Code Pro, Ubuntu Mono) plus the Default built-in font option; all colour schemes are kept. A Style session on a device and actual font rendering are not claimed as verified here.
- [x] Termux:API embed (`termux-api-lib` / `TermuxApiEmbed`) updated from `v0.53.0` / `6c8eaa22` to Victorious93/VictorAPI `7f2b91e8` — [PR #131](https://github.com/Victorious93/VictorSuite/pull/131), merged as `d3f7e57`. No new manifest permissions. Device `termux-*` commands are not claimed as verified here.
- [x] VictorWidget home-screen shortcuts built into VictorSuite (`com.termux.victor.widget`); list widget, pinned/static shortcuts, and Device Controls on Android 11+ (this PR). Standalone `com.termux.widget` can coexist. Device widget use is not claimed as verified here.
- [x] VictorFloat floating terminal built into VictorSuite (`com.termux.victor.floating`): the drawer's **Floating Window** entry now opens it instead of the missing ZeroTermux float plug-in. Window position, size and font size are kept in VictorSuite's own data; no new permission (SYSTEM_ALERT_WINDOW was already declared); nothing exported. The standalone `com.termux.window` app can coexist. Device use is not claimed as verified here.

## P0 — Real Android verification (not proven by green CI)

- [ ] Pair the real, correctly signed DroidCommand-AI APK as a trusted shell broker caller; explicitly grant Terminal and One-shot scopes without granting root.
- [ ] Confirm `victor-fleet doctor` discovers live capabilities and that an approved `victor-fleet exec` reaches the actual shell, returns stdout/stderr and nonzero exit codes correctly.
- [ ] Refuse untrusted caller UIDs, mismatched certificates, revoked permissions, absent broker, old broker, denied on-device approval, disconnected phone and disabled remote-shell switch.
- [ ] Test Binder lifecycle: several requests, process restart, cancellation, disconnect/unpair and cleanup. Attach sanitized evidence and versions to the appropriate PR/issue.
- [ ] Test install/update/uninstall/signing pin recovery on physical Android devices; APK release metadata alone does not prove install compatibility.

## P1 — Companion forks and releases

**Seven repos were accessible in the `Victorious93` account when checked on 2026-11-30** (their existence is not evidence of builds or releases):

| Repo | Focus |
|---|---|
| [VictorX11](https://github.com/Victorious93/VictorX11) | ABI, standalone cert pin, X11 launch |
| [VictorGUI](https://github.com/Victorious93/VictorGUI) | GUI plugin package/shared-user/signature |
| [VictorFloat](https://github.com/Victorious93/VictorFloat) | Floating terminal, overlay permission. **Built into VictorSuite (`com.termux.victor.floating`, Dec 15).** The standalone repo stays a plain upstream mirror; its own APK would need VictorSuite's signing key to install beside it (`sharedUserId com.termux`), so the built-in window is the supported path. Device use is still untested. |
| [VictorWidget](https://github.com/Victorious93/VictorWidget) | Home-screen shortcuts and scoped execution. **In-app widget is in VictorSuite (this PR).** The standalone repo remains; both providers can coexist. Device use is still untested. |
| [VictorBoot](https://github.com/Victorious93/VictorBoot) | Boot-time scripts with clear consent. **In-app runner is in VictorSuite (PR #129).** The standalone repo remains for a leftover APK. |
| [VictorStyling](https://github.com/Victorious93/VictorStyling) | Themes/fonts and compatibility. **In-app picker is in VictorSuite (PR #130).** The standalone repo remains for a leftover APK. Device Style use is still untested. |
| [VictorAPI](https://github.com/Victorious93/VictorAPI) | Audit overlap with bundled Termux API. **In-app embed is in VictorSuite (`termux-api-lib`, PR #131), pinned to `7f2b91e8`.** The standalone repo remains for a leftover APK. Device API commands are still untested. |

- [x] Audit each fork (source, upstream license, dependencies, exports, package ID, `sharedUserId`, signature, target SDK) **before** changing build identities. Done 2026-12-16: [COMPANION_FORK_AUDIT.md](COMPANION_FORK_AUDIT.md). Dependency supply chain was not audited beyond the manifests and build files.
- [ ] Establish reproducible tests/CI, artifact signing, provenance, independently verifiable signing fingerprints and GitHub releases.
- [ ] Verify real APK compatibility with VictorSuite; shared-user plugins cannot be installed under an unrelated signing certificate.
- [ ] Integrate robust resumable downloads, verified update-all, multi-split APK support only after the signed-release trust path is working.
- [ ] Treat incompatible signer, damaged archive, missing digest, unsupported ABI, revoked pin and untrusted redirects as hard failures.

## Definition of done

1. At least one companion has a signed, reproducible, device-tested release; expand across forks one at a time.
2. A real DroidCommand → VictorSuite shell request is explicitly approved and returns a checked exit code, with denial/revocation tests.
3. CI green on latest commit and hardware evidence recorded; no “fully verified” claim from CI alone.

For implementation details see [COMPANION_APPS_MANAGER.md](COMPANION_APPS_MANAGER.md) and [FLEET_SHELL_CAPABILITIES.md](FLEET_SHELL_CAPABILITIES.md). Update this tracker and the master tracker after each milestone.
