# Store screenshot capture — 2026-12-01
Scope: native, unretouched screens of existing signed Mawja1.0.0(57). No app code, signing key or main branch changes.
Tooling branch: design/store-capture-57. Reused Mawja-release artifact from46562964860 via actions/download-artifact, no app rebuild.
Initial capture46574546063 stopped after player navigation exited the Activity. Corrected capture script to use visible player controls and recover navigation. Do not use that partial set.
Full capture46575278417 succeeded, artifact15452318937:29 screens per UI language,58 total; no capture failures or crash log entries. Native emulator size1080x1920, density420. Checked dimensions and opaque RGB exports.
Supplement46577349546 succeeded, artifact15453896012: recaptured Arabic settings hub because locale restoration retained its Appearance subpage. Only ar/20-settings.png in final set is replaced with that native screenshot.
Reviewed full Arabic/English contact sheets, Arabic news/player and corrected settings hub. Categories: Local, World, News, Music, Sports, Talk, Culture, Quran, country and language pickers. Also Home, local folders/albums/artists/video/file list, player, sleep timer, library, discovery/RSS, search, four settings pages, dark appearance/home.
Local shows unresolved-location state in emulator; not a populated local station list. Other radio categories show actual network directory results. Podcasts show unsubscribed state. Local media named Demo are generated test files, not bundled product content. Simulated Muscat coordinates; no physical car captures.
Delivered ZIPs: Mawja-Real-Screenshots-All-Sections-1080.zip (58PNG) and Mawja-Real-Radio-Screenshots-1080.zip (20PNG). No marketing overlays, invented screens, or upscaled low-resolution sources.
Workflow is currently configured with --settings-only for the supplement; remove that argument to repeat the full capture. Do not trigger release builds for these tooling-only changes.
