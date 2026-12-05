# PLAN-163 — Order-independent resolver-flag leak guard in JavacResolverAccuracyTest

Issue: project-lightpath/java-analysis-adapter#163.
Branch: `issue-163-resolver-flag-guard` (from `origin/main` @ `f8d3e7d`, the
PR #161 merge).
Scope: one test file,
`src/test/java/com/projectlightpath/analysis/java/JavacResolverAccuracyTest.java`.
Zero edits to any other existing test. No production change.

This plan supersedes the draft at `0e90548` and merges the preflight facts,
probe receipts, and fork-isolated design recorded at `a047a37`/`095c5a0`
with the round-1 adversarial review dispositions (findings 1-7, all
addressed in §6).

## 1. Verified facts (preflight)

- **F1.** The only in-JVM writer of `flpath.java.resolver` in the suite is
  `JavacServiceLoaderSiteResolverTest.textualRollbackFlagNoLongerDisablesJavac`
  (JavacServiceLoaderSiteResolverTest.java:33 sets `textual`, restore in
  `finally` at 41-47). Code-verified by exact-pattern search over the whole
  tree, and byte-identical at `a568ac2` (the PR #161 commit where the
  coverage lane failed) — the finally-restore is not new, so there is **no
  persistent leak in code**.
- **F2.** No production code reads or writes `flpath.java.resolver`
  (exact-pattern search over `src/main/java`: zero hits; the only `flpath.*`
  property read in production is `flpath.java.symbolindex`,
  JavacSourceSymbolIndex.java:116). The guard's property assertion is purely
  "the harness code path must not call `System.setProperty`/`clearProperty`
  on this key".
- **F3.** JUnit runs classes and methods concurrently
  (src/test/resources/junit-platform.properties: fixed pool — 4 by default,
  host-sized via `-Djunit.jupiter.execution.parallel.config.fixed.parallelism`
  from CPU count, capped at 8, in the make lanes, Makefile:13-16/25-26/171;
  both `mode.default` and `mode.classes.default` = `concurrent`; no surefire
  `forkCount` sharding — classes share one JVM). Cross-class interleaving
  with F1's writer is possible by construction.
- **F4.** The CI failure (RESOLUTION-158 §"CI adapter-coverage failure
  diagnostic"; commits `a568ac2`/`6d7a1fd`) is
  `harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged` failing
  `expected: <null> but was: <textual>` only in the coverage lane: F1's
  set→restore window straddled the guard's before/after reads under the
  jacoco agent's slower timing. A TEMPORAL race on a global mutable
  property, not a start-state ordering problem.
- **F5.** Corollary of F3+F4: no in-process before/after comparison of a
  system property across a long window is race-free while F1's writer runs
  concurrently — including the issue's literal "snapshot and reset in
  setup/teardown" form. Empirically confirmed by probe receipt P-B (§2).
- **F6.** The test file already contains proven fork infrastructure
  (`runHarness`, JavacResolverAccuracyTest.java:396-430: classpath via
  `surefire.test.class.path`/`java.class.path`, `-Xmx256m`, 5-minute
  deadline, log redirect) and the suite already exercises subprocess-based
  harness runs (`JavacResolverHarnessMain`) that PASS in the coverage lane,
  so forking under the jacoco agent is known-good. A forked child does not
  inherit the parent's system properties, so a child-side flag assertion is
  immune to parent-pool writers by construction.
- **F7.** `maven-pmd-plugin` runs with `includeTests=false` (pom.xml:126) —
  the test-file change is outside PMD scope; `make java-lint` gates
  production only (no PMD-placement risk for this change).
- **F8.** The new-family harness execution stays in-JVM elsewhere in the
  suite regardless of this change (`newFamilyCellsMeetGoThresholds` and
  `textualDefectsStayPinnedOnNewFamilyCells` run the same subset in-JVM;
  `javacPathMeetsGoThresholds...` runs the full catalog in-JVM), and the
  canary half's moved paths are likewise covered in-JVM by
  `JavacServiceLoaderSiteResolverTest` (`sites()` at lines 35/57/82/97/112/
  368) and the suite-wide `SourceMetadataScanner`/`AnalysisContext`
  construction, so moving the guard's harness exercise AND canaries into a
  child cannot remove any covered src/main line (coverage numerator; see §4
  gates).

## 2. Red-first probe receipts (scratch, never committed)

`ScratchFlagLeakProbeTest` reproduces the CI interleaving deterministically
with a latched sibling-style writer (set `textual` → hold → restore, exactly
F1's pattern). Receipts captured at `a047a37`/`095c5a0` (executed
2026-12-05, pinned JDK):

- **P-A (RED, distilled):** the current guard's read pattern
  (`flagBefore` read → writer holds `textual` → after-read → assertEquals)
  fails with the CI's exact message: `expected: <null> but was: <textual>`
  (`variantACurrentGuardReadPatternTrips`).
- **P-B (RED, the literal fix):** the same read pattern with the property
  CLEARED first (the issue's "snapshot and reset in setup/teardown" shape)
  still fails (`variantBSnapshotResetShapeStillTrips`) — the issue's literal
  prescription does not close the temporal window.
- **P-C (RED, full fidelity):** the entire current guard body (both canaries
  + in-process `JavacResolverAccuracyHarness.run` on the new-family cells)
  with the writer holding `textual` across the harness window — the exact CI
  shape. Run serially (`-Djunit.jupiter.execution.parallel.enabled=false`),
  `variantCRealGuardBodyWithHeldTextualTrips` fails with
  `expected: <null> but was: <textual>`. Side observation: in the default
  PARALLEL pool the same variant PASSED spuriously — its `flagBefore` read
  caught another probe variant's writer mid-hold (before==after=="textual")
  — a live demonstration that the guard's pass/fail is at the mercy of
  interleaving in both directions. The new-family harness run completed in
  ~1.7 s, so the fork adds trivial cost.
- **P-D (GREEN, design validation — to execute after implementation):** the
  rewritten guard passes with the writer holding `textual` in the parent JVM
  across the whole fork window.

**Hygiene (round-1 finding 3):** the probe lives OUTSIDE the tree (session
scratch directory), is copied into `src/test` only for probe runs, and is
deleted before any gate run or commit. Never `git add -A` on this branch
(the RESOLUTION-158 round-4 lost-fix precedent). The red receipts are
recorded here and in commit messages; per the issue's own text, red-first
here means "demonstrating the interleaved-leak shape trips the current guard
(a scratch probe or targeted test arrangement), then the order-independent
form passes" — the arrangement is scratch by construction, so there is no
RED_163 commit; the receipts in `a047a37`/`095c5a0` and P-D are the proof.

## 3. Design (GREEN)

Rewrite `harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged` so BOTH
halves of the guard execute inside a forked child JVM, seeded with a
sentinel property value, and are asserted from the parent on the child's
report file. Moving the canary half into the child as well (not just the
flag read) makes the whole guard race-free by construction — it no longer
relies on F2's inertness for order-independence, only for the sentinel's
meaning.

1. **Nested child main** (new, in `JavacResolverAccuracyTest` — the
   one-file scope): `public static final class FlagGuardMain` with
   `public static void main(String[] args)`:
   - Positional args (single contract, round-1 finding 2):
     `args[0] = work root`, `args[1] = report file`. No `--work` flag
     style; the sentinel arrives as
     `-Dflpath.java.resolver=flag-guard-sentinel` on the command line.
   - Directory layout (round-2 finding 1): the report file and the child
     log live DIRECTLY in the parent's `@TempDir` (already created, so
     `ProcessBuilder` redirects never need parent-directory creation);
     the child's harness work dir is `<root>/flag-guard-work`, a SIBLING
     of the canary roots `<root>/flag-guard-{before,after}` — never
     nested inside a canary's `repositoryRoot`/`sourceRoot`, so the
     after-scan cannot observe harness-generated files (the current
     code's disjointness, carried forward explicitly).
   - Body: canary-before (`flagGuardScanner(root, "before")` +
     `JavacServiceLoaderSiteResolver.sites`), `JavacResolverAccuracyHarness.run`
     on the same new-family cell subset the guard uses today, read
     `System.getProperty("flpath.java.resolver")`, canary-after, then write
     the report: one line `flag=<value>` (literal `null` when absent),
     one line `answered=<true|false>` (both site lookups present), then
     sorted `before-site=<serviceType>|<explicitClassLoader>` and
     `after-site=...` lines (the existing position-independent canary
     view).
   - A static nested class can access the outer class's private
     `isNewFamily`; its binary name
     `com.projectlightpath.analysis.java.JavacResolverAccuracyTest$FlagGuardMain`
     is launcher-legal (only `main` must be public static); without
     `@Test`/`@Nested` it is not discovered by JUnit, so the execution
     count is unchanged.
2. **Helpers made static:** `flagGuardScanner` and `canarySites` take the
   root path as a parameter instead of the `@TempDir` instance field —
   behavior identical (F7: outside PMD scope).
3. **Launcher** (new private helper, mirroring `runHarness`): child command
   `java -Xmx256m -Dflpath.java.resolver=flag-guard-sentinel -cp
   <surefire.test.class.path|java.class.path> <nested-class binary name>
   <workRoot> <reportFile>`, stderr merged into stdout and redirected to a
   log file, 5-minute deadline with destroyForcibly/interrupt handling,
   exit-0 assertion carrying the log. The parent parses the report by
   splitting each line at the FIRST `=` and switching on the exact key
   (`flag`, `answered`, `before-site`, `after-site`) — no prefix/substring
   arithmetic to probe (round-3 finding 3); the keys are pairwise
   non-prefixing, `explicitClassLoader` is a boolean, and `serviceType` is
   a compiler-produced binary name that cannot contain `|` or a newline. A
   missing or unparseable report fails with the child log's
   contents included in the failure message, not a bare
   `NoSuchFileException`/parse error (round-2 finding 3).
4. **Rewritten test method** (same `@Test`, same name):
   - forks the child as above;
   - asserts `flag=flag-guard-sentinel` — the harness did not touch the
     flag; in the child the only possible writer is the harness, and
     sibling writers in the parent JVM cannot reach the child's
     `Properties`. The seeded sentinel also detects a harness-side CLEAR
     (post-run `null` ≠ sentinel) and overrides any env-inherited
     `JAVA_TOOL_OPTIONS`/`JDK_JAVA_OPTIONS` value for this key (round-1
     finding 5: command-line `-D` wins over the prepended env options, so
     the child's start state is known by construction);
   - asserts `answered=true`, a non-empty `before-site=` list (the
     fail-closed check), and `before-site=` lines equal to `after-site=`
     lines (the default-selection half, now also race-free);
   - touches NO system property in the parent JVM — hermetic and
     order-independent by isolation, which strictly subsumes the issue's
     snapshot/reset prescription (P-B shows why the literal form alone is
     insufficient).

### Alternatives considered and rejected

- **In-JVM assert + snapshot/reset (the issue's literal mechanism):** P-B
  receipt shows it still trips under the held-textual interleave; the §F5
  argument and the shape matrix in the superseded draft stand (persistent
  leak before/during, transient hold — only the first is fixed).
- **`@Isolated` on the class:** closes the race but serializes one of the
  suite's heaviest classes against the whole lane in both gates.
- **`@ResourceLock`:** only coordinates tests declaring the same lock; the
  sibling does not, and editing it is out of scope.
- **Delete the property assert, keep the canary half:** loses the mechanism
  pin.
- **Probe asserting an absent baseline in the child (superseded draft):**
  the sentinel form is strictly stronger (detects clears, immune to
  env-inherited `-D`).

## 4. Gates

- `make adapter-test`: execution count must not decrease — the guard stays
  exactly one `@Test`; the child main is a spawned JVM, not a JUnit test.
- `make java-lint`: zero findings (F7: test sources are outside PMD scope;
  no placement risk).
- `make adapter-coverage` (round-1 finding 1): the failure being fixed is
  coverage-lane-only, so EVIDENCE records a full coverage-lane run with the
  business-logic percentage against the 85.0 floor in
  `config/coverage-floor.json`. F8 shows no covered line depends on the
  guard's in-JVM harness exercise (the same subsets run in-JVM in other
  tests), so no numerator drop is expected; the run proves it.

## 5. Residuals (documented declines)

- **No permanent interference pin.** A committed sibling-simulator holding
  the parent property for the fork window could interact with the real
  sibling's snapshot/restore and manufacture a persistent leftover. The
  invariant is pinned structurally (child JVM + sentinel) and recorded here
  and in the test's javadoc: *the flag assertion and canaries must stay in
  a child JVM because the parent JVM's property and scanner state is shared
  with the parallel pool*.
- **Canary runs under the sentinel value** (round-3 finding 2): the child
  executes both canary scans with `flpath.java.resolver` set to
  `flag-guard-sentinel`, not the production default (`null`); equivalence
  to the flag-off scan rests on F2 (no production reader of the key). If a
  production reader of `flpath.java.resolver` is ever introduced, re-home
  the canary (a second, unseeded fork) — recorded, not fixed; two forks
  would double the cost for a hypothetical.
- **Write-and-restore within the harness run** is undetectable in both the
  old and new designs — equivalent, not weaker (round-1 verified).
- **Child JVM uninstrumented by jacoco** in the coverage lane — identical to
  the existing `runHarness` children; no denominator change, and F8 covers
  the numerator concern.

## 6. Review protocol and round dispositions

Round 1 (APPROVE-WITH-FINDINGS): (1) MAJOR coverage-lane gate —
addressed in §4; (2) MINOR arg-contract/parsing — positional args +
prefix-exact parsing in §3; (3) MINOR scratch-probe hygiene — probe moved
out of the tree, §2 hygiene rules; (4) MINOR receipts already captured —
§2 rewritten to cite them, deviation sanction quoted from the issue text;
(5) NIT env-inherited options — sentinel seeding, §3.4; (6) NIT PMD scope —
F7; (7) NIT line ref — F1.

Round 2 (APPROVE-WITH-FINDINGS, 3 findings, all addressed): (1) MINOR
directory layout — report/log directly in `@TempDir`, harness work a
sibling of the canary roots (§3.1); (2) NIT pool size wording — F3 reworded
(make lanes host-size the pool); (3) NIT report-missing branch carries the
child log (§3.3).

Round 3 (APPROVE-WITH-FINDINGS, 3 findings, all addressed, none requiring
design changes): (1) MINOR F8 extended with the canary half's in-JVM
coverage (`JavacServiceLoaderSiteResolverTest` sites() lines); (2) MINOR
canary-under-sentinel coupling on F2 recorded as a residual (§5); (3) NIT
report parsing switched to split-on-first-`=` + exact-key switch, removing
prefix arithmetic and its probe obligation (§3.3).
until no new addressable findings; then implement (P-D → GREEN → gates),
then a fresh full implementation-review loop; then PR (base main), CI +
CodeRabbit monitoring with commit-anchored receipts; no merge, no manual
thread resolution; CodeRabbit retries spaced ≥48 minutes. Milestones
reported to the orchestration parent (`ses_dbda06c5effeaqMJT8r4GJwgsE`).

## Confidence

**0.88.** The failure mechanism is derived from code-verified facts (F1-F3)
and empirically reproduced in both directions (P-A/P-B/P-C, plus the
spurious-pass side observation). The design is structurally immune rather
than probabilistically safer, and the fork pattern is proven in the same
file and lane. Deductions: the transient-interleave mechanism is inferred
from the RESOLUTION-158 diagnostic rather than reproduced from CI logs
(rate-limited); child-launch behavior under the coverage lane is
extrapolated from existing `runHarness` children until the §4 coverage run
executes; P-D is not yet executed.
