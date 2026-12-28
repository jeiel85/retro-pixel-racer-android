"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: engines, wind, crashes and a small band of FM voices as in the arcades of 1990 are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(11)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def flt(x, f, kind, order=2): return sosfilt(butter(order, f, kind, fs=R, output="sos"), x)
def low(x, f, order=2): return flt(x, min(f, R / 2 - 300), "low", order)
def high(x, f, order=2): return flt(x, f, "high", order)
def band(x, lo, hi, order=2): return flt(x, [max(20, lo), min(hi, R / 2 - 300)], "band", order)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.4, wet=.2, tone=4000): ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def boom(f0, f1, s, k, fall=14): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * fall); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .002)
def sweep(f0, f1, s, curve=1.0): x = t(s) / s; f = f0 * (f1 / f0) ** (x ** curve); return np.sin(2 * np.pi * np.cumsum(f) / R)
def moving(s, f, q=.35):
    """Noise through a narrow gate that moves: `f` gives its middle over the time. (Pieces of 6 ms, laid over one another.)"""
    n = int(R * s); x = noise(s); out = np.zeros(n + 1024); w = np.hanning(1024)
    for i in range(0, n - 1024, 256): c = f(i / n); spec = np.fft.rfft(x[i:i + 1024] * w); k = np.fft.rfftfreq(1024, 1 / R); out[i:i + 1024] += np.fft.irfft(spec * np.exp(-((np.log2(np.maximum(k, 1) / c)) / q) ** 2)) * w
    return out[:n]
def hz(n): return 440 * 2 ** ((n - 69) / 12)
def fm(f, s, ratio=1.0, index=2.0, fade=6.0, k=3.0, attack=.002, back=0.0, hold=None, vib=0.0, detune=0.0):
    """One voice of two operators: the second bends the first. `fade`: how fast the bending dies; `hold`: cut off after so long."""
    x = t(s); v = 1 + vib * np.sin(2 * np.pi * 5.6 * x) * np.clip((x - .14) / .2, 0, 1); p = 2 * np.pi * np.cumsum(f * v * (1 + detune)) / R; m = np.sin(p * ratio + back * np.sin(p * ratio)); y = np.sin(p + index * np.exp(-fade * x) * m + index * .18 * m); e = np.exp(-k * x) * np.minimum(1, x / attack)
    if hold: e *= np.clip((hold - x) / .025 + 1, 0, 1)
    return y * e
def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); two = x.ndim == 2; x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(x.shape[-1], 900); x[..., -n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.06), -1, 1) * 32000).astype("<i2"); raw = raw.T.tobytes() if two else raw.tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "2" if two else "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {x.shape[-1] / R:5.2f} s {path.stat().st_size // 1024:4} KB")
def ring(x, fade=.25):
    """Makes a noise go round without a seam: its end is laid over its beginning."""
    n = int(R * fade); u = np.linspace(0, 1, n); y = x[n:].copy(); y[-n:] = y[-n:] * np.cos(u * np.pi / 2) + x[:n] * np.sin(u * np.pi / 2); return y

ALL = {}
def sound(f): ALL[f.__name__.rstrip("_")] = f; return f
def tin(s, fs, k=18): return sum(np.sin(2 * np.pi * f * t(s) + i) * decay(s, k * (1 + i * .3)) for i, f in enumerate(fs))

@sound
def go(): save("go", room(mix((0, fm(hz(69), .5, 2, 2.5, 5, 4), .6), (0, fm(hz(76), .5, 2, 2.5, 5, 4), .6), (0, fm(hz(81), .6, 2, 2.5, 5, 3.4), .7), (0, moving(.7, lambda u: 400 * 8 ** u) * np.linspace(1, 0, int(R * .7)), .5), (0, boom(150, 50, .4, 9), .8))))
@sound
def hook(): save("hook", mix((0, fm(1320, .09, 1, 1, 20, 34), .5), (0, high(noise(.03), 4000) * decay(.03, 160), .3)), .5)
@sound
def full(): save("full", mix((0, fm(hz(88), .22, 3, 1.4, 14, 13), .6), (.055, fm(hz(93), .3, 3, 1.4, 12, 10), .7)), .7)
def whoosh(s, a, b, k): return moving(s, lambda u: a * (b / a) ** min(1, u * 1.6), .55) * decay(s, k, .012)
@sound
def launch(): save("launch", room(mix((0, whoosh(.75, 500, 5200, 5), 1), (0, boom(210, 46, .45, 8), .9), (0, np.tanh(3 * sweep(90, 340, .4, .6)) * decay(.4, 7, .01), .25)), .3, .15))
@sound
def perfect(): save("perfect", room(mix((0, whoosh(.95, 600, 7000, 4), .9), (0, boom(260, 40, .6, 6), 1.1), (0, np.tanh(3 * sweep(110, 520, .5, .6)) * decay(.5, 6, .01), .28), *((.03 * i, fm(hz(n), .6, 3, 1.6, 9, 6), .36) for i, n in enumerate((81, 85, 88, 93)))), .4, .22), .92)
@sound
def hit(): save("hit", room(mix((0, boom(420, 105, .26, 15), .75), (0, band(noise(.24), 450, 3400) * decay(.24, 17), 1.7), (0, tin(.4, (412, 733, 1210, 1874, 2630), 12), .42), (.02, high(noise(.18), 5000) * decay(.18, 26), .4)), .25, .16), .92)
@sound
def pass_(): save("pass", moving(.34, lambda u: 1900 * 2 ** (-1.5 * u), .5) * np.sin(np.linspace(0, np.pi, int(R * .34))) ** 1.4, .7)
@sound
def bump(): save("bump", mix((0, boom(260, 110, .18, 20), .7), (0, band(noise(.12), 300, 2200) * decay(.12, 30), 1.3), (0, tin(.2, (356, 610, 980), 26), .25)), .8)
@sound
def crash():
    glass = np.zeros(int(R * 1.3))
    for _ in range(90): i = int(rng.random() ** 1.6 * R * .9); d = rng.uniform(.03, .14); g = np.sin(2 * np.pi * rng.uniform(2200, 8800) * t(d)) * decay(d, 5 / d) * rng.uniform(.2, 1); glass[i:i + len(g)] += g
    save("crash", room(mix((0, boom(260, 62, .8, 6), .9), (0, band(noise(.9), 200, 3000) * decay(.9, 6), 1.5), (0, tin(.9, (180, 317, 540, 811, 1390), 6), .35), (.03, glass, .16), (.12, boom(120, 40, .4, 9), .7), (.3, band(noise(.5), 300, 2400) * decay(.5, 8), .35)), .5, .25), .95)
@sound
def rail(): x = band(noise(.32), 1500, 6500) * decay(.32, 9, .01); save("rail", mix((0, x * (.6 + .4 * np.sign(np.sin(2 * np.pi * 47 * t(.32)))), .8), (0, tin(.4, (890, 1420, 2350, 3120), 12), .3)), .7)
@sound
def gate(): save("gate", room(mix(*((i * .07, fm(hz(n), .5, 1, 2.2, 6, 5), .5) for i, n in enumerate((69, 76, 81))), (0, whoosh(.6, 900, 4000, 5), .4)), .4, .25), .8)
@sound
def chain(): save("chain", room(mix(*((i * .05, fm(hz(n), .45, 3, 1.4, 10, 8), .5) for i, n in enumerate((76, 81, 85, 88, 93)))), .35, .2), .75)
@sound
def win(): save("win", room(mix(*((a, brass(hz(n), d), .34) for a, n, d in ((0, 69, .2), (0, 73, .2), (0, 76, .2), (.22, 69, .2), (.22, 73, .2), (.22, 76, .2), (.44, 71, .3), (.44, 76, .3), (.44, 80, .3), (.76, 73, 1.6), (.76, 76, 1.6), (.76, 81, 1.6), (.76, 85, 1.6))), (.76, boom(120, 44, .7, 5), .8), *((.8 + i * .06, fm(hz(n), .7, 3, 1.4, 8, 5), .22) for i, n in enumerate((81, 85, 88, 93, 97)))), .6, .3), .9)
@sound
def done(): save("done", room(mix(*((a, brass(hz(n), d), .34) for a, n, d in ((0, 64, .2), (0, 69, .2), (.24, 66, .2), (.24, 71, .2), (.48, 69, 1.0), (.48, 73, 1.0), (.48, 76, 1.0)))), .5, .25), .8)
@sound
def lost(): save("lost", room(mix(*((a, brass(hz(n), d), .36) for a, n, d in ((0, 69, .22), (0, 72, .22), (.26, 67, .22), (.26, 71, .22), (.52, 64, .9), (.52, 68, .9)))), .5, .25), .75)
@sound
def tick(): save("tick", mix((0, fm(990, .12, 2, 1.2, 20, 26), .7)), .6)
@sound
def button(): save("button", mix((0, fm(720, .07, 1.5, 1, 30, 40), .6), (0, high(noise(.02), 3000) * decay(.02, 220), .3)), .5)
@sound
def part(): save("part", room(mix((0, tin(.25, (620, 1130, 1840), 18), .5), (.0, boom(200, 90, .15, 20), .7), (.09, tin(.3, (930, 1690, 2750), 14), .5), (.17, fm(hz(88), .5, 3, 1.3, 9, 7), .4)), .3, .18), .8)
@sound
def coin(): save("coin", mix((0, fm(hz(95), .05, 1, .6, 20, 20), .5), (.045, fm(hz(100), .22, 1, .6, 14, 13), .6)), .6)
@sound
def buy(): save("buy", room(mix(*((i * .06, fm(hz(n), .4, 1, 1.0, 10, 8), .5) for i, n in enumerate((83, 88, 92, 95))), (0, tin(.2, (2100, 3400), 20), .25)), .35, .2), .8)
@sound
def engine():
    # Four cylinders at 57 beats a second: pulses, their rattle and the roar of the pipe. Two seconds, whole turns only.
    x = t(2.0); f = 57; y = sum(np.sin(2 * np.pi * f * k * x + k * k * .7) * a for k, a in ((1, .25), (2, .7), (3, .42), (4, .9), (5, .3), (6, .6), (8, .5), (10, .30), (12, .24), (16, .14), (20, .08))); y = np.tanh(y * 1.3); pulse = np.abs(np.sin(np.pi * f * 2 * x)) ** 8; n = ring(band(noise(2.25), 250, 2200)); save("engine", y * .8 + n * pulse * .6, .7, True)
@sound
def wind(): save("wind", ring(moving(2.4, lambda u: 900 + 260 * np.sin(u * 12.6), .7)), .7, True)
@sound
def heat(): x = t(2.0); a = np.tanh(2.2 * sum(np.sin(2 * np.pi * f * x + p) for f, p in ((88, 0), (176, .5), (132, 1.2)))) * .35; save("heat", a + ring(band(noise(2.25), 120, 1500)) * .75 + ring(high(noise(2.25), 3500)) * .14, .8, True)

# ---- the band
def brass(f, s): x = t(s + .1); y = sum(fm(f, s + .1, 1, 2.6, 2.2, .7, .02, .4, s, .006, d) for d in (-.003, .003)); return y * .5
def lead(f, s): return (fm(f, s + .12, 1, 1.9, 2.5, 1.1, .008, .7, s, .008) * .7 + fm(f, s + .12, 2, 1.1, 4, 1.8, .004, 0, s, .008, .002) * .4)
def bass(f, s): return np.tanh(1.5 * (fm(f, s + .06, 1, 3.0, 13, 3.2, .002, .5, s) + .45 * fm(f * 2, s + .06, 1, 1.2, 18, 7, .002, 0, s)))
def keys(f, s): return fm(f, s + .3, 14, .5, 22, 3.6, .002, 0, s + .1) * .6 + fm(f, s + .3, 1, 1.0, 5, 2.6, .002, 0, s + .1, 0, .001) * .6
def bells(f, s): return fm(f, max(s, .8) + .4, 3.5, 1.5, 6, 3.4, .002)
def kick(): return mix((0, boom(180, 47, .28, 13, 30), 1.2), (0, high(noise(.01), 2000) * decay(.01, 400), .4))
def snare(): return mix((0, boom(260, 170, .14, 24), .6), (0, band(noise(.2), 900, 8500) * decay(.2, 21), .8))
def hat(s=.05): return high(noise(s), 7500) * decay(s, 3.2 / s)
def tom(f): return boom(f * 1.7, f, .26, 11, 20)
def clap(): return mix(*((d, band(noise(.12), 900, 4200) * decay(.12, 30), .5) for d in (0, .011, .023)))
def rim(): return tin(.05, (1700, 2550), 70)
CH = {"F": (41, (57, 60, 64, 67)), "G": (43, (59, 62, 65, 67)), "Em": (40, (59, 62, 64, 67)), "Am": (45, (57, 60, 64, 67)), "C": (36, (59, 60, 64, 67)), "E": (40, (56, 59, 62, 64)), "Dm": (38, (57, 60, 62, 65)), "A": (45, (55, 57, 61, 64))}
def line(s):
    """"C5.5 E5 1" ...: a note and how many beats it lasts; r is a rest."""
    out = []; at = 0.0; names = dict(C=0, D=2, E=4, F=5, G=7, A=9, B=11); w = s.split()
    for i in range(0, len(w), 2):
        n, d = w[i], float(w[i + 1])
        if n != "r": out.append((at, 12 * (int(n[-1]) + 1) + names[n[0]] + (1 if "#" in n else 0), d))
        at += d
    return out, at
A1 = "A4 .5 C5 .5 E5 1.5 D5 .5 C5 1 B4 .5 D5 .5 G5 1.5 F5 .5 D5 1 E5 1.5 D5 .5 B4 1 G4 1 A4 1.5 B4 .5 C5 1 C5 .5 E5 .5 A5 1.5 G5 .5 F5 .5 E5 .5 F5 1 G5 1.5 F5 .5 E5 .5 D5 .5 B4 1 C5 .5 E5 .5 G5 1 B5 1 G5 1 G#5 2 E5 1 B4 1"
A2 = "A4 .5 C5 .5 E5 1.5 D5 .5 C5 1 B4 .5 D5 .5 G5 1.5 F5 .5 D5 1 E5 1.5 G5 .5 B5 1 A5 .5 G5 .5 A5 2.5 r .5 C5 .5 E5 .5 A5 1.5 G5 .5 F5 .5 E5 .5 F5 1 G5 1.5 A5 .5 B5 .5 A5 .5 G5 1 A5 3 E5 .5 G5 .5 A5 2 r 2"
B1 = "F5 1.5 E5 .5 D5 1 A5 1 G5 1.5 F5 .5 D5 2 E5 1.5 D5 .5 C5 1 G5 1 E5 1 C#5 1 A4 2 F5 .5 F5 .5 A5 1 D6 1.5 C6 .5 B5 1.5 G#5 .5 E5 2 A5 4 A4 .5 B4 .5 C5 .5 D5 .5 E5 .5 G5 .5 A5 .5 B5 .5"
B2 = "C6 1.5 B5 .5 A5 1 F5 1 B5 1.5 A5 .5 G5 1 D5 1 G5 1.5 F5 .5 E5 2 C5 .5 D5 .5 E5 1 A5 2 A5 .5 A5 .5 C6 1 A5 2 B5 .5 B5 .5 D6 1 B5 2 C6 2 E6 2 D6 1 B5 1 G#5 1 E5 1"
def band_(bars, bpm, parts):
    """Lays a band down on two channels. What sounds on after the last bar is laid over the first: so it goes round without a seam."""
    beat = 60 / bpm; n = int(round(bars * 4 * beat * R)); out = np.zeros((2, n + R * 3))
    for at, x, g, pan in parts: i = int(at * beat * R); out[0, i:i + len(x)] += x * g * np.cos((pan + 1) * np.pi / 4) * 1.41; out[1, i:i + len(x)] += x * g * np.sin((pan + 1) * np.pi / 4) * 1.41
    tail = out[:, n:]; out = out[:, :n]; out[:, :tail.shape[1]] += tail; return out
def glue(x):
    """A little room, and what sticks out pressed down."""
    wet = np.stack([fftconvolve(np.concatenate([c, c[:R]]), low(noise(.7) * np.exp(-8 * t(.7)), 5000) / 60)[R // 100:len(c) + R // 100] for c in x]); y = x + wet * .5; e = np.sqrt(sosfilt(butter(1, 6, fs=R, output="sos"), (y ** 2).mean(0)).clip(1e-9)); return y / (e / e.mean() * .5 + .5)
@sound
def race():
    bpm = 164; b = 60 / bpm; p = []; prog = "F G Em Am F G C E F G Em Am F G Am Am Dm G C A Dm E Am Am F G Em Am F G Am E".split(); k, s, h, o, c = kick(), snare(), hat(), hat(.16), clap(); notes = {}
    def voice(f, n, d): return notes.setdefault((f.__name__, n, round(d, 3)), f(hz(n), d * b))
    for i, name in enumerate(prog):
        q = i * 4; root, ch = CH[name]; second = i >= 16; fill = i % 8 == 7
        for j, (st, up) in enumerate(((0, 0), (.5, 0), (1, 12), (1.5, 0), (2, 0), (2.5, 12), (3, 0), (3.5, 7 if i % 2 else 12))): p.append((q + st, voice(bass, root + up, .42), .50, 0))
        for st in ((0, 1.5, 2.5) if not second else (.5, 1.5, 3)): [p.append((q + st, voice(keys, n, .45), .20, -.45 + .3 * m)) for m, n in enumerate(ch)]
        if second and i % 2 == 0: [p.append((q, voice(brass, n + 12, 1.2), .085, .5)) for n in ch[1:]]
        for st in (0, 1, 2, 3): p.append((q + st, k, .95, 0))
        if not fill: p += [(q + 1, s, .62, .05), (q + 3, s, .62, .05), (q + 1, c, .3, -.1), (q + 3, c, .3, -.1), (q + 2.75, s, .16, .05)]
        else: p += [(q + st, tom(f), .6, pan) for st, f, pan in ((2, 190, -.4), (2.25, 190, -.4), (2.5, 150, 0), (2.75, 150, 0), (3, 110, .4), (3.25, 110, .4), (3.5, 90, .5), (3.75, 90, .5))] + [(q + 1, s, .62, .05)]
        for st in np.arange(0, 4, .25): p.append((q + st, h, .22 if st % .5 == 0 else .10, .3))
        for st in (.5, 1.5, 2.5, 3.5): p.append((q + st, o, .16, .3))
    at = 0
    for l in (A1, A2, B1, B2):
        ns, d = line(l); assert d == 32, d
        for a, n, e in ns:
            p.append((at + a, voice(lead, n, e * .92), .50, .08)); p.append((at + a + .75, voice(lead, n, e * .6), .075, -.6))
            if at >= 64: p.append((at + a, voice(brass, n - 12, e * .9), .13, -.3))
        at += d
    save("race", glue(band_(32, bpm, p)), .82, True, 4)
@sound
def menu():
    bpm = 104; b = 60 / bpm; p = []; prog = "F G Em Am F G C E F G Em Am Dm E Am Am".split(); k, h, r = low(kick(), 900), hat(.04), rim(); notes = {}
    def voice(f, n, d): return notes.setdefault((f.__name__, n, round(d, 3)), f(hz(n), d * b))
    for i, name in enumerate(prog):
        q = i * 4; root, ch = CH[name]
        for st, up, d in ((0, 0, 1.3), (1.5, 0, .4), (2.5, 7, .4), (3, 12, .8)): p.append((q + st, voice(bass, root + up, d), .40, 0))
        for st, d in ((0, 1.3), (1.5, 2.2)): [p.append((q + st + .02 * m, voice(keys, n, d), .26, -.5 + .33 * m)) for m, n in enumerate(ch)]
        p += [(q, k, .7, 0), (q + 2.5, k, .5, 0), (q + 1, r, .16, .3), (q + 3, r, .16, .3)]; p += [(q + st, h, .10 if st % 1 else .05, -.3) for st in np.arange(0, 4, .5)]
    for a, n, e in line("r .5 A4 .5 C5 1 E5 2 D5 1 B4 1 G4 2 r .5 E5 .5 D5 1 B4 2 C5 3 r 1 r .5 A4 .5 C5 1 A5 2 G5 1 D5 1 B4 2 r .5 C5 .5 E5 1 G5 2 G#5 2 E5 2 r .5 A4 .5 C5 1 E5 2 D5 1 G5 1 D5 2 r .5 E5 .5 G5 1 B5 2 A5 3 r 1 F5 1 A5 1 D6 2 B5 1 G#5 1 E5 2 A5 4 r 4")[0]: p.append((a, voice(bells, n, e), .20, .15)); p.append((a + 1.5, voice(bells, n, e), .06, -.5))
    save("menu", glue(band_(16, bpm, p)), .74, True, 4)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for n in sys.argv[1:] or ALL: ALL[n]()
