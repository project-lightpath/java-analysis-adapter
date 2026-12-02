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
   pass); `floorPercent` below the recorded `minimumFloor` (a same-config comparison:
   lowering BOTH values in one reviewed change passes the checker, so the
   guard makes lowering diff-visible, not impossible — a reviewer must
   reject such a change).
2. **`config/coverage-floor.json`** — floor **85.0** derived from the measured
   baseline **86.07%** (12750/14814 scoped executable lines, clean compile), plus INSTRUCTION
   (62827 covered / 10667 missed) and BRANCH (6457 covered / 3162 missed) receipts so a later metric switch needs
   no re-measurement. Exclusions with per-file executable-line caps and
   rationale: `ManualAnalysisMain` (CLI entry, 72 lines), `SurefireTestCounter`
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

- **Measured baseline** (not aspirational): **12750/14814 = 86.07%** scoped
  LINE coverage under Temurin 17.0.21.1+2, JaCoCo 0.8.13, clean compile,
  parallelism 8. Floor set to 85.0 (1.07-point margin ≈ 158 lines; JaCoCo
  counters are additive exec-data unions, deterministic under the pinned JDK).
- RED_75_1: 9 failing floor-check tests (module absent; class-level red only,
  existing tests stayed green). GREEN_75_1: 15/15.
- RED_75_2: 4 failing wiring tests. GREEN_75_2: 19/19 lane total.
- RED_75_3 (review round 1): 6 new cells — repo→report completeness, default
  package, exclusion shrink, strictly-above floor, stale exclusion,
  clean numeric-parse failure. GREEN_75_3: 25/25 lane total.
- `make adapter-coverage` end-to-end: PASS, reproducing 12750/14814 (86.07%),
  floor 85.0 (receipt below).
- **Red-first proofs (issue acceptance):**
  - scratch floor raised above measurement (99.0): gate FAILS (exit 1).
  - exclusion-growth mutation (recorded 10 < actual 72): gate FAILS with the
    re-derivation diagnostic (exit 1).
  - de-tested scratch change: in a scratch worktree (clean compile), 
    `AttestationManifestTest` `@Disabled` and the floor set to exactly the 
    measured baseline (86.07) — the gate FAILED: `business-logic line 
    coverage: 12702/14814 (85.74%), floor 86.07`. The denominator is unchanged 
    from the full run (14814), confirming report membership is classfile-driven; 
    the disabled test removed 48 covered lines.
- Gates: `make adapter-test` floor 1132 (default=1009 large=1 sootup=122,
      recorded baseline 1132 — unchanged), `make java-lint` PASS under the
      pinned JDK (`analysis JVM: 17.0.21.1 (pinned: 17.0.21.1)` — authoritative
      per #64), `make evidence-validate` green (10 acceptance criteria, 3
      candidates, 10 capability cases, 21 expected relationships, 10 observed
      results).

## Implementation review round 1 — dispositions (including a corrected baseline)

The independent review flagged the missing repo→report completeness guard as a
BLOCKER. Verifying its premise empirically (a single-test instrumented run
still lists all 176 sourcefiles — report membership is classfile-driven)
exposed a worse, real defect in the FIRST baseline:

- The initial measurement (13535/15750 = 85.94%) was taken in a worktree whose
  `target/classes` mixed classfiles from earlier unpinned JDK 27 builds with
  pinned-JDK-17 incremental output (383 vs the clean compile's 390 classfiles;
  javac 17 did not recompile unchanged sources). The classfile-driven report
  carried 936 phantom executable lines. A clean compile under the pinned JDK
  measures **12750/14814 = 86.07%** — the number CI (fresh checkout, JDK 17)
  would produce. The committed baseline and receipts were corrected to the
  clean measurement; the de-test proof was re-run against it.
- **Recipe hardening:** the lane now runs `clean dependency:copy` (clean
  strictly BEFORE the agent copy — a `clean test` after the copy deletes the
  agent jar the `-javaagent` flag points at, which failed the first corrected
  run) so every coverage measurement is compiled under the pinned JDK with one
  provenance. The wiring test anchors the clean-before-copy order.

Dispositions: (1) BLOCKER completeness guard — added with a RED cell (every
`src/main/java` source must appear in the report; exclusions exempt);
(2) AGENTS.md required-check wording — "intended as; maintainer adds it to
branch protection"; (3) stale-exec and clean-order wiring anchors — added;
(4) open equivalence cells (default package, exclusion shrink, strictly-above
floor) — added; (5) numeric-parse failures now produce clean diagnostics;
(6) stale exclusion present in report but absent from repo — fails; (7) plan
timeout drift — noted here (ci.yml uses 30 min, per plan-review round 1
disposition 9).

## Required-check note (for the maintainer)

The `adapter-coverage` CI job is designed as a merge-blocking required check.
Branch-protection settings are admin actions outside this repository's files:
**the maintainer must add `adapter-coverage` to the required status checks**
when merging this PR (flagged in the PR description; not silently assumed).

## Coverage report on failed test runs (implemented behavior)

When an instrumented test run fails, the recipe captures the test exit status
(`TEST_STATUS`) instead of stopping the `&&` chain: the JaCoCo report and the
floor check still run, the artifact upload then carries `jacoco.xml` and the
floor receipt for diagnosis, and the gate FAILS regardless of the floor result
(`exit 1` when either `TEST_STATUS` or `GATE_STATUS` is non-zero; preparation
failures — bootstrap, agent copy, clean — exit 2 before any test runs). A
wiring regression (`CoverageReportOnFailureWiringTest`) pins the
capture → report → floor → fail-on-either structure. Mutation receipt (scratch worktree,
newly-added failing test, never committed): `adapter-coverage: test run
failed (exit 1); generating the coverage report anyway for diagnosis` →
`business-logic line coverage: 12728/14814 (85.92%), floor 85.0` →
`adapter-coverage: FAIL (test exit 1, report/floor exit 0)` — the report and
floor receipt exist on the failed run, and a passing floor does NOT rescue a
failed test run.

## Parallel-work conflicts

Textual conflict points with the concurrent #112 session (manual-analysis
surface): the shared `.PHONY` line and the AGENTS.md gates paragraph — both
rebase trivially. The ci.yml append point conflicts only with later
same-session work (#74), which is sequenced after this PR.
