# BusyBox (optional, not yet bundled)

Pins and config for the optional modern BusyBox described in
[docs/TERMINAL_ASSISTANT_BUSYBOX_PLAN.md](../../docs/TERMINAL_ASSISTANT_BUSYBOX_PLAN.md) (item B, phase 4).

**Status: build only.** No BusyBox binary from here is bundled in the APK, installed, or exposed in the UI. This is
separate from the older `ztbusybox` helper that already ships (plan Q9).

| File | Purpose |
|---|---|
| `SOURCE` | Pinned upstream version, URL and SHA-256 of the source tarball (BusyBox **1.36.1**, GPL-2.0-only) |
| `busybox.config` | The exact `.config` used. No patches are applied: build differences are expressed in this config only |
| `../../scripts/busybox/build.sh` | Fail-closed build (see below) |
| `../../scripts/busybox/SHA256SUMS` | Expected SHA-256 of each built binary; the build fails if the result differs |

## Choices made (plan defaults, not yet confirmed by the owner)

Q4.A pin 1.36.1. Q8.A publish the exact source, config and patches. Q10.A arm64-v8a first.

## How it is built

`scripts/busybox/build.sh --ndk <android-ndk-r29>` (Linux x86_64 NDK, revision must equal `ndkVersion` in
`gradle.properties`). It verifies the tarball against `SOURCE`, checks that `busybox.config` is already self-consistent
(`make oldconfig` must not change it), builds a **static** arm64 binary with API level 21 headers, strips it, and compares
the SHA-256 with `SHA256SUMS`.

Config deviations from BusyBox's `defconfig`, and why (all are needed because bionic lacks them or conflicts):

- `CONFIG_STATIC=y`, `CONFIG_EXTRA_LDFLAGS="-Wl,--allow-multiple-definition"`: BusyBox's `libbb/missing_syscalls.c`
  defines `getsid`, `adjtimex`, `sethostname`, `strchrnul`, which static bionic also defines.
- `CONFIG_EXTRA_CFLAGS="-DBB_GLOBAL_CONST= -fno-strict-aliasing"`: with clang, BusyBox's `const` `ptr_to_globals`
  trick is miscompiled and `awk` crashes on start (observed under qemu with the default flags; fixed by these flags).
- Applets disabled because they do not compile against bionic headers: `init`/`halt`/`poweroff`/`reboot`, `su`, `mount`,
  `ifconfig`/`route`/`arp`/`netstat`/`ifenslave`, `ntpd`, `nslookup`, `tc`, `hostname`, `syslogd`/`logger`/`logread`,
  `hush`, `ipcs`/`ipcrm`, `mdev`, `swapon`/`swapoff`, `loadfont`/`setfont`, `conspy`, `seedrng`, `ether-wake`,
  `hostid`, `logname`, `sync`, `adjtimex`, `runlevel`, utmp/wtmp support, `udhcpc6`, and the minix fsck/mkfs tools.
  355 applets remain. Anyone relying on one of the disabled applets needs it re-evaluated.

## What has and has not been checked

- Checked (2026-12-10): two clean builds in different output directories gave identical binaries on one machine;
  the binary links statically and its applets pass a basic smoke test under `qemu-aarch64-static`
  (Linux user-mode emulation, **not Android**).
- **Not checked:** running on a real Android device or under Android's SELinux; behaviour as root; the
  `Magisk`/system-wide cases; reproducibility across different host machines (CI's first run is that check);
  the upstream GPG signature of the tarball.

## GPL-2.0-only obligations still open before any binary ships

1. Publish the exact source tarball (or a valid written offer) alongside any APK or release that contains the binary.
   This repo pins the tarball by hash and downloads it from busybox.net; it does not vendor the tarball.
2. Ship a copy of the GPL-2.0 text with the install, add BusyBox to `THIRD_PARTY_NOTICES.md` and the About screen
   (version, URL, where to get source and `busybox.config`) at the phase that bundles it.
