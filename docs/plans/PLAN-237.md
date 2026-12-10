# PLAN-237 — Post-#232/#233 cleanups: walk-chain dedup (A), scanner hoist (B), check-vs-walk TOCTOU (C), sanctioned renames (D)

Issues: #237 (items A/B/C/D from the #232/#233 closeout, PR #235).
Records of record: `docs/resolutions/RESOLUTION-232-233.md`, `docs/resolutions/RESOLUTION-207.md`.

Confidence score: **0.86** (see §9).

## 1. Spike findings (grounded on main `c0f5cbc1`)

### 1.1 The walk inventory

Within ONE analyze run over a SOURCE_TREE context, up to FOUR separate
`Files.walk` traversals of the same source roots exist, each on its own
`SourceMetadataScanner` instance (walk state is per-instance, cached in
`SourceMetadataScannerState.selectEntries`):

- W1 `SootUpBaseGraphProvider:37` — base graph (one-arg and SOURCE_ARCHIVE
  paths only; runs BEFORE enrich).
- W2 `AdapterScanDiagnostics.scanDiagnostics:33` — diagnostics side.
- W3 `ProviderFactNormalizer.normalize:42-43` — conditional on
  service_loader edges.
- W4 `BoundedFrameworkModel.enrich:1107` — framework facts.

Plus the deliberately separate advisory walk
(`AdvisoryTypeLookup:53` / `AdvisoryJavacIndex:192` →
`AdvisoryDeclaredRootWalk`): different semantics (FOLLOW_LINKS, every
declared root, real-path dedup) — NOT in scope for unification beyond
item A's shared *membership chain*.

### 1.2 The check-vs-walk structure (item C's target)

`sourceTreeMissingRootDiagnostics` (AdapterScanDiagnostics:183) is a
PRE-CHECK: it probes `Files.isSymbolicLink(root)` then
`Files.isDirectory(root)` per included root independently of any walk.
`selectEntries` (SourceMetadataScannerState:335) SEPARATELY re-probes
`Files.isDirectory(root)` per root and `continue`s silently when it
fails — a root missing at walk time is skipped with no recording, and a
root missing at check time but present at walk time (or vice versa)
diverges between the diagnostic channel and the facts. The enrich-side
walks W3/W4 have no root-state visibility at all.

### 1.3 The shared-scanner seam resolves the testability problem

The #235/#207 record assumed driving the TOCTOU race needed injection
hooks. It does not: the walk of a `SourceMetadataScanner` instance runs
 lazily at first touch and is CACHED. A test that (a) constructs the
scanner, (b) forces the walk, then (c) mutates the disk, then (d)
derives the diagnostics FROM THAT SAME INSTANCE makes both race windows
deterministic single-threaded — the walk's logical time is under the
test's control.

The forcing primitive matters (plan-review round 1, finding 2): the
WALK-ONLY cache surfaces (`skippedSymbolicLinks()` and C's new
walk-outcomes accessor; `selectedEntries()` is private) cache just the
traversal; `files()` (:290-301) is the READ stage — it walks and then
reads and caches every selected file's contents, with NO per-file
containment in the default scan (the read throws `IllegalStateException`
on IO failure; containment exists only in the advisory channel,
`AdvisoryDeclaredRootWalk:293-305`). Therefore: fact-carrying cells
(TC2, TC3) force via `files()` so the walk AND contents are snapshotted;
walk-only forcing + disk mutation + any later `files()` hits the
pre-existing uncontained exception and is out of scope; TC1 may force
walk-only (a root absent at walk time contributes no entries, so no
read is attempted).
This requires the production restructure to expose exactly that shape
(one scanner, passed into the diagnostics and, for item C, W3/W4), which
is the design the issue mandates anyway.

### 1.4 Interface constraints (C)

`FrameworkModel` is PUBLIC; `SourceMetadataScanner` is package-private.
No public interface signature can carry the scanner. The pass-through
must be a package-private seam on the concrete side:
`BoundedFrameworkModel` (package-private abstract) gains a
package-private `enrich(context, graph, scanner)`; the public-interface
`enrich(context, graph)` delegates by constructing fresh (existing
`FrameworkModel` implementors — incl. inline test models in
`DynamicCertaintyGuardTest` — stay untouched and green). Test-only
models do not share the walk; documented residual (§8).

`SootUpBaseGraphProvider` is a caller-replaceable constructor argument;
its walk W1 is NOT unified. A root vanishing between W1 and the shared
walk now surfaces as the walk-derived `source_tree_missing_declared_root`
(scan-global, blocks DEFINITE) — the divergence is VISIBLE, the
fail-closed direction. Residual (§8).

## 2. Sequencing and TDD shape

Order: **A → B → C → D** (A shrinks selectEntries' diff before C adds
root-state recording inside it; B creates the constructor-site shape C
reuses; D is documentation-shaped and last).

- **A — REFACTOR_237_01.** Behavior identical (walk-filter chain
  extraction). No RED cell (AGENTS: behavior-identical refactors need
  none). Acceptance: green gates + `make java-lint` CPD shows no
  duplication between the two membership sites.
- **B — REFACTOR_237_02.** Behavior identical (scanner hoist). No RED
  cell. Behavior note (round-2 finding 5 reword): for
  BINARY_ARCHIVE/SOURCE_ARCHIVE non-SPRING runs the hoist REMOVES THE
  DEAD ALLOCATION (RESOLUTION-232-233 round-2 finding 2) — the
  instance is provably never touched today (the walk's
  IllegalStateException could never surface via `scanDiagnostics` in
  those shapes because both consumer methods return at their gates
  first), so there is no behavior change in ANY shape, only the
  allocation.
- **C — the real restructure.** RED_237_01 / GREEN_237_01 (+ REFACTOR
  and EVIDENCE). New diagnostic-free behavior change confined to the
  race windows; RED cells per §4.
- **D — REFACTOR_237_03.** Sanctioned pure renames, own commit (§6).

Gates after EVERY item: `make adapter-test` (zero failures),
`make java-lint` (zero findings). `make adapter-coverage` after C
(production-line behavior change; the new cells run UNTAGGED in the
default execution through the two-arg analyze / package-private seams so
the new lines land in the 85% floor denominator) and once on the final
HEAD. Coverage-lane placement margin (round-2 finding 6): A and B
restructure lines but the measured baseline is 0.9292 against the 0.85
floor and the CI `adapter-coverage` job runs on the PR head — a
structural-only excursion of this size cannot cross the margin, which
is why no intermediate coverage receipt is collected between A/B and C.

## 3. Items A and B (behavior identical)

### 3.1 A — one shared membership chain

Variants of record (plan-review round 2, finding 2: THREE call shapes,
not two): `AdvisoryDeclaredRootWalk.collectJavaSources` (walk + `.java`
name + descriptor exclusion + isRegularFile — used by BOTH the
FOLLOW_LINKS declared walk and `defaultScanMembership`, the third
shape) vs `SourceMetadataScannerState.selectEntries` (selection chain
isRegularFile + `.java` + `isDescriptorSource` + `includesSourceFile`).
Extract ONE package-private static helper (small final utility class,
e.g. `SourceRootWalkSupport`) parameterized by consumers so each caller
keeps its own keying/recording identity/dedup policy:

- selected-regular-`.java` non-descriptor candidate → sink consumer,
- unresolvable (dangling) `.java` → recorder consumer,
- descriptor file → recorder consumer (excluded, never silent),
- (no-follow variant) symbolic link the plain walk will not traverse →
  recorder consumer — used by selectEntries only, guarded there by its
  declared-root-path and `includesSourceFile` conjuncts (#232 decisions
  1/7, unchanged).

Behavior-identity guardrails (plan-review round 1, finding 5): the two
sites today evaluate the chain in DIFFERENT orders —
`collectJavaSources` checks descriptor FIRST, then `.java` name, then
regularity/unresolvability; `selectEntries` checks the symlink
recording FIRST, then regularity + `.java` + descriptor (silent). The
mixed-category entries diverge observably: a DANGLING
`package-info.java` symlink lands in the advisory variant's DESCRIPTOR
recorder but in selectEntries' #232 SYMLINK recorder; a dangling
non-`.java` symlink reaches the selectEntries recorder but is filtered
before exists-probing in the advisory chain. The helper is therefore
extracted as COMPOSABLE PIECES (or an order-parameterized form) and
each site keeps its exact current evaluation order — a single canonical
order would silently re-categorize mixed entries, a behavior change
with no RED cell. The CPD acceptance applies to the extracted common
pieces (no duplication REMAINS between the two membership sites; the
pre-extraction exposure was the accepted #235 residual, retired here),
not to forcing one textual chain onto both. GREEN-prep probes: the
link-to-`.java` CONTRIBUTES re-pin through both helpers, AND a dangling
descriptor-named symlink pinned to its RESPECTIVE recorder through BOTH
variants. Same stream laziness guardrail stands (no `sorted()`
reintroduction — RESOLUTION-232-233 round-1 finding 1), and descriptor
exclusion stays SILENT in the selectEntries surface and RECORDED in the
advisory surface exactly as today. PMD placement note goes in the
commit message if the GodClass boundary forces the helper's location.

Round-2 finding 2 honesty amendments: (i) the actually-identical
shared text today is the 3-line `isDescriptorSource` body (25 tokens,
below CPD's 100-token `minimumTokens` — the pre-exposure was a
REVIEW-recorded structural triplication, not a live CPD flag), and the
`.java` checks are textually DIFFERENT (`path.toString().endsWith` in
State, null-safe, vs `path.getFileName().toString().endsWith` in
AdvisoryDeclaredRootWalk, where `getFileName()` can be null for a walk
START entry). The `.java` NAME CHECK therefore stays UNSHARED — one
line per site, exact current spelling each (either unification would
be an unpinned behavior delta for one site). Extraction scope: the
walk-with-consumers structure and `isDescriptorSource` (which must
exist exactly once in main sources after A). (ii) Acceptance restated:
`make java-lint` shows no CPD duplication between the two membership
sites at the pinned 100-token threshold AND `isDescriptorSource`
exists exactly once.

### 3.2 B — hoist the shared scanner construction

`scanDiagnostics` constructs `new SourceMetadataScanner(context)`
unconditionally. Gate becomes (in the adapted shape C then reuses):

- construct when `inputMode() == SOURCE_TREE` (walk-based codes and —
  after C — walk-derived missing-root state), or when
  `framework() == SPRING_BOOT` (the spring-data pass — SPRING-run
  behavior stays byte-identical per the issue's "non-SPRING runs" scope);
- otherwise pass no scanner; `sourceTreeWalkDiagnostics` and
  `sourceTreeMissingRootDiagnostics` are already SOURCE_TREE-gated and
  never touch it, `springDataDiagnostics` is SPRING_BOOT-gated.

Blast radius: none observable — the constructor is a verified lazy
no-op and no method is invoked on the never-touched instance.

## 4. Item C — single walk feeding every root-state consumer

### 4.1 Production design (GREEN shape)

1. **Walk-recorded root state.** `selectEntries` records, per included
   root RECORD (the loop variable of the most-specific-first root loop
   — plan-review round 1, finding 1), the outcome of its own traversal
   gate — mirroring the #207 pre-check predicate exactly:
   `Files.isSymbolicLink(root)` → SYMLINKED (no walk attempted, same
   probe-verified no-follow shape), `!Files.isDirectory(root)` →
   MISSING, else walked. This REPLACES the silent `continue`. Keying
   per RECORD (not per declaredPath) preserves the current per-record
   probing exactly: two buildable root records sharing a declaredPath
   but backed by different disk paths each get their own outcome, and
   the downstream #207 derivation emits per record, leaving
   `SemanticCallFacts`' (code, path, detail) canonical collapse as the
   only dedup — #207 decision 9 unchanged. A declaredPath-keyed or
   first-outcome-wins map would MASK a missing twin of a duplicate
   declaration (false clean — the primary bug class) and shrink the
   fire set outside the race windows. New package-private accessor on
   the scanner/state carries the per-record outcomes (an insertion-
   ordered list of root-record/outcome pairs).
2. **Walk-derived missing-root diagnostics.** A new package-private
   `AdapterScanDiagnostics.scanDiagnostics(context, scanner)` derives
   the #207 codes (both detail variants) and the #233 all-present
   conjunct from the walk-recorded state; the context-only entry point
   constructs a fresh scanner and delegates (all existing tests'
   behavior preserved). The pre-check method and its separate disk
   probes are DELETED — one walk, one truth — while the deleted method's
   EXACT GATE CONJUNCTS are retained verbatim on the derivation
   (plan-review round 2, finding 1): the #207 derivation keeps
   `inputMode() == SOURCE_TREE` (SOURCE_ARCHIVE/BINARY_ARCHIVE roots
   must never feed the source-tree codes even when a shared scanner
   HAS walked extracted roots — e.g. the SOURCE_ARCHIVE+SPRING_BOOT
   shape where the spring pass walks), and the #233 evaluation keeps
   `sourceTreeWalkDiagnostics`' SOURCE_TREE + non-empty-included-set
   conjuncts. The C commit's blast-radius statement says "mode
   conjuncts retained".
3. **One walk per enrich run.** `JavaAnalysisAdapter.enrich` constructs
   the scanner once under item B's gate and passes it to
   `AdapterScanDiagnostics`, `ProviderFactNormalizer.normalize` (new
   package-private overload; the existing overloads keep constructing
   for their current callers), and `BoundedFrameworkModel` via a new
   package-private `enrich(context, graph, scanner)` (public-interface
   method delegates with a fresh construction; non-BoundedFrameworkModel
   test models keep the current fresh-scan path, documented §8).
   Dispatch mechanics (plan-review round 1, finding 6):
   `selectedModel instanceof BoundedFrameworkModel bounded` → the
   package-private scanner overload; otherwise the public-interface
   `enrich(context, graph)` (fresh construction inside the implementor).
   The new normalize overload takes the shared scanner NULLABLY and
   keeps the existing `diagnostics` parameter (the adapter threads it
   today, `JavaAnalysisAdapter:166-167` — round-2 finding 4): under
   the B gate a BINARY_ARCHIVE two-arg run with caller-supplied
   service_loader edges gets a null shared scanner (SOURCE_TREE and
   SPRING_BOOT are the constructing arms), and the null arm falls back
   to EXACTLY today's conditional construct
   (`hasServiceLoaderEdges ? new SourceMetadataScanner(context) : null`,
   `ProviderFactNormalizer:40-43`) — W3 behavior identical in every
   non-SOURCE_TREE shape. The new `BoundedFrameworkModel`
   package-private scanner overload retains the public method's
   `context.framework() != framework` illegal-argument guard
   (`BoundedFrameworkModel:1103-1106`) verbatim.

No new diagnostic CODES: `source_tree_missing_declared_root`,
`source_tree_empty_source_scan`, `source_tree_unwalked_symbolic_link`,
`source_tree_zero_included_source_roots` remain code-disjoint and the
only codes on the channel; emission order stays unobservable
(`SemanticCallFacts` canonical sort-then-distinct on code/path/detail).

### 4.2 Behavior changes (confined to the race windows) — decisions of record

- D-C1 (the TOCTOU fix): a root MISSING at walk time fires the #207
  diagnostic from walk truth even if it was PRESENT at an earlier
  pre-check (or appears later). Previously silent in the
  check-clean/walk-skip window.
- D-C2 (over-report honesty): a root PRESENT at walk time no longer
  fires #207 if it vanishes before the (old) check instant. The walk
  snapshot is the scan's input-inventory truth: the root's entries were
  selected and — once `files()` runs — read and emitted; the old fire
  asserted "its sources are excluded from the scan", which the shared
  walk falsifies. A later read-stage failure is a loud, unchanged,
  uncontained `IllegalStateException` (visible, fail-closed — NOT
  "contained"; see §4.4). The FAIL direction is preserved (real
  walk-time missing roots fire; the fire set is exactly the walk
  truth), and consumer-visible divergence between diagnostics and
  facts disappears.
- D-C3: mid-run divergence between W2/W3/W4 is eliminated by the shared
  instance; W1 → shared-walk divergence becomes scan-globally VISIBLE
  (fail-closed), never silent.

Blast radius statement (goes in every C commit message): the #207 and
#233 codes remain scan-global, blocking DEFINITE promotion for the whole
scan via `ServiceLoaderDescriptorScanner.isUnique`; no new codes; on
unmutated disks the fire set is UNCHANGED (the per-record walk truth
equals the per-record pre-check truth, duplicate-declaration collapse
included via D9); the fire set changes only inside the two race
windows, in the directions above.

### 4.3 RED cells (deterministic, no injection hooks — new test class)

New class `SourceTreeWalkTimingDiagnosticTest` (unpaired with any
scene; two-arg `analyze(context, AnalysisGraph.empty())` and
package-private seams; runs UNTAGGED in the default execution for
JaCoCo). Forcing primitives: TC1 forces walk-only via `skippedSymbolicLinks()`
 (the test-reachable walk-only surfaces are `skippedSymbolicLinks()`
 and C's new walk-outcomes accessor — `selectedEntries()` is private;
 round-2 finding 3; a root absent at walk time
contributes no entries, so no read is attempted); TC2/TC3 force via
`files()` (walk AND content snapshot — §1.3). RED contains a
behavior-neutral compile stub per AGENTS (the new overloads/accessor
returning empty/pre-check-shaped values), so the cells compile and fail
for the right reason.

- **TC1 (check-vs-walk vanish, the #207 D6 residual):** context with an
  included root ABSENT on disk; force the shared walk first
  (walk-only); CREATE the root directory; then
  `scanDiagnostics(context, scanner)` MUST fire
  `source_tree_missing_declared_root` (walk truth). Old code: the
  pre-check sees the directory and stays silent while the walked facts
  excluded it — FAILED observable at RED.
- **TC2 (over-report direction, D-C2):** twin context, root PRESENT at
  a `files()`-forced walk (its `.java` selected and read); DELETE the
  root; then `scanDiagnostics(context, scanner)` must NOT fire #207
  (the shared walk is the run's truth). Old code fires with a
  falsified detail — FAILED observable at RED. Control twin (root
  missing at BOTH instants) still fires — GREEN at RED, the pin against
  over-correcting.
- **TC3 (two-walk divergence at the enrich seams):** service_loader
  fixture; force the shared walk+read via `files()`; delete the
  provider root; then `ProviderFactNormalizer.normalize(..., scanner)`
  and `BoundedFrameworkModel` enrich-with-scanner — the provider facts
  from the walked root persist. The construct-fresh overloads drop
  them silently — FAILED observable at RED via the fresh-path control
  assertion.
- **TC4 (control, GREEN at RED):** no mutation — the context-only
  `scanDiagnostics(context)` behaves exactly as the #207 R-cells pin
  (delegate shape pins existing consumers).
- **TC5 (#233 conjunct):** plain arm (forced walk over all-present
  empty roots, no mutation) — CONTROL, GREEN at RED. Interplay arm:
  root PRESENT during a zero-selection walk (all-present conjunct
  captured as TRUE from walk state), then DELETE it — the
  `source_tree_empty_source_scan` predicate must still evaluate from
  WALK state, and #207 must NOT fire for the vanished root — FAILED
  observable at RED.
- **TC6 (duplicate-declaration keying pin, CONTROL, GREEN at RED —
  plan-review round 1, finding 1):** two included root records, SAME
  declaredPath, different disk paths, one missing one present — the
  missing record fires exactly once (per-record outcomes; the
  canonical (code, path, detail) collapse applies only at the facts
  boundary). Guards the BLOCKER keying: a declaredPath-keyed map fails
  this cell.
- **TC7 (null-shared-scanner control, GREEN at RED — plan-review round
  1, finding 6):** BINARY_ARCHIVE two-arg run with caller-supplied
  service_loader edges — the normalize overload's null arm constructs
  fresh and the facts are identical to today.
- **TC8 (mode-conjunct control, GREEN at RED — plan-review round 2,
  finding 1):** SOURCE_ARCHIVE + SPRING_BOOT run through the shared
  path — the spring pass walks the extracted roots, yet NEITHER
  #207 nor #233 fires from the walked scanner (the source-tree codes'
  mode conjuncts are retained on the derivation).

Per-arm RED receipt (for the EVIDENCE commit), per plan-review round 1
finding 4:

| Cell | RED expectation |
|------|-----------------|
| TC1  | FAIL for the right reason |
| TC2 main arm | FAIL for the right reason |
| TC2 control twin | GREEN |
| TC3 | FAIL (fresh-path control) |
| TC4 | GREEN (control) |
| TC5 plain arm | GREEN (control) |
| TC5 interplay arm | FAIL for the right reason |
| TC6 | GREEN (control) |
| TC7 | GREEN (control) |
| TC8 | GREEN (control) |

### 4.4 Explicitly NOT tested (honest residuals)

- Vanishes between the walk snapshot and the first read — root-level
  AND file-level — remain possible (plan-review round 1, finding 3):
  post-C `scanDiagnostics` still consumes only walk-state surfaces
  (`skippedSymbolicLinks`, selection emptiness, walk outcomes), so a
  root or file vanishing between the walk and the first `files()` call
  (inside normalize/enrich) hits the read stage's UNCONTAINED
  `IllegalStateException` ("cannot read Java source",
  `SourceMetadataScannerTextLayer02:90-96`) — a loud scan failure:
  visible and fail-closed, but not covered by TC1-TC3/TC5 (which
  `files()`-force up front), and NOT "containment" (per-file read
  containment exists only in the advisory channel,
  `AdvisoryDeclaredRootWalk:293-305`). Unchanged behavior, out of
  scope; the honest D-C2 justification is walk-snapshot semantics
  (§4.2), not facts-already-emitted.
- W1 (`SootUpBaseGraphProvider`) internal walks — caller-replaceable
  provider; its divergence is made visible by D-C3, not restructured.
- Advisory-channel walk timing — different walk semantics by design
  (#71); its missing-root rows are advisory-local, and its per-file
  read containment is its own contract.
- True-concurrency races — not needed: the lazy-cached walk makes both
  single-threaded orderings (walk-first and check-first) the exhaustive
  cells; untestable only in the sense that production interleavings
  reduce to these cells.

## 5. Item D — sanctioned renames (owner sanction: this issue)

Pure renames, zero assertion changes, zero other-line edits:

- `SourceTreeMissingRootDiagnosticTest`
  `r15TransposeScopeControlFiresNeitherDiagnostic` →
  `r15TransposeScopeControlFiresNeitherMissingRootNorZeroRootsDiagnostic`
  (the cell legitimately fires `source_tree_empty_source_scan` since
  #233 — the name documents the two codes it pins ABSENT).
- `SourceTreeZeroRootsDiagnosticTest`
  `z6MatchingRootAmongDeclaredRootsEmitsNothing` →
  `z6MatchingRootAmongDeclaredRootsEmitsNoZeroRootsDiagnostic`
  (since #207 the context legitimately emits the MISSING-root code —
  RESOLUTION-207 decision 7; the name documents the one code it pins
  ABSENT).

Placement decision: **own REFACTOR commit, separate from C** — both
names document the #207/#233 lanes as merged on main, not C's
single-walk lane; folding them into C would mislabel their rationale
and entangle a sanctioned rename with a behavior change.

Sanction-scope note (plan-review round 1, finding 7): the Z6 cell's
javadoc ("a matching root among the declared set means no diagnostic")
is FALSE on main today (#207 fires in its context) — but this issue's
sanction is "pure renames, no assertion changes" and does not cover
javadoc lines. The stale javadoc is recorded as a §8 residual and a
follow-up candidate for the next sanctioned doc/test pass; item D
edits the two method names only.

## 6. Review protocol

- Plan-review adversarial subagent (read-only; STRICTLY forbidden from
  running Maven/Make/java/javac or ANY build in this worktree — the
  #235 incident of record; source claims via engram/Serena tools only,
  shell grep blocked in this repo) → fold findings → loop until no new
  addressable findings.
- Implement per §2; gates after every item.
- Post-implementation adversarial review loops with a FRESH reviewer
  each time, grounded via engram, until a round produces no new
  addressable findings.
- PR: `Closes #237`; post `@coderabbitai full review`; pr wait armed;
  CodeRabbit quota (org fair-usage) handled with patience + retry on
  reset, surfaced to the user if it stays blocked.
- Rebase monitor: fetch origin/main at every gate boundary; rebase and
  re-run gates if main moved (this repo moves fast — #235 was rebased
  twice).

## 7. Commit plan

PLAN_237_01 (this document) → REVIEW_237_plan_NN (dispositions) →
REFACTOR_237_01 (A) → REFACTOR_237_02 (B) → RED_237_01 / GREEN_237_01
(C, blast-radius statements in both) → REFACTOR_237_03 (D) →
REVIEW_237_impl_NN (dispositions, gates re-run) → EVIDENCE_237_01 +
RESOLUTION-237 (gates, coverage receipt, decisions of record).
Documentation commits (plan/resolution/evidence) land as ordinary
commits.

## 8. Residuals register (to carry into RESOLUTION-237)

- W1 walk not unified (caller-replaceable provider; visibility via D-C3).
- Custom `FrameworkModel` test implementations keep a fresh walk.
- Root- and file-level walk-to-read races unchanged (§4.4; the read
  stage throws loudly — visible, fail-closed — not contained outside
  the advisory channel).
- Advisory-channel walk semantics untouched (item A unifies only the
  membership chain pieces, not the walk policy).
- The `source_tree_empty_source_scan` and `source_tree_unwalked_symbolic_link`
  detail strings remain compiled consumer contract (RESOLUTION-232-233
  round-2 finding 4) — C must not touch them.
- The Z6 javadoc line (`SourceTreeZeroRootsDiagnosticTest.java:205`)
  still asserts the pre-#207 "no diagnostic" claim — false on main;
  outside this issue's rename-only sanction, follow-up candidate.

## 9. Confidence score: 0.86

- High-confidence: A, B, D (behavior-identical, reviewed-and-accepted
  findings from #235/#207; acceptance gates mechanical).
- C: the design is owner-endorsed in the issue text; the spike found a
  deterministic RED mechanism (cached-walk timing) that the #207/#235
  records assumed impossible, which removes the largest honesty risk.
  Plan-review round 1 (7 findings, all folded): finding 1's BLOCKER
  keying defect is closed by per-record outcomes + the TC6 pin; the
  §9(c) D-C2-misread risk materialized as findings 2/3 in the
  JUSTIFICATION text (walk-snapshot semantics, loud uncontained read
  failure) and is edited, direction unchanged. Residual risk
  concentrates in: (a) `FrameworkModel` public-interface ripple —
  mitigated by the delegating package-private seam with spelled-out
  instanceof dispatch; (b) subtle filter-order regressions in A's
  extraction — guarded by the order-parameterized helper requirement
  and the two GREEN-prep probes; (c) implementation drift from the
  tabulated RED receipt — guarded by the EVIDENCE-gate discipline. No
  confidence-deflating unknowns remain in the walk/scanner classes
  themselves after the spike and round-1 review.
