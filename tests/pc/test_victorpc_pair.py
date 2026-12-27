"""Tests for pc/victorpc-pair.py against the spec 3.1 test vector (temp dirs only, loopback)."""
import importlib.util
import json
import os
import socket
import stat
import tempfile
import threading
import unittest
from pathlib import Path

SRC = Path(__file__).resolve().parents[2] / "pc" / "victorpc-pair.py"
spec = importlib.util.spec_from_file_location("victorpc_pair", SRC)
vp = importlib.util.module_from_spec(spec)
spec.loader.exec_module(vp)

ID = "7Q2M4KX9TB5N"
DEV = "K3VQ7M2XH9PDT4WA"
APP = "victorsuite"
NC = "8PHy8_T19vf4-fr7_P3-_w"
TOKEN = bytes(range(16))
MANUAL = b"H7KD2MQX9P"
PUB = ("ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBHzRT5f/"
       "I7BO5T2aUM4EzzwPf1aiGZ7eCGEt4LMC1ffZH3lILMfzw26hCLv0IzCWc/694fdY2EKTG1ONGBrk7Hg=")
FP = "ecdsa-sha2-nistp256:SHA256:d6a1zp2bJmEDKLL7Rmm7p/5ZLuzzfyCvzWYJRMalj0U"
HK = "ssh-ed25519:SHA256:gHC80Ray5GnftiotQW/JWkdaUZrT2zhJoAgvVkpna9w"
MAC_QR = "EZgpF8_1aVPufKHG97EZPFKPf487I8fMOAojysHVZqg"
MAC_MAN = "IWtLJhKC4B3thaW9bH8R4wLV1__ZOoSz2LpOBGzlBX8"
MAC2_QR = "kti5v2WFSd7U0D4-fm9Ua8upVYj3r5qcH4ZRgOcUnf4"
MAC2_MAN = "RdPwUGXnXUbPMkztK91JBpJM4T11DSry4r3K2ww7vy8"


def request(mac, **over):
    r = {"v": 1, "id": ID, "dev": DEV, "app": APP, "pub": PUB, "nc": NC, "mac": mac}
    r.update(over)
    return json.dumps(r).encode()


class Vectors(unittest.TestCase):
    def test_token_encoding(self):
        self.assertEqual(vp.b64url(TOKEN), "AAECAwQFBgcICQoLDA0ODw")
        self.assertEqual(vp.b64url_decode(NC), bytes(range(0xF0, 0x100)))

    def test_fingerprint(self):
        kt, blob = vp.parse_pub(PUB)
        self.assertEqual(vp.host_key_form(kt, blob), FP)

    def test_request_macs(self):
        c = vp.request_transcript(ID, DEV, APP, PUB, NC)
        self.assertEqual(vp.hmac_b64url(TOKEN, c), MAC_QR)
        self.assertEqual(vp.hmac_b64url(MANUAL, c), MAC_MAN)

    def test_response_macs(self):
        s = vp.response_transcript(ID, NC, FP, HK)
        self.assertEqual(vp.hmac_b64url(TOKEN, s), MAC2_QR)
        self.assertEqual(vp.hmac_b64url(MANUAL, s), MAC2_MAN)

    def test_manual_key_normalization(self):
        self.assertEqual(vp.normalize_manual_key("h7kd-2mqx 9p"), "H7KD2MQX9P")
        self.assertEqual(vp.normalize_manual_key("0-1-8"), "OIB")


class Handler(unittest.TestCase):
    def make(self, now=1000.0, expires=1600):
        self.installed = []
        return vp.Pairing(ID, TOKEN, MANUAL, HK, expires,
                          lambda *a: self.installed.append(a), clock=lambda: now)

    def test_success_qr_key(self):
        p = self.make()
        r = p.handle(request(MAC_QR))
        self.assertEqual(r, {"v": 1, "ok": True, "hk": HK, "mac": MAC2_QR})
        self.assertEqual(self.installed, [(PUB, DEV, APP)])
        self.assertEqual(p.handle(request(MAC_QR))["err"], "used")

    def test_success_manual_key(self):
        r = self.make().handle(request(MAC_MAN))
        self.assertEqual(r["mac"], MAC2_MAN)

    def test_three_bad_macs_stop(self):
        p = self.make()
        self.assertEqual(p.handle(request("x" * 43))["err"], "bad_mac")
        self.assertEqual(p.handle(request("x" * 43))["err"], "bad_mac")
        self.assertEqual(p.handle(request("x" * 43))["err"], "too_many_attempts")
        self.assertTrue(p.done)
        self.assertEqual(p.handle(request(MAC_QR))["err"], "too_many_attempts")
        self.assertEqual(self.installed, [])

    def test_expired(self):
        self.assertEqual(self.make(now=1600).handle(request(MAC_QR))["err"], "expired")

    def test_bad_requests(self):
        p = self.make()
        for bad in (b"not json", request(MAC_QR, v=2), request(MAC_QR, id="AAAAAAAAAAAA"),
                    request(MAC_QR, app="evil"), request(MAC_QR, dev="short"),
                    request(MAC_QR, pub=PUB + " comment"), request(MAC_QR, pub="ssh-rsa AAAA"),
                    request(MAC_QR, nc="AAAA"), request(MAC_QR, dev="K3VQ7M2XH9PDT4W|")):
            self.assertEqual(p.handle(bad)["err"], "bad_request", bad)
        self.assertEqual(p.bad_macs, 0)
        self.assertEqual(self.installed, [])

    def test_tampered_field_fails_mac(self):
        self.assertEqual(self.make().handle(request(MAC_QR, app="filemanager"))["err"], "bad_mac")

    def test_install_failure_is_internal_and_not_consumed(self):
        def boom(*a):
            raise OSError("disk")
        p = vp.Pairing(ID, TOKEN, None, HK, 1600, boom, clock=lambda: 1000.0)
        self.assertEqual(p.handle(request(MAC_QR))["err"], "internal")
        self.assertFalse(p.used)


class AuthorizedKeys(unittest.TestCase):
    def test_line_and_replace(self):
        self.assertEqual(vp.authorized_keys_line(PUB, DEV, APP),
                         "restrict,pty %s victorpc:%s:%s" % (PUB, DEV, APP))
        self.assertIn('permitopen="10.0.0.5:5555",permitopen="10.0.0.5:7007"',
                      vp.authorized_keys_line(PUB, DEV, APP, "10.0.0.5"))
        with tempfile.TemporaryDirectory() as home:
            comment = "victorpc:%s:%s" % (DEV, APP)
            ssh = Path(home, ".ssh")
            ssh.mkdir()
            (ssh / "authorized_keys").write_text("ssh-ed25519 AAAA other\nold key %s\n" % comment)
            vp.install_key(home, vp.authorized_keys_line(PUB, DEV, APP), comment)
            vp.install_key(home, vp.authorized_keys_line(PUB, DEV, APP), comment)
            lines = (ssh / "authorized_keys").read_text().splitlines()
            self.assertEqual(len(lines), 2)
            self.assertEqual(lines[0], "ssh-ed25519 AAAA other")
            self.assertEqual(stat.S_IMODE(os.stat(ssh / "authorized_keys").st_mode), 0o600)

    def test_creates_dir_0700(self):
        with tempfile.TemporaryDirectory() as home:
            vp.install_key(home, "x y victorpc:a:b", "victorpc:a:b")
            self.assertEqual(stat.S_IMODE(os.stat(Path(home, ".ssh")).st_mode), 0o700)


class LoopbackServer(unittest.TestCase):
    def roundtrip(self, payloads, expires_in=30):
        import time
        with tempfile.TemporaryDirectory() as home:
            listeners = vp.open_listeners(["127.0.0.1"], 0)
            port = listeners[0].getsockname()[1]
            comment = "victorpc:%s:%s" % (DEV, APP)
            pairing = vp.Pairing(
                ID, TOKEN, MANUAL, HK, time.time() + expires_in,
                lambda pub, dev, app: vp.install_key(home, vp.authorized_keys_line(pub, dev, app),
                                                     "victorpc:%s:%s" % (dev, app)))
            result = {}
            t = threading.Thread(target=lambda: result.update(ok=vp.serve(pairing, listeners)))
            t.start()
            replies = []
            for data in payloads:
                with socket.create_connection(("127.0.0.1", port), timeout=5) as c:
                    c.sendall(data + b"\n")
                    replies.append(json.loads(c.makefile().readline()))
            t.join(10)
            ak = Path(home, ".ssh", "authorized_keys")
            return result, replies, ak.read_text() if ak.exists() else None, comment

    def test_success_ends_server(self):
        result, replies, ak, comment = self.roundtrip([request("x" * 43), request(MAC_QR)])
        self.assertEqual(replies[0]["err"], "bad_mac")
        self.assertTrue(replies[1]["ok"])
        self.assertEqual(replies[1]["mac"], MAC2_QR)
        self.assertTrue(result["ok"])
        self.assertTrue(ak.endswith(comment + "\n"))

    def test_three_failures_end_server_without_key(self):
        result, replies, ak, _ = self.roundtrip([request("x" * 43)] * 3)
        self.assertEqual(replies[2]["err"], "too_many_attempts")
        self.assertFalse(result["ok"])
        self.assertIsNone(ak)

    def test_refuses_wildcard_bind(self):
        for ip in ("0.0.0.0", "::"):
            with self.assertRaises(SystemExit):
                vp.open_listeners([ip], 0)


class Offer(unittest.TestCase):
    def test_uri_reproduces_the_spec_2_example(self):
        uri = vp.build_uri(ID, "alex-ubuntu", "alex",
                           ["192.168.1.42", "alex-ubuntu.local", "100.101.7.12"], 22, HK, 47022,
                           TOKEN, 1762755600, ["sftp"])
        self.assertEqual(uri, (
            "victorpc://pair?v=1&id=7Q2M4KX9TB5N&n=alex-ubuntu&u=alex"
            "&h=192.168.1.42,alex-ubuntu.local,100.101.7.12&p=22"
            "&hk=ssh-ed25519:SHA256:gHC80Ray5GnftiotQW/JWkdaUZrT2zhJoAgvVkpna9w"
            "&pp=47022&t=AAECAwQFBgcICQoLDA0ODw&x=1762755600&cap=sftp"))

    def test_uri_escapes_plus_ampersand_and_space(self):
        uri = vp.build_uri(ID, "a b&c", "alex", ["fd00::1"], 22, "ssh-ed25519:SHA256:a+b", 47022,
                           TOKEN, 1)
        self.assertIn("&n=a%20b%26c&", uri)
        self.assertIn("&hk=ssh-ed25519:SHA256:a%2Bb&", uri)
        self.assertIn("&h=[fd00::1]&", uri)
        self.assertNotIn("cap=", uri)

    def test_offer_hosts_are_lan_or_tailnet_only(self):
        for ok in ("10.0.0.2", "172.31.1.1", "192.168.1.42", "100.101.7.12", "fd7a:115c::1"):
            vp.check_offer_host(ok)
        for bad in ("0.0.0.0", "::", "127.0.0.1", "8.8.8.8", "172.32.0.1", "100.128.0.1",
                    "169.254.1.1", "alex-ubuntu.local"):
            with self.assertRaises(ValueError, msg=bad):
                vp.check_offer_host(bad)

    def test_profile_id_is_persisted_and_validated(self):
        with tempfile.TemporaryDirectory() as home:
            first = vp.load_profile_id(home)
            self.assertRegex(first, r"^[A-Z2-7]{12}$")
            self.assertEqual(vp.load_profile_id(home), first)
            path = os.path.join(home, ".config", "victorpc", "id")
            self.assertEqual(stat.S_IMODE(os.stat(path).st_mode), 0o600)
            with open(path, "w") as f:
                f.write("nope\n")
            with self.assertRaises(ValueError):
                vp.load_profile_id(home)


if __name__ == "__main__":
    unittest.main()
