#!/usr/bin/env python3
"""Test double for the phone: enroll with the manual code the script printed (spec 2.1 + 3)."""
import importlib.util
import json
import re
import socket
import sys
from pathlib import Path

spec = importlib.util.spec_from_file_location(
    "victorpc_pair", Path(__file__).resolve().parents[2] / "pc" / "victorpc-pair.py")
vp = importlib.util.module_from_spec(spec)
spec.loader.exec_module(vp)

# The spec 3.1 example public key and device id (throwaway values).
PUB = ("ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBHzRT5f/"
       "I7BO5T2aUM4EzzwPf1aiGZ7eCGEt4LMC1ffZH3lILMfzw26hCLv0IzCWc/694fdY2EKTG1ONGBrk7Hg=")
DEV, APP, NC = "K3VQ7M2XH9PDT4WA", "victorsuite", "8PHy8_T19vf4-fr7_P3-_w"


def main(port, output_path):
    text = Path(output_path).read_text(encoding="utf-8")
    profile, manual = re.search(r"Pairing code:\s+(\S+) / (\S+)", text).groups()
    profile = profile.replace("-", "")
    key = vp.normalize_manual_key(manual).encode("ascii")
    host_keys = ";".join(re.findall(r"Host key:\s+(\S+)", text))
    request = {"v": 1, "id": profile, "dev": DEV, "app": APP, "pub": PUB, "nc": NC,
               "mac": vp.hmac_b64url(key, vp.request_transcript(profile, DEV, APP, PUB, NC))}
    with socket.create_connection(("127.0.0.1", port), timeout=10) as s:
        s.sendall((json.dumps(request) + "\n").encode())
        reply = json.loads(s.makefile("rb").readline())
    fingerprint = vp.host_key_form(*vp.parse_pub(PUB))
    expected = vp.hmac_b64url(key, vp.response_transcript(profile, NC, fingerprint, host_keys))
    ok = reply.get("ok") is True and reply.get("hk") == host_keys and reply.get("mac") == expected
    print("verified" if ok else "rejected: %r" % reply)
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(int(sys.argv[1]), sys.argv[2]))
