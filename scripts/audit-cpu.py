#!/usr/bin/env python3
"""Comparable per-process CPU samples, same signed APKs; 100% = one CPU core."""
import pathlib,subprocess,time,json,re,wave,math,struct,xml.etree.ElementTree as ET
stage=__import__('sys').argv[1];root=pathlib.Path('cpu-report')/stage;root.mkdir(parents=True,exist_ok=True)
pkg='com.mawja.player'
def adb(*a):return subprocess.check_output(['adb',*a],timeout=35).decode(errors='replace')
def nodes():
 adb('shell','uiautomator','dump','/sdcard/cpu-ui.xml');return list(ET.fromstring(adb('exec-out','cat','/sdcard/cpu-ui.xml')).iter('node'))
def disable(label):
 tree=nodes()
 parents=[n for n in tree if n.get('checkable')=='true' and any(label in (c.get('text'),c.get('content-desc')) for c in n.iter('node'))]
 assert len(parents)==1,label
 if parents[0].get('checked')=='true':
  target=next(n for n in tree if label in (n.get('text'),n.get('content-desc')));a,b,c,d=map(int,re.findall(r'\d+',target.get('bounds')));adb('shell','input','tap',str((a+c)//2),str((b+d)//2));time.sleep(.5)
adb('shell','am','start','-W','-n',pkg+'/.MainActivity');time.sleep(3)
for label in ['Audius','YouTube']:disable(label)
adb('shell','am','force-stop',pkg);adb('shell','am','start','-W','-n',pkg+'/.MainActivity')
# Wait for startup requests/compilation before sampling idle.
time.sleep(20)
hz=int(adb('shell','getconf','CLK_TCK').strip());pid=adb('shell','pidof',pkg).split()[0]
def ticks():
 s=adb('shell','cat','/proc/'+pid+'/stat');fields=s.rsplit(')',1)[1].split();return int(fields[11])+int(fields[12])
results={}
def sample(name,seconds):
 t0=time.monotonic();j0=ticks();time.sleep(seconds);j1=ticks();elapsed=time.monotonic()-t0
 mem=adb('shell','dumpsys','meminfo',pkg);(root/(name+'-memory.txt')).write_text(mem)
 p=re.search(r'TOTAL PSS:\s*(\d+)',mem)
 results[name]={'seconds':elapsed,'cpuSeconds':(j1-j0)/hz,'cpuPercentOneCore':100*(j1-j0)/hz/elapsed,'pssKiB':int(p[1]) if p else None}
 print(stage,name,json.dumps(results[name]),flush=True)
sample('idle',20)
audio=pathlib.Path('cpu-audit.wav');pattern=b''.join(struct.pack('<h',int(math.sin(i*2*math.pi*440/8000)*1500)) for i in range(8000))
with wave.open(str(audio),'wb') as w:w.setparams((1,2,8000,0,'NONE','not compressed'));w.writeframes(pattern*300)
adb('push',str(audio),'/sdcard/Music/MawjaCpuAudit.wav');adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Music/MawjaCpuAudit.wav')
uri=''
for _ in range(12):
 s=adb('shell','content','query','--uri','content://media/external/audio/media','--projection','_id:_display_name');m=re.search(r'_id=(\d+)',next((l for l in s.splitlines() if 'MawjaCpuAudit.wav' in l),''))
 if m:uri='content://media/external/audio/media/'+m[1];break
 time.sleep(1)
assert uri,'Sample media not indexed'
adb('shell','pm','grant',pkg,'android.permission.READ_MEDIA_AUDIO');adb('shell','am','start','-W','-n',pkg+'/.MainActivity','-a','android.intent.action.VIEW','-d',uri,'-t','audio/wav','--grant-read-uri-permission');time.sleep(5)
assert 'PLAYING' in adb('shell','dumpsys','media_session')
sample('playing',20)
adb('shell','input','keyevent','KEYCODE_HOME');sample('background',60)
assert 'PLAYING' in adb('shell','dumpsys','media_session')
(root/'device.txt').write_text(adb('shell','getprop','ro.product.model')+adb('shell','getprop','ro.build.version.sdk'))
(root/'result.json').write_text(json.dumps(results,indent=2))
adb('shell','cmd','media_session','dispatch','stop');adb('shell','am','force-stop',pkg)
