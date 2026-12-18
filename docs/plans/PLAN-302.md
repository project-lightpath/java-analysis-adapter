# PLAN-302 — 243-C fresh TDD build: producer evidence + member gate + mint arbitration

Parent #243, issue #302 (PR 3 of the 4-way split). FRESH TDD BUILD off main
@ a0539686 (243-A = cba4a2df via PR #325 and 243-B = a0539686 via PR #335 both
merged). The issue body's slice mechanics (reference-tree SHAs, hunk routing,
the InheritedInjectionKeys hoist) are SUPERSEDED by the owner ruling
(issuecomment on #302, 2026-12-17): rebuild fresh, never transplant from the
closed PR #280 tree. The behavior inventory below is the indicative contract.

Revision 2 — round-1 adversarial review folded (11 findings, 4 open-item
rulings; REVIEW_302_1, post-fold 92/100).

## Preflight census (verified on main @ a0539686; line cites approximate ±1)

Present on main:
- `memberGatewayAllows` (FrameworkInjectionScanning:240): anonymous decline,
  promoted admit, top-level `componentOrPath`, nested-candidate, nested-@Path
  arms. NO producer arm, NO producer-evidence set, NO defenses supplier.
- Registry mint consults at ALL THREE mint sites via
  `AnnotationSurfaceRegistry.injectionAnnotationDeclared` (constructor
  FrameworkInjectionScanning:56/:63, field InjectionMemberScanning:69, method
  :160) — the #262/#263 registry pilot IS landed; the "reconciliation" is done.
- The binding engine `canonicalAnnotationOccurrences`
  (SourceMetadataScannerTextLayer12:49): a SIMPLE spelling admits ONLY through
  a canonical SINGLE-TYPE import (`canonicalImport` reads `importedTypes`
  only, TextLayer12:57; single-type imports only, TextLayer06:59-72), guarded
  by member shadow (enclosing-chain) + inherited member shadow (#301 D5 arms,
  BODY/HEADER scoped). A WILDCARD-bound simple spelling is DECLINED at every
  mint — the lost-fact gap this PR's arbiter closes.
- Wildcard trust-and-mark machinery (AnnotationSurfaceWildcard +
  WildcardBindingResolution, #316 T-1): route/value lanes only, NOT wired to
  the injection mints. Its probe (AnnotationSurfaceWildcard:263-304) already
  implements several D1 conjuncts (top-level namesake, explicit-import
  no-ambiguity, on-demand membership) — D1 consults these arms DIRECTLY
  (never a transcribed copy).
- `cdiProducerAnnotation` (TextLayer12:327) with `importsCdiProducer`
  (TextLayer05:21, ws-qualified tolerant) and `wildcardCdiImporter` /
  `topLevelProduces` shadow arbitration (spaced-wildcard fold on main,
  TextLayer12:341-342).
- InheritedMemberNames / InheritedShadowScope (from B).
- Producer candidates (FrameworkBeanScanning.addProducerCandidates:149-194;
  skips anonymous owners only — no shape gate there).
- Harness helpers in FrameworkEntrypointFactsTest (quarkusRoot,
  analyzeVerified, ...), 18,024 lines, B-stacked state.
- Existing C-family cells on main: k148, k156/k156b, k157 (anonymous-decline
  family), k158 (archive lane).

Missing on main (the fresh-build delta):
1. The ARBITER disjunct at the member mint sites: a wildcard-bound simple
   `@Inject` never admits (decline-direction lost fact).
2. The producer-evidence channel: `memberGatewayAllows` declines a nested
   type whose bean-ness comes from DECLARING a producer (C7vvC).
3. Witness point defenses at the mint (static/final defenses,
   `witnessPointDefensesDecline`).
4. The producer-admit shadow matrix (member-scope `@interface Produces` in
   the enclosing chain; interface-kind accessibility conjunct at the producer
   arms — thread 4950954419 producer half).
5. Identifier-ignorable tolerance on the import matchers' FINAL segments +
   normalize-before-precedence (thread 4950954389): `normalizeAnnotationText`
   (State:122) already strips `\s` + `\p{javaIdentifierIgnorable}`; the
   import CAPTURE classes are ASCII `\w` — `import other.Produces\u200C;`
   fails the tail `\s*;` and the whole line is INVISIBLE. Verified by run
   (round-1): `isIdentifierIgnorable('\u200C')` = true, `isJavaIdentifierPart
   ('\u200C')` = true; U+0301 is identifier-part but NOT ignorable — the
   ignorable-only tail class is correct and a substantive suffix keeps
   declining.
6. ~23 named test cells (see cell map).

## Design items (TDD: RED → GREEN → REFACTOR per item; gates after every item)

### D1 — MintArbitration seam + the wildcard-path simple-admit arbiter (the mint disjunction)

New package-private class `MintArbitration` (fresh home; the reference
tree's InheritedInjectionKeys never exists here). Entry point
`arbitratedSimpleInjectAdmit(...)`: the FIELD and METHOD mint consults
become

  registry consult (canonical single-type path, existing) ∨ arbiter (wildcard path)

The CONSTRUCTOR site stays REGISTRY-ONLY (round-1 ruling on open item 1:
K119 pins its over-approximation as load-bearing in the e2e
late-loading/cdi-injection expectation — FrameworkInjectionScanning:34-37;
a wildcard admit there changes e2e-visible behavior. Receipt in the PR body).

MASKING DISCIPLINE (round-1 finding 5, K127h class): the arbiter consults
the SAME `maskAnnotationArguments(rawBlock)` view the registry adapter uses
(AnnotationSurfaceRegistry:257) — a `@Wrap(@Inject("x"))` VALUE occurrence
never arms the arbiter. The implementation consults the probe arms of
`AnnotationSurfaceWildcard.canonicalAmbiguity` (:249-305) DIRECTLY for the
conjurators it already owns (top-level namesake, explicit-import
no-ambiguity, on-demand membership) — never a transcribed copy (the drift
rule).

The WILDCARD path admits a simple `Inject`/`Autowired`/`Resource` occurrence
ONLY when the row's canonical package on-demand import is present AND NO
conjunct of the full six shadows it:
(a) member-type shadow (memberTypeShadowsImportFor, enclosing-chain,
    BODY-scoped at the member mint);
(b) same-CU top-level namesake (sameFileTopLevelNamesake — the shared
    RegistrationCallSiteTextualScanning helper);
(c) inherited member namesake (InheritedMemberNames.inheritedMemberTypeNames
    BODY — the #301 machinery);
(d) same-package namesake in another SCANNED compilation unit
    (samePackageTypeCandidates, TextLayer17:208-219) — JLS 6.4.1/6.5.5:
    a same-package top-level type beats an on-demand import. TWO receipts
    ride this conjunct:
    - the walk sees only SCANNED CUs: a same-package `Inject` in an
      unscanned compilation unit binds above the wildcard → a false
      DEFINITE. This is the scan-coverage-bounded residual (AGENTS
      "incomplete scans must be visible" — receipted in Residuals below);
    - `samePackageTypeCandidates` carries NO isCompactUnit gate (unlike
      SpiClauseResolution:263, InheritedSuperclassResolution:130/:245,
      JvmDeclarationChains:84, FrameworkMainMethodScanning:293). Probe
      compact-unit behavior BY RUN (the implicit class name is not
      textually declared — it may be missed vacuously today); pin the
      probed outcome in k225; if a compact unit leaks in, gate the walk and
      satisfy all three isCompactUnit gates with the fixture.
(e) single-static import OF A TYPE named `Inject` (JLS 6.4.1 —
    `import static x.Outer.Inject;`). Detected through the SAME
    `importedTypes("Inject")` consult as (f) (TextLayer06:59-72 captures the
    `static x.Outer.Inject` spelling; `.endsWith(".Inject")` matches) —
    behaviorally subsumed by (f). The MEMBER-static form
    (`import static x.Inject.REGION;`) imports the name REGION, NOT the
    type Inject — it neither shadows nor conflicts and MUST ADMIT
    (round-1 finding 3: the reference-tree grouping fabricated a decline).
    The static-on-demand form (`import static x.Inject.*;`) NEVER shadows
    (JLS 6.4.1). Cells pin both.
(f) foreign single-type import (importedTypes non-empty and non-canonical →
    provably NOT canonical — no admit, no marker).

The CANONICAL single-type path keeps the engine's existing conjuncts
(member/CU-top per its own guards + inherited). JLS reading for the k206
cells (round-1 finding 2, correcting the plan's own first draft):
- same-package type + canonical single-type import of the same simple name:
  the single-type import SHADOWS the same-package type (JLS 6.4.1 — legal
  Java, the import wins) → the canonical path ADMITS; no same-package
  conjunct belongs on the canonical path.
- single-type import + single-static import of the same simple TYPE name:
  the COMPILE CONFLICT (JLS 7.5.1/6.4.1, the §11.2 record) — receipt only.
Both cells pinned explicitly (k206 boundary tails).

### D1 cells

k222 (per-marker mint gate), k202/k203 (static conjuncts — the (e) ADMIT
cell and the (f) decline cell), k205/k205bSpacedCanonicalSingleType
InjectAdmits (gap), k206 (boundary tails — both JLS readings above),
k207InaccessibleMemberTypeDoesNotShadow (gap), k209ImplicitInterface
MemberTypeIsPublic + k209UnitPinsImplicitPublicInterfaceMembers + the
`staticImportShadows` FactsTest HARNESS addition (round-1 finding 10:
sanctioned by the issue — "KEPT HERE"; it pins the holderMemberTypeCanBind/
staticImportShadowsSimpleName semantics this PR publishes AND the corrected
conjunct-(e) semantics; receipt the harness edit in the commit),
k210FieldOnlySelfImportDoesNotVeto + k210UnitPinsSameFileOrder (gaps),
k230 (occurrence short-circuit probe), and k204's WILDCARD-IMPORT
ADMIT-CONTROL ARM (round-1 finding 1: the issue routes it here verbatim —
"its wildcard-import admit-control arm pins this PR's mint arbitration; the
reject arm's IGNORABLE_TOLERANT_TAIL production is #300's — the k226
pattern"). The k204 reject arm stays #300's.

### D2 — Producer-evidence channel (C7vvC)

`producerEvidenceOwners(scanner, framework)`: the set of owner type names
whose members declare a CANONICAL producer, computed ONCE per model build in
BoundedFrameworkModel beside `promotionsFor` (:165, the :132-135 precedent).
Round-1 ruling on open item 3: the pass REUSES the FrameworkBeanScanning
producer predicates (`isProducer`/`cdiProducerAnnotation`) over files×methods
with the SAME `ownerTypeFor` normalization `injection.ownerType()` uses —
never a transcribed copy; k148b probes the name-domain equivalence by run
(a nested owner minted under its true declaring name).

`memberGatewayAllows` gains the set (+ the defenses supplier, D3). The
producer arm admits a NESTED owner ONLY when BOTH:
  isArcBeanClassShape(scanner, file, owner)  (round-1 finding 4 — without
                                              this gate, enums/local
                                              classes/abstract member
                                              classes/@Vetoed types
                                              false-admit; the K115 class,
                                              a false DEFINITE)
  && producerEvidenceOwners.contains(owner)
and it sits BEFORE the @Path fallthrough (arm-order verified by round-1:
preserves K134 anon-first, K128 promoted, K118 top-level early return,
K115/K118 nested candidate, K121 @Path+shape).

Thread 4950954399 (producer evidence for the file's FIRST type): RULED
(round-1 finding 7) — do NOT thread the top-level arm. The early return
(FrameworkInjectionScanning:279-285, `owner.equals(file.typeName()) →
componentOrPath`) stays authoritative for top-level owners; threading
producer evidence past it is a behavior change with no pinning cell and no
issue sanction. File the follow-up and post the disposition on the routed
thread — never silent.

### D2 cells

k148b (nested producer evidence + the name-domain probe; k148's anon half is
on main), k176 (post-outer nesting), k218 (spaced qualified producer).

### D3 — Witness point defenses at the mint

`witnessPointDefensesDecline(...)` in MintArbitration: the mint-side
anonymous/static/final defenses as ONE supplier consulted by the member
gate (the anon decline is K134-on-main already; the static/final defenses
at the FIELD mint exist on main via hasModifier — the witness-defense
packaging unifies them for the D2 arm without relaxing any existing check).

Cells: k158 (static defenses at the mint; the archive-lane k158 exists at
SourceArchiveAdapterTest:80 — the FactsTest cell is new), k182/k190 (the
@Produces shadow cells, de-mis-routed from #301; K190 pins the
qualified-spelling bypass: `@jakarta.inject.Inject` stays valid when a
namesake is inherited).

### D4 — Producer-admit shadow matrix (the producer arms)

At the producer admit sites (FrameworkBeanScanning.isProducer →
cdiProducerAnnotation and its import/shadow helpers):
- member-scope `@interface Produces` in the declaring type's enclosing chain
  rejects a simple `@Produces` occurrence (CR2 fix 3 class — the
  memberTypeShadowsImportFor discipline applied to the producer walk; the
  single-type producer path already guards at TextLayer12:360 — the WILDCARD
  producer path needs the same arm);
- the interface-kind accessibility conjunct reads the HOLDER's kind (JLS
  §9.5 implicitly-public members), never the member's own (thread 4950954419
  producer half — accepted HERE, receipt in the plan; #303 owns the
  witness-gate half);
- spaced wildcard producer admits (k201-class): the spaced
  `import jakarta . enterprise . inject . * ;` arms the shadow term exactly
  like the compact one — on main at TextLayer12:336-342; the cells pin it at
  the FACT level (not redundant).

### D5 — Identifier-ignorable tolerance on import matchers (thread 4950954389)

(i) FINAL-segment tolerance at ALL FIVE import-matcher tails on main
    (round-1 finding 9): TextLayer05:29-30 (`importsCdiProducer`),
    TextLayer06:85 (`extractImportedNames`),
    TextLayer06:102 (`extractOnDemandImportPackages`),
    TextLayer12:341-342 (`wildcardCdiImporter`),
    TextLayer06:157 (`hasOnDemandImport`). The tolerance class is
    `[\p{javaIdentifierIgnorable}]*+` before `\s*;` — POSSESSIVE (every one
    of these matchers carries the REVIEW_300_01 non-possessive-HANGS
    receipt; probe `a` + `.a`×2000 with no `;` against each augmented tail).
    NEVER `\p{javaJavaIdentifierPart}` — a substantive suffix is a DIFFERENT
    type and must keep declining.
(ii) normalize-before-precedence — RESTATED as a per-site verification
    sweep with receipts (round-1 finding 8): the three
    `CDI_PRODUCER_ANNOTATIONS.contains` sites on main are ALREADY
    normalize-covered (TextLayer05:37-38 capture-then-normalize;
    TextLayer16:355-356 via normalizedAnnotationCapture →
    normalizeAnnotationText, State:250-261; TextLayer12:364-365 transitively
    via annotationType's normalizeAnnotationText head, TextLayer09:59-60).
    The reference-tree shape (`contains(group(1).replaceAll("\\s+",""))`)
    no longer exists. VERIFY BY RUN that `import
    jakarta.enterprise.inject.Produces\u200C;` already classifies canonical
    post-#300 — if it passes, the thread reply is the receipt, not a code
    change; if it fails, the fix goes here and (i)/(ii) are probed together.
    Siblings named in the sweep: canonicalQualifiedAnnotationName,
    classLiteralName (State:235), importsCdiProducer.
(iii) negative control: `import other.ProducesX;` still ADMITS through the
    wildcard (over-tolerance silently drops genuine producers).
Walk-local arms use `javaJavaIdentifierStart/Part` (JLS 3.8 — `import
café.Produces;` is legal Java); the shared seams staying ASCII is the #246
receipt — cite it, never silently widen.

### D5 cells

k197, k198, k201SpacedWildcardProducerAdmits (K201x/K201y are PROBE LABELS;
the foreign-import arms' real pins are k202/k203 under D1).

## Ledger amendment (round-1 ruling on open item 4)

`EntrySurfaceCoverageLedger` entry 9 (:192-209) declares verbatim: "the
ADMISSION gates stay strict family-wide (a wildcard never arms a gate —
importedTypes reads explicit imports only)." D1 DELETES exactly that
boundary for the injection markers. Amend entry 9's rationale (or add a
new entry for the wildcard-admit injection mint) IN THE SAME COMMIT as the
D1 GREEN — the consistency-test prose must never go stale.

## Cell map (FactsTest cells this PR adds; one case per root — K191)

k148b, k158(facts), k176, k182, k190, k197, k198, k201SpacedWildcard,
k202, k203, k204(admit-control arm), k205, k205b, k206, k207, k209,
k209Unit, k210, k210Unit, k218, k222, k225 (compact units — JEP 512; probe
the samePackageTypeCandidates compact-unit behavior by run and satisfy all
three isCompactUnit gates with the fixture), k230. Existing cells are NEVER
edited (zero-edit rule) except the SANCTIONED additions this plan receipts
explicitly: the `staticImportShadows` harness (D1 cells).

## Routed-thread dispositions (no silent residuals)

- 4950954389 (foreign Produces imports + ignorables): D5(i) fixed at the
  five tails; D5(ii) verified-by-run with per-site receipts; reply on the
  thread with the pushed hash.
- 4950954529 (K225 fixture filename): k225 is built fresh here — the fixture
  naming follows the thread's rename from day one; receipt in the cell's
  commit.
- 4950954399 (producer evidence for the file's first type): RULED — follow-up
  filed + disposition posted on the thread; the top-level arm is untouched
  (D2).
- 4950954419 (sibling obligation): the producer half accepted HERE (D4);
  the witness-gate half is #303's — receipt the split in both dispositions.
- 4950954427: NON-INTERFERENCE — the `Inject\s*;` matchers move nowhere (no
  hoist in a fresh build); #303's fix lands directly in MintArbitration when
  it arrives. Receipt in the PR body.

## Probes (every one run, none dispositioned by inspection)

- Boundary matrix per changed matcher: empty component, single char,
  prefix/suffix OVERLAP, exact-boundary lengths.
- The bot's exact shapes by run: `import other.Produces\u200C;` (declines —
  foreign), `import jakarta.enterprise.inject.Produces\u200C;` (admits —
  canonical, post-D5), `import other.ProducesX;` (wildcard admits),
  `import café.Produces;` (walk-local arm),
  `import static x.Inject.REGION;` + wildcard + `@Inject` (ADMIT — conjunct
  (e) cell), `import static x.Outer.Inject;` (decline — subsumed by (f)).
- Rejected-shape timing for the regex change (hostile 2000-`.a` chains with
  no `;`, against EVERY augmented tail — the WsQualified precedent).
- The `\u200C` vs U+0301 split (ignorable vs identifier-part) — verified by
  run in round 1; re-verify in the D5 RED receipt.
- The samePackageTypeCandidates compact-unit behavior — by run, pinned in
  k225.
- Active-row fixtures: probe every child's CHILD_BEAN flag before trusting
  a red (the import-present/marker-absent class struck four times).
- Fixture gates: one case per root (K191); the three isCompactUnit gates
  for k225.

## Sibling sweeps (per finding, never site-scoped)

Every matcher/conjunct fixed triggers a full-tree sweep for the same
pattern class: all import matchers (the five D5 tails + extractImportedNames,
onDemandImportPackages, importedTypes, hasOnDemandImport), all identity
comparisons against compact-string canonical sets (the three
CDI_PRODUCER_ANNOTATIONS sites + SPRING_* maps), all mint sites (field/method
— constructor ruled out with the K119 receipt), both producer arms
(FrameworkBeanScanning isProducer path and the wildcard producer path).
Fix or explicitly receipt each.

## Residuals (documented, decline-direction unless noted)

- SAME-PACKAGE SCAN-COVERAGE BOUND (D1 conjunct (d), round-1 finding 6):
  the walk sees only SCANNED compilation units; a same-package `Inject`
  declared in an unscanned CU binds above the wildcard import at runtime →
  the arbiter's admit is a false DEFINITE in that shape. AGENTS: incomplete
  scans must be visible — this residual is receipted here and in the PR
  body; the follow-up candidate is an entry-surface diagnostic when the
  scan's package coverage is partial.
- The wrapper residual (ownerTypeName == null skips the shadow guard) is
  inherited from the engine and unchanged here.
- Multi-level inheritance / implements-clause namesakes: the #301-documented
  false-attribution residual stays (FLPATH-5124).
- 4950954399 top-level producer evidence: follow-up filed (D2 ruling).
- Wildcard trust at the mint admits with DEFINITE mint but the FACT
  certainty path is unchanged (exactBinding/exactCandidate ceilings).

## Gates (EXIT CODE, after every item; JDK via bootstrap)

make adapter-test (zero failures) · make java-lint (zero findings) ·
make adapter-coverage (85% floor). The -Dtest= filter artifact fails the
second surefire execution with EXIT=1 — known, not a test failure.

## Review record

- REVIEW_302_1 (round 1): 11 findings (7 MAJOR) — k204 admit-control arm
  missing; k206 same-package JLS misreading; conjunct (e) member-static
  fabrication; D2 missing shape gate; D1 masking discipline; conjunct (d)
  unscanned-CU + compact-unit landmines; 4950954399 ruled; D5(ii) already
  done on main; five tails + possessive class; staticImportShadows harness
  unnamed; line cites. All folded. Open-item rulings: constructor
  registry-only (K119); 4950954399 follow-up; producer set reuses
  FrameworkBeanScanning predicates; ledger entry 9 amended in the D1
  commit. Post-fold: 92/100.

## Confidence

POST-ROUND-1 FOLD: 0.92. Next round must verify the fold and hunt the
fixed bug CLASS across the tree; escalate if the loop cannot hold >0.90.
