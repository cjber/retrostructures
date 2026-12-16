#!/usr/bin/env bash
# Rebuild docs/screenshots from a fresh flat world with the mod loaded.
# Needs Java 25 or newer and Xvfb for Loom. Removes the local run world and old shots first.
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf run/saves/retrostructures-demo
rm -rf run/screenshots
RETROSTRUCTURES_CAPTURE=1 xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew --no-daemon runClient
mkdir -p docs/screenshots
for shot in preview village-placed outpost-placed structure-list; do
  mv "run/screenshots/${shot}.png" "docs/screenshots/${shot}.png"
done
