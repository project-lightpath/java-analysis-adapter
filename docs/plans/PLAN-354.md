# PLAN-354 — S2b: producer-arm consult wiring + QCR (slice 3 of 5, re-derived against main @ 028a64b1)

Parent #302. Spec of record: docs/design/producer-001-producer-evidence-admission.md
(ACCEPTED per owner ruling 2027-01-01; the DRAFT→ACCEPTED flip rides PR #499).
Binding: DD-001 (javac-first), DD-002 (arm-parity decline), the #302 charter
(PLAN-302 §D1–D5), the #354 issue body. Branch: `s2b-354-producer-arm`, off
origin/main @ 028a64b1. Landing order: PR-D → S1 → S2a → **S2b** → S3b (#355)
→ S3a (#356).

## 0. The re-derived delta (why this plan's scope is smaller than the body's)

The issue body was written against the PRE-SPLIT tree; its anchors are
re-derived here against main BY SYMBOL (the body's own instruction). What the
body lists as production hunks is, at main @ 028a64b1, ALREADY LANDED — most
of it via PR #437 ("S2b slice 1a: QCR + producer-arm consult wiring", #418,
merged 2026-12-28) and its successors:

| Body item | State at main | Evidence (symbol) |
|---|---|---|
| QualifiedCanonicalResolution, whole file | LANDED (upgraded form: Verdict tri-state, facts-gated decline, scannerArmedRootShadow) | `QualifiedCanonicalResolution.qualifiedCanonicalRootShadowVerdict`, `cuTopLevelTypeNamed`, `crossFileSamePackageNamesakeShadowsWildcard` |
| TL12 (i) cdiProducerAnnotation signature (scanner param) | LANDED, relocated to `CdiProducerAdmission.cdiProducerAnnotation(scanner, file, ownerTypeName, memberName, block)`; TL12 keeps a thin delegate (`:510`) | `FrameworkBeanScanning:214` call site passes the scanner |
| TL12 (ii) both MintArbitration consults | LANDED (relocated): `staticImportShadowsSimpleName` + `unparsedImportMentions` inside CdiProducerAdmission (`:155`, `:161`) | both fileScoped-memoized in main |
| TL12 (iii) #302 D4 conjunct | LANDED: the inherited member-namesake conjunct in CdiProducerAdmission (`:84-86`, BODY-scoped IncludingSelf) | PLAN-418:175 names it |
| TL12 (iv) three QCR sites (:91 canonical arm, contains arm, :380/:397) | LANDED, relocated: canonical arm at TL12 `:172` (OccurrenceQuery form), contains arm + cuTopLevelTypeNamed/crossFile in CdiProducerAdmission (`:58`, `:118-121`, `:81-83`) | main's forms are RICHER than the reference (ghost guard, decline correction) |
| TL12 (v) removal of S1-synthesized inline topLevelProduces filter | LANDED/NEVER-PRESENT: CdiProducerAdmission `:58` consults `QCR.cuTopLevelTypeNamed` — no inline filter exists on main | — |
| ASW QCR consult hunks (ladderTrustedArguments, trustedOccurrences) | LANDED (upgraded: verdict form + `qualifiedOccurrenceBacked` ghost guard, T-4/T-5 rungs) | `AnnotationSurfaceWildcard:124-129`, `:284-289` |
| Signature cluster (atomic): cdiProducerAnnotation signature + FrameworkBeanScanning.isProducer call-site + spacedWildcardImportArmsAndDisarmsTheProducesShadow + k182b/k190 | LANDED | `FrameworkBeanScanning:214`; `WsQualifiedAnnotationNameTest:1557`; `FrameworkEntrypointFactsTest:25390` (k182b), `:25462` (k190QualifiedProducesBypassesInheritedShadow) |
| BFM #340 hunks | ZERO remain for this slice — see §2 | merge-base a0663e41 diff has exactly two hunks |

What REMAINS (this plan's scope), all verified missing from main by symbol:

1. Cells `k203`, `k203u`, the `staticImportShadows` harness, `k346`, `k347`,
   `k352` (+ k352c riding parent), `k356`, and k357's registry-lane twin
   (assertion-internal arm riding k357) — `FrameworkEntrypointFactsTest`.
2. The TextLayer12 QCR-relocation javadoc re-audit (the delegate's javadoc
   still carries the pre-relocation admission prose with stale referents —
   e.g. "The top-level arm uses anyMatch, NOT noneMatch" describes an arm
   that now lives in `QCR.cuTopLevelTypeNamed`).

Estimated size: ~0.6k (the reference blocks sum to ~620 lines before the
`scannerFor` adaptation saves ~18 harness lines, plus ~15 javadoc lines) —
far under the ~2.2k ceiling; the body's ~1.65k estimate priced the hunks
that #437 already landed. No relief valve needed.

Plan review round 1 (adversarial subagent, fresh context) folded: the §0
symbol table and §2.1 boundary verified clean; the §3 mutant receipts for
k346/k352 were false (corrected below — findings 1-2), plus six
prose/anchor fixes (findings 3-9).

## 1. Requirements (re-derived)

R1. Every cell the body names exists on main by method name, discriminating
    (a named line-level defect each cell catches, mutant-receipted), or the
    gap is escalated — never silently dropped.
R2. Cell prose is audited against THIS tree: every javadoc claim the
    transplanted cells carry is re-verified against main's symbols (the
    reference tree's `holderMemberTypeCanBind` seam no longer exists — main
    publishes `staticImportShadowsSimpleName`/`staticImportTriState`; the
    k203u harness javadoc is rewritten to name the current seam).
R3. The signature cluster stays ATOMIC — already-landed pieces are not
    touched; the harness+k203+k203u triple lands together (k203u consults
    the seam k203 pins end-to-end).
R4. No production behavior change except the javadoc re-audit (prose only).
    Any cell observed RED on transplant is a REAL defect: stop, RCA, minimal
    fix under this slice's charter, mutant-receipt.
R5. Receipted residuals cite PR-D/#302 by link; no "bounded by contrivedness"
    claim lands without its probe receipt (k346/k347's dot-count shapes,
    k353u's spacing — probe-receipted at transplant time).
R6. javac-first for any Java-syntax question; JavacTask.parse(), never
    task.analyze() (no parser work is anticipated — cells pin landed
    behavior; the ruling binds any RED investigation).

## 2. Design

### 2.1 BFM carries ZERO hunks in this slice (boundary derivation)

The #340 BFM diff (merge-base a0663e41 → 243-c-fresh-build) has exactly TWO
hunks: (A) one contiguous hunk `@@ -133,11 +133,25 @@` carrying BOTH the
producerEvidenceOwners local+call AND the memberGatewayAllows call-site args
(producerEvidenceOwners + the D3 witness supplier — compile-coupled to
`FrameworkInjectionScanning` hunk B, the memberGatewayAllows signature + D2
arm, which #356's body owns explicitly: "FrameworkInjectionScanning hunk B:
the memberGatewayAllows signature + D2 arm (:249-317)"; "BoundedFrameworkModel
hunk 1: the producerEvidenceOwners call"), and (B) `@@ -824,6 +838,12 @@` —
the D1 wildcardMint marker render, which is on main (BFM:835, landed with the
#370 marker wiring). Main's memberGatewayAllows is the 6-param signature
(FIS:246-252) called with 6 args (BFM:138-144); landing hunk A on S2b would
not compile. OPEN QUESTION Q1 for the owner (§6) — the body's "BFM remaining
hunks EXCLUDING hunk 1" reads as hunk A's args under the pre-split tree; this
plan derives the S2b-landable remainder as empty and asks the owner to
confirm the slice boundary instead of breaking the S3a compile unit.

### 2.2 Cell transplants (FrameworkEntrypointFactsTest)

Placement anchors (by symbol, main's current order):
- k203 → immediately before `k203bForeignSingleTypeImportDeclines` (:20829);
  harness + k203u → after k203b (ref order: k203, k203b, harness, k203u).
- k346, k347 → immediately before main's `k348` cell (:21413) — preserving
  the reference's order (k346, k347, k348, k349, k350, k351; main's k348/
  k349/k350 are landed at :21413/:21496/:21567, its k344 at :21303; the
  k341–k343/k345 cells are S3a's, #356).
- k352 (+ k352c arm riding parent) → between `k351dRegistryLane…` (:25774)
  and `k353SamePackageNamesakeShadowsTheCdiWildcard` (:25843).
- k356 → immediately before `k357ImportedRootShadowsQualifiedCanonical`
  (:26166); the k357 registry-lane twin (fixture root `quarkus-k357d`,
  Shadowed357d/Elsewhere357d) appends inside main's k357 before its closing
  brace (:26306).

Adaptations required by re-derivation (each receipts R2):
- Harness/k203u/k347 helper pins: main's `scannerFor(Path, String, int)`
  replaces the reference's inline `AnalysisContext` builder / 3-arg
  `scannerFor(framework, root, metadata)` shape (REUSE over re-derivation).
- Harness javadoc: names `staticImportShadowsSimpleName` (main's published
  boolean seam — TRUE for both the PROVEN type form and the UNRESOLVED
  holder, matching k203u's pins) and drops the `holderMemberTypeCanBind`
  reference (superseded by `staticImportTriState`; #303's import-back
  contract note is flagged in §6 Q2, not silently rewritten).
- k347 javadoc FIRST SENTENCE rewrite: the reference's own prose is
  internally stale — it still says a >64-SPACED-dot relevant import "is
  dropped by the parser", contradicting the cell's own Spaced347 recognition
  arms and its `importedTypes` pin two paragraphs below (the CR3/CR4
  evolution left the sentence behind). The transplant rewrites that
  sentence to match the cell's actual arms (recognition + the malformed-
  drop fail-closed); the rest of the javadoc carries over.
- k352c's latent-defect receipt prose ("a nested class has NO `<init>`-shaped
  fact today — the mint keys on file.simpleTypeName()") is re-verified
  against main before transplant.
- Fixture spellings: main's cells use literal `@` where the reference used
  `\u0040` — transplant follows main's file-local convention.

### 2.3 TL12 javadoc re-audit (production, prose-only)

`SourceMetadataScannerTextLayer12.cdiProducerAnnotation`'s delegate javadoc
(:486-509) duplicates the pre-relocation admission prose. Audit every claim
against the relocated code: re-anchor the "top-level arm uses anyMatch"
claim to `QCR.cuTopLevelTypeNamed` (or delete the duplicated detail in favor
of a pointer to CdiProducerAdmission's javadoc — decision at RED time,
whichever is smaller); verify each JLS claim still names the code that
enforces it. No behavior change; PMD/lint run after.

## 3. Cells, failure modes, mutants (the TDD shape)

All six cells + the twin pin LANDED production behavior — they are
characterization transplants, expected GREEN on arrival. Discrimination is
proven per cell by a key-scoped MUTANT (inject the named defect, observe the
cell fail, revert). Any cell observed RED at transplant becomes a bug-fix
cell: RCA → minimal fix → same mutant discipline in the reverse direction.
OBSERVED (scratch worktree runs, 2027-01-01): all seven transplanted items
GREEN on arrival (`FrameworkEntrypointFactsTest#k203*` 3/3, `#k346*` 1/1,
`#k347*` 1/1, `#k352*` 1/1, `#k356*` 1/1, `#k357*` 3/3); every mutant below
was run and its kill observed, all mutants reverted. Two plan mutants were
re-derived AT RUN TIME: the plan's original k346/k347 mutants targeted the
TEXTUAL parsers (TL06.extractImportedNames) — INERT on this tree, because
the arbiter consults FACTS-FIRST (SourceMetadataScannerFileExtracts
.importedNames() reads PermitsAstIndex.importFacts; the textual patterns are
only the degradation/union lane). The true kills are the same defects
reintroduced at the facts folds.

| Cell | Pins (failure mode the cell catches) | Mutant (kill receipt — OBSERVED) |
|---|---|---|
| k203SingleStaticTypeFormImportDeclines | a single-static TYPE-form import of `Inject` (compact + spaced) shadows the on-demand import (JLS 7.5.3/6.4.1) and the simple `@Inject` declines — a missed veto mints a false injection DEFINITE | M1: in `staticImportShadowsSimpleName`, the non-null triState branches return false (MintArbitration:577-579) — OBSERVED k203 fails (Host203+SpacedHost203 mint, expected 0 was 2), k203u fails (type/spaced unit arms), k203b stays green |
| staticImportShadows harness + k203u | the published seam's per-form semantics: member-static/on-demand-static/field-form never shadow; TYPE-form and UNRESOLVED holder shadow | M2: `staticImportSentinelPresent` returns true unconditionally — OBSERVED k203u fails (its FALSE arms — they ride the tri-state fold, never the sentinel tail) plus the six k202 sentinel arms (k202/k202b/k202c/k202d/k202f/k202g); k202dCleanUnresolvedHolderStillDeclines stays green (everything declines under the mutant) |
| k346NonAsciiImportsShadowTheWildcardAdmit | `import café.Inject;` and `import static café.Outer346.Inject;` bind the simple name to a foreign annotation → wildcard admit declines; the control admits | M3: ASCII-only filter on the `importedNames()` facts fold (SourceMetadataScannerFileExtracts:484-488) — OBSERVED k346 fails via the SingleImport346 arm (expected 0, was 1); the StaticImport346 arm stays vetoed (its lane is the static facts fold, untouched) and k347 stays green (all-ASCII fixture). The TEXTUAL-pattern narrowing (the plan's first draft) was run first and is INERT — the facts lane carries the import |
| k347ParserLimitsFailClosedOnRelevantImports | 65-dot compact static + 200-spaced-dot ordinary imports are RECOGNIZED (facts-first); a MALFORMED dropped line declines; the clean control admits | M4a: `unparsedImportMentions` returns false — OBSERVED k357u fails (the guard's own pin) while k347 STAYS GREEN: the malformed arm is DOUBLE-GUARDED (the malformed-visibility retain feeding the (f) explicit-import arm declines independently). M4c: {0,64}-dot bound on the staticImportTriState facts fold — OBSERVED k347 fails via the Dots347 arm (veto vanishes, admit mints). M4d: {0,64}-dot bound on the importedNames facts fold — OBSERVED k347 fails via the Spaced347 arm and the importedTypes recognition pin |
| k352WildcardAdmitDeclinesNestedConstructorShapes (+k352c) | the wildcard arbiter never mints a NESTED CONSTRUCTOR as a method injection point (both `Inner352#Inner352` and `#<init>` caller forms); the registry path mints it unchanged | M5: delete the `wildcardAdmitsConstructorShape` guard at InjectionMemberScanning:269 — OBSERVED k352 fails via the `Inner352#Inner352` arm (expected 0, was 1; the minted fact renders `demo.Outer352$Inner352#Inner352`); the `#<init>` arm stays vacuously green (P7 verified LIVE — no mint path renders a nested class as `#<init>`), setValue and k352c controls stay green |
| k356ImplicitAccessAndStaticArmTheStaticVeto | interface-owned member types are implicitly public (JLS §9), class-owned nested annotation interfaces implicitly static, protected same-package accessible (JLS 6.6.1) — each arms the TYPE-form veto; the cross-package field-form control admits | M6: drop the same-package accessibility clause in `memberTypeSuppliableToImport` (MintArbitrationSuppliers:397-400, leaving interface-ownership and public) — OBSERVED k356 fails via the Host356p arm (expected 0, was 1); Host356/Host356s stay vetoed, Host356n still admits |
| k357 registry-lane twin | the registry lane declines the qualified `@jakarta.inject.Inject` mint under an IMPORTED root (`import other.jakarta;`); the out-of-scope control keeps minting | M7: disable QCR's imported-root arm (`if (false && !importedTypes(root, file).isEmpty())`, QCR:149-151) — OBSERVED k357 fails; k351d PASSES — the twin's imported-root mechanism is DISTINCT from k351d's member-root shadow, which is why both cells exist |

Mutant runs lived in the scratch worktree (T/opencode/scratch-354/wt) and
were reverted after each observation (`git checkout --`); receipts land in
the RED commit message and EVIDENCE.

## 4. Probes (boundary conditions; every "should" in a cell prose claim)

P1. k203 compact vs spaced TYPE form; k203u's five unit arms (member-static,
    on-demand-static, type, spaced-type, resolved-field-form) — the
    boundary matrix is the cell itself; observed results recorded at RED.
P2. k346: `café` non-ASCII package both as single-type and single-static
    import; control without the foreign import (exact-boundary admit).
P3. k347: 65 compact dots (just over the removed {0,64} bound), 200 spaced
    dots (just over the removed spaced bound), malformed `a..Inject`
    (empty segment), clean control. The possessive-tail hang probe
    (PLAN-302 D5: `a` + `.a`×2000 with no `;`) re-run against every
    augmented tail touched — none is touched, so the re-run is a
    no-op receipt row, not skipped.
P4. k352: nested constructor under wildcard vs explicit (registry) import;
    genuine nested method control.
P5. k356: interface-owned, class-owned-implicit-static, protected
    same-package, cross-package field-form control.
P6. Fixture validity: every inline fixture compiles (the lanes compile
    fixtures in-process; a fixture that fails to compile fails the cell) —
    observed at RED, receipted.
P7. k352c prose re-verification: assert main still has no `<init>`-shaped
    fact for nested classes (the receipted latent defect) before
    transplanting the claim.

## 5. Gates (all exit 0, pinned JDKs; maven in an isolated scratch worktree)

OBSERVED (scratch worktree, isolated per AGENTS — REBASED receipts at the
post-rebase HEAD 8dc0bc49, under JAVA_HOME = the digest-pinned Temurin
17.0.21.1, 2027-01-01; the earlier receipts at the pre-rebase 88fb6dd0
ran under the ambient JDK and are superseded by this run):
0. THE REBASE (2027-01-01): origin/main advanced mid-slice from 028a64b1
   to a7a8b8b8 (#499 producer-001 ACCEPTED flip; #486 Phase B/#420 — the
   mirror compiled-state consult + degradation channel). The branch
   rebased cleanly (f90896a2..8dc0bc49). ENVIRONMENT DISCIPLINE: the
   gates must run with JAVA_HOME pinned to Temurin 17.0.21.1 — with the
   ambient JDK (27.0.1.1), #486's mirrorCompiledStateOf records
   COMPILED_ERRORS for fixture roots and declines wildcard admits
   wholesale (clean main shows 43 failures under 27; CI's Temurin 17 is
   green). bootstrap-maven.sh does not pin JAVA_HOME.
1. `make adapter-test` — EXIT 0: 3503 tests (default + large-archive)
   and 341 (sootup), zero failures/errors; FrameworkEntrypointFactsTest
   612 (pre-slice 586 minus none, plus the 7 transplanted cells and
   #486's own additions).
2. `make java-lint` — EXIT 0: "java lint gate: PASS" (PMD new findings
   0; resolved baseline findings 0).
3. `make adapter-coverage` — EXIT 0: the full suite re-executed under
   JaCoCo, `jacoco:check (coverage-floor)` — "All coverage checks have
   been met" (BUNDLE LINE COVEREDRATIO >= 0.85 enforced natively).
4. Every §4 probe — the cells themselves ARE P1-P6 (run and observed,
   §3's table); P7 verified live under mutant M5 (the mint renders
   `demo.Outer352$Inner352#Inner352`, never `#<init>`).
5. Saga detector — EXIT 0 after the fix batch (19 inline-comment
   findings cleaned to contract language, commit 88fb6dd0).
6. OCR loop (`ocr-gate-run.sh`) to 0 undispositioned; preemption
   charter + area-chartered fixture passes before push; adversarial
   full-tree sweep pre-push per AGENTS.
7. `@coderabbitai full review` on the PR after the owner approves the
   push; every finding dispositioned per the loaded
   coderabbit-review-loop skill.

## 6. Owner rulings (2027-01-01, plan-review gate — all four resolved)

Q1. **RATIFIED as derived**: the shrunken scope (§0-§2) — the 7 cell items +
    the TL12 javadoc re-audit + ZERO BFM hunks. The alternative reading
    (landing the memberGatewayAllows args here) is rejected: it does not
    compile against main's 6-arg signature and #356's body owns FIS hunk B.
Q2. **FIXED live**: #303's import-back contract body now carries the
    supersession note (holderMemberTypeCanBind →
    MintArbitration.staticImportTriState/staticImportRootUnresolved; the row
    re-derives at #303's rebase). The k203u harness javadoc names the
    current seam.
Q3. **RULED**: RED/GREEN/REFACTOR/EVIDENCE sequence — PLAN_354 (70388220) →
    RED_354_01 (cells + harness + twin, green-on-arrival transplant with
    per-cell mutant receipts; any RED cell becomes a GREEN_354 bug-fix
    pair) → REFACTOR_354_01 (the TL12 javadoc re-audit, Form A) →
    EVIDENCE_354_01 (gates + probe receipts).
Q4. **RULED**: k352c IS v1.0-scope (the #354 body's cell list, the Q1
    ratification, and the milestone/critical-path labels all carry it); the
    nested-constructor `<init>` mint extension is NOT v1.0-scope (no slice
    owns it; the reference's round-3 escalation declined to build it
    mid-round; it lands no MVP fact fix). k352c rides k352 as the
    registry-path control + the `Inner352#<init>` zero-count lands
    vacuously green as a TRIPWIRE with the latent-defect receipt (P7 code
    trace: the constructor lane's InjectionPoint keys ownerType on
    file.typeName() with member "<init>",
    SourceMetadataScannerState:810; the method lane mints method.name() —
    no path renders a nested class as #<init>).

## 7. Residuals (decline-direction unless noted; cite-by-link per R5)

- The QCR residuals already receipted on main's
  `QualifiedCanonicalResolution` javadoc (QCR:100-106, :123-125, :219-224,
  enumerated there as: the on-demand root supply; local-class roots; a
  parser-DROPPED relevant import line naming the root; a
  superinterface-inherited member root; the k198 ignorable raw-name
  asymmetry; the k225 compact-units bound) — UNCHANGED by this slice; the
  cells transplant alongside them without re-deriving their prose. (A
  single-type import naming the root is NOT a residual — it maps
  PROVEN_SHADOW at QCR:149-151.)
- k347's over-decline guard ("veto on ANY relevant dropped line, however
  contrived") — receipted at MintArbitration.unparsedImportMentions
  javadoc; k347 pins it, adds nothing.
- The k352c latent defect (nested-class `<init>` mint) — carried verbatim
  with its escalation receipt; P7 re-verifies.
- k357's "shadowed owners keep reference fidelity — e2e zero-asserts are
  vacuous until that wiring lands" javadoc note (main :26162-26164): the
  registry twin's zero-assert rides the same caveat until S3a's
  producer-evidence wiring; the twin's control arm (Elsewhere357d keeps
  minting) is the discriminating arm today.
