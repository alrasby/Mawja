# Synthetic video fixtures

Generated locally, no user or third-party recordings. Not packaged in the app.
120 seconds of SMPTE bars, H264/yuv420p,15fps. Portrait180x320, landscape320x180.

Regenerate with FFmpeg (replace SIZE and output):
```sh
ffmpeg -f lavfi -i smptebars=size=SIZE:rate=15 -t 120 -c:v libx264 -preset ultrafast -crf 35 -pix_fmt yuv420p output.mp4
```

## Synthetic speech

`transcript-synthetic.m4a` contains 9.44 seconds of synthesized English and silence.
The second passage discusses mountain weather and is used to check timed search.

```sh
ffmpeg -f lavfi -i 'flite=text=Welcome to the radio test. The first topic is classical music.:voice=slt' \
  -f lavfi -i 'anullsrc=r=8000:cl=mono:d=2' \
  -f lavfi -i 'flite=text=Today we discuss mountain weather and coastal travel.:voice=slt' \
  -filter_complex '[0:a][1:a][2:a]concat=n=3:v=0:a=1' -ar 16000 -ac 1 \
  -c:a aac -b:a 40k -movflags +faststart transcript-synthetic.m4a
```
