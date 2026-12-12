# termux-api-lib

Vendored copy of the Termux:API app, built as a library so it runs inside the VictorSuite APK
(`applicationId` `com.termux`) instead of as the separate `com.termux.api` app.

- Upstream: https://github.com/termux/termux-api (via the Victorious93/VictorAPI fork)
- Previous pin: `v0.53.0` / `6c8eaa223bcc387e6b28146d340acb20712aa3e7`
- Current pin: Victorious93/VictorAPI `master` tip `7f2b91e8af23035138cb4fdf00de305259601824` (2026-11-30)
- License: GPLv3 (upstream states GPLv3 in its README; the upstream tree has no LICENSE file)

## What differs from upstream

Every change is marked `// VictorSuite add {@ ... // @}` or `// VictorSuite modify {@ ... // @}`, except
the items below that are files removed or added as a whole.

- Removed: `TermuxAPIMainActivity`, the whole `settings` package, `TermuxAPIApplication`, the launcher
  alias, and the matching layouts, menu, preference XML and launcher icons. VictorSuite Settings is the UI.
- Added: `TermuxApiEmbed` (on/off switch, off by default).
- `AndroidManifest.xml`: rewritten. Every component is `android:enabled="false"`; `TermuxApiEmbed`
  enables them at runtime. `ReportActivity` entries are left to the app manifest. The
  `LocationAPI$LocationService` added in VictorAPI `255bc40` is declared the same way
  (`android:enabled="false"`, `android:exported="false"`).
- `KeystoreAPI` hides and refuses aliases that start with `victorpc.` (My PC pairing keys,
  `docs/specs/VICTORPC_PAIRING.md` section 4). The rule is in the added `apis/KeystoreAliasGuard.java`.
- `SocketListener` and `TermuxApiReceiver` refuse requests while the setting is off.
- The `termux-api` shell helper (separate MIT package) is retargeted to
  `com.termux/com.termux.api.TermuxApiReceiver` so commands reach this embed, not a
  standalone `com.termux.api` APK. See `app/src/main/cpp/termux-api-helper/UPSTREAM.md`.

Class names stay `com.termux.api.*` so the bundled helper keeps working.

## Commits taken (`6c8eaa22`..`7f2b91e8`, 15 total)

Source changes applied to this module:

- `760c177` Changed: Bump termux-shared to `8aca6dbbf4`. VictorSuite already depends on the in-tree
  `:termux-shared` module rather than the Maven artifact, so no coordinate change was made. The
  Java sources compile against the in-tree module.
- `0a74284` Fixed(DialogAPI): Do not attempt to return a result again if activity orientation changes
  while `termux-dialog` is showing.
- `224d5eb` Fixed(MicRecorderAPI): Catch all exceptions when starting recording.
- `44dff89` Fixed(MicRecorderAPI): Do not append a null or empty message/error.
- `36dd27d` Changed: Extract `ResultReturner.isPathInTermuxAppDataDirectory()`.
- `c4dee53` Fixed: Do not show a `Connection refused` notification if the API server process was
  killed before it could receive the result. Adds `ProcessUtils`.
- `255bc40` Fixed(LocationAPI)!: Add `LocationService`, wait with `CountDownLatch` instead of
  `Thread.sleep()`, and fix `updates`/`once`.
- `ee29d43` Fixed(LocationAPI): Ask the user for “Allow all the time” location permission on
  Android 11+. Uses existing `ACCESS_BACKGROUND_LOCATION` / fine / coarse permissions; no new
  manifest permission was added.
- `3676676` Fixed: Add the missing `_EXTRA` suffix on extra field names introduced in `c4dee53`.
- `fc26ce1` Fixed: Throw a dedicated exception and show a notification for repeat
  `ResultReturner.returnData()` calls.
- `62f9628` Fixed: Read `api_server_starttime` as a `long` instead of an `int`.

CI-only commits in the same range (not vendored; VictorSuite uses its own workflows):

- `e6b6f98` Use JDK 17 in upstream GitHub Actions.
- `cefb506` Do not use an inline GitHub context reference in shell code.
- `1c1c32f` Make GitHub Action workflow permissions strict.
- `7f2b91e` Update to `actions/checkout@v7` and `actions/upload-artifact@v7`.

## Conflicts resolved

The only source conflict with VictorSuite local changes was `TermuxApiReceiver.onReceive`:

- Kept the VictorSuite disable of `TermuxAPIApplication.setLogConfig` (that class is not in this
  library).
- Kept the early return when `TermuxApiEmbed` is off, including the message written back through
  `ResultReturner`.
- Took the upstream error-notification path from `c4dee53` onward (richer header via
  `ResultReturner.getApiMethodLabel` / `getApiServerLabel`, markdown stack trace).

`SocketListener` (embed-off guard), `TermuxApiEmbed`, and the helper broadcast rewrite were
unchanged by this upstream range and were left as they were.

## Manifest permission changes

None. The update adds `LocationAPI$LocationService` only. Location still uses the permissions
already declared (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`).

## Updating

Re-copy `app/src/main/java/com/termux/api` and `app/src/main/res` from the new upstream tag, then redo the
changes above (search for `VictorSuite`). Update the pin and the commit list in this file.

The `termux-api` shell helper (MIT, https://github.com/termux/termux-api-package) is not vendored
in this module.
