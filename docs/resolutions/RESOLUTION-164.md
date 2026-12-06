# RESOLUTION-164 — JDK 25 behavior lane (bootstrap + java25-e2e + CI)

Issue: project-lightpath/java-analysis-adapter#164 (carved from #155, part 1 of 2).
Branch: `issue-164-jdk25-lane` (base `main`).
Plan: `docs/plans/PLAN-164.md` (5 adversarial review rounds, plan declared
sound at round 5).

## Delivered

- `spike/scripts/bootstrap-jdk25.sh` — digest-pinned Temurin `25.0.5.1+2`,
  version+vendor-verified exactly like the #17 pattern (`JDK25_BOOTSTRAP`
  recovery path). All four platform digests verified byte-for-byte against
  the release assets (GitHub API, published 2026-11-18). BEHAVIOR pin only:
  `make java-lint` stays pinned to Temurin 17.0.21.1 — the 25 lane never
  takes a PMD measurement.
- `make java25-e2e` — (a) the launchability proof: the pinned Temurin 25
  compiles AND RUNS real Java 25 fixtures (classic static main, JEP 512
  instance main, JEP 512 compact source file, the latter from a launch-only
  root); (b) the javac CHA over the same sources under 25 via the full
  `JavaAnalysisAdapter.analyze` path (SootUp scene + CHA), asserting the
  `framework_entrypoint` root `demo.App#main` (rule `jvm-main-entrypoint`,
  POSSIBLE, EMITTED) and the DEFINITE `invokes` edge
  `demo.App#main -> demo.Helper#ping` — the call graph genuinely traversed
  25-compiled classfiles.
- Zero-test guard: `tools/gates/check_surefire_lane.py` (exact-count
  summation across the lane's `TEST-*.xml`; fails closed on absent report
  directory, no reports, failures, errors, skips, count mismatch, malformed
  or non-numeric attributes, empty-stem `TEST-.xml` decoys) + the boundary
  matrix (the 14 plan cells plus a negative-expected guard — 17 test
  methods) in `tools/gates/test_validators.py`. The recipe cleans the
  report directory first so the guard can never pass on a stale run.
- Wiring regressions: `Java25LaneWiringTest` (Makefile recipe shape and
  order, `--expected-tests` == `@Test` count of `Java25EndToEndTest` (the
  sync rule encoded as a test), pom exclusion/skip wiring, both bootstrap
  pins, CI job shape with no measurement steps).
- Additive CI job `java25-e2e` in `.github/workflows/ci.yml` (pattern:
  `adapter-coverage`; `persist-credentials: false`, setup-java 17 for the
  maven cache only, `make java25-e2e`, `if: always()` artifact upload with
  `if-no-files-found: warn`). Marking the check required is a repo-settings
  action for the owner.

## Hard constraints honored

1. `make java-lint` stays pinned to Temurin 17.0.21.1 (#64) — untouched;
   `Java25LaneWiringTest` asserts the 17 pin textually.
2. `JavacResolverAccuracyTest` does not run under 25 and gains no 25
   baseline: the lane asserts no resolver behavior (the RED commit message
   records this disposition for reviewers).
3. No `adapter-test` execution-count reduction: 1135 before and after
   (`default=1012 large=1 sootup=122 total=1135`, 2026-12-05 gate run).
4. No emission changes: `Java25EndToEndTest` asserts only probe-verified
   current behavior; instance-main and compact-file recognition is #165.

## Gaps recorded for #165 (deliberately not fixed here)

- A compact source file in the analysis source root makes `analyze()` throw
  `IllegalStateException: Java source has no top-level type`
  (`SourceMetadataScannerTextLayer07.read:66`). The lane keeps compact
  fixtures in a launch-only root that never enters `analyze()`.
- An instance main (`void main()`) emits no `framework_entrypoint` fact
  (`FrameworkEntrypointScanning.isClassicMain` requires `public static`).
  The lane asserts launchability only, with no negative assertion, so #165
  is free to add recognition without editing this lane.

## Evidence (all runs 2026-12-05, this worktree, Darwin arm64)

- `make java25-e2e`: 3/3 in the `java25-test` execution, 0 tests in the
  three unarmed executions, BUILD SUCCESS,
  `check_surefire_lane: OK: tests=3 failures=0 errors=0 skipped=0`.
- `make adapter-test`: `surefire tests: default=1012 large=1 sootup=122
  total=1135 (recorded baseline 1135)` — count unchanged.
- `make validator-test`: fully green (including the 15-cell guard matrix
  and the wiring regressions).
- `make java-lint`: zero findings (see EVIDENCE_164_01 commit).
- Preflight probes (bootstrap end-to-end, `--verify-home` accept/reject
  cells, launchability of all three fixture shapes, CHA-under-25 emission,
  heap bracket 1g OOM / 2g pass → 4g pin, no-flag surefire shape) are
  recorded in `docs/plans/PLAN-164.md`.

## Notes for reviewers

- The RED commit's assertion-level red is impossible by constraint #4 (the
  asserted behavior already exists on main); the RED commit therefore proves
  the assertions via a direct mvn run under the bootstrapped JDK 25 and
  carries the wiring-red (`make java25-e2e` no rule; three wiring
  regressions failing). Documented in the RED commit message.
- The CI job landed in GREEN rather than EVIDENCE (one-plan deviation,
  documented in the GREEN commit message): its wiring regression was
  committed in RED, so GREEN is the commit that must turn the validator
  lane green.
