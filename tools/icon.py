"""The icon: the red car on the evening road, drawn at one pixel to a dp and made larger. Writes the adaptive icon, the ones for Android 7, and the 512 for the shop.   python tools/icon.py"""
from pathlib import Path
import numpy as np
from PIL import Image
import cars
RES = Path("app/src/main/res"); S = 108
def bayer(x, y): return ((x & 1) ^ (y & 1)) * .5 + (y & 1) * .25 + (((x >> 1) & 1) ^ ((y >> 1) & 1)) * .125 + ((y >> 1) & 1) * .0625
def back():
    im = np.zeros((S, S, 3), np.uint8); hor = 46; sky = [(43, 58, 108), (140, 82, 110), (226, 112, 78), (255, 178, 86)]; hx = 54
    for y in range(S):
        for x in range(S):
            b = bayer(x, y)
            if y < hor:
                k = min(2.999, max(0, y / hor * 3)); i = int(k); f = k - i; c = sky[i + 1] if f > b else sky[i]
                if (x - 54) ** 2 + (y - 38) ** 2 < 19 ** 2: c = (255, 232, 150) if (y < 40 or (y // 2) % 2 == 0) else c
                if y > hor - 5 - 4 * abs(np.sin(x * .11)) - 3 * abs(np.sin(x * .047 + 1)): c = (92, 58, 92)
            else:
                d = (y - hor + 1) / (S - hor); half = 5 + d * 58; u = (x - hx) / half; z = 1 / d
                if abs(u) < 1: c = (74, 70, 84) if (int(z * 9) % 2) else (68, 64, 78)
                else: c = (196, 120, 62) if (int(z * 6) % 2) else (178, 104, 58)
                if .93 < abs(u) < 1.10: c = (214, 66, 38) if int(z * 7) % 2 else (243, 233, 210)
                if abs(abs(u) - .33) < .025 + .01 * d and int(z * 5) % 2: c = (255, 236, 190)
            im[y, x] = c
    return im
def car():
    m = cars.build()[0]; img = cars.picture(m, (222, 64, 36), (1.5, 4.3, -8.6), (.05, .30, .1), (S, S), 37); empty = cars.picture(_none(), (0, 0, 0), (0, 1, -5), (0, 0, 0), (S, S)); a = (img != empty).any(2); out = np.zeros((S, S, 4), np.uint8); out[a, :3] = img[a]; out[a, 3] = 255
    # The one on the roof.
    e = np.zeros_like(a); e[1:] |= a[:-1]; e[:-1] |= a[1:]; e[:, 1:] |= a[:, :-1]; e[:, :-1] |= a[:, 1:]; edge = e & ~a; out[edge] = (28, 22, 34, 255); return out, a
def _none():
    class M: t = []
    return M()
def flames(im, a):
    """Fire from under the tail, down the road."""
    ys, xs = np.where(a); y0 = ys.max() - 5
    for cx, w in ((int(xs.min() + (xs.max() - xs.min()) * .30), 5), (int(xs.min() + (xs.max() - xs.min()) * .62), 5)):
        for y in range(y0, S):
            d = (y - y0) / (S - y0)
            for x in range(cx - w - int(d * 3), cx + w + int(d * 3) + 1):
                if im[y, x, 3] or bayer(x, y) + .10 < d * 1.15: continue
                k = abs(x - cx + d * 2) / (w + d * 3) + d * .9; im[y, x] = (*((255, 250, 220) if k < .45 else (255, 214, 74) if k < .85 else (240, 130, 38) if k < 1.3 else (214, 66, 38)), 255)
def big(a, k): return Image.fromarray(a).resize((S * k, S * k), 0)
b = back(); f, mask = car(); flames(f, mask)
nod = RES / "drawable-nodpi"; nod.mkdir(parents=True, exist_ok=True); big(b, 4).save(nod / "ic_back.webp", lossless=True); big(f, 4).save(nod / "ic_car.webp", lossless=True)
mono = np.zeros((S, S, 4), np.uint8); light = f[..., :3].astype(int).sum(2); mono[mask & ~((light < 190))] = 255; big(mono, 4).save(nod / "ic_mono.webp", lossless=True)
full = Image.fromarray(b).convert("RGBA"); full.alpha_composite(Image.fromarray(f)); cut = full.crop((18, 18, 90, 90))
for d, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)): p = RES / f"mipmap-{d}"; p.mkdir(exist_ok=True); cut.resize((720, 720), 0).resize((px, px), Image.LANCZOS).save(p / "ic_launcher.webp", quality=92)
full.crop((22, 22, 86, 86)).resize((512, 512), 0).convert("RGB").save("store-graphics/play-console-current/ic_launcher_512.png", optimize=True)
