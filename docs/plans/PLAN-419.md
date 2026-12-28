# PLAN-419 — S2b slice 1b: the escape-guard family's DECLINE CORRECTION

Issue #419 (stacked on merged 1a, `a2786c07` = PR #437's merge). The
B-arm of the staged decline-first A/B trial; slice 1a's frozen register
(`docs/resolutions/RESOLUTION-418.md`) is the A-baseline. The trial
mechanics govern and are measured: R10 REFACTOR gate, R11 construct-class
subtraction, D2 probe-receipt dispositions, monotonicity keyed on
`findings_new`, corroboration-scoped exit (>=2/4 + every HIGH
probe-verified), 12-round cap.

## 1. Scope — derived against merged main (`a2786c07`)

The issue's figures predate 1a's merged retry round, which threaded the
wholesale decline and its consumer census across the host arms. Every
#419-listed arm already covered on main gets a one-line receipt here;
nothing covered is re-implemented.

**COVERED (no diff, receipts):**
- MintArbitration escape conjunct — landed 1a
  (`MintArbitration.wildcardSimpleNameAdmitted:416`:
  `return !MintArbitrationImportGuards.unicodeEscapePresent(
  scanner, file)`).
- QCR escape decline — landed 1a, first conjunct of
  `qualifiedCanonicalRootShadows` (`unicodeEscapeOutsideImports`,
  `QualifiedCanonicalResolution:119-122`).
- RepositoryLayer same-package / super-file / requesting-file arms —
  landed 1a (`queryAdmissionEscapeReach`, `queryAnnotated`'s
  same-package arm, `inheritedQueryMemberType`'s super-file arm).
- TL21 owner/parent admits, TL09 Proxy admit, TL14 on-demand arm —
  landed 1a (the `unicodeEscapePresent` fail-closes before the
  on-demand consults).
- Wholesale-decline consumer census — landed across 1a's retry rounds:
  route paths (FrameworkRouteScanning x2), media (FrameworkRouteValues),
  Spring class path, condition/profile (FrameworkConditionProfileValues),
  qualifier seam (JavacFrameworkQualifierFamilies), bean-facts abstention
  (BoundedFrameworkModelSpringFacts).
- Escape-free control twins — landed 1a
  (`escapeFreeBareProxyOnDemandOwnerResolutionKeepsTheAdmit`,
  `escapeFreeOnDemandReferenceResolutionKeepsTheAdmit`, the
  escape-free @Query shadow controls (two cells carrying twin arms),
  `escapeFilePrimitivesResolveBeforeTheDecline`,
  `escapeDeclinedParentFailsOwnerLookupClosed`, the
  `escapeDeclinedQualified*` route/media family).
- k432 (FEFT) — MAIN-behavior variant on main, stays untouched.

**THE REMAINING DELTA (this slice):**
1. The TL12 escape conjunct — the simple-name `@Produces` admit arm is
   FAIL-OPEN on escape-bearing files (receipted in-tree at
   `SourceMetadataScannerTextLayer12:466-481`; scope anchor: the #419
   issue body's own Main list, "TL12 escape conjunct").
2. The MintArbitration DECLINE-CORRECTION javadoc sentences (always-run
   principle + family census + the MME one-line citation).
3. The seven consuming cells across the four contract homes.

**Boundary note (the COMPILED_CLEAN clause):** the 1a plan's OUT boundary
worded item 2 as "the ... sentences that reference the COMPILED_CLEAN
skip set". No compiled-state skip set exists at this stack position
(2a's surface, `JavacSourceSymbolIndex.CompiledState` absent from main,
verified by search) — a javadoc referencing it would claim machinery
that does not exist (lens 5). This slice lands the tree-true form
(always-run principle + census); the skip-set sentence rides #420, whose
own issue text carries the constraint ("the escape guard NEVER enters
the skip-set"). Content preserved, landing position derived from the
stack.

**Mixed-staging twins (the issue's mixed-staging note):** the escape-variant
twins of 1a's mixed cells (k432's `\u0040` form) land after 2a's stub
variant by the note's own ordering ("after 1a's main-behavior variant
and 2a's stub variant") — NOT in this slice, which stacks before 2a.
The four-home cell list governs; no fifth home.

## 2. Production changes (GREEN, ~35 lines)

### 2.1 TL12 — the `wildcardDependentAdmit && unicodeEscapePresent` conjunct

`cdiProducerAnnotation`'s simple-name arm gains a FINAL conjunct
(re-derived against main's pre-Phase-B shape; the reference tree's
Phase-B form carries the COMPILED_ERRORS conjunct this tree cannot):

```java
boolean wildcardDependentAdmit =
    importsCdiProducer(file)
    && !SourceMetadataScannerTextLayer05.explicitCdiProducerImport(file);
...
&& !(wildcardDependentAdmit
    && MintArbitrationImportGuards.unicodeEscapePresent(scanner, file))
```

- Blanket `unicodeEscapePresent` (NOT the ImportTree-facts view): the
  threat is an escape-folded single-type import shadowing the wildcard
  — invisible to the arm's raw conjuncts (relevance, shadow arms,
  unparsed probe all read unfolded text), so the outside-imports view
  cannot cover it. Mirrors
  `MintArbitration.wildcardSimpleNameAdmitted:416` (the arbiter's own
  always-run conjunct). DELIBERATE CHOICE, one line: the over-decline
  residual (a benign escape declines a file's admits) is BY DESIGN —
  never a false DEFINITE; closure #409.
- NO scanner-null gate: the guard reads the FILE's raw source; the
  NULL-SCANNER degradation call shape still fail-closes
  (`unicodeEscapePresent` accepts null and computes directly, MAIG's
  null routing).
- The QUALIFIED contains arm stays ungated here — covered by QCR's own
  always-run decline (landed 1a).
- The existing fail-open comment block (`:466-481`) is REWRITTEN as the
  conjunct's contract: decision-first, the interim-deadness receipt, the
  explicit-import stays-ungated contract (m2b's), and the QCR coverage
  pointer. The interim-deadness receipt is honest about the choice: the
  conjunct's discriminating cells (m2c/m2e) ARE re-derivable at this
  stack position (k357u's precedent extracts the producer block via
  `SourceMetadataScanner.methods(file)`; the mirror pins re-derive via
  `JavacSourceSymbolIndex.of(context).errorCodesFor(...)` — both on
  main), but the issue's four-home cell list and the mixed-staging
  ordering (the twins land after 2a's stub variant) govern — the
  deferral is a scope/staging choice, never an impossibility. Until
  #420, probe 5 (§5) is the conjunct's ONLY discrimination receipt.
- Line coverage: existing non-escape calls line-cover the conjunct;
  only its true-arm stays dead until #420's cells — the same
  interim-deadness pattern 1a receipted for its own conjuncts.

**Decline-consequence census (the diff's one new guard):** production
consumer set = `FrameworkBeanScanning.isProducer` (single consumer,
verified by reverse-reference query) → producer registration → bean
facts. A declined admit = a MISSED producer fact (miss-direction,
safe); no inverted/veto consumer exists on this path (ArcVetoScanning
consumes `wildcardSimpleNameAdmitted` + canonical occurrences, not
`cdiProducerAnnotation`). Miss-direction receipted as the family's
over-decline class (#409); #444 row 4 (sourceAnnotations) is the same
miss family's downstream face.

### 2.2 MintArbitration — the DECLINE CORRECTION javadoc

Appended to the UNICODE-ESCAPE FAIL-CLOSED paragraph of
`wildcardSimpleNameAdmitted`'s javadoc, as its own paragraph AFTER the
residual block (never between the fail-closed description and the
residual chain — the enumeration's flow stays intact), tree-true:

- ALWAYS-RUN + principle: the drop is ALWAYS-RUN by construction on
  this tree — the raw import scans are blind to escape-folded
  spellings and no verdict about the file's decoded semantics can
  restore their sight, so the guard never conditions on one. (The
  skip-set contract sentence itself rides #420 with the machinery,
  per §1's boundary note — the landed javadoc names no compiled-state
  machinery.)
- Family census (true exactly when the TL12 conjunct lands — GREEN
  atomic), worded PER-VIEW (lens 5: two of the three sites are
  facts-gated on this tree — an import-position escape does NOT decline
  there, by 1a's own receipted design): the producer admit's
  wildcard-dependent arm (`cdiProducerAnnotation`) declines on the
  BLANKET view (any eligible raw escape); QCR's root-shadow consult and
  the repository layer's wildcard `@Query` admission decline on the
  FACTS-GATED view (an escape outside import territory — and on a
  null-facts file, the degradation lane, any escape at all: the
  facts-gated view keeps the whole file blind there). An
  escape-bearing requesting file declines the wildcard-dependent admit
  at each, under its own view.
- The MME citation, ONE line, forward-looking (the machinery is absent
  from this tree — the sentence must not claim it exists): the
  mirror-member table's wholesale escape decline is the same family
  (3a, #422 — not yet in this tree).

## 3. Cells (the seven; reference tree = specification, re-derived)

| # | Home | Cell | Guards consumed (empirically re-derived at RED_01; sabotage-verified) |
|---|------|------|------------------------------|
| 1 | DeclaredCandidateLiteralDollarTest | `escapeShadowedBareProxyOnDemandOwnerResolutionDeclines` | TL21:148 (the wholesale owner-lookup decline) — NOT TL09:143 as first derived: the sabotage of :143 left the cell green; the resolution never reaches knownOwnerType's Proxy arm |
| 2 | DeclaredCandidateLiteralDollarTest | `escapeShadowedOnDemandReferenceResolutionDeclines` | TL14:165 (the 2-arg on-demand decline) — RE-DERIVED: the reference's escaped-import shadow premise is superseded by the folded import matcher (the escaped import resolves on every observation); the cell pins the benign-escape decline + the folded-matcher precedence arm |
| 3 | SpringDataDelegationLadderTest | `escapedSameCompilationUnitQueryTypeDeclinesTheWildcardImport` | the ABSTENTION's reach requesting term (RepositoryLayer `queryAdmissionEscapeReach`) — the admission's own requesting guards alone leave the cell green (the arm-parity rule: the abstention carries the decline independently); assertions re-derived to the merged abstention family (proxy callee, UNRESOLVED, the machine-readable diagnostic) |
| 4 | SpringDataDelegationLadderTest | `escapedInheritedQueryMemberTypeDeclinesTheWildcardImport` | `inheritedQueryMemberType`'s super-file escape conjunct; abstention-family assertions |
| 5 | SpringDataDelegationLadderTest | `escapedSamePackageQueryTypeDeclinesTheWildcardImport` | `queryAnnotated`'s sibling blanket arm; abstention-family assertions; the BENIGN-ESCAPE arm is COVERED on main by `escapeDeclinedQueryAbstainsInsteadOfDefiniteCrudBacking` (receipted in the cell's javadoc) |
| 6 | WildcardBindingSkeletonTest | `escapedStaticImportBesideSingleTypeDeclinesAtTheSeam` | RE-DERIVED (pre-registered contingency 2 applied): the seam declines via the kind-consult channel (`static_import_kind_unresolved`); the route VALUE lane admits the javav-grounded values (`/api/items`) with the `route_values_wildcard_ambiguous` marker — BOTH visibility channels pin |
| 7 | WsQualifiedAnnotationNameTest | `qualifiedCanonicalConsultDeclinesEscapeBearingFiles` | QCR escape decline (null-scanner) + TL18 tier-3 family |

**Cell 6 — the seam re-derivation (mandatory; the reference assertion
cannot transplant):** the reference cell asserts the
`unicode_escape_present` reason, but that reason's gate (WBR:426) rides
`unicodeEscapeOutsideImports` and the fixture's escape sits INSIDE the
escaped static import line — import territory on a facts-bearing file,
so the gate never fires. Static trace of main's ladder for this shape:
the escaped static import enters the kind consult; the
`static_import_kind_unresolved` abstention (WBR's kind consult) degrades
the import arm → **UNPROVABLE via the kind-consult channel, never
`unicode_escape_present`**. The cell pins the OBSERVED verdict and the
OBSERVED reason snapshot (probe at HEAD, quoted); the no-route-fact
assertion re-derives against whichever guard carries it on main (the
blanket FrameworkRouteScanning `:179/:521` arms or the seam — QCR:119 is
facts-gated and does NOT fire for an import-position escape). Dedupe
read against `foldedStaticImportCompetesAndAbstainsTheCanonicalProof`
and `foldedStaticStaysInTheLaneWhileThePlainFormsDiscard` — pin the
channel, never a sibling re-derivation. PRE-REGISTERED CONTINGENCIES:
(1) if the probe shows a MINT (a verdict over a CU javac rejects), that
is a fabricated-DEFINITE defect and becomes an explicit GREEN_01
production item — it cannot arrive as a surprise inside the fix commit;
(2) if the route fact mints at `"/api"` (the no-route assertion's
carrier does not fire), the cell's route arm re-derives against the
observed carrier or the arm drops with the seam verdict as the sole
pin — never an unsanctioned production change.

- Reference-vs-main diff verified: the seven are EXACTLY the four-home
  @Test-method delta (method-name comm, reference `2232bdbe` vs
  worktree). The transcription also carries the Skeleton home's seam
  helpers — THREE absent (`seamAdjudication`, `seamMirror`,
  `seamContext`, reference WildcardBindingSkeletonTest:103-146, ~40
  lines); `seamVerdict` EXISTS on main (WBS:92-120, inline, 15 in-tree
  callers) and is REWIRED to delegate to the new `seamAdjudication`
  (behavior-identical; the reference's own shape; receipted per the
  AGENTS placement rule). The escape cell calls
  `seamAdjudication`/`seamMirror`, and every production dependency they
  consult exists on main
  (`WildcardBindingResolution.Site`/`adjudicate`,
  `AnnotationSurfaceRegistry.row`/`Kind.ROUTE_METHOD_VALUE`/
  `canonicalSet`, `JavacSourceSymbolIndex.of`), so the transcription
  is mechanical. The helpers land in the SAME commit as the escape
  cell (the classification protocol cannot run without them); the 15
  existing `seamVerdict` callers keep their shape (the delegation is
  internal).
- Compile-health premise: ONE line per cell where discrimination
  depends on it — the mirror pins (`errorCodesFor(...)` isEmpty /
  contains) are the premise lines; no probe narratives (the issue's
  pitfall).
- Fixtures: escaped spellings `\u0050roxy`, `\u0051uery`, `\u0061ux`,
  `\u0050ath` — all odd-backslash + u + hex, ELIGIBLE under MAIG's
  grammar (verified against the scan; the RED run is the empirical
  receipt).
- Classification protocol: run all seven at HEAD. FAILERS ride RED_01
  (quoted failures); PASSERS are KEEPERs riding GREEN atomically with
  the conjunct (1a's k353c precedent — verified-passing cells never
  ride a RED commit). For the seven cells' specific guards the
  true-arm execution status in the suite is unknown until the run (the
  interim-deadness pattern; other 1a guards' true-arms DO execute via
  their own escape-bearing cells — `arcMethodVetoEscape...`,
  `classLevelWildcardVetoedWithEscapeStillEmits`,
  `escapeSpelledMemberNamesakeBesideProvenImportDeclines` — so no
  broad claim is made) — a failure is a live possibility the run
  decides, never inspection.

## 4. The #444 boundary receipt (disjointness, frozen)

Every #444 row family, why no #419 cell family touches it:

| #444 row | Why disjoint from #419's cells |
|----------|-------------------------------|
| Parameter-path qualifier drop | TL18→TL19 parameter consult's silent empty; #419's WsQANT cell pins `qualifierNames`' tier family at the capture, never the parameter seam; #444's pin lives in JavacQualifierDeclineAuthorityTest |
| beanKind precedence | BeanCandidate kind precedence; no #419 cell asserts bean kind (SpringData cells assert delegation callee/certainty) |
| @Primary marker loss | `bindingPreference` markers; no #419 cell asserts primary markers |
| sourceAnnotations miss | producer source-annotation emptiness; no #419 cell asserts sourceAnnotations (the conjunct's decline direction IS this miss family — receipted §2.1) |
| Value-less ignorable over-decline | route/media suppression lanes; pinned on main by 1a's `escapeDeclinedQualified*` cells; #419's Skeleton cell pins the WBR binding-seam decline, a different seam |
| Route-scan escape diagnostic | owner-gated scan-level diagnostic design; #419 adds no scan-global diagnostic (acceptance) |

Nothing in the enumeration makes any #444 row REQUIRED for #419; #444
stays out entirely (owner ruling).

## 5. Probes (empirical, none by inspection)

1. The seven cells at HEAD — per-cell RED/KEEPER classification, quoted.
   RESULT (fresh-class runs): ALL SEVEN PASS at HEAD — KEEPERs riding
   GREEN atomically; no RED commit exists (the plan's §6 protocol).
   PROCESS RECEIPT: `surefire:test` without a preceding recompile
   serves STALE classes — three probe runs and one "passing" report
   read during RED_01 were stale-class artifacts (the paren-balance
   defect in the conjunct compiled only in the sabotaged state, and
   a stale report was misread as the with-conjunct probe passing);
   every observation since is clean-build-verified, and the gate
   runs use the full lifecycle.
2. Sabotage matrix: one stash-run per KEEPER cell (its named guard
   disabled, the cell observed failing, the guard restored) — the
   discrimination receipt, quoted per cell. Targets (EMPIRICALLY
   CORRECTED where the run decided): cell 1 → TL21:148 (TL09:143
   sabotaged GREEN — the resolution never reaches the Proxy arm);
   cell 2 → TL14:165; cell 3 → the reach's requesting term
   (queryAnnotated's requesting guards sabotaged GREEN — the
   arm-parity rule: the abstention carries the decline);
   cell 4 → the super-file escape conjunct in
   `inheritedQueryMemberType`; cell 5 → `queryAnnotated`'s sibling
   blanket arm; cell 6 → the kind-consult UNKNOWN arm (WBR);
   cell 7 → QCR:119-122. ALL SEVEN FAIL under their sabotage
   (receipts in GREEN_01's commit message).
3. The WBS seam probe (cell 6): the verdict AND reason snapshot at HEAD
   (expected per the static trace: UNPROVABLE via the kind-consult
   channel, never `unicode_escape_present`); the no-route-fact
   assertion's carrying guard identified; the mint contingency
   pre-registered in §3.
4. Fixture compile probes: every positive-control fixture
   probe-compiled under the pinned JDK 17.0.21.1 (the escape fixtures
   decode legally; the cells' mirror pins are the in-suite receipts).
5. The conjunct's arming probe (RECEIPTED, both directions): a
   scratch predicate-surface probe (deleted before commit) ran the
   m2c fixture shape through `cdiProducerAnnotation` — WITH the
   conjunct all three arms hold (ARMING declines; the escape-free
   control admits; the EXPLICIT-import escape file stays ungated,
   m2b's contract); with the conjunct disarmed the ARMING arm fails
   (`expected: <false> but was: <true>` — the fail-open mint). The
   conjunct's ONLY discrimination receipt until #420.
6. Sibling sweep: EVERY wildcard-dependent admit site enumerated and
   receipted — arbiter `MintArbitration:416`, QCR `:119`,
   RepositoryLayer's EIGHT consult sites (`:158`, `:200`, `:218`,
   `:228`, `:300`, `:306`, `:330` — :330 the deliberate redundant
   requesting guard, receipted in-tree; :158's separateness receipt is
   the arm-parity drift rule vs :200 — and `:447`), WBR import arm,
   TL12 conjunct (this slice), AND the 1a-landed arms the sweep must
   re-verify: TL09 `:133/:143/:153`,
   TL14 `:165`, TL21 `:64/:111/:148/:214`. The DECLINE/veto consumers
   (FrameworkRouteScanning `:179/:521`, FrameworkRouteValues
   `:448/:462/:495/:542`, FrameworkConditionProfileValues `:90`,
   JavacFrameworkQualifierFamilies `:235`, ArcVetoScanning
   `:121/:179`) are out of the sweep class by direction (declines,
   never admits). The sweep closes with zero ungated admit sites.
7. Javadoc claims audit: every census sentence's named site carries
   its guard at GREEN (grep-verified per edit).
8. saga-detector (session-side harness at
   `~/.config/opencode/plugins/saga-gate/saga-detector.py`, not a
   repo-resident tool): zero src hits outside one-line pointers.

## 6. TDD commit plan

- **RED_01**: the failing cells among the seven (quoted failures). If
  ALL seven pass at HEAD, no RED commit exists — the receipt rides
  GREEN_01's message (the KEEPER classification is the observed result).
- **GREEN_01**: TL12 conjunct + comment rewrite + MintArbitration
  javadoc + MME line + the KEEPER cells + fixes for any RED failers.
- **REFACTOR_01** (R10 gate): Form A restructuring or Form B
  examined-and-cleared rows over the batch-grown methods; full suite
  green.
- **EVIDENCE_01**: gates, probes, ensemble receipts, the trial
  measurement row (findings_new trend vs the A-baseline register).

## 7. Gates / acceptance

Six gates EXIT 0 (`make adapter-test`, `make java-lint` with re-derived
baseline, `make adapter-coverage` 85% floor, `make java25-e2e`, `make
supply-chain-scan`, `make license-inventory`); no scan-global
diagnostic added; saga-detector zero; OCR ensemble per the
corroboration-scoped exit; PR ~0.5k. JDK 17.0.21.1+2 pinned;
Maven 3.9.11.

## 8. Residuals (decline-direction, receipted)

- The over-decline residual (benign escapes decline a file's admits) —
  BY DESIGN, closure #409.
- The conjunct's true-arm dead until #420's m2 cells — interim-deadness
  receipt at the conjunct; probe 5 is its only discrimination receipt
  until then.
- The COMPILED_CLEAN skip-set sentence rides #420 (§1 boundary note).
- The mixed-staging escape twins ride the post-2a slice (§1), carrying
  two receipts forward: b3 (the arbiter conjunct's benign-escape
  DIRECTION pin — nothing on main or in this slice pins it until then)
  and the k432 escape twin (the ResourceDefault enrichment's escape
  decline). Carry-forward fact for that twin: the enrichment is NOT
  double-guarded — `JavacFrameworkQualifierFamilies:235` sits in the
  qualified SPRING_BEAN family, and the wildcard-only @Resource
  enrichment's decline rides `MintArbitration:416` ALONE (via
  `wildcardResourceAdmit`; `resourceAnnotationDeclared` requires an
  explicit canonical import and is provably false there) — the sabotage
  probe isolates a single guard.
- Cross-file declaration blindness (the ignorable-blind family) —
  pre-existing, tree-wide, #302's owner decision.
