# PLAN-262 — Route-lane REST annotation identity (Quarkus verbs + @Path value arms) + entry-surface declared coverage

Issue #262, carved from the #259 close-out (PR #260, RESOLUTION-259's
sibling-site ledger — this plan CLOSES the sibling-site entries that
document named). Branch: `issue-262-entry-surface`, based on origin/main
`af2993a9` (verified: `origin/main` IS an ancestor of HEAD;
`git rev-list --count HEAD..origin/main` = 0, 2026-12-13). Baseline
rule: `origin/main` explicitly, never the local stale `main` pointer.

CONFIDENCE: 0.90 pre-review. Every site in §0 was read in THIS tree
today (line numbers are this tree's). Residual risk: (a) the exact
assertion mechanics of route-fact cells (consumes/produces attribute
shape) will be settled by the first RED run against real fixtures;
(b) the FES inherited-mechanism probe in §4.2 is a CODE-READ probe, not
an empirical cell — recorded as such, with the empirical cell deferred
to the mechanism-lane follow-up the coverage doc links; (c) the
Consumes/Produces extension of the identity sweep (§1 R-group) is my
reading of the charter's "ALL the REST annotation-identity sites of
the route lane" — the plan-review loop rules on this scope call.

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
  the fabricated-value channel for K262b/K262d/K262f. GREEN must
  close it with a set-parameterized mirror identity (§1R M-group).
- **The route gates and VALUE arms run on UNMASKED blocks today**
  (round-1 review finding 2): `annotationOccurrences` masks comments
  and literals but NOT nested annotation arguments (TextLayer09:
  21-26), and the route arms pass raw `classAnnotationBlock()`/
  `annotationBlock()` — the #259 twins interpose
  `maskAnnotationArguments` before their canonical check (FIS:
  190-196, the K127h discipline), the route seam does not. A
  VALUE-nested `@Path` inside `@Wrap(...)` fires the class gate and
  the `:344` probe today. GREEN masks the three PRESENCE gates
  (§1R G-group); the VALUE-extraction residual is ledgered (§3) with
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
  behavior-neutral (owner computation has no side effects); §1I
  states each hoist.
- **No jakarta/javax.ws.rs canonical spelling for the route lane exists
  in src/main** (only `SPRING_ROUTE_ANNOTATION_TYPES`, State:202-209;
  `SUPPORTED_HTTP_METHODS` State:325-326 is the HTTP-method constant,
  not an annotation set). This PR mints
  `QUARKUS_REST_ANNOTATION_TYPES` the way #259 minted
  `CANONICAL_PATH_ANNOTATIONS`.
- **The injection-marker finding (issue comment, 2026-12-14)**:
  `hasInjectionAnnotation(String)` (TextLayer13:213-229) — simple-name
  `Inject`/`Autowired`/`Resource` with the #250 E-add-1 VALUE mask, no
  canonical identity, no ledger receipt (searched). Exactly FOUR
  production call sites (grep receipt): `InjectionMemberScanning:63`
  (field), `:150` (method), `FrameworkInjectionScanning:53`
  (constructor explicit-arm) and `:56` (per-constructor `annotated`).
  Owner availability is a REORDERING at all four sites (the §0
  bullet above; §1I).
- **Zero-edit protection for the marker helper**:
  `AnnotationMarkerPolicyTest` calls `hasInjectionAnnotation(String)`
  directly on raw blocks to pin the MASKER boundary (the unclosed-paren
  documented leak, #250 E-add-1). Signature-changing that helper breaks
  a legitimately-green test — therefore the canonical gate lands as a
  NEW sibling helper and the four call sites switch to it;
  `hasInjectionAnnotation` stays THE shared mask-policy primitive with
  its boundary cells intact (the #259 shape: canonical ADDED beside the
  mask chain, never substituted).
- **Fixture surface swept (zero-edit risk)**: every src/test file using
  `@Inject` carries a jakarta/javax/springframework spelling; every
  `@Autowired`/`@Resource` likewise; every `@Path(` in tests carries a
  ws.rs spelling (qualified or imported); the e2e resource trees all
  carry jakarta/javax imports; the `@interface Autowired {}` /
  `@interface Path {}` matches are classpath STUB declarations of the
  canonical packages (fixture-provided annotations), not lookalikes.
  The one raw-string exception is AnnotationMarkerPolicyTest (handled
  above). GREEN's full `make adapter-test` is the final arbiter.
- **Route cells' assertion mechanics** live in
  `JavaAnalysisAdapterTest` (route fixtures inline; symbols asserted at
  :164/:2817; qualified-spelling fixture at :3003); injection cells
  live in `FrameworkEntrypointFactsTest` (fact-level
  `/dependency_injection` assertions, the K121/K259 shape).

## 1. The GREEN change — one seam-wide policy per family

### 1R. Route lane: `QUARKUS_REST_ANNOTATION_TYPES` + two shared helpers

In `SourceMetadataScannerState`, beside `SPRING_ROUTE_ANNOTATION_TYPES`
(:202):

```java
// Canonical jakarta/javax.ws.rs identity for the REST route lane —
// the ONLY sets the Quarkus arm admits (#262, the K81 lookalike
// family, route edition; #259's seam-wide, never-per-arm discipline).
// Path + the verb family + the media pair (all the route lane's
// REST annotation-identity sites; the javac mirror stays authoritative
// for VALUES when armed).
static final Map<String, List<String>> QUARKUS_REST_ANNOTATION_TYPES = Map.of(
    "Path", List.of("jakarta.ws.rs.Path", "javax.ws.rs.Path"),
    "GET", List.of("jakarta.ws.rs.GET", "javax.ws.rs.GET"),
    "POST", List.of("jakarta.ws.rs.POST", "javax.ws.rs.POST"),
    "PUT", List.of("jakarta.ws.rs.PUT", "javax.ws.rs.PUT"),
    "PATCH", List.of("jakarta.ws.rs.PATCH", "javax.ws.rs.PATCH"),
    "DELETE", List.of("jakarta.ws.rs.DELETE", "javax.ws.rs.DELETE"),
    "HEAD", List.of("jakarta.ws.rs.HEAD", "javax.ws.rs.HEAD"),
    "OPTIONS", List.of("jakarta.ws.rs.OPTIONS", "javax.ws.rs.OPTIONS"),
    "Consumes", List.of("jakarta.ws.rs.Consumes", "javax.ws.rs.Consumes"),
    "Produces", List.of("jakarta.ws.rs.Produces", "javax.ws.rs.Produces"));
```

In `SourceMetadataScannerTextLayer04`, beside
`canonicalSpringAnnotationTypes` (:86): a `canonicalQuarkusRestTypes(
simpleName)` resolver — the literal sibling, one shared map.

Two shared route-seam helpers (placed in the route responsibility
layer, the FRS/TL16 seam — one policy, all sites):

1. `canonicalRestRouteAnnotation(file, owner, block, simpleName,
   headerScoped)` — admission/presence: guarded
   `canonicalAnnotationOccurrences` non-empty over the canonical set
   for `simpleName`. ONE call shape; every gate site passes its owner
   and scope form:
   - `frs:75` class gate: `owner = file.typeName()`, `headerScoped =
     true` (the #259 twin+K259d precedent: class-header occurrences).
   - `frs:344` method-level `@Path`: `owner = scanner.ownerTypeFor(
     file, method)` (the same owner the mirror lookup uses, FRS:176),
     `headerScoped = false` (method-annotation-block occurrences, the
     FES addMatchingMechanisms / K133 body form).
   - `routeAnnotations` verb gate (TL16): `owner` threaded from the
     FRS:180 call site (the method's `ownerTypeFor` value),
     `headerScoped = false`.
2. `canonicalRestValueOccurrences(file, owner, block, simpleName,
   headerScoped)` — VALUE extraction for the fallback arms: the guarded
   canonical occurrences (each occurrence carries its `arguments`
   text, TextLayer09:41-43), so a lookalike occurrence's arguments are
   never extracted. Callers: FRV:75 (class paths; header form, owner
   `file.typeName()`), FRS:276-278 (method paths; body form, owner
   `ownerTypeFor`), FRV mediaValues' two QUARKUS textual fallbacks
   (class block header form; method block body form). The
   literal-extraction semantics of the underlying helpers are
   preserved VERBATIM per-occurrence (round-1 review finding 3):
   `pathValues` keeps its all-or-nothing decline on non-literal
   values (TextLayer16:149-160); the media arms keep the
   per-occurrence union with skip-blank and raw non-literal fallback
   (TextLayer14:20-44) plus the `MediaType` constant map
   (TextLayer08:195-204) — `@Consumes(MediaType.APPLICATION_JSON)`
   keeps answering exactly as today.

**M-group (round-1 review finding 1) — canonical mirror identity for
the value arms.** `JavacFrameworkAnnotationValues.uniqueMirror` gains
a set-parameterized overload
`uniqueMirror(mirrors, simpleName, Set<String> canonicalSet)`: a
mirror is adopted only when its fully-qualified annotation name is in
the set (the value semantics otherwise identical — the mirror stays
AUTHORITATIVE for values once it is canonically the REST annotation;
a `demo.Path` mirror is not, and is no longer adopted). The QUARKUS
value arms — `pathValuesOutcome` (FRS:274-276, FRV:70-72) and the two
media `valuesOutcome` arms (FRV:171-174) — pass the
`QUARKUS_REST_ANNOTATION_TYPES` entry for their name; the SPRING arms
(FRS:282-284, FRV:79-91, already canonical=true) are re-pointed at
their sets with behavior-identity (the existing Spring-hardcoded
filter at JavacFrameworkAnnotationValues:344-346 generalizes into the
overload; no Spring behavior change). Verified behavior-neutral for
existing green cells: unresolved jakarta/javax mirrors are value-less
so `mirrorCovers` already failed for them (fallback governs, unchanged);
stubbed lanes answer from canonical mirrors (unchanged); only the
lookalike-mirror adoption changes, and it is the fabrication channel
this PR exists to close.

**G-group (round-1 review finding 2) — the K127h mask at the three
PRESENCE gates.** `frs:75` (class gate) and `frs:344` (method
`quarkusExplicitPath`) receive `maskAnnotationArguments(<raw block>)`
— the exact #259 twin discipline (the mask is ADDED, the canonical
check runs over the masked block, so a `@Wrap(@Path("/unused"))`
VALUE occurrence no longer fires the gate); the verb gate
(FRS:180 → `routeAnnotations`) receives the masked method block the
same way. Symbol rendering is DELIBERATELY NOT masked —
`routeSymbols` keeps the RAW blocks so existing symbol assertions
(`@Path("/transfers")` at JavaAnalysisAdapterTest:164) stay green
zero-edit (zero-edit discipline overrides the FES masked-symbol
contract here; the divergence is a one-line boundary note in
RESOLUTION-262). The VALUE-extraction arms cannot take the mask
(arguments would blank) — that residual is ledgered in §3 with the
K262q loud PIN cell.

`routeSymbols`' QUARKUS arms (TL16:174-181) switch to the canonical
occurrences' sources for `Path`/`Consumes`/`Produces`/the admitted verb
(owner threaded from the FRS:387 call site: class `file.typeName()`
header form, method `ownerTypeFor` body form) — the SPRING arms are
already canonical (`addCanonicalSymbols`), untouched.

Facade threading (signatures that gain an owner parameter, all
single-caller): `scanner.routeAnnotations(...)` →
`routeAnnotations(file, owner, block, framework)`;
`scanner.routeSymbols(...)` gains the method owner; the
`RouteAnnotationRequest`/`RouteMethodRequest` records gain the computed
owner field (PMD ExcessiveParameterList: grouped in the record, the
existing pattern at FRS:19-28). `fixedHttpMethod`, `httpMethods`,
`intersectHttpMethods` untouched (derived from the admitted name).

**Mirror VALUES authority statement (revised per finding 1):** the
mirror arms keep values authority, now with canonical SET identity
(the M-group). The canonical policy applies to gates, fallback
identity, and mirror identity alike — "mirror untouched" was the
round-1 draft's error; the only mirror change is WHICH mirror is
adopted, never what it answers.

### 1I. Injection markers: one helper, four call sites (the comment-finding cell)

In `SourceMetadataScannerState`, a dedicated map (reuse of literals,
not of `SPRING_BEAN_ANNOTATION_TYPES` — a different seam's policy
object must not be forked by reference):

```java
// #262 (issue comment): canonical identity for the injection markers —
// the natural sets. The mask policy (E-add-1) stays in
// hasInjectionAnnotation; this set is the IDENTITY layer added beside it.
static final Map<String, List<String>> INJECTION_MARKER_ANNOTATION_TYPES = Map.of(
    "Inject", List.of("jakarta.inject.Inject", "javax.inject.Inject"),
    "Autowired", List.of(
        "org.springframework.beans.factory.annotation.Autowired"),
    "Resource", List.of("jakarta.annotation.Resource", "javax.annotation.Resource"));
```

One shared helper, TL13, beside the unchanged mask primitive:

```java
/** True when the (masked) block declares a REAL @Inject/@Autowired/@Resource
 *  that binds canonically for {@code owner}'s scope (the #259 discipline:
 *  the E-add-1 mask stays load-bearing — the canonical check is ADDED). */
static boolean canonicalInjectionAnnotationDeclared(
    SourceFile file, String owner, String block) { ... }
```

Body: first the shared mask primitive (`hasInjectionAnnotation(block)`
— keeps the K120/E-add-1 semantics and its documented leak pin
load-bearing), then, per marker name, the guarded
`canonicalAnnotationOccurrences(file, owner, maskedBlock, name, set,
false)` (all four sites are member/body occurrences — field, method,
constructor blocks — the K133 body-scoped form; the member-namesake
guard applies, the JDK-4901280 header form does not arise in this
seam).

The FOUR call sites (IMS:63, IMS:150, FIS:53, FIS:56) switch to the
helper; the owner hoists (finding 4, all behavior-neutral — the owner
computations have no side effects and no ordering coupling):
- field (IMS:63): hoist `owner = scanner.typeContaining(file,
  matcher.start())` (today at :110) before the canonical helper call;
- method (IMS:150): hoist the `ownerTypeFor(file, method)`
  normalization (today at :163);
- constructor explicit-arm (FIS:52-53): the `anyMatch` becomes
  per-item with `typeContaining(file, item.start())`
  (PMD note: the lambda hoist is behavior-identical; if PMD requires
  helper placement, keep behavior identical and document the
  placement in the commit message, per AGENTS);
- per-constructor `annotated` (FIS:56): hoist the owner from :64.

No fifth call site exists (grep receipt).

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
| 2 | Same-package lookalike, no import (`demo.Path`/`demo.Inject`/`demo.GET`) | the lookalike | DECLINE — K262a (class), K262b (method), K262c (verb), K262j (Inject), K262o (Autowired) |  |
| 3 | Same-CU/nested lookalike (member `@interface Path` in the OWNER's own body), WITH canonical import, method-block occurrence | the MEMBER (shadows the import in the enclosing body, JLS 6.4.1/6.3; K133) | DECLINE at method blocks — K262f | DECLINE — K262k |
| 4 | Canonical single-type import, no namesake | the canonical type | ADMIT — K262g (javax spellings), K262l/K262n/K262pResource (markers) |  |
| 5 | Canonical import + member namesake, CLASS-HEADER occurrence (namesake's enclosing = the admitted type itself) | the IMPORT (JDK-4901280: body scope does not cover the own header; headerScoped=true) | ADMIT — K262h | n/a (no header sites in the injection seam) |
| 5b | Canonical import + member namesake in a SIBLING top-level type (class-header occurrence at another type's header) | the IMPORT (sibling body out of scope, z23c10) | ADMIT — K262i | n/a (same-file sibling is in scope for a BODY occurrence's owner chain only if it encloses — a sibling never does; covered structurally by the shared guard) |
| 6 | Qualified spelling (`@jakarta.ws.rs.Path(...)`, `@jakarta.inject.Inject(...)`) | the named type | ADMIT, mixed-occurrence value cell K262e | ADMIT — K262m |
| 7 | Method-local namesake + import | the import (locals out of scope at headers/blocks, K90) | covered by the guard's own family receipt — no cell | same |
| 8 | Whitespace-qualified spelling (`@jakarta . ws . rs . Path`) | the named type | NO occurrence at all (TextLayer09:26 regex is tight) — DECLINE; §3 residual | same |
| 9 | VALUE-nested occurrence (`@Wrap(@Path("/x"))` with canonical import) at a PRESENCE gate | the nested annotation is `@Wrap`'s VALUE, never a binding of `Path` | DECLINE after the G-group mask (the K127h discipline, #259) — cell K262r | outside this seam (injection gates already mask, E-add-1) |
| 10 | VALUE-nested occurrence in a VALUE-extraction arm (mirror disarmed, fallback armed) | as above | ADMIT-direction residual (raw arguments required for extraction; `AnnotationOccurrence` carries no positions) — loud PIN cell K262q, ledgered §3, follow-up issue |  |
| 11 | Lookalike mirror on the javac index (M-group) | javac binds the lookalike type | DECLINE after the set-parameterized `uniqueMirror` (a `demo.Path` mirror is never adopted; a canonical REST mirror stays VALUES-authoritative) — closed jointly with rows 2/3 by K262b/d/f | n/a (the injection seam's mirrors are qualifier-correlated, #197) |

Pairwise interactions probed: lookalike × gate-vs-value site (K262a vs
K262b), lookalike × verb family (K262c), lookalike × media values
(K262d), lookalike × qualified-in-one-block (K262e), namesake × import
× header-vs-body scope form (K262f/h — the two scope forms of THE
guard at the two route site forms), marker axis Inject/Autowired/
Resource (j/k/l/n/o + the Resource PIN), site form × shadow
(member-namesake at a method block for route AND injection — f/k).

### 2.1 Cells (all NEW; route cells in JavaAnalysisAdapterTest,
injection cells in FrameworkEntrypointFactsTest — the K121/K127h
assertion shape; ZERO edits to existing tests; route cells on the
QUARKUS arm unless noted)

- **K262a (RED)** class-gate lookalike: `demo/Path.java` lookalike,
  class `@Path("/x")` (no ws.rs import) + `@GET` method → 0 routes
  (RED: one GET route mints today through the `:75` gate → the
  `:118-122` selection → `routesForMethod:180`'s verb arm →
  `routeVariants:374-393`; closes under GREEN via the class gate AND
  the `methodPathsAllowed` end-gate at `:356`, `request.quarkusClassPath()`
  false).
- **K262b (RED)** method-values lookalike: class
  `@jakarta.ws.rs.Path("/r")` (real, imported), method lookalike
  `@Path("/m")` (no import) + real `@GET` → route path is `/r`, NOT
  `/r/m` (RED today through BOTH channels: the lookalike yields a
  value-bearing MIRROR that `uniqueMirror(..., false)` adopts at
  FRS:274-278, and the textual fallback independently extracts `/m`
  when the mirror is disarmed; GREEN closes both — M-group +
  canonical fallback).
- **K262c (RED)** verb lookalike: `demo/GET.java` lookalike, real
  class `@Path` import, method `@GET` (lookalike) only → 0 routes
  (RED: the verb gate admits today).
- **K262d (RED)** media lookalike: real route (imported
  `@Path`/`@GET`), method block lookalike `@Consumes("text/csv")` →
  consumes attributes carry no fabricated media value (RED today
  through the same dual channel — lookalike mirror adoption at
  FRV:171-174 and the `mediaValues` fallback; GREEN closes both, and
  the real `@Consumes(MediaType.APPLICATION_JSON)` positive shape in
  the same fixture keeps answering, pinning the finding-3 semantics).
- **K262e (RED)** mixed-occurrence class paths: class header carries
  qualified real `@jakarta.ws.rs.Path("/a")` AND lookalike
  `@Path("/b")` → class paths `["/a"]` only (RED: `["/a","/b"]`
  today; pins that VALUE extraction filters per-occurrence, not just
  gate presence).
- **K262f (RED)** member-namesake shadows the import at the METHOD
  block (route, row 3): class imports `jakarta.ws.rs.Path`, declares
  member `@interface Path`, method `@Path("/m") @GET` → method path
  declines → route path is the class path (RED today: the in-file
  namesake resolves on the javac index too, so the mirror channel
  AND the fallback both yield `/m`; GREEN closes both).
- **K262g (PIN)** javax spellings: `import javax.ws.rs.Path;`
  `javax.ws.rs.GET` → routes as today (pins the javax half of every
  set; the route lane has no javax control today).
- **K262h (PIN)** self-member namesake at the CLASS header (row 5,
  JDK-4901280): class imports `jakarta.ws.rs.Path`, declares member
  `@interface Path`, header `@Path("/x")` → class gate ADMITS (pins
  headerScoped=true at THIS seam's class gate — the K259d analog).
- **K262i (PIN)** sibling-top-level namesake (row 5b, z23c10): two
  top-level types in one CU; the sibling declares the namesake; the
  admitted type's header `@Path` → ADMIT (pins the header guard's
  proper-ancestor boundary at this seam).
- **K262j (RED)** injection lookalike (the issue comment's cell):
  `demo/Inject.java` lookalike, canonical `@ApplicationScoped` bean,
  field `@Inject H h;` → 0 injection facts (RED: 1 mints today).
- **K262k (RED)** injection member-namesake shadow (row 3): bean
  imports `jakarta.inject.Inject`, declares member
  `@interface Inject`, field `@Inject H h;` → 0 facts (RED: 1 today).
- **K262l (PIN)** `javax.inject.Inject` spelling on a bean → facts as
  today (pins the javax half of the Inject set).
- **K262m (PIN)** qualified `@jakarta.inject.Inject` (no import) →
  facts as today (K259f analog).
- **K262n (PIN)** Spring `@Autowired` with the canonical
  `org.springframework...Autowired` import → facts as today (positive
  control; protects against set-typos in the Autowired entry).
- **K262o (RED)** Spring `@Autowired` lookalike (`demo` @interface) on
  an admitted Spring component → 0 facts (RED: mints today; the
  Autowired-set decline direction).
- **K262p (PIN)** `javax.annotation.Resource` on a Spring bean →
  facts as today (the Resource set; javax half has no in-seam control
  today).
- **K262q (PIN-residual, row 10)** the VALUE-extraction leak pin:
  real class `@jakarta.ws.rs.Path("/a")` (direct, imported) AND
  `@Wrap(@Path("/b"))` in the same header (canonical import in force)
  → class paths are `["/a", "/b"]` today AND after GREEN (the
  extraction needs raw arguments; `AnnotationOccurrence` carries no
  positions — the masked-block alignment redesign is the follow-up
  issue). Asserting the leak PRESENT makes the residual loud: if
  extraction ever learns to skip nested values, this cell fails and
  forces the ledger update (the AnnotationMarkerPolicyTest fail-open
  pin precedent). Gate-side twin is K262r.
- **K262r (RED, row 9)** the G-group gate mask: `@Wrap(@Path("/x"))`
  VALUE at the CLASS gate (no direct `@Path`), `@GET` method → 0
  routes (RED: the raw-occurrence class gate arms today; GREEN
  masks the gate and the route dies). Companion shapes in the same
  cell: a method block whose `@Path("/m")` occurrence is only a
  nested VALUE (`@Wrap(@Path("/m"))`) on a real-rooted class → route
  path is the bare class path, not `/r/m`; and `@Wrap(@GET)` on a
  rootless method leaves 0 routes (the verb gate masked).

Track 2 pin-the-miss cells (green before AND after; boundary-pinning,
§4):

- **K262m1 (PIN-miss)** Quarkus inherited handler: `Base` (own
  `@Path("/base")` + `@GET` handler) + `Sub @Path("/sub") extends
  Base` → ONLY `Base`'s own routes exist; `Sub` mounts no inherited
  handler routes — asserted WITH the boundary comment + issue link
  (FKLPATH-style pin; §4.1).
- **K262m2 (PIN-miss)** Spring inherited handler: `Base` is itself
  `@RestController` with its own `@GetMapping("/base")` handler;
  `Sub` is `@RestController @RequestMapping("/sub") extends Base` →
  `Base`'s own route IS emitted (the pin's positive half — the split
  is real, not vacuous), and `Sub` mounts NO inherited handler routes
  (the `:116-121` own-methods filter; the pin's negative half with
  the boundary comment + issue link).
- **K262m3 (PIN-miss)** nested-resource route miss: top-level class
  declares a nested `static` resource class with `@Path` + `@GET` → 0
  routes for the nested type (pins the `:118-120` nested half of the
  same filter; cross-references the existing inline pin at
  JavaAnalysisAdapterTest:2828, which asserts the same absence
  without the boundary comment — this cell adds the declared-coverage
  link, it does not duplicate coverage).

RED commit = K262a/b/c/d/e/f/r + j/k/o (+ all PIN cells present, green
pre-change; K262q asserts the leak and is green before AND after);
the RED run is the empirical probe of every RED claim
(targeted `-Dtest` first, full gates at GREEN). The pin-the-miss cells
K262m1-3 land with the Track 2 documentation commit (they pin today's
behavior and stay green throughout).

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

## 4. Track 2 — the declared-coverage document

### 4.1 The deliverable

`docs/entry-surface-coverage.md`: one row per entry-surface class the
adapter models, each with DIRECTION-OF-FAILURE (fabrication vs
false-silence), coverage status, and residual receipts:

1. **HTTP routes, Spring** — identity canonical (State:202-209 +
   canonicalSpringAnnotation gates; #259-era). Coverage:
   top-level type's OWN methods only (`:118-120`) — inherited
   handlers and nested-type handlers MISSED (false-silence;
   K262m2/m3 pins; follow-up candidate). Anonymous members declined
   by design (FV11, binary-owner-unnameable receipt). Values:
   javac-mirror-authoritative, fallback canonical since #246-era
   Spring maps.
2. **HTTP routes, Quarkus** — identity canonical AFTER this PR
   (Track 1). Coverage: same `:118-120` boundary (K262m1 pin;
   inherited handler miss = the issue's headline false-silence
   entry), same FV11 design decline. Values: mirror-authoritative;
   fallback identity canonical after this PR.
3. **Mechanism entrypoints** (FES registry: ConsumeEvent, Scheduled,
   Observes, Quartz and listener mechanisms as the registry holds
   them) — identity canonical per `AnnotationMechanism.canonicalNames`
   (+ the #246-B guarded path where owner is in hand — CR-1/#248 T1's
   single-type-import window receipt). Inheritance: @Observes has the
   per-signature inherited witness channel
   (`InheritedObserverScanning`, the #238/K144 receipts);
   ConsumeEvent/Scheduled pass EMPTY witness maps (FES:199-200/:217) —
   CODE-READ probe: a base-declared @ConsumeEvent/@Scheduled method is
   scanned in the base's own file under the base's own gate; a
   non-bean base with a bean subclass is NOT covered — recorded as a
   declared false-silence residual with the empirical cell deferred to
   the mechanism-lane follow-up.
4. **Main methods** (`FrameworkMainMethodScanning`) — enumerated with
   its gates; no identity exposure (no framework annotation).
5. **The shared canonical-family residuals** (§3) one row each, both
   directions marked.

The document states the consumer contract at the top: every
entry-surface class is either COVERED (a seam + a cell), or DECLARED
(name, direction, boundary sentence, issue link) — the
"incomplete scans must be visible" rule applied to surface coverage.

### 4.2 The pin-the-miss cells

K262m1/m2/m3 (above) — green pins with boundary comments + issue
links, so the declared misses FAIL loudly if ever "fixed" silently
(the doc and the cells move together).

### 4.3 The FLPATH-5124 dependency call

Track 1's guard reuse does NOT depend on FLPATH-5124 (same-file guard
is merged); Track 2's shadow matrix row (cross-file inherited
namesake) is exactly FLPATH-5124's recorded residual scope — the
coverage doc's row links the issue and does not duplicate its matrix.
No sequencing block: Track 2 DECLARES (does not fix) that residual.

## 5. TDD protocol and gates

- **PLAN_262_01**: this plan (documentation-only commit).
- **Plan review**: fresh adversarial subagent (CodeRabbit-style,
  Engram-grounded), full fact-check of every §0 row and every cell
  against the tree; loop fresh reviewers until zero addressable
  findings and confidence >90%, else escalate.
- **COVER_262_01**: Track 2 first (documentation-only + the three
  pin-the-miss cells, which must be green on the UNCHANGED tree —
  their RED would mean a miss pin is wrong): the coverage doc, the
  cells, receipts in the commit message.
- **RED_262_01**: the Track 1 cells (a/b/c/d/e/f/r/j/k/o MUST fail,
  receipt; g/h/i/l/m/n/p + K262q + all controls MUST pass). Cells-only,
  zero production edits.
- **GREEN_262_01**: the §1 change only. Gates AFTER (heavy-slot
  protocol — wait helper FIRST, claim within 2 minutes, lane in the
  foreground of that shell for its whole lifetime): `make
  adapter-test` (zero failures), `make java-lint` (zero findings,
  digest-pinned Temurin 17).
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
- Labels per item; docs land as ordinary commits alongside the items
  they document.
