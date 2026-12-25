# PLAN-367-split — the PR #367 split (owner ruling 2026-12-25: "I want this PR to be split as well")

Reference tree: `t6-qualified-name-resolution` at `0a087d7dfc9ebbc6f56eb135ac326a4c4fa5187b`
(re-anchored from `afe46474`; gates-in-flight: the last green gate receipts are
`afe46474`'s — HEAD's gates have not been run, so every successor re-runs the full
gates at its own hash; #367's receipts do not transfer). Diff base for all numstat
figures: `git diff --numstat f33d3858..HEAD`. Method: RESOLUTION-280's seven
load-bearing rules. Every successor opens as a sub-issue under #321 with its spec
verbatim BEFORE cutting; two adversarial review rounds on the issue bodies;
hunk-level ownership contracts on shared files; gates re-run at each successor's
own hash.

## Compile-closure verdict (corrected, round-1 review)

All 18 main files are one package; edges are package-private member calls.

1. **Binding clique (mutual, inseparable):** WildcardBindingUniverse ↔
   WildcardBindingSuppliers ↔ WildcardBindingResolution; all three →
   WildcardBinaryLookup; Universe/Suppliers → PermitsAstIndex,
   SourceMetadataScannerFileExtracts; Universe → TextLayer05.
2. **WBR ↔ TextLayer12 is NOT mutual:** the edges are one-directional —
   `WildcardBindingResolution:834` → `TextLayer12`, and `TextLayer12:158-159`
   → `WildcardBindingUniverse.isDirectMemberOf`. No cycle: TL12 rides S2a
   (with Universe) ahead of the WBR rungs.
3. **Text/permits base** (JavaSourceText, PermitsAstIndex,
   PermitsTypeDeclarations, FileExtracts, TextLayer05/08): nothing references
   the clique; closure-clean as the base slice.
4. **Consult/annotation-surface/routes:** ASW ↔ TextLayer09 (mutual — the
   load-bearing edge); consult → TL09 and → FrameworkRouteScanning;
   FrameworkRouteValues → FRS; ASW → WildcardBindingResolution (compile edge:
   `AnnotationSurfaceWildcard:132,221` call
   `WildcardBindingResolution.singleTypeImportFqns`) — one-directional INTO
   the clique, so this territory stacks AFTER S2b. The consult↔ASW "mutual"
   edge is javadoc-only. `EntrySurfaceCoverageLedger → WildcardBindingResolution`
   is a string literal, not a compile edge; the Ledger rides S3 freely.
5. **Capture harness:** fully independent; rides any order.

Total stacking order: **S1 → S2a → S2b-1 → S2b-2 → S2b-3 → S3**; S4
independent (may ride anywhere).

## The slices

### S1 — text/permits base (`s1-text-permits-base`, ~0.9k)
- Files: JavaSourceText (128), PermitsAstIndex (222+145), PermitsTypeDeclarations
  (19+9), SourceMetadataScannerFileExtracts (21+73), TextLayer05 (28+63),
  TextLayer08 (4+9).
- Tests: PermitsAstIndexTest (78+21), PermitsIndexQualifiedMigrationTest (96+47).
- Closure: compiles against main unchanged.
- Deferred absorbed: #383 (TextLayer05/08 comment-stripped readers:
  TextLayer16.hasExplicitMappingPath, JavacFrameworkQualifierFamilies.qualifiers,
  TextLayer18.qualifierNames); #403 (TL05 import matchers); thread 5052243153
  (the PLAN-321 import-exemption SUPERSEDED marker).
- 01:03 finding: 5051453077 (folded line breaks) → this slice.
- Pitfalls: regex-for-Java-syntax class (per-site owner receipt or ImportTree
  migration path for every textual matcher); JavaSourceText segment arithmetic
  boundary probes (empty/single-char/prefix-overlap/exact-boundary);
  comment-escape threading (class-header raw vs method-block gap).

### S2a — sealed hierarchy admission (`s2a-sealed-admission`, ~2.8k — RECEIPTED)
Receipt: ~1.5k production/TL12 + ~1.26k ODSR sealed-admission test lines (the
coverage-gap carve below) — over the ~2k bare figure, receipted because the
85% floor is merge-blocking; the sealed cells cannot wait for S2b-1.
- Files (hunk-level contracts):
  - Universe admission/sealed hunks: `sealedSuperinterfaceAdmits`
    (Universe:3029/3047; call sites 2753, 2770, 2810, 2825), the sealed
    region's `scopedAbstentionTracesTypeParameter` call at Universe:3084.
  - **Universe `scopedAbstentionTracesTypeParameter` (Universe:5220, NEW) is
    S2a-OWNED regardless of its cyclic-guard neighborhood** (5090-5280): its
    S2a callers are Suppliers:1988 (`directMemberEdgeNameValid`) and
    Universe:3084 (sealed region). The cyclic/retry call sites (Universe:5116,
    5141, 5150) are S2b-2 hunks calling an S2a method — legal, S2b-2 stacks
    after S2a; the hunk contract must carve the method body out of S2b-2's diff.
  - **Suppliers `hierarchyEdgesValid` (Suppliers:1721, NEW) is S2a-OWNED:** it
    calls S2a's `sealedSuperinterfaceAdmits` (Suppliers:1786) and is called
    from the on-demand region (Universe:1057, 1069 — S2b-1 territory).
    S2a ← S2b-1: owning it in S2a is what lets S2b-1 compile.
  - Suppliers `directMemberEdgeNameValid` abstain arm (Suppliers:1958, 1963,
    1975; scopedAbstentionTracesTypeParameter call at 1988).
  - **Verified sealed-support owners (round-2; every anchor re-read against
    the tree) — all S2a:** `inheritedEdgeGatesValid` Suppliers:2046 (called
    by directMemberEdgeNameValid :2003); `supplierEdgeValid` Universe:2668
    (called Suppliers:2076); `supplierSealedEdgeAdmits` Universe:2690;
    `anySourceDeclaration` Suppliers:2016 (called Universe:3096 sealed region
    + Suppliers:2001); `isAnnotationType`/`declaresRecordOrEnum` Universe
    (called Suppliers:1740/1743 + Universe:3062 inside
    sealedSuperinterfaceAdmits); `directMemberEdgeValid` Suppliers:1703 NEW —
    its kind-gate caller hunks at Suppliers:94 (inside
    `singleStaticImportKindDecisionResolving`) ride S2b-3 or later; the
    private body is compile-clean unused until then.
  - **WildcardOnDemandSupplierRungTest PARTIAL FILE (round-2 coverage-gap
    resolution; owner-veto flag in Risks):** S2a CREATES the file with ONLY
    the sealed-admission cells — the ODSR:2022-3280 family
    (`unpermittedSealedSuperclassRetainsSupplier` :2022,
    `sameFileSealedSuperinterfaceShapes` :2749,
    `sealedSuperclassAdmittingWithNonAdmittingSuperinterfaceRetains` :3178,
    ~50 siblings exercising hierarchyEdgesValid / sealedSuperinterfaceAdmits /
    supplierSealedEdgeAdmits / directMemberEdgeNameValid, plus the
    escaped/non-sealed spelling cells at :3459-4067) — and the shared
    fixtures/helpers only those cells need. S2b-1 later EXTENDS the file with
    the rung cells. A slice cannot receipt a coverage gap against the
    merge-blocking 85% floor.
  - TextLayer12 (117+144) — rowEscapeDeclined composition; TL12 depends only
    on Universe (TL12:158 `isDirectMemberOf`), so it rides S2a.
- Cells: `finalInterfaceSubinterfaceAbstains` (WQNRT:189 — a ladder-core
  FILE; this cell's test hunk to S2a, the rest to S2b-2);
  `plantedBinaryBackEdgeIsNotCyclic` / `typeParameterHeadBinaryCarveOutKeepsAbstention`
  are NOT S2a (see S2b-2); `foldedBackslashCharLiteralNeverDeclines` is NOT
  S2a (see S3). S2a's own sealed cells are the ODSR partial-file family above
  (re-home by method name at issue-body drafting; the phantom
  `finalInterfaceSubtypeAbstains` does not exist — only the Subinterface
  spelling, at WQNRT:189).
- Threads: 5052243161.
- Deferred: the Universe extends-header comment-stripped window (#383 fourth
  reader); WBU sibling-divergence NOTE; token-local `non - sealed` (#264);
  the consult whole-unit comparison follow-up; the R4 re-verification from #368.
- Pitfalls: regex-for-Java-syntax exposure in the textual readers the sealed
  window reads (per-site receipt or ImportTree path); retry-arm recursion
  guard threading through S2a methods (probe empty/single-level/cyclic);
  the bot's re-finding class here is the identifier-ignorable /
  nested-generic-bounds family (receipted in #340) — sibling-sweep every round.

### S2b — the qualified-name ladder (≈13.5k total, split at rung seams)

Numstat basis (added+deleted, f33d3858..HEAD): ODSR test 4362; Universe
4423; WQNRT 2699; SkeletonTest 1726; Suppliers 1492; SCUE test 635; WBR 735;
InheritedMemberRungTest 259; BinaryLookup 81; BinaryUniverseTest 81; SIGK 35;
SPN 29. Sub-slices stack in order 1 → 2 → 3; hunk contracts keep the
Universe/Suppliers/WBR diffs disjoint BY METHOD.

#### S2b-1 — on-demand supplier rung (`s2b-1-on-demand-rung`, ≈4.3k — RE-RECEIPTED)
- Files: WildcardOnDemandSupplierRungTest EXTENDS the S2a-created file with
  the rung cells (~3.1k of the 4362 after the ~1.26k sealed carve — the
  receipt: one test file still cannot be split without mid-file hunk
  contracts on a test; slice total stays ~4k+; loop-shape vigilance
  mandatory, >10 rounds ⇒ stop and re-split); Suppliers on-demand hunks
  (`onDemandSupplierPresent` Suppliers:1427, call sites 1077/1141, and its
  supporting hunk region); Universe on-demand hunks (the 1057/1069
  `hierarchyEdgesValid` call region); the SkeletonTest import-reason family
  hunks (cells 308-692, 1007-1022, 1065-1094, 2364-2502: malformedStaticImport*,
  malformedSingleTypeImportPoisonsTheProvenExit (:676),
  malformedStaticWildcardImportAbstains (:1007 — round-2 move from S2b-2:
  its `malformed_static_import` reason is import-reader territory),
  localMemberRenderCollisionDoesNotSupplyOnDemand (:1065 — verified: the
  on-demand supplier seam, the #349 positional identity),
  canonical/nonCanonicalSingleTypeImport*, entryGateUnknown*, duplicate/
  spacedDuplicate imports, keywordDot static-import cells,
  selfImportBesideOtherImportKeepsOnlyTheConflictReason (:2481),
  memberNamesake*/topLevelNamesake* — they pin the import-reader territory
  owned here).
- Cells (named): `implementsDuplicateSupertypeRetains` (ODSR:3571),
  `typeVariableSuperclassIsNotBinaryOnlyMiss` (ODSR:3610).
- **Issue-body checklist requirement (round-2):** before cutting, run a FULL
  per-cell audit of ODSR's ~112 cells — each cell's production-method
  territory determines its slice; cells land in the S2a/S2b-1/S2b-2/S2b-3
  versions of the file incrementally. Exemplars:
  `rungFourShadowedUnhealthyStaysDefinite` (:1760),
  `importBasedDefiniteUnhealthyStaysDefinite` (:1791),
  `rungFivePositiveShadowedUnhealthyStaysDefinite` (:1813) pin rung-4/5
  core → S2b-2 territory inside the ODSR file;
  `gateInheritedAbstentionBlocksProven` (:274) → S2b-3.
- Threads: 5043574364, 5023133839; 01:03 findings 5051453082/5051453092
  (Suppliers/Universe ladder hunks — re-home each to the exact method at
  issue-body drafting).
- Deferred: the ~30-line recipe parametrization; the Universe round-mentions
  trim (rebase-confirm zero remaining).
- Pitfalls: regex-for-Java-syntax exposure class (textual import readers);
  retry-arm recursion guard threading through the on-demand region; the
  bot's re-finding class per territory — sibling-sweep every round, and the
  ODSR size receipt burns review budget fast: keep rounds ≤10 or escalate.

#### S2b-2 — qualified-name ladder core (`s2b-2-ladder-core`, ≈5.5k — RECEIPTED)
- Files: WildcardQualifiedNameResolutionTest (2699) MINUS the S2a-owned
  `finalInterfaceSubinterfaceAbstains` hunk (WQNRT:189); Universe
  `firstNameVerdict` (Universe:403, call site 391), `lexicalScopeType`
  (Universe:1970, call site 872), `qualifiedBackEdgeCyclic` (Universe:5090,
  retry call site 5275) + the cyclic/retry hunks at 5116/5141/5150 (calling
  S2a's `scopedAbstentionTracesTypeParameter`); **Suppliers
  `staticOnDemandPrefixes` (Suppliers:1396, NEW) rides HERE with its only
  caller — Universe:998, inside `qualifiedSpellingResolution` (:936, S2b-2
  core; verified round-2)**; WildcardBindingResolution rung hunks (735)
  MINUS the `levelInheritedVerdict` call hunk (WBR:848 → S2b-3);
  WildcardBinaryLookup (81); WildcardBinaryUniverseTest (81 — pins the
  binary-lookup/cyclic territory); WildcardInheritedMemberRungTest's
  cyclic/binary cells (`plantedBinaryBackEdgeIsNotCyclic` :560,
  `typeParameterHeadBinaryCarveOutKeepsAbstention` :600 — they exercise the
  cyclic guard, which lives here with `qualifiedBackEdgeCyclic`, NOT in the
  auxiliary rungs and not in S2a despite the
  scopedAbstentionTracesTypeParameter dependency); ODSR's rung-4/5 core
  cells (the :1760/:1791/:1813 trio — round-2 verdicts, riding the ODSR
  file's S2b-2 extension); the SkeletonTest wildcard-leak/class-first family
  hunks (cells 694-1006, 1032-1051, 1123-1151: classFirstSelection*,
  staticx*, wildcardLeak*, wildcardMediaLeak*, foreignQualifiedWrapperLeak,
  spacedQualifiedNamesakeInBodyDoesNotBlockProven (:1032 — the
  blockLocalNamesakeShadows next-NON-WHITESPACE-token discipline),
  explicitImportNestedWrapperCarriesNoMarker (:1123 — the leak/marker guard
  stays silent over an explicit-import definite); the :1007 cell MOVED to
  S2b-1 and :2340 MOVED to S3 in round-2).
- Receipt: the WQNRT+Universe core is one mutual-call clique fragment; the
  seam would otherwise cut inside `firstNameVerdict`'s call graph. Loop-shape
  vigilance mandatory.
- 01:03 finding: 5051453101 (Universe/Suppliers ladder hunks — re-home to
  exact method at issue-body drafting).
- Pitfalls: the cyclic guard's retry arms call an S2a-owned method — verify
  the hunk contract carves the method body correctly at cut time; recursion
  guard probes (empty/single-level/self-referential); regex exposure in the
  textual qualified-name readers; sibling-sweep the guard's re-finding class.

#### S2b-3 — auxiliary rungs (`s2b-3-auxiliary-rungs`, ≈1.2k)
- Files: WildcardInheritedMemberRungTest (259) MINUS the two S2b-2 cells;
  WildcardSameCompilationUnitExtendsTest (635); WildcardStaticImportKindGateTest
  (35); WildcardSamePackageNamesakeTest (29); ODSR's
  `gateInheritedAbstentionBlocksProven` (:274 — pins the inherited-abstention
  gate territory owned here; round-2 verdict); the Suppliers:94 kind-gate
  caller hunks for S2a's `directMemberEdgeValid` ride HERE or later (S2a
  lands the method body; the caller arrives with the kind gate); **Universe
  `levelInheritedVerdict` (Universe:360)** + the WBR:848 call hunk +
  `samePackageAdjudication` (Universe:27) and their supporting
  Universe/Suppliers/WBR hunks; Suppliers `prefixHierarchyKindResolving`
  (Suppliers:140, call site 122 — VERIFY at cut time that Suppliers:122's
  containing method rides this slice or an earlier one; the hunk contract
  must keep the method with its only caller).
- Deferred: multi-level inheritance chains, implements-clause/superinterface
  residuals (FLPATH-5124 policy work, per AGENTS.md).
- Pitfalls: the extends-clause test (SCUE) pins `firstNameVerdict` behavior
  owned by S2b-2 — the test rides here only because S2b-3 stacks after
  S2b-2; the inherited-member re-finding class (false-attribution residual)
  is the bot's favorite territory — sibling-sweep it.

### S3 — escape consult + annotation surface + routes (`s3-escape-consult-routes`, ~1.6k)
- Files: UnicodeEscapeStructureConsult (299), TextLayer09 (137+4),
  AnnotationSurfaceWildcard (211+164), **AnnotationSurfaceRegistry (2+3 — the
  18th main file's 5-line javadoc hunk)**, FrameworkRouteScanning (105+59),
  FrameworkRouteValues (72+62), EntrySurfaceCoverageLedger (21+33 — string
  literal only, no compile edge into the clique).
- Tests: the two Generated*SurfaceMatrixTest cells (7+9 each); the
  SkeletonTest escape/consult family hunks (cells 1159-1610, 1642-1669,
  1684, 1774-2353: unicodeEscapedWrapperHead, inLiteralEscape* family,
  loneFoldedBackslash, charLiteralEscape,
  **`foldedBackslashCharLiteralNeverDeclines` (:1576 — escape folding +
  consult re-adjudication, `escapedTrustUnDeclinesAtSeam`; wrongly S2a in
  the round-0 draft)**,
  fullyQualifiedEscapedAnnotationWithNoImportsKeepsValue (:1642 — round-2
  move: escape folding / canonical-fallback textual-channel residual),
  multilineTextBlock*, escaped wrapper family, multiUEscapeForm,
  directWildcardPathExtractsUnderProven (:2340 — round-2 move: the
  escaped-wrapper family's Cell 6f CONTROL, not a wildcard-leak cell);
  verify each cell's production-method territory at issue-body drafting).
- Threads: 5052243156 (type-use deferral). 01:03 findings: 5051453070
  (identifier-ignorable import chars — the fix lives at
  AnnotationSurfaceWildcard:133's `singleTypeImportFqns` call site; the WBR
  method body is S2b-2-owned, so if the probe forces a WBR change, land it
  on S2b-2 and rebase S3); 5051453074 (placeholder media drop →
  FrameworkRouteScanning).
- Deferred: #401 (type-use annotations in the structural signature); the
  media-row escaped-value manifestation.
- Pitfalls: ASW ↔ TL09 mutual edge forbids sub-splitting; the visitVariable
  FIELD/enum-constant/record-component signature extension is the
  blast-radius table; the self-nested @Path wrapper hygiene receipt; S3
  stacks AFTER S2b (ASW:132/221 → WBR compile edge) — do not cut first.

### S4 — capture harness (`s4-capture-consistency`, ~0.3k, stacking-independent)
- Files: tools/capture CandidateScanner/BindingScanner/ContainerSurface/
  FactoryProductRules, MiniFactory stub, the six lane tests
  (BootAndCandidateLaneTest 3+35, BindingRulesLaneTest 1+14,
  GenericMatcherLaneTest 1+14, FactoryProductLaneTest 4+34,
  AssemblyLaneTest 14+35) and **CaptureLaneSupport (46 — named here; its
  hunk rides this slice)**.
- Pitfalls: all six harness files ride together (empty-classpath compile
  enforcement); the merged-definition consistency fold and the
  abstract-template edge exclusion are the re-finding classes; carry the two
  A/B NPE probe receipts (CandidateScanner:129 / FactoryProductRules:413)
  in the PR body.

## The six 01:03 findings → slice mapping (verbatim territory)

- **5051453070** → S3 (AnnotationSurfaceWildcard:133 `singleTypeImportFqns`
  call site; WBR body is S2b-2 — cross-slice note in both contracts).
- **5051453074** → S3 (FrameworkRouteScanning).
- **5051453077** → S1 (PermitsAstIndex/text layers).
- **5051453082 / 5051453092** → S2b-1; **5051453101** → S2b-2 (Suppliers and
  Universe ladder hunk territories; re-home each to the exact method —
  against the RED/GREEN commit messages — at issue-body drafting, since the
  finding text names regions, not methods).

Quote each finding verbatim into the successor's issue body BEFORE cutting;
they live only in the PR #367 thread today.

## PR #367's fate

Close UNMERGED per the mid-review-loop rule; the ten live threads anchor to #367 and
cannot move. The reply batch (≥65s apart): one reply per thread stating the successor
issue and that the spec is restated verbatim there; #367's body gains the
successor-link block. Do NOT ask the bot to re-verify on #367.

## Risks

1. S2b-2 ~5.5k and S2b-1 ~4.3k (round-2 re-receipt after the sealed carve) —
   receipts hold only with loop-shape vigilance: >10 CodeRabbit rounds or a
   diff nobody can hold in mind ⇒ STOP and re-split per the AGENTS.md rule;
   never fix into the spiral. The stop protocol (close-unmerged + the ≥65s
   reply batch re-anchoring each live thread to its successor issue) applies
   to ANY successor that stops into a re-split, executed by that successor's
   cutter — not only to #367.
2. **Owner-veto flag (round-2, finding 1):** the S2a partial-ODSR carve is a
   review-directed resolution of the coverage-gap question, NOT an owner
   ruling — the owner may veto and prefer a different shape. Surface it in
   S2a's issue body before cutting.
3. Universe hunk contracts are load-bearing — the round-1 review found the
   round-0 projection wrong (scopedAbstentionTracesTypeParameter,
   hierarchyEdgesValid, levelInheritedVerdict, the phantom cell). Re-verify
   every method inventory against `git diff f33d3858..HEAD -- <file>` (NEW
   vs modified) before cutting each sub-issue.
4. SkeletonTest (1726) is split across four slices by cell family — its hunk
   contract is the most error-prone; enumerate each cell's production-method
   territory at issue-body drafting, not by file.
5. **Cut procedure for hand-carved hunks inside single git hunks (round-2,
   canonical, stated once):** apply-full-then-revert-by-method — apply the
   whole file's delta, then revert the method bodies belonging to later
   slices, verified by compile plus the slice's own cells; never hand-carve
   a diff hunk directly.
6. Suppliers:122 containing-method verification (S2b-3) is the one unresolved
   compile-order check flagged in this plan — resolve it before cutting
   S2b-3's issue body.
