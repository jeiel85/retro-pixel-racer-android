"""Models every car (assets/gfx/cars.bin) out of a few measured cross-sections. python tools/cars.py [preview.png]

Metres; x right, y up, z forward, the ground at 0. A corner is x y z, a normal, a material and a place on the number plate of the roof.
File: how many cars, then for each: how many corners (3 to a triangle), then the corners (9 floats each).
"""
import struct, sys
from pathlib import Path
import numpy as np
ROOT = Path(__file__).resolve().parent.parent
PAINT, STRIPE, GLASS, TRIM, TAIL, HEAD, METAL, CREAM, TIRE, HUB, NUMBER, LOAD, PIPE = range(13)

class Mesh:
    def __init__(s): s.t = []
    def tri(s, a, b, c, m, uv=((0, 0),) * 3):
        a, b, c = (np.array(p, float) for p in (a, b, c)); n = np.cross(b - a, c - a); l = np.linalg.norm(n)
        if l < 1e-9: return
        s.t.append(([a, b, c], n / l, m, uv))
    def quad(s, a, b, c, d, m, uv=None):
        """a b c d run around it, seen from outside against the clock."""
        u = uv or ((0, 0),) * 4; s.tri(a, b, c, m, (u[0], u[1], u[2])); s.tri(a, c, d, m, (u[0], u[2], u[3]))
    def box(s, x0, x1, y0, y1, z0, z1, m, top=None, back=None, inset=0.0):
        """`inset`: how much smaller it is at the top."""
        i = inset; p = lambda x, y, z: (x, y, z)
        a, b, c, d = (x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1); e, f, g, h = (x0 + i, y1, z0 + i), (x1 - i, y1, z0 + i), (x1 - i, y1, z1 - i), (x0 + i, y1, z1 - i)
        s.quad(a, e, f, b, back if back is not None else m); s.quad(b, f, g, c, m); s.quad(c, g, h, d, m); s.quad(d, h, e, a, m); s.quad(e, h, g, f, top if top is not None else m)
    def loft(s, st, mat):
        """st: (z, half width low, half width at the belt, half width on top, y low, y belt, y top) from the back to the front. mat(i, part): part is low, high, top; i -1 the back end, len-1 the front end."""
        rings = [[(-a, y0, z), (-b, y1, z), (-c, y2, z), (c, y2, z), (b, y1, z), (a, y0, z)] for z, a, b, c, y0, y1, y2 in st]
        for i in range(len(rings) - 1):
            r, q = rings[i], rings[i + 1]
            for k, part in ((0, "low"), (1, "high"), (2, "top"), (3, "high"), (4, "low")): s.quad(r[k], q[k], q[k + 1], r[k + 1], mat(i, part))
        for i, r in ((-1, rings[0]), (len(rings) - 1, rings[-1][::-1])):
            s.quad(r[0], r[1], r[4], r[5], mat(i, "low")); s.quad(r[1], r[2], r[3], r[4], mat(i, "high"))
    def wheel(s, x, z, r, w):
        """A tyre with eight sides, x its outer face."""
        k = 8; sg = 1 if x > 0 else -1; xi = x - sg * w; ring = [(r * np.cos(2 * np.pi * (i + .5) / k) + r, r * np.sin(2 * np.pi * (i + .5) / k) + z) for i in range(k)]
        for i in range(k):
            (y0, z0), (y1, z1) = ring[i], ring[(i + 1) % k]; a, b, c, d = (x, y0, z0), (x, y1, z1), (xi, y1, z1), (xi, y0, z0)
            s.quad(*((a, b, c, d) if sg > 0 else (d, c, b, a)), TIRE); m = (x, r, z); s.tri(*((m, b, a) if sg > 0 else (m, a, b)), TIRE)
            h = .55; p = lambda yy, zz: (x + sg * .015, r + (yy - r) * h, z + (zz - z) * h); s.tri(*(((m[0] + sg * .015, r, z), p(y1, z1), p(y0, z0)) if sg > 0 else ((m[0] + sg * .015, r, z), p(y0, z0), p(y1, z1))), HUB)
    def back(s, x0, x1, y0, y1, z, m, uv=None): s.quad((x0, y0, z), (x0, y1, z), (x1, y1, z), (x1, y0, z), m, uv)
    def front(s, x0, x1, y0, y1, z, m): s.quad((x1, y0, z), (x1, y1, z), (x0, y1, z), (x0, y0, z), m)
    def up(s, x0, x1, z0, z1, y, m, uv=None, y2=None): y2 = y if y2 is None else y2; s.quad((x0, y, z0), (x0, y2, z1), (x1, y2, z1), (x1, y, z0), m, uv)
    def number(s, z0, z1, y, w=.62, y2=None): s.up(-w - .07, w + .07, z0 - .07, z1 + .07, y + .012, CREAM, None, (y if y2 is None else y2) + .012); s.up(-w, w, z0, z1, y + .03, NUMBER, ((0, 1), (0, 0), (1, 0), (1, 1)), (y if y2 is None else y2) + .03)
    def plate(s, y, z, w=.3): s.back(-w, w, y, y + .17, z, CREAM)
    def wheels(s, zb, zf, r=.40, x=1.02, w=.36, rb=None):
        for sg in (-1, 1): s.wheel(sg * x, zb, rb or r, w); s.wheel(sg * x, zf, r, w)

def cabin(m, st, roof=PAINT, pillars=PAINT, solid=()):
    """The part with the windows: glass all round, but the panes in `solid`."""
    n = len(st)
    def mat(i, part):
        if part == "top": return roof if 0 < i < n - 2 or (i in solid) else GLASS
        if i == -1 or i == n - 1: return GLASS
        return pillars if i in solid else GLASS
    m.loft(st, mat)
    for sg in (-1, 1): # pillars, as thin strips on the corners of the roof
        for a, b in zip(st, st[1:]):
            m_ = pillars; z0, _, b0, c0, _, y10, y20 = a; z1, _, b1, c1, _, y11, y21 = b
            p = [(sg * (c0 + .012), y20 + .012, z0), (sg * (c1 + .012), y21 + .012, z1), (sg * (c1 - .09), y21 + .014, z1), (sg * (c0 - .09), y20 + .014, z0)]; m.quad(*(p[::-1] if sg > 0 else p), m_)

def hatch(m):
    m.loft([(-1.72, .90, .96, .86, .30, .66, .86), (-1.55, .94, 1.0, .90, .26, .70, .95), (.55, .94, 1.0, .92, .24, .72, .93), (1.45, .92, .98, .84, .24, .62, .80), (1.75, .84, .90, .76, .28, .54, .66)], lambda i, p: PAINT)
    cabin(m, [(-1.52, .9, .88, .80, .93, 1.0, 1.02), (-1.12, .9, .86, .70, .93, 1.2, 1.56), (-.1, .9, .86, .70, .93, 1.2, 1.60), (.35, .9, .86, .70, .93, 1.2, 1.52), (.95, .9, .86, .78, .90, .92, .94)])
    m.number(-.98, -.02, 1.575, .52, 1.6); m.box(-.78, .78, 1.50, 1.60, -1.34, -1.10, PAINT, STRIPE)
    for sg in (-1, 1): m.back(*sorted((sg * .60, sg * .90)), .66, .90, -1.735, TAIL)
    m.back(-.56, .56, .68, .86, -1.728, STRIPE); m.box(-.95, .95, .24, .42, -1.84, -1.6, TRIM); m.plate(.46, -1.76); m.box(.38, .56, .20, .30, -1.95, -1.7, METAL, None, PIPE)
    for sg in (-1, 1): m.front(*sorted((sg * .50, sg * .84)), .50, .68, 1.76, HEAD); m.box(*sorted((sg * .98, sg * 1.16)), .98, 1.12, .55, .68, PAINT)
    m.box(-.90, .90, .22, .36, 1.6, 1.86, TRIM); m.wheels(-1.05, 1.08)

def sedan(m):
    m.loft([(-1.85, .88, .95, .86, .32, .66, .88), (-1.70, .94, .99, .90, .26, .70, .93), (-.95, .94, .99, .90, .24, .70, .95), (.60, .94, .99, .90, .24, .70, .93), (1.60, .92, .97, .84, .24, .62, .82), (1.88, .84, .90, .78, .28, .56, .70)], lambda i, p: PAINT)
    cabin(m, [(-1.18, .9, .84, .76, .93, .95, .97), (-.72, .9, .84, .68, .93, 1.18, 1.44), (.10, .9, .84, .68, .93, 1.18, 1.48), (.42, .9, .84, .68, .93, 1.18, 1.42), (.98, .9, .84, .76, .92, .93, .95)])
    m.number(-.66, .16, 1.45, .50, 1.48)
    for sg in (-1, 1): m.back(*sorted((sg * .46, sg * .88)), .68, .86, -1.862, TAIL)
    m.back(-.42, .42, .70, .84, -1.858, METAL); m.box(-.96, .96, .26, .44, -1.98, -1.74, METAL); m.plate(.48, -1.99); m.box(-.62, -.46, .20, .30, -2.05, -1.8, METAL, None, PIPE)
    for sg in (-1, 1): m.front(*sorted((sg * .50, sg * .84)), .54, .72, 1.89, HEAD); m.box(*sorted((sg * .97, sg * 1.14)), .96, 1.10, .60, .73, PAINT)
    m.box(-.92, .92, .24, .38, 1.72, 2.0, METAL); m.wheels(-1.15, 1.2, .38)

def coupe(m):
    m.loft([(-1.72, .90, .97, .88, .30, .62, .84), (-1.55, .96, 1.02, .90, .24, .66, .90), (-.6, .96, 1.02, .88, .22, .66, .88), (.65, .94, 1.0, .88, .22, .62, .82), (1.5, .92, .98, .82, .22, .52, .66), (1.86, .80, .88, .70, .26, .44, .52)], lambda i, p: PAINT)
    cabin(m, [(-1.50, .9, .80, .74, .86, .90, .92), (-.55, .9, .82, .62, .86, 1.06, 1.30), (.02, .9, .82, .62, .86, 1.06, 1.32), (.24, .9, .82, .62, .86, 1.06, 1.27), (.95, .9, .82, .72, .78, .80, .82)])
    m.number(-.56, .10, 1.305, .46, 1.325); m.up(-.20, .20, .98, 1.80, .80, STRIPE, None, .57)
    m.back(-.88, .88, .62, .80, -1.735, TRIM)
    for sg in (-1, 1): m.back(*sorted((sg * .32, sg * .84)), .65, .77, -1.75, TAIL); m.box(*sorted((sg * .70, sg * .78)), .88, 1.10, -1.62, -1.45, TRIM)
    m.box(-.98, .98, 1.08, 1.15, -1.76, -1.40, PAINT, STRIPE); m.box(-.96, .96, .22, .40, -1.84, -1.6, PAINT); m.plate(.42, -1.85)
    for x in (-.5, .34): m.box(x, x + .16, .18, .29, -1.95, -1.7, METAL, None, PIPE)
    for sg in (-1, 1): m.front(*sorted((sg * .48, sg * .80)), .40, .50, 1.87, HEAD); m.box(*sorted((sg * .97, sg * 1.13)), .86, .98, .62, .74, PAINT)
    m.wheels(-1.08, 1.15, .40, 1.05, .40)

def muscle(m):
    m.loft([(-1.90, .92, .98, .90, .34, .70, .92), (-1.75, .98, 1.04, .94, .28, .74, .98), (-.7, .98, 1.04, .92, .26, .74, .98), (.45, .96, 1.02, .90, .26, .72, .94), (1.75, .94, 1.0, .90, .26, .70, .90), (1.95, .90, .96, .88, .30, .66, .84)], lambda i, p: PAINT)
    cabin(m, [(-1.35, .9, .84, .78, .96, .98, 1.0), (-.68, .9, .84, .66, .96, 1.16, 1.38), (-.05, .9, .84, .66, .96, 1.16, 1.42), (.16, .9, .84, .66, .96, 1.16, 1.36), (.62, .9, .84, .74, .94, .96, .98)], solid=())
    m.number(-.64, .02, 1.385, .48, 1.415)
    for sg in (-1, 1): m.up(*sorted((sg * .12, sg * .40)), .66, 1.93, .955, STRIPE, None, .87); m.up(*sorted((sg * .12, sg * .40)), -1.88, -1.38, .945, STRIPE, None, 1.0)
    m.box(-.28, .28, .92, 1.10, .85, 1.45, TRIM, None, None, .05); m.back(-.92, .92, .68, .90, -1.915, TRIM)
    for sg in (-1, 1):
        for k in range(3): m.back(*sorted((sg * (.30 + .20 * k), sg * (.46 + .20 * k))), .71, .87, -1.93, TAIL)
    m.box(-1.0, 1.0, .28, .46, -2.04, -1.8, METAL); m.plate(.50, -1.94, .24)
    for sg in (-1, 1): m.box(*sorted((sg * .50, sg * .74)), .18, .29, -2.12, -1.8, METAL, None, PIPE); m.front(*sorted((sg * .56, sg * .86)), .60, .82, 1.965, HEAD); m.box(*sorted((sg * 1.0, sg * 1.17)), .96, 1.10, .40, .53, PAINT)
    m.box(-.98, .98, .28, .44, 1.8, 2.06, METAL); m.wheels(-1.18, 1.25, .40, 1.07, .40, .45)

def van(m):
    m.loft([(-1.78, .94, .98, .94, .30, .80, 1.02), (-1.66, .96, 1.0, .96, .26, .80, 1.05), (1.05, .96, 1.0, .96, .26, .80, 1.05), (1.60, .94, .98, .88, .26, .70, .92), (1.80, .88, .92, .82, .30, .60, .76)], lambda i, p: STRIPE if p == "low" else PAINT)
    st = [(-1.76, .94, .94, .84, 1.03, 1.30, 1.98), (-1.50, .94, .95, .86, 1.03, 1.30, 2.04), (.45, .94, .95, .86, 1.03, 1.30, 2.04), (.78, .94, .95, .84, 1.03, 1.30, 1.96), (1.36, .94, .93, .86, 1.0, 1.02, 1.05)]
    m.loft(st, lambda i, p: PAINT if (p == "top" and i < 3) or (i in (0, 1) and p != "top") else GLASS)
    m.number(-1.05, .15, 2.04, .62); m.back(-.72, .72, 1.34, 1.80, -1.775, GLASS); m.back(-.03, .03, .5, 1.9, -1.785, TRIM)
    for sg in (-1, 1):
        m.back(*sorted((sg * .76, sg * .93)), .72, 1.24, -1.795, TAIL); p = [(sg * .962, 1.32, -1.0), (sg * .962, 1.32, .30), (sg * .905, 1.80, .30), (sg * .905, 1.80, -1.0)]; m.quad(*(p if sg < 0 else p[::-1]), GLASS)
        m.front(*sorted((sg * .52, sg * .86)), .58, .76, 1.81, HEAD); m.box(*sorted((sg * .97, sg * 1.16)), 1.16, 1.36, .80, .93, TRIM)
    m.box(-.98, .98, .24, .44, -1.92, -1.68, TRIM); m.plate(.50, -1.80); m.box(-.94, .94, .24, .42, 1.66, 1.92, TRIM); m.wheels(-1.12, 1.12, .38)

def pickup(m):
    m.loft([(-1.90, .92, .97, .97, .40, .70, .98), (-.30, .94, .99, .97, .36, .72, .98), (.95, .94, .99, .92, .34, .74, .98), (1.68, .94, .99, .88, .34, .74, .94), (1.90, .90, .95, .84, .38, .66, .84)], lambda i, p: TRIM if (p == "top" and i == 0) else PAINT)
    for sg in (-1, 1): m.box(*sorted((sg * .82, sg * .98)), .97, 1.12, -1.9, -.25, PAINT)
    m.box(-.98, .98, .60, 1.12, -1.94, -1.80, PAINT); m.box(-.62, .12, .98, 1.36, -1.55, -.75, LOAD, None, None, .04); m.box(.18, .70, .98, 1.22, -1.40, -.60, LOAD, None, None, .04)
    cabin(m, [(-.34, .9, .88, .74, .96, 1.24, 1.62), (-.12, .9, .88, .74, .96, 1.24, 1.68), (.50, .9, .88, .74, .96, 1.24, 1.68), (.68, .9, .88, .74, .96, 1.24, 1.62), (1.10, .9, .88, .80, .96, .98, 1.0)], solid=())
    m.number(-.10, .52, 1.68, .52); m.back(-.70, .70, .74, .98, -1.955, STRIPE)
    for sg in (-1, 1): m.back(*sorted((sg * .76, sg * .95)), .66, 1.04, -1.96, TAIL); m.front(*sorted((sg * .52, sg * .86)), .64, .84, 1.91, HEAD); m.box(*sorted((sg * .98, sg * 1.18)), 1.08, 1.26, .70, .83, TRIM)
    m.box(-.98, .98, .36, .54, -2.06, -1.84, METAL); m.plate(.56, -1.965, .26); m.box(-.98, .98, .34, .54, 1.78, 2.04, METAL); m.wheels(-1.15, 1.20, .45, 1.06, .40)

def rally(m):
    m.loft([(-1.68, .94, 1.02, .90, .34, .66, .88), (-1.50, .98, 1.06, .92, .28, .70, .96), (-.6, .96, 1.02, .92, .26, .70, .95), (.55, .96, 1.02, .92, .26, .70, .93), (1.40, .96, 1.05, .86, .26, .64, .82), (1.72, .88, .96, .78, .30, .56, .68)], lambda i, p: PAINT)
    cabin(m, [(-1.46, .9, .87, .80, .94, 1.0, 1.02), (-1.06, .9, .86, .70, .94, 1.2, 1.50), (-.1, .9, .86, .70, .94, 1.2, 1.54), (.30, .9, .86, .70, .94, 1.2, 1.46), (.88, .9, .86, .78, .91, .93, .95)])
    m.number(-.96, -.10, 1.515, .50, 1.54); m.box(-.22, .22, 1.50, 1.64, .02, .30, TRIM)
    for sg in (-1, 1):
        m.box(*sorted((sg * .60, sg * .70)), .94, 1.62, -1.56, -1.40, TRIM); m.back(*sorted((sg * .66, sg * .94)), .62, .88, -1.70, TAIL); m.box(*sorted((sg * .72, sg * .98)), .06, .32, -1.42, -1.36, STRIPE)
        m.front(*sorted((sg * .50, sg * .84)), .52, .68, 1.73, HEAD); m.box(*sorted((sg * 1.0, sg * 1.16)), .97, 1.10, .50, .63, PAINT)
    m.box(-1.0, 1.0, 1.60, 1.68, -1.76, -1.32, STRIPE, PAINT); m.back(-.60, .60, .66, .84, -1.692, STRIPE); m.box(-.98, .98, .26, .44, -1.80, -1.56, TRIM); m.plate(.46, -1.81); m.box(.36, .56, .18, .31, -1.92, -1.6, METAL, None, PIPE)
    for x in (-.60, -.22, .16, .54 - .10): m.box(x, x + .22, .62, .84, 1.66, 1.80, HEAD)
    m.box(-.94, .94, .24, .40, 1.58, 1.84, TRIM); m.wheels(-1.05, 1.08, .43, 1.08, .40)

def truck(m):
    """A racing lorry with its box: seen from behind it is a wall."""
    m.box(-1.22, 1.22, .74, 3.02, -4.2, 1.35, PAINT, CREAM, None, .03)
    m.back(-1.16, 1.16, .80, 2.96, -4.215, METAL); m.back(-.03, .03, .8, 2.96, -4.23, TRIM)
    for x in (-.86, -.34, .28, .80): m.back(x, x + .06, .82, 2.94, -4.228, TRIM)
    m.back(-1.16, 1.16, 1.36, 1.86, -4.225, STRIPE)
    for sg in (-1, 1): m.back(*sorted((sg * .74, sg * 1.12)), .48, .70, -4.23, TAIL); p = [(sg * 1.225, 1.3, -4.1), (sg * 1.225, 1.3, 1.3), (sg * 1.225, 1.9, 1.3), (sg * 1.225, 1.9, -4.1)]; m.quad(*(p if sg < 0 else p[::-1]), STRIPE); m.box(*sorted((sg * .56, sg * 1.14)), .10, .56, -4.10, -4.02, TRIM)
    m.box(-1.16, 1.16, .44, .74, -4.24, 3.6, TRIM); m.number(-2.6, -.8, 3.02, .95)
    m.loft([(1.55, 1.10, 1.14, 1.08, .50, 1.6, 2.62), (1.75, 1.14, 1.18, 1.10, .44, 1.6, 2.72), (3.20, 1.14, 1.18, 1.10, .44, 1.6, 2.72), (3.75, 1.14, 1.18, 1.02, .44, 1.5, 2.40), (4.05, 1.10, 1.14, 1.06, .46, 1.40, 1.55)], lambda i, p: GLASS if (i == 3 and p == "top") or (i == 2 and p == "high") else PAINT)
    m.box(-.9, .9, 2.72, 3.06, 1.8, 3.0, PAINT, None, None, .12); m.front(-.9, .9, .62, 1.24, 4.06, METAL)
    for sg in (-1, 1): m.front(*sorted((sg * .66, sg * 1.04)), .56, .84, 4.07, HEAD); m.box(*sorted((sg * 1.20, sg * 1.46)), 1.7, 2.3, 3.3, 3.46, TRIM); m.box(*sorted((sg * 1.02, sg * 1.18)), .7, 3.3, 1.38, 1.54, METAL); [m.wheel(sg * 1.22, z, .52, .5) for z in (-3.1, -2.0, 2.9)]

def wedge(m):
    m.loft([(-1.85, .92, 1.0, .92, .26, .56, .80), (-1.70, .98, 1.05, .94, .20, .58, .84), (-.4, .96, 1.03, .88, .18, .56, .80), (.6, .92, .98, .84, .18, .48, .66), (1.5, .90, .96, .78, .18, .34, .42), (1.98, .82, .88, .70, .20, .26, .30)], lambda i, p: PAINT)
    cabin(m, [(-1.10, .9, .74, .68, .80, .84, .86), (-.42, .9, .76, .54, .80, .96, 1.14), (.0, .9, .76, .54, .78, .94, 1.15), (.12, .9, .76, .54, .76, .92, 1.12), (.95, .86, .74, .66, .60, .62, .64)])
    m.number(-.42, -.02, 1.145, .40, 1.15); m.up(-.16, .16, 1.0, 1.95, .61, STRIPE, None, .335)
    for k in range(4): m.box(-.5, .5, .845, .885, -1.62 + k * .15, -1.54 + k * .15, TRIM)
    m.back(-.94, .94, .54, .76, -1.865, TRIM); m.back(-.88, .88, .62, .70, -1.88, TAIL)
    for sg in (-1, 1): m.box(*sorted((sg * .74, sg * .82)), .82, 1.18, -1.86, -1.62, TRIM); m.front(*sorted((sg * .46, sg * .80)), .24, .31, 1.99, HEAD); m.box(*sorted((sg * .98, sg * 1.12)), .80, .90, .40, .52, PAINT)
    m.box(-1.04, 1.04, 1.16, 1.22, -2.0, -1.56, PAINT, STRIPE); m.box(-.96, .96, .14, .32, -1.98, -1.7, TRIM)
    for x in (-.32, .02, .02 + .18): m.box(x, x + .14, .34, .46, -2.02, -1.7, METAL, None, PIPE)
    m.wheels(-1.15, 1.18, .41, 1.08, .46)

def chief(m):
    """The first of the race: low, long and black, with a fin."""
    m.loft([(-2.05, .90, .98, .88, .28, .60, .86), (-1.85, .98, 1.06, .92, .20, .62, .92), (-.5, .98, 1.06, .90, .18, .60, .90), (.8, .96, 1.02, .86, .18, .54, .78), (1.65, .92, .98, .80, .18, .42, .54), (2.05, .82, .88, .70, .20, .32, .38)], lambda i, p: PAINT)
    cabin(m, [(-1.35, .9, .72, .64, .88, .92, .95), (-.55, .9, .76, .54, .88, 1.04, 1.26), (.05, .9, .76, .54, .88, 1.04, 1.28), (.20, .9, .76, .54, .86, 1.02, 1.22), (1.02, .86, .74, .64, .74, .76, .78)])
    m.number(-.52, .10, 1.265, .42, 1.285); m.box(-.05, .05, .90, 1.52, -2.0, -.75, STRIPE, None, None, .02)
    for sg in (-1, 1): m.up(*sorted((sg * .30, sg * .42)), 1.05, 2.02, .755, STRIPE, None, .40); m.box(*sorted((sg * .96, sg * 1.04)), .62, 1.42, -2.16, -1.66, PAINT, STRIPE); m.front(*sorted((sg * .46, sg * .82)), .30, .40, 2.06, HEAD)
    m.box(-1.04, 1.04, 1.38, 1.45, -2.18, -1.68, STRIPE); m.back(-.94, .94, .56, .82, -2.065, TRIM); m.back(-.90, -.20, .64, .76, -2.08, TAIL); m.back(.20, .90, .64, .76, -2.08, TAIL)
    m.box(-.98, .98, .14, .34, -2.18, -1.9, TRIM)
    for x in (-.66, -.46, .30, .50): m.box(x, x + .16, .32, .46, -2.22, -1.9, METAL, None, PIPE)
    m.wheels(-1.28, 1.28, .43, 1.10, .46)

CARS = [hatch, sedan, coupe, muscle, van, pickup, rally, truck, wedge, chief]
def build():
    out = []
    for f in CARS: m = Mesh(); f(m); out.append(m)
    return out
def write(meshes, path):
    b = bytearray(struct.pack("<i", len(meshes)))
    for m in meshes:
        b += struct.pack("<i", len(m.t) * 3)
        for p, n, mat, uv in m.t:
            for k in range(3): b += struct.pack("<9f", *p[k], *n, mat, *uv[k])
    path.write_bytes(b); print(path.name, len(b) // 1024, "KB", [len(m.t) for m in meshes])

COLORS = {STRIPE: (243, 233, 210), GLASS: (38, 52, 66), TRIM: (34, 34, 40), TAIL: (226, 48, 34), HEAD: (255, 240, 190), METAL: (150, 158, 164), CREAM: (243, 233, 210), TIRE: (26, 26, 30), HUB: (170, 170, 170), NUMBER: (243, 233, 210), LOAD: (170, 122, 70), PIPE: (20, 18, 18)}
PAINTS = [(214, 66, 38), (232, 222, 200), (240, 178, 40), (38, 84, 110), (92, 134, 96), (190, 200, 206), (244, 200, 60), (214, 214, 206), (226, 96, 30), (30, 32, 40)]
def picture(m, paint, eye, look, size, fov=30):
    """A small painter with a depth buffer, to see what was made."""
    W, H = size; img = np.zeros((H, W, 3), np.uint8) + np.array((96, 104, 112), np.uint8); zb = np.full((H, W), 1e9); eye = np.array(eye, float); f = np.array(look, float) - eye; f /= np.linalg.norm(f); r = np.cross((0, 1, 0), f); r /= np.linalg.norm(r); u = np.cross(f, r); k = H / 2 / np.tan(np.radians(fov / 2)); L = np.array((-.45, .8, -.40)); L /= np.linalg.norm(L)
    for p, n, mat, _ in m.t:
        q = np.array(p) - eye; z = q @ f
        if (z < .1).any() or n @ (p[0] - eye) > 0: continue
        sx = W / 2 + q @ r / z * k; sy = H / 2 - q @ u / z * k; x0, x1 = int(max(0, sx.min())), int(min(W - 1, sx.max()) + 1); y0, y1 = int(max(0, sy.min())), int(min(H - 1, sy.max()) + 1)
        if x1 <= x0 or y1 <= y0: continue
        X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5); d = (sy[1] - sy[2]) * (sx[0] - sx[2]) + (sx[2] - sx[1]) * (sy[0] - sy[2])
        if abs(d) < 1e-9: continue
        a = ((sy[1] - sy[2]) * (X - sx[2]) + (sx[2] - sx[1]) * (Y - sy[2])) / d; b = ((sy[2] - sy[0]) * (X - sx[2]) + (sx[0] - sx[2]) * (Y - sy[2])) / d; c = 1 - a - b; zz = a * z[0] + b * z[1] + c * z[2]; ok = (a >= 0) & (b >= 0) & (c >= 0) & (zz < zb[y0:y1, x0:x1])
        l = n @ L; s = 1.0 if l > .55 else .8 if l > .1 else .56; col = np.array(paint if mat == PAINT else COLORS[mat]) * (1 if mat in (TAIL, HEAD) else s); zb[y0:y1, x0:x1][ok] = zz[ok]; img[y0:y1, x0:x1][ok] = col.clip(0, 255)
    return img
if __name__ == "__main__":
    ms = build(); (ROOT / "assets/gfx").mkdir(parents=True, exist_ok=True); write(ms, ROOT / "assets/gfx/cars.bin")
    if len(sys.argv) > 1:
        from PIL import Image
        rows = []
        for eye in ((0, 5.2, -11), (6.5, 4.2, -8), (-6, 3.4, 8)):
            rows.append(np.concatenate([picture(m, PAINTS[i], np.array(eye) * (1.75 if i == 7 else 1), (0, 1.2 if i == 7 else .7, 0), (86, 80), 26) for i, m in enumerate(ms)], 1))
        im = Image.fromarray(np.concatenate(rows, 0)); im.resize((im.width * 2, im.height * 2), 0).save(sys.argv[1])
