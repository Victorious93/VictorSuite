<div align="center">

<img src="docs/assets/banner.png" alt="VictorSuite — An Android Linux environment and toolkit. Part of the Victorious Framework fleet" width="1280" />

# VictorSuite

**An Android Linux environment and toolkit — containers, backup/restore, plugins, X11, AI coding agents and automation.**

Works on its own; fleet integration (droidcommand-AI) is optional

VictorSuite also works fully without VictorLinux or other fleet apps.

<p>
  <a href="https://github.com/Victorious93/VictorSuite/releases/tag/v0.118.3.65"><img src="https://img.shields.io/github/v/release/Victorious93/VictorSuite?include_prereleases&amp;filter=v*&amp;style=flat-square&amp;label=Release&amp;labelColor=0B0F1A&amp;color=00E5FF" alt="Latest release" /></a>
  <a href="LICENSE.md"><img src="https://img.shields.io/badge/License-GPLv3-FF2BD6?style=flat-square&amp;labelColor=0B0F1A" alt="License: GPL v3" /></a>
  <a href="https://github.com/Victorious93/VictorSuite/actions"><img src="https://img.shields.io/github/actions/workflow/status/Victorious93/VictorSuite/android.yml?style=flat-square&amp;label=CI&amp;labelColor=0B0F1A&amp;color=00E5FF" alt="CI" /></a>
  <a href="https://victorious-framework.pages.dev"><img src="https://img.shields.io/badge/Fleet-Victorious_Framework-FF2BD6?style=flat-square&amp;labelColor=0B0F1A" alt="Victorious Framework fleet" /></a>
</p>

</div>

**Package id:** `com.termux` (display name is VictorSuite — do not refer to this app as Termux). VictorSuite and upstream Termux cannot be installed on the same device.

VictorSuite is an Android Linux environment maintained by Victorious93. It keeps Termux’s `applicationId` (`com.termux`) and the public `RUN_COMMAND` contract so existing Termux tooling and intents still work.

> **Credits:** VictorSuite is a modified version of [Termux](https://github.com/termux/termux-app) and [ZeroTermux](https://github.com/hanxinhao000/ZeroTermux) by hanxinhao000 (both GPLv3). Full credits and bundled-library licences: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

It is intended for personal learning, experimentation, and technical collaboration — not as a commercial product.

> **Fleet note:** VictorSuite is the third companion Android app in [Victorious93/droidcommand-AI](https://github.com/Victorious93/droidcommand-AI)’s app fleet (alongside hackeraiETC and Pentest-Swarm-AI). Because VictorSuite keeps `com.termux` and `RUN_COMMAND` unchanged, droidcommand-AI’s `core-termux` module already reaches it — and cannot tell it apart from upstream Termux. **VictorSuite and genuine Termux cannot be installed on the same device.** See that repo’s `docs/ARCHITECTURE.md` and `docs/AUDIT_2026-09-05.md`.

## Features

**First-run setup.** Review the license, select your preferred terminal layout, and grant shared-storage access if required. Setup prompts appear in sequence, with a short explanation instead of a directory list. Existing storage paths and permission rules are unchanged.

**Built-in Android IDE and voice tools.** Open Android IDE from the menu. Project browses VictorSuite home. Create or open a source file, use offline keyword and identifier completion, edit with Java/Kotlin/Gradle syntax colors, find, jump to a line and save in place. Gradle offers debug builds, tests, lint and task listing for trusted wrapper projects with a configured toolchain. Dictate or preview text with Android speech providers. [Setup, limits and checks](docs/VICTORSUITE_IDE.md). Developer QA can generate and identify identical local WAV fixtures for future voice tests ([audio fixture workflow](docs/VICTORSUITE_IDE.md#isolated-audio-fixture-testing-developer-groundwork)); the Android audio-test view is not implemented yet.

Documented and present in the codebase (VictorSuite features, under the `com.termux.victor` package):

- **Linux containers** — install and switch between proot-based distributions (catalogue includes Ubuntu, Kali, Fedora, BlackArch, Kali NetHunter Rootless, and others via online-script / repository JSON).
- **Backup and restore** — archive Termux environments and user data (`.tar.gz`, `.tar.bz2`, `.tar.xz`, `.tar.Z`).
- **One-command / menu-driven setup** — drawer menu and online-script catalogue for provisioning workflows.
- **Runtime repository selection** — choose package sources for the environment.
- **Plugin framework** — register, authorize, enable, and launch user-installed tools with an audit log and encrypted settings store (see [PLUGINS.md](PLUGINS.md)). The framework does **not** download or implement specific tools.
- **Embedded services** — FTP server, HTTP/ttyd-style service, file browser integrations.
- **X11 support** — separately distributed internal-channel X11 AAR; Termux:X11–style desktop workflows.
- **scrcpy / QEMU / wireless ADB / root shell** — integrations under `victor` (scrcpy, UTermux/QEMU windows, wireless ADB, libsu).
- **DroidCommand AI** — the AI option in the right drawer and Settings opens the separate DroidCommand AI app (`ai.droidcommand.app`). VictorSuite no longer includes an in-app DeepSeek or Claude chat.
- **[VictorExtensions developer kit](scripts/victor-extensions/README.md)** — create, check and compare portable cards, themes and diagnostic flows offline.
- **AI CLI setup script** — bundled `scripts/ai-cli-setup.sh` installs pi, Copilot CLI, Codex CLI, and Hugging Face CLI (some via an Ubuntu proot container). **Not yet run on a real device** — see [docs/AI_CLIS.md](docs/AI_CLIS.md).
- **AI Coding Agents pack** — menu **ZT features → AI Coding Agents** installs Claude Code, Codex CLI, Copilot CLI, and Ollama (local or remote) via `ai-agents-pack.sh`, with `vsphone` (root/Shizuku phone-control bridge + approval gates) and `vstoken` (token minimizer / model routing). See [docs/AI_CODING_AGENTS.md](docs/AI_CODING_AGENTS.md). **Shellchecked + unit-tested locally; not device-tested.**
- **GitHub Releases** — CI publishes a signed pre-release APK after a successful signed build on `main` (pre-release because not device-tested).
- **Package id remains `com.termux`** — a brief attempt to move to `com.victorious.suite` was reverted (#62) so Termux IPC / `RUN_COMMAND` stay compatible. VictorSuite and upstream Termux still cannot share a device.
- **Prebuilt APK releases** and shared signing-key compatibility with UTermux (as noted historically in this project).

Upstream Termux capabilities (terminal emulator, packages via bootstrap, `RUN_COMMAND`) remain the foundation.

## Default terminal prompt

Interactive bash sessions use a colorful prompt by default. Nothing needs to be turned on.

```text
ok V-Suite@user ~ $                      non-root, last command succeeded
x1 V-Suite@user ~/.../src/app (main*) $  non-root, last command failed with status 1, inside a git repo with changes
ok V-Suite@root ~ #                      root (su, tsu, or any shell whose user id is 0)
```

From left to right: the last exit status (`ok` in cyan, or `x` plus the status in magenta), `V-Suite@user` in cyan or `V-Suite@root` in magenta, the shortened current directory (`~` for home, at most the last two folders), the git branch in magenta with `*` when the repo has changes (left out when git is not installed or the folder is not a repo), and `$` for non-root or `#` for root.

Colors use the dark neon palette (cyan `#00E5FF`, magenta `#FF2BD6`) with truecolor when the terminal reports it, 256 colors on `xterm-256color`, and plain bright colors otherwise.

VictorSuite installs the prompt script to `$PREFIX/etc/victorsuite/prompt.bash` and adds a small `vs-prompt` block at the end of `$PREFIX/etc/bash.bashrc` when the app starts. `~/.bashrc` is read after that file, so your own `PS1` there still wins. A `PS1` exported before bash starts, or one already customized in `etc/bash.bashrc`, is also left alone.

Turn the default prompt off in either of these ways:

- `touch ~/.victorsuite/no-default-prompt` (undo with `rm ~/.victorsuite/no-default-prompt`)
- add `export VICTORSUITE_PROMPT=off` to `~/.bashrc`

Either way the previous Termux prompt (green directory, then `$` or `#`) comes back. Setting your own `PS1` in `~/.bashrc` replaces it instead. Only bash is covered; VictorSuite does not ship zsh or fish configs.

## Screenshots

> Placeholders — add device captures when you publish or document a release.

| Terminal | Drawer / main menu | Container manager | Backup/restore | Plugin list | X11 session |
|---|---|---|---|---|---|
| *TODO* | *TODO* | *TODO* | *TODO* | *TODO* | *TODO* |

## Install / download

Pre-release builds signed by CI — **not device-tested**. Install only if you understand the risk.

The current release is **[v0.118.3.65](https://github.com/Victorious93/VictorSuite/releases/tag/v0.118.3.65)** (published 1:34 PM EST, Nov 19, 2026). It matches `versionName` `0.118.3.65` / `versionCode` `127` on `main`. All published GitHub releases are pre-releases, so [github.com/Victorious93/VictorSuite/releases/latest](https://github.com/Victorious93/VictorSuite/releases/latest) is not a valid link (it returns 404).

- APK for most phones (`arm64-v8a`): [`termux-app_apt-android-7-release_arm64-v8a.apk`](https://github.com/Victorious93/VictorSuite/releases/download/v0.118.3.65/termux-app_apt-android-7-release_arm64-v8a.apk)
- Other ABIs and a `universal` APK are on the same release page. Prefer the ABI-specific APK; use `universal` only if needed.
- Checksums: [`SHA256SUMS`](https://github.com/Victorious93/VictorSuite/releases/download/v0.118.3.65/SHA256SUMS)
- Release list: <https://github.com/Victorious93/VictorSuite/releases>

## Requirements

- Android device with **API 23+** (`minSdkVersion` 23; `targetSdkVersion` 28; `compileSdkVersion` 36)
- JDK **17** for building (CI uses Temurin 17)
- Android SDK platform 36, build-tools 36, NDK **29.0.14206865** (see `gradle.properties`)
- Note: package id is `com.termux` — uninstall upstream Termux first if both would conflict

## Build

```sh
git clone https://github.com/Victorious93/VictorSuite.git
cd VictorSuite

# Debug APK (all ABIs)
./gradlew :app:assembleDebug --stacktrace

# Unit tests (JVM)
./gradlew :app:test :termux-shared:test

# Checkstyle (ignoreFailures = true in this project)
./gradlew checkstyle
```

`TERMUX_PACKAGE_VARIANT` selects the bootstrap variant baked into the APK (`apt-android-7` by default, or `apt-android-5`). NDK version is set in `gradle.properties` (`ndkVersion`) and can be overridden via `JITPACK_NDK_VERSION`.

CI (`.github/workflows/android.yml`) runs `:app:assembleDebug` on pushes/PRs to `main`.

Current `versionName` / `versionCode` (from `app/build.gradle`): **[0.118.3.65](https://github.com/Victorious93/VictorSuite/releases/tag/v0.118.3.65)** / **127**.

## Manual

How-to: [docs/MANUAL.md](docs/MANUAL.md)

## Usage

1. Install a debug or release APK (sideload).
2. Open VictorSuite — first launch follows Termux-style bootstrap / setup.
3. Use the drawer menu for VictorSuite features (containers, backup, FTP, X11 settings, online scripts, AI CLIs, etc.).
4. For plugins: register from the remote catalogue → acknowledge authorized use → enable → place the entry-point binary yourself. See [PLUGINS.md](PLUGINS.md).
5. For AI CLIs from the terminal: menu **AI CLIs**, or `bash ~/ai-cli-setup.sh` after the asset is copied — details in [docs/AI_CLIS.md](docs/AI_CLIS.md).

Remote JSON catalogues (served via `raw.githubusercontent.com` from this repo):

- `remote/plugins/main.json` — plugin catalogue
- `remote/repository/main.json` — module/bootstrap listing
- `remote/on_line_sh/main.json` — online script catalogue

## Project structure

```text
app/                    Main application (Termux entry points + com.termux.victor.*)
terminal-emulator/      VT100/xterm state machine (Java/JNI)
terminal-view/          Android View rendering the emulator
termux-shared/          Shared Termux utilities
remote/                 Plugin, repository, and online-script JSON manifests
scripts/                ai-cli-setup.sh (bundled as an app asset)
docs/                   AI_CLIS.md and related notes
art/                    Icon / banner generation helpers
```

VictorSuite changes in upstream Termux files are wrapped in `// VictorSuite add {@` / `// VictorSuite modify {@` markers. Prefer **Kotlin** for new `victor` code.

## Victorious fleet

VictorSuite is part of the [Victorious Framework](https://victorious-framework.pages.dev), a family of Android and PC tools by Victorious. **It works standalone; fleet integrations are optional.** Related: [droidcommand-AI](https://github.com/Victorious93/droidcommand-AI), [VictorLinux](https://github.com/Victorious93/VictorLinux), [File-Manager](https://github.com/Victorious93/VictorFiles). The roster is in [victorious-fleet](https://github.com/Victorious93/victorious-fleet) and live status is in [fleet-manifest](https://github.com/Victorious93/fleet-manifest).

## VictorSuite companions (optional)

VictorSuite can work with seven optional companion apps, which are Victorious forks of the Termux plugin apps. **None of them is required**, and each companion is its own app. Details: [docs/COMPANION_ECOSYSTEM.md](docs/COMPANION_ECOSYSTEM.md).

| Companion | Package id | Built into VictorSuite | Status |
|:--|:--|:--|:--|
| [VictorX11](https://github.com/Victorious93/VictorX11) | `com.termux.x11` | No | public fork; no GitHub Release; not device-tested |
| [VictorGUI](https://github.com/Victorious93/VictorGUI) | `com.termux.gui` | Yes (standalone app stays optional) | public fork; no GitHub Release; not device-tested |
| [VictorFloat](https://github.com/Victorious93/VictorFloat) | `com.termux.window` | No | public fork; no GitHub Release; not device-tested |
| [VictorWidget](https://github.com/Victorious93/VictorWidget) | `com.termux.widget` | Yes (standalone app stays optional) | public fork; no GitHub Release; not device-tested |
| [VictorBoot](https://github.com/Victorious93/VictorBoot) | `com.termux.boot` | Yes (standalone app stays optional) | public fork; no GitHub Release; not device-tested |
| [VictorStyling](https://github.com/Victorious93/VictorStyling) | `com.termux.styling` | Yes (standalone app stays optional) | public fork; no GitHub Release; not device-tested |
| [VictorAPI](https://github.com/Victorious93/VictorAPI) | `com.termux.api` | Yes (standalone app stays optional) | public fork; no GitHub Release; not device-tested |

**Installing a companion:** open the left drawer, then **Companion Apps**. Each card shows whether the companion is installed, its version, and the latest release, with **Install** or **Update**. VictorSuite downloads the APK, checks its SHA-256, package id and signing certificate, and then hands it to Android's own install prompt. VictorX11, VictorFloat and VictorBoot are built from their fork repos and signed with VictorSuite's release key by [`companions.yml`](.github/workflows/companions.yml), and published as pre-releases of this repo tagged `companion-<id>-v<version>-g<commit>`. Tick **Include prereleases** in Companion Apps to see them. The other four are built into VictorSuite and need no separate APK.

## Contributing

This repository is private. If you have access:

1. Prefer small, reviewable PRs.
2. Keep Termux `applicationId` / `RUN_COMMAND` behaviour intact unless the change is intentional and documented.
3. Do not commit secrets; treat keystores and API keys as sensitive.
4. Plugin framework PRs must preserve the authorized-use gate (register → acknowledge → enable).

## Licence

VictorSuite is released under the **GNU General Public License v3** (see [LICENSE.md](LICENSE.md)), following the Termux / ZeroTermux lineage. Credits and bundled-library licences, including open compliance items, are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Exceptions called out in `LICENSE.md` include:

- Terminal Emulator for Android code — Apache-2.0 (`terminal-view`, `terminal-emulator`)
- libcore/ojluni file utilities — GPLv2 with Classpath exception
- libsuperuser `StreamGobbler` — Apache-2.0

Application icons are credited to the Alibaba Iconfont library in the historical project README.

Users are responsible for any recovery packages, modules, or third-party software they install. Do not use the project for unlawful activities.

## Acknowledgements

Built on the work of Termux, Termux:Tasker, Termux:API, Termux:Styling, Termux Packages, ZeroTermux, and many libraries listed in prior project acknowledgements (ImagePicker, VShell, AgentWeb, XXPermissions, libaums, Glide, ttyd, File Browser, Swiftp, ImmersionBar, CodeEditor, and others). Please support upstream maintainers directly when you can.

## Release retention

Each push to `main` that bumps `versionName` auto-publishes a signed pre-release. After it publishes, CI deletes all older GitHub releases (including stale drafts) so only the latest remains. Git tags are never deleted, so every past build stays traceable to its exact source (GPL).

## Security checks

`.github/workflows/security-scan.yml` scans for committed secrets (gitleaks, full git history) and known-vulnerable dependencies (osv-scanner, plus direct Gradle dependencies) on every pull request, on pushes to `main` and weekly. It is report-only: findings show as warnings and in the run summary, with secret values redacted, and never block a merge.
