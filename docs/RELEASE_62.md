# Mawja 1.0.2 (62)

Package com.mawja.player. Build 61 is the functional and signing baseline. This release does not change the Play Console review or test tracks.

## Location and Data safety review

The app determines a country from a manual selection, cellular network, SIM or system region. Radio and Android Auto share that selection. YouTube retains its separate manual country setting and otherwise uses the device country hints. City-level proximity sorting is unavailable through this country-only path. APK and AAB permissions are both allowlisted and the manifest removes location grants contributed by dependencies.

The privacy policy and Play Data safety answers should distinguish device location access from regional parameters sent to external services. The release does not request GPS or approximate-location permission. A chosen or inferred country can be sent to radio and video services to request regional results. This review is limited to the changed region handling. The owner should reconcile the existing public policy and form with actual network behavior and third-party service disclosures before submission.

## Release verification

GitHub Actions verifies the upload certificate against build 61, final permissions, 16 KiB ELF and packaging alignment, and any original native symbols against their Build IDs. It preserves R8 mapping and any genuine native symbol archive. The build 61 AndroidX libraries already meet ELF alignment on all four ABIs and are stripped. FULL symbol generation is enabled for 62. The published AARs for graphics-path 1.1.0 and datastore-core-android 1.3.0 were also checked. Both ship stripped libraries on all four ABIs, so the release retains the existing dependencies.

The signed Android 15 smoke run uses build 61 as its upgrade baseline, including seeded preferences and a favorite. Other checks cover audio, fullscreen video, local radio, a live station, podcast browsing, RSS playback from NPR News Now, and audio permission revocation. Device-specific behavior and store-side compliance require separate verification.

After approval, review the internal test track that still contains 57 and update the affected tracks through Play Console. Verify whether the location declaration request clears before the reported 28 January 2027 deadline.
