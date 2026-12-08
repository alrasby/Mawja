#!/usr/bin/env python3
"""Public-UI test of actual video playback, surface transfer, zoom and rotation."""
import json, pathlib, re, shutil, struct, subprocess, sys, time, zlib, xml.etree.ElementTree as ET
out = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else 'runtime-report') / 'video'
out.mkdir(parents=True, exist_ok=True)
package = sys.argv[2] if len(sys.argv) > 2 else 'com.mawja.player'
def adb(*args): return subprocess.check_output(['adb', *args], timeout=40)
def nodes():
    adb('shell','rm','-f','/sdcard/mawja-video.xml')
    result = subprocess.run(
        ['adb','shell','uiautomator','dump','/sdcard/mawja-video.xml'],
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=True, timeout=40,
    ).stdout
    if b'could not get idle state' in result:
        raise UiBusy(result.decode(errors='replace'))
    assert b'ERROR' not in result, result.decode(errors='replace')
    return list(ET.fromstring(adb('exec-out', 'cat', '/sdcard/mawja-video.xml')).iter('node'))

class UiBusy(AssertionError):
    pass
def bounds(node):
    return tuple(map(int, re.findall(r'\d+', node.get('bounds'))))
def find(label, tap=False, bottommost=False):
    for _ in range(5):
        matches = [n for n in nodes() if label in (n.get('text'), n.get('content-desc'))]
        if matches:
            node = max(matches, key=lambda n: bounds(n)[1]) if bottommost else matches[0]
            if tap:
                left,top,right,bottom = bounds(node)
                adb('shell','input','tap',str((left+right)//2),str((top+bottom)//2))
                time.sleep(.5)
            return node
        time.sleep(.5)
    raise AssertionError('Missing video UI: '+label)
def session(): return adb('shell','dumpsys','media_session').decode()
def playback_state():
    s=session(); (out/'last-session.txt').write_text(s)
    m=re.search(rf'package={re.escape(package)}(?=\s).*?state=PlaybackState \{{state=([A-Z]+\((\d+)\)|(\d+)), position=(\d+)',s,re.S)
    assert m, 'Mawja MediaSession missing: '+s
    return int(m[2] or m[3]),int(m[4])
def position():
    state,position=playback_state()
    assert state==2, f'Video not paused: state={state}, position={position}'
    return position
def screen_size():
    size=adb('shell','wm','size').decode()
    return tuple(map(int,re.search(r'(\d+)x(\d+)',size).groups()))
def tap_playback(label):
    width,height=screen_size()
    # Portrait preview may put the main controls below the fold. Scroll first;
    # prefer the large Now Playing button over the covered mini-player button.
    adb('shell','input','swipe',str(width//2),str(height*4//5),str(width//2),str(height//3),'300');time.sleep(.5)
    for _ in range(4):
        matches=[n for n in nodes() if label in (n.get('text'),n.get('content-desc'))]
        if matches:
            def area(n):
                a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')));return (c-a)*(d-b)
            n=max(matches,key=area);a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
            adb('shell','input','tap',str((a+c)//2),str((b+d)//2));time.sleep(.7);return
        adb('shell','input','swipe',str(width//2),str(height*4//5),str(width//2),str(height//3),'300');time.sleep(.3)
    raise AssertionError('Missing playback control: '+label)
def hide_native_controls():
    # PlayerControlView refreshes accessibility text every second even while
    # paused. A blank-area tap hides it, making a fresh UIAutomator dump possible.
    # Use current screenshot dimensions because wm size stays unrotated.
    data=adb('exec-out','screencap','-p')
    width,height=struct.unpack('>II',data[16:24])
    adb('shell','input','tap',str(width*3//5),str(height//3));time.sleep(.5)
def open_fullscreen_settings(width, height):
    try:
        find('Settings',tap=True)
    except UiBusy:
        # Native progress accessibility events can keep the UI hierarchy busy.
        density = int(re.findall(r'(\d+)', adb('shell','wm','density').decode())[-1])
        adb('shell','input','tap',str(width - 26*density//160),str(height - 94*density//160))
        time.sleep(.5)

def scroll_top():
    width,height=screen_size()
    for _ in range(3):
        adb('shell','input','swipe',str(width//2),str(height//3),str(width//2),str(height*4//5),'300')
    time.sleep(.5)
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
    previous=bytearray(stride); offset=0; saturated=0; dark_channels=[]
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
                if max(rgb)>110 and max(rgb)-min(rgb)>90:
                    saturated+=1
                    dark_channels.append(min(rgb))
        previous=row
    assert saturated>500, f'{name}: no decoded color bars visible ({saturated} pixels)'
    return sum(dark_channels) / len(dark_channels)
def verify_audio_player():
    import wave
    title = 'MawjaAudio'
    fixture = out/(title+'.wav')
    with wave.open(str(fixture), 'wb') as audio:
        audio.setparams((1, 2, 8000, 0, 'NONE', 'not compressed'))
        audio.writeframes(bytes(8000*2*360))
    remote = '/sdcard/Music/'+fixture.name
    adb('push',str(fixture),remote)
    adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file://'+remote)
    for _ in range(15):
        indexed = adb('shell','content','query','--uri','content://media/external/audio/media','--projection','_id:_display_name').decode()
        row = next((row for row in indexed.splitlines() if fixture.name in row), '')
        media_id = re.search(r'_id=(\d+)',row)
        if media_id: break
        time.sleep(1)
    assert media_id, 'Audio was not indexed'
    adb('shell','am','force-stop',package)
    adb('shell','am','start','-W','-n',package+'/com.mawja.player.MainActivity','-a',
        'android.intent.action.VIEW','-d','content://media/external/audio/media/'+media_id[1],
        '-t','audio/wav','--grant-read-uri-permission')
    find(title,tap=True,bottommost=True)
    width,height = screen_size()
    restart_before = find('Start over')
    assert not restart_before.get('text'), 'Restart should be an icon'
    assert bounds(restart_before)[1] < height//5
    screenshot('audio-player')
    tap_playback('Pause')
    assert position() > 0
    assert bounds(find('Start over')) == bounds(restart_before), 'Player header moved when scrolling'
    find('Start over',tap=True)
    assert position() < 1000, 'Restart did not return to the beginning'
    find('Equalizer',tap=True)
    find('Bass',tap=True)
    width,height = screen_size()
    adb('shell','input','swipe',str(width//2),str(height*3//4),str(width//2),str(height//3),'350')
    find('Save custom preset')
    screenshot('audio-equalizer')
    adb('shell','input','keyevent','4');time.sleep(.5)
    find('Lyrics',tap=True)
    find('Open LRC lyrics')
    find('Close',tap=True)
    find('Track details',tap=True)
    find('Track details')
    find('Close',tap=True)
    find('Playback queue',tap=True)
    find('Playback queue (1)')
    screenshot('audio-queue')
    adb('shell','input','keyevent','4');time.sleep(.5)
    find('Share audio file',tap=True)
    assert 'ChooserActivity' in adb('shell','dumpsys','activity','activities').decode()
    adb('shell','input','keyevent','4')
    (out/'audio-result.txt').write_text('PASS: audio tools, equalizer, LRC entry, details, queue and system share chooser\n')

results=[]
original_confirmation=adb('shell','settings','get','secure','immersive_mode_confirmations').decode().strip()
try:
    # Same setup used by Android CTS; keep one-time system education separate
    # from app controls/rotation checks, and restore it after this test.
    adb('shell','settings','put','secure','immersive_mode_confirmations','confirmed')
    adb('shell','settings','put','system','accelerometer_rotation','0')
    adb('shell','settings','put','system','user_rotation','0')
    adb('shell','pm','grant',package,'android.permission.READ_MEDIA_VIDEO')
    adb('shell','pm','grant',package,'android.permission.READ_MEDIA_AUDIO')
    if package.endswith('.trial'):
        verify_audio_player()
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
        adb('shell','am','start','-W','-n',package+'/com.mawja.player.MainActivity','-a','android.intent.action.VIEW','-d',uri,'-t','video/mp4','--grant-read-uri-permission')
        time.sleep(4)
        find('Device',tap=True,bottommost=True)
        find('Movies',tap=True)
        find('Play all')
        # Open the mini-player while retaining the open folder underneath.
        find(filename.removesuffix('.mp4'),tap=True,bottommost=True)
        find('Full screen'); assert_video_image(name+'-preview')
        # Paused position must survive every surface/layout transition exactly.
        tap_playback('Pause');scroll_top()
        before=position(); assert before>0
        find('Full screen',tap=True)
        hide_native_controls()
        if any('Got it' in (n.get('text'), n.get('content-desc')) for n in nodes()):
            find('Got it',tap=True)
        zoom_button = find('Zoom to fill (crops edges)')
        exit_button = find('Exit full screen')
        width,height = struct.unpack('>II', screenshot(name+'-corner-controls')[16:24])
        for button, edge in [(zoom_button, 'left'), (exit_button, 'right')]:
            left,top,right,bottom = map(int,re.findall(r'\d+',button.get('bounds')))
            assert 0 < right-left < width//4 and 0 <= top < bottom < height//4, button.attrib
            assert right < width//4 if edge == 'left' else left > width*3//4, button.attrib
        hide_native_controls()
        screenshot(name+'-native-controls')
        open_fullscreen_settings(width,height)
        speed = find('Speed')
        audio = find('Audio')
        for option in (speed, audio, find('Close')):
            _,top,_,bottom = bounds(option)
            assert height//6 < top < bottom < height*5//6, option.attrib
        screenshot(name+'-settings')
        find('Speed',tap=True)
        find('Normal',tap=True)
        try:
            find('Exit full screen')
        except UiBusy:
            hide_native_controls()
            find('Exit full screen')
        assert abs(position()-before)<1000, 'Settings reset playback'
        baseline = assert_video_image(name+'-fullscreen-fit')
        # Run the model against the actual displayed frame, then exercise a
        # manual correction and inspect the decoded pixels after the switch.
        if name == 'portrait':
            hide_native_controls()
            open_fullscreen_settings(width,height)
            find('Picture enhancement',tap=True)
            find('AI auto adjust',tap=True)
            assert any(n.get('text','').startswith('AI recommendation') for n in nodes())
            screenshot(name+'-picture-auto')
            find('Brighter image',tap=True)
            adb('shell','input','keyevent','4');time.sleep(.5)
            adb('shell','input','keyevent','4');time.sleep(1)
            hide_native_controls()
            bright = assert_video_image(name+'-picture-brighter')
            assert bright > baseline + 3, f'Brightness did not change rendered pixels: {baseline} -> {bright}'
            assert abs(position()-before)<1000, 'Picture adjustment reset playback'
        find('Zoom to fill (crops edges)',tap=True)
        find('Fit video'); assert_video_image(name+'-fullscreen-zoom')
        assert abs(position()-before)<1000, 'Zoom reset playback'
        find('Fit video',tap=True)
        adb('shell','settings','put','system','user_rotation','1');time.sleep(3)
        hide_native_controls()
        try:
            find('Exit full screen')
        except UiBusy:
            hide_native_controls()
            find('Exit full screen')
        rotated = screenshot(name+'-rotated-viewport')
        rotated_width,rotated_height = struct.unpack('>II',rotated[16:24])
        assert rotated_width > rotated_height, 'The display did not rotate'
        assert_video_image(name+'-rotated')
        assert abs(position()-before)<1000, 'Rotation reset playback'
        find('Exit full screen',tap=True);find('Full screen')
        assert abs(position()-before)<1000, 'Fullscreen exit reset playback'
        adb('shell','settings','put','system','user_rotation','0');time.sleep(3)
        find('Full screen',tap=True);hide_native_controls();find('Exit full screen',tap=True);find('Full screen')
        tap_playback('Play');time.sleep(2)
        assert playback_state()[0]==3, 'Playback did not resume'
        scroll_top()
        find('Full screen',tap=True)
        adb('shell','input','keyevent','4');time.sleep(1)
        find('Play all')
        assert not any(n.get('content-desc') in ('Full screen', 'Exit full screen') for n in nodes())
        adb('shell','input','keyevent','4');time.sleep(1)
        assert not any(n.get('package') == package for n in nodes()), 'Back from folder kept the app in front'
        results.append({'video':name,'dimensions':size,'pausedPositionMs':before,'fitZoomRotationBackResume':'PASS'})
    crash=adb('logcat','-d','-b','crash').decode()
    assert 'FATAL EXCEPTION' not in crash, crash
    (out/'result.json').write_text(json.dumps(results,indent=2)+'\n')
finally:
    if original_confirmation in ('null',''):
        adb('shell','settings','delete','secure','immersive_mode_confirmations')
    else:
        adb('shell','settings','put','secure','immersive_mode_confirmations',original_confirmation)
    adb('shell','settings','put','system','user_rotation','0')
    adb('shell','settings','put','system','accelerometer_rotation','1')
    (out/'logcat.txt').write_bytes(adb('logcat','-d'))
    last_ui=subprocess.run(['adb','exec-out','cat','/sdcard/mawja-video.xml'],capture_output=True,timeout=15)
    if last_ui.returncode==0: (out/'last-ui.xml').write_bytes(last_ui.stdout)
    screenshot('final')
