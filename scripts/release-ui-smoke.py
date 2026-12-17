#!/usr/bin/env python3
"""Smoke-test the actual optimized signed APK through its public UI."""
import pathlib,re,subprocess,time,xml.etree.ElementTree as ET
out=pathlib.Path("release-smoke");out.mkdir(exist_ok=True)
def adb(*args):return subprocess.check_output(["adb",*args],timeout=30)
def nodes():
    adb("shell","uiautomator","dump","/sdcard/mawja-release-ui.xml")
    return list(ET.fromstring(adb("exec-out","cat","/sdcard/mawja-release-ui.xml")).iter("node"))
def bounds(n):return list(map(int,re.findall(r"\d+",n.get("bounds",""))))
def find(label,tap=False,attempts=6):
    for _ in range(attempts):
        for n in nodes():
            if label in (n.get("text"),n.get("content-desc")):
                if tap:
                    x1,y1,x2,y2=bounds(n)
                    adb("shell","input","tap",str((x1+x2)//2),str((y1+y2)//2));time.sleep(.5)
                return n
        time.sleep(.5)
    raise AssertionError("Missing release UI: "+label)
def is_playing_dump(sessions):
    return "com.mawja.player" in sessions and "فرانس 24 عربي" in sessions and re.search(r"state=(?:PLAYING\(3\)|3\b)",sessions) is not None

try:
    subprocess.run(["python","scripts/ui-refinement-smoke.py"],check=True)
    news=find("News",tap=True);_,y1,_,y2=bounds(news);y=(y1+y2)//2
    # The News filter starts at All languages when following the system language.
    language_filters = {"English", "All languages"}
    for _ in range(6):
        language_filter = next((n.get("text") for n in nodes() if n.get("text") in language_filters), None)
        if language_filter:
            find(language_filter,tap=True)
            break
        time.sleep(.5)
    else:
        raise AssertionError("Missing News language filter")
    find("Search",tap=True);adb("shell","input","text","Arabic")
    find("Arabic · العربية",tap=True)
    find("All countries",tap=True)
    find("Search",tap=True);adb("shell","input","text","France")
    find("🇫🇷 France",tap=True)
    size=adb("shell","wm","size").decode();width=int(re.search(r"(\d+)x\d+",size)[1])
    for _ in range(8):
        assert not any(n.get("text")=="TV channel audio" for n in nodes()),"Duplicate TV category"
        adb("shell","input","swipe",str(width*9//10),str(y),str(width//10),str(y),"350")
    assert not any(n.get("text")=="TV channel audio" for n in nodes()),"Duplicate TV category"
    find("فرانس 24 عربي",tap=True)
    deadline=time.monotonic()+35
    sessions=""
    while time.monotonic()<deadline:
        sessions=adb("shell","dumpsys","media_session").decode(errors="replace")
        if is_playing_dump(sessions):break
        time.sleep(1)
    else:raise AssertionError("Signed release never reached playing state")
    (out/"media-session.txt").write_text(sessions)
    crashes=adb("logcat","-d","-b","crash").decode(errors="replace")
    (out/"crashes.txt").write_text(crashes)
    assert "FATAL EXCEPTION" not in crashes,"Release crashed"
    (out/"result.txt").write_text("PASS: optimized signed APK settings, theme, language, rotation, radio countries/languages, no duplicate TV tab and live France24 audio from News through public UI. No car head unit used.\n")
finally:
    (out/"media-session.txt").write_text(adb("shell","dumpsys","media_session").decode(errors="replace"))
    (out/"logcat.txt").write_text(adb("logcat","-d").decode(errors="replace"))
    (out/"screen.png").write_bytes(adb("exec-out","screencap","-p"))
