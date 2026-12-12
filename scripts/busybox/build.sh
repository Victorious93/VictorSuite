#!/usr/bin/env bash
# Reproducible static BusyBox build for Android (phase 4 of docs/TERMINAL_ASSISTANT_BUSYBOX_PLAN.md).
#
#   scripts/busybox/build.sh --ndk /path/to/android-ndk-r29 [--abi arm64-v8a] [--out DIR] [--tarball FILE]
#
# Fails closed: the source tarball must match the pinned SHA-256 in third_party/busybox/SOURCE, the NDK
# must be the revision pinned by ndkVersion in gradle.properties, the committed config must already be
# self-consistent, and the result must match scripts/busybox/SHA256SUMS when that file lists the ABI.
# Output is NOT bundled into the APK by this script.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
SOURCE_FILE="${BUSYBOX_SOURCE_FILE:-$ROOT/third_party/busybox/SOURCE}"
CONFIG_FILE="${BUSYBOX_CONFIG_FILE:-$ROOT/third_party/busybox/busybox.config}"
SUMS_FILE="${BUSYBOX_SUMS_FILE:-$ROOT/scripts/busybox/SHA256SUMS}"
GRADLE_PROPS="${BUSYBOX_GRADLE_PROPERTIES:-$ROOT/gradle.properties}"

ABI="arm64-v8a"
API=21
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
OUT="$ROOT/build/busybox"
TARBALL=""
VERIFY_ONLY=0

die() { echo "busybox build: $*" >&2; exit 1; }
usage() { sed -n '2,10p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit "${1:-0}"; }

while [ $# -gt 0 ]; do
    case "$1" in
        --abi) ABI="${2:?--abi needs a value}"; shift 2 ;;
        --ndk) NDK="${2:?--ndk needs a path}"; shift 2 ;;
        --out) OUT="${2:?--out needs a path}"; shift 2 ;;
        --tarball) TARBALL="${2:?--tarball needs a file}"; shift 2 ;;
        --verify-source-only) VERIFY_ONLY=1; shift ;;
        -h|--help) usage 0 ;;
        *) usage 2 ;;
    esac
done

# Only the ABI that was actually built and smoke-tested is accepted.
case "$ABI" in
    arm64-v8a) TRIPLE="aarch64-linux-android"; KARCH="arm64" ;;
    armeabi-v7a|x86_64|x86) die "ABI '$ABI' is not built or tested yet (arm64-v8a first, see plan Q10)" ;;
    *) die "unknown ABI '$ABI'" ;;
esac

[ -f "$SOURCE_FILE" ] || die "missing $SOURCE_FILE"
# shellcheck disable=SC1090
. "$SOURCE_FILE"
for v in BUSYBOX_VERSION BUSYBOX_URL BUSYBOX_SHA256; do
    [ -n "${!v:-}" ] || die "$v is not set in $SOURCE_FILE"
done
case "$BUSYBOX_SHA256" in
    *[!0-9a-f]*|"") die "BUSYBOX_SHA256 is not a lowercase hex digest" ;;
esac
[ "${#BUSYBOX_SHA256}" -eq 64 ] || die "BUSYBOX_SHA256 must be 64 hex characters"

mkdir -p "$OUT/cache"
if [ -z "$TARBALL" ]; then
    TARBALL="$OUT/cache/busybox-$BUSYBOX_VERSION.tar.bz2"
    if [ ! -f "$TARBALL" ]; then
        echo "downloading $BUSYBOX_URL"
        curl -fsSL --retry 3 -o "$TARBALL.part" "$BUSYBOX_URL"
        mv "$TARBALL.part" "$TARBALL"
    fi
fi
[ -f "$TARBALL" ] || die "tarball not found: $TARBALL"
actual="$(sha256sum "$TARBALL" | awk '{print $1}')"
if [ "$actual" != "$BUSYBOX_SHA256" ]; then
    # Never keep a file that failed the pin where a later run could trust it.
    case "$TARBALL" in "$OUT/cache/"*) rm -f -- "$TARBALL" ;; esac
    die "source SHA-256 mismatch: expected $BUSYBOX_SHA256, got $actual"
fi
echo "source verified: busybox-$BUSYBOX_VERSION ($actual)"
[ "$VERIFY_ONLY" -eq 0 ] || exit 0

[ -n "$NDK" ] || die "no NDK: pass --ndk or set ANDROID_NDK_HOME"
[ -f "$NDK/source.properties" ] || die "not an NDK directory: $NDK"
want="$(sed -n 's/^ndkVersion=//p' "$GRADLE_PROPS" | head -1)"
[ -n "$want" ] || die "ndkVersion not found in $GRADLE_PROPS"
have="$(sed -n 's/^Pkg.Revision *= *//p' "$NDK/source.properties" | head -1)"
[ "$have" = "$want" ] || die "NDK revision $have does not match the pinned $want"
TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
[ -x "$TC/$TRIPLE$API-clang" ] || die "missing $TC/$TRIPLE$API-clang (this script needs the Linux x86_64 NDK)"
[ -f "$CONFIG_FILE" ] || die "missing $CONFIG_FILE"

WORK="$(mktemp -d "$OUT/work.XXXXXX")"
trap 'rm -rf -- "$WORK"' EXIT
tar -xjf "$TARBALL" --no-same-owner -C "$WORK"
SRC="$WORK/busybox-$BUSYBOX_VERSION"
[ -d "$SRC" ] || die "tarball did not contain busybox-$BUSYBOX_VERSION/"

export LC_ALL=C TZ=UTC KCONFIG_NOTIMESTAMP=1
cp "$CONFIG_FILE" "$SRC/.config"
# "yes" gets SIGPIPE when make exits; that must not trip pipefail.
( cd "$SRC" && { yes "" || true; } | make oldconfig >/dev/null 2>&1 )
# If oldconfig had to change anything, the committed config is stale: refuse rather than build something else.
if ! diff -q "$CONFIG_FILE" "$SRC/.config" >/dev/null; then
    diff -u "$CONFIG_FILE" "$SRC/.config" | head -40 >&2 || true
    die "committed config is not self-consistent; regenerate third_party/busybox/busybox.config"
fi

( cd "$SRC" && make -j"$(nproc)" ARCH="$KARCH" HOSTCC=gcc \
    CC="$TC/$TRIPLE$API-clang" AR="$TC/llvm-ar" SKIP_STRIP=y busybox >"$WORK/make.log" 2>&1 ) \
    || { tail -30 "$WORK/make.log" >&2; die "make failed"; }

BIN="$OUT/busybox-$ABI"
"$TC/llvm-strip" --strip-all -o "$BIN" "$SRC/busybox"
chmod 0755 "$BIN"
sum="$(sha256sum "$BIN" | awk '{print $1}')"
echo "built $BIN"
echo "$sum  busybox-$ABI"

if [ -f "$SUMS_FILE" ] && grep -q "  busybox-$ABI\$" "$SUMS_FILE"; then
    expected="$(grep "  busybox-$ABI\$" "$SUMS_FILE" | awk '{print $1}')"
    [ "$expected" = "$sum" ] || die "reproducibility check failed for busybox-$ABI: expected $expected, got $sum"
    echo "matches $SUMS_FILE"
else
    echo "note: no recorded checksum for busybox-$ABI in $SUMS_FILE"
fi
