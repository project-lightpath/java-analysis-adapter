# PLAN-428 — S2a: sealed hierarchy admission (rev 3, post round-2 review)

Spec of record: #428 body + PLAN-367-split S2a row (dba26e72), re-anchored by
method name. Owner rulings 2026-12-27 (comments 8124632784 / 8124677451 /
8124842847 / 8124860208): Proposal A wiring (static-lane live); S2-row issues
by fix-site; **B' predicate-level cells**. Round-1/round-2 adversarial reviews
folded (12 + 9 findings).

## What lands

1. **Universe**: `supplierEdgeValid`, `supplierSealedEdgeAdmits`,
   `sealedSuperinterfaceAdmits` (both overloads), `permitsEntryAdmitsSupertype`
   (signature grows `scanner`+`inProgress` for the D02 sibling sweep),
   `implementsNames` (both), `preparedHeaderOf`, `clauseNames`,
   `declaresRecordOrEnum`, `isAnnotationType`, `nearestPreKeywordTokenIsAt`,
   `declaresNonSealed` + `NON_SEALED_WORD`, `scopedAbstentionTracesTypeParameter`
   (body only; cyclic/retry callers stay S2b-2); the per-kind matrix in
   `extendingDeclarationHasSealedModifier` (:3506; main-shared — sweep main
   tests pinning all-kind `final`); #399's `extendsClauseOfFacts` (:1752) and
   `backEdgeNames` (:4420).
   **Visibility widenings (round-2 finding 3; visibility-only, receipted per
   the :4914–:4918 precedent)**: `parsedFactsAt`, `typeKind`,
   `superclassIsSealed`, `superclassIsFinal`, `compatibleSuperclassKind`
   private → package-private (frozen WBS cross-class calls).
2. **Suppliers**: `hierarchyEdgesValid`, `directMemberEdgeValid`,
   `directMemberEdgeNameValid` (both), `inheritedEdgeGatesValid`
   (**transplant-landed NEW method; lands package-private** for the B' cells; round-2 finding 2),
   `anySourceDeclaration`, `ExtendsClauseParse` + `parseExtendsClause`,
   `preparedHeader`, `factsExtendsClause`, `factsImplementsNames`,
   `presentButEmptyImplements`, `plainInterfaceWithImplements`,
   `sealedSuperclassPresent`, `clauseOfFactsOrTextual`; the frozen
   `onDemandSupplierPresent` delta (Proposal A) + its two call sites
   (static-lane live; **closure verified round-2 finding 5**: neither
   `binaryLookupHit` nor `typePrefixClassfiles` is in the delta).
   **Signature decisions**: keep main's `memberTypesOfName` 3-arg and
   `prefixAccessibleToImporter` `(SourceFile,String,String)` for the S2b-3-region
   callers (:128/:122 byte-identical); add `memberTypesOfName` 4-arg and
   `prefixAccessibleToImporter` **3-arg-int `(SourceFile,int,String)`** overloads
   (round-2 finding 4). `singleExtendsName` NOT transplanted.
   Kind-gate caller hunk at :94 stays S2b-3.
3. **Transplant procedure**: method-by-method FORWARD-PORT onto main — never a
   whole-file apply; S1a's merged `staticOnDemandSupplierReasons`/
   `addTextualSupplierReasons` bodies preserved (only the
   `onDemandSupplierPresent` calls migrate to the 6-arg form); Universe keeps
   main's `fullUniverseTypeFileInner` T-4-interim body (frozen T-6 form is S1b).
4. **TL12**: `enclosingPositionallyContainsOwner` + the `levelDeclaresMemberType`
   conjunct; carries #443 D19/D20 with an explicit #431 cross-linked residual
   receipt (transplant-required).
5. **Fixes folded at source**: D01 (spelling-set matcher by REUSE of
   `entriesNameSpellings`/`matchedEntrySpelling`/`dropPackagePrefix`), D02
   (`inferredPermitsAdmit` on the same-file permits-omitted arm, REUSE),
   D03 (extends-slice cap at top-level `implements`), D04 (superHeader build
   into the facts==null fallback), #399, #400, #404, thread 5052243161.
6. **#399 semantics (round-2 finding 1)**: `SupertypeEntry` gains
   `wildcardPresent` — set when the entry's type arguments contained a wildcard
   the spelling reduction stripped (`I<?>` → `I`); construction sites: the
   `supertypeEntry` builder + every PermitsAstIndex entry build. Consumers
   (`factsExtendsClause`, `factsImplementsNames`, `extendsClauseOfFacts`,
   `backEdgeNames`) treat a wildcardPresent entry as present-but-never-admitted
   → retain (same observable as extractable=false, presence preserved).
   RED cells: `wildcardArgumentImplementsEntryRetains`,
   `wildcardArgumentExtendsEntryRetains`, `wildcardArgumentBackEdgeRetains`.
7. **#400 cells**: declaration-identity dedup threaded through the interface
   multi-name extends loop, `sealedSuperinterfaceAdmits`'s per-name loop, and a
   shared resolved-set across extends+implements in `hierarchyEdgesValid`; the
   amendment cell `permitsOnOrdinaryInterfaceOriginalShapeRetains` (authored
   fresh). **#404**: permits-without-sealed reject in the interface arm's
   implements loop + the enumerated sibling sweep (`implementsNamesOf` :2644,
    `siblingClauseKindsClean` :2813, `siblingResolvesTo` :2892,
    `matchedClauseToken` :2941 — each fixed or receipted). **#399 construction
    (rev 4)**: the `WildcardTree` scan is RECURSIVE over the discarded type
    arguments (`Box<Pair<?,?>>` nests); set in `supertypeEntry` before the
    `cleanNameTree` descent (:517-:527's `ParameterizedTypeTree` branch
    discards them); the textual `render()` strings keep wildcards — only
    entry-based consumers change.

## Tests (B')

WildcardOnDemandSupplierRungTest CREATED with predicate-level sealed cells
(fixtures via the seam-harness scanner + `WildcardBindingUniverse.resolveDotted`;
direct `hierarchyEdgesValid`/`sealedSuperinterfaceAdmits`/`supplierEdgeValid`/
`inheritedEdgeGatesValid` calls; verdict assertions become admit/retain
booleans; same failure-mode names). Cell families (boundaries at cell edges,
round-2 findings 6–8):
- :1293–:1485 edge-gate family (`interfaceSuperclassTargetSupplierReasons`
  body ends :1485) — the PROVEN cells here (`samePackageSuperclassStaysClear`
  :1398) are **load-bearing predicate conversions** (rung 7 stub fails them at
  verdict level).
- :1894–:2019 direct-member family (`directMemberClearOverValidEdgeKeepsPrivateHiding`
  :1930 likewise load-bearing).
- :2022–:3280 sealed family.
- the five gap cells (:3280/:3312/:3351/:3386/:3425).
- :3459–:4209 spelling family MINUS `implementsDuplicateSupertypeRetains`
  (:3572), `typeVariableSuperclassIsNotBinaryOnlyMiss` (:3611),
  `multiNameExtendsKindsAdjudicate` (:4067),
  `binarySuperclassWithSourceNamesakeRetains` (:4209).
- `inheritedArmImplementsAsymmetryRetains` (:4238) — S2a, predicate-converted.
- **Single-static kind-lane cells** (`memberCarryingNonSealedPermittedSubclassClears`
  :2124, `memberCarryingNonSealedWithOrdinaryImplementsClears` :2162,
  `nonSealedInterfaceExtendsSealedSuperinterfaceClears` :2868,
  `classImplementingAnnotationTypeClears` :3351,
  `interfaceExtendingAnnotationTypeClears` :3386,
  `interfaceExtendsBinaryOnlyTargetClearsViaA6` :3425,
  `escapedNonSealedModifierReachesFactsArm` :3459): predicate-converted; the
  bind-level assertion is **receipted trivially-green at S2a** (the :94 kind-gate
  hunk is S2b-3) — each cell's PR-body row states it.
- **Reason-lane assertions dropped in conversion** (round-3 F2):
  `nonSealedOverOrdinarySupertypeRetainsTypeLane` :2261 /
  `...StaticLane` :2296 pin rung reason strings (`on_demand`) — rung
  machinery; the B' conversion keeps the retain assertion, the reason-string
  assertion lands with S2b-1's seam cells.
- **Exemption-guard halves receipted S2b-observable** (round-3 F3):
  `sameFileFinalSuperclassBehindDirectMemberRetains` :2684,
  `sameFileNestedFinalSuperclassRetains` :2716,
  `binarySuperclassWithSealedSuperinterfaceRetains` :3250 — the S2a predicate
  asserts the retain; the rung-level no-clear-over-reject guard rides S2b.
- NOT S2a: `blockLocalNamesakeBlocksProven` (:1493), the :1572–:1838
  gate/rung cells, `escapedExtendsInheritedMemberBinds` (:4276),
  `plainExtendsInheritedMemberBinds` (:4309),
  `headerErrorRetainsNeverNonTypeClear` (:4341) — S2b lanes.
  **Receipted out at RED_01 (round-3-F6 note)**:
  `blankPackageDottedImportPrefixRetains` (:3868 — the unnamed-package
  reject fires in the rung consult BEFORE any predicate; resolveDotted
  null-returns for the blank-package prefix, so the predicate pin cannot
  discriminate) and `inheritedArmImplementsAsymmetryRetains` (:4238 — the
  asymmetry lives in the inherited arm's no-extends `clause.implementsClause()`
  branch inside onDemandSupplierPresent; the fixture is fully legal so every
  predicate admits it) — both land verbatim with S2b-1's seam cells.
- WildcardQualifiedNameResolutionTest CREATED with
  `finalInterfaceSubinterfaceAbstains` + its two kind-matrix controls
  (`finalClassSubinterfaceControlResolves`, `recordPrefixImplementsSealedResolves`),
  pinned at predicate level.

## Build order

1. RED_01: cell files; run → record the failing set (compile stubs receipted).
2. GREEN_01: forward-port method-by-method with folded fixes; run to green.
3. REFACTOR_01; 4. EVIDENCE_01 (adapter-test, java-lint, adapter-coverage 85%,
   pinned 17.0.21.1+2); 5. OCR + R9a trial rider (breadth + family passes
   parallel in-round; derive-families.py from rules-b @ 8fc590e if canonical
   hasn't landed — provenance named in the trial record); 6. preemption +
   fixture passes; push; PR; @coderabbitai full review.

## Stop condition

>10 CodeRabbit rounds or a diff nobody can hold in mind ⇒ STOP and re-split per
AGENTS.md. Size ~3.5k receipted in the PR body (round-2 finding 7 receipts).
Baseline receipt: adapter-test green at 99d7a87c (BUILD SUCCESS, 6:21).
