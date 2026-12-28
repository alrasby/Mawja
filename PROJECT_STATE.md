# AndroidX native symbols — candidate, not published

At 2901c3ff9e6839e378d07f07ebb4a0dcb5e6ec24 the unsigned local release APK and AAB built with Gradle 9.9.4, NDK r27d and CMake 3.22.1. The original signed 64 had 0/8. The rebuilt AAB has 8/8 FULL symbols with matching Build IDs in both bundle and ZIP. LLVM DWARF verification, exported JNI names versus 64, ELF alignment and APK 16 KiB zipalign passed. Missing symbols, mismatched Build IDs and absent libraries failed negative checks. The resolved dependency inventory did not change. See [source provenance](app/src/main/cpp/README.md).

Local unsigned AAB SHA-256 `369eb102b9b2d540cbc669adf3bed21fa719eae270e0059625ccad9448118359`. The symbols are specific to this build. Rebuild with the upload key, verify the signed artifacts and upgrade from 63, test graphics and preference persistence on Android, then check Play Console. Do not reuse these symbols for the previously delivered 64.

# Native symbol verification in 1.0.4 (64)

The [signed build](https://github.com/alrasby/Mawja/actions/runs/52079609243) passed package verification and the direct Android update from build 63 at `a5a976d56a7958867dcdbbe052ea39931fe192ca`. Both packages use the established upload certificate, passed 16 KiB checks, and contain eight byte-identical, pre-stripped AndroidX libraries across four ABIs. The independent FULL symbol check reported 0/8 and failed. The exact known pre-stripped inputs are explicitly non-blocking for artifact delivery. No genuine native symbol ZIP was generated. R8 mapping is present and its SHA-256 was verified. No Play Console upload was performed. [Native dependency and release evidence](https://github.com/alrasby/Mawja/actions/runs/52079609243/artifacts/17964453377).

# Official release 1.0.3 (63)

The [combined signed and Trial build](https://github.com/alrasby/Mawja/actions/runs/52065304389) passed at `f2f76e535574a841a9376a4262c2f0125b2c028a`, including ringtone tests, the direct signed upgrade from 62, the upload certificate and 16 KiB package checks. The owner had confirmed active dual-eSIM names and independent ringtone selection on Samsung settings. The AAB and APK were delivered to the Mawja Drive folder. No Play Console upload or rollout was performed. [Release notes](docs/RELEASE_63.md) and [SHA-256 provenance](https://github.com/alrasby/Mawja/actions/runs/52065304389/artifacts/17959313092).

# Local ringtone export

The Now Playing header offers ringtone export for local audio and video on Android 10 and newer. Media3 creates an AAC audio file in the shared Ringtones/Mawja folder. The system default is optional and requires user-granted WRITE_SETTINGS special access. Per-SIM selection opens system sound settings because public Android APIs do not expose a per-SIM ringtone setter. Verify the generated file and system picker on a device, including Samsung dual SIM. This work starts from main independently of the Al Jazeera evaluation branch.

## Active SIM and eSIM listing

The Samsung screenshots showed two active eSIM profiles while the old editor displayed generic modem slots. The new editor asks for optional phone-state permission when the user requests active SIMs. It reads the active subscriptions, uses the display name and embedded-SIM type, and offers a save-and-open-settings choice even without permission. It does not assign a SIM ringtone directly.

Source `80f33c7ab7e03b4915fc3cc8d812f9f3e367f07d` passed [Trial run 52062752293](https://github.com/alrasby/Mawja/actions/runs/52062752293). The matching [Trial APK and checksums](https://github.com/alrasby/Mawja/actions/runs/52062752293/artifacts/17956954336) are available for the owner's Samsung retest. Active dual-eSIM listing is pending verification on that handset. No official build or store publication was started.

## Ringtone editor and SIM selection follow-up

The owner recording showed the previous editor offering system default and settings only. The new assignment menu shows SIM destinations as supported, saves the tone, and gives the selected slot and copyable ringtone title before opening system sound settings. Per-SIM application still happens in Android settings and is unverified on Samsung hardware. Both sliders have one-second controls. The start can also use the Now Playing position. Preview and export share the same audio renderer and 350 ms linear fades.

Source `cd18a8a630e0b7a8b97cecbde37ef5a104120abe` passed [trial run 52055471815](https://github.com/alrasby/Mawja/actions/runs/52055471815) on attempt two. Both ringtone export tests passed on the first attempt. The existing local playback continuity test timed out on the first attempt and passed on retry. The [Trial APK and checksums](https://github.com/alrasby/Mawja/actions/runs/52055471815/artifacts/17954328032) remain separate from the stable baseline.

## Ringtone build evidence

| Role | Source and verification |
| --- | --- |
| Stable 1.0.2 (62) delivered baseline | [v1.0.2-build62](https://github.com/alrasby/Mawja/tree/v1.0.2-build62), [signed run 50584793483](https://github.com/alrasby/Mawja/actions/runs/50584793483) |
| Stable maintenance rebuilds | [run 50739699153](https://github.com/alrasby/Mawja/actions/runs/50739699153) and [warning-cleanup run 50746740421](https://github.com/alrasby/Mawja/actions/runs/50746740421) |
| Initial ringtone export | `0eed99e`, [Debug run 52052406031](https://github.com/alrasby/Mawja/actions/runs/52052406031) |
| Ringtone selection and preview | `2991b5adb124e1cba03a46e19b4b1d3f6d6c9d2e`, [Trial run 52052972512](https://github.com/alrasby/Mawja/actions/runs/52052972512), [APK and checksums](https://github.com/alrasby/Mawja/actions/runs/52052972512/artifacts/17954180399), [Android test output](https://github.com/alrasby/Mawja/actions/runs/52052972512/artifacts/17953518411) |

The editor selects a start and a 15–30 second duration and uses the same clip for audio-only preview and saved export. It waits for a known duration and declines files shorter than 15 seconds. The Android 15 emulator passed synthetic-media checks for a 15-second audio export and a 30-second video-to-audio export, including MediaStore ringtone registration. Samsung One UI ringtone visibility and independent assignment for SIM 1 and SIM 2 are pending a connected handset with two active SIMs. No official build or store upload was started for this change.

# Official radio player fallbacks

Nogoum FM and Sawt Al Farah show an Arabic or English button in the Radio grid and list to open their official players in the device browser. The original station IDs, URLs and playback routes remain intact. No signed URL or credentials are embedded.

The 26 December 2026 Nabdh report had 109 hourly observations. A metadata-only recheck at 13:05–13:06 UTC returned HTTP 200 with audio/mpeg headers for Al Rabia. The five Qatar streams had recent HLS program timestamps. Al Jazeera's official page identifies the same audio URL as Mawja, and its playlist sequence advanced from 12238364 to 12238366. Neither actual playback from a second device and network nor the difference in audible delay was measured here.

Before publishing, verify both official buttons in the Radio list and grid on Android. Play Al Rabia and the five Qatar streams on a second device and network. Compare the same Al Jazeera speech on Mawja and the official player at startup and after pause/resume. Retain existing signing and upgrade gates. This change is merged for source preparation only, with the Android build and signing deliberately deferred at the owner's request.

# Warning cleanup verification

## NREE phase 3 — proposed tooling checkpoint (2026-12-22)

Review-only proposal from main `e8dcdf2774150c07ec140bce4f97d115225f46e5`: add offline measurement script, its tests, exact-attempt evidence and policy; see [NREE phase 3](.github/NREE-phase3.md). Exact attempt-1 Jobs API main debug build: 45s. runtime-profile, radio-verification, trial-verification, release, release-smoke and publish-verified skipped under the existing debug mode. No measured saving for release-and-trial. Local tooling: 20 tests passed, included records validated. No app/source release, workflow or signature changes; no new build. Next: naturally occurring matched runs and owner review before merge. Existing product acceptance status below is unchanged.


Revision `8ce5a77a2ba484d80c3d6aef2284d0ba17c72682` passed the clean [signed rebuild](https://github.com/alrasby/Mawja/actions/runs/50746740421) and [Trial rebuild](https://github.com/alrasby/Mawja/actions/runs/50746777405). Gradle 9.9.4, Android Gradle Plugin 9.5.3 and Kotlin 2.5.0 eliminated the investigated Gradle, compiler and manifest deprecations. GitHub verifies the artifact archive digest before a local extractor reads the single APK or AAB. The upstream Buffer deprecation did not appear in the new download logs. All variants verify that the assembled package has no location grants.

The signed upgrade and playback checks passed. The signing certificate matched the existing upload key and the 16 KiB checks passed on the four supported ABIs. Java notices from Android signing and bundle tools and diagnostics from the emulator remain visible. Native symbol archives remain unavailable for the two pre-stripped AndroidX binaries. The official reference tag and previously delivered files retain their original revisions.

# Build 62 maintenance

The annotated tag [v1.0.2-build62](https://github.com/alrasby/Mawja/tree/v1.0.2-build62) points to the source of the delivered production and Trial builds, `a71f66e2d4bc4f5c61b1b6db5bc94b3f99cde582`. The maintenance revision `ac77b4b5a34ec7445ebdf1221d022df8a6ed9166` upgrades and pins six Actions to Node.js 24 versions. Debug, Trial and signed release outputs carry SHA-256 checksums and provenance with the source revision and run attempt. The binary artifacts are retained for 90 days in GitHub Actions.

A restore-tested source snapshot and Git history bundle with an expired radio URL token redacted were saved before maintenance. A separate patch preserves the older worktree's local edits. The original upstream history and the release tag retain their original object IDs.

The clean [Trial run](https://github.com/alrasby/Mawja/actions/runs/50739713509) passed. The [signed rebuild](https://github.com/alrasby/Mawja/actions/runs/50739699153) reused the verified upload certificate and passed the signed upgrade and playback tests. The APK and AAB contain the same application entries as the delivered build, with differences confined to embedded source revision metadata and AAB signature entries. The updated download action still emits an upstream Node `DEP0005` message. Gradle and Kotlin deprecation diagnostics remain visible.

# Release 62 compliance and verification

Build 62 is based on signed build 61. It replaces permission-based location with country hints and manual selection, adds native checks and tracks release acceptance in [RELEASE_62.md](docs/RELEASE_62.md).

The signed Android 15 [release run](https://github.com/alrasby/mawja/actions/runs/50584793483) passed on retry after a UIAutomator idle timeout. The upgrade retained the test preference and favorite, and the signed APK passed portrait and landscape playback, rotation, zoom and navigation. The [device audit](https://github.com/alrasby/mawja/actions/runs/50586511296) compared signed builds on one emulator. Median cold start was 708 to 672 ms. Playback PSS rose by about 1.2 MiB. Radio, Device and Library remained reachable at 150% font scale, with awkward wrapping on the English auto-detect button. The signed APK, Trial APK and AAB are in the [Mawja Drive folder](https://drive.google.com/drive/folders/1x9LudnRo1iYhfkspUKJb82KF9GVBTsXv). Play Console declarations and device-specific checks remain pending.

# Official release 1.0.1 (61)

The signed Google Play AAB for com.mawja.player passed [CI 50107751601](https://github.com/alrasby/mawja/actions/runs/50107751601) on source ab11bd27c393643c7f49637a937aeb628018340d. The upload certificate matches build 60. The emulator retained the seeded preference during the signed upgrade from build 58 and passed playback checks. [The AAB is in the Mawja Drive folder](https://drive.google.com/file/d/1i7z1BWl-3TOjaj38JCVsKxUTwG4TJn5I/view?usp=drivesdk). SHA-256: 8ff8a43cc3bfcff0d5c2e29624da31c7fd84e11b96a5d5e8160beea4b0838c95. Play Console acceptance and physical device verification are pending.

# Player spacing follow-up — 2026-12-08

Reduced the gaps marked in the device screenshots around artwork, metadata, timeline and transport. The player header stays pinned while content scrolls, and the audio cover adapts to the available viewport. Restart is a labeled icon next to the header controls for eligible local media. The [Android 15 trial](https://github.com/alrasby/mawja/actions/runs/48069535154) passed the pinned-header check, seeking a long local clip back to zero, audio tool smoke, and portrait/landscape fullscreen tests. The [trial APK checksum](https://github.com/alrasby/mawja/actions/runs/48069535154/artifacts/16173545742) was verified. The revised layout has not been verified on the physical Samsung device.

# Audio player refresh — 2026-12-08

Reviewed the supplied reference recording, including playback, sharing, LRC lyrics, queue and equalizer screens. Mawja's audio player now uses wider artwork and a dedicated tool row, with playback speed, system file sharing for local content URIs, track details, timed LRC import, and a queue that opens at the current item. The equalizer adds Rock, Pop, Off and one saved custom preset with five frequency regions and loudness. Video fullscreen and image adjustment remain on their existing path. The reference also showed add-to-playlist and album/artist shortcuts, which are outside this player change. The [Android 15 trial](https://github.com/alrasby/mawja/actions/runs/48064548827) passed audio tool navigation, equalizer preset selection, opening the LRC panel, queue, Android sharing, and video regressions. The [APK and checksum](https://github.com/alrasby/mawja/actions/runs/48064548827/artifacts/16168998206) were verified. Actual LRC import and physical audio-effect output were not measured.

# Optional fullscreen picture adjustment — 2026-12-05

Local fullscreen videos now offer original picture, brighter image, higher contrast and an on-device AI recommendation. Automatic adjustment samples one displayed frame and uses a small nearest-centroid model trained on synthetic exposure and contrast distortions. Correction is display-only and session-scoped, with the original SurfaceView retained until adjustment is applied. No upscale, denoise or export is included. The [Android 15 trial](https://github.com/alrasby/mawja/actions/runs/47526617946) passed frame-based recommendation, a measured brightness change in the rendered pixels, and preserved playback position, along with the previous playback and fullscreen regressions. [Trial APK](https://github.com/alrasby/mawja/actions/runs/47526617946/artifacts/15935901625) checksum verified on source `77a35ff51a6dce4e39726db5409c2a9bfa5f2b70`. Physical quality, battery and thermal tests are pending.

# Fullscreen playback settings — 2026-12-05

The fullscreen gear opens settings in a centered dialog instead of Media3's gear-anchored popup. Playback speed and audio track selection use the same player. The [Android 15 trial](https://github.com/alrasby/mawja/actions/runs/47524626896) passed menu bounds, speed selection, position, rotation, and folder navigation for portrait and landscape clips. Playback continuity tests also passed, including clearing the saved position when seeking back to the start. The [verified APK](https://github.com/alrasby/mawja/actions/runs/47524626896/artifacts/15934942495) is from source `db5d195a4649a7b27eca1210f4dc0357d80e6827`. Track switching with multiple audio streams and Samsung hardware remain unverified. Device-side AI video enhancement was discussed as a separate feature.

# Playback and system language update — 2026-12-05

The update adds system language by default with migration of explicit choices to Android's app-language settings on Android 13+, saved positions for seekable local files at least five minutes long, persistent name/date sorting per device media filter, and Media3 queue reorder/removal. Android Auto shares the session timeline and local resume callback. The [Android 15 trial run](https://github.com/alrasby/mawja/actions/runs/47521368691) passed MediaBrowser resume and queue regression, language resolution, radio browse, and public UI fullscreen regression for both fixture orientations on source `5ae476a642dc765a47ead118f59d01d7e4442170`. The [trial artifact](https://github.com/alrasby/mawja/actions/runs/47521368691/artifacts/15933283495) checksum verified. An actual vehicle remains necessary to verify head-unit UI. The roadmap records the approved order of later releases.

# Fullscreen navigation follow-up — 2026-12-05

Added 16 dp above the fullscreen controller's bottom system inset. System Back closes fullscreen and Now Playing together and returns to the existing folder. The corner exit icon returns to the video preview. [CI 47494843280](https://github.com/alrasby/mawja/actions/runs/47494843280) verified both fixture orientations, playback position, rotation, Back to the Movies folder, and a second Back exiting the app on Android 15. [Trial APK](https://github.com/alrasby/mawja/actions/runs/47494843280/artifacts/15922870875) and [screenshots](https://github.com/alrasby/mawja/actions/runs/47494843280/artifacts/15922870874) are from source `e1ceb00e0804949c9cb0eb204efd4821c4be32ec`.

# Fullscreen video controls — 2026-12-05

Fullscreen now uses separate corner buttons for fit/zoom and exit. The Media3 controller respects system-bar and display-cutout insets independently of the video. [Android 15 trial verification](https://github.com/alrasby/mawja/actions/runs/47492592553) passed on source `bc669e4fee46a695539d46b654d6580254f261e9` for portrait and landscape clips, rotation, retained position, and playback resume. The [screenshots](https://github.com/alrasby/mawja/actions/runs/47492592553/artifacts/15920833344) show the full timeline, times and settings. The [APK artifact](https://github.com/alrasby/mawja/actions/runs/47492592553/artifacts/15920953037) checksum verified. The previous trial used a different test certificate, so replacing it requires uninstalling that trial first. Samsung One UI and Secure Folder were not tested on physical hardware.

# Side-by-side trial APK — 2026-12-05

The radio verification branch builds `Mawja-Trial.apk` with `assembleTrial`. Its package is `com.mawja.player.trial` and its launcher shows Mawja Trial or موجّه التجريبي. The APK is test-signed with debugging disabled. Android 15 emulator installation and launch passed for both the main and trial packages in [CI 47487334521](https://github.com/alrasby/mawja/actions/runs/47487334521) on source `bdca269d8f54dd4c6443a2901ca17ea1c9505994`. The [trial artifact](https://github.com/alrasby/mawja/actions/runs/47487334521/artifacts/15919655429) contains the APK and checksum. Secure Folder behavior requires a Samsung handset.

# Radio and location verification — 2026-12-05

The radio verification branch adds Android approximate-location provider fallback, offline country boundaries, and manual country selection from Local. World country lookup can use all four directory mirrors. The official ZIZ HTTPS feed restores a direct option for Saint Kitts and Nevis. [GitHub Actions 47484706717](https://github.com/alrasby/mawja/actions/runs/47484706717) passed Android 10 and 15 location tests and live app playback for 23 sampled countries. Audio payloads were observed from at least one link for 231 of 234 directory codes in separate host checks. Details and remaining gaps are in [the radio verification record](doc/RADIO_LOCATION_DATA.md).

# In progress — video build60, 2026-12-04

Owner approved fullscreen/fit/zoom video work and discussing optional AI. Root cause: NowPlaying forced all video into16:9 with PlayerView controls disabled and no fullscreen action. Native preview now observes VideoSize, fullscreen uses the same controller in one attached surface, optional zoom crops without stretching, localized AR/EN controls and dialog-scoped immersive/Back behavior. No permissions/dependencies/data/key change. AI local/cloud/defer question pending; no model or cloud uploads implemented. Added generated portrait/landscape video public-UI checks to debug runtime and exact signed APK smoke. Changes not yet built or runtime verified. Next: focused guards, CI build/runtime/sign/update/video gates; inspect captured video images and deliver only if passed. Previous59 audit limitations below remain applicable.

# Project state — 2026-12-03

Signed audit build59 / version1.0.0 / com.mawja.player is installable and passed available CI gates, but overall audit acceptance is INCOMPLETE under owner criterion: physical battery/thermal/long-duration, Android17 phone and car, actual Play-signed upgrade, WebView traffic/video and independent malicious-client/LMK validation remain unverified. Do not describe it as issue-free or publish to Play automatically. Owner last confirmed58 available to closed Alpha with5 opted-in testers; no change to Play tracks by this task.

Production source86c7c5641d21ac227da0644e013442e3f8af5673; CI47147060265 all5 jobs passed (build, runtime-profile, release, release-smoke, publish-verified). CPU-only test source25618ef7b246a07b100e79add5fd02e23d0d8173 / CI47152158368 succeeded using exact existing signed58/59, no app rebuild. Build workflow deliberately skips audit-only commits; standalone profile workflow handles them. doc/AUDIT_59.md contains Arabic report and limitations.

Fixes:2MiB metadata/8MiB NewPipe HTML read caps with gzip/chunked/BOM tests; foreground-only UI position polling; WebView pause/resume and known Manus/Plausible editor/analytics resource policy (not a guarantee of no third-party collection; YouTube services/ads intact); validated/bounded custom station fields; CPU-only local wake mode with network wake mode retained for streams. Refreshed publisher's broken Asharq audio URI to official v2 stereo endpoint. No system-language feature or UI/branding change. Kept coarse-only location and existing data schemas/key/cert; legacy three-host HTTP radio exceptions remain a documented risk.

Verification:19 release-guard +6 media-session tests locally; Kotlin tests/build;123 exact resolved production OSV modules with no matched advisories (coverage limitations documented).5 instrumentation tests passed;7 TV-audio sources ready, no player errors;6/6 destroyed MainActivities collected and pollJob null onStop. Signed58->59 update preserved saved Audius preference; local playback/background, permission grant/revoke, network toggles, rotation/restart, signed settings/theme/language/radio playback smoke passed with empty crash/ANR reports. Not all user files or real phone conditions tested.

Initial CI47143182091 failed on obsolete Asharq404 and last-Activity weak-ref probe. CI47144976564 fixed stream, captured HPROF on retained index5. Independent strong-root parser showed1 Activity, no strong GC-root path, only test-thread WeakReference.referent; corrected probe to ReferenceQueue without get during GC. Final retained=[]/6. Do not claim a proven application leak was fixed by test change. Heap evidence/diagnostic artifacts retained in those runs.

Runtime API35/Android15 x86_64 emulator. Unequal60s baseline/180s updated samples are diagnostic only, not a fair energy comparison. Initial PSS idle38.1->53.2MiB; background38.2->35.8; repeated-cycle52.6->51.3; activities6 before GC in both. Separate equal-window CPU test: idle0.00->0.05%, playing0.90->0.95%, background0.23->0.22% of one core; tiny differences do not establish an overall improvement. Matched CPU-test PSS25.9->26.7MiB idle,31.4->33.0 playing,32.4->33.1 background. WiFi dump confirms held ExoPlayer WifiLock in58 local playback and none held in59. Emulator battery readings are not actual device energy measurements.

Final APK artifact15747154405:4914628 bytes, SHA2562357a47ef0f45d62d62e8ef8eb163a7126efb70a8045d0a0d1a7cea70089153f. AAB artifact15748049091:9621077 bytes, SHA25628922cb725bdef22da0d37662a6a92c2ce0111f57477b09e12dc17099679a56e. Existing certificate63d1df1550d1541aaa87f48627c37256e5bac4af4ddfbcf85618da2cdc29c676. Downloaded final bytes match report; AAB cert independently checked; no fine location, private keystore files or test classes in inspected final contents. Guard verifies merged permission/export allowlists, no backup/broad-cleartext/debug, Auto metadata and no Automotive OS hardware conflict.

Artifacts: verification15746758509; runtime15747172813; signed smoke/update metrics15748079080; dependency scan15748241017; equal-window CPU15751111571. Delivered signed APK59, AAB59 and Arabic audit report as files. Native Library IDs recorded in delivery receipt, not required to rebuild code. Next: physical/Play update validation and unresolved evidence per report before full audit acceptance; owner decides any closed-track update. Roadmap doc/ROADMAP.md retains system-language support and next features; they are not shipped in59.
