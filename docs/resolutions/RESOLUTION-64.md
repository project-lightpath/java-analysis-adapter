# RESOLUTION-64 — java-lint gate divergence: pin the lint JVM

Issue: project-lightpath/java-analysis-adapter#64
Branch/PR: `issue-64-lint-jdk-pin`
Plan: `docs/plans/PLAN-64.md` (adversarial plan review round 1: 10 findings, all
addressed — see the dispositions section of the plan).

## What was wrong

`make java-lint` on a local JDK 27 did not reproduce CI's JDK 17 PMD measurement
(PRD GodClass WMC=47 fired on `JvmBinaryNames` at 113ce7f under Temurin 17, not
under JDK 27; identical PMD 7.17.0, maven-pmd-plugin 3.28.0, ruleset). Local
green therefore did not imply CI green, weakening "gates after every item".

## Mechanism

maven-pmd-plugin runs PMD **in the Maven JVM**, so pinning `JAVA_HOME` for the
Maven run pins the measurement. Both CI and developers run `make java-lint`, so
pinning at the Makefile level makes both sides share one toolchain with **zero
ci.yml changes**:

1. `spike/scripts/bootstrap-jdk17.sh` — digest-verified Temurin
   `jdk-17.0.21.1+2` (per-platform SHA-256 from the adoptium17-binaries release:
   darwin-aarch64/x64, linux-x64/aarch64), cached under `SPIKE_CACHE_DIR`,
   mkdir-lock with signal-safe cleanup, layout validation requiring the JDK to
   report the pinned `java.version` (stderr-redirected check), https-only curl
   with retries. `--verify-home <dir>` verifies a caller-supplied `JDK_BOOTSTRAP`
   home instead of downloading. Unsupported platforms fail loudly naming the
   platform.
2. `Makefile` — `java-lint` and `java-lint-report` resolve the pinned JDK home,
   verify it, and run the entire Maven pipeline under
   `JAVA_HOME=<pinned>`/`PATH`. Each recipe is one `&&`-continued logical line
   so the exports cannot be lost across per-line shells. Only the java-lint
   surface changed (the parallel #112 session owns manual-analysis).
3. `JavaLintValidator` — new `ENFORCED_JAVA_VERSION = "17.0.21.1"` (verified
   empirically: the JDK reports exactly this `java.version`); the Mojo's
   production marker is `@Parameter(defaultValue = "${mojoExecution.goal}")`
   — Maven injects the literal goal name `validate` from the object graph
   (no `-D` user property can supply, override, or blank it, closing the
   `-Djava.version='${unresolved}'` null-marker skip) — and when the marker
   equals `validate`, the compared value is a `Runtime.version()`-derived
   string (normalized to `java.version` form), so a mismatch is a
   configuration error in both enforced and report-only modes (a wrong-JVM
   report must never feed a baseline refresh). Any other marker value means
   direct test instantiation: record-only.
   No Maven property supplies the compared value: the marker parameter has no
   `property` attribute (not `-D`-settable), and `Runtime.version()` cannot be
   overridden from the command line, unlike `System.getProperty("java.version")`
   (Maven propagates CLI `-D` values into the Maven JVM's system properties).
   The legacy `validate(boolean)` overload is test-only (null version =
   record-only) and has zero production callers after this change.
4. `spike/scripts/test_validators.py` — `Jdk17LintPinConsistencyTest` fails if
   the pin drifts between `bootstrap-jdk17.sh` (`JDK17_JAVA_VERSION`),
   `JavaLintValidator` (`ENFORCED_JAVA_VERSION`), or the Makefile recipes.

## Why the alternatives were rejected

- **Maven toolchains**: select the compile JDK, not the JVM PMD runs in — no
  effect on the measurement.
- **Containerized lint**: Docker dependency on every local gate run; second
  toolchain surface.
- **CI-side JDK move**: local JDKs float per developer; determinism needs one
  shared pinned artifact.
- **PMD upgrade hoping for cross-JVM stability**: speculative, no known fix.

## Evidence (all on this JDK-27-only macOS host)

- RED_64_1: 4 failing tests (toolchain enforcement absent) — commit 64d059f,
  with documented behavior-neutral compile stubs.
- RED_64_2: 2 failing consistency tests — commit 4c83c2a.
- GREEN_64_1: plugin suite 23/23 (17 pre-existing unedited + 6 new).
- GREEN_64_2: validator-test lane 6/6.
- `make java-lint`: **PASS under the pinned JDK**, zero new findings, with the
  authoritative proof line `analysis JVM: 17.0.21.1 (pinned: 17.0.21.1)`. The
  run bootstrapped the JDK on a host with no local JDK 17 — the exact scenario
  that previously required the helios08 ritual.
- Mutation checks (red-first):
  - `JDK_BOOTSTRAP=<JDK 27 home> make java-lint` → FAIL with
    "does not report the pinned Temurin 17.0.21.1".
  - `JDK_BOOTSTRAP=<nonexistent> make java-lint` → FAIL (usage, exit 2).
- Bootstrap paths exercised: verified-cache hit, archive re-extraction, URL
  with literal `+` returns 200, `--verify-home` happy + negative.
- Gates: `make adapter-test` floor 1132 (see EVIDENCE_64 commit),
  `make evidence-validate` green, `make java-lint-test` green under host JDK 27
  (tests are JVM-independent by design).

## Baseline drift note (review finding 2, disposition)

The reviewed baseline was captured under Temurin 17.0.21 (helios08); the pin is
17.0.21.1+2 (current GA of the same line, what CI's floating `setup-java '17'`
resolves today). Under the pinned JDK the run reports **0 new findings and 1
resolved baseline finding** — the drift is in the benign direction and the gate
does not fail. The resolved entry is retained as historical record; a future
intentional baseline refresh under the pinned JVM may drop it.

## Cost note (review finding 7)

CI's java-lint job now downloads the ~180 MB JDK archive on every cold run
(`setup-java`'s maven cache does not cover `SPIKE_CACHE_DIR`); measured local
extraction ~2.4 s from a cached archive, download bounded at `--max-time 600`.
`JDK_BOOTSTRAP` remains the opt-out if CI later wants `setup-java` pinning.

## Independent implementation review round 1 — dispositions (the marker
   design in finding 1 was SUPERSEDED by round 2's `${mojoExecution.goal}` +
   `Runtime.version()` mechanism, documented in the round-2 section below)

1. **MAJOR (Maven-CLI bypass via `-DjavaLint.analysisJavaVersion`):** fixed.
   The `@Parameter` lost its `property =` attribute, so the value cannot be set
   or blanked from the command line; a blank non-null version is now a
   configuration error in the validator ("analysis JVM version is blank"),
   covered by a new regression test. Mutation receipt: running the validate
   goal under the host JDK 27 with `-DjavaLint.analysisJavaVersion=17.0.21.1`
   still reports `analysis JVM: 27.0.1.0.3` and FAILS.
2. **MINOR (`--verify-home`/cache fast-path check is version-string only):**
   tightened — the check now also requires the `Temurin-17.0.21.1` vendor line
   from `java -version`. A same-version foreign JVM no longer satisfies it.
   Residual (accepted): a deliberately crafted fake `java` binary could still
   spoof both strings; local-cache trust is the boundary, same as
   `bootstrap-maven.sh`.
3. **MINOR (stale lock after SIGKILL blocks for 120 s then fails safely):**
   accepted — identical behavior and message shape to `bootstrap-maven.sh`;
   changing lock semantics in only one of the two bootstrap scripts would
   diverge the patterns.
4. **NIT (dead placeholder `ARCHIVE` assignment):** removed.
5. **NIT (unreachable custom-version branch):** removed; repinning now means
   editing the digest case block in the same reviewed change, and a stale
   constant fails closed with an explicit diagnostic.
6. **NIT (Makefile pin test substring-weak):** strengthened — the test now
   asserts `bash spike/scripts/bootstrap-jdk17.sh`, `--verify-home`, and
   `export JAVA_HOME="` literally.

Post-fix gates: plugin suite 24/24, validator-test lane 6/6, `make java-lint`
PASS under the pinned JDK, spoof mutation fails as above.

## Independent implementation review round 2 + CodeRabbit — dispositions

Round 2 (fresh subagent) found the round-1 fix incomplete: Maven propagates CLI
`-D` values into the Maven JVM's system properties, so `-Djava.version=17.0.21.1`
spoofs both the `${java.version}` expression AND `System.getProperty` (verified
empirically with `mvn -Djava.version=… help:system` under JDK 27). CodeRabbit's
review independently flagged the same enforcement surface (its Major). Fixes:

1. **MAJOR (`-Djava.version` spoof / property-supplied comparison value):**
   fixed — INTERIM DESIGN, later SUPERSEDED by the `${mojoExecution.goal}`
   marker (see the mechanism section above). The Mojo's
   then-`@Parameter(defaultValue = "${java.version}")` marker is
   now used ONLY as a production-vs-test discriminator (Maven always injects it
   in real runs; it is `null` under direct test instantiation, preserving the
   record-only path the existing tests rely on). The compared value is
   `JavaLintValidator.runtimeJavaVersion()` — derived from
   `Runtime.version()` (feature.interim.update[.patch]), which no Maven
   property can override. The parameter keeps no `property` attribute, so
   `-DjavaLint.analysisJavaVersion=…` remains inert. New regression tests
   cover: injected-marker + non-pinned host fails; injected pinned STRING is
   ignored (running JVM decides); `runtimeJavaVersion()` equals the unspoofed
   `java.version` form. Mutation receipt: the validate goal under host JDK 27
   with `-Djava.version=17.0.21.1` fails with
   `analysis JVM: 27.0.1.0.3 (pinned: 17.0.21.1)`.
2. **MINOR (docs described the removed `property =` wiring):** fixed here —
   the mechanism section and plan now describe the shipped wiring.
3. **MINOR (Makefile discarded `--verify-home`'s canonicalized home; a macOS
   bundle-root `JDK_BOOTSTRAP` would pass verification then break Maven):**
   fixed — both recipes now capture `--verify-home`'s stdout (the canonical
   `Contents/Home` path) into `JDK_HOME` and export that.
4. **NIT (vendor-line grep lacked a terminator, matching `Temurin-17.0.21.12`):**
   fixed — the check now greps the full `Temurin-jdk-17.0.21.1+2` tag
   (`Temurin-$JDK17_TAG`).
5. **NIT (Makefile pin test order-blind):** accepted residual — the recipe is
   one `&&`-continued line and human-reviewed; the test asserts the three
   literal anchors (`bash spike/scripts/bootstrap-jdk17.sh`, `--verify-home`,
   `export JAVA_HOME="`).
6. **CodeRabbit (5 comments):** the Major is item 1 above; the unsupported-
   platform recovery instruction is now usable because `--verify-home` runs
   BEFORE platform selection; partial downloads are tracked
   (`PARTIAL_FILE`) and removed by the EXIT trap (signal-safe); the plan's
   unsupported custom-version override text (`JDK17_VERSION` /
   `JDK17_SHA256_<platform>`) was removed in favor of the coordinated-pin
   documentation; the Makefile canonical-home fix is item 3.
