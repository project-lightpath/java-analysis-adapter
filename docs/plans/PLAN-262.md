# PLAN-262 — Registry pilot: route-lane REST annotation identity (Quarkus verbs + @Path value arms) + machine-checkable entry-surface coverage

**AMENDMENT (owner direction 2026-12-14, issuecomment-7682764177,
folded into this issue — no restart):** the architecture moves from
per-family scanners to a REGISTRY-BASED design over the existing
canonicalAnnotationOccurrences binding engine. Track 1's route lane is
the PILOT for three declarative registries; Track 2's deliverable
becomes the machine-checkable registry + out-of-coverage ledger. This
plan was re-planned per the amendment's own scope note (the pre-
amendment design — direct scanner-site edits, bespoke cells only — is
superseded; §1.0 records what changed). The injection-markers finding
(issuecomment-7682242120) STAYS in the audit matrix — the registry is
the vehicle, not a scope cut. Round-1/2 review findings (mirror
identity, gate masking, owner hoists) carry over — the registry
absorbs them as engine-level invariants.

Issue #262, carved from the #259 close-out (PR #260, RESOLUTION-259's
sibling-site ledger — this plan CLOSES the sibling-site entries that
document named). Branch: `issue-262-entry-surface`, based on origin/main
`af2993a9` (verified: `origin/main` IS an ancestor of HEAD;
`git rev-list --count HEAD..origin/main` = 0, 2026-12-13). Baseline
rule: `origin/main` explicitly, never the local stale `main` pointer.

CONFIDENCE: 0.88 pre-review, post-amendment (re-planned per the
owner's fold directive). Every site in §0 was read in THIS tree
(line numbers are this tree's); round-1's full receipt-check passed
on the pre-amendment design and the folds carry over. NEW residual
risk introduced by the amendment: (a) the generated-cell vehicle
(@TestFactory over rows × axes, ~116 in-JVM compilation fixtures)
is new machinery at this scale — the RED run measures the lane
budget and §2.1's batching fold governs; (b) the row schema's
exact shape (which fields the pilot's adapters actually consume vs
which are declared-but-inert) is a design judgment the plan-review
loop rules on; (c) the FES inherited-mechanism probe in §4.1 is a
CODE-READ probe, not an empirical cell — recorded as such, with the
empirical cell deferred to the mechanism-lane follow-up; (d) the
Consumes/Produces extension of the identity sweep is my reading of
the charter's "ALL the REST annotation-identity sites of the route
lane" (round 1 CONCURRED — the ruling is recorded here); (e) the
round-2 review of the pre-amendment plan was superseded mid-flight
by this amendment — its findings on implementable mechanics are
folded where still applicable, and the loop RESTARTS on the amended
plan (the amendment's own process direction).

## 0. Preflight facts (each verified in the tree, 2026-12-13)

- **The #246-B guard is merged and live** (the #259 hard dependency,
  re-verified here): the 6-arg guarded
  `canonicalAnnotationOccurrences(file, ownerTypeName, block,
  simpleName, canonical, headerScoped)` (TextLayer12:49-86),
  `memberTypeShadowsImportFor` (body-scoped, TextLayer12:100) and
  `memberTypeShadowsImportForHeader` (JDK-4901280 header form,
  TextLayer12:170), positional containment `ownerNestedInEnclosing`
  (TextLayer12:204 — positional, with one deliberate decline-safe
  fallback: the zero/multiple-match arm fails closed to the
  `$`-prefix test at :221-222 when a name's declaration is
  unresolvable).
- **The Quarkus route arm is simple-name at every identity site.** In
  `FrameworkRouteScanning` (397 lines, read in full):
  - `:75` `quarkusClassPath = scanner.hasAnnotation(classBlock, "Path")`
    — the class-level route gate (a class-header occurrence).
  - `:118-120` route selection spans the top-level type's OWN methods
    only (`methodType.start() != topLevelType.start()` → skip) — the
    Track 2 known miss (inherited handlers, and nested-type handlers).
  - `:276-278` the method `@Path` values textual fallback
    (`scanner.pathValues(method.annotationBlock(), "Path")` under the
    javac-mirror-first `pathValuesOutcome`) — a method-annotation-block
    occurrence.
  - `:344` `quarkusExplicitPath = scanner.hasAnnotation(
    method.annotationBlock(), "Path")` in `methodPathsAllowed`.
  - `FrameworkRouteValues:75` the CLASS `@Path` values textual fallback
    (same shape, class block), under `classValues` (FRV:63-92).
  - `FrameworkRouteValues:158-178` the `Consumes`/`Produces` media
    values textual fallbacks (class block AND method block,
    `scanner.mediaValues(...)`), mirror-first.
  - `TextLayer16:110-124` `routeAnnotations` — the verb gate: QUARKUS
    arm `hasAnnotation(block, name)` simple-name for
    POST/GET/PUT/PATCH/DELETE/HEAD/OPTIONS; the SPRING arm already
    `canonicalSpringAnnotation` (the in-seam asymmetry this PR closes).
  - `TextLayer16:167-186` `routeSymbols` — QUARKUS arm simple-name
    `addSymbols` for `Path`, `Consumes`, `Produces` (:175-176) and the
    admitted verb (:181); SPRING arm `addCanonicalSymbols`.
  - `TextLayer03:59-69` `fixedHttpMethod` — a pure function of the
    already-admitted `annotationName` (rides; no occurrence scan).
  - `TextLayer18:78-86` `httpMethods(file, block, annotationName)` —
    derived from the admitted name (rides; no verb occurrence scan).
- **Route facts are `framework_entrypoint` facts capped at POSSIBLE**
  (`BoundedFrameworkModelRouteFacts:53-55` metadata-gated,
  never DEFINITE; `:75-91` the fact shape) — so a lookalike-armed route
  is a fabricated POSSIBLE entrypoint impact for the
  prioritization consumer: expensive today, closed by Track 1.
- **The javac mirror is authoritative for VALUES when armed**
  (`pathValuesOutcome`/`valuesOutcome` flag-first at FRS:274-278,
  FRV:70-78/:171-178) — but the MIRROR-side identity is itself part
  of the Quarkus gap (round-1 review finding 1):
  `JavacFrameworkAnnotationValues.uniqueMirror`
  (JavacFrameworkAnnotationValues:340-361) matches mirrors by SIMPLE
  name when the canonical flag is false — and the Quarkus value arms
  hardcode false (`pathValuesOutcome` at :164/:175; the media arms
  `valuesOutcome(..., null, false)` at FRV:172/:174), while the SPRING
  arms already pass canonical=true (FRS:282-284, FRV:79-91). The
  canonical filter inside `uniqueMirror` is Spring-hardcoded
  (:344-346). With the index default-armed
  (JavacSourceSymbolIndex:114-117, compiling fixture roots on
  `dependencyClasspath + applicationClasses` at :346-353 — EMPTY in
  the route lane, `dependencyClasspathRequired(false)`,
  JavaAnalysisAdapterTest:7744), jakarta/javax mirrors stay
  value-less (textual fallback governs real annotations), but a
  LOOKALIKE in the analyzed root resolves and yields a VALUE-BEARING
  mirror that `uniqueMirror(mirrors, name, false)` adopts today —
  the fabricated-value channel for the lookalike-decline axis's
  value-row cells. GREEN must
  close it with the set-parameterized mirror identity (§1.2 adapter 3).
- **The route gates and VALUE arms run on UNMASKED blocks today**
  (round-1 review finding 2): `annotationOccurrences` masks comments
  and literals but NOT nested annotation arguments (TextLayer09:
  21-26), and the route arms pass raw `classAnnotationBlock()`/
  `annotationBlock()` — the #259 twins interpose
  `maskAnnotationArguments` before their canonical check (FIS:
  190-196, the K127h discipline), the route seam does not. A
  VALUE-nested `@Path` inside `@Wrap(...)` fires the class gate and
  the `:344` probe today. GREEN masks the three PRESENCE gates
  (§1.2 adapter 1); the VALUE-extraction residual is ledgered (§3) with
  a loud PIN cell (K262q) — the extraction needs RAW arguments, and
  `AnnotationOccurrence` carries no positions (the raw-slicing
  redesign, InjectionMemberScanning:55-62 precedent, is follow-up
  work, not in-PR).
- **Owner availability at the four injection call sites is a
  REORDERING, not a given** (round-1 review finding 4): the field
  site's marker check (IMS:63) precedes its owner computation
  (`typeContaining(file, matcher.start())`, IMS:110); the method
  site's check (IMS:150) precedes `ownerTypeFor` (IMS:163); the
  constructor explicit-arm `anyMatch` (FIS:52-53) has NO owner in
  scope — it needs a per-item
  `typeContaining(file, item.start())`; the per-constructor
  `annotated` (FIS:56) precedes the owner at :64. All four hoists are
  behavior-neutral (owner computation has no side effects); §1.4
  states each hoist.
- **No jakarta/javax.ws.rs canonical spelling for the route lane exists
  in src/main** (only `SPRING_ROUTE_ANNOTATION_TYPES`, State:202-209;
  `SUPPORTED_HTTP_METHODS` State:325-326 is the HTTP-method constant,
  not an annotation set). This PR mints the canonical sets as
  REGISTRY ROW DATA (§1.5 — the pre-amendment plan's
  `QUARKUS_REST_ANNOTATION_TYPES` constant is superseded; the
  no-spelling-exists tree fact stands).
- **The injection-marker finding (issue comment, 2026-12-14)**:
  `hasInjectionAnnotation(String)` (TextLayer13:213-229) — simple-name
  `Inject`/`Autowired`/`Resource` with the #250 E-add-1 VALUE mask, no
  canonical identity, no ledger receipt (searched). Exactly FOUR
  production call sites (grep receipt): `InjectionMemberScanning:63`
  (field), `:150` (method), `FrameworkInjectionScanning:53`
  (constructor explicit-arm) and `:56` (per-constructor `annotated`).
  Owner availability is a REORDERING at all four sites (the §0
  bullet above; §1.4).
- **Zero-edit protection for the marker helper**:
  `AnnotationMarkerPolicyTest` calls `hasInjectionAnnotation(String)`
  directly on raw blocks to pin the MASKER boundary (the unclosed-paren
  documented leak, #250 E-add-1). Signature-changing that helper breaks
  a legitimately-green test — therefore the canonical gate lands
  INSIDE the registry adapter (`surfaceDeclared`, §1.2) and the four
  call sites switch to it; `hasInjectionAnnotation` keeps its exact
  body and signature — its boundary cells stay load-bearing, but it
  ends with ZERO production callers (retained deliberately for its
  AnnotationMarkerPolicyTest pins; the adapter performs the same
  mask-then-canonical steps, so behavior is identical).
- **Fixture surface swept (zero-edit risk)**: every src/test file using
  `@Inject` carries a jakarta/javax/springframework spelling; every
  `@Autowired`/`@Resource` likewise; every `@Path(` in tests carries a
  ws.rs spelling (qualified or imported); the e2e resource trees all
  carry jakarta/javax imports; the `@interface Autowired {}` /
  `@interface Path {}` matches are classpath STUB declarations of the
  canonical packages (fixture-provided annotations), not lookalikes.
  The one raw-string exception is AnnotationMarkerPolicyTest (handled
  above). GREEN's full `make adapter-test` is the final arbiter.
  **GREEN-stage amendment (PLAN_262_10)**: the preflight swept @Path
  but not the VERB spellings; two JavacFrameworkAnnotationMigrationTest
  fixtures (`nestedArgumentsFallBackOnConditionsAndPaths` :768,
  `quarkusFoldedPathIsResolvedFlagOnOnly` :948) spell `@POST` bare
  with NO stub and NO import — an unresolved lookalike verb the
  registry now correctly declines, killing their routes. The plan
  SANCTIONS exactly this fixture normalization: add the
  `jakarta/ws/rs/POST.java` stub + `import jakarta.ws.rs.POST;` to
  those two fixtures, the exact shape their sibling cell
  (`routeAfterANestedTypeResolvesItsFoldedPathThroughTheMirror`
  :976-989) already uses. Assertions untouched — the cells' subject
  (the mirror path answer) is preserved, and the incidental verb
  spelling becomes canonically resolvable. No other test file is
  touched (the :989/:1192 verb spellings are already canonical).
  A THIRD fixture normalization rides the same sanction (GREEN
  adapter-test round 2, the sootup lane):
  `quarkusInjectionParametersPreserveNamedQualifier`
  (JavaAnalysisAdapterTest:3673) uses `import jakarta.inject.*;` — an
  ON-DEMAND import the canonical family deliberately declines (matrix
  row 1, the family-wide explicit-imports residual). The wildcard was
  incidental style; normalized to the explicit
  `import jakarta.inject.Inject; import jakarta.inject.Named;`. The
  cell's subject (CDI parameter qualifier preservation) is untouched.
  The sweep receipt: it is the ONLY wildcard import of a pilot-row
  canonical package in the suite (the other wildcard fixtures ride
  seams this PR does not touch — cdiBean over-approximation, the FES
  mechanism registry, Spring data/repository annotations — or pin the
  wildcard decline itself, e2e wildcard-import-decline).
- **Route cells' assertion mechanics** live in
  `JavaAnalysisAdapterTest` (route fixtures inline; symbols asserted at
  :164/:2817; qualified-spelling fixture at :3003); injection cells
  live in `FrameworkEntrypointFactsTest` (fact-level
  `/dependency_injection` assertions, the K121/K259 shape).

## 1. The GREEN change — the registry pilot (one engine, rows, generated trust)

### 1.0 What the amendment changes (and what it does not)

- **The engine is already generic** — `canonicalAnnotationOccurrences`
  (TL12:49-86) with the header/body-scoped guard, the maskers, the
  javac mirror arms. An embryonic annotation-mechanism registry EXISTS
  (`FrameworkEntrypointScanning.AnnotationMechanism` + `Gate` +
  `ClassCoAnnotation`, FES:39-180: Spring listeners, Scheduled,
  Observes, ConsumeEvent — canonicalNames + co-annotations, consumed
  by `addMatchingMechanisms`). The pilot GENERALIZES this shape; the
  FES registries themselves stay untouched (the amendment's migration
  discipline: families migrate opportunistically; a follow-up
  boundary records the unification).
- **The Quarkus REST family and the three injection markers become
  ROWS** in a new `AnnotationSurfaceRegistry` (production schema);
  the scanner sites consult rows instead of hardcoded names/sets. The
  Spring route arm, the FES registries, and `cdiBean` are untouched
  (documented over-approximation stands).
- **Cells are GENERATED from each row (MANDATORY trust mechanism)**:
  the JLS matrix is identical per row — only the canonical set and
  the surface harness vary. Vehicle: `@TestFactory` (the established
  dynamic-test pattern, E2eScenarioSuiteTest:42; junit-jupiter
  aggregate carries jupiter-params). No family can skip a matrix cell
  structurally — adding a row generates its full matrix.
- **The registry + out-of-coverage ledger IS Track 2's deliverable**:
  every surface is a ROW or an explicit LEDGER ENTRY (machine-check:
  a consistency test over both). The prose doc
  (§4) becomes the human rendering that cites rows/ledger entries.
- **SPI super-type rows and registration call-site rows**: their
  row SCHEMAS are deliberately DEFERRED with the ledger entries
  (round-5 finding 3: §1.1's AnnotationSurfaceRow has no fields for
  super-type FQNs or call-site patterns, and GREEN mints NO empty
  registry-b/c classes — empty untested production classes would
  interact with the coverage floor and PMD for nothing); their
  surfaces live as LEDGER entries, and their schemas land with their
  first real rows in the follow-up. servlets/websockets/gRPC/
  MessageListener/RouterFunction and Quartz-registrar/ServiceLoader/
  Router-DSL are DECLARED ledger entries with direction-of-failure —
  follow-up ROWS, never new scanners, if the pilot proves the shape.
- **Value extraction stays generic** (javac mirror arms as-is) with
  the M-group set identity; per-row rationale lives IN the row
  schema (the javadoc-rigor preservation rule — every row carries
  its issue/plan/precedent citation).

### 1.1 The registry schema (production, src/main)

```java
/** One declarative annotation-surface row (#262 registry pilot). */
record AnnotationSurfaceRow(
    String simpleName,               // "Path", "GET", "Inject", ...
    List<String> canonicalFqns,      // jakarta + javax spellings
    OccurrenceScope scope,           // CLASS_HEADER | METHOD_BLOCK (PARAMETER deliberately absent — explicit-addition rule)
    SurfaceKind kind,                // the engine adapter + cell harness selector
    Gate gate,                       // bean ∨ declared (OWN enum — FES's Gate is private; no FES edit)
    List<ClassCoAnnotation> coAnnotations, // the FES record shape, re-declared here
    Certainty ceiling,               // e.g. POSSIBLE (routes, BFMRF:53-55)
    String rationale) {}             // the javadoc-preservation rule
```

**Row identity = (simpleName, SurfaceKind, site form) — one row per
consumed site form (round-3 review finding 1; a single-valued scope
cannot express Path's and media's dual site forms).** `SurfaceKind`
(pilot): `ROUTE_CLASS_GATE` (CLASS_HEADER), `ROUTE_CLASS_VALUE`
(CLASS_HEADER), `ROUTE_METHOD_VALUE` (METHOD_BLOCK — Path's `:344`
presence + `:276-278` values), `ROUTE_VERB` (METHOD_BLOCK),
`ROUTE_MEDIA_CLASS` (CLASS_HEADER), `ROUTE_MEDIA_METHOD`
(METHOD_BLOCK), `INJECTION_MARKER` (METHOD_BLOCK). The pilot's
SEVENTEEN rows: Path ×3 (class gate / class values / method values —
one canonical set, three site forms), GET/POST/PUT/PATCH/DELETE/
HEAD/OPTIONS ×1 (ROUTE_VERB), Consumes/Produces ×2 (class + method
media rows), Inject/Autowired/Resource ×1 (injection). Site consults
are row-specific: `frs:75` → the Path class-gate row; `FRV:75` → the
Path class-values row; `frs:344`+`frs:276-278` → the Path method
row; `FRV:170-178` → the media class/method rows per block; the verb
gate `frs:180` → the verb rows; the injection sites → the marker
rows. The generator's axis applicability is then well-defined per
row scope (axis 6 exercises CLASS_HEADER rows only). PARAMETER is
deliberately ABSENT from the landed enum (impl-review round 1,
finding 4: a future PARAMETER row requires an explicit enum
addition — it cannot be silently added to a generator that has no
harness for it; the landed shape is stricter than the round-3
schema-live sketch, which at round 3 showed a PARAMETER constant —
the sketch's own line-261 comment has since been aligned to the
landed schema, so the absence is the record).

### 1.2 The engine adapters (one policy, all sites — the round-1/2 folds as invariants)

Three front-ends over the existing engine, one per adapter class:

1. `surfaceDeclared(row, file, owner, rawBlock)` — PRESENCE semantics:
   ALWAYS `maskAnnotationArguments` first (the G-group becomes a
   structural invariant of the adapter, not a per-site choice — the
   #259 twin discipline), then the guarded
   `canonicalAnnotationOccurrences` with `headerScoped` derived from
   `row.scope()`. Consumed by: `frs:75` (ROUTE_CLASS_GATE),
   `frs:344` (ROUTE_METHOD_VALUE presence), the verb gate (ROUTE_VERB),
   the injection call sites (INJECTION_MARKER; `hasInjectionAnnotation`
   keeps its body untouched, retained for its leak pins — it has ZERO
   production callers post-GREEN, round-5 finding 5; the adapter
   performs the same mask steps).
2. `surfaceValueOccurrences(row, file, owner, rawBlock)` — VALUE
   semantics: the guarded canonical occurrences over the RAW block
   (arguments preserved), extraction reusing the underlying helpers
   VERBATIM (pathValues all-or-nothing, media per-occurrence union +
   MediaType map — round-1 finding 3). Consumed by: FRV:75 class
   paths, FRS:276-278 method paths, FRV:170-178 media fallbacks.
   The VALUE-nested residual (matrix row 10) is ledgered with the
   K262q loud PIN cell.
3. `surfaceMirror(mirrors, row)` — MIRROR identity: the
   set-parameterized `uniqueMirror` overload (round-1 finding 1);
   `pathValuesOutcome` (FRS:274-276, FRV:70-72) and both media
   `valuesOutcome` arms (FRV:171-174) pass the row's canonical set.
   CALLER INVENTORY (round-2 review finding 4): `uniqueMirror` has
   FIVE callers — the four in JavacFrameworkAnnotationValues
   (:164/:175/:309/:328) plus `JavacFrameworkConditionValues:96`,
   which passes proxy/bean-map names under the Spring-hardcoded
   filter; and `canonicalSpringAnnotationTypes` (TextLayer04:86-92)
   MERGES three maps (route+proxy+bean). Therefore: the existing
   boolean overload SURVIVES as INTERNAL DELEGATION (round-3
   finding 4): canonical=true resolves the merged Spring set and
   calls the set overload — the Spring call sites (FRS:282-284,
   FRV:79-91, the media Spring arm :180-191) and the condition lane
   (JFCV:96) stay BYTE-IDENTICAL; only the Quarkus arms pass row
   sets. `argumentsOutcome`'s textual-parity source switches on the
   boolean (:290-292) — the delegation preserves the Spring arm's
   canonical textual scan unchanged; the Quarkus arms' textual
   parity sets are the ROW-FILTERED canonical occurrence arguments
   (impl-review round 1, finding 1: the pre-pilot simple-name parity
   read is closed — a lookalike occurrence can no longer drive a
   parity conflict). No Spring behavior change.

### 1.3 Route lane rewiring (Quarkus arm only)

The §-sites consult the adapters: `frs:75` (class gate, header form,
owner `file.typeName()`), `frs:344` + `frs:276-278` (method block,
body form, owner `ownerTypeFor(file, method)` — the same value the
mirror lookup uses), the verb gate at `frs:180`
(`routeAnnotations(file, owner, RAW method block, framework)` — the
ADAPTER masks internally, round-5 finding 1: no site-level masked
local can contaminate the raw-needing value arms), the FRV
value fallbacks, and `routeSymbols`' QUARKUS arms (TL16:174-181 —
canonical occurrences' sources; symbol rendering NOT masked, the
zero-edit boundary note stands). ROW CONSULT for routeSymbols
(round-4 finding 3, completing the site inventory): it uses the
RAW-block canonical occurrence filter — the `surfaceValueOccurrences`
mechanism WITHOUT value extraction, taking occurrence SOURCES for
symbol evidence — NOT `surfaceDeclared` (the always-mask invariant
would blank the symbol arguments); classBlock consults the
CLASS_HEADER rows, methodBlock the METHOD_BLOCK rows. Facade threading: owners threaded as
in the pre-amendment design (single-caller signatures; the
`RouteAnnotationRequest`/`RouteMethodRequest` records gain the owner
field, the FRS:19-28 pattern; `RouteVariantsRequest` ALSO gains it —
`routeSymbols` is invoked at FRS:387 inside `routeVariants`
(round-2 review finding 7), so the owner must thread through or be
recomputed at the call site). `fixedHttpMethod`/`httpMethods`/
`intersectHttpMethods` untouched (derived from the admitted name).
Spring arms untouched.

### 1.4 Injection-marker rewiring (the comment-finding cell)

The four call sites (IMS:63, IMS:150, FIS:53, FIS:56) consult
`surfaceDeclared` over the three INJECTION_MARKER rows with the
behavior-neutral owner hoists (round-1 finding 4: field
`typeContaining(file, matcher.start())` hoisted from IMS:110; method
`ownerTypeFor` from IMS:163; the FIS:52-53 `anyMatch` goes per-item
with `typeContaining(file, item.start())`; the FIS:56 owner hoisted
from :64; PMD placement note per AGENTS). No fifth call site exists
(grep receipt). The pre-amendment draft's
`canonicalInjectionAnnotationDeclared` helper DOES NOT EXIST in the
landed shape — its steps live inside `surfaceDeclared` (the name is
retired; round-4 finding 4).

### 1.5 The pilot rows (canonical set content, carried by the registry)

The seventeen pilot rows (round-3 finding 1: one row per consumed
site form) carry exactly these
canonical sets (the pre-amendment `QUARKUS_REST_ANNOTATION_TYPES` /
`INJECTION_MARKER_ANNOTATION_TYPES` content, now row data — one
shared declaration, per-row rationale strings citing #262, the K81
family, and the relevant precedent):

- `Path` → `jakarta.ws.rs.Path`, `javax.ws.rs.Path` — THREE rows:
  ROUTE_CLASS_GATE (class gate, header form), ROUTE_CLASS_VALUE
  (class values fallback FRV:75, header form), ROUTE_METHOD_VALUE
  (the `:344` presence + `:276-278` method values, body form);
- `GET`/`POST`/`PUT`/`PATCH`/`DELETE`/`HEAD`/`OPTIONS` → the
  jakarta.ws.rs + javax.ws.rs spelling of each — ROUTE_VERB
  (method block, body form), one row each;
- `Consumes`/`Produces` → both ws.rs spellings — TWO rows each:
  ROUTE_MEDIA_CLASS (class block, header form) and
  ROUTE_MEDIA_METHOD (method block, body form);
- `Inject` → `jakarta.inject.Inject`, `javax.inject.Inject`;
  `Autowired` → `org.springframework.beans.factory.annotation.Autowired`;
  `Resource` → `jakarta.annotation.Resource`, `javax.annotation.Resource`
  — INJECTION_MARKER (field/method/constructor blocks, body form; the
  E-add-1 mask primitive stays load-bearing in
  `hasInjectionAnnotation`, its AnnotationMarkerPolicyTest leak pin
  intact).

Gate/co-annotation/ceiling fields for the pilot rows (round-3
review finding 3 — the inert-fields ruling): the pilot does NOT
re-express working gate logic as data — the rows supply IDENTITY
(sets + scope + kind); the scanner retains its flow-control
(migration discipline: existing scanners stay; rows are consulted,
not substituted). Therefore: `ceiling` is MACHINE-CHECKED and PER-KIND (the
CodeRabbit PR-#263 fold): the consistency test asserts every row
declares its kind's ceiling — routes POSSIBLE (BFMRF:53-55),
injections DEFINITE (exactBindingSelection/exactCandidateSelection,
BoundedFrameworkModel certainty:516-518) — and that emitted facts
never exceed it, so a drifted ceiling
fails loudly (the coverage declaration cannot silently go wrong);
`gate`/`coAnnotations` are MIGRATION-SCHEMA-ONLY, documented as such
in the row javadoc (declared for the registry-b/c consumers and
future family migrations; no pilot adapter consumes them — the
inert marker is explicit, never silent).

**Mirror VALUES authority statement (round-1 finding 1):** the
mirror arms keep values authority, now with canonical SET identity
(the `surfaceMirror` adapter). The canonical policy applies to
gates, fallback identity, and mirror identity alike — the only
mirror change is WHICH mirror is adopted, never what it answers.

**Zero-edit boundary note (round-1 finding 2):** symbol rendering is
DELIBERATELY NOT masked — `routeSymbols` keeps the RAW blocks so
existing symbol assertions (`@Path("/transfers")` at
JavaAnalysisAdapterTest:164) stay green zero-edit; the divergence
from the FES masked-symbol contract is a boundary note in
RESOLUTION-262.

## 2. Equivalence-class matrix (JLS 6.5/6.4.1/6.3 — the #259 matrix, this seam's sites)

Decision at each REST-identity occurrence of a simple spelling
(`@Path`, a verb, `@Consumes`/`@Produces`) or an injection marker, for
the binding form in force — the rows are shared-helper semantics
(#259/canonicalAnnotationOccurrences), so the cells below probe the
rows AT THIS SEAM'S SITE FORMS (class-header route occurrences;
method-annotation-body route occurrences; injection field/method/
constructor-body occurrences), not a re-derivation of row semantics:

| # | Binding form | javac binds | Route result | Injection result |
|---|---|---|---|---|
| 1 | On-demand import (`import jakarta.ws.rs.*;`) | package member | DECLINE | DECLINE — family-wide helper behavior (§3) |
| 2 | Same-package lookalike, no import (`demo.Path`/`demo.Inject`/`demo.GET`) | the lookalike | DECLINE — the lookalike-decline axis, per row |  |
| 3 | Same-CU/nested lookalike (member `@interface Path` in the OWNER's own body), WITH canonical import, method-block occurrence | the MEMBER (shadows the import in the enclosing body, JLS 6.4.1/6.3; K133) | DECLINE at method blocks — the namesake-shadow axis, per row | same axis on the marker rows |
| 4 | Canonical single-type import, no namesake | the canonical type | ADMIT — the canonical-admit and javax-admit axes, per row |  |
| 5 | Canonical import + member namesake, CLASS-HEADER occurrence (namesake's enclosing = the admitted type itself) | the IMPORT (JDK-4901280: body scope does not cover the own header; headerScoped=true) | ADMIT — the header-scope-pin axis, per CLASS_HEADER-scope row | n/a (no header sites in the injection seam) |
| 5b | Canonical import + member namesake in a SIBLING top-level type (class-header occurrence at another type's header) | the IMPORT (sibling body out of scope, z23c10) | ADMIT — the sibling-namesake axis, per CLASS_HEADER-scope row | n/a (a sibling never encloses a body occurrence's owner; covered structurally by the shared guard) |
| 6 | Qualified spelling (`@jakarta.ws.rs.Path(...)`, `@jakarta.inject.Inject(...)`) | the named type | ADMIT — the qualified-admit axis; the mixed-occurrence value axis for value rows | ADMIT — the qualified-admit axis, per marker row |
| 7 | Method-local namesake + import | the import (locals out of scope at headers/blocks, K90) | covered by the guard's own family receipt — no cell | same |
| 8 | Whitespace-qualified spelling (`@jakarta . ws . rs . Path`) | the named type | NO occurrence at all (TextLayer09:26 regex is tight) — DECLINE; §3 residual | same |
| 9 | VALUE-nested occurrence (`@Wrap(@Path("/x"))` with canonical import) at a PRESENCE gate | the nested annotation is `@Wrap`'s VALUE, never a binding of `Path` | DECLINE after the adapter mask (the K127h discipline, #259) — the nested-value-gate axis, per gate row | outside this seam (injection gates already mask, E-add-1) |
| 10 | VALUE-nested occurrence in a VALUE-extraction arm (mirror disarmed, fallback armed) | as above | ADMIT-direction residual (raw arguments required for extraction; `AnnotationOccurrence` carries no positions) — the leak-pin axis, per value row, ledgered §3 + follow-up issue |  |
| 11 | Lookalike mirror on the javac index (M-group) | javac binds the lookalike type | DECLINE after the set-parameterized `uniqueMirror` (a `demo.Path` mirror is never adopted; a canonical REST mirror stays VALUES-authoritative) — closed jointly with rows 2/3 by the lookalike-decline axis on the value rows | n/a (the injection seam's mirrors are qualifier-correlated, #197) |

Pairwise interactions probed (axis × row terms — the pre-amendment
K-labels are retired; K262q = axis 9's cell, K262r = axis 7's cell,
K262m1-3 = the §2.1 pin-the-miss cells): lookalike × gate-vs-value
site form (axis 1 across ROUTE_CLASS_GATE/ROUTE_VERB vs the value
rows), lookalike × verb family (axis 1 on the seven verb rows),
lookalike × media values (axis 1 on the media rows), lookalike ×
qualified-in-one-block (axis 8), namesake × import × header-vs-body
scope form (axes 5 and 6 — the two scope forms of THE guard at the
two route site forms), marker axis Inject/Autowired/Resource (axes
1-5 on the three marker rows), site form × shadow (axis 5 at route
METHOD_BLOCK rows AND the injection marker rows).

### 2.1 Cells — GENERATED from each row (the mandatory trust mechanism), plus bespoke seam cells

`GeneratedAnnotationSurfaceMatrixTest` (new test class, `@TestFactory`
— the E2eScenarioSuiteTest:42 precedent; junit-jupiter aggregate
carries jupiter-params): for EVERY AnnotationSurfaceRow × EVERY
applicable axis below, one named dynamic test whose fixture is
generated from the row's data (simpleName, canonicalFqns, scope,
kind) and a per-kind harness template. The JLS matrix is IDENTICAL
per row — only the canonical set and harness vary. Adding a row
generates its full matrix structurally; no family can skip a cell.

**Axes** (applicability per SurfaceKind in parentheses):
1. lookalike-decline (all rows): `demo/{Name}.java` same-package
   lookalike + the harness usage with NO canonical import → the row's
   observable declines (0 routes / bare route path / no media value /
   0 injection facts). RED today; GREEN closes it. For the value rows
   the RED mint flows through BOTH channels (lookalike mirror
   adoption + textual fallback — round-1 finding 1); for gate rows
   through the raw-occurrence gate; for the verb row through the verb
   gate; the class-gate row ALSO closes via the `:356` end-gate.
2. canonical-admit (all rows): the jakarta import harness → today's
   behavior preserved (positive control; protects against set typos).
3. javax-admit (rows whose set carries a javax spelling): the javax
   import harness → today's behavior preserved.
4. qualified-admit (all rows): the qualified spelling
   (`@jakarta.ws.rs.Path(...)` / `@jakarta.inject.Inject(...)`, no
   import) → admits (the K81 shadow-proof precedent; the
   JavaAnalysisAdapterTest:3003 shape).
5. namesake-shadow-decline (METHOD_BLOCK rows only — round-4
   finding 2): canonical import + member `@interface {Name}` in the
   occurrence's enclosing body → the body-scoped guard declines
   (matrix row 3, the K133 form). RED today (the simple-name arms
   admit these fixtures before the guard is consulted at the
   route/injection sites). At CLASS_HEADER rows the same
   fixture ADMITS (JDK-4901280: no proper ancestor at the class's
   own header) — a decline-predicted cell there could never go
   green; the header forms are exercised by axis 6's ADMIT pins.
6. header-scope-pin + sibling-namesake (CLASS_HEADER-scope rows —
   e.g. the Path class gate, Path class values, Consumes class,
   Produces class): self-member namesake at its own header
   ADMITS (JDK-4901280, matrix row 5); a sibling top-level type's
   namesake does NOT shadow (z23c10, row 5b). PIN cells — green
   before AND after; they pin the headerScoped=true choice at this
   seam (the K259d/K259h analogs).
7. nested-value-gate-decline (gate rows: ROUTE_CLASS_GATE,
   ROUTE_VERB): `@Wrap(@{Name}("..."))` VALUE at the gate → declines
   (matrix row 9; the adapter's always-mask invariant). RED today
   (raw gates fire), GREEN closes. SCOPE NOTE (round-2 review
   finding 1): the `:344` presence probe and the method-value arms
   are deliberately EXCLUDED from this axis — a nested-VALUE
   `@Path("/m")` under a canonical import still extracts through the
   row-10 leak (axis 9) after GREEN, so the route path REMAINS
   `/r/m` there; asserting a bare class path at the `:344` site would
   contradict the leak-pin axis and fail at GREEN. The `:344` nested
   interaction rides axis 9's documented leak behavior (ledgered).
8. mixed-occurrence-values (value rows: Path, Consumes, Produces):
   a block holding BOTH a qualified real occurrence AND a lookalike
   simple occurrence → only the canonical occurrence's values
   extract (per-occurrence filtering, matrix row 6). RED today.
9. leak-pin (value rows): `@Wrap(@{Name}("/leak"))` under a canonical
   import beside a direct real occurrence → the leaked value is
   PRESENT before AND after (matrix row 10; the fail-open pin
   precedent — if extraction ever learns to skip nested values, the
   axis fails and forces the ledger update).

**Harnesses** (per SurfaceKind; round-3 finding 7: the existing
machinery is PRIVATE to its test classes — `quarkusRoot`/
`analyze` (FrameworkEntrypointFactsTest:12963/:12967), the context
builder (JavaAnalysisAdapterTest:7733-7757) — so the generator
carries its OWN small private fixture builders in the new test
class, the E2eFixtureSupport pattern; ZERO edits to existing test
files):
- ROUTE_CLASS_GATE + ROUTE_CLASS_VALUE (Path class rows):
  route-existence + class-path assertions;
- ROUTE_VERB: route httpMethod assertions;
- ROUTE_METHOD_VALUE (Path method row): route-path assertions
  (including the `:344` presence interplay);
- ROUTE_MEDIA_CLASS + ROUTE_MEDIA_METHOD: route consumes/produces
  attribute assertions (the real `@Consumes(MediaType.APPLICATION_JSON)`
  positive shape rides axis 2 — the finding-3 semantics pin);
- INJECTION_MARKER: `/dependency_injection` fact assertions (the
  K121/K259 shape), run at EACH of the three site forms — field
  (IMS:63), method (IMS:150), constructor (FIS:53/:56) — for the
  lookalike-decline and namesake-shadow axes (round-2 review
  finding 5: all four call sites are switched; the matrix must cover
  every switched site form, not just the field shape).
  Every injection template's methods/constructors carry PARAMETERS
  (a parameterless member mints nothing — FIS:83 `!parameters.
  isEmpty()`; round-4 finding 10), and the constructor lookalike
  cells run under the QUARKUS lane (under SPRING a single-constructor
  lookalike still mints post-GREEN via the implicit arm — that
  interplay is the bespoke PIN below). Plus a bespoke PIN for the
  Spring default-constructor interplay:
  post-GREEN a lookalike-annotated constructor makes `explicit=false`
  (FIS:52-53), so a SINGLE-constructor Spring component still mints
  through the implicit arm (Spring-correct; provenance noted) while
  a multi-constructor lookalike shape declines — the multi-
  constructor shape is the PIN's assertion (green only after GREEN;
  RED-exempt as a documented-behavior cell, noted in the commit
  message).

**RED discipline under the amendment (tests define the contract):**
the RED commit carries the generator + the row SPECS declared in
test code (the same data the production registry will carry); every
applicable dynamic cell must fail or pass exactly as the axis
predicts (the RED run is the empirical probe of every prediction).
The GREEN commit lands the production `AnnotationSurfaceRegistry`
with the same rows, rewires §1.3/§1.4's sites to the adapters, and
the generator then reads the production rows (the test-side specs
collapse into the production declaration — one source of truth; the
RED receipt lives in the commit message).

**Fixture-precondition rules (round-2 finding 2 + round-3 finding
2):** each row × axis cell gets its OWN fresh fixture root (the #259
per-cell-root discipline). (a) IMPORT STATE: the lookalike-decline
templates carry NO canonical single-type import of the row's simple
name — the real sibling annotations in the same fixture are
QUALIFIED-SPELLED (`@jakarta.ws.rs.Path("/r")` on the class, the
K262e coherent reading). Rationale: a canonical import makes the
simple spelling bind the import (JLS 6.4.1: import > same-package),
so a lookalike fixture that imports the real name admits post-GREEN
and cannot go green — the axis would be self-contradictory. (b) ARM
ISOLATION: every NON-probed annotation in the harness template is
held CANONICAL (real imports), and only the probed row's name is
lookalike-only — a route mints through gate+verb+values together,
so withholding all imports would make the cell conjunction-shaped
and a partial GREEN (one arm left simple-name) would pass silently
(the pre-amendment K262a/K262c discipline: K262a holds @GET real +
lookalike class @Path only; K262c holds the real @Path import +
lookalike verb only). (c) The injection harness seeds an ADMITTED
canonical bean (`@ApplicationScoped`), lookalike only the probed
marker (the issue comment's own derived-cell shape).
Positive-control axes (canonical-admit, the media `MediaType`
shape) import the ROW'S canonical spelling freely in their own
isolated roots ("the row's canonical import" — Autowired has no
jakarta spelling; the earlier draft's "jakarta import" wording was
over-narrow, the round-2/round-3 fixture-rule folds).

**Budget note:** 17 rows × 4-7 applicable axes ≈ 116 small
in-JVM-compilation fixtures (round-6 finding 4's careful count:
Path gate 6 + Path class-value 7 + Path method-value 7 + media 28
+ verbs 42 + injection 26 — the injection rows take 5 applicable
axes (Autowired: 4, no javax spelling), two of which run at each of
the three site forms) — comparable to the existing suite's scale
(1602 tests). PARALLELISM (round-3 finding 8): a single
@TestFactory's dynamic tests serialize; the generator therefore
SPLITS its factories across ONE TEST CLASS PER HARNESS (five
classes: class-rows, verb, method-value, media, injection — round-4
finding 6; the harness list above, not the seven-kind enum), so the
class-level parallelism of junit-platform.properties parallelizes
the load. If the RED run
still shows the lane budget exploding, the per-row axes may batch
into one dynamic test per row × axis GROUP with multiple assertions
(still generated, still named per row × axis) — a measured,
documented fold, not a scope cut.

**Bespoke cells that stay** (they pin seam facts outside the
per-row matrix):
- The ledger consistency test asserts every `OutOfCoverageEntry` is
  well-formed across ALL FIVE fields — name, direction-of-failure,
  residual status, issue link, AND rationale (round-5 finding 9: a
  blank rationale must fail the COVER-SAFE check too) — and
  cross-checks the pin-the-miss cells' ledger citations (§4.2).
- K262m1 (Quarkus inherited-handler miss), K262m2 (Spring inherited
  handler, `Base` itself `@RestController @GetMapping` so the split
  is not vacuous), K262m3 (nested-resource miss, cross-referencing
  the existing inline pin at JavaAnalysisAdapterTest:2828) — green
  before and after; boundary comments + issue links; they pin
  route-selection coverage, not identity (§4.2).
- (The earlier four-field consistency-test bullet is superseded by
  the all-five-fields bullet above — round-6 finding 2; the
  pin-citation cross-check moved there to avoid stating the
  contract twice.)

## 3. Boundary / residual ledger (decline-direction unless noted; never fixed in-PR)

- **On-demand-import blindness** (row 1): `import jakarta.ws.rs.*;` +
  simple `@Path`/verb/marker DECLINES — the shared helper reads
  explicit imports only. Family-wide (every
  `canonicalAnnotationOccurrences` consumer); #259's rationale holds
  verbatim: a lane-only wildcard arm would fork the canonical family.
- **Whitespace-qualified spellings** (row 8 + PLAN-250 §10.3): no
  occurrence at all for `@jakarta . ws . rs . Path(...)`; invisible
  imports (`import jakarta . ws . rs . Path;`). Decline-direction;
  §10.3 family receipts.
- **Same-package-canonical files** (`package jakarta.ws.rs;` declaring
  `Path`): declines. Pathological, family-wide.
- **Cross-file inherited member namesake** (the FLPATH-5124 family):
  the guard reads same-FILE declarations — ADMIT-direction (javac
  binds the superclass member). The route/injection arms inherit the
  #246-B guard's recorded residual scope unchanged; boundary sentence
  in RESOLUTION-262 + the coverage doc; the FLPATH-5124 dependency
  call is recorded in §4.3.
- **The E-add-1 unclosed-paren masker leak**: unchanged
  (`hasInjectionAnnotation` mask primitive untouched);
  `AnnotationMarkerPolicyTest` pins it. Interacts with this policy
  only via the canonical-import arm (leaked VALUE + canonical import
  admits — pre-existing fabrication window, unchanged, receipted).
- **VALUE-nested occurrences in the route VALUE arms** (row 10,
  round-1 review finding 2): `@Wrap(@Path("/b"))` under a canonical
  import still contributes its argument to path/media extraction
  after GREEN — the arms need RAW arguments and `AnnotationOccurrence`
  carries no positions (the masked-block raw-slicing redesign,
  InjectionMemberScanning:55-62 precedent, is follow-up work). ADMIT-
  direction; loud PIN cell K262q; boundary sentence in RESOLUTION-262;
  follow-up issue at close-out.
- **The Quarkus value arms' textual parity residual is CLOSED by the
  pilot** (impl-review round 1, finding 1; supersedes round-3
  finding 9's prediction): the landed `pathValuesOutcome`/
  `valuesOutcome` registry-pilot forms take the row-filtered
  canonical occurrence arguments as their parity set — the pre-pilot
  simple-name read no longer exists on those arms. RESOLUTION-262
  records the closure; ledger entry 9 carries the corrected text.
- **cdiBean bean-scope markers**: simple-name by DOCUMENTED
  over-approximation (PLAN-84 §3.1, PLAN-167 scenario 6c) — the audit
  re-derives nothing; stays decline-safe unless a future issue
  charters it.
- **Family-audit enumeration (round-1 review finding 6 — every
  manifestation, not a deferral)**: OTHER simple-name sites that mint
  evidence in these families, each a documented residual carried by
  RESOLUTION-262's family-audit and the coverage doc, NOT changed
  in-PR: `TextLayer17:21-39` (`beanKind`) and `:42-65`/`:68-85`
  (Quarkus `annotationSources` renders lookalike spellings as
  registration evidence); `FrameworkLayer00:219` (`normalScoped`);
  `FrameworkBeanScanning:91/:186/:320-321/:427-428`
  (Alternative/Primary); and — closest to this issue's charter —
  `TextLayer19:143-165` + `JavacFrameworkQualifierFamilies:123/:132`:
  a lookalike `@Resource`/`@Named` on an ADMITTED injection point
  still fabricates `ResourceDefault`/`NamedDefault`-family QUALIFIER
  evidence from the raw block even after the point's markers pass the
  canonical gate (the JFQF seam is javac-correlated, #197 lineage —
  follow-up family candidate; boundary sentence required).
- **`@Path`/verb names in NON-route sites
  (`SourceMetadataScannerState:170` NON_QUALIFIER list,
  name-classification)**: unchanged, a name-classification list, not
  an admission (the RESOLUTION-259 sibling-site precedent).

## 4. Track 2 — the machine-checkable coverage declaration (registry + ledger)

### 4.1 The deliverable (amended form)

The registry IS the coverage declaration: every surface is a ROW
(covered, ceiling declared, rationale cited) or an explicit
OUT-OF-COVERAGE LEDGER ENTRY (machine-checkable). The ledger is a
production-visible declaration (a STANDALONE class,
`EntrySurfaceCoverageLedger` — NOT part of the registry class, per
LEDGER HOME below; its `OutOfCoverageEntry` records: surface name,
direction-of-failure, residual status, issue link, rationale),
asserted well-formed by the
ledger consistency test (§2.1 bespoke cells). The prose rendering
`docs/entry-surface-coverage.md` cites rows and ledger entries and
carries the consumer contract at the top: every entry-surface class
is either COVERED (row + generated matrix) or DECLARED (ledger entry
with name, direction, boundary sentence, issue link) — the
"incomplete scans must be visible" rule applied to surface coverage.

Pilot ROWS: the seventeen registry rows (Path ×3 site forms, seven
verbs, media ×4, three injection markers — §1.5). LEDGER HOME (round-4 finding 7): the out-of-coverage ledger is a
STANDALONE production declaration class (e.g.
`EntrySurfaceCoverageLedger`) landing at COVER — NOT "part of the
registry class" (which lands at GREEN); GREEN's registry references
it, never absorbs it. COVER's ledger already contains the Quarkus
entries that GREEN flips to ROWS (the flip is recorded in both
commit messages, per §5's transition note).

Pilot LEDGER ENTRIES (schema live,
rows deferred — follow-up ROWS, never new scanners, per the
amendment):

1. **SPI super-type surfaces** (registry b, empty in pilot):
   `extends HttpServlet` / servlets, websockets, gRPC service bases,
   `MessageListener` impls, `RouterFunction` beans,
   `@ApplicationPath` route-prefix handling — false-silence
   direction, NOT covered today (annotation-less surfaces).
2. **Registration call-sites** (registry c, empty in pilot;
   impl-review round 1, finding 2 splits the entry): the Quartz
   registrar IS modeled (QuartzRegistrarSiteScanning → quartzFacts)
   and ServiceLoader sites ARE modeled (JavacServiceLoaderSiteResolver,
   javac-bound) — COVERED_LEGACY_SEAM with bounded-seam boundary
   sentences; Router DSL and the GENERAL surface are NOT covered —
   false-silence direction, registry-c is the follow-up shape.
3. **Route selection coverage** (both route frameworks):
   top-level type's OWN methods only (the `:118-120` filter at base;
   `:127` post-GREEN) — inherited
   handler methods and nested-type handler methods MISSED
   (false-silence; K262m1/m2/m3 pins; follow-up candidate rows or a
   selection rule change, owner's call at review). Anonymous members
   declined by design (FV11, binary-owner-unnameable receipt).
4. **Spring route identity** — covered, NOT yet rows (the existing
   canonicalSpringAnnotation seam, #259-era; opportunistic
   migration to rows is a follow-up — the amendment's migration
   discipline; the boundary is one ledger entry).
5. **Mechanism entrypoints** (FES registries — covered, NOT yet rows
   in the new schema): identity canonical per
   `AnnotationMechanism.canonicalNames` (+ the #246-B guarded path
   where owner is in hand — CR-1/#248 T1's single-type-import
   window receipt). Inheritance: @Observes has the per-signature
   inherited witness channel (`InheritedObserverScanning`, the
   #238/K144 receipts); ConsumeEvent/Scheduled pass EMPTY witness
   maps (FES:199-200/:217) — CODE-READ probe: a base-declared
   @ConsumeEvent/@Scheduled method is scanned in the base's own file
   under the base's own gate; a non-bean base with a bean subclass
   is NOT covered — declared false-silence residual, the empirical
   cell deferred to the mechanism-lane follow-up.
6. **Main methods** (`FrameworkMainMethodScanning`) — covered by its
   seam, no identity exposure (no framework annotation); one ledger
   entry for completeness.
7. **Quartz jobs** — its OWN entry, never lumped with the FES
   annotation registries (round-2 finding 3, restored by round-4
   finding 1): INHERITANCE-BASED identity (`implements
   org.quartz.Job` / `extends QuartzJobBean`,
   QuartzJobRegistrationScanning:19-21/:35-37) with its own
   registrar-site model, minting `framework_entrypoint` facts via
   `BoundedFrameworkModelEntrypointFacts.quartzFacts` (:230-285).
   An SPI-super-type ROW candidate in the follow-up (the registry-b
   shape is its natural home), not an annotation row; also named in
   ledger entry 2's call-site family (the registrar site).
8. **Spring lifecycle callbacks** — `@Bean` methods and
   `CommandLineRunner.run` mint `lifecycle_callback` facts
   (`BoundedFrameworkModelSpringFacts:317-349`, emitted at :342);
   the reachability consumer queries both fact kinds
   (`AttestationReverseChainQuery:30`). Covered; one ledger entry
   (identity exposure: @Bean simple-name checks audited in §3's
   family-audit sweep at FrameworkBeanScanning).
9. **The shared canonical-family residuals** (§3) — one entry each,
   both directions marked.
10. **The VALUE-nested extraction residual** (§3, matrix row 10) and
   the un-unified FES `AnnotationMechanism` schema (§1.0 boundary) —
   explicit entries with follow-up issue links.
11. **The Quarkus condition/profile lane** (impl-review round 1,
   finding 5): simple-name identity under QUARKUS
   (FrameworkBeanScanning:150-156 passes !quarkus →
   JavacFrameworkConditionValues:94/:124 raw reads on the condition
   annotations; the @Profile arm reads raw at
   JavacFrameworkAnnotationValues:348-350 +
   FrameworkBeanScanning:175 scanner.profileValues) — a lookalike
   condition or profile annotation mints bean-registration evidence
   today. Pre-existing, outside the route/injection charter; a
   follow-up registry-row candidate (the Spring side is canonical).

### 4.2 The pin-the-miss cells

K262m1/m2/m3 (§2.1) — green pins with boundary comments + ledger
citations, so the declared misses FAIL loudly if ever "fixed"
silently (the ledger, the doc, and the cells move together; the
consistency test cross-checks the citations).

### 4.3 The FLPATH-5124 dependency call

Track 1's guard reuse does NOT depend on FLPATH-5124 (same-file guard
is merged); Track 2's shadow matrix row (cross-file inherited
namesake) is exactly FLPATH-5124's recorded residual scope — the
ledger entry links the issue and does not duplicate its matrix. No
sequencing block: Track 2 DECLARES (does not fix) that residual.

## 5. TDD protocol and gates

- **PLAN_262_01**: this plan (documentation-only commit).
- **Plan review**: fresh adversarial subagent (CodeRabbit-style,
  Engram-grounded), full fact-check of every §0 row and every cell
  against the tree; loop fresh reviewers until zero addressable
  findings and confidence >90%, else escalate.
- **COVER_262_01**: Track 2's ledger + consistency test + the three
  pin-the-miss cells first (green on the UNCHANGED tree — their RED
  would mean a miss pin is wrong): the ledger entries, the coverage
  doc, the cells, receipts in the commit message. COVER adds
  production code (the ledger class), so AGENTS' gates run after
  COVER too: `make java-lint` (and adapter-test once the cells are
  in). The COVER-stage
  consistency test lands its COVER-SAFE subset only (ledger
  well-formedness + pin citations — round-3 finding 10); the full
  rows-vs-ledger completeness check and the ceiling machine-check
  land at GREEN, when the production registry exists (the Quarkus
  surfaces' coverage status flips from ledger-entry to row between
  the two commits, by design, noted in both commit messages).
- **RED_262_01**: the generator + test-declared row specs (tests
  only, zero production edits); every applicable axis-cell fails or
  passes exactly as §2.1 predicts (the RED run is the empirical
  probe; receipt in the commit message; the lane-budget note in §2.1
  governs any batching fold).
- **GREEN_262_01**: the production registry (§1.1) + the three
  adapters (§1.2) + the site rewiring (§1.3/§1.4), the generator
  reading production rows. Gates AFTER (heavy-slot protocol — wait
  helper FIRST, claim within 2 minutes, lane in the foreground of
  that shell for its whole lifetime): `make adapter-test` (zero
  failures), `make java-lint` (zero findings, digest-pinned Temurin
  17; PMD headroom on the new registry/ledger/generator classes and
  every grown existing class — FRS, TL16, FRV, IMS, FIS, and
  JavacFrameworkAnnotationValues (round-5 finding 4; the baseline
  holds zero entries for all of them today) — checked against
  config/java-lint-baseline.json).
- **REVIEW**: fresh adversarial implementation review of the full
  diff (plan-alignment, probe receipts, FULL-TREE re-hunt of the
  simple-name route-identity + injection-marker class — every
  sibling site of the pattern, not just the diff's sites; prose-claim
  audit; fixture pins-nothing audit per AGENTS); loop to IMPL-SOUND
  >90% or escalate.
- **EVIDENCE_262**: `make adapter-coverage` (85% floor) receipt;
  RESOLUTION-262; commit the resolution record.
- Push, PR, `@coderabbitai full review`, disposition findings
  (rate-limit windows via timers), PR watch via wait.start —
  NOT merging without the owner's word.
- **CodeRabbit PR-#263 folds (the review's 5 actionable comments)**:
  (E) the media harness's method-row cells placed the probed
  annotation on the CLASS (the shared `usage()` helper ignored the
  row kind) — fixed with the placement-aware `mediaUsage` builder;
  (C) the injection rows' ceiling corrected to DEFINITE (the ladder
  reaches it through exact binding/candidate selection — the rows
  wrongly declared POSSIBLE); (D) an INDEPENDENT required-surface
  inventory added to the consistency test (a missing ledger entry
  now fails); (A) ledger entry 12 — the qualifier-enrichment
  residual on admitted injection points (TL19 + JFQF, the §3
  family-audit receipt promoted to a machine-checked entry);
  (B — the Major) DISPOSITIONED WITHOUT code: the wildcard-import
  request is the documented family-wide residual (matrix row 1,
  ledger entry 9; #259's no-forking rationale — a lane-only
  wildcard arm is the partial-fix class), and the unresolved-Path
  propagation matches runtime semantics (an error-typed annotation
  is absent at runtime; the route rides the class root — the
  decline-safe direction); the family-wide wildcard follow-up is
  recorded as a charter candidate, not silently ignored.
  **The attempted-resolution receipt (the follow-up CodeRabbit held out
  for, tried and reverted 2026-12-14)**: the family-wide resolution was
  implemented in-tree (wildcardCanonicalBinding admitting under JLS
  6.4.1 in-file shadowing discipline: single-type import, same-CU
  namesake, member-namesake guard, unique-candidate; cells flipped to
  admit; the e2e scenario flipped to emit) — and the full adapter-test
  surfaced FOUR pre-existing contract pins that the resolution
  violates: SpringDataDelegationLadderTest.inheritedQueryMemberType-
  ShadowsTheWildcardImport and .samePackageQueryAnnotationShadowsThe-
  WildcardImport (the CROSS-FILE inherited-member and same-package
  shadows — exactly the bindings a fragment-scoped engine cannot see,
  and the two pins exist BECAUSE the family declined wildcards over
  them), FrameworkEntrypointFactsTest.wildcardImportListenerIsSuppressed
  and .k53VetoedWildcardImportEmits (listener-lane decline pins).
  Flipping those pins would accept ADMIT-direction fabrications the
  charter names the primary bug class. The fold was REVERTED; the
  deferral + marker (75a85a1c) stands as the disposition, now with
  empirical receipts.
  **CodeRabbit round 2 folds**: (W) the wildcard residual's
  VALUE-side manifestation is NOT an abstention — a wildcard-bound
  @Path/@Consumes/@Produces is NOT error-typed when the framework is
  on the classpath, so a mirror-disarmed fallback that drops it mints
  the route at the WRONG path (a fabrication regression the diff
  introduced; pre-pilot simple-name extraction got it right). The
  route_values_wildcard_ambiguous marker (visibility-only, the #209
  javacRouteAbstention channel) makes it loud; the generated
  wildcard-ambiguity-visibility axis pins it per value row (RED
  receipt: exactly 5 marker-assertion failures pre-fix). (R) the
  registry rows also get an INDEPENDENT row-identity inventory
  (count+uniqueness cannot pin WHICH seventeen rows exist).
- Labels per item; docs land as ordinary commits alongside the items
  they document.
