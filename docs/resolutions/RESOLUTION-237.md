# RESOLUTION-237 — Post-#232/#233 cleanups: walk-chain dedup (A), scanner hoist (B), check-vs-walk TOCTOU single-walk restructure (C), sanctioned renames (D)

Issue: #237 (items A/B/C/D from the #232/#233 closeout, PR #235).
Plan: `docs/plans/PLAN-237.md` (plan-review rounds 1-2, findings folded).
Branch: `issue-237-cleanups`, rebased onto main `1338f616` (#236) after
the item-C gates; all gates re-run on the rebased HEAD.

## What changed

### A — one shared source-walk seam (REFACTOR_237_01, behavior identical)

New package-private `SourceRootWalkSupport`: `walkTree` (the lazy
stream-open/no-buffer policy: no `sorted()`, walk-open `IOException` and
consumption-time `UncheckedIOException` both propagate to callers whose
containment policies are unchanged) and `isDescriptorSource` — now
existing exactly once in main sources. `SourceMetadataScannerState.
selectEntries` and `AdvisoryDeclaredRootWalk.collectJavaSources` (both
of its call shapes: the FOLLOW_LINKS declared walk and
`defaultScanMembership`) delegate to it.

Deliberately NOT shared (plan round-2 finding 2): the per-site filter
evaluATION ORDER (advisory: descriptor first, then `.java`, then
regularity; default scan: the #232 symlink recording first) — one
canonical order would re-categorize mixed entries such as a dangling
`package-info.java` symlink (advisory: descriptor recording; default
scan: the #232 link recording) — and the `.java` name-check spelling
(State's null-safe `path.toString().endsWith` vs the advisory walk's
`getFileName()`-based form). Acceptance held: `make java-lint` reports
no CPD duplication between the membership sites at the pinned 100-token
threshold, and `isDescriptorSource` exists once; the extraction resolved
one baseline PMD finding. Behavior parity was probed (ephemeral scratch
probe, run green pre-change via `git stash` and post-change): a
`.java`-named link to a regular file CONTRIBUTES through both variants;
a dangling `package-info.java` symlink lands in each variant's OWN
recorder.

### B — scanner hoist (REFACTOR_237_02, behavior identical)

`AdapterScanDiagnostics.scanDiagnostics` constructed a
`SourceMetadataScanner` unconditionally; the constructor is a verified
lazy no-op and BINARY_ARCHIVE/SOURCE_ARCHIVE non-SPRING runs provably
never touch the instance (both consumers gate first), so the hoist
removes the dead allocation with zero behavior change. The gate —
SOURCE_TREE (unset reads as SOURCE_TREE) or SPRING_BOOT — became the
item-C construction gate. Post-review (round 1, finding 1) the
predicate is stated ONCE as `AdapterScanDiagnostics.needsScanner`,
cited by both the adapter and the null-fallback inside
`scanDiagnostics(context, sharedScanner)` (REFACTOR_237_04).

### C — one walk, one truth (RED_237_01 / GREEN_237_01)

The RESOLUTION-207 decision-6 / RESOLUTION-232-233 TOCTOU residual is
closed:

1. `selectEntries` records per-root RECORD outcomes
   (`RootWalkOutcome`: SYMBOLIC_LINK / NOT_PRESENT / WALKED), probe
   order mirroring the deleted pre-check exactly (symlink first,
   PMD CognitiveComplexity placement: classification lives in the
   private `rootWalkState` helper). The silent `!isDirectory`
   `continue` is visible through `walkRootOutcomes()`. Keying is per
   RECORD, not per declaredPath (the plan-review round-1 BLOCKER): a
   duplicate declaration backed by a missing path keeps its own fire;
   `SemanticCallFacts`' (code, path, detail) canonical collapse (#207
   D9) stays the only dedup. `rootsBySpecificity` is a pure stable
   sort of the same record multiset the pre-check iterated, so the
   fire set on unmutated disks is IDENTICAL (implementation-review
   round 1 verified set identity and the symlink-root recording
   parity).
2. `AdapterScanDiagnostics` derives the #207 codes (both detail
   strings verbatim — compiled consumer contract) and the #233
   all-present conjunct from the shared walk's outcomes; the pre-check
   method with its independent disk probes is deleted. The deleted
   pre-check's mode conjuncts are retained verbatim (SOURCE_ARCHIVE/
   BINARY_ARCHIVE never feed the source-tree codes even when the
   shared scanner HAS walked extracted roots — the
   SOURCE_ARCHIVE+SPRING_BOOT shape, pinned by TC8).
3. `JavaAnalysisAdapter.enrich` constructs ONE shared scanner under
   the gate and threads it to `AdapterScanDiagnostics`, the
   `ProviderFactNormalizer.normalize` 5-arg overload (null arm =
   exactly the pre-#237 conditional construct) and the
   `BoundedFrameworkModel` package-private `enrich(context, graph,
   scanner)` seam (instanceof dispatch; custom `FrameworkModel`
   implementors keep fresh construction; framework guard retained).

The RED mechanism (the plan's key finding, absent from the #207/#235
records): the lazily-cached per-instance walk makes both single-threaded
race orderings deterministic — force the shared walk (walk-only via
`skippedSymbolicLinks()`, walk+read via `files()`), mutate the disk,
derive from the SAME instance. No threads, no injection hooks.
`SourceTreeWalkTimingDiagnosticTest`: TC1 (root absent at walk, created
before the old check — fires from walk truth), TC2 (+control) (root in
the walk+read snapshot, deleted before the old check — no fire; the old
fire asserted a falsified "sources excluded"), TC3a/TC3b (+controls)
(the normalize and model-enrich seams read the shared snapshot — the
fresh-path control pins the divergence observable), TC4 control, TC5
(+control) (the #233 all-present conjunct reads walk state), TC6 control
(the duplicate-declaredPath keying guard), TC7 control (BINARY two-arg
null-scanner fallback), TC8 (SOURCE_ARCHIVE+SPRING mode-conjunct
control, one scene cell, `@Tag("sootup")` per the AGENTS lane
convention — the single deliberate deviation from the all-untagged
framing). RED receipt: the 5 design cells fail for the right reason
against the behavior-neutral stubs, 7 controls green; GREEN 12/12;
RED was RE-VERIFIED with the final fixtures (two TC3a sharpenings:
the real statement line and the lexically bound
load→findFirst→ifPresent shape) via `git stash`.

Behavior changes are confined to the two race windows (PLAN-237 §4.2
decisions of record D-C1/D-C2), both fail-visible: walk-time missing
roots fire regardless of an earlier/later disk state; post-walk
vanishes no longer fire a falsified exclusion detail, and the
diagnostics channel and the facts read one snapshot (W2/W3/W4
divergence eliminated; W1 `SootUpBaseGraphProvider` keeps its own
caller-replaceable walk, and a root vanishing between W1 and the shared
walk now surfaces as the scan-global #207 diagnostic —
fail-closed, never silent).

### D — sanctioned renames (REFACTOR_237_03, pure renames)

Issue #237 is the owner sanction. Exactly two signature lines changed,
zero assertion changes:
`SourceTreeMissingRootDiagnosticTest.r15TransposeScopeControlFiresNeitherDiagnostic`
→ `...FiresNeitherMissingRootNorZeroRootsDiagnostic` (#233 legitimately
fires in its context; the cell pins #207/#154 absent), and
`SourceTreeZeroRootsDiagnosticTest.z6MatchingRootAmongDeclaredRootsEmitsNothing`
→ `...EmitsNoZeroRootsDiagnostic` (#207 legitimately fires there; the
cell pins the zero-roots code absent, RESOLUTION-207 decision 7). Own
commit, separate from item C — they document the merged #207/#233
lanes. The rebase onto #236 kept the new z6 name and its #236 method
`@Tag("sootup")` coherent.

## Implementation review (post-EVIDENCE-adjacent rounds)

Round 1 (fresh adversarial engram-grounded full review, read-only, no
builds): ZERO BLOCKER/MAJOR/MEDIUM. Five LOW:

1. Mirror-gate duplication (adapter vs the null-fallback gate) — FOLDED
   as REFACTOR_237_04: the predicate is `AdapterScanDiagnostics.
   needsScanner`, stated once and cited from both sites; behavior
   identical under green tests.
2. The stale Z6 javadoc sits three lines above the corrected name —
   ACCEPTED: outside this issue's rename-only sanction; RESIDUAL,
   first in line for the next sanctioned doc/test pass.
3. PLAN-237's pre-change line cites drifted after the rework — noted
   here; historical plan documents are not rewriting history.
4. A third root-skip walk shape exists at `JavacSourceSymbolIndex`
   (:444-450) with different membership semantics (no descriptor/symlink
   recording) — RESIDUAL: next de-dup candidate, explicitly out of
   #237 scope.
5. Transient one-line formatting squash in the RED commit's stub
   insertion, fully rewritten by GREEN — no action.

Round 2 (fresh adversarial engram-grounded full review of the final
tree, read-only, no builds): ZERO BLOCKER/MAJOR/MEDIUM; three LOW
folded and one observation recorded:

1. Incident-note disposition quality — the first post-rebase coverage
   failure was labeled "transient contamination" without evidence;
   rewritten to "root cause not established; final HEAD independently
   measured PASS".
2. TC6 pinned only one masking order of the keying defect class —
   FOLDED as the TC6 twin cell (missing record's backing path DEEPER
   than the present one, walking FIRST): an overwrite/last-wins
   declaredPath-keyed map would read clean through original TC6 but
   not through the twin; per-record outcomes fire once in both.
3. Evidence log pointed at volatile /tmp paths — FOLDED: the
   load-bearing per-cell receipts are now in the committed log.
4. Observation, no action: the package-private seams trust that a
   non-null shared scanner was built from the SAME context; each has
   exactly one production call site (the adapter), so no cross-context
   path exists today — contract noted for any future caller.

Round 3 (convergence round, fresh reviewer): ZERO BLOCKER/MAJOR/MEDIUM;
ONE LOW folded (REVIEW_237_impl_03): the evidence log ended at the
REFACTOR_237_04 gates and RESOLUTION still labeled b0453679 the "final
HEAD" while the branch tip is bf92f271 — the twin-commit gate receipts
are now appended to the committed log and the final-state labels
re-pointed (production lines last moved at b0453679, whose coverage
receipt remains the production measurement). Everything else verified
clean: the needsScanner fold, the TC6 twin's javadoc claims, the full
test sweep (no dead weight, no flake vectors), the production seams,
and every cited hash and receipt line-number against the actual
history.

## Residuals

- W1 (`SootUpBaseGraphProvider`) walk not unified (caller-replaceable
  provider; a mid-run vanish after W1 surfaces as the scan-global #207
  diagnostic — visible, fail-closed, not restructured).
- Custom `FrameworkModel` test implementations keep a fresh walk.
- Root- and file-level vanishes between the walk snapshot and the first
  read remain possible; the default scan's read stage throws a loud,
  uncontained `IllegalStateException` (containment is advisory-channel
  only) — visible fail-closed behavior, unchanged.
- The Z6 javadoc line (`SourceTreeZeroRootsDiagnosticTest:211`) still
  asserts the false pre-#207 claim (review round 1, finding 2).
- `JavacSourceSymbolIndex`'s root-skip walk (review round 1, finding 4).
- Detail strings `source_tree_empty_source_scan` /
  `source_tree_unwalked_symbolic_link` / both #207 variants remain
  compiled consumer contract — untouched, verbatim.

## Evidence

- RED `883e68d8`: 5 cells failing for the right reason, 7 controls
  green, TC8 deferred to the sootup lane (receipt in the commit
  message, method-by-method verified by review round 1).
- GREEN `b4e52f49`: single-walk restructure, 12/12 cells green.
- Gates per item (A, B, C, D): `make adapter-test` ZERO failures and
  `make java-lint` PASS (0 new PMD findings, 0 new CPD duplications) at
  every HEAD.
- Post-rebase (main `1338f616`, #236) full re-run: `make adapter-test`
  ZERO failures (default 1341 [1 pre-existing skip], large-archive 1,
  sootup 320); `make java-lint` PASS.
- Final branch state (HEAD of this work, post review folds):
  `make adapter-test` ZERO failures (default 1342 — the TC6 twin adds
  one cell, large-archive 1, sootup 320) and `make java-lint` PASS;
  production lines last moved at `b0453679`, whose
  `make adapter-coverage` receipt ("All coverage checks have been met",
  floor 0.85) remains the production measurement for the tip.
- Full receipts: `docs/evidence/issue-237-gates.log`.
- Coverage incident note: the FIRST post-rebase `adapter-coverage` run
  FAILED at bundle 0.79 with class-id mismatch warnings on classes the
  diff does not touch; both test legs of that run were green (1341/1/320
  and java25 14). Disposition: ROOT CAUSE NOT ESTABLISHED — the receipts
  on file do not include the digest output or the mismatch inventory, so
  no contamination hypothesis is recorded as fact; what IS established
  is that the final HEAD independently measured PASS (alone re-run,
  "All coverage checks have been met", zero mismatch warnings, receipt
  below), and the failing run was a one-off never reproduced since.
  Recorded here in full rather than buried (the #235 incident
  discipline).
