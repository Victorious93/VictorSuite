# VictorSuite Companion Apps manager

The left drawer's **Companion Apps** entry opens the owner-release manager. The entry is injected into the actual drawer list regardless of whether VictorSuite uses the built-in Java menu or a persisted, user-edited XML menu; the XML file is never overwritten. It lists seven proposed independent forks and a DroidCommand-AI shortcut for VictorTasker.

## Current implementation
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

## Incomplete
- Seven forks were not accessible at time of development; no live release APK can be tested yet.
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
