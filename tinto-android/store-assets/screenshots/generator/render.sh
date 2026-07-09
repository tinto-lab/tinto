#!/usr/bin/env bash
# Regenerate all Play Store screenshots from gen.js using headless Chrome.
# Usage: ./render.sh   (run from this generator/ directory)
set -euo pipefail

CHROME="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/../"   # write PNGs into ../phone, ../tablet-7, ../tablet-10

node "$HERE/gen.js"

render() { # file w h dsf outfile
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars \
    --force-device-scale-factor="$4" --window-size="$2,$3" \
    --screenshot="$5" --default-background-color=00000000 \
    "file://$HERE/html/$1" 2>/dev/null
}

node -e 'require("./manifest.json").forEach(t=>console.log([t.file,t.out,t.w,t.h,t.dsf].join("|")))' \
  --experimental-default-type=commonjs 2>/dev/null \
  || node -e 'const m=require("'"$HERE"'/manifest.json");m.forEach(t=>console.log([t.file,t.out,t.w,t.h,t.dsf].join("|")))' \
| while IFS='|' read -r file out w h dsf; do
    mkdir -p "$OUT/$(dirname "$out")"
    render "$file" "$w" "$h" "$dsf" "$OUT/$out"
    echo "rendered $out"
  done

# Play requires 24-bit PNG with no alpha; Chrome already emits opaque RGB here,
# but flatten defensively if Pillow is available.
if python3 -c "import PIL" 2>/dev/null; then
  python3 - "$OUT" <<'PY'
import sys, glob
from PIL import Image
for f in glob.glob(sys.argv[1]+"/*/[0-9]*.png"):
    im=Image.open(f)
    if im.mode!="RGB":
        bg=Image.new("RGB", im.size, (232,227,220))
        bg.paste(im, mask=im.split()[-1] if im.mode in ("RGBA","LA") else None)
        bg.save(f)
PY
fi
echo "done"
