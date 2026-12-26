# VictorSuite System App module (optional)

This folder builds an optional root module that installs VictorSuite
(`com.termux`) as a privileged system app under `/system/priv-app/VictorSuite`.
It works with **Magisk**, **KernelSU** and **APatch**, which all use the Magisk
module format.

## Optional, standalone guarantee

VictorSuite runs completely on its own as a normal installed app. This module is
never required, and nothing in the app depends on root or on this module. The
module only changes where the APK lives (the system partition) and lets Android
grant the privileged permissions listed below.

## What is in the module

| Path | Purpose |
| --- | --- |
| `module.prop` | Module id `victorsuite_sysapp`. CI stamps `version` and `versionCode` from `app/build.gradle`. |
| `customize.sh` | Install checks: root manager, Android 6.0+ (API 23), APK present, device ABI present in the APK, warning about an existing `com.termux` install, file permissions. |
| `META-INF/com/google/android/update-binary` | Standard Magisk installer entry point (Magisk module template, GPL-3.0). KernelSU and APatch use their own installer and read `customize.sh` directly. |
| `META-INF/com/google/android/updater-script` | `#MAGISK`, required by the Magisk installer. |
| `system/priv-app/VictorSuite/` | Empty placeholder in git. The packaging script puts the built APK here as `VictorSuite.apk`. APKs are never committed. |
| `system/etc/permissions/privapp-permissions-com.termux.xml` | Allowlist for the privileged permissions VictorSuite requests: `DUMP`, `MOUNT_UNMOUNT_FILESYSTEMS`, `PACKAGE_USAGE_STATS`, `READ_LOGS`, `READ_PRIVILEGED_PHONE_STATE`, `WRITE_SECURE_SETTINGS`. |

## Building the zip

```bash
scripts/build-root-module.sh --apk <VictorSuite.apk> --out <VictorSuite-sysapp.zip> \
  [--version-name <name>] [--version-code <code>] [--signing <label>]
```

The script writes the zip and `<zip>.sha256`, and adds `SIGNING.txt` inside the
zip with the signing label and the APK SHA-256. The **Root module** GitHub Actions
workflow (`.github/workflows/root-module.yml`) does this and uploads the zip as a
CI artifact. It never publishes a GitHub Release.

## Signing and upgrades

Android only lets an installed `com.termux` be replaced by an APK signed with the
**same certificate**.

- If VictorSuite is already installed as a normal app, the APK inside the module
  must be signed with the same key as that install. A release-signed module over a
  debug-signed install (or the reverse), or over official Termux, will not match.
- If the signatures differ, back up VictorSuite first, uninstall the user app, then
  flash the module. Uninstalling deletes the app's data.
- `SIGNING.txt` in the zip says whether the bundled APK is release-signed or
  debug-signed.

## Install

1. Download the module zip from the CI run artifacts and check it against the `.sha256` file.
2. In the Magisk, KernelSU or APatch manager, install the zip from storage.
3. Reboot.

## Uninstall

Disable or remove **VictorSuite System App** in the root manager and reboot. The
system copy is removed with the module. If you had updated it from a user install,
remove that update in Android's app settings as well.

## License

VictorSuite is licensed under the GNU General Public License v3.0 (see
`LICENSE.md`). This module is part of VictorSuite and is covered by the same
license. The `update-binary` entry point follows the standard Magisk module
installer interface (Magisk, GPL-3.0).
