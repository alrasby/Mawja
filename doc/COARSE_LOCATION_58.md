# Build58: approximate location only

2026-12-02. Baseline a03ce3262293dca773aaa8d43acd1103da227c67, previously signed57. Owner requested removal of unnecessary precise location after Play displayed ACCESS_FINE_LOCATION declaration.

Removed manifest fine-location permission and fine-permission alternatives from RegionResolver and PlaybackService. Keep ACCESS_COARSE_LOCATION and existing optional requests in Settings/Radio. Version1.0.0(58); package and signing key unchanged. No UI, radio catalog, player or telemetry changes.

## Evidence
Source3e07466b23eb2441173323fa6b8dce7a9759df03. https://github.com/alrasby/Mawja/actions/runs/46817699309 — all5 jobs passed. Local16 release-guard tests +6 media-session tests passed. CI unit tests/build and4 emulator instrumentation tests passed;7 TV-audio sources ready with no player errors; empty crash log. Optimized signed release smoke passed.

Release guard checks both actual APK permission dump and merged AAB manifest, refusing fine location and missing coarse location. Independently downloaded final files: both embedded manifests contain coarse permission and no fine permission. Final hashes match verified release report. AAB certificate independently matched existing upload certificate; CI verified APK signer against same certificate. Non-debuggable; Android Auto metadata/browser service retained; no automotive hardware declaration.

CertificateSHA25663d1df1550d1541aaa87f48627c37256e5bac4af4ddfbcf85618da2cdc29c676.
APK artifact15575875409:4914628 bytes; SHA256e3cc0599104efe3a64ce51e46f4e456e4ce75a420b474663b05ebf8ff615c84b.
AAB artifact15575656030:9618217 bytes; SHA256f7c419a34d24772bc5e9180d7537ec361dcafeb77deae87e8c28827c8adbe47c.
Report15574261885, runtime15574396058, signed smoke15575471605.

## Next
Replace57 with58 in pending closed testing and any other active track retaining57. Revisit precise-location declaration after affected active artifacts are replaced. Actual Play acceptance, physical phone/geolocation and head-unit verification are not claimed. No Play release submitted by this task.
