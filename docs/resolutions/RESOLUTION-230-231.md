# RESOLUTION-230-231 — java25 lane into the coverage denominator (#230) + stale e2e fixtures & SourceTreeZeroRoots tag fold-in (#231)

**Mid-flight supersession (2026-12-10, post-push):** while this PR
was in review, the owner merged PR #234 — an independent
implementation of #230 with a different java25-leg design (a phase
guarded build with class-id taint protection) — and #230 closed. This
branch then merged main and resolved every #230 file to main's landed
version (pom, Makefile adapter-coverage leg, AGENTS adapter-coverage
bullet, ci.yml, bootstrap-jdk25.sh, Java25EndToEndTest javadoc). The
#230 sections below remain as the historical record of this branch's
own #230 work — the D1–D4 owner rulings, the probe receipts, and the
never-left-false analysis (which #234's rewrites independently
confirmed) — but the landed #230 implementation is #234's. **This PR
now delivers #231 only** (stale-fixture fix + tag fold-in + the
SourceTreeMissingRootDiagnosticTest javadoc repair, which #234's file
set did not cover).

One PR, sequenced per the issue bodies. Plan:
`docs/plans/PLAN-230-231.md` (commit PLAN_230_231_01 + five adversarial
review waves), plan-review loops converged at round 5 (zero addressable
findings), owner decisions D1–D4 confirmed 2026-12-10 before
implementation. All gates green after every item. Zero production
behavior changes.

## Owner decisions (D1–D4, 2026-12-10)

- **D1:** mixed-JVM bundle (one `check@coverage-floor` over the
  appended exec file) over a separate java25-only rule (measured
  java25-only ratio 19.10% — guards nothing the 17 lanes don't).
- **D2:** floor **85.0 held**; measured mixed-JVM bundle baseline
  **92.93%** (15,145 covered / 1,153 missed / 16,298 lines,
  `ManualAnalysisMain` excluded) — the floor is a minimum, never
  re-derived downward.
- **D3:** no CI timeout bump (measured adapter-coverage wall 5:58–10:30
  local across runs + the java25 leg, against the 30-min budget).
- **D4:** fix option **(b)**, re-scoped after plan-review round 1 to
  BOTH `/e2e` classpath-resolution sites.

## #230 — java25 execution in the coverage denominator

**Design (COVERAGE_230_01):** `${jacoco.agent}` on the java25-test
argLine (pom-declared empty — inert during `make java25-e2e` and plain
runs), and a java25 measurement leg in `make adapter-coverage`:
`mvn surefire:test@java25-test` inside a `( subshell )` under the
digest-pinned JDK 25 bootstrap (the subshell isolates the 25-pin
exports from the 17 pin the report/check steps and trap rely on),
appending exec data to the same `target/jacoco.exec` (JaCoCo append
mode) — one reactor cannot run under two JVMs, and re-running the 17
lanes under 25 would contaminate the measurement (#64). The leg's
status folds into the recipe's fail condition; the exec-data presence
guard runs after the leg.

**Probe receipts (empirical, AGENTS never-verify-by-inspection):**
- JaCoCo 0.8.13 agent runs on Temurin 25.0.5.1: minimal-class probe
  P0, then the REAL java25 lane with the agent — 14/0 green, 146,620
  bytes of exec data (P2).
- java25-only bundle ratio 19.10% (3,113/16,298 lines, P3) — the
  cells re-measure 17-lane territory; nothing in the denominator was
  dark.
- Mixed bundle (P4 + the committed lane): **92.93%, covered counts
  byte-identical with and without the java25 data (15,145/1,153)** —
  a pure covered-lines union; the floor measurement is unchanged by
  inclusion, and the java25 cells can strengthen but never weaken the
  floor.

**Left-false rewrites in the same commit** (eight living statements,
found across four plan-review rounds): AGENTS.md adapter-coverage
bullet (the "pinned JDK" head clause, the agent-reaches enumeration,
the floor-provenance policy), the pom java25 and jacoco comment
blocks, the Makefile java25-e2e comment (both clauses),
spike/scripts/bootstrap-jdk25.sh's head comment, the ci.yml comment,
Java25EndToEndTest's "never a measurement lane" javadoc, plus the
absorbed pre-existing #206-merge leftover in
SourceTreeMissingRootDiagnosticTest's javadoc (round-4 finding 4 —
false at HEAD already, same sanctioned comment-only class).

## #231 part 1 — stale-copied e2e fixtures (option b)

**Defect:** discovery, fixture copy, sidecar load, and the orphan
check all resolved `/e2e` from the CLASSPATH (`target/test-classes`),
and `process-test-resources` never deletes removed files — upstream
renames left phantom scenarios running their OLD expectations against
NEW code (observed on #224 after #214 renamed
`inherited-observer-decline`; ~25 min of false-red bisection).

**Fix (GREEN_231_01):** `E2eFixtureSupport.e2eSourceRoot()` resolves
`src/test/resources/e2e` with a fail-loud `isDirectory` guard (the
AGENTS must-be-visible posture preserved; the classpath-protocol guard
is gone with the classpath resolution). Both resolution sites —
`E2eScenarioSuiteTest.e2eRoot()` (discovery + orphan check + sidecar
directory) and `E2eFixtureSupport.copyFixture` — read the source tree;
no code path resolves the copied tree. The orphan check finally
checks git truth. Round-1 blocker: `copyFixture` (the second site)
missing would have left stale files INSIDE surviving scenarios
readable — both are on the source tree now.

**Red/Green receipts:** RED pin (P5): phantom
`inherited-observer-decline` (old pre-#214 decline sidecar) injected
into the copied tree → "Tests run: 87, Failures: 1", the single
failure the phantom cell with exactly the #224 error
("expected-absent fact is emitted" for `demo.AbstractBase#onBaseEvent`);
the orphan check PASSED (it cannot catch rot). GREEN verification with
BOTH stale shapes injected (phantom dir + a bogus `StaleGhost.java`
inside the surviving `inherited-observer-base` copy): scoped suite
run 86/0; full `make adapter-test` with the rot left in place zero
failures (the rot also rode along, until the coverage lane's own
`clean`, through the TAGS and COVERAGE gates runs).

**Weakness disposition (all manifestations of the copied-tree class):**
`/java25-e2e` fixtures (`Java25EndToEndTest.copyFixture`) still resolve
from the copied tree but name their fixtures directly — no discovery,
phantom arm cannot fire; documented residual, AGENTS.md records it.
`attestation/` resources (`AttestationReverseChainSootupTest`) are
fixed-name classloader streams, overwritten every copy. No third
`/e2e` site exists (review-verified twice).

## #231 part 2 — SourceTreeZeroRootsDiagnosticTest fold-in (TAGS_231_02)

Class-level `@Tag("sootup")` → method-level tags on the five one-arg
scene cells (Z1/Z4/Z5/Z6/Z7); Z2/Z3 (two-arg analyze), Z8
(scanner-direct), Z9 (builder) return to the default lane per the
#206 AGENTS convention (mixed classes tag scene cells only; lane
budget is the reason, not coverage — the firing branch is measured by
the untagged `SceneFreeZeroRootsDiagnosticTest`). Lane deltas EXACT:
sootup 323 → 319 (−4), default 1241 → 1245 (+4), large 1 unchanged;
the −4/+4 shape (five retained cells do not move) was adjudicated
across rounds 4–5 against the cell inventory.

## Gate receipts (all at HEAD, `make` targets)

- `make adapter-test` zero failures after every item (walls 4:30,
  4:35, 6:14).
- `make java-lint` zero findings after every item.
- `make e2e-test` 86/0 after GREEN and TAGS (the suite's own CI lane).
- `make adapter-coverage` (final tree, with the java25 leg): 17 legs
  green, java25 leg 14/0 green, **PASS — "All coverage checks have
  been met"**, mixed bundle 92.93% vs floor 85.0.
- `make java25-e2e` 14/0 — behavior lane unchanged by the argLine
  token (empty property).

## Residuals

- `Java25EndToEndTest`'s `/java25-e2e` copied-tree resolution
  (inert phantom-wise; revisit at the next java25-fixture rename).
- The copied `/e2e` subtree in `target/test-classes` is now inert
  dead weight; excluding it from the copy is out of scope.
- The card-based decision UI answer path failed once (answers never
  arrived); decisions were re-confirmed in chat — process note only.
