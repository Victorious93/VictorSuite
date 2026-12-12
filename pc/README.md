# pc/ - Ubuntu PC helpers for VictorSuite "My PC"

`victor-pc-setup.sh` is a small, idempotent Ubuntu 24.04 (22.04 best effort) helper with `--dry-run`.

It does two optional things, both off by default (`--pair` is described below). `--scrcpy` installs [scrcpy](https://github.com/Genymobile/scrcpy) (Apache-2.0,
Genymobile) so the PC can mirror and control the phone over wireless ADB on Wi-Fi or Tailscale.
**A run without `--scrcpy` installs nothing.**

```sh
./pc/victor-pc-setup.sh --help
./pc/victor-pc-setup.sh --scrcpy --dry-run
./pc/victor-pc-setup.sh --scrcpy
./pc/victor-pc-setup.sh --status
```

- Default method: the official Genymobile static release, pinned to one version, installed under
  `~/.local` (no root). The tarball's SHA-256 is pinned in the script; the release GPG signature is
  also checked when `gpg` is available. Nothing is vendored in this repository.
- `--scrcpy-method apt`: the Ubuntu package (needs sudo; Genymobile calls it obsolete).
- To move to a newer scrcpy, change `SCRCPY_VERSION` and `SCRCPY_SHA256` together, using the checksum
  Genymobile publishes in `doc/linux.md` and `SHA256SUMS.txt` for that tag.

`victorpc-pair.py` is the one-shot enrollment listener from
[`docs/specs/VICTORPC_PAIRING.md`](../docs/specs/VICTORPC_PAIRING.md) section 3 (Python 3 stdlib only).
Secrets come from the environment (`VICTORPC_TOKEN`, `VICTORPC_MANUAL_KEY`), never argv. It binds only
the `--bind` IPs (wildcards refused), exits on first success, 3 bad MACs or expiry, and writes one
`restrict,pty ... victorpc:<dev>:<app>` line to `authorized_keys`.
Tests: `python3 -m unittest discover -s tests/pc -p 'test_*.py' -v` (reproduces the spec 3.1 vectors).

### `--pair`

```sh
sudo apt install openssh-server qrencode   # qrencode is optional
./pc/victor-pc-setup.sh --pair             # --pair-host IP, --pair-port, --ssh-port if needed
```

Shows the QR (spec 2) and manual code (spec 2.1) and waits up to 10 minutes on this PC's LAN and
Tailscale IPv4 addresses (public and wildcard addresses are refused). The token and manual key are
generated inside `victorpc-pair.py` and never passed on a command line. `~/victorpc-pair.png` is
removed when pairing ends (not if the process is killed with `SIGKILL`). The profile id is kept in
`~/.config/victorpc/id`. It installs nothing, opens no firewall port and does not change the sshd
configuration, so **password login stays as it was**. The phone side (scanner and client) is not
built yet, so this has only been exercised against a test client over loopback.

### `--unpair`

```sh
./pc/victor-pc-setup.sh --unpair 'victorpc:*:victorsuite' --dry-run   # list, change nothing
./pc/victor-pc-setup.sh --unpair 'victorpc:*:victorsuite'
```

Removes the lines `--pair` added to `~/.ssh/authorized_keys` whose `victorpc:<dev>:<app>` comment matches.
The pattern must start with `victorpc:`; all other lines are left as they are. It does not close
SSH sessions that are already open.

SSH hardening, Tailscale install, Waydroid and uninstall are part of the wider plan in
[`docs/REMOTE_PC_PLAN.md`](../docs/REMOTE_PC_PLAN.md) and are not implemented here.

Security: wireless ADB plus scrcpy gives the PC screen access and input control of the phone. Use it
only on a trusted LAN or Tailscale and never expose ADB to the internet.

Tests: `bash tests/pc/test_victor_pc_setup.sh` (no network, no sudo; the install flow runs against a
local fixture).
