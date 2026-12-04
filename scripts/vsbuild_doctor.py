#!/usr/bin/env python3
"""Read-only Android build prerequisite inventory; never runs project code."""
import argparse
import json
import os
import platform
import re
import shutil
import struct
from pathlib import Path

ARCH = {"aarch64": 183, "arm64": 183, "armv7l": 40, "x86_64": 62,
        "amd64": 62, "i686": 3, "i386": 3}


def binary_state(path, machine):
    try:
        if not path.is_file():
            return "missing"
        if not os.access(path, os.X_OK):
            return "not_executable"
        with path.open("rb") as stream:
            header = stream.read(20)
        if header[:4] == b"\x7fELF":
            if len(header) < 20 or header[5] not in (1, 2):
                return "invalid_elf"
            endian = "<" if header[5] == 1 else ">"
            target = struct.unpack_from(endian + "H", header, 18)[0]
            expected = ARCH.get(machine.lower())
            if expected is None:
                return "unknown_host_arch"
            if target != expected:
                return "architecture_mismatch"
            return "present_elf"
        if header.startswith(b"#!"):
            return "present_script"
        return "unknown_format"
    except OSError:
        return "unreadable"


def inspect(sdk, api, build_tools, jdk, machine):
    checks = {}
    sdk_path = Path(sdk) if sdk else None
    checks["sdk"] = "present" if sdk_path and sdk_path.is_dir() else "missing"
    jar = sdk_path / "platforms" / ("android-" + str(api)) / "android.jar" if sdk_path else None
    checks["android_jar"] = "present" if jar and jar.is_file() and jar.stat().st_size > 0 else "missing"
    for name in ("aapt2", "d8", "apksigner", "zipalign"):
        checks[name] = binary_state(sdk_path / "build-tools" / build_tools / name, machine) if sdk_path else "missing"
    for name in ("java", "javac"):
        candidate = Path(jdk) / "bin" / name if jdk else shutil.which(name)
        checks[name] = binary_state(Path(candidate), machine) if candidate else "missing"
    present = {"present", "present_elf", "present_script"}
    return {
        "schema_version": 1,
        "host_arch": machine,
        "requested_api": api,
        "requested_build_tools": build_tools,
        "checks": checks,
        "status": "present_unverified" if all(v in present for v in checks.values()) else "prerequisites_missing_or_incompatible",
        "execution_verified": False,
    }


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sdk", default=None, help="SDK root; defaults to ANDROID_HOME or ANDROID_SDK_ROOT")
    parser.add_argument("--jdk", default=None, help="JDK root; defaults to JAVA_HOME or PATH")
    parser.add_argument("--api", required=True, type=int)
    parser.add_argument("--build-tools", required=True)
    args = parser.parse_args(argv)
    if not 1 <= args.api <= 999 or not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", args.build_tools):
        parser.error("specify a numeric API and a stable build-tools version (e.g. 36.0.0)")
    sdk = args.sdk or os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT")
    if not args.sdk and os.getenv("ANDROID_HOME") and os.getenv("ANDROID_SDK_ROOT"):
        if Path(os.environ["ANDROID_HOME"]).resolve() != Path(os.environ["ANDROID_SDK_ROOT"]).resolve():
            parser.error("ANDROID_HOME and ANDROID_SDK_ROOT disagree; select --sdk explicitly")
    result = inspect(sdk, args.api, args.build_tools, args.jdk or os.getenv("JAVA_HOME"), platform.machine())
    print(json.dumps(result, sort_keys=True))
    return 0 if result["status"] == "present_unverified" else 1


if __name__ == "__main__":
    raise SystemExit(main())
