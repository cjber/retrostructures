#!/usr/bin/env bash
# Rebuild the store gallery from a real client running the mod on its own Xvfb display.
# Creates a fixed-seed world without structures, places a village into generated chunks and photographs it.
set -euo pipefail
cd "$(dirname "$0")/.."

run=run
mkdir -p "$run/screenshots" "$run/config" "$run/logs"
rm -rf "$run/saves/retrostructures-demo"
rm -f "$run/screenshots/retrostructures.png" "$run/screenshots/command-feedback.png" "$run/screenshots/structure-list.png"
touch "$run/options.txt"
sed -i '/^soundCategory_/d' "$run/options.txt"
for category in master music record weather block hostile neutral player ambient voice; do
  echo "soundCategory_${category}:0.0" >> "$run/options.txt"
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

setsid env RETROSTRUCTURES_CAPTURE=1 LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null SDL_AUDIODRIVER=dummy \
  timeout --signal=TERM --kill-after=15s 1500s \
  xvfb-run -n "$((400 + RANDOM % 400))" -a -s "-screen 0 1600x900x24" nice ./gradlew --no-daemon --max-workers=2 runCaptureClient --console=plain \
  > "$run/capture.log" 2>&1 &
pid=$!
if ! wait "$pid"; then
  tail -n 120 "$run/capture.log" >&2
  exit 1
fi
pid=

if grep -q 'Capture failed' "$run/capture.log" \
  || ! grep -q 'Retrostructures screenshots captured' "$run/capture.log"; then
  tail -n 120 "$run/capture.log" >&2
  echo "Capture run did not finish" >&2
  exit 1
fi

for shot in retrostructures command-feedback structure-list; do
  if [ ! -s "$run/screenshots/${shot}.png" ]; then
    echo "Missing capture run/screenshots/${shot}.png" >&2
    exit 1
  fi
done
mv "$run/screenshots/retrostructures.png" docs/screenshots/retrostructures.png
mv "$run/screenshots/command-feedback.png" docs/screenshots/command-feedback.png
mv "$run/screenshots/structure-list.png" docs/screenshots/structure-list.png

python3 - <<'PY'
from pathlib import Path
from PIL import Image, ImageStat
import sys

expected = ["retrostructures.png", "command-feedback.png", "structure-list.png"]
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
    if image.width < 1280:
        print(f"Rejected {name}: expected at least 1280 px wide, got {image.size}", file=sys.stderr)
        failed = True
    if mean < 35 or spread < 20:
        print(f"Rejected {name}: dark or blank capture", file=sys.stderr)
        failed = True
sys.exit(1 if failed else 0)
PY
echo "Captured retrostructures command-feedback structure-list"
