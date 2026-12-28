"""The whole game tried by touch on a phone or an emulator.

python3 tools/play.py <debug apk> <release apk> <folder for pictures> [game | release]
The game is one picture, so the debug build says to the log (tag "racer") which screen is up ("screen RACE NONE"), where its buttons are ("places start:0.500,0.500|...", in parts of the screen),
how the race stands ("run RUN rank 88 cut 90 left 12 body 3 x 1.2 v 67 thrown 4 fps 60") and what ads and shop do. The release build says nothing: there only pictures and the absence of a crash are looked at.
A hand moved through adb is too slow to overtake a hundred cars, so after the steering has been tried by touch the game is asked to drive by itself (am start --ez drive true).
"game" plays the debug build only, "release" opens the release build only (the two can run at the same time on two emulators); without a word both are done.
Settings of the machine are touched only on an emulator.
"""
import re, subprocess, sys, threading, time
from pathlib import Path
DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else "both"; OUT.mkdir(parents=True, exist_ok=True)
APP = "com.jeiel85.retropixelracer"; PKG = APP + ".debug"; lines = []; begun = time.time()

def adb(*a, raw=False, wait=120, ok=True):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=wait)
    if ok and r.returncode: raise SystemExit(f"FAILED adb {' '.join(a)[:80]}: {r.stderr.decode(errors='replace')[:300]}")
    return r.stdout if raw else r.stdout.decode("utf-8", "replace")
def sh(c, **k): return adb("shell", c, **k)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); say(f"shot {name}")
def say(s): print(f"{time.time() - begun:6.1f} {s}", flush=True)
def fail(s): shot("failed"); say("FAILED " + s); print(sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'", ok=False), [(w, b) for w, b in nodes()][:12]); print("\n".join(lines[-40:])); raise SystemExit(1)
def nodes():
    """Words and places of what the system shows (the game itself is one picture without words)."""
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml", ok=False)
    return [(w, tuple(map(int, b))) for n in re.findall(r"<node [^>]*>", xml) for w in re.findall(r'(?:text|content-desc)="([^"]+)"', n) for b in re.findall(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)]
def middle(b): sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
def clear():
    """Closes what the system lays over a game at first: the note about the full screen, and a slow emulator's "isn't responding"."""
    for _ in range(4):
        b = next((b for w, b in nodes() if w in ("Got it", "Wait", "확인", "대기")), None)
        if b is None: return
        say("closed a note of the system"); middle(b); time.sleep(1)
def listen():
    p = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", "racer:D"], stdout=subprocess.PIPE)
    for l in p.stdout: lines.append(l.decode("utf-8", "replace").rstrip())
def last(head): return next((l for l in reversed(lines) if l.startswith(head)), "")
def until(what, test, wait=25):
    end = time.time() + wait
    while time.time() < end:
        if test(): return
        time.sleep(.1)
    fail(f"waited {wait} s for {what}; screen: {last('screen')!r}, run: {last('run')!r}")
def screen(want, wait=25): until(f"screen {want}", lambda: last("screen") == f"screen {want}", wait); time.sleep(.25)
def places(): return {n: (float(x), float(y)) for n, x, y in re.findall(r"([^|:]+):([\d.]+),([\d.]+)", last("places").removeprefix("places "))}
def touches(): return sum(l.startswith("touch ") for l in list(lines))
def press(name):
    if APP not in sh("dumpsys window | grep mCurrentFocus", ok=False): clear()
    until(f"the button {name}", lambda: name in places(), 12); x, y = places()[name]
    # (Cards slide in: a finger goes for one when it has come to rest, not for where it was a moment ago.)
    still = time.time(); end = still + 6
    while time.time() < end and time.time() - still < .7:
        time.sleep(.1); now = places().get(name, (x, y))
        if now != (x, y): x, y = now; still = time.time()
    # (The game writes down every touch it gets. While windows change places a slow emulator may give one to nobody: only then the button is pressed again.)
    for _ in range(4):
        n = touches(); sh(f"input tap {round(x * W)} {round(y * H)}"); end = time.time() + 5
        while time.time() < end:
            if touches() > n: return
            time.sleep(.05)
        say(f"no touch reached the game for {name}")
    fail(f"the game gets no touches (for the button {name})")
def run():
    m = re.match(r"run (\w+) rank (\d+) cut (\d+) left (-?\d+) body (\d+) x (-?[\d.]+) v (-?\d+) thrown (\d+) fps (\d+)", last("run"))
    return None if m is None else dict(phase=m[1], rank=int(m[2]), cut=int(m[3]), left=int(m[4]), body=int(m[5]), x=float(m[6]), v=int(m[7]), thrown=int(m[8]), fps=int(m[9]))
def swipe(a, b, ms): sh(f"input swipe {round(W * a)} {round(H * .7)} {round(W * b)} {round(H * .7)} {ms}")
def drive(on):
    """(Being started again stops the race for a moment, so it is found paused.)"""
    sh(f"am start -n {PKG}/{APP}.MainActivity --ez drive {str(on).lower()}"); screen("RACE PAUSE", 15); time.sleep(1); press("resume"); screen("RACE NONE")
def kept(name): m = re.search(rf'name="{name}">([^<]*)<', sh(f"run-as {PKG} cat shared_prefs/racer.xml", ok=False)); return m and m[1]
def crashed(): return re.search(r"FATAL EXCEPTION.*|signal \d+ \(SIG.*|ANR in com\.jeiel85.*", adb("logcat", "-d", "-b", "main,crash,system", "-t", "3000"))
def start(*extra): sh(f"am start -W -n {PKG}/{APP}.MainActivity " + " ".join(extra))
def back(): sh("input keyevent 4")
def restart(between=lambda: None):
    """Ends the game, does something, and opens it again until its title is up. (What the game said before is forgotten: else the title of before would do.)"""
    sh(f"am force-stop {PKG}"); between(); time.sleep(1); lines.clear(); start(); screen("TITLE NONE", 90)

adb("logcat", "-c"); threading.Thread(target=listen, daemon=True).start()
EMULATOR = "sdk" in sh("getprop ro.product.model").lower()
if EMULATOR:
    sh("settings put secure immersive_mode_confirmations confirmed", ok=False)
    # (A slow emulator's launcher likes to stop answering, and says so over the game. What happens to the game itself is read from the log: crashed().)
    sh("settings put global hide_error_dialogs 1", ok=False)
    # (An emulator draws without a graphics card and is slow: with fewer points the same screen goes several times as fast.)
    sh("wm size 720x1600; wm density 280"); time.sleep(3)
size = re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]; W, H = map(int, size)
if PART != "release": adb("uninstall", PKG, ok=False); adb("install", "-r", "-g", DEBUG, wait=240); start("--ei seed 11"); screen("TITLE NONE", 60); clear(); shot("title")

def race(*over, wait=600):
    """Takes a part whenever some are offered, until one of these screens is up; how many were taken. (How long a race is hangs on how fast the machine draws: an emulator may show five pictures a second.)"""
    n = 0; end = time.time() + wait
    while last("screen").removeprefix("screen ") not in over:
        if time.time() > end: fail(f"the race is not over after {wait} s: {last('run')}")
        if last("screen") == "screen RACE PICK":
            time.sleep(.8)
            if not (OUT / "pick0.png").exists(): shot("pick0")
            press(next(n for n in places() if n.startswith("part "))); screen("RACE NONE", 15); n += 1; say(f"through: {last('run')}")
        elif last("screen") == "screen RACE PAUSE": press("resume"); time.sleep(.5)   # (coming back from an ad finds it paused)
        time.sleep(.3)
    return n
def watched(button):
    """Presses a button that shows an ad (Google's test ad), watches it and closes it. Whether the reward was earned."""
    press(button); until("the ad", lambda: last("ads reward shown") or last("ads reward closed"), 20); say("an ad is up"); time.sleep(4); shot("ad"); end = time.time() + 75
    while time.time() < end and not last("ads reward closed"):
        if last("ads reward earned"):
            b = next((b for w, b in nodes() if re.search("close|skip|닫기|dismiss", w, re.I)), None)
            if b: middle(b)
            else: back()
        time.sleep(2)
    until("the ad to be closed", lambda: last("ads reward closed"), 5); say(last("ads reward closed")); return last("ads reward closed").endswith("true")

def game():
    press("garage"); screen("GARAGE NONE"); time.sleep(.8); shot("garage"); press("after"); time.sleep(.5); shot("garage2"); back(); screen("TITLE NONE")
    press("settings"); screen("TITLE SETTINGS"); shot("settings"); press("sound"); until("sound off", lambda: kept("sound") == "off", 8); press("sound"); until("sound on", lambda: kept("sound") == "on", 8)
    press("credits"); screen("TITLE CREDITS"); back(); screen("TITLE SETTINGS"); press("wipe"); screen("TITLE WIPE"); press("cancel"); screen("TITLE SETTINGS"); back(); screen("TITLE NONE"); say("pages and the back key work")

    press("start"); screen("RACE NONE"); until("the lights to go out", lambda: run() and run()["phase"] == "RUN", 25); shot("race")
    back(); screen("RACE PAUSE"); shot("pause"); press("resume"); screen("RACE NONE")
    sh("input keyevent 3"); time.sleep(1.5); start(); until("the game to be in front again", lambda: APP in sh("dumpsys window | grep mCurrentFocus", ok=False), 20); time.sleep(2); screen("RACE PAUSE", 15); press("resume"); screen("RACE NONE"); say("pausing, leaving and coming back work")
    # Held, the car is on the gas and goes where the finger is drawn.
    x = run()["x"]; swipe(.3, .6, 900); until("the car to go right", lambda: run()["x"] > x + 1, 10); say(last("run")); x = run()["x"]; swipe(.7, .3, 900); until("the car to go left", lambda: run()["x"] < x - 1, 10); say(f"steering works: {last('run')}"); shot("steered")
    drive(True); picks = race("RACE LOST", "RACE RESULT"); say(f"{last('screen')} after {picks} parts, {last('run')}")
    # Going on for an ad, if the race was lost and an ad came (that is up to the network): the race goes on.
    if last("screen") == "screen RACE LOST":
        shot("lost")
        if watched("revive"):
            until("the race to go on", lambda: last("screen") != "screen RACE LOST", 15); shot("revived"); race("RACE RESULT")
        else: screen("RACE LOST", 15); press("end")
    screen("RACE RESULT", 60); time.sleep(2.5); shot("result")
    # Twice the coins for an ad, if none was watched yet and one is there.
    if not last("ads reward closed") and "double" in places():
        had = int(kept("save").split(";")[1])
        if watched("double"): until("twice the coins", lambda: int(kept("save").split(";")[1]) > had, 15); say(f"coins {had} -> {kept('save').split(';')[1]}")
        time.sleep(1)
    save = kept("save"); say(f"kept: {save}"); assert save and save.startswith("3;") and int(save.split(";")[1]) > 0 and int(save.split(";")[2]) == 1, save
    press("retry"); screen("RACE NONE", 30); until("a new race", lambda: run()["phase"] in ("GRID", "RUN") and run()["thrown"] < 9, 20); back(); screen("RACE PAUSE"); press("quit"); screen("TITLE NONE", 20)
    press("daily"); screen("RACE NONE", 20); time.sleep(4); shot("daily"); back(); screen("RACE PAUSE"); press("quit"); screen("TITLE NONE", 20)
    restart(); assert kept("save") == kept("safe") == save, (kept("save"), kept("safe"), save); say("the race again, the race of the day, and what is kept after a restart are right")
    # A save that cannot be read is made good from the last one that could be.
    def tear(): sh(f"""run-as {PKG} sed -i 's|name="save">[^<]*<|name="save">torn<|' shared_prefs/racer.xml"""); assert kept("save") == "torn", kept("save")
    restart(tear); until("the save to be made good", lambda: kept("save") == save, 10); say("a broken save is made good")
    if (c := crashed()): fail(c[0])
    sh(f"am force-stop {PKG}")

def release():
    adb("uninstall", APP, ok=False) if EMULATOR else None; adb("install", "-r", RELEASE, wait=240); sh(f"am start -W -n {APP}/.MainActivity"); time.sleep(10); clear(); shot("release-title")
    sh(f"input tap {W // 2} {H // 2}"); time.sleep(5); swipe(.3, .6, 2500); shot("release-race")
    a, b = ((OUT / f"release-{n}.png").stat().st_size for n in ("title", "race")); assert min(a, b) > 40_000, f"pictures of the release build are nearly empty: {a}, {b}"
    assert APP in sh("dumpsys activity activities | grep -m1 ResumedActivity"), "the release build is not in front"
    if (c := crashed()): fail(c[0])

if PART != "release": game()
if PART != "game": release()
say("everything passed")
