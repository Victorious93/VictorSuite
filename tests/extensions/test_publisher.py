import sys
import tempfile
import unittest
from pathlib import Path

from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import serialization as ser
from cryptography.hazmat.primitives.asymmetric import ec

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts/victor-extensions"))
from publisher import sign, verify
from vext import create
from argparse import Namespace


class PublisherKit(unittest.TestCase):
    def test_create_sign_verify_and_detect_change(self):
        with tempfile.TemporaryDirectory() as folder:
            package = Path(folder, "health.vext")
            sig = Path(folder, "health.vext.sig")
            pin = Path(folder, "publisher.der")
            create(Namespace(output=package, host="VictorRoot", name="Health", id="demo.health",
                             request=None, require=[], version="1.0.0"))
            key = ec.generate_private_key(ec.SECP256R1())
            pin.write_bytes(key.public_key().public_bytes(ser.Encoding.DER, ser.PublicFormat.SubjectPublicKeyInfo))
            sign(package, key, sig)
            self.assertEqual(64, len(verify(package, sig, pin, "VictorRoot", "demo.health")))
            with self.assertRaises(FileExistsError):
                sign(package, key, sig)
            package.write_bytes(package.read_bytes() + b" ")
            with self.assertRaises(InvalidSignature):
                verify(package, sig, pin, "VictorRoot", "demo.health")
