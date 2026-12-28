"""assets/gfx/signs.png and signs.txt: everything along the road that has something written on it. All firms and places are made up.   python tools/signs.py"""
import os, random
import numpy as np
from PIL import Image, ImageDraw
import faces

def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
INK, CREAM, RED, GOLD, BLUE, GREEN, SKY, PINE = map(rgb, ("23242C", "EFE8D6", "D64226", "F0B43A", "2F6FA8", "2F7A56", "8CC4D8", "1F4E48"))
ATLAS = Image.new("RGBA", (512, 512), (0, 0, 0, 0)); PLACES = []; at = [1, 1, 0]
def put(name, im):
    if at[0] + im.width + 1 > 512: at[0] = 1; at[1] += at[2] + 2; at[2] = 0
    ATLAS.paste(im, (at[0], at[1])); PLACES.append(f"{name} {at[0]} {at[1]} {im.width} {im.height}"); at[0] += im.width + 2; at[2] = max(at[2], im.height)
def sheet(w, h, c): return Image.new("RGBA", (w, h), c + (255,))
def ink(im, s, size, x, y, c, shade=None):
    """Written with its middle at (x, y)."""
    a = faces.line(s, size, 0, 118 if size > 22 else 140); m = Image.fromarray((a * 255).astype(np.uint8)); p = (round(x - m.width / 2), round(y - m.height / 2))
    if m.width > im.width - 2: raise SystemExit(f"{s}: {m.width} > {im.width}")
    if shade: im.paste(shade + (255,), (p[0] + 1, p[1] + 1), m)
    im.paste(c + (255,), p, m)
def rim(im, c, n=2): ImageDraw.Draw(im).rectangle((0, 0, im.width - 1, im.height - 1), outline=c + (255,), width=n)

# Arrows on the outside of a bend.
for name, way in (("left", -1), ("right", 1)):
    im = sheet(24, 16, RED); d = ImageDraw.Draw(im)
    for k in (-7, 1):
        x = 12 + k; d.line((x - way * 2 + (2 if way > 0 else 4), 2, x + way * 3 + 3, 7.5), CREAM + (255,), 3); d.line((x + way * 3 + 3, 8, x - way * 2 + (2 if way > 0 else 4), 13.5), CREAM + (255,), 3)
    put(name, im)
# Boards.
boards = [("돌고래타이어", BLUE, CREAM, SKY), ("쌩쌩오일", GOLD, RED, CREAM), ("번개배터리", INK, GOLD, RED), ("삼거리기사식당", CREAM, RED, INK), ("달빛주유소", PINE, CREAM, GOLD), ("은하건어물", CREAM, BLUE, SKY), ("으뜸정비", RED, CREAM, GOLD)]
for n, (s, bg, fg, third) in enumerate(boards):
    im = sheet(132, 44, bg); d = ImageDraw.Draw(im); size = 26 if len(s) <= 5 else (21 if len(s) == 6 else 18)
    if n == 0: d.rectangle((0, 34, 131, 43), third + (255,)); [d.line((x, 34, x + 5, 43), bg + (255,), 2) for x in range(0, 132, 12)]
    if n == 1: d.polygon([(0, 43), (0, 26), (131, 38), (131, 43)], third + (255,))
    if n == 2: d.polygon([(7, 4), (16, 4), (11, 18), (19, 18), (5, 40), (9, 24), (2, 24)], third + (255,))
    if n in (3, 5): d.rectangle((0, 0, 131, 4), third + (255,)); d.rectangle((0, 39, 131, 43), third + (255,))
    if n == 4: d.ellipse((4, 6, 22, 24), third + (255,)); d.ellipse((10, 3, 26, 19), bg + (255,))
    if n == 6: [d.rectangle((x, 36, x + 5, 43), CREAM + (255,)) for x in range(0, 132, 12)]
    ink(im, s, size, 66 + (9 if n in (2, 4) else 0), 21 if n in (0, 1, 6) else 22, fg, INK if n in (0, 6) else None); put(f"board{n}", im)
# Green signs.
ways = [("휴게소", "2km"), ("해수욕장", "5km"), ("읍내", "3km"), ("전망대", "4km"), ("장터", "1km")]
for n, (a, b) in enumerate(ways):
    im = sheet(84, 42, GREEN); rim(im, CREAM); ink(im, a, 19, 42, 14, CREAM); ink(im, b, 13, 48, 31, CREAM); d = ImageDraw.Draw(im); d.line((19, 26, 19, 36), CREAM + (255,), 3); d.polygon([(19, 22), (13, 29), (25, 29)], CREAM + (255,)); put(f"way{n}", im)
# Signs up the front of a town house.
shops = [("노래방", RED, CREAM), ("치킨", GOLD, INK), ("약국", CREAM, GREEN), ("분식", RED, GOLD), ("세탁소", BLUE, CREAM), ("미용실", CREAM, RED), ("만화방", INK, GOLD), ("당구장", GREEN, CREAM), ("국밥", INK, CREAM), ("여관", BLUE, GOLD)]
for n, (s, bg, fg) in enumerate(shops):
    im = sheet(26, 70, bg); rim(im, fg, 1)
    for k, c in enumerate(s): ink(im, c, 20 if len(s) == 3 else 22, 13, 70 * (k + .5) / len(s) + (1 if k == 0 else 0), fg)
    put(f"shop{n}", im)
# Gates.
def gate(name, s, bg, fg):
    im = sheet(196, 34, bg); d = ImageDraw.Draw(im)
    for y in range(0, 34, 6):
        for x in range(0, 30, 6):
            if (x + y) // 6 % 2 == 0: d.rectangle((x, y, x + 5, y + 5), CREAM + (255,)); d.rectangle((190 - x, y, 195 - x, y + 5), CREAM + (255,))
    ink(im, s, 32, 98, 17, fg); put(name, im)
gate("start", "출발", INK, GOLD); gate("finish", "결승", INK, GOLD)
# (Every place that a race asks for, as Rules.kt has them.)
import re; from pathlib import Path
for c in sorted({int(n) for l in re.findall(r"CUTS = intArrayOf\(([\d, ]+)\)", (Path(__file__).resolve().parent.parent / "game/src/main/kotlin/com/jeiel85/retropixelracer/core/Rules.kt").read_text(encoding="utf-8")) for n in l.split(",")}, reverse=True): gate(f"cut{c}", f"{c}위", RED, CREAM)
ATLAS.save("assets/gfx/signs.png", optimize=True)
open("assets/gfx/signs.txt", "w").write("\n".join(PLACES) + "\n")
print(len(PLACES), "signs, down to row", at[1] + at[2])
