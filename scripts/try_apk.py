#!/usr/bin/env python3
"""Installs a trial APK on the running emulator and uses it as a person would: first page, a whole match,
save, past matches, a photo. Says which ads showed. Ends with an error when a step does not work.
usage: try_apk.py file.apk [--pictures]"""
import base64, re, subprocess, sys, time
import xml.etree.ElementTree as ET

APK, PICTURES = sys.argv[1], "--pictures" in sys.argv
APP = "com.jodmdia.bowlsmeasure.trial"


def adb(*a, raw=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=120)
    return r.stdout if raw else r.stdout.decode(errors="replace") + r.stderr.decode(errors="replace")


def say(text):
    print("RESULT", text, flush=True)


def tree():
    for _ in range(6):
        adb("shell", "rm", "-f", "/sdcard/w.xml")
        adb("shell", "uiautomator", "dump", "/sdcard/w.xml")
        x = adb("exec-out", "cat", "/sdcard/w.xml", raw=True)
        try:
            return ET.fromstring(x)
        except ET.ParseError:
            time.sleep(1)
    return ET.fromstring("<hierarchy/>")


def label(n):
    return [v for v in (n.get("text"), n.get("content-desc")) if v]


def texts(root):
    return [t for n in root.iter("node") for t in label(n)]


def look(root, name, key=True):
    """The node to tap: a clickable one that is, or holds, something that starts with the name."""
    for n in root.iter("node"):
        if key and (n.get("clickable") != "true" or n.get("enabled") == "false"):
            continue
        group = n.iter("node") if key else [n]
        if any(t.startswith(name) for m in group for t in label(m)):
            return n
    return None


def centre(n):
    x0, y0, x1, y1 = map(int, re.findall(r"-?\d+", n.get("bounds")))
    return str((x0 + x1) // 2), str((y0 + y1) // 2)


def wait(name, key=True, seconds=40):
    end = time.time() + seconds
    while True:
        root = tree()
        n = look(root, name, key)
        if n is not None:
            return n
        w = look(root, "Wait")
        if w is not None and any("responding" in t for t in texts(root)):
            adb("shell", "input", "tap", *centre(w))
        if time.time() > end:
            picture("failure", force=True)
            print(adb("logcat", "-d", "-t", "4000", "AndroidRuntime:E", "*:S"))
            sys.exit(f"ERROR '{name}' did not appear. On the screen: {texts(root)}")
        time.sleep(0.5)


def tap(name):
    adb("shell", "input", "tap", *centre(wait(name)))
    time.sleep(0.7)


def picture(name, force=False):
    if PICTURES or force:
        print(f"PICTURE {name} " + base64.b64encode(adb("exec-out", "screencap", "-p", raw=True)).decode(), flush=True)


out = adb("install", APK)
if "Success" not in out:
    sys.exit("ERROR install: " + out)
adb("logcat", "-c")
info = adb("shell", "dumpsys", "package", APP)
say("installed on Android API " + adb("shell", "getprop", "ro.build.version.sdk").strip() + ", " + " ".join(re.findall(r"version(?:Name|Code)=\S+", info)[:2]))
validated = "VALIDATED" in adb("shell", "dumpsys", "connectivity")
say("the emulator reaches the internet before the first start: " + ("yes" if validated else "no"))
say("opened: " + " ".join(re.findall(r"(?:Status|TotalTime): \S+", adb("shell", "am", "start", "-W", "-n", f"{APP}/com.jodmdia.bowlsmeasure.MainActivity"))))

tap("Start")
wait("New match")
picture("home")
tap("New match")
tap("Start match")
for end in range(7):
    tap("Team 1")
    tap("3 shots")
    wait(f"End {end + 1}, Team 1 scored 3", key=False)
    if end == 2:
        time.sleep(12)
        shown = texts(tree())
        say("test banner on the scorecard: " + ("yes" if any("Test" in t and "d" in t for t in shown) else "not named on the page, see the picture") + f" {[t for t in shown if 'est' in t]}")
        picture("scorecard")
wait("Team 1 won 21 to 0", key=False)
tap("Save and close")
time.sleep(5)
root = tree()
if "AdActivity" in adb("shell", "dumpsys", "activity", "activities"):
    say(f"full-screen ad after the match was saved: yes. On it: {texts(root)[:12]}")
    picture("interstitial")
    for _ in range(20):
        if look(tree(), "New match") is not None:
            break
        n = look(tree(), "Close")
        if n is not None:
            adb("shell", "input", "tap", *centre(n))
        else:
            adb("shell", "input", "keyevent", "BACK")
        time.sleep(1.5)
else:
    say("full-screen ad after the match was saved: no")
wait("New match")
tap("Past matches")
wait("21", key=False) if look(tree(), "21", False) is not None else wait("Team 1", key=False)
say(f"past matches: {[t for t in texts(tree()) if 'eam' in t or '21' in t][:6]}")
picture("history")
adb("shell", "input", "keyevent", "BACK")
wait("New match")

adb("shell", "pm", "grant", APP, "android.permission.CAMERA")
tap("Measure")
wait("Level. Take the photo.", key=False)
tap("Take the photo")
wait("Mark the head", key=False, seconds=90)
say("camera: photo taken, the marking page opened")
picture("marking")

for line in [x for x in adb("logcat", "-d", "-v", "time").splitlines() if re.search(r"AdMobManager|UserMessagingPlatform|I/Ads|W/Ads|E/Ads|GMA", x)][:30]:
    print("ADLOG", line[:300])
crash = adb("logcat", "-d", "AndroidRuntime:E", "*:S")
if f"Process: {APP}" in crash:
    sys.exit("ERROR crash\n" + crash)
say("no crash")
