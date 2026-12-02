# PLAN-75 — Coverage gate: measure and enforce business-logic unit-test coverage

Issue: project-lightpath/java-analysis-adapter#75
Base: `issue-64-lint-jdk-pin` @ d611474 (**stacked** on PR #123 — sanctioned by the
batch brief; zero file overlap with #64 except `test_validators.py` additions and
the AGENTS.md gates note. If #123 merges first, rebase onto main before pushing.)
Branch: `issue-75-coverage-lane`.

## Problem (from the issue)

The suite proves execution count (SurefireTestCounter floor, 1132) and scenario
breadth, but line coverage of production code has never been measured in any
gate. The audit refused to certify ">90% unit-test coverage of business logic"
without a measurement — correct per the repo's primary bug class (fabricated
certainty).

## Spike results (measured, not aspirational)

Full instrumented run under the pinned Temurin 17.0.21.1 (#64's bootstrap —
deterministic measurement, the #64 lesson applied):

- Agent: `org.jacoco:org.jacoco.agent:0.8.13` fetched via
  `dependency:copy` into `target/jacoco/`, injected through the existing
  `jacoco.agent` POM property using the PLAN-5124 normative CLI form
  (`-Djacoco.agent=-javaagent:…=destfile=target/jacoco.exec`) — reaches the
  default and `large-archive` surefire executions; the `sootup` execution's
  argLine deliberately omits `${jacoco.agent}` (6 GB scene lane stability —
  unchanged, per the issue's "must not destabilize" constraint).
- Suite green, 4:51 wall time, parallelism 8 (same sizing as adapter-test).
- Report: `target/site/jacoco/jacoco.xml` (176 production sourcefiles; test
  classes are not in the report).
- **Measured scoped business-logic LINE coverage: 13535/15750 = 85.94%**,
  excluding the two reviewed entry classes below. Overall (unscoped) 85.91%.
  **SUPERSEDED (review round 1):** this reading was taken on a JDK-27-polluted
  `target/`; the corrected clean pinned-JDK baseline is 12750/14814 = 86.07%
  (see RESOLUTION-75 "Implementation review round 1" and
  `config/coverage-floor.json`).

## Scoping rule (business logic)

All production sources compiled from `src/main/java` — in this single-module
build, every sourcefile in the JaCoCo report — MINUS an explicit, reviewed
exclusion list recorded in the floor config:

- `ManualAnalysisMain.java` — manual-analysis CLI entry point (thin arg
  parsing; exercised by the e2e lane, not unit tests).
- `SurefireTestCounter.java` — build-gate utility invoked by
  `make adapter-test`, not business logic.

No generated sources exist in `src/main/java` (verified: 176 files, one
package). Fixtures live in test trees and never enter the report. The script
fails closed if a report sourcefile does not map to a repo path under
`src/main/java` (scope-drift guard, e.g. if test classes ever appear in the
report).

## Mechanism

1. **`spike/scripts/check_coverage_floor.py`** (new): parses the JaCoCo XML
   (reusing the line-extraction approach proven in
   `validate_changed_coverage.py`), applies the scoping rule from a floor
   config, computes scoped LINE coverage percentage, compares against the
   floor, writes an evidence JSON receipt, and exits non-zero below the floor.
   Fails closed on: missing report, unparseable report, scoped executable
   denominator of zero (unattached agent / vacuous report), sourcefile not
   mapping to `src/main/java`, unknown exclusion path (typo guard).
2. **`config/coverage-floor.json`** (new, committed): schemaVersion, metric
   (`line`), scope description, `floorPercent: 85.0` (measured 86.07 on the
   clean build — floor set just under with a 1.07-point margin for
   measurement variance; ratchet
   by editing this file in a reviewed change), exclusion list with rationale,
   and the measured baseline receipt (counts, JaCoCo version, JDK).
3. **`Makefile`** — new `adapter-coverage` target (one `&&`-continued logical
   line, mirroring adapter-test's pool/heap sizing and java-lint's pinned-JDK
   pattern): resolve pinned JDK 17 → copy agent jar → rm stale
   `target/jacoco.exec` → instrumented `mvn test` (JAVA_TOOL_OPTIONS
   parallelism + `-Dtest.heap` exactly like adapter-test) → `jacoco:report`
   (pinned 0.8.13 CLI goal) → floor check. `JACOCO_VERSION ?= 0.8.13`
   variable. Does NOT touch the java-lint or manual-analysis surfaces
   (parallel-work constraint with the #112 session).
4. **`.github/workflows/ci.yml`** — new `adapter-coverage` job (ubuntu-latest,
   setup-java 17 with maven cache, timeout 20 min — suite is ~5 min + report),
   runs `make adapter-coverage`, uploads `jacoco.xml`, `coverage-floor.json`,
   and the HTML report as artifacts (retention 7 days).
5. **`AGENTS.md`** — one-line gates note: the coverage lane, its floor
   location, and the ratchet rule.

Floor is NOT added to the per-item mandatory gates (adapter-test / java-lint /
evidence-validate stay the item gates); coverage enforces in CI per PR. Rationale:
the floor protects CI; item work keeps the fast gate loop. (Adversarial review
should pressure-test this choice.)

## TDD sequence

- **RED_75_1** (`test_validators.py`, new additive TestCase): floor check —
  (a) at/above floor passes + writes evidence JSON; (b) below floor exits 1
  with the percentage in the message; (c) exclusions leave the denominator;
  (d) zero scoped executable lines fails (vacuous report); (e) missing report
  fails; (f) unknown exclusion path fails; (g) sourcefile not under
  src/main/java fails.
- **GREEN_75_1**: implement `check_coverage_floor.py`.
- **RED_75_2** (additive test): wiring — Makefile `adapter-coverage` recipe
  contains the agent copy, the instrumented test run, the report goal, and the
  floor-check invocation in order; `ci.yml` has an `adapter-coverage` job
  running `make adapter-coverage`; the floor config exists and parses.
- **GREEN_75_2**: Makefile target + CI job + floor config (floor 85.0 from the
  measured 85.94, the SUPERSEDED first reading — the corrected baseline is
  86.07, above) + AGENTS.md note.
- **EVIDENCE_75**: full `make adapter-coverage` receipt on this host (85.94%,
  the superseded first reading — the corrected clean-build receipt is in
  RESOLUTION-75)
  measured, floor 85.0 passes); red-first proof per the issue's acceptance —
  scratch floor raised above measured (`floorPercent: 99` copy) fails the gate,
  and a de-tested scratch change (comment out one @Test in a scratch checkout)
  measurably drops coverage and fails a scratch floor set just under the new
  measurement; `make adapter-test` floor 1132 unchanged; `make java-lint`
  under the pinned JDK (authoritative, per #64); `make evidence-validate`;
  `docs/resolutions/RESOLUTION-75.md`.

## Risks / open questions for adversarial review

- R1: JaCoCo 0.8.13 on the pinned JDK 17 — verified by the spike; agent runs
  inside test JVMs, classes are release-17.
- R2: Coverage variance across runs (test ordering) — JaCoCo line counters are
  additive exec-data unions; deterministic under the pinned JDK. Floor margin
  1.07 points (86.07 measured — 85.0 floor) absorbs residue.
- R3: CI wall time +~6 min in a separate job — acceptable; does not extend the
  existing lanes.
- R4: Stacking on #64 — rebase if #123 merges first; ci.yml conflict risk with
  #74 later in this batch (sequenced, will rebase).
- R5: sootup lane uninstrumented — documented as scope boundary (business-logic
  unit tests = default + large-archive executions), matching the issue's
  "business-logic unit-test coverage" wording.
- R6: `dependency:copy` trust — the agent jar comes from Maven Central via the
  SHA-1-verified repo metadata (same trust chain as every other dependency;
  #74's supply-chain lane will cover it).

## Adversarial plan review round 1 — dispositions (all findings addressed)

1. **MAJOR (exclusions gameable):** adopted. `config/coverage-floor.json`
   records, per exclusion, its baseline executable-line count. The script
   fails if an excluded file's current executable count EXCEEDS its recorded
   count (growing an exclusion shrinks the denominator silently — now a gate
   failure requiring re-derivation), and fails on an exclusion path that is
   neither in the report nor a repo file (typo guard). Baseline counts:
   ManualAnalysisMain 80, SurefireTestCounter 57 executable lines. New RED_75_1
   cell: "exclusion whose executable count grew beyond the recorded baseline
   fails."
2. **MAJOR (wiring test omitted the JDK pin):** adopted. RED_75_2 asserts the
   `bootstrap-jdk17.sh --verify-home` resolution and the
   `export JAVA_HOME="$$JDK_HOME"` pattern in the `adapter-coverage` recipe
   (the #64 lesson: measurement gates run on the pinned JVM). Cross-surface
   version consistency: the config records `jacocoVersion: 0.8.13` and the
   wiring test asserts it equals the Makefile's `JACOCO_VERSION`.
3. **MAJOR (CI-only enforcement needs a required check):** adopted. The
   `adapter-coverage` job is a merge-blocking required check, stated in the
   plan, the AGENTS.md note, and the PR description. The branch-protection
   toggle itself is an admin action outside this repo's files: EVIDENCE_75
   records the requirement and the PR asks the maintainer to add the job to
   the required checks (flagged to the user; not silently assumed).
4. **MINOR (LINE vs INSTRUCTION):** kept LINE (human diff-reviewability,
   consistency with `validate_changed_coverage.py`); the baseline receipt also
   records INSTRUCTION (62793/73417) and BRANCH (6452/9597) so a later metric
   switch needs no re-measurement run.
5. **MINOR (floor lowering):** adopted. The config records
   `minimumFloor: 85.0` (floor at introduction); the script fails if
   `floorPercent` drops below `minimumFloor`. Raising both together is
   diff-visible, not impossible — lowering BOTH values in one reviewed
   change passes the checker, so a reviewer must reject such a change
   (same wording as RESOLUTION-75).
6. **MINOR (artifact upload):** adopted — `if: always()` on the coverage
   artifact upload (matches the lint-report pattern), so a below-floor failure
   still uploads the report for diagnosis.
7. **MINOR (conflict surfaces understated):** adopted — the plan names the
   three textual conflict points with the parallel sessions (`.PHONY` line in
   the Makefile, the ci.yml job append point, the AGENTS.md gates paragraph)
   and states they rebase textually.
8. **NIT (test (c) phrasing):** reworded — "an excluded file contributes to
   neither numerator nor denominator, and the percentage changes accordingly."
9. **NIT (CI timeout):** adopted — job timeout 30 min; expected CI wall time
   ~10–12 min (4-core runner → parallelism 4, roughly double the 4:51
   parallelism-8 spike, plus pinned-JDK download and dependency fetch).

## Confidence

**0.88** (was 0.85; majors addressed). Mechanism spike-proven with recorded
baseline; exclusions and floor now structurally guarded against gaming and
lowering; the lane runs on the pinned JDK; enforcement is a required CI check
(admin toggle flagged, not assumed). Residual: branch-protection toggle is
outside the repo; de-tested red-first proof uses scratch-checkout mechanics.
