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

- W1 `SootUpBaseGraphProvider:36` — base graph (one-arg and SOURCE_ARCHIVE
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
scanner, (b) forces the walk by reading any walk-derived surface
(`files()`), then (c) mutates the disk, then (d) derives the diagnostics
FROM THAT SAME INSTANCE makes both race windows deterministic
single-threaded — the walk's logical time is under the test's control.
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
  cell. Documented behavior note: for BINARY_ARCHIVE/SOURCE_ARCHIVE
  non-SPRING runs this also stops the (accepted, never load-bearing)
  possibility of the walk's IllegalStateException surfacing via
  `scanDiagnostics` — actual behavior returns to pre-#235 identity.
- **C — the real restructure.** RED_237_01 / GREEN_237_01 (+ REFACTOR
  and EVIDENCE). New diagnostic-free behavior change confined to the
  race windows; RED cells per §4.
- **D — REFACTOR_237_03.** Sanctioned pure renames, own commit (§6).

Gates after EVERY item: `make adapter-test` (zero failures),
`make java-lint` (zero findings). `make adapter-coverage` after C
(production-line behavior change; the new cells run UNTAGGED in the
default execution through the two-arg analyze / package-private seams so
the new lines land in the 85% floor denominator) and once on the final
HEAD.

## 3. Items A and B (behavior identical)

### 3.1 A — one shared membership chain

Third textual variant of record:
`AdvisoryDeclaredRootWalk.collectJavaSources` (walk + `.java` name +
descriptor exclusion + isRegularFile) vs
`SourceMetadataScannerState.selectEntries` (selection chain
isRegularFile + `.java` + `isDescriptorSource` +
`includesSourceFile`). Extract ONE package-private static helper (small
final utility class, e.g. `SourceRootWalkSupport`) parameterized by
consumers so each caller keeps its own keying/recording
identity/dedup policy:

- selected-regular-`.java` non-descriptor candidate → sink consumer,
- unresolvable (dangling) `.java` → recorder consumer,
- descriptor file → recorder consumer (excluded, never silent),
- (no-follow variant) symbolic link the plain walk will not traverse →
  recorder consumer — used by selectEntries only, guarded there by its
  declared-root-path and `includesSourceFile` conjuncts (#232 decisions
  1/7, unchanged).

Behavior-identity guardrails: same filter evaluation ORDER per site
(`Files.isRegularFile` follows links — probe #1 in GREEN prep re-pins a
link-to-`.java` CONTRIBUTES through both helpers), same stream
laziness (no `sorted()` reintroduction — RESOLUTION-232-233 round-1
finding 1), descriptor exclusion stays SILENT in the selectEntries
consumer surface and RECORDED in the advisory surface exactly as today.
Acceptance is CPD: `make java-lint` reports no new duplication between
the membership sites (the pre-extraction CPD exposure was the accepted
#235 residual; this item retires it). PMD placement note goes in the
commit message if the GodClass boundary forces the helper's location.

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
   root, the outcome of its own traversal gate — mirroring the #207
   pre-check predicate exactly: `Files.isSymbolicLink(root)` →
   SYMLINKED (no walk attempted, same probe-verified no-follow shape),
   `!Files.isDirectory(root)` → MISSING, else walked. This REPLACES the
   silent `continue`. New package-private accessor on the scanner/state
   (e.g. `walkRootOutcomes()` keyed by declaredPath). Duplicate
   declaredPaths collapse as the walk's first-outcome-wins
   (most-specific-first) — consistent with the #207 D9 canonical
   distinct() rendering.
2. **Walk-derived missing-root diagnostics.** A new package-private
   `AdapterScanDiagnostics.scanDiagnostics(context, scanner)` derives
   the #207 codes (both detail variants) and the #233
   all-present conjunct from the walk-recorded state; the public-shaped
   context-only entry point constructs a fresh scanner and delegates
   (all existing tests' behavior preserved). The pre-check method and
   its separate disk probes are DELETED — one walk, one truth.
3. **One walk per enrich run.** `JavaAnalysisAdapter.enrich` constructs
   the scanner once under item B's gate and passes it to
   `AdapterScanDiagnostics`, `ProviderFactNormalizer.normalize` (new
   package-private overload; the existing overloads keep constructing
   for their current callers), and `BoundedFrameworkModel` via a new
   package-private `enrich(context, graph, scanner)` (public-interface
   method delegates with a fresh construction; non-BoundedFrameworkModel
   test models keep the current fresh-scan path, documented §8).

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
- D-C2 (over-report honesty): a root PRESENT at walk time — its sources
  walked, read, and emitted into the facts — no longer fires #207 if it
  vanishes before the (old) check instant. The old fire asserted "its
  sources are excluded from the scan", which the facts falsified. The
  FAIL direction is preserved (real missing roots fire; the fire set is
  exactly the walk truth), and consumer-visible divergence between
  diagnostics and facts disappears.
- D-C3: mid-run divergence between W2/W3/W4 is eliminated by the shared
  instance; W1 → shared-walk divergence becomes scan-globally VISIBLE
  (fail-closed), never silent.

Blast radius statement (goes in every C commit message): the #207 and
#233 codes remain scan-global, blocking DEFINITE promotion for the whole
scan via `ServiceLoaderDescriptorScanner.isUnique`; no new codes; the
fire set changes only inside the two race windows, in the directions
above.

### 4.3 RED cells (deterministic, no injection hooks — new test class)

New class `SourceTreeWalkTimingDiagnosticTest` (unpaired with any scene;
two-arg `analyze(context, AnalysisGraph.empty())` and package-private
seams; runs UNTAGGED in the default execution for JaCoCo). RED contains
a behavior-neutral compile stub per AGENTS (the new overloads/accessor
returning empty/pre-check-shaped values), so the cells compile and FAIL
for the right reason:

- **TC1 (check-vs-walk vanish, the #207 D6 residual):** context with an
  included root ABSENT on disk; force the shared walk first
  (`scanner.files()` — walk records MISSING); CREATE the root directory;
  then `scanDiagnostics(context, scanner)` MUST fire
  `source_tree_missing_declared_root` (walk truth). Old code: the
  pre-check sees the directory and stays silent while the walked facts
  excluded it — FAILED observable at RED.
- **TC2 (over-report direction, D-C2):** twin context, root PRESENT at
  the forced walk (its `.java` selected); DELETE the root; then
  `scanDiagnostics(context, scanner)` must NOT fire #207 (the facts
  keep the root's contribution — same walk). Old code fires with a
  falsified detail — FAILED observable at RED. Control twin: a root
  missing at BOTH instants still fires (stays green even at RED, pin
  against over-correcting).
- **TC3 (two-walk divergence at the enrich seams):** service_loader
  fixture; force the shared walk; delete the provider root; then
  `ProviderFactNormalizer.normalize(..., scanner)` and
  `BoundedFrameworkModel` enrich-with-scanner — the provider facts from
  the walked root persist (the walk is the run's truth). The
  construct-fresh overloads drop them silently — FAILED observable at
  RED via the fresh-path control assertion.
- **TC4 (control, green at RED):** no mutation — the context-only
  `scanDiagnostics(context)` behaves exactly as the #207 R-cells pin
  (delegate shape pins existing consumers).
- **TC5 (#233 conjunct):** forced walk over all-present roots selecting
  zero files still fires `source_tree_empty_source_scan` through the
  shared path; the all-present conjunct now reads walk state (TC1/TC2
  interplay: a vanished-after-walk root keeps all-present TRUE from
  walk truth — pinned).

### 4.4 Explicitly NOT tested (honest residuals)

- File-level (non-root) vanishes between walk and the read stage — the
  read stage's own failure containment (unchanged; per-file advisory
  visibility only).
- W1 (`SootUpBaseGraphProvider`) internal skips — caller-replaceable
  provider; its divergence is made visible by D-C3, not restructured.
- Advisory-channel walk timing — different walk semantics by design
  (#71); its missing-root rows are advisory-local.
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
- File-level walk-to-read races unchanged.
- Advisory-channel walk semantics untouched (item A unifies only the
  membership chain, not the walk policy).
- The `source_tree_empty_source_scan` and `source_tree_unwalked_symbolic_link`
  detail strings remain compiled consumer contract (RESOLUTION-232-233
  round-2 finding 4) — C must not touch them.

## 9. Confidence score: 0.86

- High-confidence: A, B, D (behavior-identical, reviewed-and-accepted
  findings from #235/#207; acceptance gates mechanical).
- C: the design is owner-endorsed in the issue text; the spike found a
  deterministic RED mechanism (cached-walk timing) that the #207/#235
  records assumed impossible, which removes the largest honesty risk.
  Residual risk concentrates in: (a) `FrameworkModel` public-interface
  ripple — mitigated by the delegating package-private seam; (b) subtle
  filter-order regressions in A's extraction — guarded by re-pinning
  probes and existing green cells; (c) the D-C2 semantics change being
  read as a covered-behavior regression by a reviewer — pre-dispositioned
  in §4.2. No confidence-deflating unknowns remain in the walk/scanner
  classes themselves after the spike.
