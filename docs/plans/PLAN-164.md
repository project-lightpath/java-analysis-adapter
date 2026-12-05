# PLAN-164 — JDK 25 behavior lane (bootstrap + java25-e2e + CI)

Issue: project-lightpath/java-analysis-adapter#164 (carved from #155, part 1 of 2).
Part 2 — JEP 512 recognition via the javac index — is #165 and consumes this lane.

## Goal

Land the JDK 25 toolchain as a **behavior lane only**: a digest-pinned Temurin 25
bootstrap, a `make java25-e2e` target that compiles AND RUNS real Java 25
fixtures (instance main, compact source files) and runs the adapter's full
analyze path (javac CHA) over the same sources under 25, plus an additive CI
job. **No emission changes** — recognition work is #165.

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
  deterministic. (The flag was present in the probe; whether the unarmed
  executions fail without it is re-probed at GREEN time — review F2.)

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

Fixtures in `src/test/resources/e2e/java25/<fixture>/` (mirrors the
`e2e/service-loader` extracted-directory pattern):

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
  `target/surefire-reports-java25`, `argLine -Xmx2g
  -Djunit.jupiter.execution.parallel.config.fixed.parallelism=1` — review F1:
  the lane's first test DOES build a SootUp scene (`analyze()` full path), and
  AGENTS records 1–3 GB heaps OOMing scene lanes; `junit-platform.properties`
  would otherwise run three tests concurrently inside one small heap. 2 GB +
  serial execution is verified empirically by the GREEN lane run (the plan's
  standalone probe used the JVM default heap, so 1 GB was never proven and is
  not claimed). `${jacoco.agent}` is deliberately omitted (review F5) — the
  execution is skipped in `adapter-coverage`; a comment in the pom states that
  including this lane in coverage later requires adding the agent.
- New pom property `<java25.skip>true</java25.skip>` — every plain `mvn test`
  (adapter-test, adapter-coverage, e2e-test, CI jobs) skips the execution;
  only the java25-e2e lane passes `-Djava25.skip=false`.

### 4. Makefile target

```make
java25-e2e:
	JDK_HOME="$$(bash spike/scripts/bootstrap-jdk25.sh --verify-home "$${JDK25_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk25.sh)}")" && \
	export JAVA_HOME="$$JDK_HOME" PATH="$$JDK_HOME/bin:$$PATH" && \
	MAVEN_BIN="$$(bash spike/scripts/bootstrap-maven.sh)" && \
	"$${MAVEN_BIN}" -B -ntp test -f pom.xml -Djava25.skip=false \
	  -Dtest=Java25EndToEndTest && \
	python3 tools/gates/check_surefire_lane.py \
	  --reports target/surefire-reports-java25 --expected-tests 3
```

Mirrors the `java-lint` bootstrap pattern (`JDK25_BOOTSTRAP` recovery path;
recipe shape identical to `java-lint`'s).
`-Dtest` narrows the other executions to zero (probe-proven intersection);
`-Djava25.skip=false` arms only the `java25-test` execution, so the 1135-test
default suite never runs under 25. Review F2: NO
`-Dsurefire.failIfNoSpecifiedTests=false` — an empty lane must fail, never
pass silently ("incomplete scans must be visible"). Because `-Dtest` matches
nothing in the three unarmed executions, the run relies on surefire's
default `failIfNoSpecifiedTests=true` per execution; if that makes the
unarmed executions fail (probe at GREEN time decides), the flag is NOT
reintroduced — instead the lane drops `-Dtest` and guards with the explicit
post-run check. The post-run check (`check_surefire_lane.py`, a new
validator-lane script tested by `make validator-test`, counting
`tests/failures/errors` across the lane's TEST-*.xml and requiring exactly 3
tests, 0 failures, 0 errors) is the zero-test guard either way: a renamed
class, a dropped tag, or a silently skipped execution fails the lane loudly.

### 5. CI job `.github/workflows/ci.yml` (pattern: adapter-coverage)

```yaml
  java25-e2e:
    name: java25-e2e
    runs-on: ubuntu-latest
    timeout-minutes: 30
    steps:
      - checkout (persist-credentials: false)
      - setup-java temurin 17, cache maven   # cache + maven bootstrap JVM only;
                                              # the recipe exports JAVA_HOME=25
      - run: make java25-e2e
      - upload-artifact (if: always(), name java25-e2e-reports,
        path target/surefire-reports-java25, retention 7d)   # review F3
```

The lane bootstraps and digest-verifies its own JDK 25 on Linux x64. Marking
the check required is a repo-settings action for the owner (noted in the PR).

## TDD / commit sequence

- **RED_01**: test class + fixtures + pom wiring + the zero-test validator
  script (`tools/gates/check_surefire_lane.py` + its `validator-test` cases).
  Honest framing (review F4): a true assertion-level red is IMPOSSIBLE here —
  the asserted behavior already exists on main (hard constraint: no emission
  changes), so the tests are behavior-neutral additions. The red observation is
  the missing lane (`make java25-e2e` → no rule), which is wiring-red only.
  RED_01 therefore ALSO proves the assertions themselves by running the class
  once via a direct invocation under the bootstrapped JDK 25
  (`JAVA_HOME=<bootstrap25> mvn test -Djava25.skip=false
  -Dtest=Java25EndToEndTest`), before the Makefile target exists; and
  `make adapter-test` still reports 1135 (no execution-count change).
- **GREEN_01**: `spike/scripts/bootstrap-jdk25.sh` (verified draft, +x) +
  Makefile target. `make java25-e2e` green end-to-end — this run is also the
  empirical proof of the 2 GB/serial execution sizing (review F1) and decides
  the `-Dtest`/`failIfNoSpecifiedTests` interaction (review F2: if the unarmed
  executions fail under surefire's default, `-Dtest` is dropped and the
  validator guard alone selects the lane).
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
