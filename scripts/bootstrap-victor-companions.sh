#!/usr/bin/env bash
# Create the owner's seven optional Termux companion forks. Never modifies
# existing repositories, Android package identities, signing keys or releases.
set -Eeuo pipefail

owner="Victorious93"
pairs=(
  "termux/termux-x11|VictorX11"
  "termux/termux-gui|VictorGUI"
  "termux/termux-float|VictorFloat"
  "termux/termux-widget|VictorWidget"
  "termux/termux-boot|VictorBoot"
  "termux/termux-styling|VictorStyling"
  "termux/termux-api|VictorAPI"
)
mode="${1:---dry-run}"
if [[ "$mode" != "--create" && "$mode" != "--dry-run" || "$#" -gt 1 ]]; then
  printf 'Usage: bash scripts/bootstrap-victor-companions.sh [--dry-run|--create]\n' >&2
  exit 2
fi

if [[ "$mode" == "--dry-run" ]]; then
  printf 'Dry run: no network calls or repositories will be created.\n'
  for pair in "${pairs[@]}"; do
    IFS='|' read -r upstream name <<< "$pair"
    printf 'gh repo fork %q --clone=false --fork-name %q\n' "$upstream" "$name"
  done
  exit 0
fi

command -v gh >/dev/null || {
  printf 'GitHub CLI (gh) is required. See https://cli.github.com/\n' >&2
  exit 3
}
gh auth status >/dev/null
login="$(gh api user --jq .login)"
if [[ "${login,,}" != "${owner,,}" ]]; then
  printf 'Authenticated GitHub user %s is not the required account %s. Aborting.\n' "$login" "$owner" >&2
  exit 4
fi

for pair in "${pairs[@]}"; do
  IFS='|' read -r upstream name <<< "$pair"
  target="$owner/$name"
  if gh repo view "$target" >/dev/null 2>&1; then
    parent="$(gh repo view "$target" --json parent --jq '.parent.nameWithOwner // ""')"
    if [[ "${parent,,}" != "${upstream,,}" ]]; then
      printf 'STOP: %s exists but is not a fork of %s. No changes made to it.\n' "$target" "$upstream" >&2
      exit 5
    fi
    printf 'Already correctly forked: %s\n' "$target"
    continue
  fi
  printf 'Forking %s as %s...\n' "$upstream" "$target"
  gh repo fork "$upstream" --clone=false --fork-name "$name"
  # GitHub can finish the fork asynchronously; verify upstream parent.
  matched=false
  for attempt in {1..12}; do
    parent="$(gh repo view "$target" --json parent --jq '.parent.nameWithOwner // ""' 2>/dev/null || true)"
    if [[ "${parent,,}" == "${upstream,,}" ]]; then matched=true; break; fi
    if (( attempt < 12 )); then sleep 2; fi
  done
  if [[ "$matched" != true ]]; then
    printf 'Could not verify parent for %s. Check on GitHub before continuing.\n' "$target" >&2
    exit 6
  fi
  printf 'Verified fork: %s <- %s\n' "$target" "$upstream"
done
printf 'Finished. No APKs were built or signed by this script.\n'
