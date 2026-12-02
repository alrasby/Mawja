# Project state — 2026-12-02

Verified signed build58 (1.0.0, com.mawja.player), source3e07466b23eb2441173323fa6b8dce7a9759df03. CI46817699309: build, runtime-profile, release, release-smoke and publish-verified all succeeded.

Removed unnecessary ACCESS_FINE_LOCATION from manifest and obsolete fine-permission alternatives in RegionResolver/PlaybackService. Existing coarse-only optional runtime requests remain. Release guard rejects precise location in APK permissions and merged AAB manifest and requires coarse permission. Android Auto integration and branding retained.

Checks:16 release-verification tests +6 media-session-state tests passed locally and in CI; unit tests/build passed;4 emulator instrumentation tests passed, including all7 reviewed TV-audio streams and car radio browser categories; crash log empty. Optimized signed APK UI/playback smoke passed. Downloaded final APK/AAB58 match release report hashes; both actual manifests have coarse permission and no fine permission. Same upload certificate63d1df1550d1541aaa87f48627c37256e5bac4af4ddfbcf85618da2cdc29c676. Details doc/COARSE_LOCATION_58.md.

Next: user replaces57 with58 in pending closed test and other active tracks as needed. No Play upload/publish or real phone/car verification performed. Remaining data-safety form must match third-party WebView behavior; code inspection identified YouTube error/QoE reporting and hosted analytics, not a phone traffic capture. No telemetry changes in58.
