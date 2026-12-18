# PLAN-319 — T-4: the clause-parsing rung (type-parameter clauses, the extends clause, rung 4: the one-level inherited-member walk)

Status: the T-4 tier plan of the #264 from-scratch decomposition
(`docs/plans/SPLIT-264-v2.md`, PR-286 branch — SPECIFICATION only).
Issue #319; depends on T-1 (#316), T-2 (#317), T-3 (#318) — merged at
a0663e41. The reference implementation (PR-286 head 477aa3f1:
`WildcardBindingUniverse.inheritedMemberAdjudication` /
`levelInheritedVerdict` / `fullUniverseTypeFile`, the
`WildcardBindingResolution` typeParameterState machinery, and the
`JavacTypeParameterClause.parseNoArgument` / masked overloads) is read
as the acceptance matrix; its code is REBUILT FRESH against the
T-1/T-2/T-3 seam (the split record's owner exception: rebuilt clean,
never transplanted).

## 0. Spec basis (verbatim requirements of record)

From the #319 body / SPLIT-264-v2 T-4:

- **Goal**: "the TYPE-PARAMETER clause machinery first — the
  `JavacTypeParameterClause` adapter discipline (the load-bearing
  round-1 M-1 rewrite): the sentinel mapping (no clause ⇒ empty;
  failed parse ⇒ ABSTAIN, never empty), the lazy-extraction gate, the
  `h ()`/overload anchor hardenings (R2-1/R2-8), the third adapter
  state (round-2), and the `<@Mark Path>` abstention fixtures with the
  valid TYPE_PARAMETER annotation and compilable shapes (the R22
  discipline) — then the extends-clause reader — positional,
  depth-aware keyword boundaries (`permits` only at a real clause
  boundary; `permits.Base` is a package name; `@Mark(1 < 2)` never
  poisons depth; `non-sealed`/`extends permitsBase` are single
  identifiers) — plus the one-level inherited-member walk and the
  deeper-hierarchy abstention (a superclass with its own
  extends/implements clause keeps level-two-plus UNENUMERABLE ⇒
  abstain — the AGENTS-documented multi-level residual, pinned by its
  own cell, distinct from the kind-gate R18-7 shape that T-5 owns)."
- **Interim-abstention clause**: "an extends SIMPLE name with any
  single-static import of that name ⇒ ABSTAIN until T-5 lands (the
  R10-9 decoy hazard: resolving the same-package decoy would mint a
  false SHADOWED on main for the interim)."
- **Acceptance cells**: "the permits-boundary family (P17, R10-8, the
  round-13/14 cells); the inherited shadow; the
  unenumerable-superclass abstention; the enclosing-chain lexical rung
  (P4/P8/P11b); `implements`-clause unenumerability; the R10-2
  intersection-bound cell's CLAUSE side (`<T extends A & B>`); the
  JDK-4901280 header-scope rule and the occurrence-site rung keying."
- **Pitfalls**: "clause-slice grammar is probed empirically for the
  boundary classes (prefix/suffix overlap) per AGENTS — never by
  inspection."
- **FLPATH-5124 (the ADMIT-direction residual this tier CLOSES at the
  ladder)**: the T-1 receipt (PLAN-316 §9 finding 1) probed BOTH trees
  byte-identical — `other.Base` declaring a member `@interface Path`;
  `Usage extends Base` + canonical import + simple `@Path` ⇒ main
  trusts the occurrence (no marker) — the exposure is pre-existing
  main behavior carried by the canonicalSimple admission. **Since the
  #336 freeze-lift (1608e5ba, between T-2 and T-3) the ROUTE-level
  exposure is closed by the loop-level drop**
  (`AnnotationSurfaceWildcard.ladderTrustedArguments` drops every
  occurrence rejected by `InheritedMemberNames.inheritedMemberTypeNames`)
  — the surviving defect is VERDICT-level over-broadness (the seam's
  PROVEN_CANONICAL, the javadoc NOTE receipted for the seam's own
  correction): the ladder mints a false PROVEN over a member-bound
  site, and every future consumer of a PROVEN verdict (T-6's
  baseline, the T-8 lane arms) would trust it. T-4's rung 4 answers
  that shape SHADOWED at the seam.

From PLAN-264-coderabbit (the rows this tier owns — the reference's
converged semantics, rebuilt not transplanted):

- **M-1 (GROUP C)**: REUSE the hardened `JavacTypeParameterClause` —
  both clause adapters are thin entry points over it; no second clause
  parser enters the tree.
- **The sentinel mapping (GROUP E minor-6, load-bearing)**: null
  MethodInfo ⇒ EMPTY (header site — no method arm, no abstention); a
  non-null MethodInfo whose clause parse fails ⇒ ABSTENTION. The two
  never conflate.
- **The third adapter state (round-2 minor-2)**: an owner-chain level
  whose declaration is not found is DISTINCT from null (abstain) and
  empty (no namesake) — the defense-in-depth branch, unreachable for
  declared owners under containment; cell 9's containment/sibling
  half is the pin (the empty-chain branch itself is correctly
  unreachable for declared owners and carries no dedicated fixture).
- **R2-1**: the no-arg anchor tolerates `\s*` between name, `(` and
  `)`, whole-token verified, first-match declarator semantics.
- **R2-2**: abstentions are COLLECTED across the method clause AND
  every owner level; a definite NAMESAKE at any scope wins
  immediately.
- **R2-8**: the overload cell uses same-name methods and asserts both
  arms.
- **R4-16 (B′)**: the no-arg anchor must not bind INSIDE a leading
  annotation (`@meta.findAll()` before the declarator).
- **R7-7**: whitespace-only parameter text (`findAll( )`) dispatches
  to the no-arg anchor.
- **R7-15/R10-8/P17**: the extends slice ends at top-level
  `implements` OR a POSITIONAL `permits` (preceded by an identifier
  boundary, followed — after whitespace — by an identifier start,
  never `.`); an empty slice after the boundary ⇒ UNPARSEABLE, never a
  fabricated "no hierarchy" clear.
- **R11-5/R13**: every top-level permits occurrence is tested
  positionally, depth-aware (`@Mark(permits = 1)` shielded by paren
  depth; `@Mark(1 < 2)` never poisons the angle depth;
  `extends permitsBase` is one identifier).
- **GROUP A (CR-…108/…137)**: the walk covers the occurrence's
  ENCLOSING CHAIN (declaration containment, GROUP F — never a
  `$`-name split), innermost first; at a CLASS-HEADER occurrence the
  owner's OWN inherited members are NOT in scope (JDK-4901280) — skip
  level 0; every ENCLOSING level IS in scope; METHOD-BLOCK occurrences
  check the owner AND all enclosing levels. The walk is EXHAUSTIVE:
  abstentions collect and continue; SHADOWED only on a PROVEN member.
- **The 4b composition per level**: a proven member at any in-scope
  level ⇒ SHADOWED (definite beats abstention, the 4-before-4b
  order); a superclass with its own extends/implements clause (beyond
  the first extends name, or on the resolved superclass when the name
  has no declared direct member) keeps the deeper set UNENUMERABLE ⇒
  abstain; `implements` on the LEVEL ITSELF ⇒ unenumerable; a level
  with no extends and no implements ⇒ clear (implicit Object/Enum/
  Record declare no nested types).
- **R7-12/P12 (hiding)**: a DECLARED direct member of the name on the
  resolved superclass resolves the name (JLS 8.5 hiding is
  access-independent) — the hit wins; the beyond-level-one abstention
  applies only to the ABSENCE proof.
- **R4-12/GROUP F**: levels from declaration containment; a
  local-class level (`isLocalType`) COLLECTS an abstention and the
  walk continues (an outer definite still wins); a declared
  `Usage$1`/`Usage$Nested` name proceeds under its own declaration,
  never borrowing a sibling's.
- **R2-7 (perf)**: the clause entry points gain masked-source
  overloads; the ladder passes the cached
  `SourceMetadataScannerFileExtracts` mask (verified equal pipeline:
  `maskStringLiterals(structuralSource)` where structuralSource ==
  `stripComments(source)` — TextLayer07:59 — identical to the
  parser's own mask, both offset-preserving).
- **GROUP E (lazy)**: the clause parse runs only AFTER the entry gate
  confirms the wildcard-bound shape (structural in the seam: 2b slots
  after the decline checks).
- **P4/P6/P8/P11b (GROUP E of round 4 — the extends-spelling lexical
  rung)**: for a SIMPLE extends spelling, the declaring level's
  ENCLOSING CHAIN's in-scope member types — their declared members
  and their single-level inherited members — resolve FIRST; the
  level's OWN body members are NOT in scope at its extends clause
  (P6); an in-scope hit wins outright; an UNESTABLISHABLE lexical
  scope ABSTAINS, never falling back to a package namesake or an
  import; the P4 decoy (an empty same-package top-level namesake
  beside the lexical hit) must not be consulted (GROUP E fold-2: the
  RESOLVED declaration identity flows through — the caller never
  re-resolves the raw spelling through a top-level-only fallback).
- **R10-9 (the T-4 interim form)**: the extends SIMPLE name with any
  single-static import of that name ⇒ ABSTAIN (the full kind-gate
  consult is T-5's; the decoy hazard is stated in the body).
- **R10-2 (the CLAUSE side)**: `<T extends A & B>` — the
  type-parameter clause tolerates `&` (splitTopLevel/clauseNames
  unchanged — noted to avoid double-fixing; the applied-walk side is
  T-7's).
- **R22**: the `<Path>` abstention fixtures carry a valid
  TYPE_PARAMETER-targeted `@Mark` annotation and compilable shapes
  (no `@Deprecated`, no void-returning-value bodies).
- **GROUP D (M-2 asymmetry — the round-3 corrected wording)**:
  POSITIVE rung-4 hits never degrade on an unhealthy walk ("a hit is
  a hit"), and the walk's abstentions are health-independent shape
  verdicts. The extends-spelling resolution's same-package consult
  DOES inherit rung 3's R11-2 count discipline but NOT its M-2
  health consult — a rung-4 CLEAR (and the arm's PROVEN standing
  over it) can therefore be computed on an unhealthy walk from a
  decoy unique match (a missing declared root hides the second
  same-package `Base`): the false-DEFINITE window is REGISTERED on
  parent #264 (§6) — a health consult on the clear path is the
  WRONG fix (it would newly degrade the import-based definite exits
  and flip the T-2 receipted pins); T-6's rung-8 baseline gate owns
  the closure.
- **Adapter law**: abstention is the safe direction; a false DEFINITE
  is the primary bug class.

Out of T-4's charter (never built here): the single-static kind gate
(T-5 — the interim abstention replaces it for the extends spelling
only), qualified-name head resolution and the PROVEN no-competitor
baseline (T-6 — a QUALIFIED extends spelling abstains at T-4), the
applied-position selection and container identity (T-7), the lane
arms/veto/repository migration and the k53 flip (T-8). The legacy
`InheritedSuperclassResolution`/`InheritedMemberNames` walks and the
legacy wildcard probe are UNTOUCHED (the #283 byte-identity pins; the
ISR containment rework is the registered disposition, RESOLUTION-264
fold-7 class — the new walk's zero-or-multiple ⇒ abstain is STRONGER
than ISR's prefix test, the divergence stated).

## 1. Preflight receipts (this tree at a0663e41)

- The seam: `WildcardBindingResolution.adjudicateRaw` — decline
  checks → reason collection (static/malformed) → duplicate →
  conflict (early UNPROVABLE) → `namesakeOrArmVerdict` (the in-file
  rung 2 + the single-type arm) → rung 3 → rung 5 → the abstention
  guard → the poison wrapper. T-4 slots rung 2b (the type-parameter
  tri-state) and rung 4 (the inherited-member walk) BETWEEN the
  conflict check and `namesakeOrArmVerdict`.
- **Ladder-order derivation (JLS 6.4.1, the load-bearing
  restructure)**: type parameters and inherited member types rank
  ABOVE a single-type import; same-package types rank BELOW it. The
  current seam's arm answers INSIDE the ladder, so 2b and rung 4 must
  run BEFORE the arm — otherwise the arm's PROVEN mints a false
  DEFINITE over a type-parameter namesake (the R2-2
  false-DEFINITE-window note) or an inherited member (the FLPATH-5124
  ADMIT shape — the T-1 probe: main trusts it, no marker). Rungs 3/5
  stay AFTER the arm (a same-package type never displaces a
  single-type import). The abstention composition: a 2b or rung-4
  ABSTENTION is a COLLECTED FLAG degrading ONLY the PROVEN exits (the
  arm's PROVEN at this tier; T-6's rung-8 baseline later) — every
  definite SHADOWED stands (definite beats abstention; an import
  binding a NON-canonical type is provably not canonical regardless
  of the unenumerable competitor set, and a proven member shadow is
  definite) — and the guard already abstains for every non-PROVEN
  fall-through, so the flag's only observable is the degraded PROVEN.
  The entry-gate poison wrapper is UNTOUCHED (separate channel).
- The precedent machinery, all on main and REUSED:
  `JavacTypeParameterClause.parse` (the hardened parser —
  declarator-anchored, parameter-list boundary with the method's own
  name verified, balanced `clauseEnd`/`splitTopLevel`, `prefixEnd`
  excluding generic returns and consuming balanced annotations,
  `typeClauseNames(masked, type)` for the class arm, whole-file
  comment+literal masking) — it LACKS only the no-arg anchor and the
  masked-source overloads (both added by this tier, additive);
  `WildcardBindingUniverse.walkedSources` / `isNested` /
  `samePhysicalFile`; `SourceMetadataScanner.typeDeclarations` /
  `typeContaining` / `typeHeader` / `typeNames` /
  `topLevelKeywordIndex` / `keywordIndexAfter`;
  `SourceMetadataScannerTextLayer13.isLocalType`;
  `SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(Header)`
  (rung 2's file-scoped consult — unchanged);
  `InheritedMemberNames.inheritedMemberTypeNames` (the loop-level
  drop in `ladderTrustedArguments` — kept as defense, javadoc
  amended); `SourceMetadataScannerFileExtracts.of(file)
  .literalMaskedSource()` (verified == the parser's mask).
- The ladder's production consumers: `AnnotationSurfaceWildcard
  .ladderVerdict` is the SINGLE Site construction site; its callers
  are the three Quarkus route arms — `FrameworkRouteScanning
  .routesForAnnotation` (method arm; `MethodInfo` in reach),
  `FrameworkRouteValues.classValues` (class-header arm;
  `file.typeName()` owner, no MethodInfo), `FrameworkRouteValues
  .mediaValues` (both arms; `question.method()` in reach at BOTH call
  sites). The Site record gains TWO fields: `inheritedHeaderScoped`
  (the rung-4 occurrence-site key — JDK-4901280) and `method` (the
  nullable MethodInfo for rung 2b's method arm). **The sentinel rule
  (review round 1, finding 3): a CLASS-HEADER arm passes `method =
  null` EVEN THOUGH a MethodInfo is reachable** (mediaValues' class
  arm; classValues) — a method's type parameters span the method body
  only (JLS 6.3) and are never in scope at a class header; passing
  the method there would let a 2b NAMESAKE mint a false UNPROVABLE
  over the header site. Only BODY-scope rows get the occurrence's
  MethodInfo. For these arms the occurrence site coincides with the
  row scope (`inheritedHeaderScoped = row.scope() == CLASS_HEADER`),
  so the rung-2 legacy `headerScoped` flag and the rung-4 key are
  passed independently per the GROUP A ruling (the T-8 lane arms
  will pass divergent keys).
- The seam's test harnesses construct Site directly
  (`WildcardBindingSkeletonTest.seamVerdict`,
  `WildcardBinaryUniverseTest.seam`,
  `WildcardSamePackageNamesakeTest.seam`): the Site change updates
  the HARNESS helpers only; no pinned cell's fixture or assertion
  changes (the sweep below receipts the existing-cell surface).
- **Existing-cell sweep (no sanctioned edits)**: the T-4 rungs fire
  on every wildcard-bound site that passes the conflict check. Every
  wildcard route fixture was enumerated for (a) a type-parameter
  clause on the occurrence's method or owner chain, and (b) an
  extends/implements clause on the occurrence's owner chain:
  `WildcardBindingSkeletonTest` / `WildcardBinaryUniverseTest` /
  `WildcardSamePackageNamesakeTest` fixtures declare bare
  `public class Usage { ... }` owners (no clauses — rung 4's
  no-extends/no-implements level is CLEAR by design; 2b's
  clause-less owners and methods are CLEAR); the `GeneratedRoute*`
  matrix fixtures' demo owners are clause-less; the e2e WILDCARD-ROUTE fixtures' resource sites are clause-less
  (the e2e corpus DOES contain extends-bearing classes — the
  scoping/inherited-member-type and quartz fixtures — but none of
  them is a wildcard-bound route-lane site: the scoping fixture
  carries no canonical on-demand import and the quartz lanes are
  not ladder consumers, receipted here so the sweep's scope is
  explicit — the round-3 finding 10); `JavacValuesMirrorAnswerTest`
  cells: `ladderDoesNotTrustInheritedNamesakeMediaValues` (the
  `Top301z` fixture — the site imports the CANONICAL FQN, so the arm
  answers PROVEN_CANONICAL on main; under T-4 rung 4 runs BEFORE the
  arm and answers SHADOWED itself — `Top301z` is a unique
  same-package superclass declaring an accessible `Consumes` — so the
  ladder's PROVEN never mints; the cell's asserted observable, the
  shadow value never surfacing, holds under BOTH: main via the
  #336 loop-drop, T-4 via the seam's SHADOWED; RECEIPTED UNTOUCHED)
  and the `classFirstSelection...`/`FirstPresent` cells (import-only
  shapes). CONCLUSION: no existing cell's observable flips; every
  T-1/T-2/T-3 marker sits on a clause-less fixture. The sweep is
  re-verified by the full local suite at RED (any flip is a finding,
  not an edit).
- Harness: the `WildcardBinaryUniverseTest`/`WildcardSamePackageNamesakeTest`
  builder/seam/routeDiagnostics helper patterns are reused verbatim.
- Cost: rung 4's per-occurrence walk (declarationChain over
  same-file typeDeclarations; per-level header read + full-universe
  resolution) joins the R7-2 memoization residual class on parent
  #264 (the reference shares the shape; the `typeHeader`/
  `typeDeclarations` readers ride the FileExtracts cache).

## 2. Design

### 2.1 `JavacTypeParameterClause` additions (additive; the existing
entry points' behavior untouched)

- `parse(String masked, MethodInfo declaration, String indexName)` —
  the masked-source overload (R2-7); the file-taking form keeps the
  empty-parameter early return BEFORE the mask (R7-6) and delegates.
- `parseNoArgument(String masked, MethodInfo declaration, String
  indexName)` (+ the file-taking form) — the dedicated no-arg anchor
  (R2-1): the declarator is located through the method's own name
  followed by the `"()"` token, each occurrence whole-token verified
  (a preceding identifier part ⇒ a longer name, continue), `\s*`
  tolerated between name, `(` and `)`, first-match-from-declaration-
  start semantics (the declarator always precedes the body call); a
  match covered by a leading annotation's span is skipped and the
  search resumes past it (R4-16 — `MethodInfo.start()` includes the
  annotations, so `@Query @meta.findAll()` must not win the anchor);
  then the standard header window (declarationBoundary back-scan),
  `prefixEnd`, balanced `clauseEnd`, `clauseNames`. Unestablishable ⇒
  `unparsed()`.
- `coveringAnnotationEnd(masked, from, matchAt)` — the R4-16 helper
  (an annotation span covering the match ⇒ the index past it, else
  -1).
- Dispatch (the ladder's 2b arm): `parameters() == null ||
  parameters().isBlank()` ⇒ the no-arg anchor; else `parse(masked,
  ...)` (R7-7 — whitespace-only parameter text never reaches the
  parameter-list anchor).

### 2.2 `WildcardBindingResolution` — rung 2b (the type-parameter clause tri-state)

- The Site record gains `boolean inheritedHeaderScoped` and
  `SourceMetadataScannerState.MethodInfo method` (nullable), with
  javadoc for both scope keys (rung 2's legacy `headerScoped` vs
  rung 4's occurrence-site key) and the SENTINEL RULE: `method ==
  null` at every CLASS-HEADER site (a method's type parameters span
  the method body only — JLS 6.3 — never a class header; the
  class-header arms pass null EVEN THOUGH a MethodInfo is
  reachable); a null MethodInfo is the EMPTY method arm (no clause
  consult, no abstention) — never conflated with the parse
  ABSTENTION.
- `typeParameterState(scanner, file, owner, simpleName, method)` —
  the tri-state enum {NAMESAKE, ABSTAIN, CLEAR}:
  1. method != null ⇒ the method's own clause via the 2.1 dispatch
     over the CACHED masked source; `names().contains(simpleName)` ⇒
     NAMESAKE; `abstain()` ⇒ collect;
  2. owner blank ⇒ the collected state;
  3. `ownerChainState`: the containment chain
     (`WildcardBindingUniverse.declarationChain`); null (ambiguous) ⇒
     ABSTAIN; each level: `isLocalType` ⇒ collect-and-continue;
     `classTypeParameterNames(file, masked, level)` — the level's
     `typeClauseNames`, NULL ⇒ collect; contains ⇒ NAMESAKE
     immediately; a level with no matching declaration ⇒ the
     defense-in-depth behaviorally-EMPTY return (the third adapter
     state — DISTINCT from null and from a parsed empty clause,
     unreachable for declared owners under containment; cell 9
     exercises the containment/sibling half, the branch itself
     carries no fixture by design);
  4. NAMESAKE ⇒ the ladder returns UNPROVABLE (the site is
     javac-error-typed — a type parameter is not an annotation type;
     marker, no reason — a shape abstention); ABSTAIN ⇒ the flag.
- **The co-presence boundary (review round 1, finding 12 — probe
  receipts P-co-presence / P-tparam-vs-inherited)**: javac ranks the
  scopes inner-first as METHOD type-parameter > class MEMBER types >
  class type-parameter > INHERITED members. The 2b-before-rung-2/4
  order is therefore javac-CORRECT for the method arm and against
  rung 4 (the class type parameter wins over the inherited member —
  P-tparam-vs-inherited), but OVER-MARKS the one legal co-presence
  shape where the class's own MEMBER type shadows its own type
  parameter (`class Usage<Path> { public @interface Path {...} }` —
  P-co-presence: javac binds `demo.Usage$Path`): 2b's owner-chain
  NAMESAKE returns the marker where javac's binding is the definite
  member. This is the REFERENCE's exact shape (2b wholly before
  rung 2), is the SAFE direction (both verdicts decline; no false
  DEFINITE), and is REGISTERED on parent #264 as the per-level
  interleaving residual — never re-fixed here; pinned by its own
  cell as deliberate.
- Wiring in `adjudicateRaw` (after the conflict check, before
  `namesakeOrArmVerdict`): NAMESAKE ⇒ `return UNPROVABLE`; the
  ABSTAIN flag joins the rung-4 flag in degrading ONLY the arm's
  PROVEN exit (see 2.4).
- The lazy gate is structural: 2b runs after the decline checks
  (NOT_WILDCARD_BOUND sites never parse a clause); a GREEN guard cell
  pins the ordering.

### 2.3 `WildcardBindingUniverse` — rung 4 (the inherited-member walk)

- `declarationChain(scanner, file, owner)` — the containment chain,
  innermost first: the TypeInfo whose `typeContaining` equals the
  owner (MULTIPLE ⇒ null — the callers abstain; the empty list ⇒ the
  defense-in-depth branch), then each enclosing declaration by range
  containment (deepest encloser first).
- `inheritedMemberAdjudication(scanner, file, owner, simpleName,
  occurrenceHeader)` — SHADOWED / UNPROVABLE(the flag form; the seam
  maps it) / null(continue): the unresolvable-owner guard is
  ABSENT at this tier (the guard already abstains; the T-6 baseline
  will need it — noted); per level: `isLocalType` ⇒ collect;
  `levelInScope = !(occurrenceHeader && levelIndex == 0)` (the
  JDK-4901280 rule); in-scope levels consult `levelInheritedVerdict`
  — SHADOWED ⇒ return immediately (definite beats abstention);
  UNPROVABLE ⇒ collect; all-collected ⇒ UNPROVABLE; all-clear ⇒ null.
- `levelInheritedVerdict(scanner, file, level, simpleName)` — one
  level: the MASKED type header; the depth-aware extends index
  (`topLevelKeywordIndex`); the implements flag; no extends ⇒
  implements ? UNPROVABLE : clear; `clauseEnd` (the positional
  permits family, below); the slice yields NO name ⇒ UNPROVABLE
  (R10-8 — never a fabricated "no hierarchy"); the FIRST name
  resolved through `fullUniverseTypeFile` (below); unresolvable or
  abstain ⇒ UNPROVABLE; `inheritedMemberHit` on the RESOLVED
  declaration — the accessibility consult REUSES
  `InheritedSuperclassResolution.isInheritedIntoPackage` (WIDENED
  private → package-private: a visibility-only change, behavior
  identical, the legacy lane byte-identical; the helper inherits its
  #301 lane-tested status and the interface-enclosed implicit-public
  receipt — round-2 review, finding 1) ⇒ SHADOWED; a multi-name
  extends clause or the implements flag ⇒ UNPROVABLE (the set beyond
  the first name is unenumerable); else the R7-12 hiding check (a
  DECLARED direct member of the name on the superclass ⇒ clear — the
  name is resolved, hiding is access-independent) and, failing it,
  the resolved superclass's OWN extends/implements clause ⇒
  UNPROVABLE (the deeper-hierarchy abstention); else clear.
- **clauseEnd + the positional permits family**: `positionalPermitsIndex`
  (every top-level occurrence, paren-shielded angle-depth-tracked —
  `@Mark(1 < 2)` and `@Mark(permits = 1)` never poison or end the
  slice; `permitsClauseFollows`: preceded by an identifier boundary,
  followed — after whitespace — by an identifier start, never `.` —
  `permits.Base` is a package name, `permitsBase` one identifier),
  ending the slice at the FIRST top-level `implements` or the FIRST
  positional `permits`, whichever comes first. **The empty-slice
  rule is UNIFORM across every slice reader** (the level rung AND
  the lexical consult's `enclosingInheritedScopeType`): an empty
  slice after the keyword is UNPARSEABLE ⇒ abstain — a DELIBERATE
  divergence from the reference, whose lexical consult
  returns noneOf-and-continues on the empty slice; the T-4 form is
  the fail-closed shape (round-2 review, finding 5), pinned by the\n  cell-19 family's enclosing-level arm. The EMPTY chain (no\n  declaration matches the owner string) CLEARS — the reference's\n  defense-in-depth disposition (a declared owner always matches its\n  own containment chain; the empty branch is unreachable for\n  declared owners, and the blank-owner case is the\n  `owner == null || owner.isBlank()` guard upstream) — stated so\n  the walk's null/empty/clear trichotomy is never ambiguous.
- **`fullUniverseTypeFile` (the T-4 extends-spelling resolution)**:
  the recursion-guarded SIMPLE-spelling resolution with the T-4
  subset — (i) QUALIFIED spelling (a dot) ⇒ ABSTAIN (T-6's head
  qualification is not landed; fail closed); (ii) the LEXICAL rung
  (P4/P6/P8/P11b): the declaring level's ENCLOSING chain's in-scope
  member types — declared members (unique; duplicates ABSTAIN — a
  DELIBERATE divergence from the reference, whose
  `declaredMemberType` returns empty-and-continues past duplicates;
  the T-4 form is fail-closed on the illegal-Java shape, the safe
  direction, pinned by its own cell) then each enclosing level's
  single-level inherited members (the
  `enclosingInheritedScopeType` recursion, the deeper-hierarchy
  abstention inside) — a hit wins, an unestablishable scope abstains;
  (iii) the INTERIM single-static check (R10-9): any single-static
  import in the file naming the spelling (well-formed or the
  one-segment malformed shape naming it) ⇒ ABSTAIN; (iv) the
  single-type imports (distinct collapse legal; DISTINCT types ⇒
  abstain — the R18-fold7 discipline; a unique import resolved
  against the walk by its FQN: unique dotted-form match, duplicates
  abstain, unresolvable ⇒ abstain); (v) the same-package top-level
  consult over `walkedSources(scanner)` — the DECLARED universe, NOT `scanner.files()` (a superclass in a declared-but-unselected root resolves too — the T-3 cell-8 semantic, pinned by cell 29; any position, unique, the R11-2 count discipline —
  duplicates ABSTAIN before the resolution; a DELIBERATE receipted
  mapping: the reference's `resolveSamePackageUnique` yields noneOf
  on duplicates and the caller maps BOTH noneOf and abstain to
  UNPROVABLE — observably identical at this tier; the abstain form
  is chosen so T-6's binary-head consults inherit the fail-closed
  shape, never a noneOf that falls to a package reading); (vi) none
  ⇒ noneOf (the level has no source-visible superclass — its
  members are unenumerable ⇒ the caller's UNPROVABLE). The
  in-progress guard set keyed by (file, spelling) turns a revisit
  into the abstention.
- The T-4 subset NEVER consults: the kind gate (T-5), on-demand
  heads/binary heads (T-6), the applied-position selection (T-7).

### 2.4 The ladder wiring (`adjudicateRaw`)

```java
// (after the conflict check)
// Rung 2b — the type-parameter clause tri-state (T-4, #319): a
// type-parameter NAMESAKE makes the site javac-error-typed ⇒ UNPROVABLE;
// the ABSTENTION collects into the PROVEN-degrade flag. The 2b NAMESAKE
// early-return and the arm-degrade exit are the ONLY new returns that
// bypass the wrapper (both UNPROVABLE — nothing to degrade; the same
// class as the existing conflict exit; the reasons ride the marker
// through the scanner set) — every rung-4 answer flows
// through the definite channel below so the entry-gate poison wrapper
// still sees it (cell 23's pin).
TypeParameterState typeParameter = typeParameterState(...);
if (typeParameter == TypeParameterState.NAMESAKE) {
  return Verdict.UNPROVABLE;
}
// Rung 4 — the enclosing-chain inherited-member walk (T-4, #319):
// a PROVEN member ⇒ definite SHADOWED — the DEFINITE channel: `definite`
// is set here and the arm/rung-3/rung-5 blocks are SKIPPED (the
// inherited member outranks the import; definite beats abstention, the
// 4-before-4b order), but the value flows to the END of the ladder so
// the entry-gate poison wrapper can degrade it (the wrapper is the
// existing final guard on every definite exit); a collected abstention
// joins the PROVEN-degrade flag (an unenumerable competitor set can
// never prove the wildcard).
Verdict inherited = WildcardBindingUniverse.inheritedMemberAdjudication(
    scanner, file, site.owner(), simpleName, site.inheritedHeaderScoped());
boolean clauseAbstained = typeParameter == TypeParameterState.ABSTAIN
    || inherited == Verdict.UNPROVABLE;
Verdict definite = inherited == Verdict.SHADOWED ? Verdict.SHADOWED : null;
// (namesakeOrArmVerdict restructured: the rung-2 namesake and the arm
//  run ONLY when rung 4 did not answer SHADOWED — the inherited member
//  outranks the import.)
```

The arm's PROVEN exit: `if (definite == PROVEN_CANONICAL && clauseAbstained)
return UNPROVABLE;`. Every SHADOWED exit (rung 2, rung 4, the arm,
rung 3, rung 5) stands under the flags (definite beats abstention);
the entry-gate poison wrapper and the reason snapshot are UNCHANGED
(no new reason vocabulary — the 2b/rung-4 abstentions are shape
abstentions under a healthy universe, like the reference's).

### 2.5 Prose that rides the squash

- `WildcardBindingResolution` class javadoc: rungs 2b and 4 filled
  (T-4), the stubbed-rung list updated (6–8 remain), the JLS 6.4.1
  ladder-order note (2b/4 above the arm), the flag semantics (only
  PROVEN degrades), the occurrence-site key, the sentinel mapping.
- `WildcardBindingUniverse` javadoc: the rung-4 section (the
  containment walk, the JDK-4901280 keying, the positional permits
  family, the deeper-hierarchy abstention, the interim R10-9 clause,
  the T-6 qualified-spelling abstention).
- `JavacTypeParameterClause` javadoc: the two new entry points and
  the dispatch; the existing consumers' behavior unchanged.
- `AnnotationSurfaceWildcard`: the `ladderTrustedArguments` javadoc's
  "the seam's PROVEN_CANONICAL verdict itself remains over-broad"
  NOTE becomes STALE (the seam now consults the inherited shadow) —
  rewritten to the defense-in-depth receipt; the loop-level drop
  STAYS (behavior-identical); the class javadoc's ladder-channel
  bullet gains the T-4 sentence.
- `EntrySurfaceCoverageLedger` entry 9: the T-4 sentence beside the
  T-3 one.
- `FrameworkRouteScanning`'s trust-fold comment (the "not-yet-landed
  rungs" clause): rung 4 leaves the stub list; amended.
- The TEST-tree seam comments
  (`GeneratedRouteMethodValueSurfaceMatrixTest:148`,
  `GeneratedRouteMediaSurfaceMatrixTest:200` — "whose remaining rungs
  stub ABSTAIN until T-6's PROVEN baseline"): reviewed — they remain
  LITERALLY TRUE post-T-4 (rungs 6–8 still stub; the T-6 baseline
  still the PROVEN exit) and stay UNTOUCHED per the zero-edits rule
  (the PLAN-318 precedent; the deviation from the stale-prose sweep
  receipted here).
- The three seam-harness test helpers: the Site construction update
  only (the zero-edits rule keeps every pinned cell's body).

## 3. Acceptance cells (RED first, then minimal GREEN)

New test classes `WildcardTypeParameterClauseTest` (2b) and
`WildcardInheritedMemberRungTest` (rung 4), on the
`WildcardSamePackageNamesakeTest` builder/seam/routeDiagnostics
patterns. Standard site: `package demo; import jakarta.ws.rs.*;` +
simple `@Path` occurrences; the seam helper gains the two new Site
fields. The red/green split follows the T-3 precedent (main's guard
abstains WITH the marker for the abstention shapes; the RED arms are
the TRUST flips and the control halves).

**2b cells:**
1. `methodClauseTypeParameterNamesakeAbstainsWithMarker` — RED: a
   single-type canonical import + `<Path> String h(String s)` + the
   simple `@Path("/items")` in the block ⇒ main trusts `/api/items`
   (the arm's PROVEN); T-4: UNPROVABLE, marker, `/api` only.
2. `noArgMethodClauseNamesakeAnchors` — RED: `<Path> String h () {
   return h(); }` — the no-arg anchor (R2-1's `h ()` shape; the body
   call `h()` must not win the anchor) ⇒ marker.
3. `sameNameOverloadPairAnchorsItsOwnClause` — R2-8: `<Path> String
   h(String x)` beside `String h()` — the clause binds the FIRST
   overload's site only; both routes' paths asserted.
4. `leadingAnnotationDoesNotWinTheNoArgAnchor` — R4-16: `@Path
   @meta.findAll() <Path> String findAll( )` — the anchor skips the
   annotation's `findAll()` (and the R7-7 blank-parameter dispatch).
5. `classClauseTypeParameterNamesake` — RED: `class Usage<T, Path>`
   ⇒ marker.
6. `annotatedTypeParameterParses` — R22: `<@Mark Path>` with a
   TYPE_PARAMETER-targeted `@Mark` (compilable fixture) ⇒ NAMESAKE
   (the strip); control: `<@Mark(1 < 2) Path>` ⇒ ABSTAIN (the
   argument-carrying annotation survives the strip ⇒ unparsable ⇒
   the flag ⇒ the arm's PROVEN degrades).
7. `intersectionBoundClassClauseParses` — R10-2 CLAUSE side:
   `class Usage<T extends A & B, Path>` ⇒ NAMESAKE (both names) —
   the ADAPTER-level harness, a GREEN guard (like cell 8; the
   ladder-level NAMESAKE observable rides cell 5).
8. `nestedBoundClassClauseParses` — CR-…179 regression:
   `class Usage<T extends Comparable<T>, Path>` ⇒ NAMESAKE — the
   ADAPTER-level harness (a direct `typeClauseNames`/`clauseNames`
   assertion, like cell 7): a GREEN guard pinning the balanced
   clauseEnd (already landed on main); the LADDER-level NAMESAKE
   observables for these shapes are carried by cells 5/1 — the
   harness choice stated per the round-3 finding 8.
9. `declaredDollarNameIsNotAChainLevel` — R4-12/R4-14: a top-level
   `Usage$Nested` beside a sibling `Usage` whose clause declares
   `Path`; the `Usage$Nested` site stays PROVEN (the sibling's clause
   never consulted; the containment/sibling half — the third-state
   branch is defense-in-depth with no reachable observable, per
   §0/§2.2).
10. `localClassLevelCollectsAbstention` — a method-body local class
    in a clause-bearing method ⇒ the flag ⇒ the arm's PROVEN degrades
    (marker).
11. `clauselessSiteNeverParsesAClause` — the lazy-gate GREEN guard:
    no canonical on-demand import ⇒ NOT_WILDCARD_BOUND, no marker
    (2b never ran).
11b. `classHeaderArmPassesNoMethodInfo` — the sentinel rule
    (round-1 finding 3): the cell-5 fixture's occurrence moved to a
    CLASS-HEADER site beside a clause-bearing METHOD (whose clause
    names the simple name) ⇒ the header PROVEN stands (the method's
    clause is never consulted at a header site; `method == null`);
    the BODY control ⇒ marker. GREEN guard for the wiring.
11c. `memberShadowsOwnClassTypeParameterOverMarkers` — RED (the
    round-3 relabel): the co-presence boundary (P-co-presence
    receipt): `class Usage<Path> { public @interface Path {...} ...
    }` ⇒ javac binds the member (`demo.Usage$Path`); the ladder's 2b
    owner-chain NAMESAKE fires the marker FIRST — the DELIBERATE
    reference-faithful over-marker (both verdicts decline; the
    per-level interleaving is REGISTERED on parent #264); the cell
    pins the marker so the over-marker is VISIBLE and never silently
    "fixed" by a later reorder. RED: main's rung 2 answers the
    member namesake UNMARKED (SHADOWED, declined, no marker); T-4
    marks it — the marker is the discriminating observable.

**Rung-4 cells (the SHADOWED-flip cells assert the SEAM VERDICT —
the #336 loop-drop already declines the route value on main, so the
route-level observable is identical there; the seam verdict
PROVEN_CANONICAL → SHADOWED is the discriminating red arm, through
the seam helper's `adjudicate` call):**
12. `inheritedMemberNamesakeShadowsAtTheSeam` — THE FLPATH-5124 fix:
    `demo/Base.java` declaring `public @interface Path` (or
    `other.Base` — same-package keeps the accessibility simple),
    `Usage extends Base` + canonical single-type import + wildcard +
    body `@Path("/items")` ⇒ RED at the seam: main answers
    PROVEN_CANONICAL (the verdict-level over-broadness — the #336
    loop-drop already declines the route value); T-4: SHADOWED at
    the seam, `/api` only at the route, NO marker, EMPTY diagnostics.
13. `headerOccurrenceSkipsOwnInheritedMembers` — JDK-4901280 (the
    P-4901280 javap receipt): `@Path("/api") class Usage extends
    Base` (the member on Base) + import pair ⇒ the class value
    TRUSTED, the seam PROVEN (level 0 skipped — javac binds the
    import at the header). The HEADER half is a GREEN GUARD (born
    green on main — the arm answers PROVEN there — pinning that a
    wrong T-4 without the level-0 skip abstains and fails it); the
    BODY occurrence control (13b) ⇒ the seam SHADOWED, `/api` only —
    RED at the seam.
14. `nestedOwnerSeesEnclosingLevelInheritedMembers` — CR-…108:
    `class Outer extends Base { class Inner { ... @Path ... } }` ⇒
    the enclosing level's member ⇒ seam SHADOWED. RED at the seam.
15. `unenumerableSuperclassAbstains` — THE multi-level residual cell:
    `Usage extends Base`, `Base extends Grand` (no member anywhere) ⇒
    UNPROVABLE (marker) — with the single-type import present, RED
    (main trusts). Control: `Base` with NO further clauses ⇒ clear ⇒
    trusted.
16. `implementsClauseOnTheLevelIsUnenumerable` — `Usage extends Base
    implements Flag` ⇒ marker; control without the implements ⇒
    trusted.
17. `declaredDirectMemberResolvesTheNamePastTheDeeperHierarchy` —
    R7-12/P12 (the javap receipt): `Base` declaring a PRIVATE member
    `@interface Path` AND extending `Grand` ⇒ the name is resolved
    (JLS 8.5 hiding cuts the inheritance chain): NO hit, NO
    abstention — the arm's PROVEN STANDS (javac binds the canonical
    through the import). The DIFFERENTIAL against cell 15 (the same
    fixture without the declared member ⇒ the deeper-hierarchy
    abstention ⇒ marker) is the pin — the cell guards BOTH a
    missing-hiding implementation (which would abstain) and a
    wrong-SHADOWED implementation (which would decline).
18. `simpleUnresolvableSuperclassAbstains` — the SIMPLE-spelling
    noneOf arm (§2.3(vi), the round-4 fixture fix): `Usage extends
    RuntimeException` (a BINARY-only superclass — no source
    declaration, no import, no same-package type; the tier's most
    common real shape) ⇒ noneOf ⇒ UNPROVABLE, marker — RED (main
    trusts; a wrong noneOf⇒CLEAR implementation PROVENs and mints
    the false DEFINITE javac would deny: the binary superclass's
    members are unenumerable). SECOND half, labeled: the QUALIFIED
    shape (`extends some.binary.Only`) abstains at arm (i) — the
    T-6 interim boundary, independently pinned by cell 19's
    `extends permits.Base` arm.
19. `permitsAndKeywordBoundaryFamily` — P17/R10-8/R11-5/R13, one
    shape per cell, each asserted by run: `extends permits.Base`
    (the package form — the slice yields the QUALIFIED spelling ⇒
    abstain ⇒ marker, never a fabricated clear on the empty slice);
    `extends permitsBase` (one identifier ⇒ resolved normally);
    `@Mark(permits = 1)` in the header (the annotation argument never
    ends the slice); `@Mark(1 < 2)` never poisons the angle depth;
    `extends permits.Base permits Usage.Child` (the second occurrence
    is the real clause); the EMPTY-SLICE shape (`class Usage extends
    implements Flag` — the slice between the keywords yields no name
    ⇒ UNPARSEABLE ⇒ marker, never a fabricated clear — R10-8's exact
    boundary); the same empty-slice shape at an ENCLOSING level's header consulted through the lexical rung ⇒ abstain (the UNIFORM empty-slice rule — the deliberate divergence from the reference's noneOf-continue, round-2 review, finding 5); `permits` at the header START and at the END of the
    header (the exact-boundary positions); and a
    `sealed`/`non-sealed` header through the extends reader (the
    modifier never derails the keyword index — `extends
    permitsBase`-adjacent boundary discipline).
20. `lexicalEnclosingMemberResolvesTheSuperclassOverTheDecoy` —
    P4/P11b (the javap receipts): `Outer` with a member `Base`
    (declaring the member `@interface Path`), `Usage extends Base`
    nested in Outer, beside an empty same-package top-level
    `demo.Base` decoy ⇒ the lexical hit wins ⇒ seam SHADOWED (a
    decoy-binding implementation walks the decoy and clears ⇒ the
    RED arm). The P6 control: the level's own body members never
    resolve its own extends (cyclic shape ⇒ abstain). The
    duplicate-member arm: `Outer` declaring TWO member types named
    `Base` (illegal Java — the harness scans textually past it, the
    T-1 precedent) ⇒ the lexical rung ABSTAINS (the deliberate
    fail-closed divergence from the reference — pinned).
21. `enclosingInheritedMemberResolvesAtNestedExtends` — P8 (the
    javap receipt): `Outer extends Parent` (`Parent` declaring the
    member `Base` which declares `@interface Path`), `Usage extends
    Base` nested in Outer ⇒ seam SHADOWED over the same-package
    decoy control.
22. `singleStaticImportOfTheExtendsNameAbstainsInterim` — R10-9:
    `Usage extends Base` (Base MEMBER-FREE — otherwise the #336
    loop-drop erases the red arm) + `import static
    other.Holder.Base;` in the site file ⇒ the walk abstains ⇒
    marker; the control without the static import ⇒ the normal
    resolution. RED (main trusts — the loop-drop sees no shadow).
23. `poisonWrapperFlipsARungFourShadowed` — GUARD (the round-1
    relabel): the cell-12 fixture + a malformed static import
    (`import static Path;`) ⇒ UNPROVABLE with the malformed reason
    riding (the wrapper degrades the rung-4 definite SHADOWED — main
    already degrades the arm's PROVEN on the same fixture, so the
    cell pins that the rung-4 definite flows through the wrapper).
24. `duplicateSamePackageNamesakesAbstainBeforeTheWalk` — R11-2
    interplay: the cell-15 shape with DUPLICATE same-package
    namesake declarations for the SUPERCLASS spelling ⇒ the
    resolution abstains (count-first), never a first-match walk.
    RED (born red: main has no extends-resolution — the arm answers
    PROVEN and the route trusts; the abstain+marker assertion fails
    on main).
25. `protectedCrossPackageMemberHitsThroughTheWalk` — the
    accessibility branch coverage (round-2 review, finding 1): the
    cell-12 fixture with the member declared `protected` and the
    superclass in package `other` (cross-package) ⇒ SHADOWED at the
    seam — a wrong same-package-only accessibility consult misses
    the hit and PROVENs (the false-DEFINITE direction); and the
    interface-enclosed implicit-public arm: a member type with NO
    modifier immediately enclosed by an `interface` superclass
    (cross-package) ⇒ SHADOWED (the JLS 9.5 receipt).
26. `enumAndRecordOwnersAreClear` — the implicit-superclass clear
    (round-2 review, finding 6): `public enum Usage { ... }` and
    `public record Usage(...)` owners + import pair + the body
    occurrence ⇒ PROVEN stands (implicit Enum/Record declare no
    nested types; a wrong unresolvable-superclass reading abstains
    and fails it); an INTERFACE owner with a single superinterface
    extends (member-free, cross-package) ⇒ clear likewise. GREEN
    guards.
27. `rungFourAbstentionDoesNotBlockLaterDefinites` — the composed
    divergence pin (round-2 review, finding 4; the round-3 fixture
    fix): the unenumerable-superclass shape WITHOUT any single-type
    import (the wildcard only — WITH the import the arm answers
    PROVEN before rung 5 ever runs and the composition the cell
    exists to pin is unreachable, the round-3 finding-1 trace) PLUS
    a same-package BINARY shadow (a compiled `demo/Path.class` on
    the applicationClasses classpath) ⇒ unmarked SHADOWED on BOTH
    main (rung 5, T-2) and T-4 (the definite rung-5 hit stands over
    the collected rung-4 flag) — a GREEN-GUARD divergence pin: it
    discriminates the REFERENCE's early-return form, which would
    flip it to UNPROVABLE+marker. Reason-snapshot consequence
    receipted in §6: the arm-degrade exit returns BEFORE rung 5, so
    a rung-5 `unreadable_binary_lookup:` reason the reference's flow
    would collect is never probed on the imported shape.
28. `localClassLevelInheritedHitAndLocalOnlyShapes` — the rung-4
    isLocalType branch coverage (round-3 review, finding 3; the
    reference's own "round-4 chain-flip cell"): (a) the occurrence
    inside a method-body LOCAL class whose OUTER level's superclass
    declares the member ⇒ unmarked SHADOWED (the outer definite
    wins over the collected local-level abstention) — RED at the
    seam; (b) the LOCAL-ONLY shape (a clause-bearing local class, no
    outer hit) ⇒ the collected flag degrades the arm's PROVEN ⇒
    marker — RED (main trusts).
29. `superclassInDeclaredButUnselectedRootShadows` — the T-3
    cell-8 analog for the extends resolution (round-3 review,
    finding 4): the superclass lives in a DECLARED TEST-scope root
    (selected profile production ⇒ NOT in `scanner.files()`) ⇒ the
    `walkedSources`-based resolution finds it ⇒ SHADOWED at the
    seam — a `files()`-based implementation abstains and fails the
    cell. RED at the seam.
30. `ownerChainClauseIsInScopeAtTheClassHeader` — 2b's scope-blind
    owner-chain arm at CLASS-HEADER sites (round-3 review, finding
    5; the P-2b-scope receipt): `@Path("/api") class Usage<Path>`
    ⇒ the header occurrence answers the 2b owner-chain NAMESAKE ⇒
    marker (a wrong implementation that applies rung 4's
    JDK-4901280 level-0 skip to 2b's owner chain PROVENs and fails
    the cell); the BODY control ⇒ marker likewise. RED.

Sanctioned edits to EXISTING cells: NONE (the §1 sweep; re-verified
by the full local suite at RED — a flip is a finding, escalated, not
an edit).

**§3 errata (the GREEN re-derivation, receipted in §6)**: the
mirror-lane dominance converted the cells named in §6's registration
from route-level to SEAM-level assertions; cell 19's `@Mark(permits
= 1 < 2)` arm re-sited into the CLASS HEADER (the method annotation
never reached the header readers — the fresh-eyes round's
pins-nothing catch), and the family gained the bound-annotation
(19f), malformed-order (19g), non-sealed (19h), and trailing-permits
(19i) arms — the exact-boundary "permits at the header START" arm is
structurally unreachable (the header starts at the kind keyword) and
is dropped with this receipt. The GREEN receipt's "five wildcard
suites 86/86" is corrected by this errata: the five wildcard suites
carry 107 test methods, all green; the FULL local suite at the fold
head is 2385 default-lane + 1 large-archive + 335 lane tests, zero
failures (the pre-fold run's 2387 included the four scratch-debug
methods; the helios08 gate run is the receipt of record).

## 4. Probes (empirical, never by inspection) — RUN, receipts below

Scratch javac probes (pinned Temurin 17.0.21.1+2,
`$HOME/.cache/project-lightpath/jdk/jdk-17.0.21.1+2`, scratch dir
deleted after), re-running the reference receipts:

- **P-4901280 — DONE**: `Usage extends other.Base` (public member
  `@interface Path`) + `import canon.Path;` + wildcard, ONE classfile
  carrying both occurrences: the CLASS-HEADER `@Path("/api")` binds
  `Lcanon/Path` (the import — the own inherited members are NOT in
  scope at the class's own header); the BODY `@Path("/items")` binds
  `Lother/Base$Path` (the member — inherited members outrank the
  single-type import in the body). javap receipts on the single
  compiled class. BOTH T-4 load-bearing directions proven: the ADMIT
  fix (body ⇒ SHADOWED) and the header-scope skip (header ⇒ the arm's
  PROVEN stands).
- **P-tp — DONE**: `<@Mark Path>`, `<@Mark(1 < 2) Path>` (with
  `@Target(ElementType.TYPE_PARAMETER) @interface Mark { boolean
  value() default true; }`), and `<T extends Comparable<T>, Path>` all
  COMPILE CLEAN (the R22 compilable-fixture discipline); a `@Path`
  occurrence at a `<Path>`-declaring method errors
  `incompatible types: Path cannot be converted to Annotation — where
  Path is a type-variable declared in method <Path>h()` — the site is
  error-typed, the NAMESAKE ⇒ UNPROVABLE direction receipt.
- **P-lex (P4) — DONE**: `Outer` with member `Base` (declaring
  `@interface Scheduled`), `Usage extends Base` nested in Outer, the
  same-package TOP-LEVEL decoy `demo3.Base` present, single-type
  import + wildcard: javac binds `Ldemo3/Outer$Base$Scheduled` — the
  lexical member wins over the decoy (GROUP E fold-2's never-re-resolve
  rule is javac ground truth).
- **P8/P11b — DONE**: `Outer extends Parent` (member `Base` declaring
  `@interface Scheduled`), `Usage extends Base` nested in Outer, the
  same-package top-level decoy `demo4.Base` present: the nested
  extends binds `Parent.Base` and `Ldemo4/Parent$Base$Scheduled`
  shadows — the enclosing level's INHERITED member resolves the
  nested extends clause over the decoy.
- **P12 — DONE**: `Base` declaring a PRIVATE member `@interface Path`
  and extending `Grand`, `Usage extends Base` + import pair: javac
  binds `Lcanon/Path` — the declared direct member resolves the name
  (JLS 8.5 hiding cuts the inheritance chain), so the walk's
  skip-the-deeper-abstention rule (R7-12) is javac-correct: no hit, no
  abstention, the arm's PROVEN stands.
- **P17 — DONE**: `package permits;` compiles and
  `extends permits.Base` resolves under the pinned 17.0.21.1 — the
  positional keyword boundary is mandatory (a lexical `permits` scan
  would false-end the slice on the package form).
- **P-co-presence — DONE (round-1 review, finding 12)**:
  `class Usage<Path> { public @interface Path {...} ... }` is LEGAL
  Java; javac binds the MEMBER at the body occurrence
  (`Ldemo7/Usage$Path`), NOT the type parameter and NOT the import —
  the class's body-declared member shadows its own type parameter.
  The 2b-before-rung-2 order therefore over-marks this one legal
  shape (the reference's shape, matched deliberately; the cell 11c
  pin + the parent-#264 residual).
- **P-tparam-vs-inherited — DONE (round-1 review, finding 12)**:
  `class Usage<Path> extends other.Base` (Base declaring the public
  member `Path`) ⇒ javac errors at the body occurrence
  (`Path is a type-variable declared in class Usage`) — the class's
  own type parameter WINS over the inherited member. The
  2b-owner-chain-before-rung-4 order is javac-correct.
- **P-2b-scope — DONE (round-2 review, Engram-receipted)**:
  `@Mark <Mark> void h()` errors under the pinned 17.0.21.1 (the
  method's type parameters ARE in scope at its own annotation block
  — the production method arm's rawBlock is
  `method.annotationBlock()`, so the 2b method NAMESAKE is
  javac-correct there); `@Mark class Usage<Mark>` errors too (the
  owner-chain type clause IS in scope at the class header — 2b's
  owner-chain arm is scope-blind at headers, deliberately unlike
  rung 4's JDK-4901280 skip, and javac-correct).
- The clause-slice boundary classes (permits family, cell 19) are
  probed by RUN in the cells themselves (each shape asserted
  end-to-end through the ladder), never by inspection.
- All cells are deterministic (no chmod shapes) — they fire on
  helios08 AND locally, carrying their own branch coverage to the 85%
  floor.

## 5. Gates (helios08, ~/p264t4, sequential; marker-file watchers)

`mvn clean test`
(JAVA_HOME=/root/.cache/project-lightpath/jdk-17.0.21.1+2,
/root/.cache/project-lightpath/apache-maven-3.9.11/bin/mvn,
ADAPTER_TEST_PARALLELISM=8, zero failures) → `make java-lint`
(JDK_BOOTSTRAP the same JDK; refresh ONLY the entries this change
shifts, with rationale — WBR grows the 2b machinery, WBU the rung-4
machinery; PMD may force a split, behavior identical, placement
documented in the commit message) → `make adapter-coverage`
(JDK25_BOOTSTRAP=/root/.cache/project-lightpath/jdk-25.0.5.1+2; 85%
floor; the T-4 surface is covered by the §3 cells — all 30
deterministic, including the isLocalType branch (cell 28), the
walkedSources extends-resolution (cell 29), the owner-chain
header arm (cell 30), the accessibility branches (cells 12/17/25),
and the owner-kind guards (cell 26)).

TDD: RED_319 (the §3 cells, the red/green split as labeled; the
Site-record two-field gain and the three seam-harness updates ride
the RED commit as documented behavior-neutral compile stubs per
AGENTS — the RED cells construct the new Site shape) → GREEN_319
(minimal: the JTPC entry points, the 2b machinery + wiring, the
rung-4 machinery + wiring, the prose) → REFACTOR under green (the
PMD-forced placement folds). ONE squashed commit off main; PR title
references #319 and #264; the PR links to issue #319.

## 6. Residuals REGISTERED on parent #264 (never re-fixed here)

- The multi-level inheritance residual (AGENTS): the walk is
  SINGLE-LEVEL per owner level; a superclass with its own
  extends/implements clause keeps level-two-plus UNENUMERABLE ⇒ the
  abstention (cell 15) — the AGENTS-documented residual class, now
  with its own pin.
- The implements-clause/superinterface residual (AGENTS): implements
  clauses after the first extends name are never followed (cell 16).
- **The 2b co-presence over-marker (round-1 review, finding 12 —
  probe-receipted)**: the class's own body-declared member type
  shadows its own type parameter (P-co-presence: javac binds the
  member), but the 2b-before-rung-2 order answers the type parameter
  first ⇒ a spurious marker on that one legal shape (the reference's
  shape; both verdicts decline; the per-level interleaving that
  javac demands is the registered follow-up).
- **The unhealthy-walk clear window (round-3 review, finding 2)**:
  the extends-spelling same-package consult inherits rung 3's R11-2
  count discipline but not its M-2 health consult, so a rung-4 CLEAR
  (and the arm's PROVEN over it) can be computed on an unhealthy
  walk from a decoy unique match (a missing declared root hides the
  second same-package `Base`) — the false-DEFINITE exposure
  REGISTERED here; a clear-path health consult is the wrong fix (it
  flips the T-2 receipted import-based-definite pins); T-6's rung-8
  baseline gate owns the closure.
- **The rung-4 reorder divergence (round-3 review, finding 6)**: a
  rung-4 SHADOWED bypasses rung 3's duplicate-namesake early return
  (the reference, running rung 3 first, always degrades the
  error-typed duplicate site; the T-4 order answers the definite
  member over it) — same class as the arm's pre-existing bypass
  (T-3's cell 6); both decline, the observable is marker-only;
  reachable through cells 12+24's composition.
- **The anonymous-owner rung-4 window (round-4 review, finding 3)**:
  an occurrence inside an ANONYMOUS class body renders the
  undeclared `ANONYMOUS_OWNER` owner string — `declarationChain`
  returns the empty chain ⇒ CLEAR ⇒ the arm's PROVEN can stand over
  the anonymous class's binary superclass members, which javac
  binds. The rung-2 owner-keyed gap is the SAME pre-existing class
  (the T-1 shape) and the reference shares the exact behavior;
  registered here per the weakness-disposition law, never re-fixed
  in-tier.
- **The mirror-lane route-observable dominance (the GREEN re-derivation
  — the post-implementation rounds' registration, the reference's own
  P10 residual class)**: the javac MIRROR lane supplies the route
  value for compilable fixtures (javac itself enumerates the
  hierarchy and binds the import — the mirror's answer is javac
  ground truth) and for error-recovered fixtures (javac's recovery
  binds the single-type import on non-compilable sites — the
  reference's registered "error-recovery binding is unverifiable"
  residual). The T-4 abstention cells therefore assert the SEAM
  verdict — the text lane's answer for mirror-absent sites — and
  the route-level observable on those shapes is registered as
  non-discriminating (identical on main and T-4). The converted
  cells: 1, 2, 4, 5, 6, 10, 11b (the 2b family) and 15, 16, 18,
  22, 29 (the rung-4 abstention family) — §3's cell text predates
  this re-derivation; the implementations' seam assertions are the
  §3 errata of record. The local-class owner strings render the $1
  ordinal (TextLayer16's local-class binary naming).
- **The enclosing level's own simple name never resolves at a nested
  extends clause** (`class Outer { class Usage extends Outer {} }` —
  javac binds the enclosing type per JLS 6.4.1; the lexical rung
  consults member types and inherited members only): safe-direction
  over-marker; registered on parent #264.
- **A same-CU top-level superclass never resolves** (the extends
  resolution's same-package consult excludes the occurrence's own
  file): safe-direction; registered on parent #264.
- **Rung 4's uniqueness-dependent SHADOWED does not consult the M-2
  health gate** (rung 3 applies it to the same uniqueness class —
  the observable difference is marker-only on unhealthy walks;
  a health consult would newly degrade positive-hit-adjacent
  shapes): registered on parent #264.
- The R7-2 memoization follow-up, now covering the rung-4
  per-occurrence walk and the extends-spelling resolution.
- The javac-delegation follow-up (#297) and the standing T-1/T-2/T-3
  registrations (MR-jar/leading-slash zip blindness,
  wildcard-expanded dependency entries, the legacy
  dependencyContains divergence, the TextLayer00 one-sided
  `$`-to-dot conflation (#342), the implicit-class/bodyless namesake
  edges — the implicit-class member rendering interacts with
  declarationChain's empty-branch and is covered by the defense-
  in-depth cell 9's family).
- The 2b parser's over-decline on argument-carrying type-parameter
  annotations (`<@Mark(1 < 2) Path>` abstains though javac accepts
  it) — the safe direction, the R22 family's documented boundary.
- The QUALIFIED extends spelling abstains until T-6 (the interim
  cost, receipted in the WBU javadoc).
- The legacy ISR walk's divergence (fail-open prefix test) — the
  disposition stands; the loop-level drop in ladderTrustedArguments
  stays as defense-in-depth.
- **The deliberate fail-closed divergences from the reference,
  receipted (round-1 review, findings 5/6; round-2 review, findings
  4/5)**: the lexical rung abstains on duplicate member declarations
  (the reference continues past them); the same-package
  extends-resolution abstains on duplicates (the reference's noneOf
  maps to the same UNPROVABLE at this tier — the abstain form is
  chosen for T-6's fail-closed inheritance); the rung-4 collected
  abstention does NOT block the later definite rungs (the reference
  early-returns the rung-4 UNPROVABLE before rung 5; the T-4 flag
  form lets a definite rung-3/5 SHADOWED stand over the collected
  abstention — both decline, the T-4 form is unmarked; pinned by
  cell 27); the empty-slice rule is UNIFORM (the reference's lexical
  consult continues past an empty slice, the T-4 form abstains;
  pinned by the cell-19 family's enclosing-level arm).

## 7. Risks / confidence

- The arm-position restructure (2b/4 before the arm) is the
  load-bearing ladder change; its observable surface is exactly the
  FLPATH-5124 verdict-level fix and the type-parameter false-PROVEN
  window — both probed (P-4901280, P-tp, P-co-presence,
  P-tparam-vs-inherited).
- The existing-cell sweep is re-verified by the full local suite at
  RED; a flip is escalated, never edited.
- PMD may force helper placement (WBU/WBR splits); behavior
  identical, documented in the commit message.
- **PR-granularity (round-1 review, finding 9 — the honest
  estimate)**: the realistic diff is **~2.0–2.3k lines** (the rung-4
  machinery ≈700–800 production lines, the JTPC additions ≈180, the
  WBR 2b machinery ≈200, prose ≈150, and the ~32 test methods across
  30 numbered cells — several carrying multiple arms/shapes
  (cell 13, cell 19's boundary family) — ≈1150–1350 test lines) — AT/just-past the #280
  spiral threshold, not comfortably under it. The pre-agreed contingency: if the diff crosses ~2k at GREEN
  or the review loop shows the spiral shape (rounds that never
  reach zero findings, threads re-raising receipted residuals),
  STOP and propose the owner the split along the clean seam —
  2b+JTPC tier (the type-parameter machinery: needs only the flag)
  vs rung-4 tier (the walk: needs only the Site key) — per the
  #280 lesson; never split mid-review-loop.
- **Confidence: 93%** after the round-4/round-5 folds (round 5:
  READY-FOR-IMPLEMENTATION 0.93 — all round-4 folds verified
  landed, the §2.4 wiring traced symbol-by-symbol against the real
  adjudicateRaw, the cell list verified internally consistent; the
  round-4 additions: the cell-18 SIMPLE binary-only superclass
  re-shape, the §7 estimate update, the anonymous-owner
  registration, the cell-9/7 prose alignments). Prior rounds (round-3 NEEDS-WORK
  0.87 → folded: the cell-27 fixture/label fix (the wildcard-only
  shape — the imported shape never reaches rung 5 under the plan's
  own wiring), the GROUP D corrected wording + the unhealthy-walk
  clear window registered on the parent, the cell-28 local-class
  family, the cell-29 walkedSources pin, the cell-30 owner-chain
  header cell, the rung-4 reorder divergence receipted, the
  third-state prose aligned across §0/§2.2/cell-9, the cell-7/8
  harness labels, the cell-11c RED label, the e2e sweep scoped,
  the empty-chain disposition stated, the typo). The load-bearing
  design survived three full adversarial re-derivations
  (ladder order, sentinel rule, flag semantics, permits grammar,
  divergences — all probe-backed). Prior round-2 fold basis (NEEDS-WORK 0.86 →
  folded: the accessibility REUSE via the ISR helper's
  private→package-private widening plus the cell-25
  protected/interface-enclosed branch coverage; the cell-13
  header-half GUARD relabel and the cell-24 RED relabel; the
  cell-27 composed-divergence pin and the cell-26
  implicit-superclass guards; the uniform empty-slice rule; the
  dangling-reference fix; the test-comment disposition). Remaining
  deductions: the diff sits at the spiral threshold (the contingency
  above); the rung-4 walk's T-4 interim boundaries will draw
  CodeRabbit probes that must be answered with the tier charter; the
  permits grammar remains the classic empirical-failure surface
  (mitigated: every boundary shape is a run-asserted cell).
## 9b. The CodeRabbit ROUND 2 on PR #343 — the resolution rows

**R2-1 (JTPC:88, Minor — comment-only parameter lists skip the
no-argument anchor). VALID, fixed.** `h(/* no parameters */)` keeps
the raw comment as `parameters()` — nonblank, so the dispatch sends
it to the ordinary parser, and the anchor semantics differ from the
dedicated no-arg shape. Fix: the dispatch tests blankness AFTER
comment-stripping — `stripComments(parameters()).isBlank()` ⇒ the
no-arg anchor (the R7-7 discipline completed: whitespace-only AND
comment-only fragments are the no-argument shape). Classification
(the plan-review fold): the round-1 fragment-masking fix already
anchors the common comment-only shape through the ordinary parser —
the defect is confined to the misanchor-then-fail-closed window (an
earlier same-name whitespace run) and the dispatch-correctness
itself; the reply states the fail-closed classification. Cell (the
review's pins-nothing fold): the ADAPTER level — raw `parameters()`
NONBLANK (the comment survives extraction), the clause PARSES,
`names()` contains `Path`, `abstain()` false; the round-1
`h(/* q */ String x)` arm is the dispatch-split control
(comment-plus-parameter stays nonblank ⇒ the ordinary parser).
Javadoc folds: parseNoArgument's "blank parameter text" sentence
and the R7-7 inline comment gain the comment-stripped blankness.

**R2-2 (JTPC:171, Minor — coveringAnnotationEnd stops at method
modifiers). VALID, fixed.** In `@Path("/items") public @meta.h()
<T> String h()`, the first `h()` belongs to the annotation, but the
covering scan hit `public` (not whitespace, not `@`) and returned
not-covered — the annotation's match was accepted as the declarator
and the truncated prefix abstained. Fix: the covering scan consumes
the modifier vocabulary (the shared MODIFIERS list) between
annotations; the balanced annotation-argument scan and the
annotation-then-annotation skip are unchanged; an unparseable
prefix still abstains. Cells (the review's probe fold): the
interleaved annotation/modifier shape anchors the DECLARATOR's
clause; the boundary probes — a modifier at the scan window's
START (`public @meta.h() <T> h()`) are asserted by run. The
FAIL-CLOSED boundary arms are structurally unreachable through the
method extraction and are receipted here as defense-in-depth: a
non-modifier, non-annotation token in the covering window
(`publicX`, or a type-parameter clause like `public <Q> @meta.h()
...`) produces NO MethodInfo at all (the extraction regex accepts
only annotations and modifiers in the prefix), so the covering
scan's fail-closed return, the whole-token modifierEnd rejection,
and a modifier inside a nested annotation argument (wholesale
balanced consumption) have no reachable observable — the same
disposition as the header-START permits boundary. Javadoc fold: coveringAnnotationEnd's "a non-annotation
character before the match" sentence gains the modifier exception.

**R2-3 (WIMR:439, Minor — cell 19(b)'s permits fixture is invalid
Java). VALID, fixed (the review's placement fold).** `permits`
requires a sealed declarator and a permitted subtype, and `sealed`
must PRECEDE `class` — the helper emits `public class ` + header,
so the sealed shape is inlined as full source (the 19f-19i pattern)
rather than routed through it. Fix: `public sealed class Usage
extends Base permits Usage.Child` + `static final class Child
extends Usage`; the member-free `Base` keeps the cell's requirement
that the reader resolve `Base` after cutting the clause. Sibling
dispositions (the review's finding 4): cells 19(c)/(c2) carry the
same permits-without-sealed shape but stay DELIBERATELY malformed —
the `permits.Base` package form is unresolvable by construction
(the fixture declares no `permits` package; P17's premise), so no
sealed spelling can make them compilable; receipted here. Cell
19(b)'s stale inline comment (it says `extends permitsBase` while
the fixture is `extends Base permits Usage.Child`) is corrected in
the same change (the review's NIT).

**R2-4 (WIMR:884, Minor — cell 23 never reaches the rung-4 SHADOWED
path). VALID, fixed.** `import static Path;` is NAME-INDEPENDENT in
the malformed scan (the R18-5 discipline: the grammar error types
the whole CU) — the reason fired for the `Base` query too, the
extends resolution abstained at the R10-9 interim check, and the
cell passed on the abstention, never testing the poison wrapper
over a rung-4 definite. Fix: a WELL-FORMED
`import static other.Holder.Path;` poisons only the `Path` query
(the kind-unresolved entry-gate UNKNOWN — T-5's consult), leaving
the `Base` lookup open: rung 4 reaches the member hit ⇒ the wrapper
degrades the definite SHADOWED ⇒ UNPROVABLE with the kind reason
riding. The fixture DECLARES `other.Holder` with a
`public static class Path` member (the review's finding 7: the
compilable shape is still kind-unresolved to the T-4 scanner — the
strongest interim-gate pin). SANCTIONED EDIT (the review's finding
3, per AGENTS): the cell's reason assertion is rewritten from
`malformed_static_import:` to `static_import_kind_unresolved:
other.Holder`, and the cell's name/javadoc/assertion-message prose
folds with it. A companion control without the import asserts
SHADOWED.

**R2-5 (WTPC:124, Minor — cell 2 asserts only the ladder verdict).
VALID, fixed.** The no-arg-anchor cell gains the adapter-level pins
(`names()` contains `Path`, `abstain()` false) — an anchor-missing
parser returns `unparsed()` and the ladder abstains identically.

**R2-6 (WIMR:46 + :58, Minor — both fixture helpers append a second
class body). VALID, fixed (the review's inventory folds).**
`STANDARD_USAGE_BODY` already closes the class, so `usage(header)`
emitted a SECOND `{ ... }` block after it — invalid Java that only
the text lane scanned. Fix: `STANDARD_USAGE_BODY` becomes the
declaration HEADER only (`Usage extends Base`) and both helpers
append the single class body; the COMPLETE caller inventory (the
review's finding 1 — seven inline full-body callers, not two):
cells 16 (`implements Flag`), 18 both arms (`RuntimeException`,
the qualified shape), 19a/19b/19c/19c2 (the permits family — 19b
inlines full source for the sealed placement, the others pass
headers) — every caller now passes a header or an inline full
source; the `STANDARD_USAGE_BODY` callers are unchanged
references. Route-level flip dispositions (the review's finding
2): cell 12's route asserts HOLD (javac binds the inherited member
— the mirror is unattributable-to-canonical; receipted by the run);
cell 17's HOLD (javac binds the canonical through the import);
**cell 27 FLIPS** — its fixture becomes compilable with no
single-type import, so the mirror binds the jakarta canonical and
supplies `/api/items`, defeating the text-lane pin — the cell is
CONVERTED TO SEAM-ONLY assertions (the rung-5 definite standing
over the collected rung-4 flag), receipted under the §6
mirror-dominance registration.

**R2-7 (the gate-flake receipt, not a CodeRabbit finding).** The
T-2 cell `canonicalBinaryIdentityIsNotAShadow`'s CONDITIONAL route
arm failed the full parallel `mvn clean test` lane on helios08 3/3
while passing in isolation on the same host, on main's full run, in
the coverage lane, locally, and in CI: the mirror lane's javac stub
synthesis races under the added concurrent compile load (the T-4
cells), and the mirror-unattributed abstention code wins
firstPresent over the ladder's wildcard_ambiguous. Both codes are
abstention markers — the cell's intent ("the canonical never
shadows — the marker stays") holds for either; the seam pin is
load-bearing (the cell's own javadoc). SANCTIONED EDIT: the
conditional arm accepts either abstention code, receipted here. The
shared javac stub-synthesis race itself is a harness defect class
registered on parent #264 (the mirror lane is T-7's surface).

**Sibling sweeps.** The dispatch blankness (R2-1) affects both
`parseNoArgument` overloads; the covering-scan modifier skip
(R2-2) shares the `MODIFIERS` list with `prefixEnd` (one
vocabulary); the helper rework (R2-6) touches every
`usage(...)`/`usageWithImport(...)` caller — the fixtures become
compilable, so the mirror lane now SUPPLIES values for them: every
affected cell asserts at the seam (the §6 mirror-dominance
registration) or expects the mirror-supplied route value, verified
by the local run.

## 9. The CodeRabbit round on PR #343 — the resolution rows (the
## coderabbit-review-loop discipline; every finding triaged against
## the tree, the plan, and the parent-#264 residual register)

**Finding 1 (JTPC:50, Minor — the parameter text cannot match the
masked source when it has string literals). VALID, fixed.** The
`declarationHeader` anchor searched the MASKED source for the RAW
`MethodInfo.parameters()` text — a literal-bearing parameter list
(`h(@QueryParam("q") String q)`) never matches, the header is null,
the clause unparsed, and a clause-LESS method collects a spurious
2b abstention (an unnecessary marker over a canonical-bound site).
Fix (the plan-review fold): the anchor searches for the
COMMENT-STRIPPED, LITERAL-MASKED form of the parameter fragment —
`maskStringLiterals(stripComments(parameters))`, the exact pipeline
every sibling fragment site already uses (InheritedObserverScanning,
FrameworkEntrypointScanning, FrameworkMainMethodScanning) — because a
comment inside the parameter list (`h(/* q */ String x)`) breaks the
anchor as badly as a literal and the literal masker alone does not
remove it; the method-name check is preserved; literal-free,
comment-free lists anchor exactly as before; the declarationHeader
javadoc's raw-parameters sentence is updated in the same change (the
plan-review's stale-prose fold). Cells: a literal-bearing parameter
list + no clause ⇒ the arm's PROVEN stands at the seam (the literal
at the fragment START edge — the bot's own `@QueryParam("q")`
shape); the comment-in-fragment arm (`h(/* q */ String x)`) ⇒
PROVEN stands likewise; the literal-at-END edge
(`h(String q, @DefaultValue("x") String y)`) rides the same cell.

**Finding 2 (WBU:1044, Minor — same-file top-level superclasses are
missed by the rung-4 walk). REGISTERED RESIDUAL, cited — never
re-fixed in-PR.** This is PLAN-319 §6's "A same-CU top-level
superclass never resolves" entry (the post-implementation review's
MINOR-6 registration on parent #264): the extends resolution's
same-package consult excludes the occurrence's own file, so
`Usage extends Base` with `Base` top-level in the same file abstains
where javac binds the same-CU type above any import. The bot's own
trace confirms the direction: "It does not produce a false PROVEN"
— the safe direction per AGENTS; the fix belongs to its own change
with its own matrix (the register's discipline). The PR reply cites
the parent-#264 register.

**Finding 3 (WBU:1080, Minor — resolveDotted counts method-local
classes). VALID, fixed.** `dottedFormOf` renders a method-local
class `Base` inside `other.Outer` as `other.Outer.Base` — the same
dotted form as the real member — so a legal
`import other.Outer.Base;` found two matches and the lookup
abstained without checking the real Base. Fix: `resolveDotted`
skips declarations that ARE local (`isLocalType`) or whose
containment chain passes through a local type (local classes and
their members have no canonical name — JLS 6.7 — so no dotted import
can ever name one; a REAL importable declaration is never excluded);
duplicate REAL declarations still abstain. Cells: a local-class
namesake beside the real member import ⇒ the member's shadow is
found (SHADOWED), never poisoned by the local twin; the
chain-through-local arm (a member nested INSIDE a local class, with
the same dotted form as a real member elsewhere) ⇒ skipped, never
double-counted (the plan-review's probe fold).

**Finding 4 (the cell-17 seam assert, Minor). VALID, fixed.** The
private-hiding cell's route-level assertions cannot discriminate a
wrong UNPROVABLE (the mirror lane supplies the value on compilable
fixtures — the §6 mirror-dominance registration). The seam
assertion expecting PROVEN_CANONICAL is added (the bot's diff,
verbatim); the route assertions stay as integration checks.

**Finding 5 (the double-occurrence permits cell cannot detect a
first-`permits` cut, Minor). VALID, fixed.** The original shape
(`extends permits.Base permits Usage.Child`) abstains under BOTH
the correct second-occurrence cut (the qualified spelling) and a
first-cut reader (the empty slice) — the verdict cannot
discriminate R11-5's positional-every-occurrence discipline. The
cell gains the discriminating arm: `extends Base permits.Base
permits Usage.Child` — the correct reader skips the package-form
`permits` (followed by `.`) and cuts at the real clause, yielding
the multi-name slice `Base permits.Base` ⇒ UNPROVABLE; a
first-cut-always reader cuts at the package form, yielding the
resolvable `Base` ⇒ PROVEN and failing the cell.

**Finding 6 (the non-sealed fixture is invalid Java, Minor). VALID,
fixed.** `non-sealed` is only legal under a sealed supertype — the
fixture becomes compilable AND stronger: `Base` is
`sealed ... permits Usage` and declares the member `Path`; the
assertion flips to SHADOWED (a reader that drops the extends clause
under the non-sealed modifier clears and fails). The bot's diff,
verbatim.

**Finding 7 (cell 4 cannot detect the annotation anchor, Minor).
VALID, fixed.** The cell asserted only the ladder's UNPROVABLE —
an annotation-anchor parser produces the same verdict through the
unparseable prefix. The ADAPTER-level assertion is added:
`parseNoArgument` over the fixture's MethodInfo returns the parsed
clause (`names()` contains `Path`, `abstain()` false), and the
whitespace-only parameter text is pinned (`parameters()` blank).

**Finding 8 (the R22 abstention fixtures use a matching type
parameter, Minor). VALID, fixed.** Both `<@Mark Path>` /
`<@Mark(1 < 2) Path>` fixtures conflated the NAMESAKE early return
with the abstention — a parser that abstains on `<@Mark T>` or
accepts `<@Mark(1 < 2) T>` passed. The abstention fixtures now use
the NONMATCHING `T`: `<@Mark T>` ⇒ parses, CLEAR ⇒ the arm's PROVEN
stands; `<@Mark(1 < 2) T>` ⇒ the abstention degrades it ⇒ UNPROVABLE.
The `<@Mark Path>` NAMESAKE stays as its own arm (asserted as the
namesake verdict, never as abstention evidence).

**Sibling sweeps.** The literal-mask anchor gap (finding 1) has
exactly ONE site (`declarationHeader` — the no-arg anchor is
pattern-based, and `typeParameterState` passes the cached mask);
the local-class dotted-form collision (finding 3) has exactly ONE
consumer of `dottedFormOf` (`resolveDotted`); the reworked cells'
javadocs are updated in the same change (the cell-6 and cell-19(h)
messages flip with their fixtures). No other cell asserts an
observable the mirror lane makes non-discriminating (the finding-4
fix is the last route-level-only abstention cell).

- **Stale-prose note (round-1 review, finding 13)**: the §2.5 list is
  the enumerated CORE; at GREEN, ALSO audit the soft tier-framing
  sites (`FrameworkRouteValues.classValues`' inline "PROVEN trusts
  (the single-type-import arm at this tier)" comment,
  `trustedOrDefault`'s "this tier's only PROVEN path" javadoc, the
  mediaValues "(#316, the T-1 tier)" comments) — they remain
  literally true post-T-4 but their framing shifts.
