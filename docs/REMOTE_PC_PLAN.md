# Remote PC ("My PC") — plan

> **Status: DESIGN ONLY (PR 1 of 9).** No app code. Do not merge without Victorious's approval.
> Shared wire formats and contracts: [`docs/specs/VICTORPC_PAIRING.md`](specs/VICTORPC_PAIRING.md) (frozen v1).
> Related (additive, docs only): [`docs/VICTORLINUX_INTEGRATION_PLAN.md`](VICTORLINUX_INTEGRATION_PLAN.md) —
> VictorLinux as an optional victorpc v1 host. Ubuntu PC pairing is unchanged.
> Update (scrcpy PR): `pc/victor-pc-setup.sh` now exists with only `--scrcpy`, `--status` and `--dry-run`, and a small My PC
> screen (`victor/pc/MyPcActivity`) covers PC-mirrors-phone over wireless ADB. Everything else below is still planned.
> Update (PR 2 slices): `pc/victorpc-pair.py` (enrollment listener, spec 3.1 vector tests) and `victor-pc-setup.sh --pair` (QR + manual code, spec 2/2.1) exist, tested over loopback only, never against a phone. `--unpair <comment-glob>` exists too (limited to `victorpc:` comments, tested on fixtures only). Still planned in the setup script: sshd hardening, firewall, avahi, Tailscale, `--adb`, `--uninstall`. Note: the spec's example ids/keys contain `9`, which is not RFC 4648 base32, so the listener validates `[A-Z0-9]`.
> Update (PR 3 slice): `victor/pc/model/PairingPayload.kt`, `crypto/PairingTranscript.kt` and `crypto/SshWire.kt` (public key and host-key forms) exist with spec 3.1 vector tests. Nothing calls them yet. Still planned in PR 3: `PcConsumerPins` and the sshlib dependency and notices.
> Update (PR 3 slice 2): `SshWire.ecdsaP256Signature` (DER→SSH) and the `termux-keystore` `victorpc.` alias guard (`KeystoreAliasGuard`) exist, with JVM tests. Neither has run on a device; nothing calls the signature encoder yet.
> Update (PR 3 slice 3): `victor/pc/share/PcConsumerPins.kt` holds the spec §8 consumer table, with JVM tests. Nothing calls it yet, and the certificate values are still unverified against the apps' APKs. Still planned in PR 3: the sshlib dependency and notices.
> Update (PR 4 slice 1, Dec 13): `victor/pc/pairing/PairingClient.kt` sends the §3 request and checks the reply, tested on the JVM against a loopback stand-in with the §3.1 values. Never run against `victorpc-pair.py` or a PC; nothing calls it yet.
> Update (PR 4 slice 2, Dec 13): `victor/pc/profile/PcProfileStore.kt` keeps the §4 public profile in one JSON file (the plan listed it as `model/PcProfile.kt`), with JVM tests. A damaged file is refused and never overwritten. No Keystore key, screen or provider uses it yet; nothing has run on a device.
> Update (PR 4 slice 3, Dec 14): `victor/pc/key/PcKeyStore.kt` makes one Keystore P-256 key per profile and returns its public half; an existing key is reused on re-pairing. Only the public-key encoding and alias rules are unit-tested; key generation has never run on a device. Signing is left to PR 6. No screen calls it yet.
> Update (PR 5 slice 1, Dec 14): `victor/pc/discovery/SubnetScanner.kt` is the §5 fallback scan (private LAN only, never wider than the /24 around the phone, SSH banner check, nothing sent), tested on the JVM against loopback servers. Never run on a phone or a real network; nothing calls it yet. It does not check host keys. `NsdManager` discovery and the My PC list remain.
> Update (PR 5 slice 2, Dec 14): `victor/pc/discovery/PcServiceFilter.kt` decides which mDNS records are usable (private LAN IPv4; `_victorpc._tcp` needs `v=1` and a valid `id`) and in what order to try hosts for a profile. JVM tests only; no `NsdManager` code calls it yet, and the PC script does not advertise the service yet.
> Update (PR 5 slice 3, Dec 30): `victor/pc/discovery/PcDiscoveryState.kt` is the My PC list's state without Android types or network code: hosts found by mDNS or the scan are kept once per host and port (a `_victorpc._tcp` record replaces a plain SSH one, never the reverse; at most 64 are held), a scan answer is applied only for the scan now running and only private LAN IPv4 addresses are taken from it, each host has a reachability value (`UNKNOWN`, `CHECKING`, `REACHABLE`, `UNREACHABLE`; reachable is not "my PC"), and `rowsFor(profile)` lists rows in `PcServiceFilter.targets` order. JVM tests only (8 tests, compiled and run standalone with the Kotlin 2.0.21 compiler from Gradle's lib folder and JUnit 4.13.2, not through Gradle); nothing calls it yet. The `NsdManager` caller and the list screen remain.
> Update (PR 8 slice 1, Dec 30): `victor/pc/open/PcOpenRequest.kt` is the spec §7.1 `OPEN_PC` check without Android types: it validates `profileId` and `mode`, reserves `mirror` as `unsupported_mode`, normalises an sftp `path`, authorizes a named caller through `PcConsumerPins` (single package, single pinned signer, name equal to the calling package, OPEN_PC right) and looks up the profile last, so a refused caller learns nothing about profiles. No calling package gives an accepted result with `confirmFirst`. JVM tests (13, standalone with kotlinc, not Gradle); nothing calls it; consent (§7.2), host key and reachability are not checked here.
> Update (PR 8 slice 2, Dec 30): `victor/pc/share/PcProfileRows.kt` is the spec §5 provider logic without Android types: `access` (pin check through `PcConsumerPins` with the read right, then the consent lookup, giving `Denied`, `ConsentRequired` or `Granted`), `consentStatus` (`granted` / `required`, nothing for a denied caller), the 13 `COLUMNS` in spec order and `rows` (nothing unless granted; `paired_at` ascending with ties by id; `hosts` and `caps` joined with `,`, `host_keys` with `;`; `reachable` 1, 0 or -1; `caller_enrolled` 1 or 0; a malformed item id gives no rows). Reachability and enrollment are cached values passed in. JVM tests (11, standalone with kotlinc, not Gradle); nothing calls it. The `ContentProvider` shell, `notifyChange`, the consent store and the manifest entry are not written.
> Update (PR 8 slice 3, Dec 30): `victor/pc/share/PcEnrollRequest.kt` is the spec §6 `MSG_ENROLL` / `MSG_REVOKE` check without Android types: version, request id (1 to 64 characters, no control characters, echoed only when usable) and profile id, then the caller (one package, one pinned signer, holding the enroll right), then consent, then the profile, then the key (exactly an `ecdsa-sha2-nistp256` or `ssh-ed25519` blob in canonical base64, no comment, so nothing can smuggle an option or a second key into `authorized_keys`). The key comment is `victorpc:<dev>:<app>` with the app from the pins table. JVM-tested (`PcEnrollRequestTest`, 15), unused: no bound service, no SSH login, no `authorized_keys` write, no rate limit, no audit log, no host-key check yet.
> Update (PR 8 slice 4, Dec 30): `victor/pc/share/PcConsentStore.kt` is the spec §7.2 consent record without Android types: one JSON file of grants, each the package plus its normalised signer, so an app that later has another signer is not granted. Only apps in `PcConsumerPins` can be granted; a grant whose pin was removed is ignored and not listed; a decline stores nothing; `revoke(package)` and `revokeAll()` back the Connected apps list. Fail closed: `isGranted` answers false on a damaged file, and `grant`/`revoke` throw instead of replacing it. Same atomic-write style as `PcProfileStore`. JVM tests (`PcConsentStoreTest`, 11) compiled and run standalone with kotlinc 2.2.20 and JUnit 4 against `PcConsentStore`, `PcConsumerPins`, `FleetThemePins` and `FleetThemeContract` only; not run through Gradle (Maven Central returned HTTP 429 for a dependency here), so CI is the first Gradle run. Unused: no `PC_CONSENT` activity or screen, no provider, no Connected apps UI, and the lookup lambdas of `PcProfileRows` and `PcEnrollRequest` are not wired to it. Not on a device.

> Update (PR 8 slice 5, Dec 30): `victor/pc/share/PcEnrollGuard.kt` holds the two bookkeeping rules of spec §6 as pure JVM, unused. `RateLimit` allows 5 requests per caller package per minute (sliding window, injected clock, refused requests are not counted, at most 64 callers tracked and a new caller is refused when that table is full of callers still inside their window). `AuditLine.of` writes one JSONL line with time, caller package, cert SHA-256, op, profile and result in fixed order; text is cut to 128 characters and control characters are replaced, so a hostile package name or profile id cannot add a field or a line; the public key and request id are never written. `PcEnrollGuardTest` (8 tests) was compiled and run standalone with kotlinc 2.0.21 and JUnit 4: OK. Mutation check: loosening the limit comparison fails 4 of 8. Not run through Gradle. Still missing: the `PcEnrollService` shell (bind, writing the log file, SSH write to `authorized_keys`, per-profile `busy` lock), the consent screen and the manifest entry.
> Update (PR 8 slice 6, Dec 30): `victor/pc/share/PcAuthorizedKeys.kt` is the text edit `PcEnrollService` will make to the PC's `authorized_keys`, pure JVM and unused. `upsert` adds the line from `PcEnrollRequest.authorizedKeysLine` after dropping every existing line whose last field is exactly the same `victorpc:<dev>:<app>` comment (spec section 6, "replacing a line with the same comment"); `remove` does that for `MSG_REVOKE`; `contains` is the whole-line read-back check. Other lines (the owner's keys, comments, blank lines, CRLF) are kept as they were. It returns null, and the file must then be left alone, for a comment that is not `victorpc:<16 base32>:<app>`, a line that is not exactly `restrict <type> <blob> <comment>` with a valid key, or an existing file over 256 KiB or containing a NUL. `PcAuthorizedKeysTest` (14 tests) compiled and run standalone with kotlinc 2.0.21 and JUnit 4.13.2: OK; mutation check (match the comment anywhere in the line) fails 1 test. Not run through Gradle. Still missing: the `PcEnrollService` shell (bind, SFTP read and write of the file, audit file, per-profile `busy` lock), the consent screen and the manifest entry.
> Update (PR 8 slice 7, Dec 30): `victor/pc/share/PcProfileBusy.kt` is the per-profile `busy` lock of spec section 6, pure JVM and unused: `tryEnter(profileId)` returns an `AutoCloseable` entry or null when that profile is already being edited, the id is empty or over 64 characters, or 64 profiles are already held (fail closed); the service answers `busy` and never queues, so two callers cannot overwrite each other's `authorized_keys` line. Closing is idempotent and a stale entry cannot release a newer holder. `PcProfileBusyTest` (6 tests) compiled and run standalone with kotlinc 2.0.21 and JUnit 4.13.2: OK; not run through Gradle. Still missing: the `PcEnrollService` shell (bind, SFTP read and write of the file, audit file), the consent screen and the manifest entry.

> Update (PR 6 prep, Dec 15): `victor/pc/ssh/PcHostKeyPin.kt` checks an offered SSH host key against the pinned fingerprints (`Pinned`, `Changed`, `UnpinnedType`, `Malformed`; anything but `Pinned` is a stop) and lists the host-key algorithms to offer. JVM tests only; nothing calls it yet. Note for the terminal path in section 4: `host_keys` hold SHA-256 fingerprints, not full public keys, so a known_hosts file cannot be written from them alone; the OpenSSH session needs the full key (for example read once through the pinned JSch login and checked with this class) or a wrapper that checks the fingerprint. To settle before PR 6.

> Update (Dec 16): `victor/pc/ssh/PcKnownHosts.kt` turns a full public key into the single known_hosts line (`[host]:port` form for non-22 ports), but only when `PcHostKeyPin.check` returns `Pinned`, and refuses hosts or ports that could alter the line. The remaining step is obtaining the full key from the pinned JSch login. JVM test only; nothing calls it yet.
> Update (PR 6 prep 2, Dec 15): `victor/pc/ssh/PcConnectPlan.kt` orders connect attempts per section 5 (LAN direct, then tailnet hosts direct if the official Tailscale VPN is up, else through the userspace `tailscaled` HTTP proxy; public IPv4 never tried). JVM test only, run standalone with the Kotlin compiler, not through Gradle; nothing calls it yet, and detecting the VPN / proxy state is still to write.
> Update (PR 6 prep 3, Dec 16): `victor/pc/ssh/PcHostKeyRepository.kt` is a JSch `HostKeyRepository` over `PcHostKeyPin`: `check` returns `OK` only for a pinned key (any address), `CHANGED` for a different key of a pinned type, `NOT_INCLUDED` for anything else, and `lastResult` says why for the hard-stop screen; `add`/`remove` do nothing. JVM test only (compiled and run standalone with kotlinc 2.0.21 and JUnit against JSch 2.28.9, not through Gradle); nothing calls it yet. The JSch session setup (`server_host_key` from `PcHostKeyPin.algorithms`, `setHostKeyRepository`, `StrictHostKeyChecking=yes`) is still to write.
> Update (PR 6 prep 4, Dec 16): `victor/pc/ssh/PcSshSessionConfig.kt` builds an unconnected JSch `Session` with the pinned-key settings: `server_host_key` from `PcHostKeyPin.algorithms`, `PcHostKeyRepository` as the only host-key authority, `StrictHostKeyChecking=yes`, public-key authentication only, no password. Empty or malformed pins, a blank user or host, or a bad port throw instead of building. JVM test only (3 tests, compiled and run standalone with kotlinc 2.0.21 and JUnit against JSch 2.28.9, not through Gradle: no Android SDK here); no socket is opened, so it has not been run against a real SSH server, and nothing calls it yet. Still to write: connect with the `PcConnectPlan` route and timeout, then read the full host key once for `PcKnownHosts`.

> Update (PR 6 prep 5, Dec 17): `victor/pc/ssh/PcHostKeyFetch.kt` connects the unconnected session from `PcSshSessionConfig` over one `PcConnectPlan` route (`DIRECT`, or JSch `ProxyHTTP` to `127.0.0.1:1055`) with a bounded timeout, reads the server's full host key once and returns `<keytype> <base64>` only when `PcHostKeyPin.check` says `Pinned` (so it can go to `PcKnownHosts.line`). A changed or unpinned key is a `Stopped` result (hard stop, "Re-pair"); refused, timed-out or proxy-down attempts are `Unreachable` so the caller tries the next attempt. It opens no channel, runs no command and always disconnects. JVM tests only (8 tests; compiled and run standalone with kotlinc 2.0.21, JUnit 4.13.2 and JSch 2.28.9, not through Gradle: no Android SDK here). The connect step and key read are injected in the tests, so it has not been run against a real SSH server or through the proxy; nothing calls it yet.
> Update (Dec 17): `victor/pc/agent/PcSshAgentProtocol.kt` is the message layer of `VictorSshAgent` (section 4). It answers `REQUEST_IDENTITIES` with the one victorpc key and `SIGN_REQUEST` only when the data is exactly an RFC 4252 `publickey` userauth request for the paired user and the same key blob, with no flags and no trailing bytes; the signer is not called otherwise. Add, remove, lock and extension requests get `SSH_AGENT_FAILURE`. JVM tests only (`PcSshAgentProtocolTest`); nothing calls it yet and it was never run against a real OpenSSH client. The socket server and its session lifetime are still to do.

> Update (Dec 17, later): `victor/pc/agent/PcSshAgentSession.kt` is the framing loop of one `VictorSshAgent` connection. It reads length-prefixed messages from an `InputStream`, gives each to `PcSshAgentProtocol.handle` and writes the length-prefixed reply. It ends the connection (no reply) on a length of 0 or above `MAX_MESSAGE` (checked before the body is read), a truncated header or body, a failed write, or when the injected `isLive()` is false (the agent must run only while a My PC session is live). JVM tests only (`PcSshAgentSessionTest`, 8 tests; with `PcSshAgentProtocolTest` 19 pass, compiled and run standalone with kotlinc 2.0.21 and JUnit 4.13.2, not through Gradle: no Android SDK here). It owns no socket; nothing calls it yet and it was never run against OpenSSH. The Unix socket server is still to do.
>
> Update (Dec 22): `victor/pc/agent/PcSessionLive.kt` is the session-live flag that `isLive` should read. It starts closed, `open()` starts a session, `close()` ends it at once, and a session expires after at most 12 hours (maximum allowed 24) so a forgotten session cannot keep the agent signing; a clock that moves backwards counts as expired. JVM tests only (`PcSessionLiveTest`, 9 tests; compiled and run standalone with the Kotlin 2.0.21 compiler and JUnit 4.13.2 from the Gradle install, not through Gradle: no Android SDK here). Nothing calls it yet: opening and closing it with a real My PC session, and the agent's Unix socket server, remain.

> Update (Dec 24): `victor/pc/agent/PcSshAgentServer.kt` is the accept loop of `VictorSshAgent`. It takes connections from an injected `PcAgentListener` and runs each through `PcSshAgentSession` on an injected `Executor`. It closes unread any connection whose peer uid is not the app's own (unknown counts as not own), any connection while `isLive()` is false, and any beyond the connection limit (default 4, maximum 16); a failure on one connection, or a rejected executor task, closes only that connection; a listener that throws ends the loop. JVM tests only (`PcSshAgentServerTest`, 8 tests; compiled and run standalone with the Kotlin 2.0.21 compiler and JUnit 4.13.2 from the Gradle install, not through Gradle: no Android SDK here). Still to do: the real `LocalServerSocket` listener in `$PREFIX/var/run/victorpc/` (socket path permissions, `SO_PEERCRED`), and opening/closing `PcSessionLive` with a My PC session. Nothing calls the server yet and it was never run against OpenSSH.

> Update (Dec 25): `victor/pc/ssh/PcTerminalCommand.kt` builds the section 4 terminal line as an argument list or one POSIX shell line, with absolute paths for the agent socket and `victorpc_known_hosts` (no `~` or `$PREFIX` left to the shell). It adds `-o PreferredAuthentications=publickey` to the options the plan lists, so a password is never offered, and returns null for a user, host, port or path that could change the meaning (leading `-`, spaces, `;`, quotes, `..`). JVM test only (`PcTerminalCommandTest`, 8 tests); nothing calls it yet, nothing is run, and it has never been tried against OpenSSH or the agent.

> Update (Dec 27): `victor/pc/sftp/PcSftpOps.kt` plans the SFTP browser's write actions (PR 7, fourth slice): rename, new folder, delete and upload. Names must pass `PcSftpPath.safeName`, an existing name is refused instead of overwritten (uploads get ` (2)` etc.), delete never covers `/`, a directory delete is a non-recursive rmdir, and every delete carries the confirmation text to show first. JVM tests only (`PcSftpOpsTest`, 6 tests; with the other three `PcSftp*` suites 27 pass, compiled and run standalone with kotlinc 2.0.21 and JUnit 4.13.2, not through Gradle: no Android SDK here). Nothing calls it yet; no `ChannelSftp`, browser screen or real SFTP server was involved.

> The PR 4 pairing screen waits on the library decision below as well: the spec (§3) forbids saving a profile before a host-key-pinned SSH login with the new key, and the app has no way to make one yet.
> Update (Dec 27, c): `PcSftpRunner.download` (PR 7, sixth slice) streams one remote file into a caller-supplied `OutputStream` through the new `PcSftpChannel.get`, refuses `/` and non-canonical paths, and cuts the stream off at a byte limit (default 2 GiB) with `Outcome.TooLarge`; server errors are the exception class name only. The caller picks the local name with `PcSftpTransfer.uniqueLocalName` and removes a partial file on any outcome but `Done`. `PcSftpJsch.get` forwards to `ChannelSftp.get` (compile-checked only). `PcSftpRunnerTest` now has 9 tests; the five `PcSftp*` suites (36 tests) pass compiled standalone with kotlinc 2.0.21, JUnit 4.13.2 and the Gradle-bundled JSch 0.2.16 jar (Gradle itself cannot resolve plugins offline here). No real SFTP server or device. Still to do: the browser screen and connect/disconnect glue, then an owner device test.

> Update (Dec 27, b): `victor/pc/sftp/PcSftpRunner.kt` runs one `PcSftpOps` plan on a `PcSftpChannel` (PR 7, fifth slice): refused plans never run, a delete needs the owner's confirmation, the target of a rename, new folder or upload is re-checked just before the write so nothing is overwritten, `/` is never deleted, and a server error is reported by exception class name only. `PcSftpJsch.kt` adapts a JSch `ChannelSftp` to that interface. `PcSftpRunnerTest` (7 tests) with the other four `PcSftp*` suites: 34 pass, compiled and run standalone with kotlinc 2.0.21, JUnit 4.13.2 and the JSch 2.28.9 jar (no Android SDK here, so not through Gradle). `PcSftpJsch` is compile-checked only. Nothing calls this yet; no real SFTP server, browser screen or device was involved. Still to do: the browser screen and the connect/disconnect glue, then an owner device test.

> Update (Dec 28): `victor/pc/sftp/PcSftpBrowserState.kt` is the SFTP browser's screen state as plain data plus pure transitions (PR 7, seventh slice): open only a listed directory, up, jump only to a breadcrumb of the current directory, refresh, select, and hold a rename, new folder, delete or upload plan from `PcSftpOps` (a refused plan is never held; any move or new listing clears it and the selection). A listing or error for a directory the owner already left is ignored, and an error keeps the exception class name only. `PcSftpBrowserStateTest` (18 tests) with the other four `PcSftp*` suites: 45 pass, compiled and run standalone with kotlinc 2.0.21 and JUnit 4.13.2 (no Android SDK here, so not through Gradle); removing the stale-reply check makes one test fail. Nothing calls it yet; no SFTP connection, screen or device was involved. Still to do: the browser screen and the connect/disconnect glue, then an owner device test.

> Update (Dec 29): `victor/pc/agent/PcAgentSocketDir.kt` decides how to prepare the agent's socket folder before it binds (PR 6, one of the remaining listener pieces). `socketPath(prefix)` is `<prefix>/var/run/victorpc/agent.sock` (the same suffix `PcTerminalCommand` uses) and is null for an unsafe prefix or a path over the 107-byte Unix socket limit. `plan(appUid, parent, dir, socket)` takes what the caller saw at each path and returns the steps: create the folder, tighten it to mode 0700, remove a stale socket of this app; or refuse, changing nothing, when the parent or folder is a symlink, not a folder or owned by another user, or when anything but this app's own socket sits at the socket path (a file, a folder, a link, another user's socket). It reads and writes no file. JVM-tested (13 tests in `PcAgentSocketDirTest`, run standalone with kotlinc 2.3.21 and JUnit 4.13.2; not through Gradle), unused, never run on a phone. Still to do for the listener: the `LocalServerSocket` adapter that reads the path states, runs the steps, binds, sets mode 0600 and reads `SO_PEERCRED`.

> **Decided (Dec 15, owner left the choice to Claude):** the SSH library is **JSch** (`com.github.mwiede:jsch` 2.28.9, the maintained fork; released 2026-12-02; Revised BSD + ISC; no required dependencies; Java 8 bytecode). It replaces the planned `org.connectbot:sshlib` 2.2.51, whose POM says it is deprecated with no security fixes. Why JSch: its `Identity` interface signs through our own code, so the Keystore key is used without ever being exported (`ssh/PcSshIdentity.kt`, with `SshWire.ecdsaP256Signature`), and JSch has SFTP (`ChannelSftp`), local port forwarding (ADB, §7), `ProxyHTTP` (userspace Tailscale, §5) and a pluggable `HostKeyRepository` for the pin. sshj (0.50.0, also maintained) was the other candidate; it pulls in BouncyCastle and prefers it as its JCA provider, which likely needs extra setup before AndroidKeyStore keys sign through it (not tested). ConnectBot's suggested replacement, cbssh, was not evaluated. JSch does **not** supply AVNC's missing `com.trilead.ssh2` classes; that gap is unchanged. PRs 6 and 7 build on `PcSshIdentity`.
> Written Nov 10, 2026 against `main` @ `ea51fad` (v0.118.3.61). **[unverified]** = not confirmed in the repo or upstream.

## 0. Goal

One tap from Victorious's phone (Moto G Play, Android 16) to his headless Ubuntu PC: a terminal or an SFTP
file browser, on the same Wi-Fi and remotely. VictorSuite owns the **My PC** screen and the PC setup
script. Victorious File Manager (PC pane) and droidcommand-AI (hub tile) reuse the pairing through
the shared spec.

## 1. Decisions (Victorious, Nov 10, 2026)

| Topic | Decision |
|---|---|
| Android on the PC | **Unknown (Victorious, Nov 10).** Waydroid and AVD emulator support are optional and **auto-detected** by the script. No ADB setup unless one is found. ADB only through an SSH local forward limited by `permitopen`; **no LAN listener** by default. |
| PC OS | **Ubuntu 24.04 LTS is the primary target** (Victorious's PC; confirmed Nov 10). 24.04 uses `ssh.socket` activation by default: port/listen changes need a socket override, not just `sshd_config`. **22.04 LTS is best effort** (classic `ssh.service`), tested if time allows. |
| Remote path | **Confirmed** default: VictorSuite's built-in userspace `tailscaled` (proxy `127.0.0.1:1055`). The official Tailscale app is also supported (auto-detected). **LAN must work with Tailscale off.** |
| Connect UX | **Confirmed:** one tap, **no biometric prompt by default**. Biometric-bound key is an opt-in toggle. **Hard stop only on a host-key change** — no "accept anyway". |
| Fleet keys | **Confirmed: one separate key per app.** VictorSuite enrolls consumer keys on the PC through `PcEnrollService`. The signing broker (VictorSuite signs for other apps) is **rejected for v1**. |

## 2. What the repo already has (verified on `ea51fad`)

| Area | Finding | Use |
|---|---|---|
| SSH/SFTP library | **None on the classpath.** No sshj / JSch / MINA sshd / `org.connectbot:sshlib` in `app/build.gradle`. `app/libs/mina-core-2.0.16.jar` is MINA *core* (FTP server). `avnc.aar` references `com.trilead.ssh2` (`SshTunnel`) and ships `sshlib.txt`, but the classes are not in the aar and no dependency is declared, so AVNC's SSH tunnel is probably broken **[unverified at runtime]**. `proguard-rules.pro` already keeps `com.trilead.ssh2.**`. The existing "quick SSH" feature shells out to Termux's `ssh`/`sshpass` (see §9). | Add JSch (`com.github.mwiede:jsch`, Revised BSD + ISC, GPLv3-compatible). Decided Dec 15; see the note above. AVNC's missing `com.trilead.ssh2` classes stay missing |
| QR | `victor/util/ScanActivity.java` (BGAQRCode ZXingView, Apache-2.0); `com.google.zxing:core:3.5.3` | Reuse for pairing |
| Terminal launch | `SingletonCommunicationUtils…sendTextToTerminal(...)` (e.g. `DistroLoginClickConfig`). `TerminalSession` is pty/subprocess-bound. | Terminal = Termux session running OpenSSH (§4) |
| Drawer | `MainMenuConfig.init()`, `*ClickConfig`, `assets/mainmenu/{en,cn}/zt_menu_config.xml`, `MenuDefaultsMerger` | `MyPcClickConfig` |
| Tailscale | `HeadscaleClickConfig` runs `tailscaled --tun=userspace-networking` with SOCKS5 + HTTP proxy on `127.0.0.1:1055` | Default remote path |
| Keystore exposure | Embedded Termux:API `KeystoreAPI` lists/signs/deletes **any** alias in the app's AndroidKeyStore (no filter, `termux-api-lib/.../KeystoreAPI.java:83`) | Reserve the `victorpc.` alias prefix (PR 3) |
| Caller pinning | `theme/FleetThemePins.kt`, `remotecontrol/TrustModel.kt` (`PairingTable`) | Same model for consumers |
| Fleet signing | Each fleet app has its own key (`app/victorsuite-debug.keystore` here) | Signature permission can't span the fleet → allowlist of package + cert SHA-256 |
| scrcpy | `com.termux.victor.scrcpy.MainActivity` exists (`AndroidManifest.xml:243`) but is **not exported** and reads no extras; ADB on `<ip>:5555` (`SendCommands.java:123`), video on `<ip>:7007` (`Scrcpy.java:142`) | Mirroring handoff only via `OPEN_PC mode=mirror` (reserved, PR 9) |
| NSD / mDNS | none yet | New |

## 3. Files and modules (by PR)

**PR 1 (this PR):** `docs/REMOTE_PC_PLAN.md`, `docs/specs/VICTORPC_PAIRING.md`, path fix in `docs/REMOTE_CONTROL_ENVELOPE.md`.

**PC side — `pc/`:**
- `pc/victor-pc-setup.sh` — bash, idempotent, `--dry-run`; flags `--tailscale [--login-server URL]`, `--pair`, `--unpair <comment-glob>`, `--adb` (only acts if Waydroid/AVD is detected), `--status`, `--uninstall`
- `pc/victorpc-pair.py` — one-shot enrollment listener, python3 stdlib only (spec §3)
- `pc/templates/10-victorpc.conf` — `sshd_config.d` drop-in
- `pc/templates/victorpc.service` — avahi service file (`_victorpc._tcp` + `_ssh._tcp`)
- `pc/README.md`; `tests/pc/` — shellcheck + python test reproducing the spec §3.1 vector

**App — `app/src/main/java/com/termux/victor/pc/`:**
- `model/PcProfile.kt`, `model/PairingPayload.kt`, `crypto/PairingTranscript.kt`, `crypto/SshWire.kt` (pubkey blob, DER→SSH ECDSA sig, host-key form), `share/PcConsumerPins.kt` — pure JVM, unit-tested
- `key/PcKeyStore.kt` — EC P-256, alias `victorpc.<profileId>.victorsuite`
- `pairing/PairingClient.kt`, `ui/PairPcActivity.kt` (QR + manual code)
- `store/PcProfileStore.kt` — EncryptedSharedPreferences (`security-crypto` already used), public data only
- `discovery/PcDiscovery.kt` (NsdManager), `discovery/SubnetScanner.kt`
- `ui/MyPcActivity.kt` + `res/layout/victor_activity_my_pc.xml` (fleet chrome via `FleetThemeApplier`, neon theme)
- `agent/VictorSshAgent.kt` — ssh-agent protocol on a Unix socket in `$PREFIX/var/run/victorpc/`
- `ssh/PcSshIdentity.kt` — JSch `Identity` over the Keystore key (written Dec 15)
- `ssh/PcSshClient.kt` — JSch wrapper, host-key pin verifier, path selection (LAN → official Tailscale VPN → userspace proxy)
- `sftp/SftpBrowserActivity.kt`
- `share/PcProfileProvider.kt`, `share/PcEnrollService.kt`, `ui/PcConsentActivity.kt`, `ui/OpenPcActivity.kt`
- `config/mainmenu/config/MyPcClickConfig.kt` + `MainMenuConfig` + menu XML (en/cn) + strings (en/zh-rCN)
- Manifest: activities, exported provider `com.termux.victor.pc`, exported service (`…pc.action.ENROLL`), `OPEN_PC` / `PC_CONSENT` intent filters, `<queries>` for consumers (inert at targetSdk 28)
- `termux-api-lib/.../KeystoreAPI.java`: refuse `victorpc.*` aliases (note in `UPSTREAM.md`)
- `app/build.gradle`: `com.github.mwiede:jsch:2.28.9`; `THIRD_PARTY_NOTICES.md`, `docs/LICENSE_AUDIT.md`
- Tests: `app/src/test/java/com/termux/victor/pc/`

## 4. Keys, SSH, terminal, SFTP

- **Key:** Android Keystore EC P-256 → SSH `ecdsa-sha2-nistp256`, `SHA256withECDSA`, Keystore DER signature re-encoded as SSH `mpint r, mpint s`. API 23+ (matches minSdk). StrongBox tried first (API 28+), TEE fallback; `setUnlockedDeviceRequired(true)` where available.
- **No biometric by default** (Victorious's decision). Opt-in toggle in My PC generates a new key with `setUserAuthenticationRequired(true)` and re-enrolls it.
- **No Ed25519 in Keystore** on most devices (needs Android 13+ KeyMint support; Moto G Play **[unverified]**); ConnectBot also keeps Ed25519 software-only.
- **JSch + non-exportable keys:** `PcSshIdentity` implements JSch's `Identity`; JSch hands it the data to sign and gets back the SSH signature, so the private key is never read. JVM tests check that JSch's own ECDSA verifier accepts the signatures. Not yet run with a Keystore key on a device.
- **Terminal:** a Termux session runs real OpenSSH:
  `ssh -o IdentityAgent=$PREFIX/var/run/victorpc/agent.sock -o IdentitiesOnly=yes -o UserKnownHostsFile=~/.ssh/victorpc_known_hosts -o StrictHostKeyChecking=yes -p <port> <user>@<host>`
  `VictorSshAgent` signs with the Keystore key, runs only while a My PC session is live, and only signs data shaped like an SSH userauth request. known_hosts is written from the pinned `host_keys`. Needs `pkg install openssh` (My PC offers it).
- **SFTP:** JSch `ChannelSftp`, minimal browser (list, download, upload, rename, delete with confirm). File Manager owns the full PC pane.
- **Host-key change:** hard-stop screen, no override. The only action is "Re-pair".

## 5. Remote path and discovery

- **Order:** LAN host (last-seen first) → if the official Tailscale VPN is up, the 100.x / MagicDNS host directly → else, if the built-in userspace `tailscaled` is running (default remote path), connect through `127.0.0.1:1055` (JSch `ProxyHTTP`; OpenSSH `ProxyCommand` via `nc -X connect` **[check which nc Termux ships]**). LAN never depends on Tailscale.
- Detecting the official app: an active VPN transport on `ConnectivityManager` plus a reachable 100.64.0.0/10 address **[heuristic, unverified]**.
- `127.0.0.1:1055` is **not** a fleet contract (spec §9).
- **Discovery:** `NsdManager` for `_victorpc._tcp` (TXT `v=1`, `id`) then `_ssh._tcp`, only while My PC is visible. Fallback: on-demand TCP scan of the Wi-Fi prefix (from `LinkProperties`), port 22, 300 ms timeout, ~32 concurrent, read the `SSH-2.0-` banner. A host is "my PC" only if its key matches the pin.
- **Android 16 local network protection** is expected not to apply at targetSdk 28 **[unverified; test on the Moto]**. NsdManager needs no multicast permission.

## 6. PC setup script (`pc/victor-pc-setup.sh`)

1. Preflight: Ubuntu 24.04 (primary); 22.04 best effort with a warning; anything else refused unless `--force`, `sudo`. **Lockout guard**: refuses to turn password login off unless a working key is already in `authorized_keys` or `--pair` is completing now, unless `--i-have-console`.
2. `apt install openssh-server` (+ `avahi-daemon`, `qrencode`, `python3` if missing; degrade to text without qrencode).
3. Drop-in `/etc/ssh/sshd_config.d/10-victorpc.conf`: `PasswordAuthentication no`, `KbdInteractiveAuthentication no`, `PermitRootLogin no`, `PubkeyAuthentication yes`, `AllowUsers <user>`, `PubkeyAcceptedAlgorithms +ecdsa-sha2-nistp256`. Check the main config `Include`s the drop-in dir; `sshd -t` before reload.
   - **24.04 (primary):** `ssh.socket` is active by default → apply with `systemctl daemon-reload && systemctl restart ssh.socket`; a non-22 port goes in `/etc/systemd/system/ssh.socket.d/10-victorpc.conf` (`ListenStream=`), not `Port`. The script detects socket mode with `systemctl is-active ssh.socket` rather than by version.
   - **22.04 (best effort):** `systemctl reload ssh`.
4. Firewall (ufw if present): allow 22/tcp and the pairing port only from the LAN subnet, `100.64.0.0/10`, and `tailscale0`. Never touch the router; no UPnP.
5. `--tailscale`: Tailscale's signed apt repo, `tailscale up [--login-server]`; add 100.x / MagicDNS names to `h`.
6. `--pair`: token + manual key, start `victorpc-pair.py` on specific IPs, print terminal QR (`qrencode -t ansiutf8`), `~/victorpc-pair.png`, the manual code and the host key (spec §2.1). Token removed on exit (`trap`).
7. `--adb` (only if detected): Waydroid (`waydroid status`, container IP, default `192.168.240.112` **[unverified]**) or an AVD (`adb devices` on the PC). Adds `permitopen` for `:5555` and `:7007` to VictorSuite's key line only. No socat / LAN listener by default. Headless ADB authorization (pre-seeding `adb_keys` via `waydroid shell`) **[unverified]**.
8. `--unpair victorpc:*:<app>` removes lines by comment. `--uninstall` removes the drop-in, avahi file and ufw rules (keeps openssh-server).

## 7. Sequence (small PRs; each through CI; no version bump unless Victorious asks)

| # | PR | Estimate |
|---|---|---|
| 1 | **This PR** — plan + spec v1 + `REMOTE_CONTROL_ENVELOPE.md` path fix | 0.5 d |
| 2 | `pc/` script, listener, templates, shellcheck + python vector test in CI | 1.5–2 d |
| 3 | Pure-JVM core (payload, transcript reproducing spec §3.1, `SshWire`, pins) + sshlib dep + notices + `KeystoreAPI` alias guard | 1.5 d |
| 4 | `PcKeyStore`, `PairingClient`, `PairPcActivity`, `PcProfileStore`, drawer entry — first Moto test | 2 d |
| 5 | Discovery (NSD + scan) + My PC list with reachability | 1–1.5 d |
| 6 | `VictorSshAgent` + one-tap terminal + remote path selection | 2 d |
| 7 | SFTP browser | 2 d |
| 8 | `PcProfileProvider`, `PcEnrollService`, consent, `OPEN_PC` — unblocks File Manager and droidcommand-AI | 1.5–2 d |
| 9 | ADB over SSH forward + `OPEN_PC mode=mirror` → internal scrcpy | 1 d |

About 13–15 dev-days, plus Victorious's device tests after PRs 4, 6 and 8. The separate security fix (§9) is its own PR and can go before PR 2.

## 8. Risks

- **Same-UID access to keys.** Code in the `com.termux` UID (Termux shell, RUN_COMMAND scripts) could use the Keystore via `termux-keystore` or the agent socket. Mitigations: `victorpc.` alias guard, agent only during a user-started session and only for userauth data, optional biometric key. Residual risk is inherent to a Termux fork; documented.
- **Lockout** when password login goes off: preflight guard + printed rollback (`sudo rm /etc/ssh/sshd_config.d/10-victorpc.conf && sudo systemctl restart ssh.socket` on 24.04 / `sudo systemctl reload ssh` on 22.04).
- **Token replay / guessing:** single use, 10-minute expiry, 3 bad MACs, nonce-bound HMAC both ways, listener on LAN/tailnet IPs only; the 50-bit manual key works only online.
- **Host-key pinning:** hard stop on change; reinstalling the PC means re-pairing.
- **Keystore realities:** P-256 only; keys are device-bound (uninstall / clear data / reset → re-pair; keep console access). Biometric off by default trades protection for one-tap.
- **ssh.socket on 24.04 (Victorious's PC):** a `Port` change in `sshd_config` is ignored under socket activation; the script must use a socket override.
- **Waydroid / AVD ADB:** not confirmed to exist; container IP varies; ADB authorization prompt needs a display; ADB is root-equivalent on the container → SSH forward only, `permitopen`-limited. scrcpy through the forward is **[unverified]**.
- **Tailscale:** userspace `tailscaled` drains battery if left running (My PC stops what it started); the official app's VPN conflicts with other VPNs; default-Tailscale (non-headscale) login via `HeadscaleClickConfig` **[unverified]**. The loopback proxy is reachable by any local app, so it is not a fleet contract.
- **Headless PC:** QR readable only via a terminal Victorious can see (SSH from another device) or the PNG; the manual code covers the rest. No avahi → subnet scan.
- **Battery / background:** no persistent service; discovery, agent and listener run only while in use.
- **Android 16 local-network permission:** expected not to apply at targetSdk 28 **[unverified]**.
- **Consumer pins** were reported by the other apps' bots, not verified; a blank pin never authorizes. `ai.droidcommand.app.debug` is an open item (spec §8).
- **Licensing:** JSch (Revised BSD + ISC) — GPLv3-compatible; recorded in notices. No AGPL code.
- **Never** expose SSH/ADB/VNC to the internet.

## 9. Separate security fix (not part of Remote PC)

droidcommand-AI reported that the existing "quick SSH" device list skips host-key checks and stores
passwords in plain text. **Verified on `ea51fad` — true for password entries, with more issues.**
It uses **no SSH library**: it builds a shell command and types it into the Termux terminal, which runs
Termux's `ssh` (and `sshpass` for passwords).

Evidence:

| # | Finding | Where |
|---|---|---|
| a | **Host-key checks disabled for password entries:** `ssh -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null` | `app/src/main/java/com/termux/victor/bean/SSHDeviceBean.java:104` (inside `generateConnectCommand()`, line 90) |
| a′ | Key-mode entries do **not** add those flags (`ssh -p … -i ~/.ssh/<alias>.key`), so OpenSSH's default first-use prompt and change-detection apply there | `SSHDeviceBean.java:93-97` |
| b | **Password stored in plain text:** `SSHDeviceBean.password` (field, line 10) serialized with Gson into unencrypted `SharedPreferences("victorsuite")`, key `ssh_device_list` | `view/BoomWindow.java:59` (key), `:751` / `:782` (`SaveData.saveData(KEY_SSH_LIST, new Gson().toJson(list))`), `:353`, `:405`; `utils/SaveData.java:15-17` (`getSharedPreferences("xinhao", MODE_PRIVATE)…putString`) |
| c | **Password on the command line:** `sshpass -p '<password>'` — visible on the terminal screen, in the process list, and likely in shell history; single quotes are not escaped, so a `'` in the password breaks the command | `SSHDeviceBean.java:100-101`; sent at `BoomWindow.java:384,388` |
| d | **Password in logcat:** the full command, including `sshpass -p '<password>'`, is logged with `Log.d` unconditionally | `BoomWindow.java:385` → `z_file/.../util/LogUtils.java:27-28` |
| e | Key mode generates an **unencrypted** RSA-2048 key file (`-N ''`) at `~/.ssh/<alias>.key` | `utils/SSHKeyUtils.java:24`, called from `BoomWindow.java:588` |

Mitigating fact: `android:allowBackup="false"` (`AndroidManifest.xml:70`), so the prefs file is not in
Android cloud backups. Whether VictorSuite's own home backup (`BackupFragment`, to shared storage)
includes `~/.ssh/*.key` is **[unverified]**.

Proposed fix PR (its own PR, independent of Remote PC):
1. **Pin host keys:** drop `StrictHostKeyChecking=no` / `UserKnownHostsFile=/dev/null`; use a per-entry known_hosts with `StrictHostKeyChecking=accept-new` (trust on first use), and a **hard stop** on change (no override; "forget host key" only via an explicit edit).
2. **Move passwords** to EncryptedSharedPreferences (or Keystore-wrapped), never in the command line: pass via `SSHPASS` env + `sshpass -e`, or better, drop sshpass and let `ssh` prompt.
3. **Stop logging** the command (or redact everything after `ssh`).
4. **Offer key auth** as the default: generate keys with a passphrase or (later) reuse `VictorSshAgent`/Keystore from Remote PC; show an `ssh-copy-id` helper.
5. **Migrate** existing entries on first launch: read `ssh_device_list`, move passwords into the encrypted store, rewrite the JSON without them, and clear the old value.
6. Escape all user fields with a single shell-quote helper.
7. JVM tests for the command builder (no password in argv, no `StrictHostKeyChecking=no`).
