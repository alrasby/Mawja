#!/usr/bin/env python3
"""Capture real signed-build screens through the public UI. No application edits."""
import json,pathlib,re,subprocess,time,xml.etree.ElementTree as ET
OUT=pathlib.Path('store-captures');OUT.mkdir(exist_ok=True)
APP='com.mawja.player';lang='en';results=[]
def adb(*args):return subprocess.check_output(['adb',*map(str,args)],timeout=40)
def tree():
    for _ in range(3):
        try:
            adb('shell','uiautomator','dump','/sdcard/store-ui.xml')
            return list(ET.fromstring(adb('exec-out','cat','/sdcard/store-ui.xml')).iter('node'))
        except Exception:time.sleep(1)
    raise RuntimeError('UI tree unavailable')
def bounds(n):return list(map(int,re.findall(r'\d+',n.get('bounds',''))))
def tap(n):
    a,b,c,d=bounds(n);adb('shell','input','tap',(a+c)//2,(b+d)//2);time.sleep(.7)
def find(label,click=False,attempts=2,bottom=False):
    for _ in range(attempts):
        matches=[n for n in tree() if label in (n.get('text'),n.get('content-desc')) and len(bounds(n))==4 and bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1] and bounds(n)[3]<=1920]
        if matches:
            n=max(matches,key=lambda n:bounds(n)[1]) if bottom else matches[0]
            if click:tap(n)
            return n
        time.sleep(1)
    raise AssertionError('Missing '+label)
def back():adb('shell','input','keyevent','4');time.sleep(.7)
def labels(code):
    base=pathlib.Path('app/src/main/res')
    d={x.get('name'):''.join(x.itertext()).replace("\\'", "'") for x in ET.parse(base/'values/strings.xml').getroot() if x.tag=='string'}
    if code=='ar':d.update({x.get('name'):''.join(x.itertext()).replace("\\'", "'") for x in ET.parse(base/'values-ar/strings.xml').getroot() if x.tag=='string'})
    return d
L=labels('en')
def key(k,**kw):return find(L[k],**kw)
def restart():
    adb('shell','am','force-stop',APP);adb('shell','am','start','-W','-n',APP+'/.MainActivity');time.sleep(3)
def nav(k):
    try:key(k,click=True,bottom=True)
    except AssertionError:restart();key(k,click=True,bottom=True)
    time.sleep(2)
def snap(name,wait=2):
    time.sleep(wait);tree();d=OUT/lang;d.mkdir(exist_ok=True)
    (d/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
    (d/(name+'.xml')).write_bytes(adb('exec-out','cat','/sdcard/store-ui.xml'))
    results.append({'language':lang,'screen':name,'status':'captured'})
    print(lang,name,flush=True)
def attempt(name,fn):
    try:fn()
    except Exception as e:
        results.append({'language':lang,'screen':name,'status':'failed','error':str(e)})
        print('FAILED',lang,name,str(e),flush=True)
        snap('diagnostic-'+name,0)
def radio_chip(k):
    for direction in [-1,1]:
        for _ in range(8):
            try:key(k,click=True,attempts=1);return
            except AssertionError:
                adb('shell','input','swipe',950 if direction<0 else 130,270,130 if direction<0 else 950,270,350)
    raise AssertionError('Radio category '+k)
def settings_hub():
    nav('tab_home');key('settings',click=True)
def capture_settings():
    settings_hub();snap('20-settings')
    for k,name in [('settings_appearance','21-appearance'),('tab_device','22-device-settings'),('settings_online_sources','23-online-settings'),('settings_playback','24-playback-settings')]:
        key(k,click=True);snap(name);back()
    key('settings_appearance',click=True);key('theme_dark',click=True);snap('25-dark-appearance');back();back();nav('tab_home');snap('26-dark-home')
    settings_hub();key('settings_appearance',click=True);key('theme_light',click=True);back();back()
def capture_device():
    nav('tab_device');key('music',click=True);key('folders',click=True);snap('02-device-folders')
    for k,name in [('albums','03-device-albums'),('artists','04-device-artists')]:key(k,click=True);snap(name)
    key('videos',click=True);snap('05-device-videos');key('music',click=True);key('folders',click=True)
    # Samples are real generated files in the emulator, clearly named Demo.
    try:
        find('MawjaDemo',click=True);snap('06-folder-files');key('play_all',click=True)
        time.sleep(2);nav('tab_home')
        # Mini-player is the content row immediately above the floating navigation.
        for title in ['Evening Demo','Morning Demo']:
            try:find(title,click=True,bottom=True,attempts=1);break
            except AssertionError:pass
        time.sleep(1)
        key('favorite',click=True);snap('07-player');key('sleep_timer',click=True);snap('08-sleep-timer');back();key('close',click=True)
    except Exception as e:
        results.append({'language':lang,'screen':'player','status':'failed','error':str(e)});snap('diagnostic-player',0);restart()
def capture_radio():
    nav('tab_radio')
    for k,name in [('filter_local','10-radio-local'),('filter_world','11-radio-world'),('filter_news','12-radio-news'),('music','13-radio-music'),('radio_sports','14-radio-sports'),('radio_talk','15-radio-talk'),('radio_culture','16-radio-culture'),('filter_quran','17-radio-quran')]:
        radio_chip(k)
        if k=='filter_local':
            try:key('radio_use_location',click=True)
            except Exception:pass
        snap(name,8)
    radio_chip('filter_world');key('radio_all_countries',click=True);snap('18-radio-countries');key('close',click=True)
    # Initially the app may auto-select English, Arabic or All languages.
    for option in [L['radio_all_languages'],'English','Arabic · العربية','العربية · Arabic','العربية']:
        try:find(option,click=True,attempts=1);snap('19-radio-languages');key('close',click=True);break
        except Exception:pass
def capture_discover():
    nav('tab_library');key('podcasts',click=True);snap('30-discover-podcasts');key('podcast_subscribe',click=True);snap('31-subscribe-rss');key('cancel',click=True);back()
def set_arabic():
    global lang,L
    settings_hub();key('settings_appearance',click=True);key('language',click=True);find('العربية',click=True);time.sleep(3)
    lang='ar';L=labels('ar');nav('tab_home')
# A short follow-up captures the hub itself after the language dialog restores
# its previous Appearance subpage. Reuse the same unmodified signed APK.
import sys
if '--settings-only' in sys.argv:
    try:
        restart();settings_hub();snap('20-settings')
        set_arabic();settings_hub();key('refine_back_settings',click=True);snap('20-settings')
    finally:
        (OUT/'capture-report.json').write_text(json.dumps(results,ensure_ascii=False,indent=2))
        (OUT/'crashes.txt').write_bytes(adb('logcat','-d','-b','crash'))
    raise SystemExit(0)

try:
    adb('shell','am','start','-W','-n',APP+'/.MainActivity');time.sleep(12)
    # Use the public appearance controls, rather than changing app preferences.
    settings_hub();key('settings_appearance',click=True);key('theme_light',click=True);back();back()
    for code in ['en','ar']:
        if code=='ar':set_arabic()
        nav('tab_home');snap('01-home',10)
        attempt('device',capture_device)
        nav('tab_library');snap('09-library')
        attempt('radio',capture_radio)
        attempt('discover',capture_discover)
        nav('tab_home');key('search',click=True);snap('32-unified-search');back()
        attempt('settings',capture_settings)
finally:
    (OUT/'capture-report.json').write_text(json.dumps(results,ensure_ascii=False,indent=2))
    (OUT/'crashes.txt').write_bytes(adb('logcat','-d','-b','crash'))
    (OUT/'README.txt').write_text('Real unretouched screenshots from signed Mawja1.0.0(57), emulator1080x1920. Arabic and English app UI. Local files named Demo are generated test media, not bundled app content. Network-dependent pages reflect the live source response. No APK rebuild or product changes. Screenshot setup uses simulated Muscat coordinates for Local. Inspect capture-report.json for incomplete sections.\n')
