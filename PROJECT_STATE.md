# Project state — 2026-12-01

Baseline main243fd09, last verified signed build56/sourcef0d9e89. Play Console rejected56: android.hardware.type.automotive (even required=false) conflicts with com.google.android.gms.car.application.

Build57 removes the Automotive OS hardware declaration from the phone manifest, preserving Android Auto metadata, media descriptor and exported media browser service. A separate Automotive OS package/module is outside this fix. Same applicationId and existing upload key.

Changed: app/src/main/AndroidManifest.xml, app/build.gradle.kts, scripts/verify-release.py, scripts/test-verify-release.py. Release guard checks final AAB manifest and APK badging, rejects automotive hardware, and requires Auto metadata and an exported MediaBrowserService. Added regression cases for optional/required automotive conflicts and missing Auto integration.

Local checks: 13 release-verification tests and6 media-session-state tests passed; git diff --check passed. CI, signed artifact verification and signed smoke pending. Do not deliver57 or claim Play acceptance until corresponding evidence. No physical car test or Play upload performed. Next: follow [play-release] CI through publish-verified, download/check hashes/certificate and deliver APK/AAB57 to user to replace rejected56. Preserve icon/background56.
