"""assets/fonts/*.fnt and *.png: letters of one bit, only those the game uses (read from view/Words.kt).   python tools/letters.py"""
import re, shutil
import numpy as np
from PIL import Image
import faces

text = open("game/src/main/kotlin/com/jeiel85/retropixelracer/view/Words.kt", encoding="utf-8").read()
ASCII = [chr(c) for c in range(32, 127)]
KO = sorted(set(re.findall("[가-힣]", " ".join(re.findall(r'"([^"]*)"', text)))) | set("레트로픽셀이서"))
def pack(name, size, base, glyphs):
    """glyphs: letter -> (bits, going on, left, top above the base line)"""
    area = sum((g[0].shape[0] + 1) * (g[0].shape[1] + 1) for g in glyphs.values()); w = 128
    while w * w * .82 < area: w *= 2
    at = {}; x = y = 1; row = 0
    for c, g in sorted(glyphs.items(), key=lambda e: -e[1][0].shape[0]):
        h, b = g[0].shape
        if x + b + 1 > w: x = 1; y += row + 1; row = 0
        at[c] = (x, y); x += b + 1; row = max(row, h)
    tall = 32
    while tall < y + row + 1: tall *= 2
    a = np.zeros((tall, w, 4), np.uint8); a[..., :3] = 255; out = [f'info face="{name}" size={size} bold=0 italic=0 charset="" unicode=1 stretchH=100 smooth=0 aa=1 padding=0,0,0,0 spacing=1,1', f"common lineHeight={size + 2} base={base} scaleW={w} scaleH={tall} pages=1 packed=0", f'page id=0 file="{name}.png"', f"chars count={len(glyphs)}"]
    for c, (b, adv, left, top) in sorted(glyphs.items()):
        gx, gy = at[c]; h, bw = b.shape; a[gy:gy + h, gx:gx + bw, 3] = b * 255; out.append(f"char id={ord(c)} x={gx} y={gy} width={bw} height={h} xoffset={left} yoffset={base - top} xadvance={adv} page=0 chnl=15")
    Image.fromarray(a).save(f"assets/fonts/{name}.png", optimize=True); open(f"assets/fonts/{name}.fnt", "w", encoding="utf-8", newline="\n").write("\n".join(out) + "\n"); print(name, len(glyphs), "letters", w, "x", tall)
def pixels(name, bdf, size, base):
    g, asc, _ = faces.bdf(bdf); out = {}
    for c in ASCII + KO + list("·×…▲▼◀▶₩€£¥฿₫₹₱₺₽₴₪₦₡¢"):
        if c in g: b, adv, left, low = g[c]; out[c] = (b, adv, left, low + b.shape[0])
        elif c not in "฿₫₹₱₺₽₴₪₦₡": print(name, "has no", c)
    pack(name, size, base, out)
def blocks(name, size, letters, gap=0, cut=118):
    out = {" ": (np.zeros((1, 1), bool), round(size * .28), 0, 1)}
    for c in letters:
        g = faces.big(c, size, cut)
        if g is None:
            if c.strip(): print(name, "has no", c)
            continue
        b, adv, ox, base = g
        if not b.any(): continue
        ys = np.where(b.any(1))[0]; xs = np.where(b.any(0))[0]; cutout = b[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1]; out[c] = (cutout, round(adv) + gap, int(xs[0]) - ox, int(base - ys[0]))
    pack(name, size, size, out)
pixels("small", "Galmuri9", 10, 9); pixels("text", "Galmuri11", 12, 11); pixels("bold", "Galmuri11-Bold", 12, 11)
blocks("big", 28, [c for c in ASCII if c not in " `"] + KO, 1, 158); blocks("mid", 17, [c for c in ASCII if c not in " `"] + KO, 1, 146); blocks("huge", 62, "0123456789")
shutil.copy(faces.PIX + "/LICENSE.txt", "assets/fonts/OFL-Galmuri.txt"); shutil.copy(faces.BIG + "/../LICENSE", "assets/fonts/OFL-BlackHanSans.txt")

# The numbers painted on the roofs: 5 x 7 each, six apart.
D = ["01110 10001 10011 10101 11001 10001 01110", "00100 01100 00100 00100 00100 00100 01110", "01110 10001 00001 00110 01000 10000 11111", "11110 00001 00001 01110 00001 00001 11110", "00010 00110 01010 10010 11111 00010 00010", "11111 10000 11110 00001 00001 10001 01110", "00110 01000 10000 11110 10001 10001 01110", "11111 00001 00010 00100 01000 01000 01000", "01110 10001 10001 01110 10001 10001 01110", "01110 10001 10001 01111 00001 00010 01100"]
a = np.zeros((8, 64, 4), np.uint8); a[..., :3] = 255
for d, rows in enumerate(D):
    for y, r in enumerate(rows.split()):
        for x, v in enumerate(r): a[y, d * 6 + x, 3] = 255 * int(v)
Image.fromarray(a).save("assets/gfx/digits.png")

# The name of the game in three lines, leaning forward, in thick letters.
def logo(lines, size, name, faces_=((255, 250, 226), (255, 214, 92), (246, 142, 42), (214, 66, 38))):
    bits = [faces.line(l, size, 1) for l in lines]; W = max(b.shape[1] for b in bits) + 40; H = sum(b.shape[0] for b in bits) + 5 * (len(bits) - 1) + 14; m = np.zeros((H, W), bool); rows = np.zeros(H); y = 4
    for n, b in enumerate(bits):
        h, w = b.shape; x0 = (W - w) // 2
        for k in range(h): lean = round((H / 2 - (y + k)) * .22); m[y + k, x0 + lean:x0 + lean + w] |= b[k]; rows[y + k] = k / h
        y += h + 5
    out = np.zeros((H, W, 4), np.uint8); dark = (36, 26, 44, 255); deep = (122, 32, 34, 255)
    def roll(a, dx, dy): r = np.zeros_like(a); r[max(0, dy):H + min(0, dy), max(0, dx):W + min(0, dx)] = a[max(0, -dy):H - max(0, dy), max(0, -dx):W - max(0, dx)]; return r
    thick = m.copy()
    for k in range(1, 5): thick |= roll(m, k // 2 + k % 2 * 0, k)
    fat = thick.copy()
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1): fat |= roll(thick, dx, dy)
    out[fat] = dark; out[thick] = deep
    for y in range(H):
        for x in np.where(m[y])[0]:
            f = rows[y] * 3.4 - .2 + ((x + y) % 2) * .28; c = faces_[int(np.clip(f, 0, len(faces_) - 1))]; out[y, x] = (*c, 255)
    edge = m & ~roll(m, 0, 1); out[edge] = (255, 255, 246, 255)
    ys = np.where(out[..., 3].any(1))[0]; xs = np.where(out[..., 3].any(0))[0]; Image.fromarray(out[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1]).save(f"assets/gfx/{name}.png", optimize=True); print(name, xs[-1] - xs[0] + 1, "x", ys[-1] - ys[0] + 1)
logo(["RETRO", "PIXEL", "RACER"], 58, "logo-en"); logo(["레트로", "픽셀", "레이서"], 58, "logo-ko")
