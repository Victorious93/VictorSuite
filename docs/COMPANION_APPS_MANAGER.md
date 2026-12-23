# VictorSuite Companion Apps manager

The left drawer's **Companion Apps** entry opens the owner-release manager. The entry is injected into the actual drawer list regardless of whether VictorSuite uses the built-in Java menu or a persisted, user-edited XML menu; the XML file is never overwritten. It lists seven proposed independent forks and a DroidCommand-AI shortcut for VictorTasker.

## Current implementation
- Each companion card checks its releases when the screen opens and shows the installed version, the latest release version, and **Up to date**, **Update available** or **Not installed**. The button reads **Install**, **Update** or **Reinstall**. After the download passes every check below, Android's install prompt opens straight away (the **Install verified APK** button stays as a retry).
- Where a companion's APK comes from is `CompanionSpec.releaseRepo` plus `releaseTagPrefix`. VictorX11, VictorFloat and VictorBoot come from **this repo's** releases tagged `companion-x11-…`, `companion-float-…` and `companion-boot-…`, because they must be signed with VictorSuite's release key and only this repo holds it (see "Companion release builds" below). The others still point at their fork repos.
- A standalone companion (VictorX11) signed with VictorSuite's own certificate needs no first-install pin review; any other signer still does.
- Queries GitHub published releases only for the owner's exact Victorious93 repositories.
- Defaults to stable (non-draft, non-prerelease) GitHub releases; the explicit **Include prereleases and nightly builds** checkbox opts into prereleases. Changing it invalidates previous selections and prompts a fresh release check.
- The **Check all companion releases** action queues the existing per-companion checks; it never downloads or installs anything automatically.
- Rejects assets without GitHub SHA-256 digest, valid HTTPS release URL, declared byte count, and compatible APK ABI.
- Downloads off the UI thread and verifies SHA-256, byte count, package ID, and signer. Existing app updates must preserve the installed certificate; shared-user plugins must match VictorSuite signing.
- First-time standalone companions (currently VictorX11) require the owner to review and independently verify the APK signing certificate SHA-256 before invoking Android's installer. This pin persists even if the companion is later uninstalled; subsequent downloads with a different signing identity are refused.
- **Forget signer pin** is an explicit recovery control for independently verified key changes. Android still enforces its own signer matching on updates. The SHA-256 GitHub asset digest alone is *not* an independently trusted certificate source.
- Saves verified APKs privately and hands off to Android's normal interactive installer through a scoped FileProvider.
- Shows throttled download-percentage progress and offers **Cancel download**. Only one APK transfer is active at a time; cancellation removes the temporary, unverified file. An APK is offered to Android only after its declared byte count, SHA-256, package ID, and signing identity have all passed.
- Installed companions, including signature-incompatible ones, expose **Uninstall via Android** with an explanatory dialog followed by the OS's own removal confirmation; no silent uninstall.
- Displays installed companion and signing status. Missing forks/releases are not fabricated.

## Companion release builds

`.github/workflows/companions.yml` (Actions → **Companion APKs** → Run workflow, on `main`):

1. **Build** (no secrets): checks out `Victorious93/VictorX11` (`:lorie-app:assembleSharedUidRelease`, submodules), `Victorious93/VictorFloat` or `Victorious93/VictorBoot` (`:app:assembleRelease`) at their default branch, and checks the APK's package id and versionName.
2. **Sign** (separate job, runs none of the companion's code): zipaligns and signs with VictorSuite's release key from this repo's `SIGNING_KEYSTORE_BASE64` / `KEY_ALIAS` / `KEY_PASSWORD` / `STORE_PASSWORD` secrets, requires exactly one signer, and keeps the signed APK as a 14-day artifact.
3. **Publish** (only with the **publish** box ticked): a pre-release `companion-<id>-v<versionName>-g<commit>` with the APK and `SHA256SUMS`, `--latest=false`, then deletes that companion's releases older than the newest two (tags kept).

Pull requests that touch the workflow run the build step only. VictorSuite's own release prune (`android.yml`) only looks at `v<version>` tags, and the in-app "new version" check (`VsGitHubVersion.firstSuiteTag`) skips companion tags. The fleet feed needs `tag_pattern: "^v[0-9]"` on VictorSuite's entry (fleet-manifest PR #23) before the first companion release goes out.

## Incomplete
- No companion release has been published yet; publishing is the owner's call. Nothing has been installed on a phone yet.
- Durable background queue, progress, resuming, update-all, channels, pinned first-install certificate, and rich UI remain future work.
- Downloaded assets without GitHub's digest are deliberately rejected.
- APKs with multiple required splits are not supported.
- VictorAPI should remain conditional while VictorSuite's existing embedded API implementation is audited.
- CI, emulator, and physical-device checks still required.


## Bootstrap the seven fork repositories

All companion fork names in the catalog are optional. Repo *names* are not APK package IDs or signing identities, and forking alone does not make a Termux plug-in compatible.

On a machine with the official [GitHub CLI](https://cli.github.com/manual/gh_repo_fork) authenticated as `Victorious93`:

```sh
bash scripts/bootstrap-victor-companions.sh --dry-run
bash scripts/bootstrap-victor-companions.sh --create
```

The script creates only these forks if missing: `VictorX11`, `VictorGUI`, `VictorFloat`, `VictorWidget`, `VictorBoot`, `VictorStyling`, `VictorAPI`. It verifies your authenticated GitHub username, upstream parent, and exact target before proceeding. If an existing target name is unrelated, it **stops without modifying it**. It does not clone, alter Android identities, release or sign APKs, or ask for tokens in chat. These are public forks of public upstream projects.

Once the forks exist, inspect upstream licenses and attribution, evaluate the shared-user and certificate compatibility rules, and configure reproducible CI builds/releases for each fork individually. A shared-user plugin cannot simply use a new signing key and install over a differently signed VictorSuite.
