"""Regression tests for the read-only build prerequisite inventory."""
import importlib.util
import os
import struct
import sys
import tempfile
import unittest
from pathlib import Path

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("doctor", ROOT / "scripts" / "vsbuild_doctor.py")
doctor = importlib.util.module_from_spec(spec)
spec.loader.exec_module(doctor)


class DoctorTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.sdk = self.root / "sdk"
        self.jdk = self.root / "jdk"

    def tool(self, path, machine=None, executable=True):
        path.parent.mkdir(parents=True, exist_ok=True)
        if machine is None:
            # Deliberately not a working tool: the doctor must not execute it.
            path.write_bytes(b"#!/bin/sh\nexit 99\n")
        else:
            header = bytearray(20)
            header[:6] = b"\x7fELF\x02\x01"
            struct.pack_into("<H", header, 18, machine)
            path.write_bytes(header)
        path.chmod(0o700 if executable else 0o600)

    def populate(self):
        jar = self.sdk / "platforms/android-36/android.jar"
        jar.parent.mkdir(parents=True)
        jar.write_bytes(b"placeholder")
        for name in ("aapt2", "d8", "apksigner", "zipalign"):
            self.tool(self.sdk / "build-tools/36.0.0" / name)
        for name in ("java", "javac"):
            self.tool(self.jdk / "bin" / name)

    def scan(self):
        return doctor.inspect(str(self.sdk), 36, "36.0.0", str(self.jdk), "aarch64")

    def test_missing_sdk(self):
        result = self.scan()
        self.assertEqual(result["checks"]["sdk"], "missing")
        self.assertEqual(result["status"], "prerequisites_missing_or_incompatible")

    def test_present_is_not_verified(self):
        self.populate()
        result = self.scan()
        self.assertEqual(result["status"], "present_unverified")
        self.assertFalse(result["execution_verified"])
        self.assertNotIn(str(self.root), str(result))

    def test_wrong_architecture(self):
        self.populate()
        self.tool(self.sdk / "build-tools/36.0.0/aapt2", 62)
        self.assertEqual(self.scan()["checks"]["aapt2"], "architecture_mismatch")

    def test_native_architecture(self):
        self.populate()
        self.tool(self.sdk / "build-tools/36.0.0/aapt2", 183)
        self.assertEqual(self.scan()["checks"]["aapt2"], "present_elf")

    def test_nonexecutable(self):
        self.populate()
        self.tool(self.jdk / "bin/javac", executable=False)
        self.assertEqual(self.scan()["checks"]["javac"], "not_executable")

    def test_bad_elf(self):
        self.populate()
        path = self.sdk / "build-tools/36.0.0/aapt2"
        path.write_bytes(b"\x7fELF")
        self.assertEqual(self.scan()["checks"]["aapt2"], "invalid_elf")

    def test_empty_jar(self):
        self.populate()
        (self.sdk / "platforms/android-36/android.jar").write_bytes(b"")
        self.assertEqual(self.scan()["checks"]["android_jar"], "missing")


if __name__ == "__main__":
    unittest.main()
