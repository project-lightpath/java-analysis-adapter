# PLAN-230 — Include the java25 surefire execution in the coverage denominator

Issue: #230. Branch: `issue-230-coverage-java25` (worktree off `origin/main`
@ `ef49c44a`).

## Problem

The `java25-test` surefire execution runs `Java25EndToEndTest` /
`Java25ResolverAccuracyTest` under the digest-pinned Temurin 25
(`make java25-e2e`) but is deliberately uninstrumented: its argLine omits
`${jacoco.agent}`, and `make adapter-coverage` never arms it. The coverage
denominator therefore misses the cells only this lane exercises. No dark
denominator today (the 17-pinned lanes measure the same production code
elsewhere) — a completeness/policy item, not a correctness bug.

## Constraints and facts (probed, not inspected)

- **C1 — the lanes live on different JVMs.** The default/sootup executions
  run under the digest-pinned Temurin 17.0.21.1 (`#64`: tool measurements
  diverge across JVM majors; the coverage lane pins JDK 17); the java25
  fixtures need a 25 `javac` and cannot run under 17. One `mvn test`
  invocation cannot host both. The java25 data must come from a **second
  maven invocation under JDK 25**.
- **C2 — the floor is JaCoCo-native now** (`check@coverage-floor`, BUNDLE
  LINE COVEREDRATIO minimum 0.85, in pom.xml). There is no
  `config/coverage-floor.json` and no Python gate on `origin/main`; the
  issue text predates #190-native-gates/#224.
- **C3 — JaCoCo 0.8.13 runs correctly as a javaagent on Temurin
  25.0.5.1+2.** Probed 2026-12-10 (spike): `mvn test -Djava25.skip=false
  -Dtest=Java25EndToEndTest,Java25ResolverAccuracyTest -Djacoco.agent=
  "-javaagent:...jacoco.agent-0.8.13-runtime.jar=destfile=target/spike-java25.exec"`
  under the pinned JDK 25 — 14 tests, 0 failures, exec written (231,815
  bytes). The agent instruments the release-17 production classes fine.
- **C4 — JaCoCo exec files are append-merged by default** (`append=true`):
  a second JVM writing `destfile=target/jacoco.exec` adds a session; the
  subsequent `jacoco:report` reads the merged file. To be probe-verified
  end-to-end in EVIDENCE (E1), not asserted from docs.
- **C5 — arming `java25.skip=false` with a `-Dtest=` filter under JDK 25
  runs only the java25-test execution** — this is exactly the existing
  `make java25-e2e` recipe, green in CI. Mirroring it avoids affecting the
  17-pinned executions (their groups exclude `java25`).

## Owner decisions (2026-12-10)

- **Bundle shape:** one mixed-JVM bundle ratio via the appended exec file.
  No separate java25 gate. Accepted coupling: the floor depends on both
  toolchains (both digest-pinned, so reproducible).
- **Floor number:** keep 0.85 as the gate; measure the armed ratio and, if
  it drops below the unarmed baseline, investigate before any floor change.
- **CI wall-time:** measure; raise the 30-minute adapter-coverage timeout
  only if the armed lane pushes it meaningfully.

## Design

`make adapter-coverage` gains one phase between the 17-pinned test run and
the report+check steps. The phase mirrors `make java25-e2e` (same bootstrap,
same invocation, same visibility guard) with two additions: it passes the
same `-Djacoco.agent=...destfile=target/jacoco.exec` (append) and it runs in
a subshell so the JDK 25 `JAVA_HOME`/`PATH` exports cannot leak into the
report/check steps, which stay under the pinned JDK 17 (C1: measurement
toolchain pinned to one JVM major).

Sequence inside `adapter-coverage`:

1. bootstrap JDK 17 + agent copy + `clean` (unchanged)
2. JDK-17 `mvn test` (default + large-archive + sootup, agent on) — unchanged
3. **NEW:** subshell — bootstrap JDK 25 (from cache), `mvn test
   -Djava25.skip=false -Dtest=Java25EndToEndTest,Java25ResolverAccuracyTest
   -DskipTests=false -Dmaven.test.skip=false -Dmaven.main.skip=true
   -Djacoco.agent="-javaagent:...destfile=target/jacoco.exec"` (append, C4).
   The skip pins are load-bearing (RESOLUTION-190 probe E: surefire skips
   before `failIfNoTests` when `skipTests` is set — an unpinned environment
   could zero the java25 session while the exec-guard still passes).
   `-Dmaven.main.skip=true` keeps phase-2's JDK-17-compiled classes
   authoritative; a before/after checksum of `target/classes` makes any
   recompile under 25 fail the lane (class-id taint would silently orphan
   the 17-pinned sessions — fail-visible, not watch-the-log).
4. exec-file guard, `jacoco:report`, `check@coverage-floor` — unchanged,
   still under JDK 17

A failure in the new phase fails the lane (same pattern as the existing
test-status plumbing: capture the phase exit like `TEST_STATUS`, never
proceed silently — an incomplete scan must be visible).

### Changes

1. **`pom.xml`** — `java25-test` argLine gains `${jacoco.agent}` (pom
   property is empty in plain runs, so `make adapter-test` / `make
   java25-e2e` behavior is unchanged; the sootup-test precedent). The
   execution comment and the jacoco-plugin comment (which currently record
   "the java25 execution stays deliberately uninstrumented") are rewritten
   in the same change: AGENTS-adjacent comments must never be left false.
2. **`Makefile`** — new phase 3 as above; the java25 invocation's reports
   directory (`target/surefire-reports-java25`) is cleaned first, matching
   `java25-e2e`, so no stale run can influence the visibility guard.
3. **`AGENTS.md`** — the `adapter-coverage` paragraph: the lane now arms the
   java25 execution in a second JDK-25 invocation appending to the same
   exec; the denominator is a mixed-JVM bundle (both JDKs digest-pinned);
   floor 0.85 re-derived per measurement receipt; the java25-e2e lane keeps
   its own VISIBILITY guard unchanged.
4. **`.github/workflows/ci.yml`** — no change required: the recipe
   bootstraps both JDKs itself. Timeout addressed only if the measured CI
   wall-time demands it (E3).

### What this plan deliberately does NOT do

- No separate java25 coverage rule/exec (rejected: second gate to maintain,
   invasive exec-split wiring).
- No re-derivation of the 85.0 number unless the measured armed ratio drops
   below the unarmed measurement (owner decision).
- No change to `make java25-e2e`, the java25 tests, or the JDK 17
   measurement pin for report/check.
- No edits to existing tests (none are touched by a build-lane change).

## TDD / evidence framing

Build-lane work has no JUnit red/green unit (precedent: #164, #75, #206 —
probe-first, evidence receipts). The plan's red/green analogue:

- **RED (probe):** C3/C4 — agent-on-25 spike (done, receipt below) and
  end-to-end append merge (E1) must show the java25 session contributing
  lines to the merged report; if the merged ratio is identical to the
  unarmed run, the phase is silently inert — a fail-visible defect.
- **GREEN:** the three file changes above, minimal.
- **EVIDENCE:** receipts committed under `docs/resolutions/` or as the
  resolution record; gates green (`make adapter-test`, `make java-lint`,
  `make adapter-coverage` armed).

### Evidence gates

- **E1 — armed run:** `make adapter-coverage` (new recipe) green; merged
  bundle ratio recorded; proof the java25 session contributed (ratio or
  covered-line delta vs. baseline, plus exec size delta after the append
  phase).
- **E2 — unarmed baseline:** `make adapter-coverage` (pre-change recipe, on
  the same HEAD) green; ratio recorded. Running now.
- **E3 — wall-time:** local phase-3 duration measured; CI wall-time
  monitored on the PR; timeout bumped only if needed (owner decision).
- **E4 — no-regression:** `make adapter-test` and `make java-lint` green on
  the changed HEAD (the pom argLine change is inert in plain runs —
  verified by E4 passing under JDK 17).

## Confidence score

**0.82.** High confidence in the mechanism (C3 empirically probed, C5 is a
mirrored green CI recipe, append-merge is JaCoCo's designed multi-JVM
mechanism and will be probe-verified in E1). Residual risks, ranked:

1. Append-merge produces a report identical to unarmed (agent filter or
   classloader mismatch silent-fail) — E1's contribution proof closes this.
2. The `clean` at phase 1 vs. the second invocation: the java25 invocation
   re-runs `mvn test`, which re-resolves and could recompile main classes
   under JDK 25 if staleness triggers — tainting `target/classes` for the
   report step. Mitigation: E1 runs after `clean`; watch the java25 phase
   log for a `compiler:compile` (re)execution. (The spike showed no
   recompile after a `clean`+17-build sequence, but the spike ran only the
   java25 lane standalone; E1 is the authoritative probe.)
3. Wall-time or disk pressure on the CI runner from a second full maven
   session — measured in E3; timeout is a one-line owner decision.
4. JaCoCo exec session collision semantics across JVM majors (class-ids
   differ if classes recompiled under 25) — same mitigation as risk 2.

## Commit plan

1. `GREEN_1` — pom argLine + comment rewrites.
2. `GREEN_2` — Makefile phase 3.
3. `AGENTS/docs` — AGENTS.md paragraph + this plan's resolution notes.
4. `EVIDENCE_1` — receipts: E1 armed log + ratios, E2 baseline, spike
   receipt, wall-time; floor disposition.
