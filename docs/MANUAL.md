# VictorSuite manual

This manual covers features that other fleet apps can drive. It starts with the
fleet remote-control envelope. Protocol details live in
[`REMOTE_CONTROL_ENVELOPE.md`](REMOTE_CONTROL_ENVELOPE.md).

## Fleet remote control

VictorSuite can take requests from paired fleet apps (for example DroidCommand AI)
through the existing `com.termux.RUN_COMMAND` intent. It is **off by default**.

### Turning it on

You need all of these:

1. VictorSuite settings -> **Fleet remote control** -> on.
2. VictorSuite settings -> **Paired fleet apps** -> add one line per app:
   `packageName=sourceNodeRef` or `packageName=sourceNodeRef,CERT_SHA256`.
   Example: `ai.droidcommand.app=controller`. With a cert, only an app signed with
   that cert is accepted.
3. `allow-external-apps=true` in `~/.termux/termux.properties` (standard Termux setting).
4. The calling app holds the `com.termux.permission.RUN_COMMAND` permission
   (Android settings -> Apps -> the app -> Permissions -> "Run commands in Termux environment").

Turning the switch off blocks every remote request at once, including status reads.
Importing a backup always turns it back off.

### What a remote app can and cannot do

- It can read this node's capabilities and status, and run safe actions.
- It can **never** run shell commands or other destructive actions. Those always
  come back as `confirmation_required`, whatever the request says.
- It can **never** export or import your settings (`capability_off`).
- Every request expires (2 minutes by default, 5 at most) and can be used only once.

### Ops

#### `capabilities.get`
Lists the protocol version (1.1) and every op with `kind` (read / action /
destructive), `remoteAllowed` and `requiresConfirm`, plus the `remote.command`
actions this node knows. Read-only.

#### `remote.command`
Runs one named action (`actionRef`) on this node.

| actionRef | What it does | Remote use |
|---|---|---|
| `node.ping` | Answers `{ "pong": true }` | Allowed |
| `shell.exec` | Would run a shell command | Always refused with `confirmation_required` (no on-device confirm yet) |

Any action whose name looks like shell, exec, su, root, wipe, flash, bootloader,
reboot, shutdown, lock, kill, delete or rm is treated as destructive, even if the
request says `destructive: false`.

#### `macro.step`
Runs one step of a controller macro on this node: `op` (an op or action above),
`params`, optional `macroId`, `stepIndex`, `onError` (`abort` or `continue`).

#### `macro.run`
Runs a list of steps in order. `onError: abort` stops at the first failure and
returns what ran so far (no undo). `continue` keeps going. `dryRun: true` checks
every step without running any. If any step needs confirmation, nothing runs and
the answer is `confirmation_required`. Macros cannot contain macros.

#### `node.status.get`
Returns this node's status-tray row:

- `node_health` — `ok`, `degraded` (under 200 MB free) or `down` (Termux bootstrap missing).
- `other` — proot / Kali containers: which are installed and which are running.

It never includes shell history, environment variables, passwords or keys.
Optional `nodeId` must be this node's id.

#### `config.export` (on-device only)
Builds a backup of `termux.properties`, `colors.properties` and the remote-control
pairings. It never includes shell history, dotfiles such as `.bashrc`, env files,
SSH keys or anything secret-named; if one of the allowed files contains a
secret-named setting, export stops with `invalid_parameters` instead. Backups are
AES-256-GCM encrypted unless a local-dev clear copy is asked for.
Not callable remotely. No Settings button yet.

#### `config.import` (on-device only)
Restores a backup. Always try `dryRun` first; it shows what would be added, skipped
or overwritten and writes nothing. A real import needs on-device confirmation.
Conflict policy: `skip` (default, keep what you have), `overwrite`, or
`merge-by-id`. An import **never** turns on Fleet remote control and never changes
`allow-external-apps`. Old properties files are kept as `.bak-<time>` copies.
Not callable remotely. No Settings button yet.

### Error codes

| Code | Meaning |
|---|---|
| `external_control_disabled` | Fleet remote control is off |
| `not_paired` | The calling app is not in Paired fleet apps |
| `unauthorized` | Caller could not be verified, lacks the permission, cert mismatch, or `allow-external-apps` is off |
| `expired` | Request too old, or its clock is more than 2 minutes ahead |
| `replay_detected` | The same request was sent twice |
| `invalid_parameters` | Malformed request, or secret content found |
| `not_found` | Wrong target node, unknown action, or no matching backup entry |
| `unsupported_op` | This node does not know that op |
| `capability_off` | That op is not allowed remotely |
| `confirmation_required` | Needs on-device confirmation; never granted remotely |
| `internal` | Something else went wrong (also: backup could not be decrypted) |


## Container backup and restore

The backup panel (Backup / Restore in the side menu) writes the whole Termux
`files` directory (`home` and `usr`) to `internal storage/VictorSuite/data/` as a
`.tar.gz`, `.tar.bz2`, `.tar.xz` or `.tar.Z` archive. Restore accepts the same
four formats and unpacks the archive into a new container (`filesN`).

> **Warning: backups are not encrypted.** The archive is a plain tar file on
> shared storage. It contains everything in your home directory, including SSH
> private keys (`~/.ssh`), API keys and tokens, `termux.properties` and shell
> history. Any app with storage access can read it. Keep backups private, do not
> share them, and delete them when you no longer need them.

Restore only accepts archive names without control characters (for example a
newline) or `/`. The name is quoted when it is passed to `tar`, so spaces and
characters such as `;`, `$`, `` ` `` and `'` are restored as-is.

## AI Coding Agents pack

Menu **ZT features → AI Coding Agents** installs Claude Code, OpenAI Codex CLI, GitHub Copilot CLI
and Ollama (local, or a remote host via `OLLAMA_HOST`). It asks for each API key once and stores it in
`~/.config/victorsuite/ai-agents/keys/` (mode 600), or you can use each tool's own login.
It also installs two helpers:

- `vsphone`: lets agents tap, swipe, type, take screenshots, dump the UI, and run `pm`/`am`/`settings`
  through root or Shizuku. Risky actions (uninstall, clear, wipe, flash, security settings, raw shell)
  stop for a typed confirmation and are refused when no person is at the terminal.
  `vsphone log` shows the audit log.
- `vstoken`: builds small, relevant context (`vstoken context "task"`), shortens logs
  (`… | vstoken trunc`), tracks token spend (`vstoken report`) and has an opt-in model router.

Details, licences and confidence labels: [AI_CODING_AGENTS.md](AI_CODING_AGENTS.md).

## My PC: let your PC mirror and control this phone (optional, off by default)

Menu **VictorSuite Functions → My PC** lets a trusted Ubuntu PC show this phone's screen and control it
with the mouse and keyboard. The PC runs the scrcpy client; the phone is the device being mirrored. It
uses Android's own wireless debugging (ADB) over **Wi-Fi or Tailscale**. Nothing is on until you turn
it on, and VictorSuite opens no network port for it.

> **Warning.** Wireless ADB and scrcpy give the paired PC full screen access and input control of the
> phone. ADB is powerful: it can install apps, read and change data and run commands. Use it only on a
> trusted LAN or over Tailscale. **Never expose ADB to the internet** (no router port forwarding, no
> public IP address). Turn Wireless debugging off when you are done.

This is the opposite direction of the **ADB Remote Connection** menu item, which makes this phone a
viewer of another device. That item is unchanged.

### 1. Install scrcpy on the PC (optional step)

The PC setup script lives in `pc/victor-pc-setup.sh` and runs on Ubuntu 24.04 (22.04 best effort). It
installs nothing unless you pass `--scrcpy`:

```sh
./pc/victor-pc-setup.sh --scrcpy --dry-run   # show what would happen, change nothing
./pc/victor-pc-setup.sh --scrcpy             # install scrcpy
./pc/victor-pc-setup.sh --status             # what is installed
```

By default it installs the official Genymobile release (currently v5.0.1, x86_64) under `~/.local`
without root. The download is checked against a pinned SHA-256 and, when `gpg` is installed, against the
release signature. `--scrcpy-method apt` uses the Ubuntu package instead; Genymobile marks that package
obsolete and it may not work with recent Android. Running the script twice is safe.

### 2. Enable the My PC option on the phone

1. Open **My PC**, read the warning and tap **I understand - unlock setup**. Until then the setup
   buttons stay locked.
2. Tap **Open Developer options** and turn on **Wireless debugging**. Tap **Pair device with pairing
   code** to see the pairing address, port and 6-digit code.
3. The **Phone status** panel shows whether Wireless debugging is on, and warns if the old
   `adb tcpip` listener (no pairing step) is open. **This phone's addresses** lists the Wi-Fi/LAN and
   Tailscale addresses the app will accept.
4. Enter the phone address and the ports shown on the Wireless debugging screen, tap **Build PC
   commands**, then **Copy**. The app only accepts private LAN addresses (10.x, 172.16-31.x, 192.168.x)
   and Tailscale addresses (100.64-127.x); public addresses are refused.

### 3. Wi-Fi or Tailscale

- **Wi-Fi:** phone and PC on the same trusted network. Android only offers Wireless debugging while the
  phone is on Wi-Fi.
- **Tailscale:** sign both devices into the same tailnet and use the phone's `100.x` address. Wireless
  debugging itself must still be switched on. Whether it is reachable over Tailscale depends on the
  device and has not been verified on every phone.

### 4. Start mirroring (on the PC)

```sh
adb pair <phone-ip>:<pairing-port>      # first time only; enter the 6-digit code
adb connect <phone-ip>:<adb-port>
scrcpy -s <phone-ip>:<adb-port>
```

### 5. Stop

1. Close the scrcpy window on the PC (or press Ctrl+C).
2. On the PC: `adb disconnect <phone-ip>:<adb-port>`.
3. On the phone, turn **Wireless debugging** off (My PC → **Stop** → **Open Developer options**; this
   button is always available).
4. If a PC is no longer trusted, forget it under Wireless debugging → **Paired devices**.

Not verified: no live phone-to-PC scrcpy session has been run for this feature. The setup script was
run on Ubuntu 24.04 only.

scrcpy is by [Genymobile](https://github.com/Genymobile/scrcpy), licensed under Apache-2.0. VictorSuite
does not bundle it; the setup script downloads the official release when you ask for it. See
[THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

## Terminal assistant (`??`)

A line that starts with `??` (then a space) is a plain-English request, not a shell command.
Examples: `?? cpu temp`, `?? magisk modules`, `?? android version`.

- The matcher is **on by default**. Turn it off in VictorSuite settings → **Terminal assistant (??)**.
  That takes effect immediately, including in sessions that are already open. A new session is only
  needed if the hook itself has not been installed yet (open VictorSuite once after install or update).
- It works fully offline. There is no cloud, and the optional LLM is **off** and not wired in this
  version. If that is added later, it will be an opt-in hand-off to DroidCommand AI only.
- The exact command is always shown in the terminal before it runs. Non-destructive commands then
  ask `Run this command? [Y/n]` (Enter runs it). Anything that could delete data, write to system
  partitions, reboot, kill processes or use `su` needs a second, clearly labelled confirmation:
  a native dark-neon dialog (**Cancel** is the default, then **Run anyway**) when VictorSuite can
  show one (typical in-app session). If the dialog cannot be shown (for example an SSH session, or
  if the app is in the background), the terminal asks you to type `run anyway`. There is no
  "don't ask again".
- If the best answer needs root and `su` is not available, the command is shown with an explanation
  and is not run. If nothing matches, you get a short "I don't know" with suggestions.
- Your requests stay on the device and are not written to logcat. The helper does not use the network.
- Android 16 caveat: thermal sysfs files are often unreadable, so `?? cpu temp` asks the thermal
  service first.
- The hook is a small function in the VictorSuite block of `bash.bashrc`. A bare `??` is also a
  glob for two-character filenames; the hook turns globbing off before the helper runs, so `??`
  never expands to those names. Type `?? cpu`, not `??cpu` (the latter is a normal command name).
- User and plugin overlays may be added as JSON under `$PREFIX/share/victorsuite/assistant/overlays.d/`.
  They can add or override entries by id, but they cannot weaken the destructive classifier, and
  an app update does not delete them.

## Boot scripts (`~/.termux/boot`)

VictorSuite can run your own scripts when the phone starts. This is built in; you do not need the separate VictorBoot app.

1. Create the folder: `mkdir -p ~/.termux/boot`.
2. Put a script in it, for example `~/.termux/boot/start-sshd`:

   ```sh
   #!/data/data/com.termux/files/usr/bin/sh
   termux-wake-lock
   sshd
   ```
3. Restart the phone. Scripts run in the background, in file-name order (prefix with `10-`, `20-` to control order). Only regular files are run; subfolders are ignored. A script that is not executable is made executable for you.

- It is **on by default**. Turn it off in VictorSuite settings, **Run boot scripts (~/.termux/boot)**. When off, nothing runs at restart.
- Open VictorSuite at least once after installing or updating so Android lets it receive the boot event. Some phones also need battery "unrestricted" for VictorSuite.
- If the separate VictorBoot (`com.termux.boot`) app is installed, it runs the scripts and the built-in runner steps aside, so nothing runs twice.
- Boot scripts run with full Termux access, so only put scripts there that you trust. Output is not shown anywhere; have the script write its own log.
- Licence: GPLv3, derived from Termux:Boot. See `THIRD_PARTY_NOTICES.md`.

## Terminal style (colours and fonts)

VictorSuite can change the terminal colour theme and font from inside the app. You do not need the separate VictorStyling or Termux:Styling app.

1. Long-press the terminal and choose **Style**.
2. Choose a colour theme or a font. **Victorious Neon** is first in the colour list (dark background `#0B0F1A`, cyan `#00E5FF`, magenta `#FF2BD6`). The bundled fonts are Cascadia Code, Fira Code, Hack, JetBrains Mono, Source Code Pro, and Ubuntu Mono. **Default (built-in colours)** and **Default (built-in font)** restore the stock files.
3. The app writes `~/.termux/colors.properties` or `~/.termux/font.ttf` and reloads the terminal style.

- Long-press a colour or font in the list to read its licence.
- If the separate VictorStyling (`com.termux.styling`) app is installed, the in-app picker is still used.
- The side-menu Font settings remain a separate way to copy a font file; Style is the bundled picker for both colours and fonts.
- Licence: GPLv3, derived from Termux:Styling. Font licences are listed in `THIRD_PARTY_NOTICES.md`.

## Termux:API (built in)

VictorSuite can expose Android APIs (battery, clipboard, sensors, location, and so on) to shell commands. This is built in; you do not need the separate Termux:API or VictorAPI app.

1. In VictorSuite settings, turn on **Termux:API (built in)**. It is **off by default**.
2. In the terminal, install the scripts: `pkg install termux-api`.
3. Reopen VictorSuite if you just installed or updated that package, then run a command such as `termux-battery-status`.

- Android asks for each permission the first time a command needs it.
- The bundled helper talks to VictorSuite itself, even if a leftover `com.termux.api` app is installed.
- Licence: GPLv3, derived from Termux:API. See `THIRD_PARTY_NOTICES.md`.

## Home-screen shortcuts (built in)

VictorSuite can put your `~/.shortcuts` scripts on the home screen. You do not need the separate VictorWidget or Termux:Widget app.

1. Create the folder: `mkdir -p ~/.shortcuts ~/.shortcuts/tasks ~/.shortcuts/icons`.
2. Put a script in `~/.shortcuts` (it opens a terminal session) or in `~/.shortcuts/tasks` (it runs in the background). Optional icon: `~/.shortcuts/icons/<script-name>.png`.
3. Long-press the home screen, choose Widgets, and add **VictorSuite shortcuts**. Or use your launcher's shortcut picker and choose **VictorSuite shortcut**, then pick the script. On Android 8+ the app can also request a pinned shortcut.
4. Tap a row to run it. Tap the refresh control on the widget after you add or remove scripts. The list also refreshes when the phone starts or when VictorSuite is updated.

- A shortcut will not run if it is outside `~/.shortcuts` or `~/.termux`, or if a pinned shortcut's token does not match (remove it and add it again).
- If Termux:Widget or VictorWidget (`com.termux.widget`) is also installed, both widgets can appear on the home screen. They belong to different packages and do not share tokens.
- On Android 11 or later you can also add the same scripts as Device Controls from the power menu.
- Licence: GPLv3, derived from Termux:Widget. See `THIRD_PARTY_NOTICES.md`.
