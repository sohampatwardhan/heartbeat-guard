#!/usr/bin/env bash
# Fetch the shared design system at the commit pinned in design-system.lock.
#   bash scripts/fetch-design-system.sh
# To work against a local clone instead (for example while editing the design system):
#   DESIGN_SYSTEM_DIR=~/GitRepos/sohampatwardhan bash scripts/fetch-design-system.sh
set -euo pipefail
cd "$(dirname "$0")/.."

sha=$(tr -d '[:space:]' < design-system.lock)
dest=slides/.design-system

if [ -n "${DESIGN_SYSTEM_DIR:-}" ]; then
  ln -sfn "$DESIGN_SYSTEM_DIR" "$dest"
  echo "Using local design system at $DESIGN_SYSTEM_DIR"
  exit 0
fi

if [ -d "$dest/.git" ] && [ "$(git -C "$dest" rev-parse HEAD)" = "$sha" ]; then
  echo "Design system already at $sha"
  exit 0
fi

# A symlink left by the local-clone mode: drop the link only, never its target.
if [ -L "$dest" ]; then
  rm "$dest"
fi
if [ -e "$dest" ]; then
  echo "$dest exists but is not at $sha. Remove it and run this again." >&2
  exit 1
fi

git init -q "$dest"
git -C "$dest" remote add origin https://github.com/sohampatwardhan/sohampatwardhan.git
git -C "$dest" fetch -q --depth 1 origin "$sha"
git -C "$dest" checkout -q FETCH_HEAD
echo "Fetched design system at $sha"
