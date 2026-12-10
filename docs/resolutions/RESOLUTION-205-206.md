# RESOLUTION-205-206 — serializedContext double-putArray (#205) + default-lane scene cells (#206, widened)

One PR, sequenced per the issue bodies. Plan:
`docs/plans/PLAN-205-206.md` (commits PLAN_205_206_01..07), six full
adversarial plan-review rounds before implementation, post-implementation
review loops after. All gates green.

## #205 — ManualAnalysisAdvisoryTest.serializedContext double putArray

**Defect:** `serializedContext` called `node.putArray("sourceRoots")`
twice; Jackson's `putArray` REPLACES, so the `src/main/java` root object
built on the first array was discarded. The C9/C9b serialized context
declared only the TEST-scope root under a `production` analysis scope —
`includedSourceRoots() == []`, firing the
`source_tree_zero_included_source_roots` diagnostic; the cells passed
incidentally through the mismatch path.

**Fix (GREEN_205_01):** build the array once — capture the `ArrayNode`
from the first `putArray("sourceRoots")`, `addObject()` the test root
onto it. C9/C9b now exercise the intended two-root production context
with ZERO assertion edits (advisory answers come from the declared-roots
walk, unchanged; C9b asserts key presence only) — traced twice in review
and re-proven empirically at the RED gate.

**Red-first:** RED_205_01 added
`serializedContextDeclaresBothSourceRoots` (C10): reproduces the C9 setup
(write + compile — the loader enforces `requiredDirectory` on
`applicationClasses`), then `AnalysisContextLoader.load` and pins both
roots declared in document order + the PRODUCTION root included. RED
receipts: scoped 17/1 exactly the new cell; full `make adapter-test`
1258 run / exactly 1 failure — every pre-existing cell passed.

**Coverage restore (COVERAGE_205_01):** with the fix, the C9/C9b cells
(no longer mismatched) plus the TAGS move left the zero-roots firing
branch (`AdapterScanDiagnostics.java:52-73`) without default-lane
measurement. `SceneFreeZeroRootsDiagnosticTest` (untagged, PER_CLASS,
default lane) restores it scene-free: the full Z2/Z3 fixture shape
(in-JVM javac compile, real `META-INF/services`,
`frameworkMetadata`) with a hand-built service_loader `CallEdge` on the
two-arg analyze path — mismatch arm pins the diagnostic AND the
`service_loader_scan_diagnostic` fact evidence; control arm pins the
same edge DEFINITE with zero diagnostics.

## #206 — untagged scene-building cells (owner-widened to the full defect class)

**Defect:** one-arg `JavaAnalysisAdapter.analyze(context)` ALWAYS builds
a SootUp scene (`SootUpBaseGraphProvider.analyze:19-48`, createView +
CHA, no short-circuit; SOURCE_ARCHIVE routes through it too). A full
sweep of all 170 `.analyze(` sites across all 92 test files found
**11 untagged classes, 108 scene-building cells** running in the default
lane (issue #206 named 2 classes; the owner chose to bundle the whole
defect class — spikes and review rounds enumerated them; PLAN-205-206
appendix is the cell-level inventory).

**Fix (TAGS_206_01):** method-level `@Tag("sootup")` on the 108 cells
(owner ruling 2: mixed classes keep their non-scene siblings writing
coverage data; class-level remains the terse form for all-scene classes
— now codified in AGENTS.md). Untagged by inventory decision: every cell
with no transitive one-arg path (incl.
`SourceArchiveAdapterTest.extractionFailureFailsClosedWithoutResidue`,
which throws in the extractor before any SootUp construction), and
`Java25EndToEndTest` (the java25 lane is its own bounded budget; a
sootup tag would pull JDK-25 cells into the JDK-17 execution).

**Coverage policy (owner ruling 4):** TAGS_206_01 also puts
`${jacoco.agent}` on the `sootup-test` argLine (pom.xml). The scene
pipeline (provider, extractor chain, createView cluster, source-archive
routing) has NO default-lane measurers once the cells move — an
uninstrumented sootup lane would have dropped the floor to an estimated
84.9–85.4% against the 85.0 requirement, and default-lane backfill
cannot reach those lines (any touching cell builds a scene). Measured ==
tested; the java25 execution stays uninstrumented per #164. The pom's
jacoco-plugin and java25 comment blocks were updated in the same commit
(AGENTS/pom must never be left false post-merge).

## Sequence (commits)

1. `PLAN_205_206_01` plan → `02..07` five review-round disposition waves
   (rounds 1–6 subagents; round-6 verdict: ready to implement).
2. `RED_205_01` (RED receipts above).
3. `GREEN_205_01` (array built once; gates green).
4. `TAGS_206_01` (108 tags + 3 pom edits; gates green).
5. `COVERAGE_205_01` (default-lane zero-roots measurement; gates green).
6. `DOCS_206_01` (AGENTS.md lane convention + coverage-lane rewrite).
7. `EVIDENCE_205_206_01` (this commit: end-state coverage receipt).

## Gate receipts (all at the commits named, `make` targets)

- `make adapter-test` zero failures after every item. Lane deltas
  TAGS vs GREEN baseline EXACT: sootup 213 +108 = 321, default 1258 −108
  = 1150, large-archive 1 unchanged (COVERAGE adds 2 default cells:
  1152). Wall times: GREEN state 9:48, TAGS state 9:23, DOCS state 7:46
  — all well inside ci.yml's 15-minute adapter-tests budget.
- `make java-lint` zero findings after every item.
- `make adapter-coverage` (end state, one measurement per the issues'
  sequencing note): **PASS — "All coverage checks have been met"**,
  bundle line ratio **92.69%** (14800 covered / 15968 total lines; floor
  85.0; up from the 86.07% #75-era baseline — the instrumented sootup
  lane is now the honest measurer of the scene pipeline), wall 13:50
  against the 30-minute CI adapter-coverage job.

## Residuals (documented, not actioned here)

- **Repo-infra observation surfaced while integrating main (2026-12-09,
  after PR #214 merged mid-flight):** `E2eScenarioSuiteTest` enumerates
  `/e2e` from `target/test-classes`, and `process-test-resources` never
  deletes removed files — when a fixture is renamed upstream
  (#214 renamed `inherited-observer-decline` → `inherited-observer-base`),
  a stale copy keeps running on any uncleaned checkout with its OLD
  expectations against NEW production code (observed: stale cell failed
  against #214's restored inheritance emission; pure origin/main passed
  86/0). Fix is `rm -rf target/test-classes/e2e` — CI runs clean, but
  local/agent worktrees must know. A clean-before-resource-copy or
  orphan-detection hardening is a possible follow-up issue (owner's
  call; the suite's orphan check reads the same stale tree, so it
  cannot catch this).
- `SourceTreeZeroRootsDiagnosticTest` has mixed cells under a
  class-level tag (Z2/Z3/Z8 are non-scene): its non-scene cells'
  coverage is carried by `SceneFreeZeroRootsDiagnosticTest`'s cells now;
  a method-tag conversion is an optional follow-up candidate, recorded
  in PLAN-205-206's DOCS_206_01 note; AGENTS.md's convention note
  records the general class-tagging hazard, not this specific class.
- No other repo statements become false: the java25 lane stays
  uninstrumented; `ManualAnalysisMain` stays floor-excluded (#75).
- Zero production-behavior changes across the entire PR.
