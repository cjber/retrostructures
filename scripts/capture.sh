#!/usr/bin/env bash
# Rebuild docs/screenshots from a fresh fixed-seed flat world with the mod loaded.
# Runs the client on its own Xvfb display, never on the user's desktop, and needs Java 25 or newer.
set -euo pipefail
cd "$(dirname "$0")/.."

shots=(
  preview
  village-placed
  outpost-placed
  structure-list
)
rm -rf run/saves/retrostructures-demo
rm -f run/config/retrostructures.json
rm -rf run/screenshots
mkdir -p run/screenshots run/logs docs/screenshots
for shot in "${shots[@]}"; do
  rm -f "run/screenshots/${shot}.png"
  rm -f "docs/screenshots/${shot}.png"
done

pid=
cleanup() {
  set +e
  trap - EXIT INT TERM
  if [ -n "$pid" ]; then
    kill -- -"$pid" 2>/dev/null
    sleep 1
    kill -9 -- -"$pid" 2>/dev/null
    wait "$pid" 2>/dev/null
  fi
}
trap cleanup EXIT INT TERM

setsid env RETROSTRUCTURES_CAPTURE=1 LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null \
  timeout --signal=TERM --kill-after=15s 900s \
  xvfb-run -a -s "-screen 0 1600x900x24" nice ./gradlew --no-daemon runCaptureClient --console=plain \
  > run/capture.log 2>&1 &
pid=$!
if ! wait "$pid"; then
  tail -n 100 run/capture.log >&2
  exit 1
fi
pid=

if grep -q 'Capture failed' run/capture.log \
  || ! grep -q 'Retrostructures screenshots captured' run/capture.log; then
  tail -n 100 run/capture.log >&2
  echo "Capture run did not finish" >&2
  exit 1
fi

for shot in "${shots[@]}"; do
  if [ ! -s "run/screenshots/${shot}.png" ]; then
    echo "Missing capture run/screenshots/${shot}.png" >&2
    exit 1
  fi
  mv "run/screenshots/${shot}.png" "docs/screenshots/${shot}.png"
done

python3 - <<'PY'
from pathlib import Path
from PIL import Image, ImageStat
import sys

expected = [
    "preview.png",
    "village-placed.png",
    "outpost-placed.png",
    "structure-list.png",
]
failed = False
for name in expected:
    path = Path("docs/screenshots") / name
    if not path.is_file():
        print(f"Missing capture: {path}", file=sys.stderr)
        failed = True
        continue
    image = Image.open(path).convert("RGB")
    mean = sum(ImageStat.Stat(image).mean) / 3
    spread = max(ImageStat.Stat(image).stddev)
    print(f"{name}: {image.width}x{image.height}, mean brightness {mean:.1f}, spread {spread:.1f}")
    if image.width < 1600 or image.height < 900:
        print(f"Rejected {name}: expected at least 1600x900, got {image.size}", file=sys.stderr)
        failed = True
    if mean < 45 or spread < 20:
        print(f"Rejected {name}: dark or blank capture", file=sys.stderr)
        failed = True
extra = sorted(p.name for p in Path("docs/screenshots").glob("*.png") if p.name not in expected)
if extra:
    print(f"Unreferenced screenshots present: {', '.join(extra)}", file=sys.stderr)
    failed = True
sys.exit(1 if failed else 0)
PY
echo "Captured ${shots[*]}"
