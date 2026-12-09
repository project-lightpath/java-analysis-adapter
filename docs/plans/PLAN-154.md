# PLAN-154 — SOURCE_TREE zero-included-source-roots diagnostic

Issue: project-lightpath/java-analysis-adapter#154
Branch: `issue-154-zero-roots-diagnostic` (from origin/main `dcb79f4e`)
Status: DRAFT (pre-implementation, after adversarial plan review rounds)

## Problem

In SOURCE_TREE input mode, an `analysisScope` that matches none of the
declared source roots silently includes zero roots:

- `AnalysisContextInputModeValidator.requireRequiredSourceRoot`
  (src/main/java/com/projectlightpath/analysis/java/AnalysisContextInputModeValidator.java:32-36)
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
- F3 `ServiceLoaderDescriptorScanner.isUnique` (…/ServiceLoaderDescriptorScanner.java:136-151)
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
- `JavaAnalysisAdapterTest:7601` — TEST scope with TEST-scoped roots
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
  `JavaAnalysisAdapter`, computed INDEPENDENTLY of the SPRING_BOOT gate
  inside `springDataDiagnostics` (which early-returns `List.of()` for
  every other framework, JavaAnalysisAdapter.java:185-187 — the QUARKUS
  e2e scenario would never see the diagnostic if the check lived behind
  that gate). Only the RESULT lists are merged in `enrich`
  (JavaAnalysisAdapter.java:164-166): `diagnostics = zero-roots helper
  output + springDataDiagnostics output`. This reaches BOTH visibility
  channels (top-level `SemanticCallFacts.diagnostics()` and the
  scan-global `Scan.diagnostics()` blast radius). Descriptor-scan-level
  placement would miss the top-level channel when no service_loader
  edge exists.
- D2 Condition: `context.inputMode() == SOURCE_TREE` (covers unset mode,
  F5) AND at least one declared root (`sourceRoots()` or
  `generatedSourceRoots()` non-empty — defensive; the validator already
  guarantees a required non-generated root) AND
  `context.includedSourceRoots().isEmpty()`. Divergence from the
  `SourceArchiveDescriptorRouting.modeLimitations` precedent
  (explicit-mode-only, "the default mode stays silent for parity",
  SourceArchiveDescriptorRouting.java:70-86) is deliberate and recorded:
  modeLimitations is a non-blocking limitation string, while this is a
  scan-global downgrade of a real silent skip that occurs identically
  for unset mode (the validator itself treats null as SOURCE_TREE,
  AnalysisContextInputModeValidator.java:17) — AGENTS.md's
  incomplete-scans-must-be-visible policy dominates.
- D3 Diagnostic shape: code `source_tree_zero_included_source_roots`;
  path = the first declared root's `declaredPath` (sourceRoots then
  generatedSourceRoots order — deterministic; insertion-ordered lists,
  and in SOURCE_TREE mode `sourceRoots()` is guaranteed non-empty by the
  validator). The detail names the ACTUAL cause per root, not just
  scopes: the empty set can arise from scope mismatch (included root,
  wrong scope), exclusion (generated root, `included=false`), or both —
  `includedSourceRoots()` filters on BOTH `included` and scope
  (AnalysisContextAccessors.java:110-117), and generated roots can be
  excluded. The detail therefore enumerates every declared root as
  `declaredPath[SCOPE, included|excluded]`, e.g. `"analysisScope TEST
  includes none of the 2 declared source roots (src/main/java
  [PRODUCTION, included], gen [TEST, excluded]); zero source roots are
  included and the source-backed scan is empty"` — never claiming a
  scope is absent when an excluded root of that scope exists (plan
  review round 1, finding 1).
- D4 No build-time throw: unlike SOURCE_ARCHIVE (a mode-contract
  violation), a mismatched scope is legitimate caller input; the
  diagnostic makes the consequence visible without rejecting it. This
  mirrors the issue's proposed direction.
- D5 No changes to `AnalysisContextInputModeValidator`,
  `AnalysisContextAccessors`, or any scanner.
- D6 In the same change, the ONE stale sentence in the
  `diagnostics/blast-radius` sidecar's provenance note
  (src/test/resources/e2e/diagnostics/blast-radius/expected-facts.json:7,
  "The diagnostic does not surface in SemanticCallFacts.diagnostics()
  (that list carries the Spring Data scan-globals only)") is updated:
  the parenthetical becomes a GENERAL channel description (that list
  carries adapter-computed scan-globals — the Spring Data diagnostics,
  and the #154 zero-roots diagnostic on scope-mismatched SOURCE_TREE
  runs), keeping the sentence scenario-locally TRUE: this scenario
  (service-loader kind, PRODUCTION scope + PRODUCTION root,
  non-SPRING_BOOT) triggers neither and its `facts.diagnostics()`
  stays empty (plan review round 2, finding 3). Prose-only edit,
  sanctioned here; no assertion changes.
- D7 Out-of-scope residual, named per AGENTS.md's weakness-disposition
  rule: a matching-scope declared root that does not exist on disk also
  yields an empty scan (`includedSourceRoots()` never checks existence;
  `SourceMetadataScannerState.files()` silently skips non-directories,
  SourceMetadataScannerState.java:291-293), surfaced today only in the
  advisory channel (`missingDeclaredRoots`). Follow-up candidate, not
  this change.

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
  first declared root's declaredPath, and the detail naming both scopes.
- Z2 blast radius, evidence-surfacing pin (prebuilt service_loader
  edge, two-arg analyze, mismatch context): the service_loader fact is
  POSSIBLE and carries `service_loader_scan_diagnostic` evidence with
  the code — `evidence()` adds every scan diagnostic unconditionally
  (ServiceLoaderDescriptorScanner.java:181-183). NOTE (plan review
  round 2, finding 1): under a mismatch the source scanner has zero
  files, so `ServiceLoaderCallSiteReader` yields empty hints and the
  resolver drops every descriptor — the downgrade is NOT attributable
  to the diagnostic alone through the adapter, and this cell does NOT
  claim descriptor observation or cause isolation. It pins only that
  the diagnostic surfaces as fact evidence.
- Z3 matching-scope control (behavior pin, not cause isolation): the
  same prebuilt edge on a matching-scope context → no diagnostic, and
  the service_loader fact is DEFINITE (bound hints, descriptor
  observed, empty diagnostics channel).
- Z8 isUnique-clause cause isolation (resolve level, the mechanism the
  blast-radius e2e pins for `descriptor_read_error`): on the
  matching-scope control context, resolve the prebuilt edge against
  `ServiceLoaderDescriptorScanner.scan(context)` — DEFINITE — and
  against the same scan with one injected
  `ServiceLoaderDescriptorScanner.Diagnostic` carrying the zero-roots
  diagnostic's code/path/detail (mirroring the production conversion at
  ProviderFactNormalizer.java:47-51) via
  `withAdditionalDiagnostics` — POSSIBLE. The diagnostic is the ONLY
  delta, so the `scan.diagnostics().isEmpty()` clause of `isUnique` is
  pinned in isolation. (The four-arg package-private `resolve(context,
  edge, scan, scanner)` overload builds its own evidence cache;
  precedents: ServiceLoaderSafetyLifetimeTest.java:128-139 pins the
  strip-direction, Z8 pins the inject-direction. The prebuilt edge's
  certaintyHint must not be UNRESOLVED,
  ServiceLoaderDescriptorScanner.java:153-158.)
- Z4 non-service_loader facts are NOT downgraded under the mismatch
  (isUnique gates only service_loader promotion; the plain invokes fact
  stays DEFINITE, and the degraded interface_dispatch fact keeps its
  pre-existing POSSIBLE).
- Z5 unset input mode behaves as SOURCE_TREE: diagnostic fires with no
  explicit `.inputMode(...)`.
- Z6 mixed-scope roots (a matching TEST root present) → no diagnostic.
- Z7 excluded-generated-root cell (plan review round 1, finding 1):
  TEST scope + required PRODUCTION main root + an EXCLUDED
  (`included=false`) TEST generated root → diagnostic fires (still a
  silent empty scan) and the detail names the exclusion per root — it
  never claims no TEST root exists.

### E2E: new scenario `diagnostics/source-tree-zero-roots`

Spike result (scratch probe, run 2026-12-08, never committed — empirical
pins below): in the mismatch leg the ServiceLoader call site loses its
source attribution, so the graph NEVER tags a `service_loader` edge —
the edge reclassifies to `interface_dispatch` POSSIBLE with
`path=unknown`, and `facts.diagnostics()` is empty (today's silent
skip). In the control leg (matching scope) the same fixture promotes
`service_loader demo.App#lambda$run$0 -> demo.DefaultProvider#record`
to DEFINITE with `selection=unique`, one classpath-backed descriptor,
and source-attributed evidence paths. (This falsifies plan-review round
1's feasibility note that the mismatch leg "still produces the
service_loader edge" — the scope-invariant graph still emits the EDGE,
but its service_loader classification is source-tagged and dies with
the empty source scan.) Consequences:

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
  declared) + runner switch case + `KNOWN_CONTEXT_KINDS` entry. Harness
  edits fully enumerated: the sidecar's ROOT-level field allowlist
  (E2eScenarioSidecar.java:77-79) gains `expectedDiagnostics`; the new
  section's entry allowlist is {code, path, detail} with `code`
  required; the asserts-nothing guard extends to all three sections;
  `assertMatches` asserts each pinned entry against
  `facts.diagnostics()` (code exact; path and detail optional exact).
- Fixture mirrors `diagnostics/blast-radius`: `demo/App` calls
  `ServiceLoader.load(Provider.class)`, `demo.DefaultProvider`
  implements it, `META-INF/services/demo.Provider` names it.
- Sidecar pins: `expectedDiagnostics` with code
  `source_tree_zero_included_source_roots` (and the first declared
  root's declaredPath `src/main/java`); the degraded
  `interface_dispatch` fact (POSSIBLE, path unknown) as an expected
  fact; the plain invokes control facts stay DEFINITE; and
  `expectedAbsent` uses the FULL-ABSENCE form (no certainty field) for
  the `service_loader` relationship — the spike shows NO service_loader
  fact exists at all under the mismatch, and the DEFINITE-certainty
  form would let a POSSIBLE service_loader regression pass silently
  (plan review round 2, finding 2). The sidecar must NOT carry a
  `scope` field — the loader rejects it for any kind other than
  `scoped` (E2eScenarioSidecar.java:101-104); the mismatch is encoded
  in the kind itself. Harness note (round 2, finding 4): the
  "sidecar asserts nothing" guard (E2eScenarioSidecar.java:120-124) is
  extended so an `expectedDiagnostics`-only sidecar is legal — the
  guard fails only when ALL THREE sections are empty.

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

Plan review round 1 (session ses_da9d51370ffeki361toLqFK0Zx, against
30ec5f9e): VERDICT PLAN-REVISE. Findings folded: (1) MEDIUM
excluded-generated-root cell — D3 detail now enumerates per-root
scope+inclusion, Z7 added; (2) MEDIUM helper independence from the
SPRING_BOOT gate — D1 rewritten; (3) LOW stale blast-radius note
sentence — D6 sanctions the prose edit; (4) LOW modeLimitations parity
— D2 records the deliberate divergence; (5) LOW missing-on-disk root
residual — D7 names it out of scope; (6) LOW citation drift — fixed.
Round 1's feasibility claim that the mismatch leg keeps a
service_loader edge was falsified by the spike (see the e2e section).

Plan review round 2 (session ses_da9b54a91ffeSPCjEVWY1pIshp, against
d9ceb047): VERDICT PLAN-REVISE. Findings folded: (1) HIGH — Z2/Z3's
cause-isolation mechanism was falsified (empty hints under mismatch
drop every descriptor at ServiceLoaderDescriptorScanner.java:121-122,
so isUnique fails on several clauses, not the diagnostics channel
alone); Z2 reframed as an evidence-surfacing pin, Z3 as a behavior
control, and Z8 added for true isUnique-clause isolation at resolve
level via withAdditionalDiagnostics; (2) MEDIUM — e2e expectedAbsent
for service_loader switched to the full-absence form; (3) LOW — D6
reworded to keep the blast-radius note scenario-locally true; (4) LOW —
harness guard extended so an expectedDiagnostics-only sidecar is legal.

Plan review round 3 (session ses_da9a63764ffeSiwvpuSpE3eCg1, against
37f4e40b): VERDICT PLAN-SHIP with two LOW one-line amendments, both
folded: (1) Z8 names the injected scanner `Diagnostic` type and the
production conversion it mirrors; (2) the sidecar root-level allowlist
edit is enumerated among the harness changes. Nothing falsified; Z8
constructibility, Z1 reachability, assertion placement, gates, and
pyramid shape all verified sound.

## Confidence

0.9 — the emit site, condition, and both surfacing channels are
verified against the current tree and the PR #157 blast-radius
precedent; the pre-sidecar spike (run 2026-12-08) empirically pinned the
mismatch leg (no service_loader edges — the blast-radius pin moved to
the unit level; the e2e pins the top-level diagnostics channel via a
new `expectedDiagnostics` sidecar section) and the control leg
(DEFINITE, selection=unique); plan review rounds 1-2 findings are all
folded, including the round-2 falsification of the unit-leg
cause-isolation rationale. Residual risk: the sidecar-harness extension
itself (small, allowlist-disciplined).

## Addendum: CodeRabbit PR-195 review (post-EVIDENCE)

CR-1 (Minor, valid): `SourceTreeZeroRootsDiagnosticTest` Z1/Z4/Z5/Z6/Z7
call the one-arg `analyze`, which builds a full SootUp scene
(`SootUpBaseGraphProvider.analyze` → `createView` + CHA,
SootUpBaseGraphProvider.java:15-48), but the class ran in `default-test`
— violating the lane convention every other scene-building class
follows (`@Tag("sootup")` on JavaAnalysisAdapterTest,
ServiceLoaderSafetyLifetimeTest, both SootUp integration tests,
E2eScenarioSuiteTest; pom.xml sootup-test execution: 6 GB heap,
parallelism 2).

Change plan:
- A1 Tag the whole class `@Tag("sootup")` — minimal, matches the
  convention and the finding. Z2/Z3/Z8 (prebuilt-graph/resolve cells,
  no scene) move lanes too; accepted for class cohesion.
- A2 Consequence — CORRECTED after implementation-review bisection
  (the predicted mechanism was wrong): the sootup surefire execution
  omits the JaCoCo agent (pom.xml comment, sootup-test precedent), but
  the zero-roots FIRING branch (`AdapterScanDiagnostics.java:63-72`)
  STAYS measured-covered in the default lane — the manual-analysis CLI
  cells (`ManualAnalysisAdvisoryTest` C9/C9b, which run the real
  `ManualAnalysisMain` → one-arg `analyze` → `enrich`) execute it.
  What actually lost measurement: the `declared.isEmpty()` defensive
  sub-branch (`:61`, plan-sanctioned D2 guard) and the `excluded` side
  of the inclusion ternary (`:65`) — the Z7 excluded-root cell moved
  lanes. Gate outcome: 86.92% (13417/15436) vs floor 85.0, PASS.
- A3 Gates re-run after the change: adapter-test lane counts shifted
  exactly as planned (default 1188→1179, sootup 197→206, 1386 total,
  zero failures), java-lint zero findings, adapter-coverage PASS,
  e2e-test 79/79 unchanged.
- A4 Reply inline to the CodeRabbit comment with the action and the
  corrected coverage disposition (citing the correct method span,
  SootUpBaseGraphProvider.java:15-48 — plan-review subagent round 1
  nit).
- Residuals named by implementation review (pre-existing, follow-up
  issues #205/#206, NOT this change): (a) `ManualAnalysisAdvisoryTest`
  serializedContext builds its `sourceRoots` JSON with two
  `putArray("sourceRoots")` calls — Jackson replaces the first array,
  so the C9/C9b serialized context accidentally drops the
  `src/main/java` root and is an accidental scope mismatch (which is
  incidentally why the firing branch keeps default-lane coverage; if
  that test bug is ever fixed, the firing branch loses ~10 measured
  lines and the floor still holds); (b) two pre-existing untagged
  scene-building classes run in the default lane
  (`ManualAnalysisAdvisoryTest` CLI cells,
  `SerializedDependencyCoordinateHandoffTest:561`) — same lane
  convention violation CR-1 flagged, out of this PR's diff. The
  missing-on-disk-root residual (D7) is filed as #207.
