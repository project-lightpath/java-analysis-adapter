# RESOLUTION-154 — SOURCE_TREE zero-included-source-roots diagnostic

Issue: project-lightpath/java-analysis-adapter#154
Branch: `issue-154-zero-roots-diagnostic` (base origin/main `dcb79f4e`)
Status: IMPLEMENTED — implementation review loop closed (round 2:
IMPLEMENTATION-SOUND, no new addressable findings)

## Defect

In SOURCE_TREE input mode, an `analysisScope` matching none of the
declared source roots silently included zero roots:
`AnalysisContextInputModeValidator.requireRequiredSourceRoot` checked
`required()`, never scope; `AnalysisContextAccessors.includedSourceRoots`
filters by strict scope equality; `SourceMetadataScannerState.files()`
then walked zero roots and emitted nothing. Per AGENTS.md, a path that
silently skips an input is a defect.

## Fix

`AdapterScanDiagnostics.scanDiagnostics` (new class; PMD-forced
extraction from `JavaAnalysisAdapter`, GodClass metric — behavior
identical, `springDataDiagnostics` moved verbatim) computes
`source_tree_zero_included_source_roots` when the input mode reads as
SOURCE_TREE, at least one root is declared, and
`includedSourceRoots()` is empty. The diagnostic is scan-global and
reaches both visibility channels unchanged: the top-level
`SemanticCallFacts.diagnostics()` (JSON-rendered) and the descriptor
scan's `Scan.withAdditionalDiagnostics` (which blocks DEFINITE
promotion of service_loader edges via `isUnique`). The detail
enumerates every declared root as `declaredPath[SCOPE,
included|excluded]`, so an excluded generated root of the matching
scope is named as exclusion, never misattributed to scope absence.

## Deliberate decisions (PLAN-154, closed at PLAN-SHIP after 3 rounds)

- Adapter-level emit site, independent of the SPRING_BOOT gate — every
  framework sees the diagnostic.
- Fires for the unset input mode too (it reads as SOURCE_TREE): unlike
  `SourceArchiveDescriptorRouting.modeLimitations` (a non-blocking
  limitation deliberately explicit-mode-only), this is a real silent
  skip that occurs identically either way.
- No build-time throw: a mismatched scope is legitimate caller input;
  the diagnostic makes the consequence visible (the issue's proposed
  direction).
- SOURCE_ARCHIVE/BINARY_ARCHIVE are unreachable by construction (scope
  is non-null on every built context; SOURCE_ARCHIVE+TEST throws at
  build; SOURCE_ARCHIVE+PRODUCTION always includes the extracted
  PRODUCTION roots; BINARY_ARCHIVE cannot declare roots) — pinned by
  Z9 and the pre-existing `SourceArchiveInputModeTest` throw cell.

## Empirical spike findings (scratch probe, never committed)

- Under the mismatch the graph's ServiceLoader call-site classification
  is source-tagged and dies: the edge reclassifies to
  `interface_dispatch` POSSIBLE with `path=unknown`, and no
  `service_loader` fact exists at all. The e2e therefore pins the
  top-level diagnostics channel; the isUnique blast radius is pinned at
  unit level (Z8: one injected scanner `Diagnostic` as the only delta
  between DEFINITE and POSSIBLE at resolve level).
- Adapter-level cause isolation is impossible for this diagnostic:
  empty hints drop every descriptor under the mismatch, so the
  downgrade is multi-causal through the adapter (round-2 plan finding).

## Tests

- `SourceTreeZeroRootsDiagnosticTest` (9 cells): Z1 mismatch emits
  (exact code/path/detail), Z2 evidence surfacing on a prebuilt
  service_loader edge, Z3 matching-scope DEFINITE control, Z4
  non-service_loader facts not downgraded, Z5 unset-mode firing (exact
  count+code), Z6 matching-root non-firing, Z7 excluded-generated-root
  per-root cause, Z8 resolve-level isUnique-clause isolation, Z9
  scope-less build failure.
- E2e `diagnostics/source-tree-zero-roots` (new `scope-mismatch`
  context kind): pins the `expectedDiagnostics` entry, the degraded
  `interface_dispatch` fact, the DEFINITE invokes control, and full
  absence of any `service_loader` fact. The sidecar harness gained the
  `expectedDiagnostics` section (allowlist-disciplined; the
  asserts-nothing guard now spans all three sections).
- One stale prose sentence in the `diagnostics/blast-radius` sidecar
  note updated (PLAN-154 D6; scenario-locally true; no assertion
  change).

## Review lineage

- Plan: 3 rounds (PLAN-REVISE, PLAN-REVISE, PLAN-SHIP). Round 1 folded
  the excluded-generated-root cell and the SPRING_BOOT-gate
  independence; round 2 falsified the unit-leg cause-isolation
  rationale (HIGH) and moved the isUnique pin to resolve level; round 3
  confirmed constructibility.
- Implementation: 2 rounds (IMPLEMENTATION-REVISE,
  IMPLEMENTATION-SOUND). Round 1's must-fix premise (null-scope
  SOURCE_ARCHIVE builds) was refuted with evidence — `analysisScope` is
  `requireNonNull`'d at construction (AnalysisContextAccessors.java:43)
  — independently confirmed by round 2; the javadoc now states the full
  unreachability chain and Z9 pins it.
- CodeRabbit full review: posted on the PR (receipts inline).

## Evidence receipts (final state, HEAD after REVIEW_154_1)

- `make adapter-test`: 1386 executions (1188 default + 1 large + 197
  sootup), zero failures, zero skips.
- `make java-lint`: zero findings (Temurin 17.0.21.1 bootstrap).
- `make adapter-coverage`: business-logic line coverage 13425/15436 =
  86.97%, floor 85.0.
- `make e2e-test`: 79/79 scenarios (78 sidecar scenarios + orphan
  check).

## Residuals (named, out of scope)

- A matching-scope declared root that does not exist on disk also
  yields an empty scan, surfaced only in the advisory channel
  (`missingDeclaredRoots`) — follow-up candidate (PLAN-154 D7).
