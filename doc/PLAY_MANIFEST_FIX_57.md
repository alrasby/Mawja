# Play manifest rejection fixed in build57
Date:2026-12-01. Baseline243fd09. Verified source538b0802d5c1ca7ce8b7eb262f3d022ef74fce94.
CI https://github.com/alrasby/Mawja/actions/runs/46562964860 — all five jobs succeeded.

## Root cause and correction
Phone manifest declared android.hardware.type.automotive required=false along with com.google.android.gms.car.application. Play Console rejected this combination. Removed the Automotive OS feature, retained Android Auto media metadata, automotive_app_desc media capability and exported PlaybackService browser action. Only manifest/version and verification scripts changed. versionCode57, versionName1.0.0; same app ID and upload key.
Official reference: https://developer.android.com/media/implement/surfaces/cars — Android Auto phone declaration and Automotive OS manifest/module differ. No Automotive OS release was implemented in this fix.

## Verification
13 release verification rejection/acceptance tests;6 media-session-state tests; diff check; source descriptor check passed. Release guard now validates generated AAB manifest and APK badging: forbids automotive hardware in this phone build and requires Auto metadata/resource and exported browser service. JSON report records androidAutoDeclared=true, automotiveHardwareDeclared=false.
CI runtime instrumentation, UI/lifecycle profile and optimized signed APK smoke passed. Smoke exercised settings, theme, language, rotation, radio country/language filtering and live France24 audio. Crash files empty. No physical head unit used.
Independently downloaded final report and checked manifest/badging. APK/AAB signature match, non-debuggable. CertificateSHA25663d1df1550d1541aaa87f48627c37256e5bac4af4ddfbcf85618da2cdc29c676.
APK artifact15447558470:4914648 bytes; SHA25688969e6e01497b4f11b16e8632eac4f3b08f3e13e691943f1fb4700f82760ea8.
AAB artifact15447403792:9618300 bytes; SHA256e865d5c9b210244882af1bf32de4657ddbd3ae077a2e7aed1b2ab4c0aa659550.
Verification15446938386; runtime15446738032; signed smoke15447568481. Both delivered files match exact hashes/sizes.

## Next step and limitation
User should remove failed56 upload and upload Mawja-1.0.0-build57-upload.aab, release name1.0.0(57), then inspect Play's response. No claim of actual Play acceptance or physical car verification. No credentials changed or Play upload/publish performed.
