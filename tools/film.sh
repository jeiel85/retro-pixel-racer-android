#!/bin/bash
# tools/film.sh <round> <seed> <from> <until> <every> [new] : the game drives itself; what is seen goes on one sheet, build/film/sheet.png.
# tools/film.sh pages [en] : every screen once, build/pages/sheet.png.
# (After a change of code: ./gradlew --offline :desktop:path first.)
cd "$(dirname "$0")/../assets" || exit 1
if [ "$1" = pages ]; then O=../build/pages; shift; M=pages; else O=../build/film; M=film; fi
rm -rf $O; mkdir -p $O
java -Xmx500m -cp "$(cat ../desktop/build/classpath.txt)" com.jeiel85.retropixelracer.DesktopKt $M $O "$@" 2>&1 | grep -v WARNING
python - $O <<'PY'
import glob, sys
from PIL import Image
f=sorted(glob.glob(sys.argv[1]+"/*.png"))[:18]; im=[Image.open(p).convert("RGB") for p in f]
if im:
    w,h=im[0].size; cols=min(6,len(im)); s=Image.new("RGB",(cols*(w+6),((len(im)+cols-1)//cols)*(h+6)))
    for i,p in enumerate(im): s.paste(p,((i%cols)*(w+6),(i//cols)*(h+6)))
    s.save(sys.argv[1]+"/sheet.png")
PY
