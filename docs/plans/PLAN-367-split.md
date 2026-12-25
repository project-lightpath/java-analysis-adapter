# PLAN-367-split — the PR #367 split (owner ruling 2026-12-25: "I want this PR to be split as well")

Reference tree: the combed head of `t6-qualified-name-resolution` (gates green at
`afe46474`; the comb pass is behavior-preserving). Method: RESOLUTION-280's seven
load-bearing rules. Every successor opens as a sub-issue under #321 with its spec
verbatim BEFORE cutting; two adversarial review rounds on the issue bodies; hunk-level
ownership contracts on shared files; gates re-run at each successor's own hash.

## Compile-closure verdict

All 17 main files are one package; edges are package-private member calls.

1. **Binding clique (mutual, inseparable):** WildcardBindingUniverse ↔
   WildcardBindingSuppliers ↔ WildcardBindingResolution; all three →
   WildcardBinaryLookup; Universe/Suppliers → PermitsAstIndex,
   SourceMetadataScannerFileExtracts; Universe → TextLayer05;
   WildcardBindingResolution ↔ TextLayer12 (mutual).
2. **Text/permits base:** JavaSourceText, PermitsAstIndex,
   PermitsTypeDeclarations, FileExtracts, TextLayer05/08 — nothing references the
   clique; closure-clean as the base slice.
3. **Consult/annotation-surface/routes:** consult ↔ TextLayer09 ↔
   AnnotationSurfaceWildcard (mutual); consult → FrameworkRouteScanning;
   FrameworkRouteValues → FRS; ASW and EntrySurfaceCoverageLedger →
   WildcardBindingResolution (one-directional INTO the clique) — stacks AFTER S2.
4. **Capture harness:** fully independent; rides any order.

## The slices

### S1 — text/permits base (`s1-text-permits-base`, ~0.9k)
- Files: JavaSourceText (128), PermitsAstIndex (373), PermitsTypeDeclarations (24),
  SourceMetadataScannerFileExtracts (93), TextLayer05 (91), TextLayer08 (13).
- Tests: PermitsAstIndexTest, PermitsIndexQualifiedMigrationTest.
- Closure: compiles against main unchanged.
- Deferred absorbed: #383 (TextLayer05/08 comment-stripped readers:
  TextLayer16.hasExplicitMappingPath, JavacFrameworkQualifierFamilies.qualifiers,
  TextLayer18.qualifierNames); #403 (TL05 import matchers); thread 5052243153
  (the PLAN-321 import-exemption SUPERSEDED marker).
- Pitfalls: regex-for-Java-syntax class (per-site owner receipt or ImportTree
  migration path for every textual matcher); JavaSourceText segment arithmetic
  boundary probes (empty/single-char/prefix-overlap/exact-boundary);
  comment-escape threading (class-header raw vs method-block gap).

### S2a — sealed hierarchy admission (`s2a-sealed-admission`)
- Files (hunk-level contracts): Universe admission/sealed hunks
  (extendingDeclarationHasSealedModifier, sealedSuperinterfaceAdmits,
  supplierSealedEdgeAdmits, permitsEntryAdmitsSupertype); Suppliers
  (directMemberEdgeNameValid abstain arm, scopedAbstentionTracesTypeParameter
  consumers); TextLayer12 (rowEscapeDeclined composition).
- Cells: finalInterfaceSubtypeAbstains /
  finalInterfaceSubinterfaceAbstains (thread 5052243161),
  implementsDuplicateSupertypeRetains, typeVariableSuperclassIsNotBinaryOnlyMiss,
  typeParameterHeadBinaryCarveOutKeepsAbstention,
  plantedBinaryBackEdgeIsNotCyclic, foldedBackslashCharLiteralNeverDeclines.
- Threads: 5052243161.
- Deferred: the Universe extends-header comment-stripped window (#383 fourth
  reader); WBU sibling-divergence NOTE; token-local `non - sealed` (#264);
  the consult whole-unit comparison follow-up; the R4 re-verification from #368.

### S2b — the qualified-name resolution ladder (`s2b-qualified-ladder`, ≈6-8k — the plan's central strain)
- Files: remaining Universe hunks (firstNameVerdict, lexicalScopeType enclosing
  consult, qualifiedBackEdgeCyclic + retry arms); Suppliers
  (prefixHierarchyKindResolving, onDemandSupplierPresent);
  WildcardBindingResolution (the rungs); WildcardBinaryLookup.
- Cells: WildcardQualifiedNameResolutionTest, WildcardSameCompilationUnitExtendsTest,
  WildcardStaticImportKindGateTest, WildcardSamePackageNamesakeTest, the non-S2a
  rung cells.
- Threads: 5043574364, 5023133839; the ladder-territory 01:03 findings.
- Deferred: the ~30-line recipe parametrization; the Universe round-mentions trim
  (rebase-confirm zero remaining).
- Order: rebases onto S2a's merged main; Universe/Suppliers hunk contracts keep
  the diffs disjoint by method.

### S3 — escape consult + annotation surface + routes (`s3-escape-consult-routes`, ~1.25k)
- Files: UnicodeEscapeStructureConsult (303), TextLayer09 (141),
  AnnotationSurfaceWildcard (375), FrameworkRouteScanning (164),
  FrameworkRouteValues (134), EntrySurfaceCoverageLedger (54).
- Tests: the two Generated*SurfaceMatrixTest cells.
- Threads: 5052243156 (type-use deferral).
- Deferred: #401 (type-use annotations in the structural signature); the
  media-row escaped-value manifestation; the consult-territory 01:03 findings.
- Pitfalls: the mutual consult↔ASW↔TL09 edge forbids sub-splitting; the
  visitVariable FIELD/enum-constant/record-component signature extension is the
  blast-radius table; the self-nested @Path wrapper hygiene receipt.

### S4 — capture harness (`s4-capture-consistency`, ~0.5k, stacking-independent)
- Files: tools/capture four files + MiniFactory stub + the six lane tests.
- Pitfalls: all six harness files ride together (empty-classpath compile
  enforcement); the merged-definition consistency fold and the abstract-template
  edge exclusion are the re-finding classes; carry the two A/B NPE probe receipts
  (CandidateScanner:129 / FactoryProductRules:413) in the PR body.

## PR #367's fate

Close UNMERGED per the mid-review-loop rule; the ten live threads anchor to #367 and
cannot move. The reply batch (≥65s apart): one reply per thread stating the successor
issue and that the spec is restated verbatim there; #367's body gains the
successor-link block. Do NOT ask the bot to re-verify on #367.

## Risks

1. S2b exceeds the ~2k rule even after the a/b split — if its loop shows the
   loop shape (>10 rounds), split the ladder rungs further; never fix into the spiral.
2. The six 01:03 findings exist only in the PR thread — quote verbatim into the
   sub-issue bodies BEFORE cutting (captured in the split working notes).
3. Gates are hash-anchored: every successor re-runs the full gates at its own head;
   #367's receipts do not transfer.
4. Universe hunk contracts are load-bearing — verify the method inventory against
   the actual diff hunks (not this plan's grep projection) before cutting.
5. Cell-to-slice assignments are projected — re-home every cell by method name
   against the RED/GREEN commit messages during issue-body drafting.
