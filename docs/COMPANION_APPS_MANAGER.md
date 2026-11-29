# VictorSuite Companion Apps manager

The left drawer's **Companion Apps** entry opens the owner-release manager. The entry is injected into the actual drawer list regardless of whether VictorSuite uses the built-in Java menu or a persisted, user-edited XML menu; the XML file is never overwritten. It lists seven proposed independent forks and a DroidCommand-AI shortcut for VictorTasker.

## Current implementation
- Queries GitHub published releases only for the owner's exact Victorious93 repositories.
- Defaults to stable (non-draft, non-prerelease) GitHub releases; the explicit **Include prereleases and nightly builds** checkbox opts into prereleases. Changing it invalidates previous selections and prompts a fresh release check.
- The **Check all companion releases** action queues the existing per-companion checks; it never downloads or installs anything automatically.
- Rejects assets without GitHub SHA-256 digest, valid HTTPS release URL, declared byte count, and compatible APK ABI.
- Downloads off the UI thread and verifies SHA-256, byte count, package ID, and signer. Existing app updates must preserve the installed certificate; shared-user plugins must match VictorSuite signing.
- Saves verified APKs privately and hands off to Android's normal interactive installer through a scoped FileProvider.
- Installed companions, including signature-incompatible ones, expose **Uninstall via Android** with an explanatory dialog followed by the OS's own removal confirmation; no silent uninstall.
- Displays installed companion and signing status. Missing forks/releases are not fabricated.

## Incomplete
- Seven forks were not accessible at time of development; no live release APK can be tested yet.
- Durable background queue, progress, resuming, update-all, channels, pinned first-install certificate, and rich UI remain future work.
- Downloaded assets without GitHub's digest are deliberately rejected.
- APKs with multiple required splits are not supported.
- VictorAPI should remain conditional while VictorSuite's existing embedded API implementation is audited.
- CI, emulator, and physical-device checks still required.
