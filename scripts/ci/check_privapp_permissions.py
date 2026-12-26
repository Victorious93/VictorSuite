#!/usr/bin/env python3
"""Check the privapp-permissions allowlist against a built VictorSuite APK.

Usage: scripts/ci/check_privapp_permissions.py <apk> <privapp-permissions.xml> [--android-jar <android.jar>]

Fails if:
- the allowlist XML is malformed, its root is not <permissions>, or it names a package other than com.termux;
- the allowlist names a permission that is not privileged on the platform (pointless entry);
- the APK requests a privileged permission that the allowlist does not grant
  (a priv-app missing an allowlist entry is denied the permission and can stop boot on user builds).

Reads binary AndroidManifest.xml with aapt/aapt2 from ANDROID_HOME (or --aapt).
VictorSuite is GPLv3.
"""
import argparse
import glob
import os
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

ANDROID = "{http://schemas.android.com/apk/res/android}"
PRIVILEGED = 0x10


def find_tool(name):
    home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if home:
        cands = sorted(glob.glob(os.path.join(home, "build-tools", "*", name)))
        if cands:
            return cands[-1]
    return name


def apk_permissions(apk):
    out = subprocess.run([find_tool("aapt"), "dump", "permissions", apk],
                         check=True, capture_output=True, text=True).stdout
    perms = set()
    pkg = None
    for line in out.splitlines():
        m = re.match(r"package: (\S+)", line)
        if m:
            pkg = m.group(1)
        m = re.match(r"uses-permission(?:-sdk-\d+)?: name='([^']+)'", line)
        if m:
            perms.add(m.group(1))
    return pkg, perms


def platform_protection_levels(android_jar):
    with tempfile.TemporaryDirectory() as tmp:
        with zipfile.ZipFile(android_jar) as z:
            z.extract("AndroidManifest.xml", tmp)
        wrapped = os.path.join(tmp, "platform.zip")
        with zipfile.ZipFile(wrapped, "w") as z:
            z.write(os.path.join(tmp, "AndroidManifest.xml"), "AndroidManifest.xml")
        out = subprocess.run([find_tool("aapt"), "dump", "xmltree", wrapped, "AndroidManifest.xml"],
                             check=True, capture_output=True, text=True).stdout
    levels = {}
    cur = None
    for line in out.splitlines():
        s = line.strip()
        if s.startswith("E: permission "):
            if cur and "name" in cur:
                levels[cur["name"]] = cur.get("level", 0)
            cur = {}
            continue
        if s.startswith("E: "):
            if cur and "name" in cur:
                levels[cur["name"]] = cur.get("level", 0)
            cur = None
            continue
        if cur is None:
            continue
        m = re.search(r'android:name\(0x[0-9a-f]+\)="([^"]+)"', s)
        if m and "name" not in cur:
            cur["name"] = m.group(1)
        m = re.search(r"android:protectionLevel\(0x[0-9a-f]+\)=\(type 0x[0-9a-f]+\)0x([0-9a-f]+)", s)
        if m:
            cur["level"] = int(m.group(1), 16)
    if cur and "name" in cur:
        levels[cur["name"]] = cur.get("level", 0)
    return levels


def read_allowlist(path):
    root = ET.parse(path).getroot()
    if root.tag != "permissions":
        raise SystemExit(f"FAIL: root element is <{root.tag}>, expected <permissions>")
    allowed = set()
    packages = set()
    for block in root.findall("privapp-permissions"):
        packages.add(block.get("package"))
        for p in block.findall("permission"):
            if p.get("name"):
                allowed.add(p.get("name"))
    return packages, allowed


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("apk")
    ap.add_argument("allowlist")
    ap.add_argument("--android-jar")
    args = ap.parse_args()

    jar = args.android_jar
    if not jar:
        home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
        cands = sorted(glob.glob(os.path.join(home, "platforms", "android-*", "android.jar")))
        if not cands:
            raise SystemExit("FAIL: no android.jar found; set ANDROID_HOME or pass --android-jar")
        jar = cands[-1]

    packages, allowed = read_allowlist(args.allowlist)
    fail = False
    if packages != {"com.termux"}:
        print(f"FAIL: allowlist packages {sorted(map(str, packages))}, expected ['com.termux']")
        fail = True

    pkg, requested = apk_permissions(args.apk)
    if pkg != "com.termux":
        print(f"FAIL: APK package is {pkg}, expected com.termux")
        fail = True

    levels = platform_protection_levels(jar)
    privileged_requested = sorted(p for p in requested if levels.get(p, 0) & PRIVILEGED)
    print(f"APK requests {len(requested)} permissions; privileged: {', '.join(privileged_requested) or 'none'}")

    for p in privileged_requested:
        if p in allowed:
            print(f"ok   allowlisted {p}")
        else:
            print(f"FAIL privileged permission requested by the APK but not allowlisted: {p}")
            fail = True
    for p in sorted(allowed):
        if not levels.get(p, 0) & PRIVILEGED:
            print(f"FAIL allowlist entry is not a privileged platform permission: {p}")
            fail = True
        elif p not in requested:
            print(f"note allowlisted but not requested by this APK: {p}")
    if not fail:
        print("privapp-permissions allowlist matches the APK")
    return 1 if fail else 0


if __name__ == "__main__":
    sys.exit(main())
