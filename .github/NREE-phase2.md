# NREE phase 2 — measured resource review (2026-12-22)

Baseline: successful main build 50964717828 took 61 runner-seconds (unit/debug/test APKs 28s; Gradle setup 11s and post-step 9s). Signed CPU comparison 50964717870 skipped by its existing audit-only guard. Runtime-profile and Trial already download the exact debug APK and instrumentation artifact. Preserve the release and trial variant builds, no-location check, exact dependency audit, runtime/physical playback, signed upgrade and publishing guards. Separate manual release/audit marker modes from ordinary developer pushes; no blanket docs filter or change to release flags. Review matched release-mode run timings before changing the graph. No measured redundant APK rebuild in default mode.

## Acceptance and rollback
Record exact commit, event, input/variant, each job's runner-seconds, cache/artifact transfer cost and outcomes; compare like-for-like successful runs. Estimates are not billed minutes. Preserve mandatory security, signing, upgrade and real-device checks, and leave billing/settings unchanged. Apply workflow changes only after a local or targeted validation and all necessary CI gates; use a separate revertable PR.
