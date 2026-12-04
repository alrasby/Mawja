# Offline transcription development verification — 2026-12-04

The development branch adds an opt-in transcript panel for seekable local media and HTTPS podcast episodes. Whisper Base Q5_1 runs on the device in bounded mono PCM chunks. The first explicit request downloads and SHA-256-verifies the approximately 60 MB model. Podcast audio is fetched from its publisher into a temporary cache. The transcript lives while the panel is open. Arabic and English search results seek only within the currently selected track. The native engine targets arm64-v8a and x86_64.

Local Android SDK build passed `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` with 43 unit tests, plus 19 release-guard tests and six media-session tests. Debug APK signature and 16 KiB alignment checks passed. Host JNI smoke checks exercised English synthetic AAC (after PCM decoding) and Arabic FLEURS speech, including timestamped search. The development APK does not contain the model. GitHub Actions now has a `verify` mode for emulator tests without a release build.

GitHub Actions [run 47343299779](https://github.com/alrasby/mawja/actions/runs/47343299779) passed its build and API 35 KVM runtime jobs for `3f8a912c2f5283eecef869bf1821738b6a4c7240`. The new instrumentation decoded a synthetic AAC file, searched the timed transcript, sought to the result through PlayerManager, and rejected a seek for another track. Existing video UI and five runtime regression tests also passed. The local software emulator restarted its system service during APK installation, so emulator acceptance comes from GitHub Actions. [Debug APK](https://github.com/alrasby/mawja/actions/runs/47343299779/artifacts/15844943103) and [runtime evidence](https://github.com/alrasby/mawja/actions/runs/47343299779/artifacts/15847407074) are available.

Physical-phone performance, Omani speech quality, battery and thermal measurements, and the Play-signed release gates remain open.

# Project state — video build 60, 2026-12-04

Mawja 1.0.0 (60), com.mawja.player, passed all five GitHub Actions jobs for source `dc0f9463f1784f70f8dbce44bbd093172cb6e10b` in [CI 47298325122](https://github.com/alrasby/mawja/actions/runs/47298325122). Video now has a viewport-bounded, aspect-ratio-aware preview, fullscreen, and fit/zoom with shared playback. Android 15 x86_64 emulator gates covered the native decoder probe, portrait and landscape video rendering through the debug and signed app UI, rotation, fullscreen controls, playback regression, and a signed upgrade from 58. AAB validation and upload-certificate checks passed in CI.

- [Signed APK artifact](https://github.com/alrasby/mawja/actions/runs/47298325122/artifacts/15824981518) and [signed AAB artifact](https://github.com/alrasby/mawja/actions/runs/47298325122/artifacts/15823784275).
- [Debug runtime evidence](https://github.com/alrasby/mawja/actions/runs/47298325122/artifacts/15822758352) and [signed runtime evidence](https://github.com/alrasby/mawja/actions/runs/47298325122/artifacts/15824960726).
- Local source checks passed: 19 release-guard tests and six media-session tests. This checkpoint verified CI logs and artifact metadata. Artifact downloads returned HTTP 403, so local checks of the binaries and visual review of the screenshots are pending.

Next release acceptance: review captured video screenshots and confirm behavior on physical devices, including rotation, cutouts and large text. The physical-device, real-car and Play-signed upgrade audit gaps below remain open. The CI artifacts are available through GitHub Actions subject to repository access. Play track status for 60 is unverified. System language remains an approved roadmap item. Optional transcription still awaits the owner's local/cloud/defer decision.

## Optional transcription feasibility — 2026-12-04

Ran Whisper tiny through pywhispercpp 1.5.1 on the workspace CPU using a 9.44-second synthetic English WAV. The engine returned two timestamped segments. Case-insensitive search for “Weather” returned the second segment at 6.00 s; an unrelated term and a blank query returned no results. The engine reported an end timestamp past the file length, so the prototype bounds it to the decoded duration. This was a workspace-only experiment with no media upload, Android integration, or Arabic, podcast, or phone performance data. The next validation is Arabic and English speech on representative Android devices before deciding on app integration and the processing engine.

### Arabic and English speech benchmark

Compared Whisper Tiny (F16, 74.1 MiB) with Whisper Base (Q5_1, 56.9 MiB) through pywhispercpp 1.5.1 on the same x86_64 workspace CPU with two threads. Used the first five test archive clips per language from [Google FLEURS](https://huggingface.co/datasets/google/fleurs/tree/70bb2e84b976b7e960aa89f1c648e09c59f894dd), Arabic Egypt and English US, resampled to mono 16 kHz PCM. The language was specified for each run. WER is the sum of word edits divided by the total reference words after case, punctuation and Arabic diacritic and letter normalization. Search hits count clips where the longest normalized reference word appeared in a timestamped segment.

| Language | Audio | Model | WER | Search hits | Transcription time | Peak process RSS |
| --- | ---: | --- | ---: | ---: | ---: | ---: |
| Arabic | 57.38 s | Tiny | 54/99 (54.5%) | 2/5 | 6.62 s | 186 MiB |
| Arabic | 57.38 s | Base Q5_1 | 33/99 (33.3%) | 3/5 | 16.53 s | 190 MiB |
| English | 40.86 s | Tiny | 14/104 (13.5%) | 4/5 | 5.81 s | 186 MiB |
| English | 40.86 s | Base Q5_1 | 8/104 (7.7%) | 5/5 | 13.09 s | 190 MiB |

Base Q5_1 is a candidate for further evaluation. The sample is small and contains read speech. Arabic search still missed two clips. The next comparison needs representative Arabic speech, including Omani speech, and longer authorized podcast excerpts. Android performance, battery, thermal behavior and in-app seek still require a physical device. This environment has no connected Android handset. No app integration or model selection for release has been made.

# Project state — 2026-12-03

Signed audit build59 / version1.0.0 / com.mawja.player is installable and passed available CI gates, but overall audit acceptance is INCOMPLETE under owner criterion: physical battery/thermal/long-duration, Android17 phone and car, actual Play-signed upgrade, WebView traffic/video and independent malicious-client/LMK validation remain unverified. Do not describe it as issue-free or publish to Play automatically. Owner last confirmed58 available to closed Alpha with5 opted-in testers; no change to Play tracks by this task.

Production source86c7c5641d21ac227da0644e013442e3f8af5673; CI47147060265 all5 jobs passed (build, runtime-profile, release, release-smoke, publish-verified). CPU-only test source25618ef7b246a07b100e79add5fd02e23d0d8173 / CI47152158368 succeeded using exact existing signed58/59, no app rebuild. Build workflow deliberately skips audit-only commits; standalone profile workflow handles them. doc/AUDIT_59.md contains Arabic report and limitations.

Fixes:2MiB metadata/8MiB NewPipe HTML read caps with gzip/chunked/BOM tests; foreground-only UI position polling; WebView pause/resume and known Manus/Plausible editor/analytics resource policy (not a guarantee of no third-party collection; YouTube services/ads intact); validated/bounded custom station fields; CPU-only local wake mode with network wake mode retained for streams. Refreshed publisher's broken Asharq audio URI to official v2 stereo endpoint. No system-language feature or UI/branding change. Kept coarse-only location and existing data schemas/key/cert; legacy three-host HTTP radio exceptions remain a documented risk.

Verification:19 release-guard +6 media-session tests locally; Kotlin tests/build;123 exact resolved production OSV modules with no matched advisories (coverage limitations documented).5 instrumentation tests passed;7 TV-audio sources ready, no player errors;6/6 destroyed MainActivities collected and pollJob null onStop. Signed58->59 update preserved saved Audius preference; local playback/background, permission grant/revoke, network toggles, rotation/restart, signed settings/theme/language/radio playback smoke passed with empty crash/ANR reports. Not all user files or real phone conditions tested.

Initial CI47143182091 failed on obsolete Asharq404 and last-Activity weak-ref probe. CI47144976564 fixed stream, captured HPROF on retained index5. Independent strong-root parser showed1 Activity, no strong GC-root path, only test-thread WeakReference.referent; corrected probe to ReferenceQueue without get during GC. Final retained=[]/6. Do not claim a proven application leak was fixed by test change. Heap evidence/diagnostic artifacts retained in those runs.

Runtime API35/Android15 x86_64 emulator. Unequal60s baseline/180s updated samples are diagnostic only, not a fair energy comparison. Initial PSS idle38.1->53.2MiB; background38.2->35.8; repeated-cycle52.6->51.3; activities6 before GC in both. Separate equal-window CPU test: idle0.00->0.05%, playing0.90->0.95%, background0.23->0.22% of one core; tiny differences do not establish an overall improvement. Matched CPU-test PSS25.9->26.7MiB idle,31.4->33.0 playing,32.4->33.1 background. WiFi dump confirms held ExoPlayer WifiLock in58 local playback and none held in59. Emulator battery readings are not actual device energy measurements.

Final APK artifact15747154405:4914628 bytes, SHA2562357a47ef0f45d62d62e8ef8eb163a7126efb70a8045d0a0d1a7cea70089153f. AAB artifact15748049091:9621077 bytes, SHA25628922cb725bdef22da0d37662a6a92c2ce0111f57477b09e12dc17099679a56e. Existing certificate63d1df1550d1541aaa87f48627c37256e5bac4af4ddfbcf85618da2cdc29c676. Downloaded final bytes match report; AAB cert independently checked; no fine location, private keystore files or test classes in inspected final contents. Guard verifies merged permission/export allowlists, no backup/broad-cleartext/debug, Auto metadata and no Automotive OS hardware conflict.

Artifacts: verification15746758509; runtime15747172813; signed smoke/update metrics15748079080; dependency scan15748241017; equal-window CPU15751111571. Delivered signed APK59, AAB59 and Arabic audit report as files. Native Library IDs recorded in delivery receipt, not required to rebuild code. Next: physical/Play update validation and unresolved evidence per report before full audit acceptance; owner decides any closed-track update. Roadmap doc/ROADMAP.md retains system-language support and next features; they are not shipped in59.
