#!/usr/bin/env python3
"""Same-emulator signed baseline/update protocol; emulator battery numbers are proxies only."""
import json,pathlib,re,subprocess,sys,time,wave,math,struct,xml.etree.ElementTree as ET
stage=sys.argv[1]; root=pathlib.Path('audit-report')/stage;root.mkdir(parents=True,exist_ok=True)
package='com.mawja.player';component=package+'/.MainActivity'
def adb(*args):return subprocess.check_output(['adb',*args],timeout=40).decode(errors='replace')
def launch():adb('shell','am','start','-W','-n',component);time.sleep(2)
def playing():
    s=adb('shell','dumpsys','media_session')
    return package in s and re.search(r'state=(?:PLAYING\(3\)|3\b)',s)
def snapshot(name):
    for suffix,args in [('memory',('dumpsys','meminfo',package)),('cpu',('dumpsys','cpuinfo')),('battery',('dumpsys','batterystats',package)),('network',('dumpsys','netstats','detail')),('wifi',('dumpsys','wifi')),('power',('dumpsys','power'))]:
        (root/f'{name}-{suffix}.txt').write_text(adb('shell',*args))
def ui():
    adb('shell','uiautomator','dump','/sdcard/audit-ui.xml')
    return list(ET.fromstring(adb('exec-out','cat','/sdcard/audit-ui.xml')).iter('node'))
def source_checked(label):
    for n in ui():
        if n.get('checkable')=='true' and any(label in (c.get('text'),c.get('content-desc')) for c in n.iter('node')):return n.get('checked')=='true'
    raise AssertionError('Source switch missing: '+label)
def assert_favorite():
    labels=[n.get('text') for n in ui()]
    start=labels.index('Favorites')
    end=labels.index('My stations') if 'My stations' in labels else len(labels)
    assert 'MawjaAudit' in labels[start+1:end], 'Saved favorite missing'
def tap(label):
    for n in ui():
        if label in (n.get('text'),n.get('content-desc')):
            a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')));adb('shell','input','tap',str((a+c)//2),str((b+d)//2));time.sleep(.5);return
    raise AssertionError('Missing '+label)
(root/'device.txt').write_text(adb('shell','getprop','ro.product.model')+adb('shell','getprop','ro.build.version.release')+adb('shell','getprop','ro.build.version.sdk'))
launch()
if stage=='baseline':
    assert source_checked('Audius');tap('Audius');assert not source_checked('Audius')
else:
    assert not source_checked('Audius'),'Update lost saved source preference'
if stage=='updated':
    tap('Library');assert_favorite();tap('Home')
(root/'upgrade-preference.txt').write_text('PASS: saved Audius source state '+('seeded' if stage=='baseline' else 'preserved across signed APK update'))
adb('shell','dumpsys','batterystats','--reset');adb('logcat','-c')
time.sleep(5);snapshot('idle')
# Receive an actual external-media content URI; recording is locally generated, not user data.
audio=pathlib.Path('audit.wav')
with wave.open(str(audio),'wb') as w:
    w.setparams((1,2,8000,0,'NONE','not compressed'))
    pattern=b''.join(struct.pack('<h',int(math.sin(i*2*math.pi*440/8000)*1500)) for i in range(8000))
    w.writeframes(pattern*600)
adb('push',str(audio),'/sdcard/Music/MawjaAudit.wav')
adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Music/MawjaAudit.wav')
media=''
for _ in range(15):
    result=adb('shell','content','query','--uri','content://media/external/audio/media','--projection','_id:_display_name')
    m=re.search(r'_id=(\d+)',next((line for line in result.splitlines() if 'MawjaAudit.wav' in line),''))
    if m:media='content://media/external/audio/media/'+m[1];break
    time.sleep(1)
assert media,'Generated audio not indexed'
for perm in ['READ_MEDIA_AUDIO','READ_MEDIA_VIDEO']:
    adb('shell','pm','grant',package,'android.permission.'+perm)
adb('shell','am','start','-W','-n',component,'-a','android.intent.action.VIEW','-d',media,'-t','audio/wav','--grant-read-uri-permission')
for _ in range(15):
    if playing():break
    time.sleep(1)
assert playing(),'Local playback did not start'
if stage=='baseline':
    tap('MawjaAudit');tap('Favorite');tap('Close')
    tap('Library');assert_favorite();tap('Home')
snapshot('playing')
adb('shell','input','keyevent','KEYCODE_HOME');time.sleep(60 if stage=='baseline' else 180)
assert playing(),'Native audio stopped in background';snapshot('background')
launch()
for _ in range(4):
    adb('shell','settings','put','system','accelerometer_rotation','0')
    for rotation in ['1','0']:
        adb('shell','settings','put','system','user_rotation',rotation);time.sleep(.5)
    adb('shell','input','keyevent','KEYCODE_HOME');launch()
snapshot('cycles')
# Network loss must not stop already-local playback or freeze the UI.
adb('shell','svc','wifi','disable');adb('shell','svc','data','disable');time.sleep(3)
assert playing(),'Local playback affected by network loss'
(root/'offline-ui.xml').write_text(adb('shell','uiautomator','dump','/sdcard/offline.xml'))
adb('shell','svc','wifi','enable');adb('shell','svc','data','enable')
adb('shell','cmd','media_session','dispatch','stop');time.sleep(2)
# Permission revocation may kill the process; reopening must remain safe.
for perm in ['READ_MEDIA_AUDIO','READ_MEDIA_VIDEO']:
    adb('shell','pm','revoke',package,'android.permission.'+perm)
launch();snapshot('revoked')
assert any(n.get('text')=='Home' for n in ui()),'UI unusable after permission revocation'
adb('shell','am','force-stop',package);launch();snapshot('restarted')
crashes=adb('logcat','-d','-b','crash');(root/'crashes.txt').write_text(crashes)
assert 'FATAL EXCEPTION' not in crashes
activity=adb('shell','dumpsys','activity','lastanr');(root/'lastanr.txt').write_text(activity)
assert package not in activity,'ANR detected'
summary={}
for p in root.glob('*-memory.txt'):
    s=p.read_text();m=re.search(r'TOTAL PSS:\s*(\d+)',s);a=re.search(r'Activities:\s*(\d+)',s)
    summary[p.stem]={'pssKiB':int(m[1]) if m else None,'activities':int(a[1]) if a else None}
(root/'summary.json').write_text(json.dumps(summary,indent=2))
if stage=='updated':
    assert not source_checked('Audius');tap('Audius');assert source_checked('Audius')
(root/'result.txt').write_text('PASS: signed install/update preference, local playback/background, repeated rotations, offline local playback, permission grant/revoke and process restart. Emulator resource samples; no physical battery measurement or long-duration guarantee.\n')
print(json.dumps(summary,indent=2))
