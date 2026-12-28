"""assets/gfx/far-*.png and clouds.png: what stands on the horizon. Not colours but what the shader (sky.frag) needs: red how near, green lit by the sun, blue a window, alpha there or not.   python tools/horizon.py"""
import numpy as np
from PIL import Image
W, H = 1024, 96
X = np.arange(W)
def wave(seed, low, high, soft=1.0):
    """A line that meets itself at both ends, made of sines."""
    r = np.random.default_rng(seed); y = np.zeros(W)
    for f in range(low, high): y += np.sin(X * 2 * np.pi * f / W + r.random() * 6.28) * (r.random() + .3) / f ** soft
    return (y - y.min()) / (y.max() - y.min())
def peaks(seed, n, sharp=1.0):
    """Mountains: the highest of many tents."""
    r = np.random.default_rng(seed); y = np.zeros(W)
    for i in range(n):
        c = (i + r.random() * .8) * W / n; h = .45 + .55 * r.random(); w = W / n * (.8 + r.random() * .9); d = np.abs((X - c + W / 2) % W - W / 2); y = np.maximum(y, h * np.clip(1 - (d / w) ** sharp, 0, 1))
    return y
def blank(): return np.zeros((H, W, 4), np.uint8)
def ridge(a, top, near, seed, folds=26, snow=None):
    """Fills under a line. Folds of the slope are lit on one side: they lean away from the top."""
    f = wave(seed, folds // 2, folds * 2, .4); t = np.round(top).astype(int)
    for x in range(W):
        for y in range(max(0, H - t[x]), H):
            down = y - (H - t[x]); lean = (x + down // 2) % W; lit = f[lean] > .52 - (.12 if down < 3 else 0)
            if snow is not None and down < snow * t[x] * (.5 + .7 * f[(x * 3) % W]): lit = True; r = near * 255 * .35
            else: r = near * 255
            a[y, x] = (int(r), 255 if lit else 0, 0, 255)
def towers(a, seed, low, high, near, wide=(7, 20), lights=.5, gap=0.0):
    r = np.random.default_rng(seed); x = 0
    while x < W:
        w = int(r.integers(*wide)); h = int(low + (high - low) * r.random() ** 2)
        if r.random() > gap:
            for i in range(x, min(W, x + w)):
                a[H - h:, i] = (int(near * 255), 255 if i - x < w * .45 else 0, 0, 255)
            for i in range(x + 1, min(W, x + w) - 1, 2):
                for y in range(H - h + 2, H, 3):
                    if r.random() < lights: a[y, i, 2] = 255
            if r.random() < .2 and h > (low + high) / 2: a[H - h - 6:H - h, min(W - 1, x + w // 2)] = (int(near * 255), 0, 0, 255)
        x += w + (1 if r.random() < .4 else 0)
def mills(a, seed, n, near):
    r = np.random.default_rng(seed)
    for i in range(n):
        x = int((i + r.random() * .7) * W / n); h = int(r.integers(14, 22)); t = r.random() * 2
        for y in range(h): a[H - 1 - y, x] = (int(near * 255), 255, 0, 255)
        for k in range(3):
            for l in range(8): a[int(H - 1 - h + np.sin(t + k * 2.094) * l), int(x + np.cos(t + k * 2.094) * l) % W] = (int(near * 255), 255, 0, 255)
def save(a, name): Image.fromarray(a).save(f"assets/gfx/far-{name}.png", optimize=True)

a = blank(); ridge(a, 6 + 46 * wave(1, 2, 14) ** 1.5 * np.clip(wave(2, 1, 3) * 1.8 - .7, 0, 1), .30, 3); ridge(a, 4 + 26 * np.clip(wave(4, 2, 18) - .35, 0, 1), .55, 5); save(a, "coast")
a = blank(); ridge(a, 16 + 32 * wave(11, 2, 12), .26, 12); ridge(a, 8 + 24 * wave(13, 3, 18), .46, 14); ridge(a, 3 + 13 * wave(15, 4, 26), .72, 16); save(a, "fields")
a = blank(); ridge(a, 22 + 62 * peaks(21, 13, 1.1) + 4 * wave(28, 20, 60, .5), .24, 22, 40, .16); ridge(a, 14 + 40 * peaks(23, 17, 1.2) + 3 * wave(29, 20, 60, .5), .46, 24, 46); ridge(a, 6 + 24 * wave(25, 4, 30), .74, 26, 50); save(a, "pass")
a = blank(); ridge(a, 14 + 26 * wave(31, 2, 10), .22, 32); towers(a, 33, 14, 62, .36); towers(a, 34, 8, 40, .62, (10, 26), .4, .15); save(a, "city")
a = blank(); ridge(a, 20 + 46 * peaks(41, 9, 1.0) + 3 * wave(48, 20, 60, .5), .22, 42, 34, .6); ridge(a, 10 + 24 * wave(43, 3, 16), .42, 44, 30, .3); mills(a, 45, 9, .5); ridge(a, 3 + 10 * wave(46, 4, 22), .60, 47); save(a, "snow")
a = blank(); ridge(a, 3 + 20 * np.clip(wave(51, 2, 12) - .4, 0, 1) / .6, .28, 52); mills(a, 55, 13, .34); ridge(a, 2 + 7 * np.clip(wave(53, 4, 22) - .3, 0, 1), .55, 54); save(a, "salt")

# Clouds: heaps of balls with a flat foot. Blue: from how cloudy a sky on this one is there.
CH = 150; c = np.zeros((CH, W, 4), np.uint8); r = np.random.default_rng(7)
def heap(cx, foot, w, tall, when):
    n = int(5 + w / 9); balls = []
    for i in range(n):
        u = (i + .5) / n * 2 - 1; rad = tall * (.35 + .65 * (1 - u * u)) * (.6 + .5 * r.random()); balls.append((cx + u * w * .8, foot - rad * .55, rad))
    y0 = int(max(0, foot - tall * 1.8))
    for y in range(y0, min(CH, int(foot))):
        for x in range(int(cx - w * 1.3), int(cx + w * 1.3)):
            best = -1; hi = 0
            for bx, by, br in balls:
                d = (x - bx) ** 2 + ((y - by) * 1.35) ** 2
                if d < br * br: best = 1; hi = max(hi, ((by - y) * .9 + (bx - x) * .35) / br + .15)
            if best > 0 and not c[y, x % W, 3]:
                tone = 1.0 if hi > .42 else (.55 if (hi > .02 or (hi > -.22 and (x + y) % 2)) else .2); c[y, x % W] = (int(tone * 255), 0, int(when * 255), 255)
for i in range(26):
    d = r.random(); heap(r.random() * W, 30 + d * 112, 16 + 42 * r.random() * (.5 + .5 * (1 - d)), 7 + 13 * r.random() * (1 - .5 * d), .15 + .85 * r.random())
Image.fromarray(c).save("assets/gfx/clouds.png", optimize=True)
