# Project state — 2026-12-02

Build58 pending: owner requested removal of unnecessary ACCESS_FINE_LOCATION after Play requested precise-location justification. Baseline main a03ce3262293dca773aaa8d43acd1103da227c67 / signed build57. Remove precise-location manifest declaration and obsolete fine-permission alternatives in RegionResolver/PlaybackService; retain coarse permission and existing optional runtime requests. VersionCode58, versionName1.0.0, same application ID/upload key/branding.

Release guard now checks actual APK permissions and merged AAB manifest: rejects fine location and requires coarse location. Local:16 release-verification tests +6 media-session-state tests passed; diff check passed. CI Android build/runtime/signature/signed smoke pending. Do not deliver58 until all gates pass; no Play upload or physical device/car test performed. Next: run one [play-release] build on this revision, verify both signed artifacts and existing certificate, deliver58 to replace57 in pending tracks.

Previous verified release:
Verified signed build57 (1.0.0, com.mawja.player), source538b0802d5c1ca7ce8b7eb262f3d022ef74fce94. CI46562964860 succeeded: build, runtime-profile, release, release-smoke, publish-verified.
Play rejected56 because optional android.hardware.type.automotive conflicted with Android Auto metadata. Removed the feature from the phone manifest; retained metadata, media descriptor and exported MediaBrowserService. Android Automotive OS needs a separate target; not added here. Icons/playback unchanged.
Changed: app/src/main/AndroidManifest.xml, app/build.gradle.kts, scripts/verify-release.py, scripts/test-verify-release.py. Added final APK/AAB checks and five rejection cases (optional/required feature, APK feature, missing Auto metadata, missing browser service).
Local:13 release guard and6 media-session tests passed; diff check and source Auto descriptor check passed. CI build/instrumentation/UI/runtime/signing/signed smoke all passed. Downloaded AAB manifest and APK badging independently confirm no automotive feature and Auto metadata present; existing certificate retained.
Delivered signed APK/AAB57, hashes matched report. Details doc/PLAY_MANIFEST_FIX_57.md. Next: user removes rejected56 upload and uploads57 to internal testing. Actual Play acceptance and real car test remain unconfirmed; no Play publish performed.
