# Synthetic video fixtures

Generated locally, no user or third-party recordings. Not packaged in the app.
120 seconds of SMPTE bars, H264/yuv420p,15fps. Portrait180x320, landscape320x180.

Regenerate with FFmpeg (replace SIZE and output):
```sh
ffmpeg -f lavfi -i smptebars=size=SIZE:rate=15 -t 120 -c:v libx264 -preset ultrafast -crf 35 -pix_fmt yuv420p output.mp4
```
