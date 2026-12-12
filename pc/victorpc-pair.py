#!/usr/bin/env python3
"""One-shot victorpc v1 enrollment listener (docs/specs/VICTORPC_PAIRING.md section 3).

Python 3 standard library only. Secrets are read from the environment, never argv:
  VICTORPC_TOKEN       QR token, base64url of 16 bytes (the `t` value)
  VICTORPC_MANUAL_KEY  manual-code key, 10 base32 chars (optional)

With --offer (used by victor-pc-setup.sh --pair) it instead generates the token,
manual key and profile id itself, prints the QR payload / manual code (spec
sections 2 and 2.1), and then listens. Nothing secret crosses argv.

It binds only the addresses given with --bind (never 0.0.0.0 / ::), handles one
request line at a time, and exits on the first success, after 3 failed MACs, or
at --expires. On success it appends one line to ~user/.ssh/authorized_keys.
"""
import argparse
import base64
import binascii
import fnmatch
import hashlib
import hmac
import ipaddress
import json
import os
import re
import secrets
import select
import signal
import socket
import struct
import subprocess
import sys
import tempfile
import time
import urllib.parse

MAX_LINE = 8192
MAX_BAD_MACS = 3
CONN_TIMEOUT = 10.0
APPS = ("victorsuite", "filemanager", "droidcommand")
PUB_TYPES = ("ecdsa-sha2-nistp256", "ssh-ed25519")
# The spec 3.1 example ids/keys contain the digit 9, which is not RFC 4648 base32,
# so accept [A-Z0-9] to reproduce the frozen test vector.
B32 = re.compile(r"^[A-Z0-9]+$")
B64URL = re.compile(r"^[A-Za-z0-9_-]+$")
USER_RE = re.compile(r"^[a-z_][a-z0-9_-]{0,31}$")
BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
OFFER_TTL = 600
# --offer only listens on addresses a phone can reach without the internet (LAN, tailnet, ULA).
OFFER_NETS = tuple(ipaddress.ip_network(n) for n in
                   ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "100.64.0.0/10", "fc00::/7"))
HOST_KEY_TYPES = PUB_TYPES + ("ssh-rsa",)


def b64url(data):
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def b64url_decode(text):
    if not B64URL.match(text):
        raise ValueError("not base64url")
    return base64.urlsafe_b64decode(text + "=" * (-len(text) % 4))


def normalize_manual_key(text):
    """Spec 2.1: uppercase, drop '-' and spaces, map 0->O, 1->I, 8->B."""
    t = text.upper().replace("-", "").replace(" ", "")
    return t.translate(str.maketrans("018", "OIB"))


def hmac_b64url(key, message):
    return b64url(hmac.new(key, message.encode("ascii"), hashlib.sha256).digest())


def _read_string(blob, off):
    if off + 4 > len(blob):
        raise ValueError("truncated")
    (n,) = struct.unpack(">I", blob[off:off + 4])
    off += 4
    if off + n > len(blob):
        raise ValueError("truncated")
    return blob[off:off + n], off + n


def parse_pub(pub):
    """Validate `<type> <base64 blob>` (no comment). Returns (type, blob)."""
    parts = pub.split(" ")
    if len(parts) != 2 or parts[0] not in PUB_TYPES:
        raise ValueError("bad key type or shape")
    try:
        blob = base64.b64decode(parts[1], validate=True)
    except (binascii.Error, ValueError):
        raise ValueError("bad base64")
    name, off = _read_string(blob, 0)
    if name.decode("ascii", "replace") != parts[0]:
        raise ValueError("blob type mismatch")
    if parts[0] == "ssh-ed25519":
        key, off = _read_string(blob, off)
        if len(key) != 32:
            raise ValueError("bad ed25519 key")
    else:
        curve, off = _read_string(blob, off)
        point, off = _read_string(blob, off)
        if curve != b"nistp256" or len(point) != 65 or point[0] != 4:
            raise ValueError("bad ecdsa key")
    if off != len(blob):
        raise ValueError("trailing bytes")
    return parts[0], blob


def host_key_form(key_type, blob):
    digest = base64.b64encode(hashlib.sha256(blob).digest()).decode("ascii").rstrip("=")
    return "%s:SHA256:%s" % (key_type, digest)


def request_transcript(id_, dev, app, pub, nc):
    return "victorpc-v1|c|%s|%s|%s|%s|%s" % (id_, dev, app, pub, nc)


def response_transcript(id_, nc, fp, hk):
    return "victorpc-v1|s|%s|%s|%s|%s" % (id_, nc, fp, hk)


def _clean_field(value, name):
    if not isinstance(value, str) or not value or any(c in value for c in "|\r\n"):
        raise ValueError("bad " + name)
    return value


def validate_request(req, profile_id):
    """Return (dev, app, pub, nc, mac) or raise ValueError (-> bad_request)."""
    if not isinstance(req, dict) or req.get("v") != 1 or req.get("id") != profile_id:
        raise ValueError("bad v/id")
    dev = _clean_field(req.get("dev"), "dev")
    app = _clean_field(req.get("app"), "app")
    pub = _clean_field(req.get("pub"), "pub")
    nc = _clean_field(req.get("nc"), "nc")
    mac = _clean_field(req.get("mac"), "mac")
    if len(dev) != 16 or not B32.match(dev) or app not in APPS:
        raise ValueError("bad dev/app")
    if len(b64url_decode(nc)) != 16:
        raise ValueError("bad nc")
    parse_pub(pub)
    return dev, app, pub, nc, mac


def authorized_keys_line(pub, dev, app, container_ip=None):
    opts = "restrict,pty"
    if container_ip:
        opts += ',port-forwarding,permitopen="%s:5555",permitopen="%s:7007"' % (
            container_ip, container_ip)
    return "%s %s victorpc:%s:%s" % (opts, pub, dev, app)


def install_key(home, line, comment, owner=None):
    """Append `line` to authorized_keys, replacing any line ending with `comment`."""
    ssh_dir = os.path.join(home, ".ssh")
    os.makedirs(ssh_dir, mode=0o700, exist_ok=True)
    path = os.path.join(ssh_dir, "authorized_keys")
    existing = []
    if os.path.exists(path):
        with open(path, "r", encoding="utf-8") as f:
            existing = f.read().splitlines()
    kept = [l for l in existing if l.split(" ")[-1] != comment]
    kept.append(line)
    fd, tmp = tempfile.mkstemp(dir=ssh_dir, prefix=".authorized_keys.")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write("\n".join(kept) + "\n")
        os.chmod(tmp, 0o600)
        if owner is not None and os.geteuid() == 0:
            os.chown(tmp, owner[0], owner[1])
            os.chown(ssh_dir, owner[0], owner[1])
        os.replace(tmp, path)
    except BaseException:
        if os.path.exists(tmp):
            os.unlink(tmp)
        raise


def remove_keys(home, pattern, dry_run=False):
    """Remove the paired-key lines whose comment matches the glob `pattern`; returns those comments.

    Only comments starting with `victorpc:` can match, so keys added any other way stay. Every
    other line is kept byte for byte.
    """
    if not pattern.startswith("victorpc:"):
        raise ValueError("the pattern must start with 'victorpc:'")
    path = os.path.realpath(os.path.join(home, ".ssh", "authorized_keys"))
    try:
        with open(path, "rb") as f:
            lines = f.read().splitlines(keepends=True)
    except FileNotFoundError:
        return []
    kept, removed = [], []
    for line in lines:
        fields = line.split()
        comment = fields[-1].decode("utf-8", "replace") if fields else ""
        if (comment.startswith("victorpc:") and not fields[0].startswith(b"#")
                and fnmatch.fnmatchcase(comment, pattern)):
            removed.append(comment)
        else:
            kept.append(line)
    if removed and not dry_run:
        st = os.stat(path)
        fd, tmp = tempfile.mkstemp(dir=os.path.dirname(path), prefix=".authorized_keys.")
        try:
            with os.fdopen(fd, "wb") as f:
                f.write(b"".join(kept))
            os.chmod(tmp, 0o600)
            if os.geteuid() == 0:
                os.chown(tmp, st.st_uid, st.st_gid)
            os.replace(tmp, path)
        except BaseException:
            if os.path.exists(tmp):
                os.unlink(tmp)
            raise
    return removed


class Pairing:
    def __init__(self, profile_id, token, manual_key, host_keys, expires,
                 install, clock=time.time):
        self.id = profile_id
        self.keys = [k for k in (token, manual_key) if k]
        self.host_keys = host_keys  # already ';'-joined
        self.expires = expires
        self.install = install  # callable(pub, dev, app)
        self.clock = clock
        self.bad_macs = 0
        self.used = False

    @property
    def done(self):
        return self.used or self.bad_macs >= MAX_BAD_MACS or self.clock() >= self.expires

    def handle(self, line):
        """Process one request line (bytes). Returns the reply dict."""
        if self.used:
            return {"v": 1, "ok": False, "err": "used"}
        if self.bad_macs >= MAX_BAD_MACS:
            return {"v": 1, "ok": False, "err": "too_many_attempts"}
        if self.clock() >= self.expires:
            return {"v": 1, "ok": False, "err": "expired"}
        try:
            req = json.loads(line.decode("utf-8"))
            dev, app, pub, nc, mac = validate_request(req, self.id)
        except (ValueError, UnicodeDecodeError):
            return {"v": 1, "ok": False, "err": "bad_request"}
        c = request_transcript(self.id, dev, app, pub, nc)
        matched = None
        for key in self.keys:  # no early exit: constant work per key
            if hmac.compare_digest(hmac_b64url(key, c), mac) and matched is None:
                matched = key
        if matched is None:
            self.bad_macs += 1
            return {"v": 1, "ok": False,
                    "err": "too_many_attempts" if self.bad_macs >= MAX_BAD_MACS else "bad_mac"}
        try:
            self.install(pub, dev, app)
        except Exception:
            return {"v": 1, "ok": False, "err": "internal"}
        self.used = True
        ktype, blob = parse_pub(pub)
        s = response_transcript(self.id, nc, host_key_form(ktype, blob), self.host_keys)
        return {"v": 1, "ok": True, "hk": self.host_keys, "mac": hmac_b64url(matched, s)}


def read_line(conn):
    conn.settimeout(CONN_TIMEOUT)
    buf = b""
    while b"\n" not in buf:
        chunk = conn.recv(1024)
        if not chunk:
            break
        buf += chunk
        if len(buf) > MAX_LINE:
            return None
    line = buf.split(b"\n", 1)[0]
    return line if 0 < len(line) <= MAX_LINE else None


def serve(pairing, listeners, log=lambda m: None):
    """Serve until the pairing is done. Returns True on a successful enrollment."""
    try:
        while not pairing.done:
            remaining = max(0.0, pairing.expires - pairing.clock())
            ready, _, _ = select.select(listeners, [], [], min(1.0, remaining))
            for ls in ready:
                conn, addr = ls.accept()
                with conn:
                    try:
                        line = read_line(conn)
                        reply = ({"v": 1, "ok": False, "err": "bad_request"} if line is None
                                 else pairing.handle(line))
                        conn.sendall((json.dumps(reply, separators=(",", ":")) + "\n").encode())
                        log("%s -> %s" % (addr[0], reply.get("err", "ok")))
                    except (OSError, socket.timeout):
                        pass
                if pairing.done:
                    break
    finally:
        for ls in listeners:
            ls.close()
    return pairing.used


def random_base32(length):
    return "".join(secrets.choice(BASE32_ALPHABET) for _ in range(length))


def load_profile_id(home, owner=None):
    """Return the persisted 12-char profile id, creating it on first use (spec 1)."""
    directory = os.path.join(home, ".config", "victorpc")
    path = os.path.join(directory, "id")
    try:
        with open(path, "r", encoding="ascii") as f:
            value = f.read().strip()
    except FileNotFoundError:
        value = random_base32(12)
        os.makedirs(directory, mode=0o700, exist_ok=True)
        with os.fdopen(os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "w") as f:
            f.write(value + "\n")
        if owner is not None and os.geteuid() == 0:
            os.chown(directory, owner[0], owner[1])
            os.chown(path, owner[0], owner[1])
        return value
    if len(value) != 12 or not B32.match(value):
        raise ValueError("bad profile id in %s; delete it to create a new one" % path)
    return value


def read_host_key(path):
    """`<type> <base64> [comment]` (an sshd *.pub file) -> host-key form (spec 1)."""
    with open(path, "r", encoding="utf-8") as f:
        parts = f.read().split()
    if len(parts) < 2 or parts[0] not in HOST_KEY_TYPES:
        raise ValueError("unsupported host key file: " + path)
    blob = base64.b64decode(parts[1], validate=True)
    name, _ = _read_string(blob, 0)
    if name.decode("ascii", "replace") != parts[0]:
        raise ValueError("host key type mismatch: " + path)
    return host_key_form(parts[0], blob)


def check_offer_host(text, allow_loopback=False):
    ip = ipaddress.ip_address(text)
    if allow_loopback and ip.is_loopback:
        return
    if not any(ip.version == net.version and ip in net for net in OFFER_NETS):
        raise ValueError("%s is not a LAN or Tailscale address" % text)


def display_name(text):
    name = "".join(c for c in text if c.isprintable()).strip()[:64]
    return name or "ubuntu"


def build_uri(profile_id, name, user, hosts, ssh_port, host_keys, pair_port, token,
              expires, caps=()):
    """The victorpc://pair QR payload (spec 2). `host_keys` is already ';'-joined."""
    params = [("v", "1"), ("id", profile_id), ("n", name), ("u", user),
              ("h", ",".join("[%s]" % h if ":" in h else h for h in hosts)),
              ("p", str(ssh_port)), ("hk", host_keys), ("pp", str(pair_port)),
              ("t", b64url(token)), ("x", str(expires))]
    if caps:
        params.append(("cap", ",".join(caps)))
    # "+" must travel as %2B (spec 2); quote() encodes it because it is not in `safe`.
    return "victorpc://pair?" + "&".join(
        "%s=%s" % (k, urllib.parse.quote(v, safe=":/,;[]")) for k, v in params)


def group4(text):
    return "-".join(text[i:i + 4] for i in range(0, len(text), 4))


def manual_block(profile_id, manual, host_keys, hosts, port, expires):
    listening = ", ".join(("[%s]:%d" if ":" in h else "%s:%d") % (h, port) for h in hosts)
    lines = ["Pairing code:  %s / %s" % (group4(profile_id), group4(manual))]
    lines += ["Host key:      " + hk for hk in host_keys.split(";")]
    lines.append("Listening on:  %s  (expires %s)"
                 % (listening, time.strftime("%H:%M %Z", time.localtime(expires))))
    return "\n".join(lines)


def show_qr(uri, png_path, out):
    """Terminal + PNG QR via qrencode (URI on stdin, never argv). False if unavailable."""
    data = uri.encode("utf-8")
    try:
        term = subprocess.run(["qrencode", "-t", "ansiutf8"], input=data,
                              stdout=subprocess.PIPE, check=True).stdout
    except (OSError, subprocess.CalledProcessError):
        return False
    out.write(term.decode("utf-8", "replace"))
    if png_path:
        # Create 0600 first so the token is never world-readable, then let qrencode overwrite.
        os.close(os.open(png_path, os.O_WRONLY | os.O_CREAT, 0o600))
        os.chmod(png_path, 0o600)
        try:
            subprocess.run(["qrencode", "-o", png_path], input=data, check=True)
            out.write("QR image:      %s (removed when pairing ends)\n" % png_path)
        except (OSError, subprocess.CalledProcessError):
            os.unlink(png_path)
    return True


def open_listeners(binds, port):
    out = []
    for text in binds:
        ip = ipaddress.ip_address(text)
        if ip.is_unspecified:
            raise SystemExit("refusing to bind a wildcard address")
        s = socket.socket(socket.AF_INET6 if ip.version == 6 else socket.AF_INET,
                          socket.SOCK_STREAM)
        s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        s.bind((text, port))
        s.listen(4)
        out.append(s)
    return out


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--id", help="profile id (12 base32 chars); --offer persists one")
    p.add_argument("--user", required=True, help="login user whose authorized_keys is updated")
    p.add_argument("--home", help="override the user's home (tests)")
    p.add_argument("--host-keys", help="host key list, ';'-joined (spec 1); not with --offer")
    p.add_argument("--bind", action="append", help="specific IP; repeatable (required to pair)")
    p.add_argument("--unpair", metavar="GLOB", help="remove paired keys, e.g. victorpc:*:<app>")
    p.add_argument("--dry-run", action="store_true", help="--unpair: only list what would go")
    p.add_argument("--port", type=int, default=47022)
    p.add_argument("--expires", type=int, help="Unix epoch seconds (default with --offer: now+600)")
    p.add_argument("--offer", action="store_true",
                   help="generate the secrets, print the QR/manual code, then listen")
    p.add_argument("--host-key-file", action="append", default=[],
                   help="--offer: sshd public host key file; repeatable")
    p.add_argument("--name", default="", help="--offer: display name (default: hostname)")
    p.add_argument("--ssh-port", type=int, default=22, help="--offer: sshd port")
    p.add_argument("--cap", action="append", default=[], choices=("sftp",), help="--offer")
    p.add_argument("--qr-png", help="--offer: also write the QR here; removed on exit")
    p.add_argument("--allow-loopback", action="store_true", help=argparse.SUPPRESS)
    p.add_argument("--container-ip", help="Waydroid/AVD IP; adds permitopen for 5555/7007")
    a = p.parse_args(argv)

    if a.id is not None and not (len(a.id) == 12 and B32.match(a.id)):
        p.error("bad --id")
    if not USER_RE.match(a.user):
        p.error("bad --user")
    if not 1024 <= a.port <= 65535:
        p.error("--port must be 1024-65535")

    owner = None
    home = a.home
    if home is None:
        import pwd
        pw = pwd.getpwnam(a.user)
        home, owner = pw.pw_dir, (pw.pw_uid, pw.pw_gid)

    if a.unpair is not None:
        try:
            removed = remove_keys(home, a.unpair, a.dry_run)
        except ValueError as e:
            p.error(str(e))
        except OSError as e:
            print("ERROR: cannot update authorized_keys: %s" % e, file=sys.stderr)
            return 1
        for comment in removed:
            print(("would remove " if a.dry_run else "removed ") + comment)
        if not removed:
            print("No paired key matches %s; nothing changed." % a.unpair)
        return 0
    if not a.bind:
        p.error("--bind is required")

    if a.offer:
        if a.host_keys or not a.host_key_file or not 1 <= a.ssh_port <= 65535:
            p.error("--offer needs --host-key-file (not --host-keys) and a valid --ssh-port")
        if len(a.bind) > 8:
            p.error("at most 8 --bind addresses")
        try:
            for host in a.bind:
                check_offer_host(host, a.allow_loopback)
            a.host_keys = ";".join(read_host_key(f) for f in a.host_key_file)
            a.id = a.id or load_profile_id(home, owner)
        except (OSError, ValueError) as e:
            p.error(str(e))
        a.expires = a.expires or int(time.time()) + OFFER_TTL
        token = secrets.token_bytes(16)
        manual_text = random_base32(10)
        manual = manual_text.encode("ascii")
    else:
        if not a.id or not a.host_keys or a.expires is None:
            p.error("--id, --host-keys and --expires are required without --offer")
        token = os.environ.get("VICTORPC_TOKEN")
        manual = os.environ.get("VICTORPC_MANUAL_KEY")
        if token:
            if len(b64url_decode(token)) != 16:
                p.error("VICTORPC_TOKEN must decode to 16 bytes")
            token = b64url_decode(token)
        if manual:
            manual = normalize_manual_key(manual)
            if len(manual) != 10 or not B32.match(manual):
                p.error("VICTORPC_MANUAL_KEY must be 10 base32 chars")
            manual = manual.encode("ascii")
        if not token and not manual:
            p.error("set VICTORPC_TOKEN and/or VICTORPC_MANUAL_KEY")
    for hk in a.host_keys.split(";"):
        if not re.match(r"^[a-z0-9-]+:SHA256:[A-Za-z0-9+/]{43}$", hk):
            p.error("bad host key form: " + hk)

    def install(pub, dev, app):
        comment = "victorpc:%s:%s" % (dev, app)
        install_key(home, authorized_keys_line(pub, dev, app, a.container_ip), comment, owner)

    pairing = Pairing(a.id, token, manual, a.host_keys, a.expires, install)
    try:
        listeners = open_listeners(a.bind, a.port)
    except OSError as e:
        print("ERROR: cannot listen on port %d: %s" % (a.port, e), file=sys.stderr)
        return 1

    if a.offer:
        # Ctrl+C already unwinds; make SIGTERM/SIGHUP unwind too so the PNG is removed.
        for sig in (signal.SIGTERM, signal.SIGHUP):
            signal.signal(sig, lambda *_: sys.exit(1))
    try:
        if a.offer:
            uri = build_uri(a.id, display_name(a.name or socket.gethostname()), a.user, a.bind,
                            a.ssh_port, a.host_keys, a.port, token, a.expires, a.cap)
            if not show_qr(uri, a.qr_png, sys.stdout):
                print("qrencode is not available, so no QR code is shown. Payload (treat it like "
                      "a password until it expires):\n" + uri)
            print(manual_block(a.id, manual_text, a.host_keys, a.bind, a.port, a.expires))
            sys.stdout.flush()
        ok = serve(pairing, listeners, log=lambda m: print(m, file=sys.stderr))
    except KeyboardInterrupt:
        ok = False
    finally:
        if a.offer and a.qr_png:
            try:
                os.unlink(a.qr_png)
            except FileNotFoundError:
                pass
    if a.offer:
        print("Paired: key added to %s/.ssh/authorized_keys." % home if ok
              else "Pairing did not complete; no key was added.")
    return 0 if ok else 1

if __name__ == "__main__":
    sys.exit(main())
