#!/usr/bin/env bash
# Builds the optional VictorSuite system-app root module zip (Magisk / KernelSU / APatch).
#
# Usage:
#   scripts/build-root-module.sh --apk <VictorSuite.apk> --out <module.zip> \
#       [--version-name <name>] [--version-code <code>] [--signing <label>]
#
# - Copies module/ to a staging dir, stamps version/versionCode in module.prop,
#   places the APK at system/priv-app/VictorSuite/VictorSuite.apk, writes
#   SIGNING.txt (signing label + APK certificate digest if readable), zips it,
#   verifies the zip layout and writes <module.zip>.sha256.
# - version name/code default to app/build.gradle.
# - Never writes into module/ and never commits anything.
# - Uses python3 for zip creation, so the host does not need the zip binary.
#
# VictorSuite is GPLv3.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
APK=""
OUT=""
VNAME=""
VCODE=""
SIGNING="unknown"

die() { echo "error: $*" >&2; exit 1; }

while [ $# -gt 0 ]; do
  case "$1" in
    --apk) APK="${2:-}"; shift 2 ;;
    --out) OUT="${2:-}"; shift 2 ;;
    --version-name) VNAME="${2:-}"; shift 2 ;;
    --version-code) VCODE="${2:-}"; shift 2 ;;
    --signing) SIGNING="${2:-}"; shift 2 ;;
    -h|--help) sed -n '2,16p' "$0"; exit 0 ;;
    *) die "unknown argument: $1" ;;
  esac
done

[ -n "$APK" ] || die "--apk is required"
[ -n "$OUT" ] || die "--out is required"
[ -f "$APK" ] || die "APK not found: $APK"
command -v python3 >/dev/null 2>&1 || die "python3 is required"

# The input must be an APK (a zip with AndroidManifest.xml).
python3 - "$APK" <<'PY' || die "not a valid APK: $APK"
import sys, zipfile
try:
    with zipfile.ZipFile(sys.argv[1]) as z:
        names = z.namelist()
except zipfile.BadZipFile:
    sys.exit(1)
sys.exit(0 if "AndroidManifest.xml" in names else 1)
PY

if [ -z "$VNAME" ]; then
  VNAME=$(grep -oP '^\s*versionName "\K[^"]+' "$ROOT/app/build.gradle" | head -1 || true)
fi
if [ -z "$VCODE" ]; then
  VCODE=$(grep -oP '^\s*versionCode \K[0-9]+' "$ROOT/app/build.gradle" | head -1 || true)
fi
[ -n "$VNAME" ] || die "could not determine versionName"
[[ "$VCODE" =~ ^[0-9]+$ ]] || die "versionCode must be a number, got '$VCODE'"
[[ "$VNAME" =~ ^[A-Za-z0-9._+-]+$ ]] || die "versionName has unexpected characters: '$VNAME'"
[[ "$SIGNING" =~ ^[A-Za-z0-9._\ -]+$ ]] || die "signing label has unexpected characters"

case "$OUT" in
  /*) ;;
  *) OUT="$PWD/$OUT" ;;
esac
mkdir -p "$(dirname "$OUT")"

STAGE=$(mktemp -d)
trap 'rm -rf "$STAGE"' EXIT

cp -a "$ROOT/module/." "$STAGE/"
# The placeholder README is for git only; the zip carries the APK instead.
rm -f "$STAGE/system/priv-app/VictorSuite/README.md"
cp "$APK" "$STAGE/system/priv-app/VictorSuite/VictorSuite.apk"

# Stamp module.prop.
sed -i -E "s/^version=.*/version=v${VNAME}/; s/^versionCode=.*/versionCode=${VCODE}/" "$STAGE/module.prop"
grep -qx "version=v${VNAME}" "$STAGE/module.prop" || die "failed to stamp version"
grep -qx "versionCode=${VCODE}" "$STAGE/module.prop" || die "failed to stamp versionCode"

# Record how the bundled APK is signed, so nobody mistakes a debug-signed module for a release one.
APK_SHA=$(sha256sum "$APK" | cut -d' ' -f1)
{
  echo "VictorSuite system-app module"
  echo "apk_signing=$SIGNING"
  echo "apk_sha256=$APK_SHA"
  echo "versionName=$VNAME"
  echo "versionCode=$VCODE"
} > "$STAGE/SIGNING.txt"

rm -f "$OUT" "$OUT.sha256"
python3 - "$STAGE" "$OUT" <<'PY'
import os, sys, zipfile
stage, out = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for base, dirs, files in os.walk(stage):
        dirs.sort()
        for name in sorted(files):
            full = os.path.join(base, name)
            rel = os.path.relpath(full, stage)
            z.write(full, rel)
PY

# Verify layout.
python3 - "$OUT" <<'PY'
import sys, zipfile
required = [
    "module.prop",
    "customize.sh",
    "META-INF/com/google/android/update-binary",
    "META-INF/com/google/android/updater-script",
    "system/priv-app/VictorSuite/VictorSuite.apk",
    "system/etc/permissions/privapp-permissions-com.termux.xml",
    "SIGNING.txt",
]
with zipfile.ZipFile(sys.argv[1]) as z:
    bad = z.testzip()
    if bad:
        sys.exit(f"corrupt zip entry: {bad}")
    names = set(z.namelist())
    missing = [r for r in required if r not in names]
    if missing:
        sys.exit("missing from module zip: " + ", ".join(missing))
    if any(n.endswith(".apk") and n != "system/priv-app/VictorSuite/VictorSuite.apk" for n in names):
        sys.exit("unexpected extra APK in module zip")
    if "system/priv-app/VictorSuite/README.md" in names:
        sys.exit("placeholder README leaked into module zip")
    prop = z.read("module.prop").decode()
    if "id=victorsuite_sysapp" not in prop.splitlines():
        sys.exit("module.prop id is not victorsuite_sysapp")
print("zip layout ok:", sys.argv[1])
PY

( cd "$(dirname "$OUT")" && sha256sum "$(basename "$OUT")" > "$(basename "$OUT").sha256" )
echo "built $OUT"
echo "built $OUT.sha256"
