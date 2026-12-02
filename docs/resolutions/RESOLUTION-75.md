# RESOLUTION-75 — Coverage gate: business-logic unit-test coverage (JaCoCo lane)

Issue: project-lightpath/java-analysis-adapter#75
Branch/PR: `issue-75-coverage-lane` (stacked on `issue-64-lint-jdk-pin` / PR #123
— sanctioned by the batch brief; rebase onto main if #123 merges first).
Plan: `docs/plans/PLAN-75.md` (adversarial plan review round 1: 9 findings, all
addressed — exclusion anti-gaming guards, JDK-pin wiring, required-check
commitment, metric receipt, floor-lowering guard, `if: always` upload, conflict
points, wording, timeout).

## What was delivered

1. **`spike/scripts/check_coverage_floor.py`** — parses the JaCoCo XML report,
   applies the business-logic scoping rule, computes scoped LINE coverage,
   enforces the floor, and writes an evidence JSON receipt. Fail-closed guards:
   missing/unparseable report; report sourcefile not mapping to a `src/main/java`
   repo path (scope drift); exclusion whose executable-line count grew beyond
   its reviewed baseline; exclusion path neither in the report nor a repo file;
   vacuous report (zero scoped executable lines — an unattached agent cannot
   pass); `floorPercent` below the recorded `minimumFloor` (lowering the floor
   requires editing the guard in the same reviewed diff).
2. **`config/coverage-floor.json`** — floor **85.0** derived from the measured
   baseline **85.94%** (13535/15750 scoped executable lines), plus INSTRUCTION
   (62793/73417) and BRANCH (6452/9597) receipts so a later metric switch needs
   no re-measurement. Exclusions with per-file executable-line caps and
   rationale: `ManualAnalysisMain` (CLI entry, 80 lines), `SurefireTestCounter`
   (build-gate utility, 57 lines). No generated sources exist; fixtures never
   enter the report (176 production sourcefiles verified).
3. **`make adapter-coverage`** — the lane: pinned Temurin 17.0.21.1 (same
   bootstrap and verification as java-lint — measurement determinism is the
   #64 lesson applied), agent `org.jacoco:org.jacoco.agent:0.8.13` fetched via
   `dependency:copy`, stale `jacoco.exec` removed, the same pool/heap sizing as
   `adapter-test`, the PLAN-5124 normative `-Djacoco.agent` CLI injection
   (reaches the default and `large-archive` executions; the `sootup` execution
   deliberately omits the agent — 6 GB scene lane stays untouched), pinned
   `jacoco:report`, then the floor check.
4. **CI job `adapter-coverage`** in `ci.yml` — runs the lane, uploads
   `jacoco.xml`, the HTML report, and the floor receipt with `if: always()`,
   30-minute timeout (expected CI wall ~10–12 min on a 4-core runner).
5. **`AGENTS.md`** gates note; wiring regressions in `test_validators.py`.

## Scope rule (documented decision)

Business logic = all production sources compiled from `src/main/java` minus the
reviewed exclusion list. The sootup-tagged scene execution is not instrumented
(by POM construction — its argLine omits `${jacoco.agent}`); the lane therefore
measures exactly what the issue names: business-logic unit-test coverage
(default + large-archive executions). The full suite ran green WITH the agent
attached (spike + two full lane runs) — instrumentation does not disturb the
analysis tests (JaCoCo instruments in memory at load time; `.class` bytes on
disk read by ASM/SootUp tests are untouched).

## Evidence

- **Measured baseline** (not aspirational): 13535/15750 = **85.94%** scoped
  LINE coverage under Temurin 17.0.21.1+2, JaCoCo 0.8.13, parallelism 8, suite
  green in 4:51. Floor set to 85.0 (0.94-point margin ≈ 148 lines; JaCoCo
  counters are additive exec-data unions, deterministic under the pinned JDK).
- RED_75_1: 9 failing floor-check tests (module absent; class-level red only,
  existing tests stayed green). GREEN_75_1: 15/15.
- RED_75_2: 4 failing wiring tests. GREEN_75_2: 19/19 lane total.
- `make adapter-coverage` end-to-end: PASS, reproducing 13535/15750 (85.94%),
  floor 85.0.
- **Red-first proofs (issue acceptance):**
  - scratch floor raised above measurement (99.0): gate FAILS (exit 1).
  - exclusion-growth mutation (recorded 10 < actual 80): gate FAILS with the
    re-derivation diagnostic (exit 1).
  - de-tested scratch change: in a scratch worktree, `AttestationManifestTest`
    `@Disabled` and the floor set to exactly the measured 85.94 — the gate
    FAILED: `business-logic line coverage: 12702/14814 (85.74%), floor 85.94`,
    `make: *** [adapter-coverage] Error 1`. (The drop also illustrates JaCoCo
    scope behavior: classes loaded only by the disabled test leave the report,
    shrinking the denominator 15750→14814 while the percentage still fell.)
- Gates: `make adapter-test` floor 1132 (default=1009 large=1 sootup=122,
      recorded baseline 1132 — unchanged), `make java-lint` PASS under the
      pinned JDK (`analysis JVM: 17.0.21.1 (pinned: 17.0.21.1)` — authoritative
      per #64), `make evidence-validate` green (10 acceptance criteria, 3
      candidates, 10 capability cases, 21 expected relationships, 10 observed
      results).

## Required-check note (for the maintainer)

The `adapter-coverage` CI job is designed as a merge-blocking required check.
Branch-protection settings are admin actions outside this repository's files:
**the maintainer must add `adapter-coverage` to the required status checks**
when merging this PR (flagged in the PR description; not silently assumed).

## Parallel-work conflicts

Textual conflict points with the concurrent #112 session (manual-analysis
surface): the shared `.PHONY` line and the AGENTS.md gates paragraph — both
rebase trivially. The ci.yml append point conflicts only with later
same-session work (#74), which is sequenced after this PR.
