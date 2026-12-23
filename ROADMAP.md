# Roadmap — VictorSuite

Phase plan that pulls the separate plan documents into one ordered queue. Status: **done** ·
**in progress** · **next** · **queued** · **owner** (needs the owner: device, decision, release) ·
**hold**. Nothing has been verified on a device. Part of the
[Victorious Framework](https://victorious-framework.pages.dev) fleet. Written 2026-12-12 at `f02962d`.

Sources: `docs/FLEET_REMAINING_WORK.md` (fleet and companions; master tracker is droidcommand-AI
`docs/FLEET_REMAINING_WORK.md`), `docs/REMOTE_PC_PLAN.md`, `docs/SUITE_PLAN.md`,
`docs/AI_CODING_AGENTS.md`, `docs/HAK5_COMPANION_PLAN.md`. Tessera items (T1–T6) come from a review of daryan044/tessera-linux on 2026-12-22 (`docs/TESSERA_PLAN.md`); build them in order. Keep those as the detail; update this
table when an item moves.

## Done (summary)

Shell broker with caller-aware capabilities and per-request approval; fleet envelope v1.1 over
TERMUX_IPC; Companion Apps manager with signer pinning; built-in VictorBoot, VictorStyling,
VictorWidget and embedded Termux:API; fleet theme client; Hak5 companion phases 1–2; AI Coding
Agents pack (`vsphone`, `vstoken`); My PC guidance screen; Remote PC PRs 1–2 and most of PR 3.

## Queue

| # | Item | Status | Notes |
|---|---|---|---|
| S1 | Fix the File Browser LAN exposure and port clash (see `ARCHITECTURE.md` §6) | done | #151: loopback only, pinned HTTPS download, random login. Not tried on a device. |
| U1 | Keep the Termux core in step with upstream fixes | done | 2026-12-15 sync to `termux/termux-app` `29e2f15`: 14 bug and security fixes ported (CLAUDE.md "Upstream Termux sync"). Bootstrap 2026.02.12 update left for its own PR with a device test. Package id stays `com.termux` (CLAUDE.md Gotchas). |
| R3 | Remote PC PR 3 remainder: SSH library dependency and notices | done | JSch 2.28.9 chosen Dec 15 (owner left it to Claude; reasons in `docs/REMOTE_PC_PLAN.md`). `ssh/PcSshIdentity.kt` signs through the Keystore key, JVM-tested against JSch's verifier. Verify the consumer certificates (`apksigner`) before PR 8. |
| R4 | Remote PC PR 4: `PcKeyStore`, `PairingClient`, `PairPcActivity`, `PcProfileStore`, drawer entry | in progress | `PairingClient`, `PcProfileStore` and `PcKeyStore` written (nothing calls them yet; the Android Keystore calls are untested); screen and drawer entry remain. The screen can now build on R3 (JSch): the spec forbids saving a profile before a pinned SSH login with the new key. Owner device test after. |
| R5 | Remote PC PR 5: discovery (NSD + scan), My PC list with reachability | in progress | `SubnetScanner` and `PcServiceFilter` (mDNS record checks and target order) written and JVM-tested (nothing calls them yet; never run on a network). The `NsdManager` caller and the list remain. |
| R6 | Remote PC PR 6: `VictorSshAgent`, one-tap terminal, remote path selection | queued | `PcHostKeyPin` (pinned host-key check, JVM-tested, unused) written. `PcConnectPlan` (attempt order and route per plan section 5, JVM-tested, unused) written. `PcHostKeyRepository` (JSch `HostKeyRepository` that accepts only the pinned keys, fail-closed, `add`/`remove` do nothing; JVM-tested, unused) written. `PcKnownHosts` (renders a one-line known_hosts entry only for a full key that `PcHostKeyPin` reports as pinned; JVM-tested, unused, writes no file) written. `PcSshSessionConfig` (builds the unconnected JSch session with pinned algorithms, `PcHostKeyRepository`, strict checking and public-key auth only; JVM-tested, unused) written. `PcHostKeyFetch` (connects the pinned session over a `PcConnectPlan` route, direct or the `127.0.0.1:1055` `ProxyHTTP`, and returns the full host key only if `PcHostKeyPin` says it is pinned, else a hard stop or unreachable; always disconnects; JVM-tested with the connect step and key read injected, unused, never run against a real SSH server) written. `PcSshAgentProtocol` (the ssh-agent message layer of `VictorSshAgent`: lists the one key and signs only an exact SSH userauth request for the allowed user; refuses everything else; JVM-tested, unused, never run against OpenSSH) written. `PcSshAgentSession` (the framing loop for one agent connection: length-prefixed read/reply over plain streams, ends on a zero or oversized length before reading the body, on a truncated message, on a failed write, or when the My PC session is no longer live; JVM-tested with `PcSshAgentProtocol`, unused, no socket) written. `PcSessionLive` (the session-live flag `PcSshAgentSession` asks: closed by default, `open`/`close`, expires after at most 12 hours, a backwards clock counts as expired; JVM-tested, unused) written. Still to do: the agent's Unix socket server (accepts and calls `PcSshAgentSession`), the code that opens and closes `PcSessionLive` with a My PC session, the one-tap terminal that calls them, and remote path selection (`docs/REMOTE_PC_PLAN.md`). Owner device test after this PR. |
| R7 | Remote PC PR 7: SFTP browser | queued | |
| R8 | Remote PC PR 8: `PcProfileProvider`, `PcEnrollService`, consent, `OPEN_PC` | queued | Unblocks File Manager and droidcommand-AI. Owner device test after. |
| R9 | Remote PC PR 9: ADB over SSH forward, `OPEN_PC mode=mirror` | queued | |
| C1 | Companion forks: audit one fork, reproducible signed release, verify install through the manager | in progress | Dec 15: VictorFloat audited (plain upstream mirror, `sharedUserId com.termux`, Termux test key, Actions off on the fork) and built in instead, like Boot, Styling, Widget and API (`com.termux.victor.floating`). A standalone signed companion release still needs the owner's release key and Actions turned on per fork. One fork at a time (`docs/FLEET_REMAINING_WORK.md` P1). Dec 16: all seven forks audited (`docs/COMPANION_FORK_AUDIT.md`); the bundled X11 preference receiver and demo activity are no longer exported. Dec 17: VictorGUI built in (`termux-gui-lib`, off by default; scripts reach it through termux-am), so every fork except X11 is now built in. |
| P0 | Device verification: shell broker pairing with droidcommand-AI, `victor-fleet doctor`/`exec`, denial and revocation paths, companion install/update | owner | Only the owner can run this. |
| H3 | Hak5 companion later phases | queued | Per `docs/HAK5_COMPANION_PLAN.md`. |
| SU | VictorSuite × RootForge two-app suite prerequisites | owner | `docs/SUITE_PLAN.md` §2.1 needs owner approval. |
| T1 | Tessera: background process limit check and fix (Android 12+ kills apps past 32 child processes) | in progress | Small. Settings → Background process limit: reads the state without root, lifts or restores it through su only after the user confirms, or copies the adb command. Adapted from Tessera `PhantomLimit.kt` (daryan044/tessera-linux, GPL-3.0-or-later, credited in `THIRD_PARTY_NOTICES.md`). JVM-tested; not run on a phone. |
| T2 | Tessera: a window and Recents card per Linux app | next | Medium. Tessera gives each GUI app its own X server socket and Android task (its roadmap 2.3, 2.9, 2.11) on its Termux:X11 fork. VictorSuite already bundles termux-x11, so this is a launcher plus per-app display work. Code may be adapted with credit (GPL-3.0-or-later). Decided Dec 22: X11 moves to the VictorX11 `sharedUid` companion app built from source, replacing the sourceless prebuilt `termux-x11.aar`; slices in `docs/TESSERA_PLAN.md`. **Owner:** add VictorSuite's release signing key to VictorX11 CI for release builds. Needs a phone test. |
| T3 | Tessera: Flathub apps without root | queued | Large. Tessera runs Flatpak without bubblewrap or user namespaces inside its Debian container, with a store UI. Depends on a glibc distro container (VictorSuite's distro installers) and on T2 for windows. GPL-3.0-or-later, credit the author. Needs a phone test. |
| T4 | Tessera: phone colors and dark mode on Linux apps (GTK, libadwaita, Qt) | queued | Medium. Tessera's theme daemon writes palette files the toolkits read live. Could reuse VictorSuite's fleet theme client as the color source. GPL-3.0-or-later. |
| T5 | Tessera: per-app permissions (folders, network, sound, USB, root), kernel-enforced in chroot mode | queued | Medium to large. Tessera's permission manifests bind only granted folders and devices. Fits the shell broker's capability model. GPL-3.0-or-later. Needs root for the chroot path and a phone test. |
| T6 | Tessera: OpenGL 4.6 and Vulkan on Adreno (Turnip + Zink build) | queued | Large, build-heavy. Tessera builds its own Mesa (`scripts/gpu/build-mesa.sh`). Mesa is MIT; Tessera's scripts and patches are GPL-3.0-or-later. Adreno phones only; needs a phone test. |
| AI-T1 | Explain a command or error in the active terminal tab | queued | Let the user review a redacted selection and ask a local model first. Require separate consent for cloud use. Return an editable draft with expected effects and risks. Never submit input or request root from a suggestion. Verify tab switches, cancellation, offline use and secret filtering. Progress: `terminalexplain/TerminalSelectionRedactor` (masks key blocks, secret-named assignments and flags, `Authorization`, URL credentials, common token shapes; pure Kotlin, JVM-tested, unused, best effort) written. Still to do: selection capture from the active tab, review screen, local model call, separate cloud consent, editable draft. |

Version bumps publish a pre-release on push to `main` (see `CLAUDE.md`, CI). Bump only when the
owner asks.

---
_Victorious Framework · VictorSuite_
