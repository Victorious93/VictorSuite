#!/usr/bin/env bash
# Regression tests for scripts/busybox/build.sh. No network, no NDK, no real BusyBox build:
# every case uses a local fixture tarball and throwaway pins.
# shellcheck disable=SC2015,SC2016,SC2034
set -u
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SCRIPT="$ROOT/scripts/busybox/build.sh"
WORK="$(mktemp -d)"
trap 'rm -rf -- "$WORK"' EXIT
fail=0
pass() { echo "ok:   $1"; }
bad()  { echo "FAIL: $1"; fail=1; }
check() { if eval "$2"; then pass "$1"; else bad "$1"; fi; }

mkdir -p "$WORK/fx/busybox-9.9.9" "$WORK/ndk-bad" "$WORK/out"
echo fixture >"$WORK/fx/busybox-9.9.9/README"
tar -cjf "$WORK/busybox-9.9.9.tar.bz2" -C "$WORK/fx" busybox-9.9.9
GOOD="$(sha256sum "$WORK/busybox-9.9.9.tar.bz2" | awk '{print $1}')"
printf 'BUSYBOX_VERSION=9.9.9\nBUSYBOX_URL=https://example.invalid/b.tar.bz2\nBUSYBOX_SHA256=%s\n' "$GOOD" >"$WORK/SOURCE.good"
printf 'BUSYBOX_VERSION=9.9.9\nBUSYBOX_URL=https://example.invalid/b.tar.bz2\nBUSYBOX_SHA256=%s\n' "$(printf '0%.0s' $(seq 64))" >"$WORK/SOURCE.wrong"
printf 'BUSYBOX_VERSION=9.9.9\nBUSYBOX_URL=https://example.invalid/b.tar.bz2\nBUSYBOX_SHA256=NOTHEX\n' >"$WORK/SOURCE.malformed"
printf 'ndkVersion=29.0.14206865\n' >"$WORK/gradle.properties"
printf 'Pkg.Revision = 1.2.3\n' >"$WORK/ndk-bad/source.properties"

run() { # source-file, args...
    local src="$1"; shift
    OUTPUT="$(env -u ANDROID_NDK_HOME -u ANDROID_NDK_ROOT BUSYBOX_SOURCE_FILE="$src" BUSYBOX_GRADLE_PROPERTIES="$WORK/gradle.properties" \
        "$SCRIPT" --out "$WORK/out" "$@" 2>&1)"; RC=$?
}

run "$WORK/SOURCE.good" --tarball "$WORK/busybox-9.9.9.tar.bz2" --verify-source-only
check "matching pin passes source verification" '[ $RC -eq 0 ] && echo "$OUTPUT" | grep -q "source verified"'

run "$WORK/SOURCE.wrong" --tarball "$WORK/busybox-9.9.9.tar.bz2" --verify-source-only
check "wrong pin is refused" '[ $RC -ne 0 ] && echo "$OUTPUT" | grep -q "SHA-256 mismatch"'

# A tarball that fails the pin must not stay in the download cache where a later run could trust it.
mkdir -p "$WORK/out/cache"; cp "$WORK/busybox-9.9.9.tar.bz2" "$WORK/out/cache/busybox-9.9.9.tar.bz2"
run "$WORK/SOURCE.wrong" --verify-source-only
check "cached tarball that fails the pin is deleted" '[ $RC -ne 0 ] && [ ! -e "$WORK/out/cache/busybox-9.9.9.tar.bz2" ]'

run "$WORK/SOURCE.malformed" --tarball "$WORK/busybox-9.9.9.tar.bz2" --verify-source-only
check "malformed digest is refused" '[ $RC -ne 0 ] && echo "$OUTPUT" | grep -q "hex"'

run "$WORK/SOURCE.good" --abi x86_64 --tarball "$WORK/busybox-9.9.9.tar.bz2"
check "untested ABI is refused" '[ $RC -ne 0 ] && echo "$OUTPUT" | grep -q "not built or tested yet"'

run "$WORK/SOURCE.good" --abi mips --tarball "$WORK/busybox-9.9.9.tar.bz2"
check "unknown ABI is refused" '[ $RC -ne 0 ] && echo "$OUTPUT" | grep -q "unknown ABI"'

run "$WORK/SOURCE.good" --tarball "$WORK/busybox-9.9.9.tar.bz2"
check "missing NDK is refused" '[ $RC -ne 0 ] && echo "$OUTPUT" | grep -q "no NDK"'

run "$WORK/SOURCE.good" --ndk "$WORK/ndk-bad" --tarball "$WORK/busybox-9.9.9.tar.bz2"
check "NDK with the wrong revision is refused" '[ $RC -ne 0 ] && echo "$OUTPUT" | grep -q "does not match the pinned 29.0.14206865"'

# Static checks on the committed pins.
# shellcheck disable=SC1091
( . "$ROOT/third_party/busybox/SOURCE" && [ "${#BUSYBOX_SHA256}" -eq 64 ] && case "$BUSYBOX_SHA256" in *[!0-9a-f]*) false ;; esac \
    && case "$BUSYBOX_URL" in https://busybox.net/downloads/busybox-"$BUSYBOX_VERSION".tar.bz2) true ;; *) false ;; esac )
check "committed SOURCE is a 64-hex pin for the matching busybox.net URL" '[ $? -eq 0 ]'
check "committed config is for the pinned version" 'grep -q "^# Busybox version: $(sed -n s/^BUSYBOX_VERSION=//p "$ROOT/third_party/busybox/SOURCE")\$" "$ROOT/third_party/busybox/busybox.config"'
check "committed config is a static build" 'grep -q "^CONFIG_STATIC=y" "$ROOT/third_party/busybox/busybox.config"'
check "committed config embeds no build timestamp" '! grep -qE "^# (Mon|Tue|Wed|Thu|Fri|Sat|Sun) " "$ROOT/third_party/busybox/busybox.config"'
check "SHA256SUMS lines are well formed" '! grep -vE "^[0-9a-f]{64}  busybox-(arm64-v8a|armeabi-v7a|x86_64|x86)$" "$ROOT/scripts/busybox/SHA256SUMS"'

exit "$fail"
