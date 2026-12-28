#!/usr/bin/env bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/com/termux/victor/studio/Studio{Text,Project,Code}.java tests/studio/*Test.java
for test in StudioTextTest StudioProjectTest StudioCodeTest; do
    java -ea -cp "$out" "com.termux.victor.studio.$test"
done
