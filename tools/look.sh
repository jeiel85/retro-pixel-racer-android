#!/bin/bash
# tools/look.sh <round> <seed> <second> ... [title] : the road without words, build/look/sheet.png. (After a change of code: ./gradlew --offline :desktop:path first.)
cd "$(dirname "$0")/../assets" || exit 1
mkdir -p ../build/look; rm -f ../build/look/r$1-*.png
java -Xmx500m -cp "$(cat ../desktop/build/classpath.txt)" com.jeiel85.retropixelracer.DesktopKt look ../build/look "$@" 2>&1 | grep -v WARNING || exit 1
python - "$1" <<'PY'
import glob, sys
from PIL import Image
f=sorted(glob.glob(f"../build/look/r{sys.argv[1]}-*.png")); im=[Image.open(p).convert("RGB") for p in f]; w,h=im[0].size; s=Image.new("RGB",(len(im)*(w+6),h))
for i,p in enumerate(im): s.paste(p,(i*(w+6),0))
s.save(f"../build/look/sheet{sys.argv[1]}.png")
PY
