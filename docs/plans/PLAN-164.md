# PLAN-164 — JDK 25 behavior lane (bootstrap + java25-e2e + CI)

Issue: project-lightpath/java-analysis-adapter#164 (carved from #155, part 1 of 2).
Part 2 — JEP 512 recognition via the javac index — is #165 and consumes this lane.

## Goal

Land the JDK 25 toolchain as a **behavior lane only**: a digest-pinned Temurin 25
bootstrap, a `make java25-e2e` target that compiles AND RUNS real Java 25
fixtures (instance main, compact source files) and runs the adapter's full
analyze path (javac CHA) under 25 over the fixtures that can enter it today —
the classic-main fixture is analyzed with full assertions, and the
instance-main fixture is analyzed assertion-free (see "CodeRabbit round 1"
below); compact source files are launch-only, because a compact file in the
analysis source root makes the scanner throw today (the #165 gap recorded
below) — plus an additive CI job. **No emission changes** — recognition work
is #165.

## Hard constraints (from #155/#164, enforced throughout)

1. `make java-lint` stays pinned to Temurin 17.0.21.1 (#64 GodClass divergence).
   The 25 lane never takes PMD measurements.
2. `JavacResolverAccuracyTest` does not run under 25 and gains no 25 baseline
   here: this lane asserts NO resolver behavior, so no baseline record is needed.
3. No `adapter-test` execution-count reduction (count stays 1135).
4. No emission changes: the lane asserts only behavior that exists on main
   today (probe-verified below).

## Preflight evidence (all probes run 2026-12-05, this worktree, Darwin arm64)

Every claim below was verified empirically or against the primary artifact:

- **Temurin release is real**: `jdk-25.0.5.1+2` published 2026-11-18
  (GitHub API, `adoptium/temurin25-binaries`). All four platform digests in the
  untracked draft `spike/scripts/bootstrap-jdk25.sh` match the release assets
  byte-for-byte (aarch64_mac, x64_mac, x64_linux, aarch64_linux). The script is
  a faithful clone of `bootstrap-jdk17.sh` (same lock/partial-file/cleanup/
  signal handling, same `--verify-home` before platform selection).
- **Bootstrap end-to-end**: the draft script downloaded, digest-verified,
  extracted, and probed the JDK; `java -version` reports
  `Temurin-25.0.5.1+2 (build 25.0.5.1+2-LTS)` — the vendor-token check matches.
- **`--verify-home` semantics** mirror jdk17: accepts the macOS bundle root and
  `Contents/Home`; rejects the pinned JDK 17 install; rejects a non-JDK dir.
- **Launchability under 25** (`--release 25` compile + `java` run, exit 0 and
  expected stdout): classic `public static void main(String[])`; JEP 512
  instance main (`void main()` in a normal class); JEP 512 compact source file
  (implicitly declared class `void main()`, unnamed package, own compile root).
- **Adapter CHA under 25**: full `JavaAnalysisAdapter.analyze(context)` (the
  SootUp scene + CHA path — `SootUpBaseGraphProvider.analyze` runs) on the
  JVM 25 runtime over `--release 25`-compiled classes emits
  `framework_entrypoint` `demo.App#main` (rule `jvm-main-entrypoint`,
  certainty POSSIBLE) AND a DEFINITE `invokes` provider fact
  `demo.App#main -> demo.Helper#ping`. SootUp 3.0.1 parses Java 25 classfiles.
- **Maven under 25**: maven 3.9.11 + surefire 3.6.1 run the test suite under
  JVM 25 (`FrameworkEntrypointFactsTest` 43/43; compile at `--release 17`).
- **Surefire `-Dtest` x groups interaction (probe-proven)**:
  `mvn -B -ntp test -f pom.xml -Dtest=ServiceLoaderEndToEndTest
  -Dsurefire.failIfNoSpecifiedTests=false` (under the pinned JDK 17) ran 4
  tests ONLY in the `sootup-test` execution and 0 in `default-test` (which
  excludes group `sootup`). `-Dtest` INTERSECTS with each execution's group
  filters; it does not override them. This makes the lane wiring
  deterministic. A second probe established the no-flag shape:
  `mvn -B -ntp test -f pom.xml -Dtest=ServiceLoaderEndToEndTest` (same JDK 17,
  same three executions, NO `failIfNoSpecifiedTests` flag) exited 0
  (`NO-FLAG-RUN-OK`, 2026-12-05) — surefire does not fail the zero-match
  unarmed executions.

## Known gaps — recorded for #165, deliberately NOT fixed here

- A compact source file inside the analysis source root makes `analyze()`
  throw `IllegalStateException: Java source has no top-level type`
  (`SourceMetadataScannerTextLayer07.read:66`). Probe-verified. The lane keeps
  compact fixtures in a launch-only root that never enters `analyze()`.
- An instance main (`void main()`) emits NO `framework_entrypoint` fact
  (`isClassicMain` requires `public static`). Probe-verified. The lane asserts
  launchability for it but asserts NOTHING about its emission — no negative
  assertion either, so #165 is free to add recognition without editing this lane.

## Design

### 1. `spike/scripts/bootstrap-jdk25.sh` (keep verified draft, chmod +x)

Digest-pinned Temurin `25.0.5.1+2`, version+vendor-verified exactly like
`bootstrap-jdk17.sh` (same structure, `JDK25_*` names, `JDK25_BOOTSTRAP`
override). Comment block states explicitly: BEHAVIOR pin only, never a
measurement lane; `make java-lint` stays on 17.0.21.1.

### 2. Test class `src/test/java/.../Java25EndToEndTest.java`, `@Tag("java25")`

Fixtures in `src/test/resources/java25-e2e/<fixture>/` (the copy mechanics
mirror the `e2e/service-loader` extracted-directory pattern, but under a
lane-owned root — DEVIATION from the original `e2e/java25` layout, forced by
a contract the rebase surfaced: #153's `E2eScenarioSuiteTest` discovers every
`/e2e/<group>/<scenario>/` directory as a scenario requiring an
`expected-facts.json` sidecar and runs it in the default (JDK 17) lane, where
`--release 25` fixtures cannot compile):

- `run-and-analyze/src/main/java/demo/App.java` — classic static main calling
  `Helper.ping()`.
- `run-and-analyze/src/main/java/demo/Helper.java`.
- `instance-main/src/main/java/demo/InstanceMain.java` — `void main()` (JEP 512).
- `compact-launch/src/launch/java/Compact.java` — implicitly declared class
  (launch-only root, never analyzed; see gaps).

Tests (all under the lane JVM; first assertion is a hard guard
`Runtime.version().feature() == 25` so a mis-wired run fails loudly):

1. `classicMainCompilesRunsAndChaEmitsEntrypointRoot` — compile
   `run-and-analyze` with `--release 25`; RUN `demo.App` (exit 0 + markers);
   `analyze()` full path with `javaRelease(25)`; assert the
   `framework_entrypoint` fact `demo.App#main` (rule `jvm-main-entrypoint`,
   certainty POSSIBLE, status EMITTED) and the DEFINITE `invokes` provider fact
   `demo.App#main -> demo.Helper#ping` (the CHA genuinely traversed
   25-compiled classes).
2. `instanceMainCompilesAndRuns` — compile + RUN `demo.InstanceMain`
   (launchability only; no emission assertion — #165).
3. `compactSourceFileCompilesAndRuns` — compile + RUN `Compact` from its
   launch-only root (launchability only; no analysis — #165).

Compilation uses `ToolProvider.getSystemJavaCompiler()` (the lane JVM is 25, so
`--release 25` is available); launching uses `Path.of(System.getProperty(
"java.home"), "bin", "java")` via ProcessBuilder.

### 3. `pom.xml` surefire wiring (additive)

- `default-test` execution: `excludedGroups` becomes
  `large-archive,sootup,java25` — the new class is invisible to
  `make adapter-test` / `make adapter-coverage` (count stays 1135; the lane's
  tests cannot run under the JDK the default lanes use).
- New execution `java25-test`: `<groups>java25</groups>`,
  `<skip>${java25.skip}</skip>`, own `reportsDirectory`
  `target/surefire-reports-java25`, `argLine -Xmx4g
  -Djunit.jupiter.execution.parallel.config.fixed.parallelism=1` — review R1-F1
  / R2-F2: the lane's first test DOES build a SootUp scene (`analyze()` full
  path), and AGENTS records 1–3 GB heaps OOMing scene lanes. Empirically
  probed (2026-12-05, this worktree, pinned Temurin 25.0.5.1+2): the exact
  the lane workload — compile `--release 25`, run all three fixtures, full
  `analyze()` with a 2-class scene — PASSES under a genuinely bounded
  `-Xmx2g` (single trial) and OOMs under `-Xmx1g` (failure inside
  `sootup.java.core.views.JavaView` class materialization, consistent with the
  repo's ASM-materialization records). That one-scene bracket is SUPERSEDED
  for pinning by the CodeRabbit-round-1 re-probe (see the SA-F1 disposition):
  the post-CR-1 two-scene workload (both `analyze()` calls in one JVM) also
  passes under `-Xmx2g`, so the pin doubles the smallest heap known to pass
  the ACTUAL workload (single trial — no two-scene OOM point was measured).
  AGENTS records near-boundary heap OOMs as INTERMITTENT, so single-trial
  passes are weak evidence. The pin therefore follows the sootup
  lane's own sizing convention (measured OOM bracket 1–3g → pinned 6g = 2x
  the upper bracket bound): **`-Xmx4g`** = 2x the smallest heap known to
  pass the actual two-scene workload (the re-probed 2g, single trial — no
  two-scene OOM point was measured, so 2g is a passing value, not a bracket
  upper bound), serial execution. `${jacoco.agent}` is
  deliberately omitted (review R1-F5) — the execution is skipped in
  `adapter-coverage`; a comment in the pom states that including this lane in
  coverage later requires adding the agent.
- New pom property `<java25.skip>true</java25.skip>` — every plain `mvn test`
  (adapter-test, adapter-coverage, e2e-test, CI jobs) skips the execution;
  only the java25-e2e lane passes `-Djava25.skip=false`.

### 4. Makefile target

```make
java25-e2e:
	rm -rf target/surefire-reports-java25
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk25.sh --verify-home "$${JDK25_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk25.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp test -f pom.xml -Djava25.skip=false \
	  -Dtest=Java25EndToEndTest && \
	python3 tools/gates/check_surefire_lane.py \
	  --reports target/surefire-reports-java25 --expected-tests 3
```

Mirrors the `java-lint` bootstrap pattern (`JDK25_BOOTSTRAP` recovery path;
recipe shape identical to `java-lint`'s). The recipe CLEANS the lane's report
directory first (review R2-F1) exactly like `make adapter-test` does for the
three default dirs (Makefile:23), so the post-run guard can never be
satisfied by a stale previous run: a silently skipped execution leaves the
directory absent and the guard fails on missing reports. Add `java25-e2e` to
`.PHONY` (review R2-F4).
`-Dtest` narrows the other executions to zero (probe-proven intersection);
`-Djava25.skip=false` arms only the `java25-test` execution, so the 1135-test
default suite never runs under 25. NO
`-Dsurefire.failIfNoSpecifiedTests=false` (reviews R1-F2/R2-F3): the repo's
own `make e2e-test` lane runs `-Dtest=ServiceLoaderEndToEndTest` with no such
flag against a class matching zero tests in `default-test` (the same
zero-match shape), the `service-loader-e2e` CI job is green on main, and the
identical no-flag invocation was re-probed locally (2026-12-05,
`NO-FLAG-RUN-OK`). There is deliberately NO fallback that drops `-Dtest`:
that would arm the entire default suite under 25 and violate this plan's own
invariant. The post-run check (`check_surefire_lane.py`, a validator-lane
script in `tools/gates/` — the AGENTS-sanctioned location — tested by
`make validator-test`) requires, across the lane's TEST-*.xml: total
`tests == 3`, `failures == 0`, `errors == 0`, `skipped == 0` (a skipped test
is a silent lane reduction, so it fails too). Its `validator-test` matrix
(review R3-F3, derived from the guard's boundary conditions):
1. happy path: three-method class report, 3/0/0/0 → pass;
2. reports directory ABSENT (the silently-skipped-execution case) → fail;
3. directory present, no TEST-*.xml → fail;
4. failures = 1 → fail;
5. errors = 1 → fail;
6. skipped = 1 → fail;
7. tests = 2 (a dropped @Test) → fail;
8. tests = 4 (an un-bumped Makefile constant) → fail;
9. malformed XML → fail;
10. multiple TEST-*.xml files whose counts SUM to 3/0/0/0 → pass (summation
    is the guard's core operation; single-file cells alone do not cover it);
11. multiple files with the failure in the SECOND file → fail;
12. non-numeric or absent count attributes (`tests="abc"`, missing attribute,
    `tests=""`) → fail cleanly (the CoverageFloorTest analogs
    `test_non_numeric_floor_fails_cleanly` / `test_vacuous_report_fails`);
13. a non-`TEST-*.xml` file present in the directory → ignored, not a crash;
14. PAIRWISE (review R5-F3): a decoy non-`TEST-*.xml` file alongside MULTIPLE
    summing TEST-*.xml files (glob filtering x summation interaction) →
    pass; plus the glob's own boundary: a file named exactly `TEST-.xml`
    (empty stem) must be ignored, not crash.
This is the zero-test guard: a renamed class, a dropped tag, or a silently
skipped execution fails the lane loudly on missing or short reports. Sync
rule (review R3-F4): adding a `@Test` to `Java25EndToEndTest` requires
bumping `--expected-tests` in the Makefile recipe in the same change — the
guard is exact by design and must never be weakened to a `>=` bound.

Wiring-regression tests (review R4-F3), mirroring `Jdk17LintPinConsistencyTest`
/ `CoverageLaneWiringTest` / `SupplyChainWiringTest` in
`tools/gates/test_validators.py` — a new `Java25LaneWiringTest` module
asserting, textually against the repo files:
- the Makefile has a `java25-e2e` target listed in `.PHONY`, whose recipe
  cleans `target/surefire-reports-java25` first, resolves the JDK via
  `spike/scripts/bootstrap-jdk25.sh` (with the `JDK25_BOOTSTRAP` recovery
  shape), exports that `JAVA_HOME`, passes `-Djava25.skip=false` and
  `-Dtest=Java25EndToEndTest`, and runs `check_surefire_lane.py` with
  `--expected-tests` equal to the number of `@Test` methods in
  `Java25EndToEndTest.java` (encoding the sync rule as a test, not a comment);
- `pom.xml` excludes group `java25` from `default-test`, defines the
  `java25-test` execution with `groups` `java25`, skip bound to the
  `java25.skip` property, and the property defaults `true`;
- `bootstrap-jdk25.sh` pins `25.0.5.1`/`+2` and `bootstrap-jdk17.sh` still
  pins `17.0.21.1` (the 17 pin is untouched — hard constraint #1);
- `.github/workflows/ci.yml` has a `java25-e2e` job running
  `make java25-e2e` with `persist-credentials: false`, an `if: always()`
  artifact upload of `target/surefire-reports-java25`, and — pinned
  concretely (review R5-F2), the way `SupplyChainWiringTest` pins forbidden
  strings — NO step in the job whose `run` or `uses` value matches `/pmd/i`
  or contains `java-lint` (the job carries no comment text mentioning either,
  so the assertion needs no comment-exclusion machinery; the 25 lane is never
  a measurement lane).

### 5. CI job `.github/workflows/ci.yml` (pattern: adapter-coverage)

```yaml
  java25-e2e:
    name: java25-e2e
    runs-on: ubuntu-latest
    timeout-minutes: 30
    steps:
      - checkout (persist-credentials: false)
      - setup-java temurin 17, cache maven   # maven ~/.m2 cache integration
                                              # only — no Java runs in this job
                                              # before JAVA_HOME becomes 25
      - run: make java25-e2e
      - upload-artifact (if: always(), name java25-e2e-reports,
        path target/surefire-reports-java25, if-no-files-found: warn,
        retention 7d)   # reviews R1-F3/R2-F5
```

The lane bootstraps and digest-verifies its own JDK 25 on Linux x64. Marking
the check required is a repo-settings action for the owner (noted in the PR).

## TDD / commit sequence

- **RED_01**: `spike/scripts/bootstrap-jdk25.sh` (verified draft, +x —
  committed here, review R2-F6, so the RED commit is reproducible from its
  own tree) + test class + fixtures + pom wiring + the zero-test validator
  script (`tools/gates/check_surefire_lane.py` + its boundary-matrix cases)
  + the `Java25LaneWiringTest` wiring-regression module (review R4-F3).
  Honest framing (review R1-F4): a true assertion-level red is IMPOSSIBLE
  here — the asserted behavior already exists on main (hard constraint: no
  emission changes), so the tests are behavior-neutral additions. The red
  observation is the missing lane (`make java25-e2e` → no rule), which is
  wiring-red only. RED_01 therefore ALSO proves the assertions themselves by
  running the class once via a direct invocation under the bootstrapped JDK 25
  (`JAVA_HOME=<bootstrap25> mvn test -Djava25.skip=false
  -Dtest=Java25EndToEndTest` — no `failIfNoSpecifiedTests` flag, the probe-
  verified e2e-test shape), before the Makefile target exists; and
  `make adapter-test` still reports 1135 (no execution-count change).
- **GREEN_01**: Makefile target (+ `.PHONY`). `make java25-e2e` green
  end-to-end — this run verifies the derived 4g pin (bracket-probed at
  1g OOM / 2g single-trial pass; reviews R1-F1/R2-F2) through surefire.
- **EVIDENCE_01**: CI job + gates run (`make adapter-test` 1135,
  `make java-lint` zero findings, `make java25-e2e` green, `make validator-test`
  green) + this plan's evidence receipts updated; RESOLUTION-164.md.

Gates after every item: `make adapter-test` (1135, no reduction) and
`make java-lint` (zero findings).

## Risks / open cells

- CI Linux x64 digest is API-verified but the download itself is only proven
  on Darwin arm64 locally; CI run is the proof (same shape as the jdk17 lane).
- `Runtime.version().feature() == 25` guard makes local runs under other JDKs
  fail loudly by design (the lane is only meaningful under the pinned JDK).
- CodeRabbit/ reviewer may ask for a JavacResolverAccuracyTest-under-25
  baseline: answer is constraint #2 — this lane asserts no resolver behavior.

## Confidence

0.84 — every load-bearing claim (digests, launchability, CHA emission under 25,
surefire interaction) is probe- or artifact-verified; residual risk is CI-only
(Linux download path) and review-scope drift.

## CodeRabbit round 1 (run 81e53d05, commit c648b73; 2 actionable findings)

Both triaged against code (Engram + direct read) and accepted. Reviewed
adversarially (subagent round); its four findings are folded in below.

- **CR-1 (minor, `Java25EndToEndTest.instanceMainCompilesAndRuns`)**: the
  instance-main fixture never enters `analyze()`, so the lane's "javac CHA
  over the same sources" claim does not hold for it. Fix: after the
  launchability assertions, run the full `analyze()` path over the
  instance-main fixture's own sources under 25, asserting NOTHING about the
  resulting facts — not even that none exist. The call's value is proving the
  CHA pipeline accepts JEP 512 instance-main sources under 25 without
  throwing; every emission question stays with #165. The new context uses a
  DISTINCT id `java25-e2e-instance-main` (subagent F4) so RunMetadata stays
  unambiguous; every other builder field mirrors the run-and-analyze context.
- **CR-2 (minor, PLAN-164 goal)**: the goal's "over the same sources" read as
  CHA coverage for the compact fixtures, which are launch-only (the scanner
  throws on them today — the #165 gap). Fix: the goal now names which fixtures
  reach `analyze()` (classic-main with assertions, instance-main
  assertion-free) and states explicitly that compact source files are
  launch-only, referencing the gap record.

Subagent round dispositions (all accepted):

- **SA-F1 (major, heap pin)**: CR-1 adds a SECOND full SootUp scene
  materialization in the same surefire fork, invalidating the one-scene probe
  bracket behind `-Xmx4g`. Re-probed (2026-12-06, pinned Temurin 25.0.5.1+2)
  with the exact post-CR-1 workload — BOTH analyze() calls in ONE JVM
  (classic fixture, then the isolated instance-main fixture): PASSES under a
  genuinely bounded `-Xmx2g` (and 4g); single-trial, so the pin follows the
  sootup convention on the ACTUAL workload: 4 GB = 2x the smallest
  known-passing heap (the re-probed 2g, single trial — no two-scene OOM
  point was measured). The pom comment is updated in the same change to
  describe the two-scene workload (it currently says "the first test builds
  a SootUp scene").
- **SA-F2 (minor, evidence chain)**: the old probe ran `analyze()` over a
  root containing `InstanceMain.java` ALONGSIDE other classes — not the
  isolated single-class, zero-facts case; "proven by the lane run itself" was
  circular. Closed empirically: the re-probe above runs the ISOLATED
  instance-main fixture (`SCENE java25-e2e-instance-main frameworkFacts=0
  providerFacts=0`, crash-free, both heaps). A throw at GREEN time would
  still be a loud, correct failure — but it is no longer the only evidence.
- **SA-F3 (minor, javadoc)**: the class javadoc's "over the same sources"
  repeats CR-2's overstatement and contradicts its own scope note. The fix
  sanctions editing the `Java25EndToEndTest` javadoc in the same change
  (AGENTS zero-edits rule: explicitly sanctioned here).
- **SA-F4 (nit, context id)**: folded into CR-1 above.

No emission changes: CR-1 adds an assertion-free execution path only; CR-2
and SA-F3 are documentation; SA-F1 updates a comment. The
`--expected-tests` count stays 3 (no new `@Test`).
