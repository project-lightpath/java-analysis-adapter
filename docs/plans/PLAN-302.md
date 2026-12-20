# PLAN-302 — 243-C fresh TDD build: producer evidence + member gate + mint arbitration

Parent #243, issue #302 (PR 3 of the 4-way split). FRESH TDD BUILD off main
@ a0539686 (243-A = cba4a2df via PR #325 and 243-B = a0539686 via PR #335 both
merged). The issue body's slice mechanics (reference-tree SHAs, hunk routing,
the InheritedInjectionKeys hoist) are SUPERSEDED by the owner ruling
(issuecomment on #302, 2026-12-17): rebuild fresh, never transplant from the
closed PR #280 tree. The behavior inventory below is the indicative contract.

Revision 5 — REVIEW_302_1 (11 findings, 4 rulings) + REVIEW_302_2 (7
findings: 1 CRITICAL, 3 MAJOR, 3 MINOR) + REVIEW_302_3 (7 findings:
1 CRITICAL, 2 MAJOR, 4 MINOR) + REVIEW_302_4 (2 MAJOR, 2 MINOR —
architecture verified sound, documentation folds) folded.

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
  the injection mints. Its probe (AnnotationSurfaceWildcard:249-305) already
  implements several D1 conjuncts (top-level namesake, explicit-import
  no-ambiguity, on-demand membership) — D1 consults these arms DIRECTLY
  (never a transcribed copy). Its trust-and-mark MARKER precedent
  (ambiguityEvidence:215-233, per-kind markerCode) is D1's marker model.
- `cdiProducerAnnotation` (TextLayer12:327) with `importsCdiProducer`
  (TextLayer05:21, ws-qualified tolerant) and the SHARED member-scope shadow
  `shadowed = memberTypeShadowsImportFor(...) || (wildcardCdiImporter &&
  topLevelProduces)` (TextLayer12:360-367) applied to BOTH import paths —
  but NO inherited-member-namesake arm (the D4 gap, REVIEW_302_2 finding 3).
- InheritedMemberNames / InheritedShadowScope (from B).
- Producer candidates (FrameworkBeanScanning.addProducerCandidates:149-194;
  skips anonymous owners only — no shape gate there).
- Harness helpers in FrameworkEntrypointFactsTest (quarkusRoot,
  analyzeVerified, ...), 18,024 lines, B-stacked state.
- Existing C-family cells on main: k148, k156/k156b, k157 (anonymous-decline
  family), k158 (archive lane).
- `extractImportedNames` (TextLayer06:85) is INVISIBLE to every
  `import static ...` line (REVIEW_302_2 finding 1, verified by run: the
  capture CAN begin at the literal `static` — a valid identifier — but
  the inter-word space before the next segment breaks the match, since
  a segment must follow a dot) —
  the basis of conjunct (e)'s dedicated probe below.

Missing on main (the fresh-build delta):
1. The ARBITER disjunct at the member mint sites: a wildcard-bound simple
   `@Inject` never admits (decline-direction lost fact).
2. The producer-evidence channel: `memberGatewayAllows` declines a nested
   type whose bean-ness comes from DECLARING a producer (C7vvC).
3. Witness point defenses at the mint (static/final defenses,
   `witnessPointDefensesDecline`).
4. The producer-admit shadow matrix's INHERITED member-namesake conjunct
   (interface-kind accessibility conjunct at the producer arms — thread
   4950954419 producer half).
5. Identifier-ignorable tolerance on the import matchers — EVERY segment
   including the FINAL segment (thread 4950954389): `normalizeAnnotationText`
   (State:122) already strips `\s` + `\p{javaIdentifierIgnorable}`; the
   import CAPTURE classes were ASCII `\w` at this plan's drafting —
   SUPERSEDED by the R7 widening (PR #340 round 1, receipted in
   PLAN-340-CR1's R7 sibling-sweep table): all four import parsers carry
   widened JLS 3.8 classes, and `k346NonAsciiImportsShadowTheWildcardAdmit`
   pins `import café.Inject;` + `import jakarta.inject.*;` → DECLINE.
   Of the two `\u200C` shapes here, only `import
   other.Produces\u200C;` (FINAL segment) is legal Java; `import
   jakarta.enterprise.inject.\u200CProduces;` (SEGMENT-LEADING) is
   MALFORMED — U+200C is identifier-PART but never identifier-START
   (probed by run: `isJavaIdentifierStart('\u200C')` = false), so the
   segment cannot begin with it and the line cannot compile; it is out
   of the compilable-input contract, and in the current tree the line
   DROPS from every capture (the segment-start class) and the
   unparsedImportMentions guard fails closed → DECLINE. At this plan's
   drafting both shapes were INVISIBLE to the matchers — under the
   R7-widened current contract the LEGAL final-segment form IS captured
   (the part class includes U+200C; capture normalization strips it),
   while the MALFORMED segment-leading form drops and fails closed.
   The LEGAL trailing counterpart `jakarta.enterprise.inject.Produces\u200C;`
   (also FINAL-segment) is captured, normalized to the canonical name
   → ADMIT — the "\u200C shapes, corrected" list below names both
   keepers' outcomes.
   Verified by run (rounds 1-2):
   `isIdentifierIgnorable('\u200C')` = true, `isJavaIdentifierPart('\u200C')`
   = true; U+0301 is identifier-part but NOT ignorable — a substantive
   suffix is a different type and keeps declining.
6. ~24 named test cells (see cell map).

## Design items (TDD: RED → GREEN → REFACTOR per item; gates after every item)

BUILD ORDER (REVIEW_302_4 finding 2 — the items are NOT independently
GREEN-able as numbered): **D4 → D3 → D2**, and **D5 lands before (or with)
D1's arbiter GREEN**. Rationale: D2's producerEvidenceOwners measures over
the producer predicate D4 fixes (a D2-first build admits the
`Base.Produces` inherited-namesake false producer into the evidence set
for the whole D2→D4 window — a known false-DEFINITE the repo's discipline
forbids); D2's gateway wiring consumes D3's supplier (definitionally
incomplete before D3); and D1's conjunct (f) is only sound post-D5
(pre-D5, `import other.\u200CInject;` is invisible → the arbiter
vacuously ADMITS with marker — receipt the intermediate window only if
the order is forced, never silently). #357 round-2 note: in VALID
input the finding-2 premise is carried by the LEGAL trailing twin
`import other.Inject\u200C;` (captured under the current classes,
normalizes to the foreign name, declines through conjunct (f)
legitimately — see the Probes entry). The probe `import
other.\u200CInject;` + `import jakarta.inject.*;` + `@Inject` → DECLINE
(post-D5) joins the probe list. #357 round-2 note: this
intermediate-window premise is #302-build history — the line is
MALFORMED input (segment-leading U+200C cannot start an identifier);
in the current tree it drops from every capture and the fail-closed
guard yields the DECLINE (see the Probes section's corrected entry).

### D1 — MintArbitration seam + the wildcard-path simple-admit arbiter (the mint disjunction)

New package-private class `MintArbitration` (fresh home; the reference
tree's InheritedInjectionKeys never exists here). Entry point
`arbitratedSimpleInjectAdmit(...)`: the FIELD and METHOD mint consults
become

  registry consult (canonical single-type path, existing) ∨ arbiter (wildcard path)

The CONSTRUCTOR site stays REGISTRY-ONLY (REVIEW_302_1 ruling on open item 1:
K119 pins its over-approximation as load-bearing in the e2e
late-loading/cdi-injection expectation — FrameworkInjectionScanning:34-37;
a wildcard admit there changes e2e-visible behavior. Receipt in the PR body).

MASKING DISCIPLINE (K127h class): the arbiter consults the SAME
`maskAnnotationArguments(rawBlock)` view the registry adapter uses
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
      DEFINITE (see the marker below and Residuals);
    - `samePackageTypeCandidates` carries NO isCompactUnit gate (unlike
      SpiClauseResolution:263, InheritedSuperclassResolution:130/:245,
      JvmDeclarationChains:84, FrameworkMainMethodScanning:293). Probe
      compact-unit behavior BY RUN (the implicit class name is not
      textually declared — it may be missed vacuously today); pin the
      probed outcome in k225; if a compact unit leaks in, gate the walk and
      satisfy all three isCompactUnit gates with the fixture.
(e) single-static import OF A TYPE named as an ADMITTED MARKER (JLS
    6.4.1 — `import static x.Outer.Inject;`). DETECTION IS A DEDICATED
    PROBE IN
    MintArbitration (REVIEW_302_2 finding 1, CRITICAL): `importedTypes`/
    `extractImportedNames` CANNOT see static imports — verified by run, all
    three `import static ...` forms are invisible to it. The probe
    pattern is `import\s+static\s+<qualified-name>` ending in the simple
    name `Inject` at the `\s*;` tail (single-static, TYPE form only) —
    and it ADOPTS THE FAMILY'S inter-segment `\s*\.\s*` alternation
    (REVIEW_302_3 finding 3: `import static x . Outer . Inject ;` is
    legal Java; a bare `\.Inject` misses the spaced form → vacuous ADMIT
    of a shadowed `@Inject`, the primary bug class). #357 round-4
    (thread 4993529245, probed by run): Java also allows COMMENTS
    between tokens — `import static x.Outer./*c*/Inject;` legally
    binds x.Outer.Inject above the jakarta wildcard, but the capture
    classes drop the line AND the dropout guard's endsWith misses the
    comment-interleaved body → the wildcard path ADMITS a FALSE
    `@Inject` fact. REQUIRED (spec for the owning slice #353): the
    probe AND the dropout guard must read a comment-stripped view
    (stripComments before the capture classes and before the guard's
    endsWith/normalize — matching the mask-chain discipline), so the
    comment form is CAPTURED (vetoes) or, if still dropped, FAILS
    CLOSED (declines). The probe list gains
    `import static x.Outer./*c*/Inject;` + `import jakarta.inject.*;`
    + simple `@Inject` → DECLINE as a named decline case. #357
    round-5 (thread 4993905309): Java translates `\uXXXX` escapes
    BEFORE tokenization (JLS 3.3 — the same translation the repo's
    own k-cell receipts cite), so `import static
    x.Outer.\u0049nject;` legally binds `Inject`; the raw-text
    capture and guard miss the backslash (outside every class) AND
    the guard's endsWith misses the escaped body — the same
    false-ADMIT class. REQUIRED (spec for #353, the same slice as
    the comment-stripping fix): the capture and the dropout guard
    must either decode Java Unicode escapes before matching or treat
    any import line containing `\u` as DROPPED (fail closed — the
    veto withholds). DETECTION RULE (#357 round-7, thread 4993985597): a
    literal-prefix matcher cannot find escaped forms —
    `\u0069mport static x.Outer.Inject;` decodes to a legal import
    but never starts with the literal `import` — so the fail-closed
    branch must either (a) run a FILE-WIDE check for `\u` in the
    raw source BEFORE import matching and treat the file's import
    lines as unmatchable-raw (decode-then-match, or drop-on-`\u`),
    or (b) match against the DECODED text throughout; the rule must
    catch both escaped KEYWORDS (`\u0069mport`) and escaped BODIES
    (`x.Outer.\u0049nject`). ORDERING (#357 round-6, thread 4993956518): the
    translation must occur BEFORE comment stripping —
    `import static x.Outer.\u002f\u002ac\u002a\u002fInject;`
    decodes to a comment-interleaved body (`/*c*/`), so stripping
    comments FIRST would reintroduce the comment after the strip
    pass (JLS 3.3 translation precedes comment recognition — that is
    exactly javac's order); a fail-closed `\u`-drop covers the same
    shape. Test cells for BOTH the plain escaped form and the
    escape-formed-comment form join the cell set as decline cases.
    The
    member-static
    form (`import static x.Inject.REGION;` — imports the name REGION, not
    the type) and the static-on-demand form (`import static x.Inject.*;`
    — never shadows, JLS 6.4.1) are EXCLUDED and ADMIT VACUOUSLY
    (invisible to every matcher — the k202/k202b cells pin that vacuity
    explicitly so a future extractImportedNames widening cannot silently
    flip them). The single-static FIELD form (`import static
    x.Fields.Inject;` where `Inject` is a static FIELD) is textually
    indistinguishable from the TYPE form and declines — a receipted
    decline-direction residual (Residuals). NEVER widen
    extractImportedNames itself — that ripples through every importedTypes
    consumer. The probe's tail joins the D5(i) sweep (a SIXTH tail) with
    the same ignorable-tolerant segment classes and the same
    rejected-shape timing probe.
    PER-MARKER COVERAGE (#357 round-1 receipt): the veto is consultED
    PER MARKER — `MintArbitration.arbitratedSimpleInjectAdmit` loops
    `INJECTION_MARKERS` (Inject/Autowired/Resource) and conjunct (e)
    receives the CURRENT marker's simple name, so `import static
    x.Outer.Autowired;` vetoes a wildcard-admitted `@Autowired` by
    construction. Existing cells pin Inject-named forms (k203/k203u,
    the single-static TYPE-form vetoes); the explicit Autowired/Resource
    -named static-import cell question is noted in #354.
(f) foreign single-type import (importedTypes non-empty and non-canonical →
    provably NOT canonical — no admit, no marker).

The CANONICAL single-type path keeps the engine's existing conjuncts
(member/CU-top per its own guards + inherited). JLS reading for the k206
cells (REVIEW_302_1 finding 2):
- same-package type + canonical single-type import of the same simple name:
  the single-type import SHADOWS the same-package type (JLS 6.4.1 — legal
  Java, the import wins) → the canonical path ADMITS; no same-package
  conjunct belongs on the canonical path.
- single-type import + single-static import of the same simple TYPE name:
  the COMPILE CONFLICT (JLS 7.5.1/6.4.1, the §11.2 record) — receipt only.
Both cells pinned explicitly (k206 boundary tails).

### D1 marker — the wildcard-admit mint carries a DEDICATED visibility-only wildcard channel (REVIEW_302_2 finding 2, corrected by REVIEW_302_3 finding 1)

The wildcard-admit mint does NOT ride the `qualifierAbstention` slot —
that slot is fail-closed: `BoundedFrameworkModel:446-448` caps ANY present
evidence there to UNRESOLVED, and `:825` surfaces it under the
`javacQualifierAbstention` attribute family (mislabeling a MINT as a
qualifier decline); the #268 contract (JavacAbstentionEvidence:40-46)
states wildcard markers NEVER enter the fail-closed fields. The marker
follows the ESTABLISHED dedicated-field precedent:
`BeanCandidate.profileWildcard`/`conditionWildcard` (wired at
FrameworkBeanScanning:107-108). A new `InjectionPoint` component (e.g.
`wildcardMint`) carries the marker, surfaced through its OWN
visibility-only attribute family (`javacInjectionWildcard`), with a stated
coexistence rule: a site with BOTH a qualifier decline and the marker
carries BOTH (the old slot keeps the qualifier decline; the new component
keeps the marker) — the collision the round-2 fold would have caused (one
silently dropped) is closed by construction. Visibility-only: marked
facts keep their textual values, certainty, status, limitation, and ID
(the #209 channel contract); the #202 caps fire exactly as before BECAUSE
the marker never enters the cap slot. Same unprovable shape as the route
lanes' trust-and-mark (simple present, canonical on-demand present, no
explicit import, no in-file namesake; same-package/unscanned-CU and
foreign-on-demand bindings unprovable), same "make the manifestation
loud" principle (AnnotationSurfaceWildcard:244-247). The same-package
SCAN-COVERAGE bound (a same-package `Inject` in an UNSCANNED CU binds
above the wildcard → a false DEFINITE in that shape) is the receipted
residual — see Residuals, "SAME-PACKAGE SCAN-COVERAGE BOUND";
visibility-marked through this channel, never silent, with the
entry-surface-diagnostic follow-up candidate named there. The foreign
on-demand ambiguity (`import jakarta.inject.*; import com.foo.*;` with
a `com.foo.Inject` — REVIEW_302_2 finding 6) is covered by this marker
(bounded under a compilable-input contract; receipted in Residuals),
never a seventh conjunct.

MARKER WIRING FILE LIST (REVIEW_302_4 finding 3 — the hunk-ownership
discipline): the change touches exactly FIVE files —
`SourceMetadataScannerState` (InjectionPoint record :798-819: new
component + null-default in the compact constructor, mirroring
qualifierAbstention at :816-817), `JavacAbstentionEvidence` (a new
family method beside profileWildcardAttributes:233 — keyedAttributes is
private, so a new method is required), `InjectionMemberScanning:134`
and `:199` plus `FrameworkInjectionScanning:107` (canonical-constructor
arity; the constructor site passes NONE — registry-only per the K119
ruling), and `BoundedFrameworkModel.injectionSiteAttributes:814-838`
(the render point beside the :826 qualifier family). Verified safe by
round 4: no test constructs InjectionPoint directly (all three
`new InjectionPoint(` sites are in main); no consumer compares points
for equality; all consumers use accessors; caps and
MavenEvidence/SemanticCallFacts assembly read qualifierAbstention only,
so a marker-absent site renders byte-identically.

### D1 cells

k222 (per-marker mint gate), k202 (member-static VACUOUS ADMIT —
`import static x.Inject.REGION;`), k202b (static-on-demand VACUOUS ADMIT —
`import static x.Inject.*;`), k203 (single-static TYPE-form DECLINE —
`import static x.Outer.Inject;`, the dedicated probe), k203b
(foreign-single-type DECLINE — conjunct (f); FOUR cells, four roots, per
K191 — REVIEW_302_3 finding 6),
k205/k205bSpacedCanonicalSingleTypeInjectAdmits (gap), k206 (boundary
tails — both JLS readings above), k207InaccessibleMemberTypeDoesNotShadow
(gap), k209ImplicitInterfaceMemberTypeIsPublic +
k209UnitPinsImplicitPublicInterfaceMembers + the `staticImportShadows`
FactsTest HARNESS addition (sanctioned by the issue — "KEPT HERE"; it pins
the holderMemberTypeCanBind/staticImportShadowsSimpleName semantics this PR
publishes AND the corrected conjunct-(e) semantics; receipt the harness
edit in the commit), k210FieldOnlySelfImportDoesNotVeto +
k210UnitPinsSameFileOrder (gaps), k230 (occurrence short-circuit probe),
and k204's WILDCARD-IMPORT ADMIT-CONTROL ARM (the issue routes it here
verbatim — "its wildcard-import admit-control arm pins this PR's mint
arbitration; the reject arm's IGNORABLE_TOLERANT_TAIL production is
#300's — the k226 pattern"). The k204 reject arm stays #300's.

### D2 — Producer-evidence channel (C7vvC)

`producerEvidenceOwners(scanner, framework)`: the set of owner type names
whose members declare a CANONICAL producer, computed ONCE per model build in
BoundedFrameworkModel beside `promotionsFor` (:165, the :132-135 precedent).
The pass REUSES the FrameworkBeanScanning producer predicates
(`isProducer`/`cdiProducerAnnotation`) over files×methods with the SAME
`ownerTypeFor` normalization `injection.ownerType()` uses — never a
transcribed copy; k148b probes the name-domain equivalence by run (a nested
owner minted under its true declaring name).

`memberGatewayAllows` gains the set (+ the defenses supplier, D3). The
producer arm admits a NESTED owner ONLY when BOTH:
  isArcBeanClassShape(scanner, file, owner)  (without this gate, enums/
                                              local classes/abstract member
                                              classes/@Vetoed types
                                              false-admit; the K115 class,
                                              a false DEFINITE)
  && producerEvidenceOwners.contains(owner)
and it sits BEFORE the @Path fallthrough (arm-order verified by round-1:
preserves K134 anon-first, K128 promoted, K118 top-level early return,
K115/K118 nested candidate, K121 @Path+shape).

Thread 4950954399 (producer evidence for the file's FIRST type): RULED —
do NOT thread the top-level arm. The early return
(FrameworkInjectionScanning:279-285, `owner.equals(file.typeName()) →
componentOrPath`) stays authoritative for top-level owners; threading
producer evidence past it is a behavior change with no pinning cell and no
issue sanction. File the follow-up and post the disposition on the routed
thread — never silent.

### D2 cells

k148b (nested producer evidence + the name-domain probe; k148's anon half is
on main), k176 (post-outer nesting), k218 (spaced qualified producer).

### D3 — Witness point defenses at the mint

`witnessPointDefensesDecline(...)` in MintArbitration. SPECIFICATION
(REVIEW_302_2 finding 5): the mint-side checks at InjectionMemberScanning
:82-88 (static under both frameworks, FINAL under QUARKUS only), :113-116
(interface-kind, null innermost), :167 (method static) STAY VERBATIM at the
mint — nothing moves. The supplier is ADDITIVE, consumed only by the D2
producer arm, and its defense list is: anonymous owner (the K134 class),
member-level static/final on the INJECTED MEMBER (never the OWNER's
static-ness — a static-nested producer owner is shape-valid and
`hasStaticMemberEvidence` at FrameworkEntrypointScanning:481-490 already
handles nesting), and the kind exclusions isArcBeanClassShape already
carries. The supplier consult sits AFTER the
`isArcBeanClassShape && producerEvidenceOwners` conjunction (it vetoes, it
never admits).

Cells: k158 (static defenses at the mint; the archive-lane k158 exists at
SourceArchiveAdapterTest:80 — the FactsTest cell is new), k182/k182b (the
@Produces shadow cells, de-mis-routed from #301; k182b pins the INHERITED
member-namesake producer shadow — REVIEW_302_2 finding 3; K190 pins the
qualified-spelling bypass: `@jakarta.inject.Inject` stays valid when a
namesake is inherited).

### D4 — Producer-admit shadow matrix (the producer arms)

At the producer admit sites (FrameworkBeanScanning.isProducer →
cdiProducerAnnotation):
- the member-scope `@interface Produces` shadow is ALREADY SHARED by both
  import paths (TextLayer12:360-367: `shadowed = memberTypeShadowsImportFor
  (...) || (wildcardCdiImporter && topLevelProduces)` applied to the one
  `annotation.equals("Produces") && importsCdiProducer(file) && !shadowed`
  conjunct — REVIEW_302_2 finding 3). D4 adds NO dead arm there.
- the MISSING conjunct is the INHERITED member namesake: `class Base
  { @interface Produces {} } class Impl extends Base { @Produces ... }` +
  a canonical import — `Base.Produces` is inherited, shadows the import
  (JLS 6.4.1: inherited member types sit ABOVE single-type import) → false
  producer admit → false producerEvidenceOwners entry → false injection
  DEFINITE downstream (C7vvC is this PR's headline). Add the
  `InheritedMemberNames.inheritedMemberTypeNames` conjunct (BODY-scoped)
  at `cdiProducerAnnotation` for BOTH import paths; the FLPATH-5124
  multi-level/implements residual stays receipted. Pinned by k182b.
  SIGNATURE/THREADING (REVIEW_302_3 finding 7, corrected by REVIEW_302_4
  finding 1): `cdiProducerAnnotation` is static `(file, ownerTypeName,
  block)` — the conjunct needs the `scanner` (InheritedMemberNames'
  per-scanner memo, WeakHashMap at InheritedMemberNames:139-141), so the
  signature gains it. The caller set is THREE sites, not one:
  FrameworkBeanScanning:199 (production, scanner in scope) and the two
  direct static calls in `WsQualifiedAnnotationNameTest:989/:998`
  (`syntheticSource` builds a bare SourceFile with no context; the file's
  `quarkusContext` helper at :671 builds a scanner over the fixture — the
  edit reworks both call sites through it). Both test-site edits are
  SANCTIONED by this plan and receipted beside the `staticImportShadows`
  harness receipt. The production caller already passes the right owner
  (`scanner.ownerTypeFor(file, method)`, the method's true declaring
  type; BODY/IncludingSelf correct per JLS 6.3, the #301 discipline). If
  PMD forces a helper placement change, behavior stays identical and the
  placement is receipted per AGENTS.
- the interface-kind accessibility conjunct reads the HOLDER's kind (JLS
  §9.5 implicitly-public members), never the member's own (thread 4950954419
  producer half — accepted HERE, receipt in the plan; #303 owns the
  witness-gate half);
- spaced wildcard producer admits (k201-class): the spaced
  `import jakarta . enterprise . inject . * ;` arms the shadow term exactly
  like the compact one — on main at TextLayer12:336-342; the cells pin it at
  the FACT level (not redundant).

### D5 — Identifier-ignorable tolerance on import matchers (thread 4950954389)

(i) IGNORABLE TOLERANCE IN EVERY SEGMENT — the per-segment CAPTURE classes
    AND the final tail — at ALL SIX matcher sites (REVIEW_302_1 finding 9 +
    REVIEW_302_2 findings 1 and 4): the five on main
    (TextLayer05:29-30 `importsCdiProducer`; TextLayer06:85
    `extractImportedNames`; TextLayer06:102 `extractOnDemandImportPackages`;
    TextLayer12:341-342 `wildcardCdiImporter` [#357 round-2: the cite
    is the PRE-D5 location; the D5 build deleted the literal-keyword
    regex and moved the flag to TextLayer05:105-119 @ 1cfc22a3];
    TextLayer06:157
    `hasOnDemandImport`) plus MintArbitration's NEW single-static probe
    (D1 conjunct (e)). The segment classes widen to
    `[\w.*\p{javaIdentifierIgnorable}]*+` — EXCEPT at
    `extractImportedNames`, where `*` is EXCLUDED (segment class
    `[\w.\p{javaIdentifierIgnorable}]*+` — REVIEW_302_3 finding 5: the
    on-demand-`.*`-lines-fail-the-`;`-at-`*` invariant is documented
    load-bearing prose at TextLayer06:80-92, and
    AnnotationSurfaceWildcard:272 uses `importedTypes(...).isEmpty()` as
    PROOF of "no explicit import"; a run probe verifies the :272
    emptiness proof still holds post-widening) — and the tail gains the
    ignorable class before `\s*;` — ALL POSSESSIVE (every matcher carries
    the REVIEW_300_01 non-possessive-HANGS receipt; the {0,64} iteration
    bound interacts with the widened class — re-probe `a` + `.a`×2000
    with no `;` against EVERY augmented tail). NEVER
    `\p{javaJavaIdentifierPart}` — a substantive suffix is a DIFFERENT
    type and must keep declining (U+0301 receipt).
    SUPERSEDED (#357 round-1 fold, impl-review finding 1 + fresh-eyes
    edges): the R7 widening (PR #340 round 1, PLAN-340-CR1) landed the
    `\p{javaJavaIdentifierStart/Part}` JLS 3.8 classes at ALL FOUR
    import parsers — the "NEVER `\p{javaJavaIdentifierPart}`"
    instruction above is the PRE-R7 design record, NOT the build
    instruction; k346 pins `import café.Inject;` → decline and breaks
    mechanically under any re-narrowing. The {0,64} ITERATION BOUND is
    ALSO GONE — #340 CR3 (thread 4981861849) replaced it with the
    forward-token scan (unbounded possessive repetitions; compact,
    spaced, and first-dot-spaced bodies of ANY dot count parse whole;
    the failing match is linear — the tightDot spaced probes), and the
    fail-closed unparsedImportMentions guard covers whatever a drop
    would hide (k347). The substantive-suffix invariant survives (U+0301
    keeps declining — a different name), and the possessive-tail
    re-probe instructions remain in force. The same supersession
    applies to the pre-D5 \u200C premises above ("pre-D5,
    `import other.\u200CInject;` is invisible" — under the current
    classes the FINAL-segment \u200C form is CAPTURED and normalizes to
    the foreign name → decline; the SEGMENT-LEADING form is MALFORMED
    input — see the Probes section's #357 round-2 correction — and its
    dropped line fails closed) and to the D5
    shapes-by-run list ("admit — interior segments, post-D5(i)" was the
    pre-R7 expectation; segment-leading \u200C cannot start an identifier
    → the line drops → fail-closed decline).
    CONSISTENCY REQUIREMENT (REVIEW_302_3 finding 2): `wildcardCdiImporter`
    has NO capture class to widen — it matches the literal keywords
    `(?:jakarta|javax)\s*\.\s*enterprise…` (TextLayer12:341-344). After
    `importsCdiProducer` is widened, `import
    jakart\u200Ca.enterprise.inject.*;` (javac-probed fact:
    `jakart\u200Ca` normalizes to the SAME identifier as `jakarta`
    after ignorable stripping — no single JLS chapter carries the
    equality; the probe receipts govern) admits THERE while wildcardCdiImporter
    still misses it → `shadowed` under-fires → a false producer admit →
    false producerEvidenceOwners entry → false injection DEFINITE. The
    pair is widened TOGETHER: wildcardCdiImporter gets its own
    keyword-internal ignorable classes (or a normalized pre-scan), pinned
    SUPERSEDED (#357 round-2, fresh-eyes edge 4): the literal-keyword
    regex was DELETED in the #302 D5 build — wildcardCdiImporter is now
    the tolerant parser's cdiWildcard flag (TextLayer05:105-119 @
    1cfc22a3; the plan's own implementation record at the D5 section
    receipts the deletion), so the consistency requirement above is the
    PRE-D5 design record; the k353-family pins hold against the parser
    pair that EXISTS
    by the probe `import jakart\u200Ca.enterprise.inject.*;` + top-level
    `Produces` + `@Produces` method → DECLINE. Sweep of the remaining
    literal-keyword matchers in the family:
    `hasOnDemandImport(sourceFile, "java.lang.reflect")`
    (TextLayer09:111 — normalized-set path, safe) and
    `hasOnDemandImport`'s `Pattern.quote` fallback — RECEIPTED, not
    "safe" (REVIEW_302_4 finding 4: it has NO capture class; the
  tight-dot quote form MISSES a spaced or non-ASCII package name — a
    decline-direction miss receipted here, never silently widened).
    The `\u200C` shapes, corrected (#357 round-2 receipt — the two
    segment-leading entries are MALFORMED input, not legal imports:
    U+200C is identifier-PART but never identifier-START, so a segment
    cannot begin with it and the line cannot compile; in the current
    tree the line drops from every capture and the
    unparsedImportMentions guard fails closed → DECLINE):
    `import jakarta.enterprise.inject.\u200CProduces;` (malformed →
    fail-closed decline), `import
    jakarta.\u200Centerprise.inject.Produces;` (malformed → fail-closed
    decline). The LEGAL forms and their probed outcomes:
    `import other.Produces\u200C;` (trailing — captured, normalizes to
    the foreign name, declines through the PRODUCER arm's explicitOther
    gate — importsCdiProducer's foreign-import veto, TextLayer05:37-43,
    k197's receipts; NOT conjunct (f), which is the INJECTION arbiter's
    veto over INJECTION_MARKERS only);
    `import jakarta.enterprise.inject.Produces\u200C;` (trailing —
    captured, normalizes to the canonical name, admits);
    `import jakarta.enter\u200Cprise.inject.Produces;` (mid-identifier —
    legal, normalizes to the canonical name, admits; k198's own shape);
    `import jakarta.inject\u200C.*;` (TAILED — U+200C before the `.`,
    legal, arms per its cell receipts;
    `k204IgnorableTailedWildcardImportAdmitControl`'s own shape, R14's
    own precise phrasing).
(ii) normalize-before-precedence — a per-site verification sweep with
    receipts: the three `CDI_PRODUCER_ANNOTATIONS.contains` sites on main
    are ALREADY normalize-covered (TextLayer05:37-38 capture-then-normalize;
    TextLayer16:355-356 via normalizedAnnotationCapture →
    normalizeAnnotationText, State:250-261; TextLayer12:364-365
    transitively — the normalization happens in `annotationOccurrences`'
    occurrenceHead (TextLayer09:59-60: `normalizeAnnotationText` on the
    matched head, and ANNOTATION_OCCURRENCE's identifier-part class
    captures U+200C; `annotationType` itself does NOT normalize —
    REVIEW_302_2 finding 7 reword). The reference-tree shape
    (`contains(group(1).replaceAll("\\s+",""))`) no longer exists. VERIFY
    BY RUN that `import jakarta.enterprise.inject.Produces\u200C;` already
    classifies canonical post-#300 — if it passes, the thread reply is the
    receipt, not a code change; if it fails, the fix goes here and
    (i)/(ii) are probed together. Siblings named in the sweep:
    canonicalQualifiedAnnotationName, classLiteralName (State:235),
    importsCdiProducer, the Resource import site TextLayer16:330-331
    (compares importedTypes output against the compact literals
    "jakarta.annotation.Resource"/"javax.annotation.Resource" with .equals,
    no normalize AT the comparison — SAFE BY CONSTRUCTION post-widening
    because extractImportedNames normalizes captures at TextLayer06:89;
    the by-construction argument goes on record, REVIEW_302_4 finding 4),
    and canonicalImport's importedTypes consumers generally.
(iii) negative control: `import other.ProducesX;` still ADMITS through the
    wildcard (over-tolerance silently drops genuine producers).
Walk-local arms use `javaJavaIdentifierStart/Part` (JLS 3.8 — `import
café.Produces;` is legal Java); the shared seams' ASCII shape was the
#246 receipt — SUPERSEDED by the owner-receipted R7 widening (PR #340
round 1, PLAN-340-CR1): the widened JLS 3.8 classes are the CURRENT
contract, pinned by k346/k347; never silently re-narrow.

### D5 cells

k197, k198, k201SpacedWildcardProducerAdmits (K201x/K201y are PROBE LABELS;
the foreign-import arms' real pins are k202/k202b/k203/k203b under D1).

## Ledger amendment

`EntrySurfaceCoverageLedger` entry 9 (:192-209) declares verbatim: "the
ADMISSION gates stay strict family-wide (a wildcard never arms a gate —
importedTypes reads explicit imports only)." D1 DELETES exactly that
boundary for the injection markers. Amend entry 9's rationale (or add a
new entry for the wildcard-admit injection mint + its marker) IN THE SAME
COMMIT as the D1 GREEN — the consistency-test prose must never go stale.

## Cell map (FactsTest cells this PR adds; one case per root — K191)

k148b, k158(facts), k176, k182, k182b, k190, k197, k198, k201SpacedWildcard,
k202, k202b, k203, k203u, k203b (REVIEW_302_3 finding 6: four cells, four
roots), k204(admit-control arm), k205, k205b, k206, k207, k209,
k209Unit, k210, k210Unit, k218, k222, k225 (compact units — JEP 512; probe
the samePackageTypeCandidates compact-unit behavior by run and satisfy all
three isCompactUnit gates with the fixture), k230. Existing cells are NEVER
edited (zero-edit rule) except the SANCTIONED additions this plan receipts
explicitly: the `staticImportShadows` harness (D1 cells) and the two
direct `cdiProducerAnnotation` caller edits in
`WsQualifiedAnnotationNameTest` (D4, the lines-989/998 call-site updates
receipted at the D4 section).

## Routed-thread dispositions (no silent residuals)

- 4950954389 (foreign Produces imports + ignorables): D5(i) fixed at the six
  tails (every segment); D5(ii) verified-by-run with per-site receipts;
  reply on the thread with the pushed hash.
- 4950954529 (K225 fixture filename): k225 is built fresh here — the fixture
  naming follows the thread's rename from day one; receipt in the cell's
  commit.
- 4950954399 (producer evidence for the file's first type): RULED — follow-up
  filed as #338 + disposition posted on the thread; the top-level arm is untouched
  (D2).
- 4950954419 (sibling obligation): the producer half accepted HERE (D4);
  the witness-gate half is #303's — receipt the split in both dispositions.
- 4950954427: NON-INTERFERENCE — the `Inject\s*;` matchers move nowhere (no
  hoist in a fresh build); #303's fix lands directly in MintArbitration when
  it arrives. Receipt in the PR body.

## Probes (every one run, none dispositioned by inspection)

- Boundary matrix per changed matcher: empty component, single char,
  prefix/suffix OVERLAP, exact-boundary lengths.
- The bot's exact shapes by run, corrected (#357 round-2): `import
  other.Produces\u200C;` (trailing, legal — declines, foreign),
  `import jakarta.enterprise.inject.Produces\u200C;` (trailing, legal —
  admits, canonical), `import
  jakarta.enterprise.inject.\u200CProduces;` and `import
  jakarta.\u200Centerprise.inject.Produces;` (MALFORMED input —
  segment-leading U+200C cannot start an identifier, the line cannot
  compile; it drops from every capture and the fail-closed guard
  yields DECLINE, never the pre-R7 "admit — interior segments"
  expectation), `import other.ProducesX;` (wildcard admits),
  `import café.Produces;` (walk-local arm),
  `import jakart\u200Ca.enterprise.inject.*;` + top-level `Produces` +
  `@Produces` method (DECLINE — the wildcardCdiImporter consistency pin;
  #357 round-2: the pin now holds against the POST-D5 parser pair — the
  tolerant TextLayer05 parser, not the deleted literal-keyword regex,
  REVIEW_302_3 finding 2),
  `import static x.Inject.REGION;` + wildcard + `@Inject` (ADMIT — vacuous,
  conjunct (e) cell), `import static x.Outer.Inject;` (DECLINE — the
  dedicated probe), `import static x . Outer . Inject ;` (DECLINE — the
  spaced form, REVIEW_302_3 finding 3), `import static x . Outer . Inject
  . * ;` (ADMIT — vacuous, the spaced on-demand-static form),
  `import static x.Inject.*;` (ADMIT — vacuous, JLS 6.4.1),
  `import other.\u200CInject;` + `import jakarta.inject.*;` + `@Inject`
  (DECLINE — post-D5, conjunct (f) soundness, REVIEW_302_4 finding 2).
  #357 round-2 correction (the current mechanism; the historical
  receipt above stands as #302-build history): the line is MALFORMED
  input — segment-leading U+200C cannot start an identifier, so the
  line cannot compile; in the current tree it drops from every capture
  and the DECLINE comes from the unparsedImportMentions fail-closed
  guard, not from the legal-foreign-import reading of conjunct (f).
  The LEGAL form of the finding-2 premise is `import
  other.Inject\u200C;` (trailing): captured, normalizes to the foreign
  name `other.Inject`, and declines through conjunct (f) legitimately.
- Rejected-shape timing for the regex changes (hostile 2000-`.a` chains
  with no `;`, against EVERY augmented tail — the WsQualified precedent;
  #357 round-3: the {0,64} iteration bound is GONE — the CR3
  forward-token scan carries unbounded possessive repetitions, so the
  timing probe targets the CURRENT shape: any-dot-count failing
  matches against the widened classes' possessive tails, linear by
  construction — the tightDot spaced probes pin it).
- The `\u200C` vs U+0301 split (ignorable vs identifier-part) — verified by
  run in rounds 1-2; re-verify in the D5 RED receipt.
- The samePackageTypeCandidates compact-unit behavior — by run, pinned in
  k225.
- Active-row fixtures: probe every child's CHILD_BEAN flag before trusting
  a red (the import-present/marker-absent class struck four times).
- Fixture gates: one case per root (K191); the three isCompactUnit gates
  for k225.

## Sibling sweeps (per finding, never site-scoped)

Every matcher/conjunct fixed triggers a full-tree sweep for the same
pattern class: all import matchers (the six D5 tails + extractImportedNames,
onDemandImportPackages, importedTypes, hasOnDemandImport), all identity
comparisons against compact-string canonical sets (the three
CDI_PRODUCER_ANNOTATIONS sites + SPRING_* maps), all mint sites (field/method
— constructor ruled out with the K119 receipt), both producer arms
(FrameworkBeanScanning isProducer path and the wildcard producer path).
Fix or explicitly receipt each.

## Residuals (documented, decline-direction unless noted)

- SAME-PACKAGE SCAN-COVERAGE BOUND (D1 conjunct (d)): the walk sees only
  SCANNED compilation units; a same-package `Inject` declared in an
  unscanned CU binds above the wildcard import at runtime → the arbiter's
  admit is a false DEFINITE in that shape — VISIBILITY-MARKED
  (the D1 dedicated channel, `javacInjectionWildcard`), never silent.
  OWNER-RULED ACCEPTED (2026-12-19, the #357 round-1 escalation): the
  bounded-model contract — the selection is the world; the same exposure
  pervades every cross-file decision, so a single-site certainty cap
  would be inconsistent. AGENTS:
  incomplete scans must be visible. Follow-up: #359 (entry-surface
  package-coverage awareness).
- FOREIGN ON-DEMAND AMBIGUITY (REVIEW_302_2 finding 6): `import
  jakarta.inject.*; import com.foo.*;` with a `com.foo.Inject` — ambiguous
  or non-canonical binding the six conjuncts cannot see; bounded under a
  compilable-input contract (two on-demand imports of the same simple name
  do not compile); covered by the same D1 marker on raw-text lanes.
- SINGLE-STATIC FIELD IMPORT (REVIEW_302_3 finding 4): `import static
  x.Fields.Inject;` where `Inject` is a static FIELD — textually
  indistinguishable from the TYPE form, so the (e) probe declines it; a
  field import does not bind in the type context of `@Inject` (JLS 6.5.2),
  so the correct outcome would be ADMIT. Decline-direction (a lost fact,
  never a fabrication); cross-file member-kind resolution is out of scope
  (follow-up candidate via InheritedSuperclassResolution when the owner
  file is in the scan).
- The wrapper residual (ownerTypeName == null skips the shadow guard) is
  inherited from the engine and unchanged here.
- Multi-level inheritance / implements-clause namesakes: the #301-documented
  false-attribution residual stays (FLPATH-5124); D4's inherited conjunct
  is SINGLE-LEVEL, matching the #301 arm. The consequence extends through
  D2: a multi-level inherited `@Produces` namesake (a nested owner whose
  indirect superclass declares `@interface Produces`) can admit that owner
  into the producer-evidence set and its injection points as false
  DEFINITEs — the same false-attribution class the AGENTS residual names
  (the owner-ruled binding rules doc, FLPATH-5124 follow-up candidate).
  OWNER-RULED ACCEPTED (2026-12-19, the #357 round-1 escalation): the
  extension of the documented residual to the producer-evidence path is
  the owner's ruling; the same class is already receipted for unscanned
  direct superclasses. Follow-up: #360 (full-chain resolution).
- 4950954399 top-level producer evidence: follow-up filed — #338 (D2 ruling).
- Wildcard trust at the mint admits with DEFINITE mint but the FACT
  certainty path is unchanged (exactBinding/exactCandidate ceilings) and
  the marker is visibility-only (the #209 contract).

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
  unnamed; line cites. All folded. Rulings: constructor registry-only
  (K119); 4950954399 follow-up; producer set reuses FrameworkBeanScanning
  predicates; ledger entry 9 amended in the D1 commit.
- REVIEW_302_2 (round 2): 7 findings — F1 CRITICAL (importedTypes is
  invisible to `import static`; conjunct (e) needs a dedicated probe in
  MintArbitration, a sixth D5 tail, a pinning decline cell, and vacuity
  pins on k202/k203); F2 MAJOR (wildcard-admit mint carries the
  `injection_wildcard_ambiguous` visibility marker — trust-and-mark
  precedent); F3 MAJOR (D4's real gap is the INHERITED member-namesake
  conjunct at cdiProducerAnnotation, both paths; the member-scope shadow is
  already shared — dead arm avoided; k182b pins it); F4 MAJOR (D5(i)
  widens the per-segment classes too — every segment, the issue's own
  pitfall line); F5 MINOR (D3 supplier additive-only, defense list,
  arm-order after the shape∧producer conjunction, member-not-owner
  static); F6 MINOR (foreign on-demand ambiguity → marker + residual);
  F7 MINOR (occurrenceHead, not annotationType, normalizes — prose). All
  folded.
- REVIEW_302_3 (round 3): 7 findings — F1 CRITICAL (the round-2 marker
  fold was mechanically wrong: the qualifierAbstention slot is
  fail-closed — BoundedFrameworkModel:446-448 caps it to UNRESOLVED and
  :825 mislabels it as a qualifier decline; the marker now follows the
  BeanCandidate.profileWildcard dedicated-field precedent, own attribute
  family javacInjectionWildcard, stated coexistence rule); F2 MAJOR
  (wildcardCdiImporter/importsCdiProducer widening consistency — the
  literal-keyword matcher misses `jakart\u200Ca` while the widened
  capture admits it → under-firing shadowed → false producer DEFINITE;
  the pair is widened together and pinned) [#357 round-2 SUPERSEDED
  note: the literal-keyword regex was deleted in the #302 D5 build —
  wildcardCdiImporter is the tolerant parser's cdiWildcard flag
  (TextLayer05:105-119 @ 1cfc22a3); the consistency pin holds against
  the parser pair that exists]; F3 MAJOR (the (e) probe
  adopts the family's `\s*\.\s*` inter-segment alternation — the spaced
  static import missed it); F4 MINOR (single-static FIELD import
  textually indistinguishable → receipted decline-direction residual);
  F5 MINOR (extractImportedNames keeps `*` OUT of its widened segment
  class — the on-demand-`.*` invariant and the
  AnnotationSurfaceWildcard:272 emptiness proof stay load-bearing); F6
  MINOR (k202/k202b/k203/k203b — four cells, four roots, per K191); F7
  MINOR (cdiProducerAnnotation signature gains the scanner; PMD
  placement receipt). All folded. Fold verification of rounds 1-2: F1-F7
  landed (F2's mechanism corrected here); settled rulings re-checked, not
  re-litigated.
- REVIEW_302_4 (round 4): 4 findings, architecture verified SOUND (the
  marker channel, the conjunct set, the cell map, all load-bearing cites
  accurate; every InjectionPoint consumer traced; wildcardCdiImporter
  confirmed the only literal-keyword matcher — TRUE AT ROUND 4; the
  #302 D5 build later deleted the regex entirely) — F1 MAJOR (cdiProducerAnnotation
  has THREE callers: the two direct static calls in
  WsQualifiedAnnotationNameTest:989/:998 break at compile under the
  signature change; both edits sanctioned and receipted, reworked through
  the file's quarkusContext helper at :671); F2 MAJOR (build order stated:
  D4 → D3 → D2, D5 before/with D1's arbiter GREEN — conjunct (f) is only
  sound post-D5; the other.\u200CInject probe added — #357 round-2 note:
  that probe's line is malformed input and the current-tree DECLINE
  comes from the fail-closed drop guard, see the Probes section's
  corrected entry); F3 MINOR (the
  five-file marker wiring list named); F4 MINOR (the Resource site
  TextLayer16:330-331 receipted safe-by-construction; hasOnDemandImport's
  Pattern.quote fallback receipted, not "safe"). All folded. Verdict:
  architecture READY; confidence 91.
- REVIEW_302_5 (round 5, closing): all four round-4 folds verified landed;
  every code cite spot-checked holds (one non-blocking nit: quarkusContext
  is defined at WsQualifiedAnnotationNameTest:1345-1367, :671 is a call
  site — a named-method anchor, re-derive at cut time); build order
  internally consistent; five-file wiring list exhaustive; all 29 findings
  accounted; no dangling superseded text; no structural regressions.
  VERDICT: **LOOP CLOSED — READY-FOR-RED, confidence 93.**

## Implementation record (2026-12-18)

Built in the plan's order D4 → D3/D2 → D5 → D1, one RED/GREEN pair per
item, gates by EXIT CODE after every item:

- D4: RED_302_1 4705d7bf / GREEN_302_1 c2bf5209 — k182/k182b/k190; the
  inherited member-namesake conjunct at cdiProducerAnnotation (scanner
  param; the two WsQualifiedAnnotationNameTest sites reworked through
  quarkusContext per REVIEW_302_4 F1).
- D2/D3: RED_302_2 93ab7f40 / GREEN_302_2 a1975d50 — k148b/k176/k218/
  k158; producerEvidenceOwners beside promotionsFor; the producer arm
  gated by isArcBeanClassShape; witnessPointDefensesDecline; the
  4950954399 ruling (top-level arm untouched — follow-up filed: #338).
- D5: RED_302_3 bbfbb680 / GREEN_302_3 d5aa4906 — k197/k198/k201; the
  ONE parser (cdiProducerImports) serving both producer-import
  decisions; the wildcardCdiImporter literal-keyword regex deleted
  (the REVIEW_302_3 F2 consistency class dies by construction);
  extractImportedNames keeps `*` out (REVIEW_302_4 F5); rejected-shape
  timing + emptiness-proof probes run.
- D1: RED_302_4 68ab3c67 / GREEN_302_4 c7544bbc — 16 cells + the
  staticImportShadows harness + k203u unit pin; arbitratedSimpleInject
  Admit (canonicalAmbiguity's arms consulted directly + conjuncts (c)
  (d) (e)); the DEDICATED wildcardMint channel (InjectionPoint
  component + javacInjectionWildcard family; the constructor mint
  stays registry-only per K119); ledger entry 9 amended in the same
  commit; published seam names staticImportShadowsSimpleName /
  holderMemberTypeCanBind (#303's import-back); k204 REDEFINED to the
  wildcard-import admit-control arm — the reject arm's
  IGNORABLE_TOLERANT_TAIL production is #300's (the k226 pattern),
  receipted in the cell javadoc.

Final gates on c7544bbc: make adapter-test zero failures (default
2334 + sootup 335 + large 1); make java-lint PASS (baseline 7);
make adapter-coverage floor met (jacoco check exit 0; the java25 lane
joins the denominator, 14 tests). One interrupted adapter-test run
showed two e2e sootup failures (quartz-registrar/router-dsl) — a
CONCURRENT-BUILD artifact (two maven invocations raced on target/);
the clean full-lane rerun is zero-failures across all four report
directories. NEXT: the post-implementation adversarial review loop
(implementation-alignment + fresh-eyes) to >90%, then the PR.

## Confidence

FINAL: **0.93 — LOOP CLOSED (round-5 verdict), READY-FOR-RED.** Build
order for implementation: D4 → D3 → D2 → D5 → D1 (D5 before D1's arbiter
GREEN; D2 after both its dependencies).
