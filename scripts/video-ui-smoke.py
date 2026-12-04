#!/usr/bin/env python3
"""Public-UI test of actual video playback, surface transfer, zoom and rotation."""
import json, pathlib, re, subprocess, sys, time, xml.etree.ElementTree as ET
out = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else 'runtime-report') / 'video'
out.mkdir(parents=True, exist_ok=True)
package = 'com.mawja.player'
def adb(*args): return subprocess.check_output(['adb', *args], timeout=40)
def nodes():
    adb('shell', 'uiautomator', 'dump', '/sdcard/mawja-video.xml')
    return list(ET.fromstring(adb('exec-out', 'cat', '/sdcard/mawja-video.xml')).iter('node'))
def find(label, tap=False):
    for _ in range(5):
        for n in nodes():
            if label in (n.get('text'), n.get('content-desc')):
                if tap:
                    a,b,c,d = map(int, re.findall(r'\d+', n.get('bounds')))
                    adb('shell','input','tap',str((a+c)//2),str((b+d)//2));time.sleep(.5)
                return n
        time.sleep(.5)
    raise AssertionError('Missing video UI: '+label)
def session(): return adb('shell','dumpsys','media_session').decode()
def position():
    s = session(); (out/'last-session.txt').write_text(s)
    m = re.search(r'state=(?:PAUSED\(2\)|2\b).*?position=(\d+)', s)
    assert m, 'Video not paused: '+s
    return int(m[1])
def screenshot(name): (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
results=[]
try:
    adb('shell','settings','put','system','accelerometer_rotation','0')
    adb('shell','settings','put','system','user_rotation','0')
    adb('shell','pm','grant',package,'android.permission.READ_MEDIA_VIDEO')
    for name, size in [('portrait','180x320'),('landscape','320x180')]:
        filename='MawjaVideo_'+name+'.mp4'; local=out/filename
        subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-f','lavfi','-i',f'testsrc2=size={size}:rate=15','-t','120','-c:v','libx264','-preset','ultrafast','-crf','35','-pix_fmt','yuv420p',str(local)],check=True,timeout=40)
        adb('push',str(local),'/sdcard/Movies/'+filename)
        adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Movies/'+filename)
        uri=None
        for _ in range(15):
            indexed=adb('shell','content','query','--uri','content://media/external/video/media','--projection','_id:_display_name').decode()
            row=next((r for r in indexed.splitlines() if filename in r),'')
            m=re.search(r'_id=(\d+)',row)
            if m: uri='content://media/external/video/media/'+m[1];break
            time.sleep(1)
        assert uri, 'Video not indexed'
        adb('shell','am','force-stop',package)
        adb('shell','am','start','-W','-n',package+'/.MainActivity','-a','android.intent.action.VIEW','-d',uri,'-t','video/mp4','--grant-read-uri-permission')
        time.sleep(4)
        find(filename.removesuffix('.mp4'),tap=True)
        find('Full screen'); screenshot(name+'-preview')
        # Paused position must survive every surface/layout transition exactly.
        adb('shell','input','keyevent','127');time.sleep(1)
        before=position(); assert before>0
        find('Full screen',tap=True)
        find('Exit full screen'); find('Zoom to fill (crops edges)')
        screenshot(name+'-fullscreen-fit')
        find('Zoom to fill (crops edges)',tap=True)
        find('Fit video'); screenshot(name+'-fullscreen-zoom')
        assert abs(position()-before)<1000, 'Zoom reset playback'
        find('Fit video',tap=True)
        adb('shell','settings','put','system','user_rotation','1');time.sleep(3)
        find('Exit full screen'); screenshot(name+'-rotated')
        assert abs(position()-before)<1000, 'Rotation reset playback'
        adb('shell','input','keyevent','4');time.sleep(1)
        find('Full screen') # Back exits fullscreen first, leaving Now Playing open.
        assert abs(position()-before)<1000, 'Fullscreen exit reset playback'
        adb('shell','settings','put','system','user_rotation','0');time.sleep(3)
        find('Full screen',tap=True);find('Exit full screen',tap=True);find('Full screen')
        adb('shell','input','keyevent','126');time.sleep(2)
        assert re.search(r'state=(?:PLAYING\(3\)|3\b)',session()), 'Playback did not resume'
        results.append({'video':name,'dimensions':size,'pausedPositionMs':before,'fitZoomRotationBackResume':'PASS'})
    crash=adb('logcat','-d','-b','crash').decode()
    assert 'FATAL EXCEPTION' not in crash, crash
    (out/'result.json').write_text(json.dumps(results,indent=2)+'\n')
finally:
    adb('shell','settings','put','system','user_rotation','0')
    adb('shell','settings','put','system','accelerometer_rotation','1')
    (out/'logcat.txt').write_bytes(adb('logcat','-d'))
    screenshot('final')
