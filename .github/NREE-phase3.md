# NREE phase 3 — evidence-first resource accounting (Mawja)
Proposed 2026-12-22; review-only branch. No workflow, trigger, job, application code, signing policy, billing, branch protection or publication changes. Offline advisory tool; never an authorization for reuse, merge or release.

## Before starting a build
1. Check the exact head, base, requested variant/inputs, trigger and required gates.
   Read the status of existing successful, pending or failed runs for that revision.
   Do not dispatch a duplicate run; diagnose failure and retry only the affected
   necessary job when compatible with its dependencies and artifact retention.
2. Run cheap source-local validation first (syntax, lock/manifest consistency,
   targeted unit tests and artifact identity). Don't replace CI with simulations.
3. Reuse artifacts only with independently verified exact source, variant,
   toolchain/lock, successful applicable job+attempt, SHA-256, integrity,
   signing identity and unexpired trusted storage; otherwise fail closed or run
   the original approved path. Never reuse private keys or user data; never
   substitute debug signing for production or fresh publisher data with stale data.
4. Preserve required unit/lint, build, compatibility, security, signing, upgrade
   and real-device/release gates. Maintain existing merge protections. For a
   failed gate, record evidence; do not authorize a merge on this report.

## Measuring completed runs (no new Actions)
Use Python 3 and the standard library. Run the local tests from the repository root:
```sh
python3 -m unittest discover -s .github/scripts -p test_nree_measure.py -v
```
Use read-only GitHub REST exports for the exact run attempt, not a latest-attempt
jobs page. With an existing authorized GitHub CLI session:
```sh
repo=alrasby/Mawja
id=51065071325
attempt=1  # confirm this independently in run metadata
gh api "repos/$repo/actions/runs/$id/attempts/$attempt" > run.json
gh api --paginate --slurp "repos/$repo/actions/runs/$id/attempts/$attempt/jobs?per_page=100" > pages.json
jq -e 'if (length > 0 and ([.[].total_count] | unique | length) == 1)
       then {total_count: .[0].total_count, jobs: [.[].jobs[]]}
       else error("missing or inconsistent pages") end' pages.json > jobs.json
```
Create an independently reviewed expected.json; don't use values copied from
an untrusted artifact as the expected identity. Example for the recorded project scope (confirm the exact workflow ID, source,
run and attempt):
```json
{
  "repository": "alrasby/Mawja",
  "id": 51065071325,
  "run_attempt": 1,
  "workflow_id": 411665892,
  "head_sha": "e8dcdf2774150c07ec140bce4f97d115225f46e5",
  "event": "push",
  "scope": "Mawja debug main push / no trial or release",
  "required_jobs": [
    "build"
  ],
  "extra_required_jobs": []
}
```
The common required jobs list defines the stable comparison scope.
Include new required preparation jobs in extra_required_jobs on that run.
Review the actual steps, tests, options, permissions, runner type, cache state
and other release gates independently; job names alone cannot prove equivalence.

```sh
jq -n --slurpfile e expected.json --slurpfile r run.json --slurpfile j jobs.json \
  '{expected:$e[0],run:$r[0],jobs:$j[0]}' > record.json
python3 .github/scripts/nree_measure.py record.json
# Same reviewed scope, only once a relevant successful comparison naturally occurs:
python3 .github/scripts/nree_measure.py baseline.json --compare current.json
```
The script rejects incomplete pages, mismatched source/repo/run/attempt,
nonterminal jobs, duplicate/ambiguous jobs, missing timestamps, missing required
jobs and incomparable scope/runner labels. Skipped required jobs and failed runs
cannot be counted as comparable savings. It sums all non-skipped job durations,
including failed and setup/transfer time recorded in the job intervals, rather
than parallel wall time. Report retries separately (one attempt per record).
A single observed delta is not causal proof, guaranteed saving or billed cost.
Use several like-for-like natural runs; record warm/cold caches separately.


## Project-specific scope and measured baseline
Exact attempt-1 Jobs API main debug build: 45s. runtime-profile, radio-verification, trial-verification, release, release-smoke and publish-verified skipped under the existing debug mode. No measured saving for release-and-trial.

- [Run 51065071325, attempt 1](https://github.com/alrasby/Mawja/actions/runs/51065071325/attempts/1) on `e8dcdf2774150c07ec140bce4f97d115225f46e5` — Mawja debug main push / no trial or release.

Keep debug, radio, Trial, production variants and input selectors distinct. For release-and-trial only on a real approved combined request and exact main, reuse only the verified same-run debug/instrumentation artifacts; retain dependency audit, no-location, signed upgrade, playback/runtime profile and publication checks.

Evidence files are a minimal projection of the full GitHub REST exact-attempt run and complete attempt-jobs response (all jobs, job IDs, source, attempt, status, timestamps, labels, totals). No secrets or artifacts copied. Scope and required job names were independently reviewed; these records only establish the listed job-level evidence. Review individual steps and all applicable gates separately. Reproduce locally without GitHub Actions:

```sh
python3 .github/scripts/nree_measure.py .github/nree/evidence/51065071325-attempt1.json
```

The identical shared Python code and 20 unit tests passed locally, and every included evidence record validated with the tool. No new Android build run; do not remove or weaken existing checks. Next: use the same scope on naturally occurring comparable runs; separately review cache state and all acceptance gates. Do not merge without owner approval.
