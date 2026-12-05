# PLAN-163 — order-independent resolver-flag leak guard

Issue: project-lightpath/java-analysis-adapter#163.
Branch: `issue-163-resolver-flag-guard` (rebased on `origin/main` f8d3e7d).
Scope: one test file — `JavacResolverAccuracyTest.java`. Zero edits to any
other existing test. No production change.

## 1. Verified facts (preflight)

- F1. The only in-JVM writer of `flpath.java.resolver` in the suite is
  `JavacServiceLoaderSiteResolverTest.textualRollbackFlagNoLongerDisablesJavac`
  (src/test/java/com/projectlightpath/analysis/java/JavacServiceLoaderSiteResolverTest.java:32-46):
  it sets `textual`, runs a javac-backed scan, and restores the previous
  value (or clears) in `finally`. Code-verified by exact-pattern search over
  `src/` and `src/test` (Engram pattern search; the only other occurrences
  are the guard itself and documentation).
- F2. No production code reads or writes `flpath.java.resolver` (PLAN-153
  records the flag as production-dead; exact-pattern search over
  `src/main/java` returns zero hits). Therefore the guard's property
  assertion is purely "the harness code path must not call
  `System.setProperty`/`clearProperty` on this key", and the guard's canary
  half is insensitive to the flag's value.
- F3. JUnit runs classes and methods concurrently
  (src/test/resources/junit-platform.properties: fixed pool 4, both
  `mode.default` and `mode.classes.default` = `concurrent`). Cross-class
  interleaving with F1's writer is possible by construction.
- F4. The CI failure (RESOLUTION-158 §CI adapter-coverage failure
  diagnostic; commits a568ac2/6d7a1fd) is
  `harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged` failing
  `expected: <null> but was: <textual>` only in the coverage lane: F1's
  set→restore window straddled the guard's before/after reads under the
  jacoco agent's slower timing. This is a TEMPORAL race on a global mutable
  property, not a start-state ordering problem.
- F5. Corollary of F3+F4: NO in-process before/after comparison of a system
  property across a long window can be made race-free while F1's writer runs
  concurrently — including the issue's literal "snapshot and reset in
  setup/teardown" form (a cleared baseline reads `null`; the sibling holding
  `textual` at the after-read still fails it). Probe-verified below (P-B).
- F6. The test file already contains proven fork infrastructure
  (`runHarness`, lines 396-430: classpath via
  `surefire.test.class.path`/`java.class.path`, `-Xmx256m`, 5-minute
  deadline, log redirect) and the suite already exercises subprocess-based
  harness runs (`JavacResolverHarnessMain`) that PASS in the coverage lane,
  so forking under the jacoco agent is known-good. A forked child does not
  inherit the parent's system properties, so a child-side flag assertion is
  immune to parent-pool writers by construction.
- F7. `maven-pmd-plugin` runs with `includeTests=false` (pom.xml:126), so
  the test-file change is outside PMD scope; `make java-lint` gates
  production only.

## 2. Red-first probe (scratch, never committed — AGENTS document hygiene)

`ScratchFlagLeakProbeTest` (created in the working tree, run, then deleted
before the first commit) reproduces the CI interleaving deterministically
with a latched sibling-style writer (set `textual` → hold → restore):

- P-A (RED, distilled): the current guard's read pattern
  (`flagBefore` read, writer holds `textual`, after-read, assertEquals)
  fails with the CI's exact message shape. Receipt: executed 2026-12-05,
  `variantACurrentGuardReadPatternTrips` —
  `expected: <null> but was: <textual>`.
- P-B (RED, the literal fix): the same read pattern with the property
  CLEARED first (the "snapshot and reset in setup/teardown" baseline)
  still fails — the issue's literal prescription does not close the
  observed temporal window. Receipt: executed 2026-12-05,
  `variantBSnapshotResetShapeStillTrips` —
  `expected: <null> but was: <textual>`.
- P-C (RED, full fidelity): the entire current guard body (both canaries +
  in-process `JavacResolverAccuracyHarness.run` on the new-family cells)
  with the writer holding `textual` across the harness window — the exact
  CI shape. Receipt: executed 2026-12-05, run serially in isolation
  (`-Djunit.jupiter.execution.parallel.enabled=false`),
  `variantCRealGuardBodyWithHeldTextualTrips` —
  `expected: <null> but was: <textual>`. (Side observation: run in the
  default PARALLEL pool, the same variant PASSED spuriously — its
  `flagBefore` read caught another probe variant's writer mid-hold, so
  before==after=="textual" — a live demonstration that the guard's pass/fail
  is at the mercy of interleaving, in both directions. The new-family
  harness run itself completed in ~1.7 s, so the fork adds trivial cost.)
- P-D (GREEN, design validation): after implementation, the rewritten
  guard passes with the writer holding `textual` in the parent JVM across
  the whole fork window. Receipt: probe re-run against the GREEN form.

## 3. Design (GREEN)

Rewrite `harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged` so both
halves of the guard execute inside a forked child JVM, seeded with a
sentinel property value, and are asserted from the parent on the child's
report:

1. Add a static nested `FlagGuardMain` to `JavacResolverAccuracyTest`
   (same file — the one-file scope) with a `main(String[] args)`:
   - args: `<workRoot> <reportFile>`; the sentinel arrives as
     `-Dflpath.java.resolver=<sentinel>` on the command line.
   - Body: canary-before (`flagGuardScanner(root, "before")` +
     `JavacServiceLoaderSiteResolver.sites`), `JavacResolverAccuracyHarness.run`
     on the SAME new-family cell subset the guard uses today, read
     `System.getProperty("flpath.java.resolver")`, canary-after, then write
     a small report file: line 1 the post-run flag value (literal `null`
     when absent), then the sorted `serviceType|explicitClassLoader`
     canary lines for before and after (the existing position-independent
     `canarySites` view).
   - `flagGuardScanner` and `canarySites` become static helpers taking the
     root path (behavior identical; `@TempDir` no longer feeds them).
2. The rewritten test method:
   - forks the child via the `runHarness` ProcessBuilder shape
     (`-Xmx256m`, classpath property fallback, 5-minute deadline, log
     redirect, exit-0 assertion with the log as the message), passing
     `-Dflpath.java.resolver=flag-guard-sentinel`;
   - asserts the child's post-run flag equals `flag-guard-sentinel`
     (the harness did not touch the flag — in the child, the only possible
     writer is the harness; sibling writers in the parent JVM cannot reach
     the child's `Properties`);
   - asserts the child's canary view is non-empty (the flag-off default
     scan keeps answering — the fail-closed check) and identical
     before/after (the default-selection half, now also race-free);
   - touches NO system property in the parent JVM at all — the test is
     hermetic and order-independent by isolation, which strictly subsumes
     the issue's snapshot/reset prescription (P-B shows why the literal
     form alone is insufficient).
3. No other @Test method, no other file, no production code changes.
   Execution count unchanged (floor 1276 stays).

Semantics preserved: the guard still proves (a) a harness run leaves the
resolver flag untouched and (b) the production default selection answers
identically before/after a harness run — both now measured inside a JVM
whose flag state is controlled entirely by the test (sentinel seed), which
is the same-test-baseline idea made race-free by process isolation.

Coverage-lane impact (F6 + suite shape): six other tests in the same class
run `JavacResolverAccuracyHarness.run` in-process over the full catalog, so
the production lines the guard's in-process harness run used to cover
remain covered by siblings in the same lane; the child runs uninstrumented
(no jacoco agent on its command line), same as the existing
`JavacResolverHarnessMain` forks. No floor movement expected.

## 4. Residuals

- The guard no longer runs the harness in the SAME JVM as the canaries'
  cache (`ServiceLoaderSourceCache`, the resolver `WeakHashMap`): the
  canary comparison now detects in-process poisoning inside the child
  (where the harness also runs), which is the same containment, not a
  weakening — parent-JVM global state (system properties) was never a
  sound channel for this guard under parallelism (F5).
- A sibling that permanently leaks `flpath.java.resolver=textual` still
  cannot affect this test (parent never reads the flag; production never
  reads it — F2).

## 5. Gates

- `make adapter-test` — 1276/1276, count must not decrease.
- `make java-lint` — zero findings (test sources outside PMD scope, F7).
- Probe receipts P-A..P-D recorded in the resolution doc.
- Optional (evidence, not gate): one `make adapter-coverage` run to show
  the lane green at the new shape.

## 6. Commit plan

1. `PLAN_163` — this plan.
2. `REVIEW_163_plan_n` — adversarial review-session findings + plan
   amendments (loop to zero addressable findings).
3. `GREEN_163` — the rewritten guard (probe file deleted from the tree
   before any commit; red-first is the executed probe, per the work item's
   "scratch probe or targeted test arrangement" definition — there is no
   committable failing test for a temporal race without adding a rogue
   property writer to the parallel pool, which would be the very defect
   class under fix).
4. `EVIDENCE_163` — gates + probe receipts; `docs/resolutions/RESOLUTION-163.md`.

Confidence: 0.86 (facts F1-F7 code/artifact-verified; the design deviation
from the issue's literal prescription is probe-justified (P-B) and subsumed
by isolation; main uncertainty is reviewer/owner appetite for the fork,
which the plan-review loop adjudicates before implementation).
