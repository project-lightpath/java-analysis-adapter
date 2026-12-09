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
mirror can PROVABLY yield the answer — unique, covering, render usable
(and, for literal path values, literals present) — the seam returns the
mirror's rendered answer through exactly the code path a clean
(count-parity-satisfying) site uses. The trust argument is symmetry: a
mirror-answered conflict site passes the same uniqueness check, the
same render, and the same usability guard as a plain mirror site; the
conflict disqualified the TEXTUAL set, which is not consulted. The
consumer treats it as a normal mirror answer: no `values_*` abstention,
no values-side certainty cap. The fail-close of slice 2 (empty +
`profile_mirror_unattributed`/`condition_mirror_unattributed` evidence +
UNRESOLVED caps on both lanes) remains for the UNPROVABLE conflict:
mirror present, covering, but the render is unusable (the #48/#85-1
decoded-quote guard) or the value cannot be extracted — javac asserted
a value we cannot read, so the site abstains.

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
  mirror present), attempt the render; usable → return the mirror's
  arguments as a normal answer (`mirrorUnattributed` false); unusable →
  the conflict outcome (fail-close flag) exactly as today.
- `conditionName(...)`: same treatment on BOTH conflict arms (the
  presence-gate arm and the count-parity arm); a provable conflict
  returns the mirror-rendered evidence string marked CONFLICT-ANSWERED
  (a new `ConditionName` state distinct from clean, so the §2 controller
  can apply the CR-1 dominance); an unprovable conflict returns the
  conflict state as today.
- `conditionAnnotationsOutcome(...)`: the controller reorders per §2
  (conflict presence dominates ordinary declines; provable-only
  conflict sets answer).
- `pathValues(...)`: on the count-parity conflict arm, attempt
  render + literals; both usable → answer; otherwise decline (the
  caller's textual re-guess continues, now MARKED per §3.2).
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
  No route fact is dropped silently — the dropped variant was the
  fabrication javac disproved, and the surviving variants are exactly
  what a clean site would produce.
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
  are `owner#method(arity)` (the producerQualifiers spelling).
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
  (its outcome variant feeds `methodPathsAllowed` unchanged — a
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
  `demo.Consumer` also matches `demo.Consumer2`. Replace with exact
  equality on caller or callee. (The values class's helper is the same
  shape and gets the same fix; both are sanctioned here.)

### 3.5 Flag semantics

Mirror-answer fires only on the conflict, which requires a unique
mirror — flag-off (`flpath.java.symbolindex=false`) never has mirrors,
declines through D2, and keeps the textual re-guess: byte-identical,
pinned by the unchanged flag-off goldens (cell 2, the migration pins'
flag-off arms). Non-conflict flag-on sites are equally unchanged
(§9 spike 1: cells 2, 7, 10 green under the crude probe).

## 4. Pin disposition (sanctioned test edits, enumerated)

The §9 spike-1 crude run IS the enumeration boundary: exactly 10
existing cells fail, and each is a deliberate mirror-answer delta:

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
   the co-firing qualifier decline; the proxy-lane cell stayed
   UNRESOLVED in the spike — the mechanism must be identified during
   RED and pinned explicitly, not relied on as accident; the
   nested-profile cell's grade with an active binding row is measured
   in RED — if the ladder reaches DEFINITE on the TRUE value, that is
   the recovered-fact outcome this slice exists for, pinned as such).
4. `JavacQualifierDeclineAuthorityTest` — the parameter-site identity
   pin (two assertions, `demo.EscapedParam#EscapedParam(1)`) moves to
   the indexed spelling `demo.EscapedParam#EscapedParam(1)[0]`; the
   `facts()` helper containment fix may adjust matching in cells whose
   owner strings were partial (RED enumerates; expected: none — all
   call sites pass full type names).
5. `JavacValuesDeclineAuthorityTest.facts()` — same matcher fix.

Unchanged by construction: values cells 2 (flag-off), 7 (plain
control), 10 (D3 boundary), 11 (the CR-1 mixed set — the §2 controller
keeps it fail-closed); `JavacResolverAccuracyTest` and the frozen
record; all e2e scenarios (no nested-wrapper route or values shapes
exist in the e2e corpus — verified by corpus search; the route changes
fire only on conflicts).

## 5. Documented residuals (defect class + disposition)

- **R1 — unprovable route conflicts keep the textual union, marked.**
  Defect class: the count parity disproved the occurrence set but the
  mirror's value is unreadable (decoded-quote render, absent literals);
  the surviving textual union is known-contaminated (`/inner` survives
  under a render-unusable mirror). Disposition: visibility over drop —
  the affected route facts carry `route_values_mirror_unattributed`
  evidence. The drop-safe alternative (fail-close paths/http-methods →
  route/variant drop) was measured unsafe for AGENTS visibility: a
  dropped route leaves NO fact to carry evidence (no sibling survives
  when a class-level paths conflict drops the whole class), which is a
  silent skip — the primary defect class this repo forbids. Recorded
  for the follow-up candidate: a fact-bearing abstention surface for
  fully-dropped route classes.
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
- **R5 — the proxy-lane spike observation.** Cell 8's certainty stayed
  UNRESOLVED under mirror-answer in the spike; the capping mechanism
  is unidentified. RED must pin it explicitly (if it is accidental
  coverage by another consumer, the cell documents it the slice-1 way;
  if it disappears, the proxy-lane cap needs its own extension — a
  plan-review finding to resolve before GREEN).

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
   seam's cap, identified and pinned).
3. `unrenderableMirrorConflictStaysFailClosed` — the §5-R1 boundary at
   business level: nested `@Profile` with a decoded-quote covering
   mirror (`@Wrapper(@Profile("inner")) @Profile("a\"b")`) — render
   unusable → fail-closed `[]` + `profile_mirror_unattributed` +
   UNRESOLVED cap (slice-2 behavior pinned as the unprovable boundary).
4. `nestedConditionConflictAnswersFromTheMirror` — conditions
   `["@ConditionalOnProperty(name=\"real\")"]`, no abstention.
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
8. `routeMethodValuesConflictAnswersFromTheMirror` — a Spring
   method-level nested mapping (`@Wrapper(@RequestMapping("/inner"))
   @RequestMapping(path="/real")`-shape): mirror-answered path/methods,
   no evidence.
9. `aggregatedParameterDeclineIdentityCarriesTheIndex` — rider: a
   two-parameter constructor with BOTH parameters declined → identity
   `owner#<init>(2)[0,1]`; single-decline → `[0]`; the member-level
   (field) decline keeps the plain spelling.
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
failing + the §4 pin edits, expected failure set = the spike's 10 plus
the new cells) → GREEN_209_01 (minimal fix) → REFACTOR_209_01 (if
needed) → EVIDENCE_209_01 (four-gate receipts + changed-line coverage)
→ REVIEW_209_nn implementation review rounds to zero new addressable
findings → PR → CodeRabbit follow-up rounds per the #200/#208
precedent.

## 11. Confidence score

**0.84.** Raised by the spike: the blast radius is exactly the
enumerated 10 cells (no hidden consumers), and the recovery values are
measured, not predicted. Residual risks: (i) the §2 controller's
conflict-answered state must not leak the CR-1 dominance on flag-off
mixed sets (RED must cover the flag-off arm of the mixed shape);
(ii) the proxy-lane mechanism (§5-R5) is unidentified — if the spike's
UNRESOLVED was accidental, the proxy lane needs its own cap extension
in GREEN; (iii) the Route/request-record growth under PMD GodClass;
(iv) the route method-level Spring mapping fixture (cell 8) needs the
`routeAnnotations` discovery to tolerate the wrapper shape — if the
method-extraction layer is wrapper-blind there, the cell degrades to
the class-level Quarkus shape and the method-level arm is recorded as
discovery-blind (the PLAN-197 §10 precedent); (v) the certainty grade
of the recovered nested-profile cell (DEFINITE vs UNRESOLVED) must be
pinned at the measured grade with its semantics stated, not assumed.
