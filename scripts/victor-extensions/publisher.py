"""Optional offline signing helper. Requires Python 3.10+ and cryptography."""
import argparse
from getpass import getpass
import hashlib
from pathlib import Path
import sys

from cryptography.exceptions import InvalidSignature, UnsupportedAlgorithm
from cryptography.hazmat.primitives import hashes, serialization as ser
from cryptography.hazmat.primitives.asymmetric import ec

from victor_extensions import MAX_BYTES, require, validate

PREFIX = b"VictorExtensions/v1\x00"


def read(path, limit):
    require(path.is_file(), "expected regular file")
    with path.open("rb") as src:
        data = src.read(limit + 1)
    require(0 < len(data) <= limit, "invalid file size")
    return data


def sign(package, key, destination):
    require(isinstance(key, ec.EllipticCurvePrivateKey)
            and isinstance(key.curve, ec.SECP256R1), "expected P-256 private key")
    data = read(package, MAX_BYTES)
    validate(data, package.suffix)
    signature = key.sign(PREFIX + data, ec.ECDSA(hashes.SHA256()))
    with destination.open("xb") as output:
        output.write(signature)


def verify(package, signature, public, host, package_id):
    data = read(package, MAX_BYTES)
    doc = validate(data, package.suffix)
    require((doc["host"], doc["id"]) == (host, package_id), "unexpected host or ID")
    pin = read(public, 1024)
    key = ser.load_der_public_key(pin)
    require(isinstance(key, ec.EllipticCurvePublicKey)
            and isinstance(key.curve, ec.SECP256R1), "expected P-256 public key")
    key.verify(read(signature, 72), PREFIX + data, ec.ECDSA(hashes.SHA256()))
    return hashlib.sha256(pin).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    actions = parser.add_subparsers(dest="action", required=True)
    for name in ("sign", "verify"):
        cmd = actions.add_parser(name)
        cmd.add_argument("package", type=Path)
        cmd.add_argument("signature", type=Path)
        cmd.add_argument("key", type=Path)
        if name == "verify":
            cmd.add_argument("--host", required=True)
            cmd.add_argument("--id", required=True)
    args = parser.parse_args()
    try:
        if args.action == "sign":
            require(sys.stdin.isatty(), "use an interactive terminal for signing")
            password = getpass("Encrypted PEM password: ").encode()
            require(password, "password required")
            key = ser.load_pem_private_key(read(args.key, 16384), password=password)
            sign(args.package, key, args.signature)
        else:
            print("Verified public key SHA-256", verify(
                args.package, args.signature, args.key, args.host, args.id))
        return 0
    except (InvalidSignature, UnsupportedAlgorithm, OSError, TypeError, ValueError,
            RecursionError, EOFError) as exc:
        print("Rejected", type(exc).__name__, file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
