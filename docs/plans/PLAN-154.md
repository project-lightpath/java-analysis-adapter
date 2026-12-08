# PLAN-154 — SOURCE_TREE zero-included-source-roots diagnostic

Issue: project-lightpath/java-analysis-adapter#154
Branch: `issue-154-zero-roots-diagnostic` (from origin/main `dcb79f4e`)
Status: DRAFT (pre-implementation, after adversarial plan review rounds)

## Problem

In SOURCE_TREE input mode, an `analysisScope` that matches none of the
declared source roots silently includes zero roots:

- `AnalysisContextInputModeValidator.requireRequiredSourceRoot`
  (src/main/java/com/projectlightpath/analysis/java/AnalysisContextInputModeValidator.java:24-28)
  checks `required()` and `generated()` only — never `scope()`. A context
  with `analysisScope=TEST` and all-PRODUCTION roots builds fine.
- `AnalysisContextAccessors.includedSourceRoots` (…/AnalysisContextAccessors.java:107-119)
  filters by strict `root.scope() == analysisScope` equality, so the
  effective root set is empty.
- `SourceMetadataScannerState.files()` (…/SourceMetadataScannerState.java:282-315)
  then walks zero roots, scans zero files, and emits nothing. No code path
  records the omission.

AGENTS.md: "Any path that silently skips an input … is a defect: emit a
diagnostic." The SOURCE_ARCHIVE mode already guards its equivalent
mismatch with a build-time `IllegalArgumentException` ("inputMode
SOURCE_ARCHIVE requires the production analysis scope", issue #42 review
F2). SOURCE_TREE has no such guard.

## Verified facts (current tree, dcb79f4e)

- F1 The SOURCE_ARCHIVE guard is build-time and throws; SOURCE_TREE's gap
  is a runtime silent-skip, not a build-contract violation: a TEST scope
  with all-PRODUCTION roots is legitimate caller input whose consequence
  (an empty source scan) must be made visible, not rejected.
- F2 The established seam for context-derived scan-global diagnostics is
  `JavaAnalysisAdapter.enrich` (…/JavaAnalysisAdapter.java:157-176):
  `springDataDiagnostics(context)` produces
  `SemanticCallFacts.Diagnostic` values that flow BOTH into
  `ProviderFactNormalizer.normalize(..., diagnostics)` →
  `Scan.withAdditionalDiagnostics` (the scan-global channel) AND into the
  top-level `SemanticCallFacts.diagnostics()` output (JSON-rendered).
- F3 `ServiceLoaderDescriptorScanner.isUnique` (…/ServiceLoaderDescriptorScanner.java:135-150)
  requires `scan.diagnostics().isEmpty()` — any scan-global diagnostic
  blocks DEFINITE promotion for every service_loader edge in the scan.
  Non-service_loader facts are NOT downgraded (pinned by the e2e
  `diagnostics/blast-radius` scenario from PR #157).
- F4 Scan-global diagnostics surface on downgraded service_loader facts
  as `service_loader_scan_diagnostic` evidence (`diagnosticCode`,
  `detail`, `scanStatus=incomplete`) and in the limitation string —
  exactly the shape the `diagnostics/blast-radius` sidecar pins.
- F5 `AnalysisContextAccessors.inputMode()` normalizes an unset mode to
  SOURCE_TREE; the validator treats null identically. A default-mode
  context can hit the same zero-roots silent skip.
- F6 The e2e `build-profile/test-scope` fixture deliberately declares
  mixed-scope roots and names this gap as follow-up #154 in its sidecar
  note — the zero-roots path is exercised by no existing scenario.

## Blast-radius audit (deliberate, pre-implementation)

Enumerated every adapter-invoking construction site with a TEST (or
mismatched) scope in `src/test`:

- `SourceArchiveInputModeTest:171` — SOURCE_ARCHIVE + TEST scope; asserts
  the existing build-time throw. Not a SOURCE_TREE run.
- `AdvisoryJavacMemberLookupTest`, `AdvisoryTypeLookupTest`,
  `ManualAnalysisAdvisoryTest`, `NestedSourceRootScopeTest`,
  `ServiceLoaderDescriptorProvenanceTest`,
  `ServiceLoaderSafetyLifetimeTest` — every base builder declares a
  PRODUCTION main root with `analysisScope(PRODUCTION)`; TEST roots are
  additional. `includedSourceRoots()` is never empty.
- `JavaAnalysisAdapterTest:7600` — TEST scope with TEST-scoped roots
  (match, non-empty).
- `JavacSourceSymbolIndexTest:384` — TEST root, but the context feeds
  the symbol index, not the adapter.
- e2e: `scoped` legs declare mixed roots (both scopes present);
  `generated` excluded leg keeps the included PRODUCTION main root;
  SOURCE_ARCHIVE runs are PRODUCTION scope by contract.

Conclusion: no existing unit test, e2e scenario, or golden output runs
the adapter on a zero-included-roots context. The diagnostic addition is
count- and certainty-neutral for the existing suite. This statement
rides the implementing (GREEN) commit message, per AGENTS.md.

## Design decisions

- D1 Placement: adapter level. A new private helper in
  `JavaAnalysisAdapter` (merged with `springDataDiagnostics` into one
  diagnostics list) is the minimal change that reaches BOTH visibility
  channels (top-level `SemanticCallFacts.diagnostics()` and the
  scan-global `Scan.diagnostics()` blast radius). Descriptor-scan-level
  placement would miss the top-level channel when no service_loader
  edge exists.
- D2 Condition: `context.inputMode() == SOURCE_TREE` (covers unset mode,
  F5) AND at least one declared root (`sourceRoots()` or
  `generatedSourceRoots()` non-empty — defensive; the validator already
  guarantees a required non-generated root) AND
  `context.includedSourceRoots().isEmpty()`.
- D3 Diagnostic shape: code `source_tree_zero_included_source_roots`;
  path = the first declared root's `declaredPath` (sourceRoots then
  generatedSourceRoots order — deterministic); detail names the
  analysisScope and the distinct declared scopes, e.g. `"analysisScope
  TEST matches none of the declared source root scopes (PRODUCTION);
  zero source roots are included and the source-backed scan is empty"`.
- D4 No build-time throw: unlike SOURCE_ARCHIVE (a mode-contract
  violation), a mismatched scope is legitimate caller input; the
  diagnostic makes the consequence visible without rejecting it. This
  mirrors the issue's proposed direction.
- D5 No changes to `AnalysisContextInputModeValidator`,
  `AnalysisContextAccessors`, or any scanner.

## Tests (business-level, tied to the control objectives)

The adapter feeds vulnerability attestation (reverse call chains). A
silently-empty source scan would let provider facts promote to DEFINITE
without source corroboration — an evidence-completeness and integrity
failure for the FedRAMP/SOC2 attestation chain (and, by extension, the
OWASP ASVS verification objective that claims be backed by complete
evidence). The diagnostic converts the silent skip into a downgrade, the
safe direction per AGENTS.md.

### Unit: new `SourceTreeZeroRootsDiagnosticTest` (adapter-level)

- Z1 mismatch emits: TEST scope + PRODUCTION root →
  `facts.diagnostics()` carries exactly one entry with the code, the
  first declared root's declaredPath, and a detail naming both scopes.
- Z2 blast radius (prebuilt service_loader edge, two-arg analyze):
  the service_loader fact is downgraded to POSSIBLE and carries
  `service_loader_scan_diagnostic` evidence with the code — the
  metadata-arm descriptor is still observed (scope-independent), so
  isUnique fails on the diagnostics channel alone.
- Z3 control (cause isolation): identical fixture with matching scope →
  no diagnostic, service_loader fact DEFINITE — the downgrade is caused
  by the diagnostic alone (the blast-radius control-leg pattern).
- Z4 non-service_loader facts are NOT downgraded under the mismatch
  (isUnique gates only service_loader promotion; the plain invokes fact
  stays DEFINITE, and the degraded interface_dispatch fact keeps its
  pre-existing POSSIBLE).
- Z5 unset input mode behaves as SOURCE_TREE: diagnostic fires with no
  explicit `.inputMode(...)`.
- Z6 mixed-scope roots (a matching TEST root present) → no diagnostic.

### E2E: new scenario `diagnostics/source-tree-zero-roots`

Spike result (scratch probe, run 2026-12-08, never committed — empirical
pins below): in the mismatch leg the ServiceLoader call site loses its
source attribution, so the graph NEVER tags a `service_loader` edge —
the edge reclassifies to `interface_dispatch` POSSIBLE with
`path=unknown`, and `facts.diagnostics()` is empty (today's silent
skip). In the control leg (matching scope) the same fixture promotes
`service_loader demo.App#lambda$run$0 -> demo.DefaultProvider#record`
to DEFINITE with `selection=unique`, one classpath-backed descriptor,
and source-attributed evidence paths. Consequences:

- The e2e pin targets the TOP-LEVEL diagnostics channel (the primary
  surface for this diagnostic — `SemanticCallFacts.diagnostics()`,
  JSON-rendered by `SemanticCallFactsJsonWriter.toDocument`). The
  sidecar gains an `expectedDiagnostics` section (code required; path
  and detail optional exact matches), asserting the emitted run's
  `facts.diagnostics()` contains each pinned entry — same
  allowlist/reject-unknown-fields discipline as the other sections.
- The isUnique blast radius (service_loader DEFINITE suppression by a
  scan-global diagnostic) is pinned at UNIT level with a prebuilt
  service_loader edge on the two-arg analyze path (the
  `ServiceLoaderDescriptorProvenanceTest.labelsReachTheProviderFactEndToEnd`
  pattern): a mismatched-scope context downgrades that edge to POSSIBLE
  with `service_loader_scan_diagnostic` evidence, while the same edge on
  a matching-scope context stays DEFINITE (cause isolation).

- New context kind `scope-mismatch` in `E2eFixtureSupport`
  (serviceLoaderContext shape — QUARKUS, services framework metadata —
  but `analysisScope(TEST)` and ONLY the PRODUCTION `src/main/java` root
  declared) + runner switch case + `KNOWN_CONTEXT_KINDS` entry.
- Fixture mirrors `diagnostics/blast-radius`: `demo/App` calls
  `ServiceLoader.load(Provider.class)`, `demo.DefaultProvider`
  implements it, `META-INF/services/demo.Provider` names it.
- Sidecar pins: `expectedDiagnostics` with code
  `source_tree_zero_included_source_roots` (and the first declared
  root's declaredPath `src/main/java`); the degraded
  `interface_dispatch` fact (POSSIBLE, path unknown) as an expected
  fact; the plain invokes control facts stay DEFINITE; and
  `expectedAbsent` pins that no `service_loader` relationship is
  emitted at DEFINITE (the source-tagged classification died with the
  empty source scan).

## TDD sequence

1. RED_154 — `SourceTreeZeroRootsDiagnosticTest` (Z1–Z6, failing) + e2e
   scenario directory, harness kind, and sidecar (failing).
2. GREEN_154 — the `JavaAnalysisAdapter` helper + wiring (minimal);
   commit message states the scan-global blast radius and the
   count/certainty neutrality audit above.
3. REFACTOR_154 — only if PMD forces placement changes (behavior
   identical, documented).
4. EVIDENCE_154 — gates: `make adapter-test` (zero failures),
   `make java-lint` (zero findings), `make adapter-coverage` (85% floor),
   `make e2e-test`.

## Review loops

Adversarial plan review (fresh independent session via openchamber,
ownWork + returnResult) before implementation; adversarial
implementation review loops after GREEN until a round reports no new
addressable findings; CodeRabbit full review on the PR with inline
receipts.

## Confidence

0.88 — the emit site, condition, and both surfacing channels are
verified against the current tree and the PR #157 blast-radius
precedent; the pre-sidecar spike (run 2026-12-08) empirically pinned the
mismatch leg (no service_loader edges — the blast-radius pin moved to
the unit level; the e2e pins the top-level diagnostics channel via a
new `expectedDiagnostics` sidecar section) and the control leg
(DEFINITE, selection=unique). Residual risk: the sidecar-harness
extension itself (small, allowlist-disciplined).
