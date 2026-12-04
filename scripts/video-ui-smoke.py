#!/usr/bin/env python3
"""Public-UI test of actual video playback, surface transfer, zoom and rotation."""
import json, pathlib, re, shutil, struct, subprocess, sys, time, zlib, xml.etree.ElementTree as ET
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
def screenshot(name):
    data=adb('exec-out','screencap','-p'); (out/(name+'.png')).write_bytes(data)
    return data
def assert_video_image(name):
    # Decode Android screencap PNG using stdlib; detect synthetic saturated bars,
    # not just player controls or a successful MediaSession state.
    data=screenshot(name); offset=8; compressed=b''
    while offset<len(data):
        length=struct.unpack('>I',data[offset:offset+4])[0]
        kind=data[offset+4:offset+8]; chunk=data[offset+8:offset+8+length];offset+=length+12
        if kind==b'IHDR': width,height,depth,color,_,_,interlace=struct.unpack('>IIBBBBB',chunk)
        elif kind==b'IDAT': compressed+=chunk
    assert depth==8 and color in (2,6) and interlace==0, 'Unsupported screencap PNG'
    channels=4 if color==6 else 3; stride=width*channels; raw=zlib.decompress(compressed)
    previous=bytearray(stride); offset=0; saturated=0
    for y in range(height):
        kind=raw[offset]; row=bytearray(raw[offset+1:offset+1+stride]);offset+=stride+1
        for i in range(stride):
            a=row[i-channels] if i>=channels else 0; b=previous[i];c=previous[i-channels] if i>=channels else 0
            if kind==1: predictor=a
            elif kind==2: predictor=b
            elif kind==3: predictor=(a+b)//2
            elif kind==4:
                p=a+b-c;pa,pb,pc=abs(p-a),abs(p-b),abs(p-c)
                predictor=a if pa<=pb and pa<=pc else b if pb<=pc else c
            else: predictor=0
            row[i]=(row[i]+predictor)&255
        if height//5<=y<height//2:
            for x in range(width*3//10,width*7//10):
                rgb=row[x*channels:x*channels+3]
                if max(rgb)>110 and max(rgb)-min(rgb)>90: saturated+=1
        previous=row
    assert saturated>500, f'{name}: no decoded color bars visible ({saturated} pixels)'
    return saturated
results=[]
try:
    adb('shell','settings','put','system','accelerometer_rotation','0')
    adb('shell','settings','put','system','user_rotation','0')
    adb('shell','pm','grant',package,'android.permission.READ_MEDIA_VIDEO')
    for name, size in [('portrait','180x320'),('landscape','320x180')]:
        filename='MawjaVideo_'+name+'.mp4'; local=out/filename
        shutil.copyfile(pathlib.Path(__file__).parent/'testdata'/(name+'.mp4'), local)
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
        find('Full screen'); assert_video_image(name+'-preview')
        # Paused position must survive every surface/layout transition exactly.
        adb('shell','input','keyevent','127');time.sleep(1)
        before=position(); assert before>0
        find('Full screen',tap=True)
        # Android's first-use immersive education window temporarily covers app controls.
        if any('Got it' in (n.get('text'), n.get('content-desc')) for n in nodes()):
            find('Got it',tap=True)
        find('Exit full screen'); find('Zoom to fill (crops edges)')
        assert_video_image(name+'-fullscreen-fit')
        find('Zoom to fill (crops edges)',tap=True)
        find('Fit video'); assert_video_image(name+'-fullscreen-zoom')
        assert abs(position()-before)<1000, 'Zoom reset playback'
        find('Fit video',tap=True)
        adb('shell','settings','put','system','user_rotation','1');time.sleep(3)
        find('Exit full screen'); assert_video_image(name+'-rotated')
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
