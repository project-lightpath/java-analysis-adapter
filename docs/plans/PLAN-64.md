# PLAN-64 — java-lint gate divergence: pin the lint JVM

Issue: project-lightpath/java-analysis-adapter#64
Base: origin/main @ 3d69434 (PR #122 merge; test floor in Makefile: **1132**, not 1130 as
the batch brief stated — the Makefile is authoritative and reads 1132 at HEAD).
Branch: `issue-64-lint-jdk-pin` (from this worktree's HEAD == origin/main).

## Problem

`make java-lint` on a local JDK 27 does not reproduce CI's JDK 17 PMD measurement
(GodClass WMC fired on `JvmBinaryNames` at 113ce7f under Temurin 17.0.21, not under
JDK 27; same PMD 7.17.0 / maven-pmd-plugin 3.28.0 / ruleset). A developer can push a
lint-clean commit that fails CI. Workaround to date: manual verification on helios08
with ~/jdk17 against a scratch checkout.

## Root-cause stance

PMD's `pmd:pmd`/`pmd:cpd` run **in the Maven JVM** (no fork), so the JVM that runs
Maven is the JVM that produces the measurement. The measured divergence is an
empirical fact (issue #64, reproduced on helios08); this plan does not depend on
explaining the PMD-internal cause — it removes the degree of freedom by pinning the
JVM, making the measurement byte-reproducible local vs CI regardless of cause.

## Mechanism decision

**Digest-pinned Temurin 17.0.21.1+2 bootstrap + Makefile JAVA_HOME pin + validator
enforcement.** Rejected alternatives:

- *Maven toolchains*: toolchains select the JDK for compilation, but maven-pmd-plugin
  runs PMD in-process in the Maven JVM; a toolchain would not change the analysis
  JVM. Rejected as ineffective for this bug.
- *Containerized lint run (Docker)*: reproduces CI, but adds a Docker dependency to
  every local gate run and a second toolchain surface to maintain; heavier than the
  problem. Rejected on maintenance cost.
- *CI-side only change (pin CI to a newer JDK to match local)*: local JDKs float per
  developer; CI can never chase them all. Determinism must come from a pinned
  artifact both sides share. Rejected.
- *PMD upgrade/config change hoping to stabilize across JVMs*: no known upstream fix;
  speculative. Rejected for this issue; may be revisited later.

The chosen mechanism mirrors the repo's existing, battle-tested supply-chain pattern
(`spike/scripts/bootstrap-maven.sh`): a version-pinned, SHA-256-verified, cached,
lock-protected download. CI runs `make java-lint` too, so CI inherits the pin with
**zero ci.yml changes** (avoids collision with the #75/#74 CI work later in this
batch, and with the #112 session's Makefile surface).

### Components

1. **`spike/scripts/bootstrap-jdk17.sh`** (new, modeled on bootstrap-maven.sh):
   - Pins Temurin `jdk-17.0.21.1+2` (the 17 line CI currently resolves to; latest
     GA). Per-platform (darwin-aarch64, darwin-x64, linux-x64, linux-aarch64)
     SHA-256 digests published by the adoptium17-binaries release, hard-coded.
   - Pinning is coordinated across three surfaces in one reviewed change: the
     script's version constants and per-platform digests, the validator's
     `ENFORCED_JAVA_VERSION`, and (if the build number moves) the
     `jdk-<version>+<build>` tag. The `Jdk17LintPinConsistencyTest` regression
     fails if the script and validator drift apart, and a stale digest fails
     closed at download time.
   - Cache under `SPIKE_CACHE_DIR` (same root as Maven), lock dir + signal-safe
     cleanup, layout validation (`bin/java` executable and reports the pinned
     `java.version`), https-only curl with retries, archive re-verification.
   - Prints the JDK **home** (not a binary) so callers can set `JAVA_HOME`.

2. **Makefile** — changes confined to the java-lint surface (per batch constraint;
   #112 session owns manual-analysis):
   - `java-lint` and `java-lint-report`: resolve `JDK_HOME="$(bash
     spike/scripts/bootstrap-jdk17.sh)"`, export `JAVA_HOME="$JDK_HOME"` and
     `PATH="$JDK_HOME/bin:$PATH"` for the Maven run. `java-lint-test` (plugin unit
     tests, no PMD measurement) stays unpinned.
   - `JDK_BOOTSTRAP` override variable so CI or devs can point at a pre-installed
     JDK 17 home; the recipe then verifies (not trusts) it reports the pinned
     version.

3. **Validator enforcement** (`tools/java-lint-maven-plugin`): the gate must fail
   when the analysis JVM is not the pinned version, even if someone invokes
   `mvn pmd:pmd ... validate` directly outside the Makefile:
   - `JavaLintValidator` gains an enforced analysis-JVM check:
     `ENFORCED_JAVA_VERSION = "17.0.21.1"` (exact `java.version` string — verified
     empirically against the downloaded JDK, per AGENTS boundary-conditions rule).
   - New overload `validate(boolean enforce, String analysisJavaVersion)`; the
     existing `validate(boolean)` keeps its contract (existing tests untouched) and
     only *records* the JVM in messages. The Mojo passes
     property-derived strings (the SHIPPED marker is the
     `${mojoExecution.goal}` object-graph expression with a
     `Runtime.version()`-derived comparison — see the round-2 disposition
     and RESOLUTION-64), so the enforcing path fails loudly on a
     wrong-JVM run with an actionable message ("run make java-lint").
   - Mismatch produces a metadata/configuration error (fails both enforce and
     report-only modes — a report from the wrong JVM is misleading by definition).

4. **Cross-component consistency regression** (`spike/scripts/test_validators.py`,
   validator-test lane): a test asserting the pinned JDK version string is identical
   in `bootstrap-jdk17.sh` (script variable) and `JavaLintValidator`
   (`ENFORCED_JAVA_VERSION`), and that the Makefile java-lint recipes reference the
   bootstrap script. Drift between the three surfaces fails the gate.

## TDD sequence

- **RED_64_1** (plugin tests): failing tests — (a) `validate(true, "17.0.21.1")`
  passes with a toolchain message; (b) `validate(true, "27.0.1")` fails with a
  configuration error naming the expected version; (c) report-only mode also
  records the mismatch as a configuration error; (d) `validate(boolean)` legacy
  overload emits the JVM message but never fails on it.
- **GREEN_64_1**: implement the validator overload + constant; wire the Mojo.
- **RED_64_2** (validator-test lane): failing test — consistency of pinned version
  across script/validator/Makefile (files parsed; any drift fails).
- **GREEN_64_2**: add `bootstrap-jdk17.sh`; modify `java-lint`/`java-lint-report`
  recipes; make the consistency test pass.
- **EVIDENCE_64**: gates on this JDK-27-only host — the strongest available proof:
  `make java-lint` must bootstrap JDK 17.0.21.1 and pass with zero findings (same
  measurement as CI); `make java-lint-test`; `make adapter-test` (floor 1132);
  `make evidence-validate`; mutation check: temporarily point JAVA_HOME at JDK 27 in
  a scratch run of the validator and confirm the gate fails (red-first proof of the
  enforcement). Commit plan + `docs/resolutions/RESOLUTION-64.md`.

## Verification of lint for THIS batch (explicit per methodology)

`make java-lint` after GREEN runs under the pinned Temurin 17.0.21.1 (bootstrapped);
that is the authoritative run. Pre-GREEN scratch runs, if any, are on JDK 27 and are
explicitly non-authoritative.

## Risks / open questions for adversarial review

- R1: Does running Maven itself under 17 change any other lint-step behavior
  (effective-pom, plugin install)? Expected no; verify in EVIDENCE.
- R2: CI java-lint job now downloads ~180 MB JDK per cold cache (setup-java's cache
  does not cover it). Adds ~30–60 s to a 10-min-budgeted job. Acceptable; note in
  resolution. `JDK_BOOTSTRAP` override exists if CI later wants setup-java pinning.
- R3: `java.version` string of jdk-17.0.21.1+2 — probe empirically before hard-coding
  ("17.0.21.1" expected; do not trust inspection).
- R4: helios08 ~/jdk17 is 17.0.21 (no .1); our pin 17.0.21.1 is the current GA of
  the same line — fine, since both sides (local+CI) now share ONE artifact.
- R5: Parallel-work collision: #112 session touches Makefile manual-analysis only;
  rebase if it lands mid-flight.

## Adversarial plan review round 1 — dispositions (all findings addressed;
round 2 SUPERSEDED the marker design in disposition 1 — see RESOLUTION-64)

1. **BLOCKER (Mojo wiring vs existing tests / CI java-lint-test):** adopted. The
   Mojo gains `@Parameter(property = "javaLint.analysisJavaVersion",
   defaultValue = "${java.version}")`; a `null` field (direct instantiation in
   existing reflection-based tests, no Maven container) means record-only, so
   existing tests pass unedited and `make java-lint-test` stays green on any host
   JVM. Real Maven runs always inject the value, so enforcement cannot be routed
   around in production. A NEW Mojo test sets the field to a wrong version and
   asserts the goal fails. The legacy `validate(boolean)` overload gets a
   "test-only" Javadoc comment and zero production callers.
2. **MAJOR (baseline captured under 17.0.21, pin is 17.0.21.1):** adopted as an
   explicit EVIDENCE contingency. If the pinned-JVM run reports findings outside
   the reviewed baseline, the baseline is reviewed and refreshed in the SAME change
   (documented in RESOLUTION-64.md with the JVM it was captured under). The
   divergence in #64 was major-version driven (17 vs 27); a 17.0.21→17.0.21.1
   drift is not expected but is no longer an unstated assumption.
3. **MAJOR (Makefile export scoping):** adopted. The java-lint/java-lint-report
   recipes are specified as ONE `&&`-continued logical line each (matching the
   existing Makefile:72-76 shape), so JAVA_HOME/PATH exports cannot be lost across
   per-line shells. EVIDENCE includes a positive proof: the enforcing run's output
   contains the validator's toolchain message showing java.version 17.0.21.1.
4. **MINOR (JDK_BOOTSTRAP override untested):** adopted. EVIDENCE mutations:
   `JDK_BOOTSTRAP=<host JDK 27 home> make java-lint` must FAIL with the toolchain
   diagnostic; `make java-lint` (bootstrap path) must PASS. Both exercise the real
   gate surface.
5. **MINOR (consistency-test string identity):** adopted. The script exports
   `JDK17_JAVA_VERSION="17.0.21.1"` alongside the artifact version; the consistency
   test compares THAT variable to `ENFORCED_JAVA_VERSION` and asserts BOTH
   `java-lint` and `java-lint-report` recipes reference the script. The
   `java.version` value of the downloaded JDK is probed empirically before the
   constant is trusted.
6. **MINOR (bootstrap platform matrix):** adopted. Unsupported platform/arch
   hard-fails with a diagnostic naming it; `+`-containing directory names are
   quoted everywhere; `java -version` (stderr) is redirected for layout
   validation; `uname -m` maps arm64→aarch64, x86_64→x64; digests verified
   against the adoptium release checksums.
7. **MINOR (CI cold-run cost):** accepted as-is. Every CI java-lint run downloads
   the ~180 MB JDK (setup-java's maven cache does not cover SPIKE_CACHE_DIR); the
   plan keeps ZERO ci.yml changes (avoids collisions with #75/#74 and the #112
   session) and documents the cost in RESOLUTION-64.md. `JDK_BOOTSTRAP` remains
   the future opt-out if this ever hurts.
8. **NIT (report-only failing on wrong JVM):** kept as designed — a wrong-JVM
   report could seed an unreproducible baseline refresh, which is worse than a
   hard stop.
9. **NIT (root cause / two-path):** confirmed; legacy overload marked test-only,
   Mojo has zero legacy-overload production callers after GREEN.
10. **NIT (TDD soundness):** confirmed; RED_64_1 tests are JVM-independent; floor
    1132 unaffected (plugin tests live in a separate pom).

## Confidence

**0.86** (was 0.82; +findings addressed). Determinism mechanism is proven (single
digest-pinned artifact, enforced in-validator via Maven-injected parameter,
consistency-tested). Deductions: PMD-divergence root cause not explained (pinning
is cause-agnostic); possible 17.0.21→17.0.21.1 baseline drift (explicit
contingency now in EVIDENCE); CI download cost accepted.
