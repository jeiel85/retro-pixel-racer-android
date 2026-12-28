"""Pictures for the README, the site and the shop, put together from frames of the game itself.

tools/store.py : needs build/shots/r<round>/*.png, taken with `film` (tools/film.sh does the same into build/film); which frame of each is used stands in PICK.
For the shop's own screens: build/shop/<name>/*.png, filmed with SIZE=1080x1920 (desktop/.../Desktop.kt), chosen in SHOP; without that folder they are left as they are.
Writes docs/screens.png (six rounds side by side, a pixel of the game a pixel of the picture) and store-graphics/play-console-current/feature_graphic_1024.png.
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "build/shots"
PICK = {0: 4, 1: 5, 2: 9, 3: 4, 4: 4, 5: 9}
WIDE = (0, 4, 6, 366)   # the feature graphic: round, frame, and where the piece of it begins (171 x 125 pixels)

def frame(r, n): return Image.open(sorted((SHOTS / f"r{r}").glob("*.png"))[n]).convert("RGB")

ims = [frame(r, n) for r, n in PICK.items()]
w, h = ims[0].size
gap = 6
s = Image.new("RGB", (len(ims) * (w + gap) - gap, h), (28, 26, 42))
for i, im in enumerate(ims): s.paste(im, (i * (w + gap), 0))
s.quantize(160, dither=0).save(ROOT / "docs/screens.png", optimize=True)

# 1024 x 500: a piece of the game at four times its size on the right, running out in dots into the dark, where the name stands.
r, n, x0, y0 = WIDE
night = (28, 26, 42); at = 85
small = Image.new("RGB", (256, 125), night)
small.paste(frame(r, n).crop((x0, y0, x0 + 171, y0 + 125)), (at, 0))
px = small.load()
def bayer(x, y): return ((x & 1) ^ (y & 1)) * .5 + (y & 1) * .25 + (((x >> 1) & 1) ^ ((y >> 1) & 1)) * .125 + ((y >> 1) & 1) * .0625
for x in range(at, at + 48):
    for y in range(125):
        if bayer(x, y) + .03 > (x - at) / 48: px[x, y] = night
a = small.resize((1024, 500), 0).convert("RGBA")
logo = Image.open(ROOT / "assets/gfx/logo-en.png").convert("RGBA")
logo = logo.crop(logo.getbbox())
logo = logo.resize((logo.width * 2, logo.height * 2), 0)
a.alpha_composite(logo, (32, (500 - logo.height) // 2))
a.convert("RGB").save(ROOT / "store-graphics/play-console-current/feature_graphic_1024.png", optimize=True)

# The shop's screens, 1080 x 1920: a pixel of the game is four of the picture.
SHOP = ["r0/008", "r7/006", "r9/000", "ko/09-pick", "day/003", "ko/03-garage", "win/001"]
if (ROOT / "build/shop").is_dir():
    out = ROOT / "store-graphics/play-console-current/screens"; out.mkdir(exist_ok=True)
    for i, n in enumerate(SHOP):
        im = Image.open(ROOT / f"build/shop/{n}.png").convert("RGB")
        im.resize((im.width * 4, im.height * 4), 0).save(out / f"{i + 1}.png", optimize=True)
