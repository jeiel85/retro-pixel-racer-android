"""assets/gfx/icons.png and icons.txt: small pictures of 24 x 24 (parts, gear) and 13 x 13 (signs on buttons), drawn with a few strokes, an edge put round them.   python tools/icons.py"""
import math
import numpy as np
from PIL import Image, ImageDraw
C = dict(k=(30, 26, 40), w=(255, 248, 226), c=(236, 224, 196), r=(214, 66, 38), d=(142, 38, 34), y=(246, 190, 62), o=(238, 128, 38), g=(150, 158, 164), G=(98, 106, 118), h=(204, 210, 210), b=(58, 122, 176), B=(34, 74, 118), n=(82, 150, 96), N=(42, 96, 72), t=(162, 110, 66), T=(104, 68, 44))
ALL = []
def icon(name, size=24, edge=True):
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    def deco(f):
        class P:
            """Shapes with a colour's letter first."""
            def r(s, c, *a): d.rectangle(a, C[c] + (255,))
            def e(s, c, *a): d.ellipse(a, C[c] + (255,))
            def p(s, c, *a): d.polygon(a, C[c] + (255,))
            def l(s, c, w, *a): d.line(a, C[c] + (255,), w)
            def a(s, c, w, box, x, y): d.arc(box, x, y, C[c] + (255,), w)
            def x(s, *a): d.rectangle(a, (0, 0, 0, 0))
        f(P()); a = np.asarray(im).copy()
        if edge:
            m = a[..., 3] > 0; q = np.zeros_like(m); q[1:] |= m[:-1]; q[:-1] |= m[1:]; q[:, 1:] |= m[:, :-1]; q[:, :-1] |= m[:, 1:]; a[q & ~m] = C["k"] + (255,)
        ALL.append((name, a)); return f
    return deco
@icon("intake")
def _(p): p.r("G", 3, 9, 20, 19); p.r("g", 3, 9, 20, 12); p.r("h", 4, 10, 19, 10); [p.r("k", x, 13, x + 1, 17) for x in (5, 8, 11, 14, 17)]; p.p("r", (6, 8), (17, 8), (15, 4), (8, 4)); p.r("y", 9, 5, 14, 5)
@icon("turbo")
def _(p): p.e("g", 3, 5, 18, 20); p.e("h", 5, 7, 14, 15); p.e("G", 6, 8, 16, 18); p.e("k", 8, 10, 14, 16); p.l("h", 1, 11, 8, 11, 18); p.l("h", 1, 6, 13, 16, 13); p.p("g", (12, 3), (21, 3), (21, 9), (15, 9)); p.p("o", (21, 3), (22, 3), (22, 9), (21, 9))
@icon("tires")
def _(p): p.e("k", 2, 2, 21, 21); p.e("G", 3, 3, 20, 20); p.e("k", 5, 5, 18, 18); p.e("h", 7, 7, 16, 16); p.e("g", 9, 9, 14, 14); [p.l("k", 1, 11.5 + 5 * math.cos(a), 11.5 + 5 * math.sin(a), 11.5 + 2 * math.cos(a), 11.5 + 2 * math.sin(a)) for a in (0, 1.257, 2.513, 3.77, 5.027)]
@icon("bumper")
def _(p): [p.l("h" if k % 2 else "g", 2, 6 + k * 2, 6, 8 + k * 2, 17) for k in range(5)]; [p.l("G", 2, 8 + k * 2, 17, 8 + k * 2, 6) for k in range(4)]; p.r("r", 18, 3, 21, 20); p.r("o", 18, 3, 19, 20); p.r("G", 2, 4, 5, 19); p.r("g", 2, 4, 3, 19)
@icon("plate")
def _(p): p.p("g", (12, 2), (20, 5), (20, 12), (12, 21), (11, 21), (3, 12), (3, 5), (11, 2)); p.p("h", (11, 3), (4, 6), (4, 12), (11, 19)); p.r("r", 10, 7, 13, 16); p.r("r", 7, 10, 16, 13); p.r("o", 10, 7, 11, 9)
@icon("blast")
def _(p): p.p("o", *[(11.5 + (10 if k % 2 == 0 else 5) * math.sin(k * math.pi / 8), 11.5 - (10 if k % 2 == 0 else 5) * math.cos(k * math.pi / 8)) for k in range(16)]); p.e("y", 6, 6, 17, 17); p.e("w", 8, 8, 14, 14)
@icon("domino")
def _(p): p.p("c", (2, 6), (6, 4), (10, 18), (6, 20)); p.r("k", 5, 9, 5, 9); p.r("k", 7, 15, 7, 15); p.p("w", (9, 5), (13, 5), (14, 20), (10, 20)); p.r("k", 11, 9, 11, 9); p.r("k", 12, 15, 12, 15); p.r("w", 17, 5, 20, 20); p.r("r", 18, 8, 19, 9); p.r("r", 18, 15, 19, 16); p.r("k", 17, 12, 20, 12)
@icon("plow")
def _(p): p.p("G", (3, 3), (8, 3), (12, 12), (21, 18), (21, 21), (8, 21), (3, 12)); p.p("y", (5, 4), (7, 4), (11, 13), (20, 19), (9, 19), (5, 11)); p.l("w", 1, 6, 5, 10, 13); p.p("k", (9, 19), (12, 19), (9, 16)); p.p("k", (14, 19), (17, 19), (12, 16))
@icon("magnet")
def _(p): p.a("r", 6, (2, 2, 21, 21), 180, 360); p.r("r", 2, 11, 7, 16); p.r("r", 16, 11, 21, 16); p.r("h", 2, 16, 7, 20); p.r("h", 16, 16, 21, 20); p.a("o", 2, (3, 3, 20, 20), 190, 270)
@icon("clock")
def _(p): p.r("G", 10, 1, 13, 4); p.r("r", 9, 1, 14, 2); p.e("g", 3, 4, 20, 21); p.e("w", 5, 6, 18, 19); p.l("k", 1, 11, 12, 11, 8); p.l("r", 1, 12, 12, 15, 15); p.r("k", 11, 12, 12, 13); [p.r("G", *q) for q in ((11, 7, 12, 7), (11, 18, 12, 18), (6, 12, 6, 13), (17, 12, 17, 13))]
@icon("prize")
def _(p): p.e("o", 4, 9, 21, 20); p.e("y", 4, 7, 21, 18); p.e("o", 2, 5, 19, 15); p.e("y", 2, 3, 19, 13); p.r("o", 9, 6, 12, 10); p.r("w", 6, 5, 8, 5)
@icon("ember")
def _(p): p.p("r", (11, 1), (17, 8), (20, 15), (16, 21), (7, 21), (3, 15), (6, 9), (8, 12)); p.p("o", (12, 6), (16, 13), (15, 20), (8, 20), (6, 15), (9, 14)); p.p("y", (12, 12), (14, 16), (13, 20), (9, 20), (9, 16)); p.r("w", 11, 17, 12, 19)
@icon("kerb")
def _(p): [p.p("r" if k % 2 else "w", (2 + k * 4, 15 - k * 2), (6 + k * 4, 13 - k * 2), (6 + k * 4, 18 - k * 2), (2 + k * 4, 20 - k * 2)) for k in range(5)]; p.e("k", 7, 2, 16, 11); p.e("g", 9, 4, 14, 9); p.r("k", 11, 6, 12, 7)
@icon("brush")
def _(p): p.r("r", 3, 7, 9, 20); p.r("k", 4, 10, 8, 12); p.r("d", 3, 18, 9, 20); p.r("b", 14, 3, 20, 16); p.r("k", 15, 6, 19, 8); p.r("B", 14, 14, 20, 16); p.r("y", 11, 9, 12, 11); p.r("w", 11, 13, 12, 14); p.r("y", 11, 5, 12, 6)
@icon("engine")
def _(p): p.r("G", 4, 8, 19, 19); p.r("g", 4, 8, 19, 11); p.r("r", 6, 4, 17, 8); p.r("o", 6, 4, 17, 5); [p.r("d", x, 6, x, 8) for x in (9, 12, 15)]; p.r("h", 1, 11, 3, 16); p.r("g", 20, 10, 22, 17); p.r("k", 7, 14, 9, 16); p.r("k", 13, 14, 15, 16)
# Signs on buttons.
@icon("coin", 13)
def _(p): p.e("o", 1, 1, 11, 11); p.e("y", 1, 1, 10, 10); p.r("o", 5, 3, 6, 8); p.r("w", 3, 3, 3, 5)
@icon("film", 13)
def _(p): p.r("w", 1, 2, 11, 10); p.p("r", (4, 4), (9, 6), (4, 8))
@icon("star", 13)
def _(p): p.p("y", *[(6 + (6 if k % 2 == 0 else 2.6) * math.sin(k * math.pi / 5), 6.4 - (6 if k % 2 == 0 else 2.6) * math.cos(k * math.pi / 5)) for k in range(10)]); p.r("w", 5, 4, 5, 5)
@icon("nostar", 13)
def _(p): p.p("G", *[(6 + (6 if k % 2 == 0 else 2.6) * math.sin(k * math.pi / 5), 6.4 - (6 if k % 2 == 0 else 2.6) * math.cos(k * math.pi / 5)) for k in range(10)])
@icon("lock", 13)
def _(p): p.a("g", 2, (3, 1, 9, 9), 180, 360); p.r("y", 2, 5, 10, 11); p.r("k", 6, 7, 6, 9)
@icon("pause", 13)
def _(p): p.r("w", 2, 1, 4, 11); p.r("w", 8, 1, 10, 11)
@icon("back", 13)
def _(p): p.p("w", (1, 6), (7, 1), (7, 11)); p.r("w", 7, 4, 11, 8)
@icon("more", 13)
def _(p): p.p("w", (11, 6), (5, 1), (5, 11)); p.r("w", 1, 4, 5, 8)
@icon("cog", 13)
def _(p): [p.r("w", *q) for q in ((5, 1, 7, 11), (1, 5, 11, 7), (2, 2, 4, 4), (8, 2, 10, 4), (2, 8, 4, 10), (8, 8, 10, 10))]; p.e("w", 2, 2, 10, 10); p.e("G", 4, 4, 8, 8)
@icon("wrench", 13)
def _(p): p.l("w", 3, 3, 3, 10, 10); p.e("w", 1, 1, 6, 6); p.p("G", (1, 1), (3, 1), (4, 4), (1, 3))
@icon("day", 13)
def _(p): p.r("w", 1, 2, 11, 11); p.r("r", 1, 2, 11, 4); p.r("G", 3, 1, 3, 3); p.r("G", 9, 1, 9, 3); [p.r("G", x, y, x + 1, y + 1) for y in (6, 9) for x in (3, 6, 9) if x < 9 or y < 9]
@icon("heart", 13)
def _(p): p.r("r", 2, 4, 10, 8); p.r("r", 3, 2, 9, 9); p.r("k", 4, 3, 8, 4); p.r("o", 3, 5, 9, 5); p.r("k", 2, 9, 3, 10); p.r("k", 9, 9, 10, 10)
@icon("noheart", 13)
def _(p): p.r("G", 2, 4, 10, 8); p.r("G", 3, 2, 9, 9)
S = Image.new("RGBA", (256, 128), (0, 0, 0, 0)); x = y = 1; row = 0; out = []
for n, a in ALL:
    s = a.shape[0]
    if x + s + 1 > 256: x = 1; y += row + 2; row = 0
    S.paste(Image.fromarray(a), (x, y)); out.append(f"{n} {x} {y} {s} {s}"); x += s + 2; row = max(row, s)
S.save("assets/gfx/icons.png", optimize=True); open("assets/gfx/icons.txt", "w", newline="\n").write("\n".join(out) + "\n"); print(len(out), "icons")
