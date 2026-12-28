#!/usr/bin/env bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/com/termux/victor/studio/Studio{Text,Project}.java tests/studio/*Test.java
for test in StudioTextTest StudioProjectTest; do
    java -ea -cp "$out" "com.termux.victor.studio.$test"
done
