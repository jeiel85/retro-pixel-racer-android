"""The letters the pictures are made with: Black Han Sans (OFL), cut to one bit, and Galmuri (OFL), which is drawn in pixels already."""
import glob, os
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from fontTools.ttLib import TTFont

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BIG = os.environ.get("BLACK_HAN_SANS", "D:/Project/pangnova/node_modules/@fontsource/black-han-sans/files")
PIX = os.environ.get("GALMURI", "D:/Project/astraea-vale/node_modules/galmuri/dist")
_cmap, _fonts = {}, {}

def _part(c):
    """The npm package keeps the font in a hundred parts: finds the one with this letter, as a ttf."""
    if not _cmap:
        for f in sorted(glob.glob(BIG + "/*-400-normal.woff2")):
            for k in TTFont(f, lazy=True).getBestCmap(): _cmap.setdefault(chr(k), f)
    f = _cmap.get(c)
    if f is None: return None
    out = os.path.join(HERE, "build", "fonts", os.path.basename(f).replace(".woff2", ".ttf"))
    if not os.path.exists(out):
        os.makedirs(os.path.dirname(out), exist_ok=True); t = TTFont(f); t.flavor = None; t.save(out)
    return out

def big(c, size, cut=118):
    """One letter as (bits, how far it goes on, top): bits are cut from a drawing four times as fine."""
    p = _part(c)
    if p is None: return None
    f = _fonts.setdefault((p, size), ImageFont.truetype(p, size * 4)); adv = f.getlength(c) / 4
    im = Image.new("L", (int(adv * 4) + size * 2, size * 6), 0); ImageDraw.Draw(im).text((size // 2 * 4 // 4, size * 4), c, 255, font=f, anchor="ls")
    a = np.asarray(im.resize((im.width // 4, im.height // 4), Image.BOX)) > cut
    ox = size // 2 // 4
    return a, adv, ox, size  # (the base line is `size` rows down)

def line(s, size, gap=0, cut=118):
    """A word in the big letters, cut close."""
    out = []; x = 0.0
    for c in s:
        if c == " ": x += size * .28; continue
        g = big(c, size, cut)
        if g is None: raise SystemExit(f"no letter {c!r}")
        out.append((round(x), g)); x += g[1] + gap
    a = np.zeros((size * 6 // 4 + 4, int(x) + size), bool)
    for at, (b, _, ox, _) in out:
        h = min(b.shape[0], a.shape[0]); w = min(b.shape[1] - ox, a.shape[1] - at); a[:h, at:at + w] |= b[:h, ox:ox + w]
    ys = np.where(a.any(1))[0]; xs = np.where(a.any(0))[0]
    return a[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1]

def bdf(name):
    """{letter: (bits, going on, left, bottom)}, ascent, descent"""
    out = {}; asc = desc = 0; c = None; rows = None
    for l in open(f"{PIX}/{name}.bdf", encoding="utf-8", errors="replace"):
        w = l.split()
        if not w: continue
        if w[0] == "FONT_ASCENT": asc = int(w[1])
        elif w[0] == "FONT_DESCENT": desc = int(w[1])
        elif w[0] == "ENCODING": c = int(w[1])
        elif w[0] == "DWIDTH": adv = int(w[1])
        elif w[0] == "BBX": bw, bh, bx, by = map(int, w[1:5])
        elif w[0] == "BITMAP": rows = []
        elif w[0] == "ENDCHAR":
            if c is not None and c >= 0:
                a = np.zeros((bh, bw), bool)
                for y, h in enumerate(rows[:bh]):
                    v = int(h, 16); n = len(h) * 4
                    for x in range(bw): a[y, x] = v >> (n - 1 - x) & 1
                out[chr(c)] = (a, adv, bx, by)
            rows = None
        elif rows is not None: rows.append(w[0])
    return out, asc, desc
