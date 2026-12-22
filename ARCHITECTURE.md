# Architecture — VictorSuite

Describes the code **as it is** on `main` (`f02962d`, read 2026-12-12). `CLAUDE.md` has the build
commands and a feature-by-feature tour of `com.termux.victor`; this file is the structural view:
modules, the ways other apps reach VictorSuite, and the trust model on each path. Part of the
[Victorious Framework](https://victorious-framework.pages.dev) fleet.

## 1. Modules (`settings.gradle`)

| Module | Role |
|---|---|
| `:app` | The APK. `applicationId` `com.termux`; VictorSuite code under `com.termux.victor`. |
| `:terminal-emulator` | Pure-Java/JNI VT100/xterm state machine. |
| `:terminal-view` | Android `View` that renders the emulator. |
| `:termux-shared` | Shared Termux utilities (files, logging, settings, crash handling, local sockets). |
| `:termux-api-lib` | Embedded Termux:API (from Victorious93/VictorAPI `7f2b91e8`), off by default. |
| `:termux-gui-lib`, `:termux-gui-hbuffers` | Built-in Termux:GUI (from Victorious93/VictorGUI `50f128a`), off by default. |
| `:stub` | termux-x11 shell-loader stub, built from source (was `app/libs/stub.aar`). |
| `:z_file` | ZFileManager file picker as modified for ZeroTermux, built from source. |

`CLAUDE.md` calls this a five-module project; `:stub` and `:z_file` are also built.

## 2. Ways in (inbound surfaces)

Every path below is an untrusted entry point. DroidCommand-AI is the fleet controller and sole
authorizer; VictorSuite still checks every request itself.

| Surface | Where | Who may call | Gate |
|---|---|---|---|
| `RUN_COMMAND` intent (upstream Termux) | `app/RunCommandService` | Apps holding Termux's `RUN_COMMAND` permission | Upstream Termux permission. Grants **no** shell-broker trust. |
| Fleet envelope v1.1 over TERMUX_IPC | `victor/remotecontrol/` (`TermuxRemoteEnvelopeBinding`, `RemoteEnvelopeDispatcher`, `ReplayGuard`, `TrustModel`) | droidcommand-AI | Caller trust, replay/TTL, capability check; spec `docs/REMOTE_CONTROL_ENVELOPE.md`. |
| Shell broker (AIDL) | `victor/shellbroker/` + `app/src/main/aidl/.../shellbroker/` (`IShellBroker`, `IShellSessionCallback`, `IRemoteTerminalTransport`, `IRemoteTerminalCallback`); exported `ShellBrokerService` | Callers with a pinned certificate and granted scopes (`TERMINAL`, `ONESHOT`, `PRIVILEGED`) | Binder calling UID → package → certificate pin (`CallerTrust`), scope grants, broker switch, per-request on-device owner approval (`BrokerShellExecApprover`). See `docs/FLEET_SHELL_CAPABILITIES.md`. |
| `zt` command socket | `victor/config/vscommand/VsSocketService` | Local processes | Loopback only (`127.0.0.1:19951`), per-install token in `~/.termux/zt.token`. |
| Embedded Termux:API | `:termux-api-lib` (`TermuxApiReceiver`, `SocketListener`) | `termux-api` helper inside `$PREFIX` | Off by default; every component disabled until the switch is on. |
| Built-in Termux:GUI | `:termux-gui-lib` (`GUIReceiver`, not exported; `ConnectionHandler` checks socket peer UID) | termux-gui libraries in the shell, via termux-am (`GuiBroadcastRoute`) | Off by default; every component disabled until the switch is on. Only the app-widget receiver is exported, as upstream. |
| Plugins | `victor/plugin/` | Owner-installed plugins from `remote/plugins/main.json` | `register → acknowledgeAuthorizedUse → enable`, enforced in registry and launcher; JSONL audit log. |
| Fleet theme | `victor/theme/` | Reads VictorLaunch's provider | Read-only; provider package + certificate pin checked before and after each query. |
| Widgets / Device Controls | `victor/widget/` | Launcher, system controls | Built-in VictorWidget shortcuts. |

## 3. Ways out (VictorSuite reaching others)

- **DroidCommand-AI launch** (`victor/droidcommand/DroidCommandAi.kt`): the drawer and Settings AI
  entries open `ai.droidcommand.app`. The old in-app AI chat was removed.
- **Companion Apps manager** (`victor/companions/`): queries GitHub releases for the Termux plugin
  forks (VictorX11, VictorGUI, VictorFloat, VictorWidget, VictorBoot, VictorStyling, VictorAPI),
  verifies checksum, package, ABI and signer (`CompanionStreamVerifier`, `CompanionSignerPolicy`,
  `CompanionReleasePolicy`), and installs only after an owner confirm.
- **Remote JSON catalogues** (`remote/plugins`, `remote/repository`, `remote/on_line_sh`), fetched
  from `raw.githubusercontent.com`.
- **My PC / victorpc** (`victor/pc/`, `pc/victor-pc-setup.sh`, `pc/victorpc-pair.py`): the PC mirrors
  this phone with scrcpy over wireless ADB on private LAN or Tailscale addresses only; pairing
  transcript and SSH wire format (`pc/crypto/`) are in progress per `docs/REMOTE_PC_PLAN.md`.
- **Hak5 companion** (`victor/hak5/`): WiFi Pineapple client with action classification, confirm,
  audit and command logs, plus a RootForge hand-off.

## 4. Inherited servers started from the menu

`victor/http_service/` (ttyd), `victor/ftp/new_ftp/` (Apache FtpServer), `victor/http/`
(NanoHTTPD), `victor/scrcpy/`, `victor/utermux_windows/qemu/`, `victor/adb/`, `victor/libsu/`
(root via libsu). These are ZeroTermux-era features; inspect each before relying on it.

## 5. Trust and data rules

- `allowBackup=false`; in-app backup (`victor/back/`) is the only backup path.
- `targetSdk` stays 28 so Termux exec and `$PREFIX` keep working (see `CLAUDE.md`).
- Debug signing uses the committed public `app/victorsuite-debug.keystore`; release keys only via CI
  secrets.
- Changes to upstream Termux files are fenced with `// VictorSuite add {@` / `modify {@` markers.
- Settings → Background process limit (`victor/process/PhantomLimit.kt`, adapted from Tessera) reads Android's phantom-process state without root and runs `device_config`/`settings` through su only after the user picks an action and confirms it. It never runs on startup or in the background.

## 6. Known gaps found while writing this (2026-12-12)

- The File Browser LAN exposure (all interfaces, `admin` / `admin`, port 19951 shared with `zt`)
  was fixed in #151: loopback only, random login. Not run on a device.
- No device verification of the shell broker, envelope, embedded API or companion installs is
  recorded (`docs/FLEET_REMAINING_WORK.md` P0).
- `checkstyle` is defined but not applied (per `CLAUDE.md`).

---
_Victorious Framework · VictorSuite_
