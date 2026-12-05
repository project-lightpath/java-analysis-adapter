# RESOLUTION-163 — Order-independent resolver-flag leak guard

Issue: project-lightpath/java-analysis-adapter#163.
Branch: `issue-163-resolver-flag-guard`. Plan:
`docs/plans/PLAN-163.md` (four adversarial review rounds: 7 + 3 + 3
findings dispositioned, round 4 clean APPROVE; confidence 0.88).

## What landed

`JavacResolverAccuracyTest.harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`
(the #56-era leak guard that failed only in the adapter-coverage CI lane,
`expected: <null> but was: <textual>`, RESOLUTION-158 §"CI adapter-coverage
failure diagnostic") now runs BOTH of its halves in a forked child JVM:

- A static nested `FlagGuardMain` (not JUnit-discovered; the suite count is
  unchanged) runs the new-family harness cells and both canary scans inside
  a child launched as `java -Xmx256m
  -Dflpath.java.resolver=flag-guard-sentinel -cp <surefire.test.class.path>
  ...JavacResolverAccuracyTest$FlagGuardMain <workRoot> <reportFile>`, then
  writes an exact-key report (`flag`/`answered`/`before-site`/`after-site`
  lines; split on first `=`, no prefix arithmetic).
- The parent asserts the sentinel survived (the harness did not touch the
  flag — a child-JVM write by the harness is the only possible writer
  there), that both scans answered, that the canary view is non-empty, and
  that the before/after views are identical.
- The parent JVM reads and writes no system property: a sibling test
  transiently holding `textual`
  (`JavacServiceLoaderSiteResolverTest.textualRollbackFlagNoLongerDisablesJavac`,
  the sole in-JVM writer) cannot fail the guard, and the guard cannot
  pollute the pool. The sentinel also overrides env-inherited
  `JAVA_TOOL_OPTIONS`/`JDK_JAVA_OPTIONS` for the key and detects a
  harness-side clear.
- Helper changes in the same file: `flagGuardScanner` is static and
  path-parameterized; `canarySites` takes the site map directly (its only
  caller is the child's `addSites`); behavior identical.

Why not the issue's literal "snapshot and reset in setup/teardown": the sole
writer restores in a `finally` (verified byte-identical at the failing PR
#161 commit `a568ac2`), so the CI failure is the TRANSIENT interleave — the
sibling's set→restore window straddling the guard's before/after reads under
the jacoco agent's timing. No in-process before/after property comparison
across a long window is race-free under that writer; probe receipt P-B
(a047a37/095c5a0) shows the literal snapshot/reset shape still failing with
the CI's exact message. Isolation in a child JVM is the only form that
closes the stated goal — "a leaking sibling test in the parallel pool
cannot fail it" — without editing any other test.

## Red/green receipts (scratch arrangement per the issue's own red-first
definition; the arrangement is not committable without shipping a racy test
or editing the sibling test)

- P-A (RED): the current guard's read pattern under a latched sibling-style
  writer fails: `expected: <null> but was: <textual>`
  (`variantACurrentGuardReadPatternTrips`, a047a37).
- P-B (RED): the same with the property cleared first (the issue's literal
  fix shape) still fails (`variantBSnapshotResetShapeStillTrips`, 095c5a0).
- P-C (RED, full fidelity): the entire old guard body (canaries + in-JVM
  new-family harness run) with the writer holding `textual` across the
  harness window fails with the CI's exact message; in the parallel pool the
  same body also PASSED spuriously (before-read caught the writer mid-hold)
  — the guard's verdict was at the mercy of interleaving in both directions
  (095c5a0).
- P-D (GREEN, executed 2026-12-05 before commit, scratch injection since
  removed): the rewritten guard passes with the writer holding `textual`
  across the whole fork window — `JavacResolverAccuracyTest` 11/11 under
  `-Dtest` class filter, and again 11/11 clean after the injection was
  removed.

## Gates (executed 2026-12-05, this branch, sequential)

- `make adapter-test`: PASS — `surefire tests: default=1125 large=1
  sootup=150 total=1276 (recorded baseline 1276)`; count unchanged (the
  guard is still one `@Test`; `FlagGuardMain` is not JUnit-discovered).
- `make java-lint`: PASS — `java lint gate: PASS (no findings outside the
  reviewed baseline)` under the pinned Temurin 17.0.21.1 (test sources are
  outside PMD scope: `includeTests=false`, pom.xml:126).
- `make adapter-coverage`: PASS — business-logic line coverage
  13160/15171 (86.7444%) against floor 85.0, suite green in the lane
  (the lane whose timing produced the original flake; the guard now forks
  exactly like the pre-existing `runHarness` children, which were already
  green in this lane).

## Residuals (documented declines — safe direction)

- No permanent sibling-simulator interference pin: a committed writer
  holding the parent property for the fork window could interact with the
  real sibling's snapshot/restore and manufacture a persistent leftover.
  The invariant is structural (child JVM + sentinel) and pinned in the
  test's javadoc: the flag assertion and canaries must stay in a child JVM.
- The canaries run under the sentinel value; equivalence to the flag-off
  scan rests on `flpath.java.resolver` having no production reader
  (verified; only `flpath.java.symbolindex` is read, JavacSourceSymbolIndex
  :116). If a production reader of the key is ever introduced, re-home the
  canary into a second, unseeded fork.
- Write-and-restore of the flag within one harness run is undetectable —
  equivalent in the old and new designs.
- The child JVM is uninstrumented by jacoco, identical to the existing
  `runHarness` children; no covered src/main line depended on the guard's
  in-JVM exercise (PLAN-163 F8; proven by the 86.7444% coverage receipt).
