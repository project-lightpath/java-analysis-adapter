# RESOLUTION-232-233 — Silent scan residuals: nested symlinks inside a surviving root (#232) and the present-but-empty source root (#233)

Issues: #232, #233. Plan: `docs/plans/PLAN-232-233.md` (plan-review round 1,
findings 1–11, folded).

## What changed

`SourceMetadataScannerState.files()` was split into a cached
`selectEntries()` walk (identical selection semantics) plus the read stage.
The walk now RECORDS entries it yields but cannot contribute — a symbolic
link that fails `Files.isRegularFile` (probe: a link to a regular `.java`
CONTRIBUTES, because `isRegularFile` follows links; a link to a directory
or a dangling link contributes nothing) — keyed by absolute normalized
link path, owned by the most specific walked root (roots walk
most-specific-first, first recording wins, mirroring `includesSourceFile`
attribution). Recording is guarded by: (1) the entry is not itself a
DECLARED root path — a symlinked declared root is #207's cell and the same
physical link never carries both codes; (2) `includesSourceFile` holds —
a link inside a #68-excluded or out-of-scope subtree governs nothing.

`AdapterScanDiagnostics` constructs ONE shared `SourceMetadataScanner`
(spring-data pass reuses its walk; SPRING_BOOT loses one full walk+read)
and emits:

- #232 `source_tree_unwalked_symbolic_link`, per recorded link: path =
  the link RELATIVE to its owning walked root (caller-resolvable against
  the declaredPath; never an adapter-resolved absolute disk path, the
  #33 precedent), detail naming the root, scope and required flag.
- #233 `source_tree_empty_source_scan`, ONE per scan when the input mode
  reads SOURCE_TREE, the included set is non-empty, every included root
  is a present non-symlink directory (the #207 set is empty), and the
  walk selected zero source files: path = the first INCLUDED root's
  declaredPath (app-then-generated emission order), detail enumerating
  every included root.

## Decisions of record

1. Recording predicate is `Files.isSymbolicLink && !Files.isRegularFile` —
   exactly the skip the walk provably makes; a link to a regular `.java`
   contributes and never fires (S3 pins the contribution through the
   bean_candidate evidence under the link's display path).
2. Over-report is accepted (AGENTS: visibility beats silence): links to
   directories without `.java`, self-referential links, and dangling
   links all fire — the walk cannot know what lies beyond without
   following, and following was rejected (#207 review record).
3. #233 policy (the plan's gate): fire only when the WHOLE scan's roots
   are empty, as ONE scan-global diagnostic. Rejected: unconditional
   per-empty-root fire (a not-yet-populated module is a legal state,
   #207 D4, and scan-global dings on it would erase the channel's
   signal); non-blocking limitations entry (a zero-file scan while every
   root is present is output-indistinguishable from a total silent drop
   — #154's sibling degenerate class is blocking for the same reason).
   The predicate watches the walk selection, so empty-on-disk and
   emptied-by-#68-filtering are the same observable (E1–E4/E12).
4. Mutual exclusivity per run: #154 needs the included set empty, #233
   needs it non-empty and all-present, #207 needs a missing/symlinked
   root — at most one root-level code fires; E6/E7 pin it. #232 is
   per-entry and co-fires with #233 (E11: the link-bearing root
   contributes nothing) and with #207 for DIFFERENT subjects (S15); the
   same physical link never carries both #207 and #232 (S5, S12).
5. The empty GENERATED-root kind is unreachable alone:
   `AnalysisContextInputModeValidator.requireRequiredSourceRoot` rejects
   a generated-only context; E13 pins the validator, E8 covers the kind
   (generated root alongside a required empty application root).
6. E10's firing arm discriminates on the `service_loader_scan_diagnostic`
   evidence carrying diagnosticCode, not on certainty: with zero selected
   sources the resolution evidence is `not_observed`, so the edge is
   POSSIBLE even before #233 exists; the populated twin control keeps
   DEFINITE and attribute the downgrade (S7's populated firing arm
   discriminates on certainty directly).
7. A link whose NAME does not end in `.java` pointing at a `.java` target
   elsewhere is not a source input under the walk's name-based selection
   (recorded as a residual, NOT by the diagnostic — extending recording
   past `!isRegularFile` would mean probing link targets, which the
   no-follow constraint forbids).

## Blast radius (scan-global, per AGENTS)

Both codes block DEFINITE promotion for the WHOLE scan where they fire
(`isUnique` requires an empty diagnostics channel). Suite audit outcome
(plan + plan-review round 1 swept the same set; full-gate run is the
detector):

- No pre-existing cell changed an expected count or certainty: the
  #233 code legitimately fires inside
  `SourceTreeMissingRootDiagnosticTest.r15TransposeScopeControl...` (its
  included TEST root is present and empty) — the cell asserts absence of
  only the #207/#154 codes and stays green; ZERO EDITS to existing
  tests. `SourceTreeZeroRootsDiagnosticTest` Z6 is SUPPRESSED by #233's
  own all-present conjunct (its test root is missing, #207 fires there
  today).
- `AdvisoryTypeLookupTest` / `ServiceLoaderDescriptorProvenanceTest` /
  `ServiceLoaderSafetyLifetimeTest` / `AdvisoryJavacMemberLookupTest`
  symlink cells never reach `AdapterScanDiagnostics` (plan reviewer
  verified per file); direct `ServiceLoaderDescriptorScanner.scan`
  channels do not carry adapter diagnostics.
- The stale local-only `target/test-classes/e2e/quarkus-event-bus/
  inherited-observer-decline` artifact did not exist in this fresh
  worktree (only `inherited-observer-base`); no lane interference.

## Residuals

- TOCTOU, check-side half: #207's root predicate remains a pre-check
  feeding #233's all-present conjunct, and enrich-side scanners walk
  separately from the diagnostics-side walk — a root vanishing between
  check and walk is #207 D6's residual, unchanged; the NEW codes report
  what their own walk saw.
- `AdvisoryDeclaredRootWalk` remains a third textual variant of the
  walk+filter chain (CPD exposure accepted; unification is a separate
  follow-up; the file was NOT touched).
- Duplicate `declaredPath`s collapse via canonical distinct() as in
  #207 D9.

## Review round 1 (post-GREEN, adversarial engram-grounded full review)

No HIGH findings. Folded: (1) MEDIUM — the round-1 GREEN sorted the FULL
entry stream, buffering every directory entry where the pre-change walk
buffered only selected files; sorted() was provably behavior-irrelevant
(within one walk every key is unique; across overlapping roots the root
loop's most-specific-first order governs; the read stage re-sorts by
key) and was REMOVED — the walk now iterates unbuffered; (2) LOW —
`skippedSymbolicLinks()` gained the same lazy null guard
`selectedEntries()` has (a second call can no longer re-walk and replace
the published maps); (3) LOW — javadoc precision: a symlink to a
regular file contributes only when its own NAME ends in `.java`
(a non-`.java`-named link neither fires nor contributes, decision
below); (4) LOW — PLAN reconciled (28-cell count, E13 redirection,
GREEN collapse); (5) LOW, no demand — `scanDiagnostics` can now surface
the walk's `IllegalStateException` for non-SPRING frameworks where it
previously walked nothing, accepted as behavior-identical (every
framework model's enrich walks the same roots and would throw the same
exception later in the same run).

Incident note (first `make adapter-coverage` attempt): the lane's sootup
execution failed 79/86 E2e cells with "missing e2e fixture" because the
round-1 reviewer ran its verification `mvn test` CONCURRENTLY in this
same worktree — two Maven builds raced on one `target/`. The default
(1269) and large (1) executions of that run were failure-free; the
79 failures are the collision, not the change. The lane is re-run ALONE
after the review folds; subsequent reviewer prompts forbid running
Maven in this worktree.

## Review round 2 (fresh reviewer, post-EVIDENCE, read-only)

No HIGH or MEDIUM findings. Four LOW dispositions and the open
round-1 surfaces confirmed sound (sorted()-removal caller audit:
`skippedSymbolicLinks`/`selectedEntriesEmpty`/`scanDiagnostics` each
have exactly one caller, and the raw pre-canonicalization list reaches
only the `SemanticCallFacts` canonical sort and the
`ServiceLoaderDescriptorScanner` channel, whose codes are joined
`distinct().sorted()` — insertion order is unobservable everywhere;
exceptional paths publish nothing partially — the maps are assigned
only after the full root loop; E2E sidecars compare by SUBSET match, so
a newly added code cannot break a scenario absent a certainty
downgrade; no committed fixture contains either new code string; both
test classes are parallel-isolated via per-cell unique subdirectories).

1. LOW, PLAN accessor drift — folded: the walk compute method is
   `selectEntries()` and `selectedEntries()` is its cache getter;
   `skippedSymbolicLinks()` returns a `Map<linkPath, owningRoot>`
   (plan text corrected).
2. LOW, dead scanner allocation on gated modes (BINARY/SOURCE_ARCHIVE
   non-SPRING scans construct a `SourceMetadataScanner` that is never
   touched) — ACCEPTED, zero behavior change: the constructor is a
   cheap lazy no-op (`SourceMetadataScanner.java:37-39`), verified by
   the reviewer; hoisting it inside the mode gate is a possible
   behavior-identical follow-up, not worth a re-gate cycle now.
3. LOW, unnamed coverage line — named here: the ONE missed line of
   `AdapterScanDiagnostics` (94/95) is source line 129, the
   `inputMode() != SOURCE_TREE` arm of the PRE-EXISTING #154 guard in
   `sourceTreeZeroRootsDiagnostics` — unreachable for buildable
   contexts (BINARY/SOURCE_ARCHIVE cannot declare roots and unset reads
   as SOURCE_TREE), pre-dating this branch, not new code.
4. LOW, detail wording — DECISION OF RECORD: the #233 detail template
   says "from 1 included source roots" with no N=1 pluralization; the
   string is pinned verbatim by E1/E8 and is now compiled consumer
   contract — a future cosmetic wording PR must treat it as an
   output-format change (test edit + consumer impact), never a silent
   fix-up.

## Evidence

- RED `871b51c4`: 28 cells; 19 fire-cells failing for the right reason,
  9 controls green at RED (E13's validator pin passes by construction).
- GREEN `4ce5aab5`: walk restructure + `sourceTreeWalkDiagnostics` (both
  halves in one minimal edit — the #232 recording and the #233 emptiness
  read the SAME cached walk, so the plan's GREEN_232/GREEN_233 split
  collapsed into one behavior-minimal commit); 28/28 green.
- Gates on GREEN: `make adapter-test` ZERO failures (default 1269 +
  large-archive 1 + sootup 323); `make java-lint` PASS (0 new PMD
  findings, 1 baseline finding resolved, 0 new CPD duplications,
  suppression inventory 7 unchanged).
- REVIEW_232_233_1 `c185f26f`: findings 1–4 folded. Gates re-run at that
  HEAD:
  - `make adapter-test` (2026-12-10 09:54): ZERO failures — default
    1269 + large-archive 1 + sootup 323.
  - `make java-lint`: PASS — 0 new PMD findings, 0 new CPD
    duplications, 1 baseline finding resolved, suppression inventory
    unchanged.
  - `make adapter-coverage` (2026-12-10 10:02, run ALONE): PASS — bundle
    line covered-ratio 0.9292 ≥ 0.85 floor, and the NEW production lines
    are measured in the DEFAULT execution by the untagged cells:
    `sourceTreeWalkDiagnostics` 20/20 lines, `scanDiagnostics` 9/9,
    `sourceTreeMissingRootDiagnostics` 17/17, `files` 9/9,
    `skippedSymbolicLinks` 3/3, `selectedEntriesEmpty` 1/1,
    `selectEntries` 18/20 (the 2 missed lines are the
    `IOException`/`IllegalStateException` catch arm, unreachable
    without an injected IO fault — same arm the pre-change walk left
    unmeasured); `AdapterScanDiagnostics` class 94/95 lines.
