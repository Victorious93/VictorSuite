#!/usr/bin/env bash
# Host test for scripts/build-root-module.sh using a dummy APK. No Android SDK needed.
# VictorSuite is GPLv3.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
fail=0
check() {
  if eval "$2"; then echo "ok   $1"; else echo "FAIL $1"; fail=1; fi
}

# Dummy APK: a zip containing AndroidManifest.xml.
mkdir -p "$TMP/apk/lib/arm64-v8a"
echo "manifest" > "$TMP/apk/AndroidManifest.xml"
echo "lib" > "$TMP/apk/lib/arm64-v8a/libtermux.so"
python3 - "$TMP/apk" "$TMP/dummy.apk" <<'PY'
import os, sys, zipfile
src, out = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(out, "w") as z:
    for base, _, files in os.walk(src):
        for f in files:
            full = os.path.join(base, f)
            z.write(full, os.path.relpath(full, src))
PY

before=$(cd "$ROOT" && git status --porcelain module 2>/dev/null || true)

bash "$ROOT/scripts/build-root-module.sh" --apk "$TMP/dummy.apk" --out "$TMP/out/mod.zip" \
  --version-name 1.2.3 --version-code 42 --signing debug-signed > "$TMP/log" 2>&1 || { cat "$TMP/log"; echo "FAIL packager exited non-zero"; exit 1; }

Z="$TMP/out/mod.zip"
check "zip created" "[ -f '$Z' ]"
check "sha256 file created" "[ -f '$Z.sha256' ]"
check "sha256 verifies" "( cd '$TMP/out' && sha256sum -c mod.zip.sha256 >/dev/null )"

python3 - "$Z" <<'PY' || fail=1
import sys, zipfile
z = zipfile.ZipFile(sys.argv[1])
names = set(z.namelist())
need = ["module.prop", "customize.sh", "README.md",
        "META-INF/com/google/android/update-binary",
        "META-INF/com/google/android/updater-script",
        "system/priv-app/VictorSuite/VictorSuite.apk",
        "system/etc/permissions/privapp-permissions-com.termux.xml",
        "SIGNING.txt"]
bad = [n for n in need if n not in names]
for n in need:
    print(("ok   " if n in names else "FAIL ") + "contains " + n)
prop = dict(l.split("=", 1) for l in z.read("module.prop").decode().splitlines() if "=" in l)
for k, v in {"id": "victorsuite_sysapp", "version": "v1.2.3", "versionCode": "42", "author": "Victorious"}.items():
    ok = prop.get(k) == v
    bad += [] if ok else [k]
    print(("ok   " if ok else "FAIL ") + f"module.prop {k}={prop.get(k)} (want {v})")
sig = z.read("SIGNING.txt").decode()
ok = "apk_signing=debug-signed" in sig
bad += [] if ok else ["signing"]
print(("ok   " if ok else "FAIL ") + "SIGNING.txt records debug-signed")
ok = z.read("system/priv-app/VictorSuite/VictorSuite.apk") == open(sys.argv[1].replace("out/mod.zip", "dummy.apk"), "rb").read()
bad += [] if ok else ["apk-bytes"]
print(("ok   " if ok else "FAIL ") + "bundled APK bytes match input")
ok = "system/priv-app/VictorSuite/README.md" not in names
bad += [] if ok else ["placeholder"]
print(("ok   " if ok else "FAIL ") + "placeholder README not packaged")
sys.exit(1 if bad else 0)
PY

# Defaults come from app/build.gradle.
bash "$ROOT/scripts/build-root-module.sh" --apk "$TMP/dummy.apk" --out "$TMP/out/default.zip" >/dev/null
want_code=$(grep -oP '^\s*versionCode \K[0-9]+' "$ROOT/app/build.gradle" | head -1)
got_code=$(unzip -p "$TMP/out/default.zip" module.prop | sed -n 's/^versionCode=//p')
check "default versionCode from app/build.gradle ($want_code)" "[ '$got_code' = '$want_code' ]"

# Rejections.
echo "not an apk" > "$TMP/bad.apk"
if bash "$ROOT/scripts/build-root-module.sh" --apk "$TMP/bad.apk" --out "$TMP/out/bad.zip" >/dev/null 2>&1; then
  echo "FAIL non-APK input was accepted"; fail=1
else
  echo "ok   non-APK input rejected"
fi
if bash "$ROOT/scripts/build-root-module.sh" --apk "$TMP/missing.apk" --out "$TMP/out/missing.zip" >/dev/null 2>&1; then
  echo "FAIL missing APK was accepted"; fail=1
else
  echo "ok   missing APK rejected"
fi
if bash "$ROOT/scripts/build-root-module.sh" --apk "$TMP/dummy.apk" --out "$TMP/out/badcode.zip" --version-code abc >/dev/null 2>&1; then
  echo "FAIL non-numeric versionCode was accepted"; fail=1
else
  echo "ok   non-numeric versionCode rejected"
fi

after=$(cd "$ROOT" && git status --porcelain module 2>/dev/null || true)
check "module/ sources unchanged by packaging" "[ '$before' = '$after' ]"
check "no APK left in module/" "[ -z \"$(find "$ROOT/module" -name '*.apk')\" ]"

if [ "$fail" -eq 0 ]; then echo "root module packaging tests passed"; else echo "root module packaging tests FAILED"; fi
exit $fail
