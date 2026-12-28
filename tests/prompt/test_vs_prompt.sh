#!/usr/bin/env bash
# Regression tests for the default colorful prompt. No network, no device.
# Renders PS1 in an interactive bash on a pseudo-terminal, as root (via unshare -r,
# skipped when unavailable) and as a normal user, then checks the visible text.
set -u
# shellcheck disable=SC2015
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PROMPT="$ROOT/app/src/main/assets/prompt/vs-prompt.bash"
SYS_RC="$ROOT/app/src/main/assets/bash.bashrc"
WORK="$(mktemp -d)"
trap 'rm -rf -- "$WORK"' EXIT
fail=0
pass() { echo "ok:   $1"; }
bad()  { echo "FAIL: $1"; fail=1; }

if bash -n "$PROMPT"; then pass "bash -n prompt script"; else bad "bash -n prompt script"; fi
if bash -n "$SYS_RC"; then pass "bash -n assets/bash.bashrc"; else bad "bash -n assets/bash.bashrc"; fi

HOME_DIR="$WORK/home"
PREFIX_DIR="$WORK/prefix"
REPO="$WORK/repo"
mkdir -p "$HOME_DIR" "$PREFIX_DIR/etc/victorsuite" "$REPO"
cp "$PROMPT" "$PREFIX_DIR/etc/victorsuite/prompt.bash"
# System bashrc as installed: the shipped default plus the prompt block.
cp "$SYS_RC" "$PREFIX_DIR/etc/bash.bashrc"
grep -q 'vs-prompt\[start\]' "$PREFIX_DIR/etc/bash.bashrc" || bad "assets/bash.bashrc lacks the vs-prompt block"

git -C "$REPO" init -q 2>/dev/null
git -C "$REPO" -c user.name=Victorious -c user.email=Victorious93@users.noreply.github.com commit -q --allow-empty -m init
git -C "$REPO" branch -M main

cat > "$WORK/render_pty.py" <<'PY'
import os, pty, select, sys, time
cwd, home = sys.argv[1], sys.argv[2]
env = dict(os.environ)
env["HOME"] = home
env["TERM"] = "xterm-256color"
env.pop("COLORTERM", None)
env.pop("PROMPT_COMMAND", None)
pid, fd = pty.fork()
if pid == 0:
    os.chdir(cwd)
    os.execvpe("bash", ["bash", "--noprofile", "--rcfile", sys.argv[3], "-i"], env)
out = b""
def drain(t):
    global out
    end = time.time() + t
    while time.time() < end:
        r, _, _ = select.select([fd], [], [], 0.1)
        if r:
            try:
                d = os.read(fd, 65536)
            except OSError:
                return
            if not d:
                return
            out += d
drain(1.0)
for line in sys.stdin.buffer.read().split(b"\n"):
    if not line:
        continue
    os.write(fd, line + b"\n")
    drain(1.0)
try:
    os.write(fd, b"exit\n")
except OSError:
    pass
drain(0.4)
sys.stdout.buffer.write(out)
PY

# render <root|user> <cwd> [commands...]: prints the session with escapes stripped.
render() {
    local who=$1 cwd=$2; shift 2
    local rc="$PREFIX_DIR/etc/bash.bashrc"
    local -a pre=()
    [ "$who" = root ] && pre=(unshare -r)
    printf '%s\n' "$@" | "${pre[@]}" python3 "$WORK/render_pty.py" "$cwd" "$HOME_DIR" "$rc" 2>/dev/null \
        | sed -e 's/\x1b\[[0-9;?]*[a-zA-Z]//g' -e 's/[\x01\x02]//g' | tr -d '\r'
}


expect() { # name, expected substring, output
    if printf '%s\n' "$3" | grep -qF -- "$2"; then pass "$1"; else bad "$1"; printf '%s\n' "$3" | sed 's/^/      /'; fi
}
reject() {
    if printf '%s\n' "$3" | grep -qF -- "$2"; then bad "$1"; printf '%s\n' "$3" | sed 's/^/      /'; else pass "$1"; fi
}

export PREFIX="$PREFIX_DIR"

OUT="$(render user "$HOME_DIR")"
expect "non-root shows V-Suite@user" "ok V-Suite@user ~ \$" "$OUT"
reject "non-root does not show root label" "V-Suite@root" "$OUT"

OUT="$(render user "$HOME_DIR" false)"
expect "failed command shows exit status" "x1 V-Suite@user ~ \$" "$OUT"

OUT="$(render user "$REPO")"
expect "non-root in clean git repo shows branch" "V-Suite@user /.../" "$OUT"
expect "clean branch has no star" "(main) \$" "$OUT"

echo change > "$REPO/dirty.txt"
OUT="$(render user "$REPO")"
expect "dirty repo shows star" "(main*) \$" "$OUT"

OUT="$(render user "$WORK")"
reject "outside a repo there is no git segment" "(main" "$OUT"

if unshare -r true 2>/dev/null; then
    OUT="$(render root "$HOME_DIR")"
    expect "root shows V-Suite@root" "ok V-Suite@root ~ #" "$OUT"
    OUT="$(render root "$HOME_DIR" false)"
    expect "root failed command shows exit status" "x1 V-Suite@root ~ #" "$OUT"
    OUT="$(render root "$REPO")"
    expect "root in dirty git repo" "V-Suite@root" "$OUT"
    expect "root dirty branch and #" "(main*) #" "$OUT"
else
    echo "skip: unshare -r unavailable, root rendering not checked"
fi

# git missing: hide git by using a PATH without it.
mkdir -p "$WORK/nogit"
for c in bash sh sed grep tr cat ls id timeout head unshare python3 env dirname mktemp rm mkdir cp; do
    p="$(command -v $c 2>/dev/null)" && ln -sf "$p" "$WORK/nogit/$c"
done
OUT="$(PATH="$WORK/nogit" render user "$REPO")"
expect "git missing still shows the prompt" "V-Suite@user" "$OUT"
reject "git missing shows no git segment" "(main" "$OUT"

# ~/.bashrc runs after etc/bash.bashrc and may set its own PS1.
printf '%s\n' 'PS1="mine> "' > "$HOME_DIR/.bashrc"
# bash --rcfile skips ~/.bashrc, so source it the way bash does for a normal interactive shell.
OUT="$(render user "$HOME_DIR" '. ~/.bashrc')"
expect "user PS1 in ~/.bashrc wins" "mine> " "$OUT"
rm -f "$HOME_DIR/.bashrc"

printf '%s\n' 'export VICTORSUITE_PROMPT=off' > "$HOME_DIR/.bashrc"
OUT="$(render user "$HOME_DIR" '. ~/.bashrc' ':' | tail -n 3)"
reject "VICTORSUITE_PROMPT=off turns the default prompt off" "V-Suite@user" "$OUT"
expect "VICTORSUITE_PROMPT=off restores the previous prompt" "~ \$" "$OUT"
rm -f "$HOME_DIR/.bashrc"

mkdir -p "$HOME_DIR/.victorsuite" && touch "$HOME_DIR/.victorsuite/no-default-prompt"
OUT="$(render user "$HOME_DIR")"
reject "flag file turns the default prompt off" "V-Suite@user" "$OUT"
rm -f "$HOME_DIR/.victorsuite/no-default-prompt"

# The terminal never echoes the readline markers, so check the expanded PS1 directly:
# it must contain \001 ... \002 around colors and never a literal \[ or \].
EXPANDED="$(PREFIX="$PREFIX_DIR" HOME="$HOME_DIR" TERM=xterm-256color bash --noprofile --rcfile "$PREFIX_DIR/etc/bash.bashrc" -i -c 'printf "%s" "${PS1@P}"' 2>/dev/null)"
if printf '%s' "$EXPANDED" | grep -q $'' && printf '%s' "$EXPANDED" | grep -q $''; then
    pass "colors are wrapped in readline markers"
else
    bad "colors are wrapped in readline markers"
fi
if printf '%s' "$EXPANDED" | grep -qF '\[' || printf '%s' "$EXPANDED" | grep -qF '\]'; then bad "literal \[ \] in prompt"; else pass "no literal \[ \] in prompt"; fi
if printf '%s' "$EXPANDED" | grep -q $'\[38;5;'; then pass "256-color escapes used on xterm-256color"; else bad "256-color escapes used on xterm-256color"; fi

exit $fail
