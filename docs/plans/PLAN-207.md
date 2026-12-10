# PLAN-207 — Declared source root missing on disk: scan-global diagnostic

Issue: #207 (a declared, included, scope-matching source root whose path is
not a directory on disk silently yields an empty source scan — the
silent-skip class AGENTS.md bans). Sibling of #154 (zero *included* roots);
this issue is the "the root is included but does not exist" cell.

## Preflight (probe-verified on rebased origin/main, 2026-12-09)

- `AdapterScanDiagnostics.scanDiagnostics` (from PR #195) is the single
  emission site for adapter-level scan-global diagnostics; its only caller
  is `JavaAnalysisAdapter.enrich`, reached by BOTH analyze overloads. A new
  diagnostic added there reaches `SemanticCallFacts.diagnostics()` (facts
  output) and `Scan.withAdditionalDiagnostics` (the `isUnique`
  DEFINITE-blocking clause) with no further wiring.
- `AnalysisContext.Builder.sourceRoot(...)` roots are ALWAYS included (the
  4th boolean is `required`); only `generatedSourceRoot(...)` can declare
  an excluded root. So the fire condition is: inputMode SOURCE_TREE
  (explicit or unset — unset reads as SOURCE_TREE, #154 Z5 precedent) AND a
  root in `includedSourceRoots()` whose `Files.isDirectory(path)` is false.
- SOURCE_ARCHIVE is unreachable-by-construction: `analyzeSourceArchive`
  routes through `withExtractedSourceRoots`, which REPLACES the declared
  roots with the extractor's freshly-created trees; the derived context's
  mode is SOURCE_ARCHIVE, so the mode gate excludes it regardless.
  BINARY_ARCHIVE declares no source roots. Same argument as #154's javadoc.
- Path-leak precedent (PR #33 round-3, missing_source_root): the detail
  message must name only the `declaredPath`, never the absolute path.
- `Files.isDirectory` covers BOTH defect shapes: a nonexistent path (typo,
  not-yet-generated) and a present non-directory (a regular file at the
  root path) — `SourceMetadataScannerState.files()` silently `continue`s
  both today. That walker is NOT changed: with the diagnostic emitted the
  skip is visible, and the walk must proceed with surviving roots (the
  scan is degraded, not failed).

## Decision (policy)

Fire ONE diagnostic PER missing included matching-scope root,
unconditionally — even when sibling included roots still contribute files.
Rationale: AGENTS bans any silent skip of a declared input; a partially
missing root set is an incomplete scan even when the scan is non-empty.
`required` does NOT gate the diagnostic (a declared optional root silently
skipped is equally invisible to a default-facts consumer); the flag rides
in the detail.

Diagnostic shape (mirrors #154's emission exactly):

- code: `source_tree_missing_declared_root`
- path: the root's `declaredPath`
- detail: `declared source root <declaredPath> [SCOPE, included] is not a
  directory on disk (required=true|false); its sources are excluded from
  the scan`

## Blast radius (scan-GLOBAL, stated per AGENTS)

This diagnostic blocks DEFINITE promotion for EVERY service_loader edge in
the run where it fires (`isUnique` requires empty `scan.diagnostics()`).
Non-service_loader fact lanes are NOT downgraded (#154 Z4 established the
reach: only the isUnique clause is affected). Audit of existing green
cells that declare missing roots and reach `analyze`:

- `AdvisoryJavacMemberLookupTest` m12 (`src/absent/java`, included TEST)
  and m17 (primary root absent): both exercise ONLY
  `AdvisoryJavacMemberLookup`/`AdvisoryTypeLookup` — never
  `JavaAnalysisAdapter.analyze` — so `AdapterScanDiagnostics` is not
  consulted; NO count/certainty change. Not edited.
- `SourceTreeZeroRootsDiagnosticTest` Z6: `src/test/java` is declared
  included TEST but never created on disk by the fixture. After this
  change the new diagnostic legitimately fires there. Z6 asserts only the
  ABSENCE of the zero-roots code, so the cell stays green — the firing is
  correct behavior, documented here, no edit.
- `JavacSourceSymbolIndexTest` absent-root cells: index-level only, no
  analyze. NO change.
- `ManualAnalysisAdvisoryTest` (other session, #205/#206 in flight): NOT
  touched per coordination instruction. If its cells declare missing
  included roots AND reach analyze, expectations may change on their
  branch; handled by rebase coordination, and any needed cell change goes
  in a NEW test class on our side, documented in RESOLUTION-207.
- Full-suite `make adapter-test` after GREEN is the authoritative audit:
  every failure is dispositioned deliberately in RESOLUTION-207.

## Work items

### WI-1 RED — new `SourceTreeMissingRootDiagnosticTest` (new file)

Dedicated class (never ManualAnalysisAdvisoryTest), `@Tag("sootup")`
PER_CLASS like the #154 test (cells use the one-arg analyze path and the
two-arg prebuilt-graph path). Fixture: compiled ServiceLoader demo tree,
mirroring SourceTreeZeroRootsDiagnosticTest. Cells:

- R1: matching-scope included root missing ⇒ exactly one
  `source_tree_missing_declared_root`, path=declaredPath, detail pinned
  (declaredPath only — no absolute-path leak); sibling surviving root
  still contributes facts (the scan degrades, not empties).
- R2: root path present but a regular FILE ⇒ same diagnostic (the
  non-directory cell of `SourceMetadataScannerState.files`).
- R3 (control): all roots present ⇒ no diagnostic; two-arg path keeps the
  service_loader edge DEFINITE.
- R4 (blast radius): missing root + prebuilt service_loader graph, two-arg
  analyze ⇒ edge POSSIBLE + `service_loader_scan_diagnostic` evidence
  (the Z2 shape).
- R5 (control): out-of-scope missing root (PRODUCTION root, TEST analysis
  scope) ⇒ no fire (scope filtering precedes; #154 owns that cell).
- R6 (control): excluded generated root missing ⇒ no fire.
- R7: unset inputMode reads as SOURCE_TREE ⇒ fires (#154 Z5 precedent).
- R8: two missing included roots ⇒ two diagnostics, declaration order.
- R9: optional root (required=false) missing ⇒ still fires; required rides
  in the detail.

### WI-2 GREEN — `AdapterScanDiagnostics.sourceTreeMissingRootDiagnostics`

Minimal: add the private method + one line in `scanDiagnostics`, ordered
before/after #154 per declaration semantics (missing-root first when both
can apply? They cannot both apply: zero-roots requires
`includedSourceRoots().isEmpty()`, missing-root requires a non-empty one.
Disjoint. Order: zero-roots (#154) then missing-root.)

### WI-3 Audit + EVIDENCE

- `make adapter-test` (zero failures) — every pre-existing failure caused
  by the new diagnostic is dispositioned in RESOLUTION-207 (expected: none
  per the audit above; Z6's new firing is asserted-absent-code-only).
- `make java-lint` (zero findings; PMD GodClass budget — the new method
  adds ~15 lines to AdapterScanDiagnostics, monitor).
- Floor lane `make adapter-coverage` (85% line floor, merge-blocking): the
  new production lines are covered cell-for-cell by WI-1.
- Adversarial review subagent loop (owner instruction): full grounded
  review with engram tools, findings addressed, repeated with fresh
  subagents until no new addressable findings.
- Commits: RED_207 / GREEN_207 / EVIDENCE_207 (+ REFACTOR if lint forces
  restructuring; docs as ordinary commits per the 2026-12-08 owner
  ruling). PR references #207, CodeRabbit full review posted after push.

## Residuals (deliberately out of scope)

- A PRESENT but EMPTY directory (zero .java files below it) still scans
  clean and silently contributes nothing. Filing as residual: unlike a
  missing root this is a legal repository state (a not-yet-populated
  module), and #154 chose the same line for scope mismatches. Candidate
  follow-up with an owner policy decision.
- Advisory-channel cardinality: `AdvisoryDeclaredRootWalk` counts missing
  roots over ALL declared roots (any scope/inclusion), and its
  `missing_source_root` rows stay advisory-only; this plan does not
  converge the two channels' enumeration rules.
- Out-of-scope and excluded missing roots stay invisible on the facts
  channel (they are not skipped inputs of THIS scan; #154's own detail
  names them when they leave the scan empty).

## Confidence

0.85 — the emission site, mode gate, builder semantics, and blast-radius
reach are probe-verified on the rebased main; the residual uncertainty is
the suite-wide audit (WI-3) and the ManualAnalysisAdvisoryTest rebase
timing on the other session's PR.
