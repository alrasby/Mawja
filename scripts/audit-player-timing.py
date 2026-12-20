#!/usr/bin/env python3
"""Measure signed builds on the same emulator and inspect basic accessibility semantics."""
import json
import re
import statistics
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

stage = sys.argv[1]
out = Path("cpu-report") / stage
out.mkdir(parents=True, exist_ok=True)
package = "com.mawja.player"
component = package + "/.MainActivity"


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=35)


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/player-audit.xml")
    return list(ET.fromstring(adb("exec-out", "cat", "/sdcard/player-audit.xml")).iter("node"))


def labels(node):
    return (node.get("text"), node.get("content-desc"))


def bounds(node):
    return tuple(map(int, re.findall(r"\d+", node.get("bounds", ""))))


def find(label, bottom=False):
    for _ in range(4):
        matches = [node for node in nodes() if label in labels(node)]
        if matches:
            return max(matches, key=lambda n: bounds(n)[1]) if bottom else matches[0]
    raise AssertionError(f"Missing accessibility label {label!r}")


def tap(node):
    left, top, right, bottom = bounds(node)
    assert left < right and top < bottom, node.attrib
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def elapsed_ms(start):
    return round((time.monotonic() - start) * 1000)


def summarize(samples):
    return {"samplesMs": samples, "medianMs": statistics.median(samples)}


report = {}
cold = []
warm = []
for _ in range(3):
    adb("shell", "am", "force-stop", package)
    start = adb("shell", "am", "start", "-W", "-n", component).decode()
    cold.append(int(re.search(r"TotalTime:\s*(\d+)", start)[1]))
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    resume = adb("shell", "am", "start", "-W", "-n", component).decode()
    warm.append(int(re.search(r"WaitTime:\s*(\d+)", resume)[1]))
report["coldActivityLaunch"] = summarize(cold)
report["returnToRunningActivity"] = summarize(warm)

indexed = adb("shell", "content", "query", "--uri", "content://media/external/audio/media",
              "--projection", "_id:_display_name").decode()
row = next(line for line in indexed.splitlines() if "MawjaCpuAudit.wav" in line)
uri = "content://media/external/audio/media/" + re.search(r"_id=(\d+)", row)[1]
playback = []
for _ in range(3):
    adb("shell", "am", "force-stop", package)
    start = time.monotonic()
    adb("shell", "am", "start", "-W", "-n", component, "-a", "android.intent.action.VIEW",
        "-d", uri, "-t", "audio/wav", "--grant-read-uri-permission")
    while elapsed_ms(start) < 15000:
        session = adb("shell", "dumpsys", "media_session").decode()
        if package in session and "MawjaCpuAudit" in session and re.search(r"state=(?:PLAYING\(3\)|3\b)", session):
            playback.append(elapsed_ms(start))
            break
        time.sleep(.15)
    else:
        raise AssertionError("Audio did not reach PLAYING")
report["localAudioFromColdProcess"] = summarize(playback)

previous_font = adb("shell", "settings", "get", "system", "font_scale").decode().strip()
original = nodes()
report["navigationUiObservationMs"] = {}
try:
    for destination, marker in [("Radio", "News"), ("Device", "Folders"), ("Library", "Favorites")]:
        tab = find(destination, bottom=True)
        start = time.monotonic()
        tap(tab)
        find(marker)
        report["navigationUiObservationMs"][destination] = elapsed_ms(start)
    report["navigationTimingNote"] = "Includes UIAutomator accessibility dump latency."
    adb("shell", "settings", "put", "system", "font_scale", "1.5")
    time.sleep(2)
    adb("shell", "am", "start", "-W", "-n", component)
    font = adb("shell", "settings", "get", "system", "font_scale").decode().strip()
    assert float(font) == 1.5
    for destination, marker in [("Radio", "News"), ("Device", "Folders"), ("Library", "Favorites")]:
        tap(find(destination, bottom=True))
        find(marker)
        (out / f"large-text-{destination.lower()}.png").write_bytes(adb("exec-out", "screencap", "-p"))
    report["accessibility"] = {
        "fontScale": 1.5,
        "labeledTabsAndReachableDestinations": ["Radio", "Device", "Library"],
        "screenReaderSession": False,
        "initialHomeNodes": len(original),
    }
finally:
    if previous_font == "null":
        adb("shell", "settings", "delete", "system", "font_scale")
    else:
        adb("shell", "settings", "put", "system", "font_scale", previous_font)
    (out / "timing-accessibility.json").write_text(json.dumps(report, indent=2) + "\n")
    adb("shell", "am", "force-stop", package)
