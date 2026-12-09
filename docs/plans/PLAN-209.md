# PLAN-209 — Javac-authority extraction, slice 3: values-seam completion — mirror-answer on conflicts + route-values authority

Issue: project-lightpath/java-analysis-adapter#209. Parent umbrella: #197
(slice 1 = PR #200 qualifier seam; slice 2 = PR #208 values seam —
this plan consolidates PLAN-202 §5-R2 and §5-R3, and the RESOLUTION-197/202
INFO deferrals).

## 1. Scoping decision

**This PR (a) makes the values-seam CONFLICT answer from the covering
mirror where the mirror can provably yield a value (PLAN-202 §5-R3),
(b) gives the route callers values authority with a per-value-kind
disposition and the Route evidence channel (PLAN-202 §5-R2), and (c)
closes the two INFO deferral riders.** The fail-close of slice 2 stays
as the boundary for unprovable cases; nothing outside the values seam
and its route callers changes.

Out of scope (unchanged): TextLayer hierarchy, JavacMemberCorrelation,
injection type shapes, bounded-model matching disjuncts,
JavacAnnotationAccess, advisory lane, escape-spelling route DISCOVERY
(PLAN-202 §5-R2(a) — no wrong route fact exists through that channel
today).

## 2. What changes (measured, §9 spike 1)

Slice 2 defined the CONFLICT as: unique, value-bearing covering mirror
present while the textual occurrence set cannot denote it (count-parity
failure, or the condition presence-gate). Today the conflict fails
closed to `[]` — losing the TRUE value the mirror holds (`prod`,
`@ConditionalOnProperty(name="real")`, `/real`). The spike proves the
recovery is real and bounded: a crude mirror-answer on every conflict
arm changes exactly 10 cells in the corpus (the two migration pins and
8 of the 11 slice-2 cells; §4), everything else byte-identical —
non-conflict declines (flag-off, plain spellings, D3) are untouched
because the conflict precondition never fires there.

**Mirror-answer semantics (the §5-R3 recovery):** when the conflict
mirror can PROVABLY yield the answer — unique, covering,
**value-bearing**, render usable (and, for Quarkus literal path
values, literals present) — the seam returns the
mirror's rendered answer through exactly the code path a clean
(count-parity-satisfying) site uses. The trust argument is symmetry: a
mirror-answered conflict site passes the same uniqueness check, the
same render, and the same usability guard as a plain mirror site; the
conflict disqualified the TEXTUAL set, which is not consulted.
**Value-bearing is part of provability on EVERY conflict arm (plan
review round 2, finding 1):** an empty render is vacuously usable
(`renderIsUsable("")` is true), so render usability alone cannot
detect the value-less mirror (an unresolved annotation type — javac
dropped the element values); without the value-bearing requirement
the presence-gate arm (and the count-parity arm over a BLANK textual
set, where `mirrorCovers` is vacuous) would mirror-answer
`@CanonicalName` with silently dropped values, where the clean
equivalent declines through D3. Cost, accepted: an escape-spelled
BARE marker annotation (legitimately no arguments, resolved type) has
an empty values map and now fail-closes with evidence instead of
answering `@Name` — the safe direction. The consumer treats a provable
answer as a normal mirror answer: no `values_*` abstention, no
values-side certainty cap. The fail-close of slice 2 (empty +
`profile_mirror_unattributed`/`condition_mirror_unattributed` evidence +
UNRESOLVED caps on both lanes) remains for the UNPROVABLE conflict:
mirror present, covering, but value-less, or the render is unusable
(the #48/#85-1 decoded-quote guard), or the value cannot be extracted
— javac asserted a value we cannot read, so the site abstains.

**Condition-set controller (the CR-1 preservation, §9 spike 1 finding):**
a mirror-ANSWERED conflict must still count as "conflict present" for
the PR #208 CR-1 dominance rule. The spike showed the failure mode
naively dropping the flag: an earlier ordinary decline (D4) plus a
later mirror-answered conflict made the whole set decline textually and
RESTORED the fabricated union. The controller therefore classifies each
name as {clean, ordinary-decline, conflict} where a conflict carries
its provability:

- unprovable conflict on ANY name → fail-close the whole set (slice 2);
- conflict (any provability) + ordinary decline on another name →
  fail-close the whole set (CR-1 dominance preserved; cell 11 stays
  green unchanged);
- conflicts, all provable, no ordinary decline → the set answers from
  the mirrors (conflicted names mirror-answered, clean names normal);
- no conflict + ordinary decline → the whole set declines to the
  textual re-guess (slice 2, unchanged);
- no conflict, no decline → mirror set (unchanged).

## 3. Design (RED targets)

### 3.1 Seam: `JavacFrameworkAnnotationValues`

- `arguments(...)`: on the count-parity conflict arm (unique covering
  mirror present), attempt the answer; value-bearing mirror + usable
  render → return the mirror's arguments as a normal answer
  (`mirrorUnattributed` false); otherwise (value-less mirror — the
  vacuous-`mirrorCovers` shapes included — or unusable render) → the
  conflict outcome (fail-close flag) exactly as today.
- `conditionName(...)`: same treatment on BOTH conflict arms (the
  presence-gate arm and the count-parity arm), with the same
  value-bearing provability requirement (round 2, finding 1 — the
  presence-gate arm's `mirrorCovers` is vacuous, so value-bearing is
  the only D3 guard there); a provable conflict
  returns the mirror-rendered evidence string marked CONFLICT-ANSWERED
  (a new `ConditionName` state distinct from clean, so the §2 controller
  can apply the CR-1 dominance); an unprovable conflict returns the
  conflict state as today.
- `conditionAnnotationsOutcome(...)`: the controller reorders per §2
  (conflict presence dominates ordinary declines; provable-only
  conflict sets answer).
- `pathValues(...)`: on the count-parity conflict arm, attempt
  value-bearing check + render + literals; all pass → answer;
  otherwise decline (the caller's textual re-guess continues, now
  MARKED per §3.2 — for the QUARKUS kind, literals-absent is
  UNPROVABLE: javac asserted a path value we cannot read as literals,
  so the conflict outcome carries the flag). For the SPRING
  `mappingPaths` kind the taxonomy differs (round 2, finding 2): a
  non-literal explicit value (`${base}`) is a PROVABLE F8 empty answer
  (the mirror asserts the attribute exists with no literals —
  `Optional.of(List.of())`), dropping per §5-R1a with NO evidence,
  exactly as the clean site and exactly as the textual F8 guard
  (`SourceMetadataScannerTextLayer18` empties the union on the same
  shape); only render-unusable and value-less mirrors are unprovable
  there.
- New outcome exposure for the route callers (§3.2):
  `argumentsOutcome(...)` (package-private; the existing private
  `arguments` outcome), `pathValuesOutcome(...)` returning
  `(Optional<List<String>> value, boolean unattributed)`, and
  `mappingPaths`/`requestMappingHttpMethods`/`mediaValues`/
  `values`/`hasExplicitMappingPath` keep their signatures, delegating
  (byte-identical for existing callers) — the route scanner calls the
  outcome variants directly where it needs the flag.

### 3.2 Route-values authority (PLAN-202 §5-R2)

Per-value-kind geometry (measured in PLAN-202 §9 and derived here):

- **Provable conflict on ANY route value kind → mirror-answer.** The
  fabricated textual union (`/inner` as a class-path variant) never
  enters; the route variants are built from the mirror's true values.
  No DECLINE-driven route drop occurs on this arm (§5-R1a qualifies
  the one way facts can still vanish: the mirror's own EMPTY answer
  flowing into the pre-existing F8/gate/intersection semantics —
  behavior identical to a clean site, enumerated there).
- **Unprovable conflict on ANY route value kind → the textual re-guess
  keeps firing (documented residual per value kind), and the affected
  route facts carry the decline's evidence** (the visibility channel):
  the textual union is known-contaminated (the count parity disproved
  the occurrence set) but javac's value is unreadable, so the fact
  keeps today's answer MARKED as unattributed rather than silently
  dropping variants (AGENTS: a silently skipped input is the defect;
  the drop-safe paths/http-methods alternative is recorded in §5-R1
  with why it was not chosen).

The visibility channel (the issue's precondition):

- `SourceMetadataScannerState.Route` gains a
  `JavacAbstentionEvidence valuesAbstention` field (normalized NONE on
  null, the `BeanCandidate` pattern). Single production construction
  site (`routeVariants`).
- `JavacAbstentionEvidence` gains `routeAttributes()` under the
  `javacRouteAbstention*` keys (the `keyedAttributes` shape); the
  contract javadoc is amended: the `route_*` family is VISIBILITY-ONLY
  (the #62 channel) — it marks a route fact whose textual values
  survived an unprovable conflict and never changes certainty, status,
  limitation, or ID. The fail-closed families remain exactly
  `qualifier_*` and `values_*`.
- Code: `route_values_mirror_unattributed`; member identity:
  class-block conflicts keep the TYPE identity, method-block conflicts
  are `owner#method(arity)` — with the owner derived from the SAME
  `ownerTypeFor(file, method)` value the mirror lookup used (plan
  review round 3, finding 2 — do not copy the bean-side
  `site.file().typeName()` spelling literally; for routes the two
  coincide by construction because the routesForFile filter restricts
  to the first top-level type's methods, but deriving from the lookup
  owner keeps them from ever drifting).
  **Merge policy (plan review round 2, finding 3):** one route can
  accumulate unprovable conflicts from several kinds and blocks at
  once (class paths, class http-methods, method paths, method
  http-methods, consumes/produces, headers, params — each with
  class-block and method-block arms). The single `valuesAbstention`
  field keeps the FIRST-present evidence in a fixed evaluation order —
  class-block before method-block, and WITHIN a block the actual call
  order of `routesForAnnotation` governs (plan review round 5, finding
  3: the method block computes http-methods before paths,
  `FrameworkRouteScanning.java:227-236`; the class block computes
  paths before http-methods — the code's call order is the rule, not
  the kind ranking) —
  and the drop of subsequent evidence is documented (the
  `producerQualifiers` first-present precedent; the code and the
  per-block identity carry the discrimination a consumer needs, and
  per-kind fields would grow `Route` by seven components for a
  visibility-only channel).
- `FrameworkRouteScanning`: class-level questions (`classPaths`,
  `classHttpMethods`) compute their outcome once in `routesForFile`;
  method-level questions (`methodPaths`, `methodHttpMethods`,
  `mediaValues`, headers, params) compute theirs in
  `routesForAnnotation`; an unattributed outcome attaches the evidence
  to every Route built from that block (class-block evidence reaches
  all the class's method routes; method-block evidence reaches that
  method's routes). The request records
  (`RouteMethodRequest`/`RouteAnnotationRequest`/`RouteVariantsRequest`)
  thread the evidence; `hasExplicitMappingPath` keeps its gate role
  (its outcome — the `argumentsOutcome` value it already delegates
  through — feeds `methodPathsAllowed` unchanged: a
  provable conflict mirror-answers the gate; an unprovable one keeps
  the textual gate, no new drop).
- `BoundedFrameworkModelRouteFacts.routeFacts`: the fixed evidence
  attribute map becomes a merge that adds
  `route.valuesAbstention().routeAttributes()`. The route certainty
  ladder is untouched (visibility-only family).

### 3.3 Bean side: no caller change

`FrameworkBeanScanning.beanValues`/`producerValues` are UNCHANGED: a
provable conflict now arrives as a normal mirror answer
(`mirrorUnattributed` false, value present), an unprovable one as
today's fail-close. The `BlockValues`/`valuesAbstention` plumbing, the
injection-lane and proxy-lane UNRESOLVED caps, and the
`values decline` limitation text remain exactly the slice-2 behavior
for unprovable conflicts. The `BeanCandidate` record is untouched.

### 3.4 Riders (INFO deferrals from RESOLUTION-197/202)

- **Parameter-index granularity.** `FrameworkInjectionScanning
  .injectionParameters` currently keeps the FIRST per-parameter decline
  under the member-level identity `owner#name(arity)` — two declined
  parameters of one member are indistinguishable, and a single-member
  decline cannot say WHICH parameter. The aggregation collects EVERY
  declined parameter index and appends it to the identity:
  `owner#name(arity)[i1,i2,...]` (ascending; a single index renders
  `[0]`). Member-level declines (constructor/field/method sites) keep
  the plain spelling — one site per member, nothing to index.
- **Containment matcher.** The decline-authority test helpers
  (`JavacQualifierDeclineAuthorityTest.facts`,
  `JavacValuesDeclineAuthorityTest.facts`) filter facts by
  `caller().contains(owner) || callee().contains(owner)` —
  `demo.Consumer` also matches `demo.Consumer2`. The fix is
  owner-EXACT anchored matching against the real fact shapes (plan
  review round 4, finding 1 — literal `equals` matches nothing: the
  injection caller is `prefix + ":injection:" + owner + "#" + member`
  and the callee is `owner + "#<init>"` / `owner + "#" + method`):
  `callee().startsWith(owner + "#")` for the candidate side, and
  `caller().contains(":" + owner + "#")` for the injection-owner side
  — both anchored (the `#` terminator makes `demo.Consumer2#` fail
  `demo.Consumer#`, the `:` anchor blocks prefix-collisions), fixing
  the partial-name matching without breaking any of the 12 call sites.
  (Both test classes' helpers get the same fix; both are sanctioned
  here.)

### 3.5 Flag semantics

Mirror-answer fires only on the conflict, which requires a unique
mirror — flag-off (`flpath.java.symbolindex=false`) never has mirrors,
declines through D2, and keeps the textual re-guess: byte-identical,
pinned by the unchanged flag-off goldens (cell 2, the migration pins'
flag-off arms). Non-conflict flag-on sites are equally unchanged
(§9 spike 1: cells 2, 7, 10 green under the crude probe).

## 4. Pin disposition (sanctioned test edits, enumerated)

The §9 spike-1 crude run IS the enumeration boundary: the crude probe
failed 10 existing cells, and the §2 controller design returns one of
them (values cell 11) to green — the EXPECTED RED failure set is
therefore the spike's 10 MINUS cell 11 = 9 existing cells (the two
migration pins and values cells 1, 3, 4, 5, 6, 8, 9 — plan review
round 5, finding 2), each a deliberate mirror-answer delta:

1. `JavacFrameworkAnnotationMigrationTest
     .nestedSameSimpleNameAnnotationArgumentFallsBackOnValues` — flag-on
   expectation moves from `[]` + `profileAbstention` to `["prod"]` (the
   TRUE value; the fabricated `inner` never enters) with NO abstention;
   flag-off golden `["inner","prod"]` UNCHANGED (opt-out golden #66).
2. `JavacFrameworkAnnotationMigrationTest
     .nestedArgumentsFallBackOnConditionsAndPaths` — conditions arm
   moves to `["@ConditionalOnProperty(name=\"real\")"]` with no
   abstention; the PATHS arm's flag-parity assertion is REPLACED by
   flag-on `["/real"]` (the mirror answer; `/inner` dropped) with the
   flag-off golden `["/inner","/real"]` UNCHANGED.
3. `JavacValuesDeclineAuthorityTest` cells 1, 3, 4, 5, 6, 8, 9 — the
   provable-conflict cells move from fail-closed to mirror-answered:
   values recovered (`prod`, the real condition string, merged
   `[conf, prod]`), NO `values_*` abstention, certainty pinned at the
   MEASURED grade (§9 spike 1: the escape cell stays UNRESOLVED via
   the co-firing qualifier decline; the proxy-lane cell's UNRESOLVED is
   carried by the §5-R5 mechanism — `profileSelectionUnknown`'s
   `rows.isEmpty()` arm on the fixture's absent binding rows — pinned
   with that disjunct NAMED, not relied on as accident; the
   nested-profile cell's grade with an active binding row is measured
   in RED — if the ladder reaches DEFINITE on the TRUE value, that is
   the recovered-fact outcome this slice exists for, pinned as such).
4. `JavacQualifierDeclineAuthorityTest` — the parameter-site identity
   pin (two assertions, `demo.EscapedParam#EscapedParam(1)`) moves to
   the indexed spelling `demo.EscapedParam#EscapedParam(1)[0]`; the
   `facts()` helper anchored-match fix (§3.4) keeps every call site
   matching (the owner segment is anchored by `:`/`#` in both arms;
   RED confirms — expected: none break, the anchors match the real
   `prefix:injection:owner#member(type)` caller and `owner#member`
   callee shapes).
5. `JavacValuesDeclineAuthorityTest.facts()` — same anchored-match
   fix.

Unchanged by construction: values cells 2 (flag-off), 7 (plain
control), 10 (D3 boundary), 11 (the CR-1 mixed set — the §2 controller
keeps it fail-closed); `JavacResolverAccuracyTest` and the frozen
record; all e2e scenarios. The e2e justification covers ALL shape
families the change toggles — nested-wrapper, escape-spelled, and
whitespace-spelled (`@ Profile`, the PLAN-202 §5-R1a family) values
shapes — each verified by corpus search to exist only in the two
unit-test classes above; the R1a family's answer flip (slice-2
fail-closed `[]` + evidence → recovered value, no evidence) has no
dedicated pin anywhere but is covered transitively by the escape cells
(the same count-0 conflict arm) and by new cell 2's escape assertions.
`make e2e-test` runs during RED (not merely asserted) to confirm.

## 5. Documented residuals (defect class + disposition)

- **R1a — provable mirror-answers with EMPTY values flow into the
  pre-existing route-drop semantics (plan review round 1, finding 1;
  trigger family corrected by round 2, finding 2).**
  When the mirror's true answer is an EMPTY list, three pre-existing
  arms drop routes: (i) Spring class routeability — `mappingPaths`
  answers `Optional.of(List.of())` for an explicit `value`/`path`
  attribute whose literals are an EMPTY ARRAY (`value={}`:
  `literalPathValues` returns present-but-empty), and
  `classIsRouteable`'s `!classPaths.isEmpty()` arm
  (`FrameworkRouteScanning.java:152-154`) then drops EVERY method
  route of the class; (ii) the Spring explicit-path gate
  (`methodPathsAllowed`, `FrameworkRouteScanning.java:310-316`) with
  empty mirror method-paths; (iii) an emptied `httpMethods`
  intersection (`FrameworkRouteScanning.java:232-235`, the
  `method={}` shape). The DISCRIMINATING family is the explicit empty
  array literal: the TEXTUAL union keeps the fabricated nested
  `/inner` on that shape (the textual `literalPathValues` accepts the
  nested occurrence's literals and the union stays non-empty), so
  today the class is routeable with the fabricated variant in BOTH
  flag states — while the mirror's true answer (explicit empty set)
  drops it. The NON-LITERAL family (`${base}`) has NO flag-on delta:
  the textual F8 guard empties the union on non-literals exactly like
  the mirror path (`SourceMetadataScannerTextLayer18` returns
  `List.of()` for the whole union), so all four states (flag
  off/on, pre/post) drop identically — it is not a boundary of this
  slice. Each R1a drop is
  CORRECT-BY-SYMMETRY: a clean site (count-parity satisfied) holding
  the same true values drops identically through the pre-existing
  F8/gate/intersection semantics — this slice changes the VALUE to the
  true one, not the drop semantics, and no decline is involved (no
  `route_values_mirror_unattributed`, correctly: javac answered).
  RED cell 7b pins the sharpest shape (class-level drop, no sibling
  survives); this entry is the documented disposition for the other
  two arms. Not a silent-skip defect of THIS slice: the
  identical drop on clean sites predates it and is the F8 semantics'
  own disposition.
- **R1 — unprovable route conflicts keep the textual union, marked.**
  Defect class: the count parity disproved the occurrence set but the
  mirror's value is unreadable (decoded-quote render, value-less
  mirror, Quarkus literals-absent); the surviving textual union is
  known-contaminated (`/inner` survives under a render-unusable
  mirror). Disposition: visibility over drop —
  the affected route facts carry `route_values_mirror_unattributed`
  evidence. The drop-safe alternative (fail-close paths/http-methods →
  route/variant drop) was measured unsafe for AGENTS visibility: a
  dropped route leaves NO fact to carry evidence. ALL manifestations
  of the no-surviving-fact state on this arm (plan review round 2,
  finding 4, the AGENTS weakness rule): (a) the class-level-paths
  conflict dropping the whole class's routes (Quarkus
  `classIsRouteable`/Spring `classIsRouteable` empty-paths arms);
  (b) the httpMethods INTERSECTION arm (`FrameworkRouteScanning.java:
  232-235`) — an unprovable class-level `method=` conflict whose
  textual re-guess intersects empty against a fixed-method mapping;
  (c) the `methodPathsAllowed` explicit-gate arms (Quarkus 304-309,
  Spring 310-316) — e.g. a method-level unprovable conflict whose
  textual `mappingPaths` re-guess empties while the kept textual gate
  is explicit. Each is correct-by-symmetry with its clean-site
  equivalent and carries the F8/gate semantics' own disposition;
  recorded for the follow-up candidate: a fact-bearing abstention
  surface for fully-dropped route classes.
- **R6 — pre-existing bean nested-producer identity divergence
  (recorded to avoid rediscovery, plan review round 3, finding 2b).**
  On the bean producer path the slice-2 evidence identity names
  `site.file().typeName()` (the top-level owner) while the mirror
  lookup resolves against `scanner.ownerTypeFor(file, method)` — for
  a `@Bean` method in a NESTED class the two diverge (the identity
  under-names the owner). Pre-existing #208 behavior, out of #209's
  scope by §3.3 (the bean side is untouched); a follow-up candidate
  only.
- **R2 — D3/D4 non-conflict declines keep the textual re-guess**
  (slice-2 R1, unchanged: the textual answer is unchallenged, not
  disproven).
- **R3 — escape-spelled route annotations remain discovery-blind**
  (PLAN-202 §5-R2(a)): no route fact, no conflict, no wrong value;
  flag-on completeness gap only.
- **R4 — bean-side mirror-answer carries no provenance marker.** A
  mirror-answered conflict site is indistinguishable in evidence from
  a plain mirror site (both show the true value; neither marks its
  source). Deliberate minimal-design decision: the conflict
  disqualified the textual set, which was never part of the fact's
  evidence; the fact's values ARE the visibility. The route side
  differs because facts are REMOVED there (variant suppression), which
  is the channel-worthy event.
- **R5 — the proxy-lane grade, mechanism identified (plan review round
  1, finding 2).** The spike's cell-8 UNRESOLVED with `profiles=[prod]`
  is the ORDINARY profile uncertainty: the fixture supplies a
  `ProxyTargetMetadata` row but NO binding candidate rows, so
  `proxyProfileUnknown` reduces to `profileSelectionUnknown`, whose
  non-empty-profiles arm returns TRUE on `rows.isEmpty()`
  (`BoundedFrameworkModelMetadataState.java:36-39`) → UNRESOLVED at
  `BoundedFrameworkModel.java:761-764`. Correct-by-symmetry (a clean
  `@Profile("prod")` bean with the same metadata shape grades
  identically) — NOT a decline cap and NOT accidental coverage to be
  defended. RED pins cell 8's grade with the carrying disjunct NAMED;
  if a RED variant adds an active binding row and the grade moves to
  DEFINITE, that is the recovered-fact outcome on the TRUE value with
  metadata-proven selection — the same semantics §4 grants the
  nested-profile cell. No proxy-lane cap extension is warranted by
  this slice; the slice-2 cap remains for UNPROVABLE conflicts only.

## 6. Defect oracle

`spike/results/javac-symbol-resolver-observation.json` stays frozen;
`JavacResolverAccuracyTest` untouched and green. The wrong-value defect
class (fabricated `inner` values and `/inner` path variants flowing
into fact evidence) is what mirror-answer retires on the provable
conflict sites; the unprovable corner is narrowed from ALL nested
shapes to render-unusable mirrors only, and marked.

## 7. Pyramid invariant / control-objective tie

Business-level cells in a new `JavacValuesMirrorAnswerTest` (the
slice-2 class is the fixture/flag-discipline precedent) plus the
sanctioned §4 edits:

1. `nestedProfileConflictAnswersFromTheMirror` — the Wrapper fixture +
   consumer + active binding row: flag-on profiles `["prod"]`, no
   `profileAbstention`, certainty at the measured grade (the
   recovered-fact cell; the fabricated `inner` never enters the
   production answer or the fact evidence).
2. `escapeProfileConflictAnswersFromTheMirror` — escape-spelled
   `@Profil\u0065("prod")`: flag-on `["prod"]`, no values abstention,
   certainty UNRESOLVED via the co-firing qualifier decline (the other
   seam's cap, identified and pinned). This cell also covers the R1a
   whitespace family transitively (the same count-0 conflict arm).
3. `unrenderableMirrorConflictStaysFailClosed` — the §5-R1 boundary at
   business level: nested `@Profile` with a decoded-quote covering
   mirror (`@Wrapper(@Profile("inner")) @Profile("a\"b")`) — render
   unusable → fail-closed `[]` + `profile_mirror_unattributed` +
   UNRESOLVED cap (slice-2 behavior pinned as the unprovable boundary).
   GREEN-AT-RED, disclosed (plan review round 3, finding 1; the
   RESOLUTION-202 round-1 findings-2 precedent): this cell pins
   TODAY's behavior as the boundary the mirror-answer must not cross —
   it passes at RED by construction and guards the GREEN diff.
4. `nestedConditionConflictAnswersFromTheMirror` — conditions
   `["@ConditionalOnProperty(name=\"real\")"]`, no abstention; the
   cell also carries the flag-off golden arm (the textual union, both
   condition strings) — pinning the mixed-shape flag-off path
   non-vacuously (§11 risk (i) is closed by the round-3 fold — flag-off
   reaches no conflict state — and this arm makes the closure
   observable).
5. `producerSiteMirrorAnswerMergesBothBlocks` — method-block conflict
   mirror-answered: merged `["conf","prod"]`, no abstention, the
   per-block merge semantics preserved.
6. `routePathsConflictAnswersFromTheMirror` — the Quarkus nested
   class-`@Path` shape: flag-on routes carry ONLY `/real`-prefixed
   variants (the `/inner` variant is gone), no route abstention
   evidence (provable), flag-off golden keeps both variants.
7. `routeUnrenderableConflictMarksTheTextualResidual` — the Quarkus
   nested class-`@Path` shape with a decoded-quote real value: flag-on
   keeps the textual union variants AND the route facts carry
   `javacRouteAbstention=route_values_mirror_unattributed` with the
   TYPE member identity; flag-off golden unchanged (no evidence with
   the flag off).
7b. `routeEmptyMirrorAnswerDropsLikeTheCleanSite` — plan review round
   1 finding 1, trigger family corrected by round 2 finding 2
   (§5-R1a): the Spring class-level nested conflict whose covering
   mirror holds an EXPLICIT EMPTY ARRAY path — the fixture needs
   `@RestController` (the Spring routeability gate), the class-level
   `@Wrapper(@RequestMapping("/inner")) @RequestMapping(value={})`,
   and at least one method-level mapping: flag-on drops every method
   route of the class (the F8/gate semantics on the mirror's true
   empty answer, identical to the clean `value={}` site — pin the
   drop AS the symmetric boundary); flag-off golden keeps the
   fabricated `/inner`-prefixed routes (the textual union accepts the
   nested occurrence's literals). RED must verify the mirror's
   empty-array render spelling (`value={}`) answers
   `Optional.of(List.of())` through `mappingPaths` — if the render
   declines instead, the shape moves to the unprovable arm and the
   cell pins THAT boundary (disclosed in the RED message).
8. `routeMethodValuesConflictAnswersFromTheMirror` — a Spring
   method-level nested mapping (`@Wrapper(@RequestMapping("/inner"))
   @RequestMapping(path="/real")`-shape): mirror-answered path/methods,
   no evidence.
9. `aggregatedParameterDeclineIdentityCarriesTheIndex` — rider: a
   two-parameter constructor with BOTH parameters declined → identity
   `demo.EscapedTwo#EscapedTwo(2)[0,1]` (the SIMPLE-NAME member
   spelling — `memberIdentity(site.owner(), site.memberName(), arity)`
   with the constructor site's `memberName` = `file.simpleTypeName()`,
   the RESOLUTION-197 findings-1(i)/2 spelling; the `<init>` spelling
   belongs to the injection-fact callee, NOT the abstention identity —
   plan review round 5, finding 1); single-decline → `[0]`. The
   member-level (field) decline keeps the plain spelling as a
   PROTECTIVE-ONLY design statement (plan review round 6, finding 1):
   no fixture can pin it — every capture-invisible member spelling
   also breaks that member's discovery regex (the PLAN-197 §10 /
   RESOLUTION-197 finding-2 boundary; the field and constructor
   discovery layers are escape-blind), so the clause is verified by
   design, not by a cell.
10. `mixedSetConflictStillFailCloses` — no new cell: slice-2 cell 11
    IS the pin (stays green; the §2 controller).

UT coverage: the new branches (conflict render attempt per arm, the
controller reorder, pathValues conflict arm, route outcome plumbing,
evidence attachment, indexed identity) are exercised through these
cells and the §4 edits; the 85.0 line floor is the regression gate and
changed-production lines target ≥90% (owner direction) — no tests added
for coverage's sake alone.

## 8. Gates (after every item, per AGENTS.md)

- `make adapter-test` — zero failures (the §4 cells are the expected
  RED failure set; the spike's 10 = the enumeration boundary).
- `make java-lint` — zero findings (pinned Temurin 17.0.21.1; the
  Route/request-record growth and any controller extraction are
  watched here).
- `make adapter-coverage` — 85.0 line floor, changed-line ≥90% reported
  in EVIDENCE.
- `make e2e-test` — 85/85 green (no wrapper shapes in the corpus).
- No new `scan.diagnostics()` anywhere (scan-global blast radius): the
  route evidence rides fact attributes only — stated in the GREEN
  commit message. No diagnostic is added by this slice at all.

## 9. Planning spikes (measured 2026-12-08, scratch probes, not committed)

**Spike 1 — crude mirror-answer blast radius.** All three conflict arms
(`arguments` count-parity, `conditionName` presence-gate + count-parity,
`pathValues` count-parity) patched to answer from the covering mirror
when the render is usable (no CR-1 controller adjustment, no route
evidence), full `make adapter-test`: 1207 tests, **10 failures** —
exactly `nestedSameSimpleNameAnnotationArgumentFallsBackOnValues`,
`nestedArgumentsFallBackOnConditionsAndPaths`, and values cells 1, 3,
4, 5, 6, 8, 9, 11. Cells 2, 7, 10 green: flag-off, plain, and D3
non-conflict paths are byte-identical under mirror-answer. Observed
recoveries: nested profiles `[prod]`; nested conditions
`[@ConditionalOnProperty(name="real")]`; producer merges `[conf, prod]`
(both blocks now contribute). Two controller findings: (i) cell 11
broke — the mirror-answered conflict stopped counting as conflict
presence, so the D4 ordinary decline's sticky fallback restored the
full textual union (the §2 controller design closes this);
(ii) the proxy-lane cell failed on the ATTRIBUTE assertion (no
abstention) with certainty UNRESOLVED still holding — mechanism
unidentified, §5-R5.

**Spike 2 — corpus reachability (code-derived + corpus search).** The
nested-wrapper shapes exist only in the migration and values-decline
test classes (no e2e fixtures); `Route` has a single production
construction site; the parameter-site identity is pinned by exactly two
assertions in `JavacQualifierDeclineAuthorityTest` (lines 111/121);
the decline-authority helpers' containment matchers are the only
fact-filter helpers in both test classes.

## 10. Commit plan

PLAN_209_01 (this document) → adversarial plan-review round(s)
(REVIEW_209_plan_nn, findings folded here) → RED_209_01 (the §7 cells
failing + the §4 pin edits; expected failure set = the spike's 10
minus the controller-returned cell 11 (= 9 existing cells) plus the
new cells, minus the disclosed green-at-RED boundary cells §7 cell 3
and cell 10 — the RESOLUTION-202 findings-2 precedent) → GREEN_209_01 (minimal fix) → REFACTOR_209_01 (if
needed) → EVIDENCE_209_01 (four-gate receipts + changed-line coverage)
→ REVIEW_209_nn implementation review rounds to zero new addressable
findings → RESOLUTION-209.md (the review-disposition record, the AC
box-4 obligation) → PR → CodeRabbit follow-up rounds per the #200/#208
precedent.

## 10d. Plan review round 4 (REVIEW_209_plan_04, findings folded)

Three findings: (1) MAJOR — the rider's matcher fix was specified as
literal `equals` against fact shapes that do not exist (the injection
caller is `prefix:injection:owner#member(type)`, the callee
`owner#<init>`/`owner#method`), which would have broken all 12 helper
call sites including must-stay-green cell 11: §3.4 now specifies
owner-exact ANCHORED matching (`callee().startsWith(owner + "#")`,
`caller().contains(":" + owner + "#")`) and §4's expectations are
corrected; (2) MINOR — §11(i)'s flag-off mixed-set RED obligation was
unmet by the cell list: closed by the round-3 fold and made observable
by cell 4's flag-off golden arm; (3) INFO — §10 now names the
RESOLUTION-209 record step (AC box 4). Verified clean in the full
pass: the outcome-variant surface is complete and minimal (every
Spring-kind route question bottoms out in `arguments(...)`; the seam
methods have no callers outside route/bean scanning); the RED commit
compiles with zero production stubs (no cell references
`Route.valuesAbstention`); the two-field outcome cannot conflate
clean-F8-empty with conflict-unprovable; values cell 11 stays
fail-closed under controller rule 2 (its nested conflict is provable
post-#209 and the D4 ordinary decline triggers the dominance rule).

## 10a. Plan review round 1 (REVIEW_209_plan_01, findings folded)

Three findings, all addressed above: (1) MAJOR — the provable
mirror-answer reaches whole-route drops through three pre-existing
empty-answer arms (Spring class routeability on explicit-but-non-literal
paths; the Spring explicit-path gate; the httpMethods intersection),
contradicting §3.2's blanket no-silent-drop claim: §3.2 qualified,
§5-R1a added with the clean-site-symmetry disposition, RED cell 7b
added. (2) MAJOR — the proxy-lane mechanism identified
(`profileSelectionUnknown`'s `rows.isEmpty()` arm on the fixture's
absent binding rows; ordinary uncertainty, correct-by-symmetry): §5-R5
rewritten, the spurious-cap contingency removed from §11. (3) MINOR —
§4's unchanged-set justification covered only the wrapper family while
the change also toggles escape/whitespace families, and e2e was
asserted not run: §4 extended to all three families with the R1a
transitive-coverage note, `make e2e-test` now runs during RED.

## 10b. Plan review round 2 (REVIEW_209_plan_02, findings folded)

Four findings, all addressed above: (1) MAJOR — the presence-gate arm
(and the count-parity arm over a blank textual set, where
`mirrorCovers` is vacuous) would mirror-answer VALUE-LESS mirrors
(an empty render is vacuously usable), dropping unreadable values
where the clean equivalent declines through D3: value-bearing is now
part of provability on EVERY conflict arm (§2, §3.1), with the
bare-marker-annotation cost documented; (2) MAJOR — §5-R1a/cell 7b
were built on the `${base}` family, which has NO flag-on delta (the
textual F8 guard empties the union identically) and a false flag-off
golden: the discriminating family is the explicit EMPTY-ARRAY literal
(`value={}`), fixture corrected with the `@RestController` gate and a
method mapping, and the Spring-vs-Quarkus literals taxonomy
reconciled in §3.1; (3) MINOR — the single `Route.valuesAbstention`
field now has an explicit first-present merge policy in a fixed
evaluation order (§3.2, the producerQualifiers precedent); (4) MINOR —
R1's no-surviving-fact manifestations fully enumerated (class-paths
drop, httpMethods intersection, methodPathsAllowed explicit-gate
arms). Attack surfaces verified clean: the null-attribute
`values(args, null)` leak (unreachable — single-attribute callers
only), PMD/GodClass headroom, and the double-attachment check.

## 10c. Plan review round 3 (REVIEW_209_plan_03, findings folded)

Two MINOR plan-text findings, no design change: (1) §7 cell 3 is
green-at-RED (it pins today's unprovable boundary as the guard the
GREEN diff must not cross) — disclosed in §7 and §10 per the
RESOLUTION-202 findings-2 precedent, with the other new cells
verified failing today; (2) the route method-block evidence owner is
derived from the same `ownerTypeFor` value the mirror lookup used
(§3.2), and the pre-existing bean nested-producer identity divergence
is recorded as out-of-scope residual R6. Attack surfaces verified
clean: the two-mirror `uniqueMirror` miss is impossible (declaration
annotation mirrors only — nested instances render as string values
inside the wrapper mirror); the mirror-answer flows through the
identical render/parse code a clean site uses; the rider's `[i]`
suffix cannot perturb any identity-string consumer; flag-off reaches
no conflict state; `routeFactId` excludes the new field; no test
constructs `Route` directly; the Quarkus pin-2 fixture traces to the
expected `["/real"]` answer.

## 10e. Plan review round 5 (REVIEW_209_plan_05, findings folded)

Three findings: (1) MAJOR — §7 cell 9's identity used the `<init>`
spelling, repeating the RESOLUTION-197 constructor-identity mistake
(the abstention identity uses the SIMPLE-NAME member spelling;
`<init>` belongs to the fact callee): corrected to
`demo.EscapedTwo#EscapedTwo(2)[0,1]`; (2) MINOR — the expected RED
failure set was off by one (the spike's 10 include values cell 11,
which the §2 controller returns to green): reconciled to 9 existing
cells across §4/§10; (3) MINOR — §3.2's merge-order clause conflicted
with the method block's actual call order (http-methods before
paths): the code's call order now governs. Verified clean in the
round-5 pass: the anchored matcher holds at all 12 helper call sites
against the real caller/callee shapes (both prefixes); cell 7b's
`@RestController` fixture, cell 8's method-level wrapper, and cell 9's
two-declined-parameter constructor are all feasible as specified;
AGENTS-mandated plan elements complete.

## 10f. Plan review round 6 (REVIEW_209_plan_06, findings folded)

Two one-line folds: (1) MINOR — §7 cell 9's member-level clause is
PROTECTIVE-ONLY (no fixture can pin it: every capture-invisible member
spelling also breaks that member's discovery regex — the PLAN-197 §10
/ RESOLUTION-197 finding-2 boundary); disclosed as design-verified,
not cell-pinned. (2) INFO — §3.2's `hasExplicitMappingPath` wording
drift resolved (its outcome is the `argumentsOutcome` value it already
delegates through). Verified in the round-6 execution-readiness pass:
every §7 cell's fixture/flag/expectations are implementable from the
document alone (decision rules present for the measure-in-RED grades);
the GREEN design flows (outcome records, ConditionName provability
bit, pathValuesOutcome two-field shape, Route threading, routeFacts
merge) are implementable exactly as written with no unstated
dependency; all cross-references and code line citations check out.

## 12. CodeRabbit PR-review round (PR #216)

**CR-1 (MAJOR, `JavacFrameworkAnnotationValues.mirrorAnswer`) — VALID,
empirically confirmed red-first (cell 3b).** An unresolved profile
CONSTANT renders as javac's `<error>` sentinel: the mirror's values map
is non-empty and the sentinel renders QUOTED (render usability ignores
quoted text), so the mirror-answer fabricates a `<error>` profile —
observed `[<error>]` at RED, a wrong-value channel that active
metadata could carry into a DEFINITE. Fix: `mirrorAnswer` abstains
when any element value contains the `<error>` sentinel (the
conservative boundary — a literal `"<error>"` String abstains too;
javac exposes both through `getValue()` the same way), so the conflict
falls back to the fail-closed result.

**CR-2 (MINOR, `FrameworkRouteScanning` route-candidate dedup) —
VALID, confirmed red-first (cell 7c).** When a clean annotation's
variant claims the route key first and a conflicted annotation's
textual fallback produces the SAME key, `seen.add(key)` discards the
duplicate's abstention marker — the surviving fact reports a textual
fallback that did not contribute (observed: the GET /x fact kept the
clean GetMapping symbols with no marker while the marked RequestMapping
duplicate vanished). Fix: the dedup merges evidence into the retained
candidate (one fact, retained ID/certainty/symbols, the marker added) —
the route key is (file, type, method, params, httpMethod, path,
constraints), so collisions are within one method's variants and the
per-method merge subsumes the global seen set.

**CR-3 (MINOR, `FrameworkRouteValues.mediaValues`) — VALID, confirmed
red-first (cell 7d).** `overrideValues` selects the method's media
values when non-empty, but the evidence merge still attached the
CLASS's unprovable-conflict marker — the fact reported a textual
fallback that did not contribute to the route. Fix: the evidence
follows the selected block (method evidence when the method list is
non-empty; class evidence when the route inherits the class values).

**CR-4 (MINOR, `FrameworkRouteScanning` evidence merge) — VALID,
confirmed red-first (cell 7e).** The first-present merge in call order
let a METHOD-block marker from an earlier-merged kind (consumes) preempt
a CLASS-block marker from a later kind (produces), violating §3.2's
class-before-method rule across kinds (observed: the member named
`demo.SlotController#hello(0)` where the class Produces conflict should
have carried `demo.SlotController`). Fix: two slots across the
media/headers/params arms — the first class-block abstention and the
first method-block abstention are kept separately, and the class slot
wins when present; the class-level paths/http-methods evidence seeds
the class slot (unchanged precedence).

**CR follow-up round (REVIEW_209_03 findings, folded):**

- **F1 (MAJOR) — the sentinel guard now covers the CLEAN arms.** The
  `<error>` fabrication channel was open one arm over: a clean
  count==1 `@Profile(MISSING)` (no wrapper, no escape) answered
  `["<error>"]` with no abstention, because the clean arms never call
  `mirrorAnswer`. Fix: the shared `mirrorReadable` gate (free of the
  `<error>` sentinel) now guards every arm that renders a mirror's
  arguments as an answer — `argumentsOutcome` clean arm,
  `pathValuesOutcome` clean arm, `conditionName` clean arm (an
  ordinary decline), and `mirrorAnswer` (unprovable on the conflict
  arms). Recorded residual: the QUALIFIER seam's own render chain
  (`JavacFrameworkQualifierFamilies`/`mirrorCanReplace`) is a
  different seam's authority question and predates this slice — a
  sentinel-bearing `@Named(MISSING)` mirror there is a follow-up
  candidate, recorded to avoid rediscovery.
- **F2 (MINOR) — the method media marker is always kept.** CR-3's
  selected-block rule zeroed the method abstention when the class
  values were inherited, but the method's EMPTY textual fallback under
  an unprovable conflict is exactly what drove that inheritance (the
  method's true media values are unreadable and may have overridden).
  Fix: only the CLASS abstention follows the selection; the method
  abstention is unconditional, and the two-slot merge decides
  precedence.
- **F3 (INFO) — the dedup scope narrowing documented.** The per-method
  merge subsumes the old global `seen` set for compiling single-root
  inputs; for NON-compiling source (duplicate method headers) or the
  legal constructor/method name+params twin, the old global set
  silently dropped the later candidate — itself an AGENTS silent-skip
  defect — while the new code emits both facts (the visible
  direction, fabricating nothing). Documented here in lieu of a cell.
- **F4 (INFO) — cells 7c/7d strengthened** to pin the exact dedup
  outcome (one GET /x route, merged marker, method identity) and the
  selected media values (`application/json`), not just marker
  presence/absence.

## 11. Confidence score

**0.88** (0.84 → 0.87 by round 1: the empty-answer drop arms
enumerated with the clean-site-symmetry disposition and a boundary
cell, the proxy-lane mechanism identified as ordinary profile
uncertainty with the spurious-cap contingency removed, the
pin-disposition justification covering the escape/whitespace families;
→ 0.88 by round 2: value-bearing provability closes the value-less
mirror hole on the vacuous-`mirrorCovers` arms, cell 7b moved to the
discriminating empty-array family with a feasible fixture, the route
evidence merge policy and R1 manifestation enumeration made
explicit). Residual risks: (i) CLOSED by the round-3 fold — flag-off
reaches no conflict state (conflicts require `uniqueMirror`, both
lookups flag-gated), and cell 4's flag-off golden arm makes the
closure observable; (ii) the
Route/request-record growth under PMD GodClass; (iii) the route
method-level Spring mapping fixture (cell 8) needs the
`routeAnnotations` discovery to tolerate the wrapper shape — if the
method-extraction layer is wrapper-blind there, the cell degrades to
the class-level Quarkus shape and the method-level arm is recorded as
discovery-blind (the PLAN-197 §10 precedent; round 2 verified
feasibility, the risk is render-spelling only); (iv) the certainty
grade of the recovered nested-profile cell (DEFINITE vs UNRESOLVED)
must be pinned at the measured grade with its semantics stated, not
assumed; (v) RED cell 7b must verify the mirror's empty-array render
spelling (`value={}`) answers `Optional.of(List.of())` — if the
render declines instead, the shape moves to the unprovable arm and
the cell pins THAT boundary (disclosed in the RED message).
