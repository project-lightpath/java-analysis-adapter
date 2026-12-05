# PLAN-163 — Order-independent resolver-flag leak guard in JavacResolverAccuracyTest

Issue: project-lightpath/java-analysis-adapter#163.
Branch: `issue-163-resolver-flag-guard` from `origin/main` @ `c042e9d`.
Scope: one test file,
`src/test/java/com/projectlightpath/analysis/java/JavacResolverAccuracyTest.java`.
Zero edits to any other existing test.

## 1. What failed, and where (verified)

- The guard test:
  `JavacResolverAccuracyTest.harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`
  (JavacResolverAccuracyTest.java:308-331). It reads
  `flagBefore = System.getProperty("flpath.java.resolver")` at line 313, runs
  `JavacResolverAccuracyHarness.run` **in this JVM** over the new-family cells
  (lines 315-318), and asserts flag equality in a `finally` at line 320.
- CI evidence (RESOLUTION-158.md, "CI adapter-coverage failure diagnostic"):
  the adapter-coverage lane failed on PR #161 commits `a568ac2` and the empty
  retry `6d7a1fd` with
  `expected: <null> but was: <textual>` — floor passed (86.55%), the same
  suite green in the adapter-test lane. The failing assertion is the guard's
  property equality.
- Scheduling: `src/test/resources/junit-platform.properties` — parallel
  enabled, `mode.default=concurrent`, `mode.classes.default=concurrent`,
  fixed pool of 4. Test classes share one surefire JVM and run concurrently.
- The only writer of `flpath.java.resolver` in the whole tree:
  `JavacServiceLoaderSiteResolverTest.textualRollbackFlagNoLongerDisablesJavac`
  (JavacServiceLoaderSiteResolverTest.java:32-47). It sets `"textual"`, holds
  it across `JavacServiceLoaderSiteResolver.sites(scanner)` (an in-JVM javac
  compile), and restores in `finally`. Verified byte-identical at `a568ac2`
  (PR #161 head side, where the lane failed) — the try/finally restore is not
  new.
- `flpath.java.resolver` is **unread in `src/main`** (verified by grep over
  src/main: the only `flpath.*` system property read in production is
  `flpath.java.symbolindex` at JavacSourceSymbolIndex.java:116). The rollback
  flag is inert in production today; the guard is a hygiene pin from the #56
  spike era, and the canary half is the behavioral pin.

## 2. Failure mechanism (derived, not assumed)

There is **no persistent leak in the code**: the sole writer restores in a
`finally`, on main and on the failing PR #161 commits. The only mechanism
consistent with the code and the CI signature (`expected: <null> but was:
"textual"`) is the **transient interleave**:

1. Guard reads `flagBefore` → `null`.
2. The sibling test starts on another pool thread, sets `"textual"`, and holds
   it for the duration of its `sites()` compile (seconds; longer under the
   jacoco agent and 4-way CPU contention).
3. The guard's `finally` assert lands inside that window → reads `"textual"`
   → fail. The harness never touched the flag.

The inverse direction is equally possible (baseline captured inside the
window, assert outside), failing any parent-side value equality in either
direction.

## 3. Why the issue's suggested mechanism alone is insufficient

The issue suggests "snapshot and reset the property in the test's own
setup/teardown, or assert against a same-test baseline". Audited against the
shape matrix (the weakness-disposition rule — every manifestation, not just
the reported one):

| Sibling write pattern | snapshot+reset in setup/teardown | same-test baseline around the call |
|---|---|---|
| Persistent leak before the test | fixed (setup clears) | not fixed (baseline captured post-leak; assert passes vacuously — guard weakened) |
| Persistent leak during the test | **not fixed** (assert sees the leaked value) | **not fixed** |
| Transient hold covering the assert instant (the actual CI shape) | **not fixed** | **not fixed** (either direction) |

Any guard that reads the shared parent-JVM property across a long window and
asserts at an uncontrollable instant stays racy, because the sibling's write
window is exactly the same wall-clock region (both tests run concurrently in
one JVM, both dominated by in-JVM javac work). The issue's **goal** — "so a
leaking sibling test in the parallel pool cannot fail it" — therefore
requires the property assertion to not observe the shared parent property at
an uncontrollable instant at all. The goal takes precedence over the
suggested mechanism; this deviation is the plan's central design decision and
is called out for adversarial review.

## 4. Design (chosen)

**Move the flag assertion into a child JVM.** System properties are per-JVM;
a child JVM's `flpath.java.resolver` starts absent (the launch command does
not set it) and cannot be written by any sibling test. The guard keeps
exactly its current detection power against the harness code — the harness
runs the same `JavacResolverAccuracyHarness.run` over the same new-family
cells; if that code called `System.setProperty`/`clearProperty` on the flag,
the child's post-run value would differ from absent.

Subprocess precedent in the same file and classpath:
`runHarness` (JavacResolverAccuracyTest.java:396-430) already spawns
`java -Xmx256m -cp <surefire.test.class.path> JavacResolverHarnessMain` and
is used by `freshRunsProduceIdenticalFacts` and
`committedObservationMatchesAFreshRun` to run the **full** catalog in a child
within a 5-minute timeout. The probe runs only the new-family subset, so it
is strictly cheaper than an existing child run; net lane cost vs today is
one JVM boot (the in-JVM harness exercise the guard performs today moves to
the child).

### New shape of the test file (only file changed)

1. **Nested probe main** (new, inside `JavacResolverAccuracyTest`):

   ```java
   /** Child-JVM probe: runs the new-family harness cells, then reports the
    *  resolver flag the harness left behind. Launched without the flag, so a
    *  sibling test's writes to this JVM's property cannot reach it. */
   public static final class ResolverFlagProbeMain {
     public static void main(String[] args) throws IOException {
       JavacResolverAccuracyHarness.run(Path.of(args[0]),
           JavacResolverFixtureCatalog.cells().stream()
               .filter(item -> isNewFamily(item.family()))
               .toList());
       String flag = System.getProperty("flpath.java.resolver");
       System.out.println("resolver-flag=" + (flag == null ? "<absent>" : flag));
     }
   }
   ```

   (Nested classes can access the outer class's private `isNewFamily`; the
   binary name for the launch command is
   `com.projectlightpath.analysis.java.JavacResolverAccuracyTest$ResolverFlagProbeMain`.)

2. **Probe launcher** (new private helper, mirroring `runHarness`): builds
   the child command (`java.home`, `-Xmx256m`, `-cp
   surefire.test.class.path` falling back to `java.class.path`, the nested
   class name, `--work <temp dir>`), redirects stderr into stdout, waits with
   the same 5-minute deadline and interrupt handling as `runHarness`, asserts
   exit 0 with the child output in the failure message, and returns the
   `resolver-flag=` line's value.

3. **Rewritten guard test** (same `@Test`, same name, same canary half):

   ```java
   @Test
   void harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged() throws Exception {
     SourceMetadataScanner canary = flagGuardScanner("before");
     Optional<Map<Path, List<ServiceLoaderCallSite>>> before =
         JavacServiceLoaderSiteResolver.sites(canary);
     String childFlag = runResolverFlagProbe(temp.resolve("flag-guard-work"));
     assertEquals("<absent>", childFlag,
         "the harness must not touch the production resolver flag"
             + " (asserted in a child JVM: sibling tests cannot write it there)");
     Optional<Map<Path, List<ServiceLoaderCallSite>>> after =
         JavacServiceLoaderSiteResolver.sites(flagGuardScanner("after"));
     assertTrue(before.isPresent() && after.isPresent(),
         "the production default (flag-off) scan must keep answering");
     assertFalse(canarySites(before).isEmpty(),
         "the flag-off canary must produce a real site, not a fail-closed empty scan");
     assertEquals(canarySites(before), canarySites(after),
         "the production default output must be identical before and after a harness run");
   }
   ```

   The canary half is unchanged: it is already a same-test baseline
   (before/after computed inside this test), and it is order-independent
   today because the flag is unread in `src/main` (§1) — a sibling's
   transient `"textual"` cannot change production behavior. The child probe
   runs the harness with the flag absent, which is precisely the
   default-selection condition the guard has always exercised.

4. **No parent-side property writes.** Deliberate: the plan considered
   snapshot+clear/restore around the test and rejected it. It would add
   nothing to the child-side guard, and snapshot/restore racing the sibling's
   transient window can *manufacture* a persistent `"textual"` leftover
   (our `finally` restores a value the sibling's own `finally` has already
   cleared, or vice versa). The test neither reads nor writes the parent
   property, so it cannot fail on it and cannot pollute it. This is the
   strongest reading of the issue's "leaking sibling cannot fail it".

### Alternatives considered and rejected

- **`@Isolated` on the class** (JUnit runs the class without other classes
  concurrently): closes the race with one annotation, but serializes one of
  the suite's heaviest classes against the whole lane in both `adapter-test`
  and `adapter-coverage`, a wall-time regression on required gates, and it
  changes scheduling far beyond the one guard test.
- **`@ResourceLock`**: only coordinates tests that declare the same lock; the
  sibling does not, and editing it is out of scope (zero edits to other
  tests).
- **Keep the in-JVM assert, add snapshot/reset**: leaves the actual CI shape
  failing (§3 matrix).
- **Delete the property assert, keep only the canary half**: loses the
  mechanism pin; the harness writing the flag would go undetected.

## 5. Red-first proof protocol (per the issue's own definition)

The issue defines red-first here as: demonstrate the interleaved-leak shape
trips the current guard (a scratch probe or targeted test arrangement), then
the order-independent form passes. The arrangement cannot be committed
(it would mean shipping a deliberately racy test or editing the sibling
test), so it runs as an ephemeral scratch arrangement with receipts captured
in the commit messages and RESOLUTION-163 — sanctioned by the issue text and
by AGENTS' ephemeral-working-document rule.

1. **RED (arrangement, uncommitted)**: temporarily inject a sibling simulator
   into the current guard test — a daemon thread that mimics
   `JavacServiceLoaderSiteResolverTest`'s exact write pattern
   (`setProperty("flpath.java.resolver","textual")`, hold across the harness
   run, restore in finally). Run
   `mvn test -Dtest=JavacResolverAccuracyTest#harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`
   under the pinned JDK → the guard fails with the exact CI signature
   (`expected: <null> but was: <textual>`). Receipt: command + failure line.
2. **GREEN under interference**: apply the fix (child-JVM probe), keep the
   simulator injected, run the same test → passes (the child reports
   `<absent>` while the parent property is held at `"textual"`). Receipt:
   command + passing line. This is the order-independence proof under the
   same interference that produced the red.
3. Remove the simulator (scratch only), run the test clean → passes.
4. Commit only the fixed guard; the RED/GREEN-under-interference receipts go
   into the commit message (the RED_163/GREEN_163 convention is adapted as
   GREEN_163 + receipts-in-message, since the red arrangement is scratch by
   construction — documented deviation, sanctioned by the issue text).

## 6. Gates

- `make adapter-test`: execution count must not decrease. The guard stays
  exactly one `@Test`; the probe main is not a JUnit test (spawned JVM), so
  the count is unchanged from main's baseline.
- `make java-lint`: zero findings. The new helper stays small; if PMD forces
  a placement/refactor, keep behavior identical and document it in the
  commit message.

## 7. Residuals (documented declines)

- **No permanent interference pin.** A committed sibling-simulator thread
  holding the parent property for the probe's duration could interact with
  the real sibling's snapshot/restore and manufacture a persistent leftover
  (benign today — the flag is inert and no test asserts the parent property
  — but it would be state pollution introduced by a leak-hygiene fix). The
  invariant is instead pinned structurally (child JVM) and recorded here and
  in the test's javadoc: *the flag assertion must stay in a child JVM because
  the parent JVM's property is shared with the parallel pool*.
- **Canary half's order-independence rests on the flag being inert in
  production** (verified, §1). If `flpath.java.resolver` ever becomes
  load-bearing again, the canaries need their own isolation decision —
  recorded, not gated.
- **Child JVM uninstrumented by jacoco** in the coverage lane — identical to
  the existing `runHarness` children (`freshRunsProduceIdenticalFacts`,
  `committedObservationMatchesAFreshRun`); no coverage-denominator change.

## 8. Review protocol

Adversarial plan-review session (fresh session, engram-grounded, CodeRabbit
style) → address findings → repeat with a NEW reviewer until no new
addressable findings. Then implement (RED arrangement → GREEN → gates), then
a fresh full implementation-review session, same loop. Then PR (base main),
CI + CodeRabbit monitoring with commit-anchored receipts; no merge, no
manual thread resolution; CodeRabbit retries spaced ≥48 minutes. Milestones
reported to the orchestration parent (`ses_dbda06c5effeaqMJT8r4GJwgsE`).

## Confidence

**0.85.** The failure mechanism is derived from code-verified facts (sole
writer with finally-restore at both main and the failing commit; concurrent
class scheduling; per-JVM system properties; the subprocess precedent in the
same file). The design is structurally immune rather than probabilistically
safer. Deductions: the transient-interleave mechanism itself is inferred, not
reproduced from CI logs (rate-limited; the RESOLUTION-158 diagnostic is the
primary source); reviewer preference for the issue's literal mechanism is a
real adjudication risk (§3 is the counter-case); child-launch behavior under
the coverage lane is extrapolated from the existing `runHarness` children
rather than newly measured.
