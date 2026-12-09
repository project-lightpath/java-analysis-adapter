# PLAN-202 — Javac-authority extraction, slice 2: values-seam decline authority

Issue: project-lightpath/java-analysis-adapter#202. Parent umbrella: #197
(slice 1 = PR #200, qualifier seam — this plan is its values twin and
reuses its established patterns by name, not by re-derivation).

## 1. Scoping decision

**This PR flips the bean-candidate side of the values seam
(`FrameworkBeanScanning.beanValues`, "profile" and "condition" arms, at
both the type-candidate and producer-candidate sites).** Route scanning
(`FrameworkRouteScanning`), although it calls the same seam class, is a
**documented residual** this slice (§5-R2), with per-value-kind geometry
measured in §9. One seam per PR means one *authority decision* per PR:
the bean-side decline is the qualifier-twin the issue prescribes
(fail-closed values + `values_*` evidence + certainty caps); the route
side has no certainty ladder and no evidence channel, so its flip needs
its own design (drop-with-visibility or mirror-answer) and its own slice.

Out of scope (unchanged from PLAN-197 §1): TextLayer hierarchy,
`JavacMemberCorrelation`, injection type shapes, bounded-model matching
disjuncts, `JavacAnnotationAccess`, advisory lane.

## 2. What "the decline" means on this seam (measured, §9)

`JavacFrameworkAnnotationValues` answers profile/condition/path/media
questions from index mirrors. Its `Optional.empty()` DECLINE fires from
four distinct guards — and they are NOT the same authority statement:

- **D1 — occurrence-count parity** (`textual.size() != 1`): subsumes
  (a) genuine absence (count 0, no mirror), (b) escape-spelled
  annotations (count 0, mirror present — JLS 3.3, the slice-1 trigger),
  (c) nested same-simple-name occurrences (count ≥ 2, mirror present —
  `@Wrapper(@Profile("inner")) @Profile("prod")`).
- **D2 — no unique mirror** (`uniqueMirror` empty): flag-off (no index),
  index miss, or mirror ambiguity.
- **D3 — value-less mirror over non-blank textual args**
  (`mirrorCovers` false): unresolved annotation type.
- **D4 — unusable render** (`renderIsUsable` false): quote-collapse
  correctness guard.

**Critical measured fact (§9 spike 1):** with the flag off — and for any
mirror-less site — the seam declines through D2 and the textual re-guess
IS the flag-off execution path. A blanket fail-close breaks flag-off
byte-identity (two flag-off assertion failures in the spike). The flip
must therefore be **conflict-conditioned**: fail-close only when javac
actually asserts something the textual pipeline could not correlate.

**Conflict definition (the flip set):** `uniqueMirror` IS present AND
the correlation guard still rejected (D1 with count ≠ 1, or the new
presence-gate conflict of §3.3) AND `mirrorCovers` holds (the mirror is
value-bearing, or the textual side is blank — D3 stays textual). In
other words: javac has a unique, value-bearing mirror for the asked
name, and the textual occurrence set cannot be proven to denote it.

## 3. Design (RED targets)

### 3.1 Seam API

`JavacFrameworkAnnotationValues` keeps its existing signatures for the
route callers (byte-identical, §5-R2). New outcome-carrying variants
serve the bean side:

- `valuesOutcome(mirrors, file, block, "Profile", null, canonical)` →
  record `ValuesOutcome(Optional<List<String>> value, boolean
  mirrorUnattributed)`. `mirrorUnattributed` is true exactly on the §2
  conflict definition.
- `conditionAnnotationsOutcome(mirrors, file, block, names, canonical)`
  → same record. Per name: textually-present names take the existing
  path (D1 count conflicts with a covering unique mirror mark the whole
  set unattributed — the set is all-or-nothing today and stays so);
  see §3.3 for textually-absent names.

### 3.2 Fail-closed answer + evidence

`FrameworkBeanScanning.beanValues` (both arms, both sites): on
`mirrorUnattributed`, that BLOCK's answer is fail-closed `List.of()` —
NO textual re-guess for that block — and the caller constructs
`new JavacAbstentionEvidence(code, identity, List.of())`:

- codes: `profile_mirror_unattributed`, `condition_mirror_unattributed`
  (the `values_*` fail-closed family, the `qualifier_*` precedent);
- identity: type candidate → `file.typeName()`; producer candidate →
  class-block conflict keeps the type identity, method-block conflict is
  re-identified `owner#method(arity)` (the `producerQualifiers`
  spelling from slice 1); first-present merge when both blocks conflict
  (documented drop of the second evidence, slice-1 precedent).

**Producer merge semantics (plan review round 1, finding 2):** the
fail-close is per BLOCK, not per merged candidate — exactly the
`producerQualifiers` shape. `mergeAnnotationValues` unions the
class-block and method-block outcomes: a conflicting block contributes
`[]` plus its evidence; a CLEAN sibling block's mirror values survive
the union (e.g. class conflict + clean method block with `@Profile("m")`
→ merged `["m"]` + `profileAbstention` present). The §3.4 caps protect
the whole candidate regardless of which block conflicted, so the
surviving value never carries DEFINITE. Cell 6 pins this merge.

`SourceMetadataScannerState.BeanCandidate` gains two normalized-NONE
fields, `profileAbstention` and `conditionAbstention` (per-kind fields,
not one: the two kinds feed different consumers and can decline
independently; the constructor grows by two parameters, convenience
constructor updated).

`JavacAbstentionEvidence`: contract javadoc amended (the slice-1
amendment extended) — the `values_*` family (`profile_mirror_unattributed`,
`condition_mirror_unattributed`) is FAIL-CLOSED like `qualifier_*`;
`attributes()`/`callerAttributes()`/`producerTypeAttributes()` stay
visibility-only. Two attribute methods `profileAttributes()` /
`conditionAttributes()` under `javacProfileAbstention*` /
`javacConditionAbstention*` keys (the `qualifierAttributes` shape).

### 3.3 Condition presence-gate extension

Today `conditionAnnotations` asks the mirror only for names that are
TEXTUALLY present (`canonicalSpringAnnotation`/`hasAnnotation` gate).
An escape-spelled condition name is silently skipped in both flag
states — javac knows the condition exists; the adapter reports none,
and with active binding metadata the ladder can emit DEFINITE for a
bean whose activation is in fact conditional (§9 spike 2-P2; today the
slice-1 qualifier decline happens to cap the same shape, but that is
another seam's accidental coverage, not this seam's honesty). GREEN
adds: when a name is textually absent but a covering unique mirror
EXISTS, the set is unattributed (conflict) — fail-closed `[]` +
`condition_mirror_unattributed`. Absent name + no mirror stays skipped
(no evidence: absence is not a decline).

### 3.4 Certainty caps (BoundedFrameworkModel)

Derived blast radius, both directions (the PR #200 lesson applied):

- **Removed matches: NONE.** `profileMatches` returns `TRUE` (empty) or
  `null` (non-empty) — never `FALSE` — so the profile filter
  (`!= Boolean.FALSE`) excludes no one, before or after emptying;
  conditions drive no filter at all. Emptying a declined site's values
  cannot remove a candidate from any match list, so the
  hidden-competitor POSSIBLE cap (`activeTypeMatchDeclined`) has no
  values-side channel to close — not carried over, by derivation not
  omission.
- **Fabricated certainty: YES — the cap, on TWO lanes.** Profiles and
  conditions exist in the model to drive `profileSelectionUnknown` /
  `hasConditions` uncertainty. Emptying them on a conflict would
  DISPEL that uncertainty (with an all-active metadata row set,
  `uncertainMetadata` goes false and `exactCandidateSelection` can
  grant DEFINITE — §9 spike 2-P4 measurement). Therefore:
  - **Injection lane:** `certainty(...)` — after the two qualifier
    caps and BEFORE `uncertainMetadata`, any matched candidate
    carrying `profileAbstention` or `conditionAbstention` caps the
    ladder at `UNRESOLVED` — visible, never DEFINITE.
  - **Proxy lane (plan review round 1, finding 1 — BLOCKER):**
    `ProxyScanning.proxyFact` (`BoundedFrameworkModel.java:726-730`)
    computes certainty from `profileSelectionUnknown(beanOwner)`
    INDEPENDENTLY of the injection ladder. Today the fabricated
    textual union `[inner, prod]` keeps the proxy fact UNRESOLVED;
    post-flip emptiness dispels it and, with observed metadata plus
    an exact active/selected proxy row, `exactTarget` grants a
    fabricated DEFINITE `proxy_dispatch` — the wrong-DEFINITE class
    this slice retires, on the one shape (nested) where the qualifier
    seam does not decline. Fix: `profileUnknown` in `proxyFact` also
    fires when `beanOwner.profileAbstention().present()`
    (conditions drive no proxy-lane uncertainty today, so
    `conditionAbstention` is not consulted there), and the bean
    owner's `profileAttributes()` merge into the proxy evidence
    (explainable, not silent — the #62 channel shape). RED cell 8
    covers this lane red-first. Also recorded: the pre-existing
    escape-shape analog — the slice-1 qualifier decline caps neither
    lane's proxy facts — is untouched by this slice and noted here to
    avoid rediscovery.
- **Fabricated eligibility: NONE.** Since profiles never exclude, an
  emptied profile set admits no one new (unlike the Quarkus qualifier
  empty-request arm of slice 1).
- Accepted over-approximation (slice-1 precedent): a values-declined
  competitor explicitly deselected by selected binding rows can still
  sit under an unopposed DEFINITE — uniqueness is then proven by
  metadata; recorded here to avoid rediscovery.

Candidate evidence attributes (`BoundedFrameworkModel` candidate-evidence
site, next to `qualifierAbstention`): the two new families.

### 3.5 Flag semantics

`flpath.java.symbolindex=false` → no index → `uniqueMirror` never
present → no conflict → the textual re-guess keeps firing exactly as
today: **flag-off byte-identical** (the §9 spike-1 flag-off failures are
the counterfactual proof). Flag-on no-conflict sites (plain spellings,
absence, D2/D3/D4 declines) are equally unchanged — the mainline
fixtures answer from the mirror today and keep doing so.

## 4. Pin disposition (sanctioned test edits, enumerated)

Exactly TWO existing tests change, both in
`JavacFrameworkAnnotationMigrationTest`, both exercising the D1
count-parity conflict with a covering mirror (the fabricated-value
channel):

1. `nestedSameSimpleNameAnnotationArgumentFallsBackOnValues` — flag-on
   expectation moves from `["inner", "prod"]` to `[]` +
   `profileAbstention` present (code + `demo.Wrapped` identity);
   flag-off golden `["inner", "prod"]` UNCHANGED (opt-out golden #66,
   keeps the cell non-vacuous).
2. `nestedArgumentsFallBackOnConditionsAndPaths` — conditions arm moves
   to `[]` + `conditionAbstention`; flag-off golden unchanged; the
   PATHS arm is untouched (route residual §5-R2) and keeps its
   flag-parity assertion.

**The deliberate decision (issue AC):** these pins currently pin
textual fallback as completeness — "must not drop the inner value". The
flip reverses that decision with this argument: (i) `inner` is a
FABRICATED value — `@Profile("inner")` inside `@Wrapper(...)`'s
arguments is not an annotation on the bean class; the textual union is
an over-approximation, and it flows into production fact evidence
attributes (`profiles=inner,prod` on a potentially-DEFINITE fact, §9
spike 2-P4); (ii) the safety the pins were protecting was carried by
the CERTAINTY LADDER (non-empty profiles → `profileSelectionUnknown` →
UNRESOLVED), and the §3.4 cap preserves exactly that grade —
UNRESOLVED before, UNRESOLVED after, minus the fabricated value;
(iii) the lost true value (`prod`) is the accepted completeness cost of
fail-closing, with the mirror-answer alternative recorded in §5-R3 as
the follow-up that recovers it. No other existing test may change: the
§9 spike-1 crude run is the enumeration boundary (its other two
failures are flag-off breakage the conflict-conditioning eliminates).

## 5. Documented residuals (defect class + fail-closed alternative)

- **R1 — D3/D4 declines keep the textual re-guess** (value-less mirror
  over non-blank args; unusable render). Defect class: javac could not
  attribute values (unresolved annotation type) or the render collapses
  distinct spellings — the textual answer is unchallenged by javac, not
  disproven. Fail-closed alternative: drop the family (would lose
  correct facts on incomplete classpaths); declined deliberately. The
  D4 arm retains the #48/#85-1 quote-distinctness guards' spirit.
- **R1a — regex-blind legal spellings manifest as conflicts (plan
  review round 1, finding 3 — enumerated over-approximation).** The
  textual occurrence regex requires `@` immediately followed by the
  name; Java legally allows whitespace (`@ Profile("prod")`,
  `@ ConditionalOnProperty`). javac attributes such spellings; the
  textual capture is blind → count 0 + covering unique mirror → the
  §2 conflict fires → fail-closed `[]` + evidence + UNRESOLVED cap on
  a site where the textual answer already agreed (`[]`). Every
  manifestation: the profile `values` arm, the condition
  presence-gate extension (§3.3), and — identically — the
  `@ Wrapper(...)` wrapper-name shape (the wrapper's own name is
  irrelevant; only the asked name's count matters). Safe direction per
  AGENTS (abstention over fabricated certainty); no RED cell — the
  pre/post answers are identical (`[]`), only the evidence and cap are
  added, and the escape-spelling cells already pin that channel.
- **R2 — ALL route callers keep the textual re-guess**
  (`FrameworkRouteScanning`: class/method paths, http methods, media,
  headers, params, `hasExplicitMappingPath`). Measured geometry (§9
  spike 2-P3 and code derivation): (a) escape-spelled route annotations
  are discovery-blind at TWO layers — method-site extraction (the
  PLAN-197 §10 measurement) AND the textual name gates
  (`hasAnnotation(classBlock, "Path")` at line 92, `routeAnnotations`
  discovery at lines 196-197, the `quarkusExplicitPath` guard at line
  305) — so no wrong route fact via escape spellings exists today; (b) the nested-shape
  route decline re-guesses to a FABRICATED extra path variant
  (`/inner`), the known residual wrong fact; (c) a fail-closed empty on
  paths/http-methods means route-DROP (safe) but on
  consumes/produces/headers/params means FABRICATED ABSENCE (a
  no-constraint route fact — unsafe); (d) `Route` records carry no
  evidence-attribute channel, so a decline-driven drop could not be
  made visible without a route-fact schema change (AGENTS:
  incomplete scans must be visible). Defect class: route values are
  direct fact values with no certainty ladder. Fail-closed
  alternative: drop-with-evidence or mirror-answer per value kind —
  follow-up slice candidate (§5 of the umbrella's own sequencing).
- **R3 — mirror-answer on conflicts deferred.** When the conflict fires
  the unique covering mirror HOLDS the true value (`prod`); answering
  from it would keep the fact and drop only the fabrication. Deferred:
  it changes flag-on answers beyond decline sites (escape spellings
  would gain values), needs its own blast-radius measurement, and the
  issue prescribes fail-close. Recorded as the follow-up that recovers
  the completeness cost of §4.
- **R4 — D2 mirror-absent declines keep the textual re-guess** (flag-off
  path, index misses, ambiguity): the `mirror_type_absent` precedent
  from slice 1 (javac has no opinion; textual unchallenged).

## 6. Defect oracle

`spike/results/javac-symbol-resolver-observation.json` stays frozen;
`JavacResolverAccuracyTest` untouched and green. The wrong-canonical
defect class (AN cells) motivates the flip exactly as in slice 1: the
conflict sites are where the textual capture set is known-untrustworthy
(truncated escape captures, nested-occurrence unions), and today those
sites get a textual answer anyway.

## 7. Pyramid invariant / control-objective tie

Business-level behavior only (no helper-level cells): the adapter's
call facts with explicit certainty are the FedRAMP/SOC2/OWASP-ASVS
control surface (accurate dependency attestation; wrong DEFINITE and
fabricated evidence values are the primary bug class). RED cells in a
new `JavacValuesDeclineAuthorityTest` (the slice-1 test class is the
shape precedent — same fixture scaffolding, same `@Isolated`/
`SAME_THREAD` flag discipline):

1. `profileEscapeDeclineIsFailClosedWithAbstentionEvidence` — P1
   shape (escape-spelled `@Profil\u0065("prod")`, sole bean, active
   binding row): flag-on profiles `[]`, `profileAbstention` present
   (code, `demo.EscapedBean` identity), fact attributes
   `javacProfileAbstention`, certainty UNRESOLVED.
2. `profileEscapeDeclineFlagOffKeepsTheTextualGolden` — flag-off:
   profiles `[]` (textual blind — the miss is the documented golden),
   no abstention, certainty DEFINITE (the wrong-but-golden textual
   answer, the slice-1 "Fo" precedent).
3. `nestedProfileDeclineCannotFabricateDefinite` — the Wrapper fixture
   + consumer + active binding row: pre-fix DEFINITE with fabricated
   `profiles=inner,prod` evidence (probe-observed §9 P4), post-fix
   UNRESOLVED + `javacProfileAbstention`. The wrong-DEFINITE retire
   cell for this slice.
4. `conditionEscapeDeclineCarriesAbstentionEvidence` — P2 shape
   (escape-spelled `@ConditionalOnProperty`): flag-on conditions `[]` +
   `conditionAbstention` + attributes (today: silent skip, no
   evidence); certainty stays UNRESOLVED.
5. `nestedConditionDeclineIsFailClosed` — conditions arm of the nested
   shape at business level with the cap asserted.
6. `producerSiteValuesDeclineIsFailClosed` — method-block conflict on
   a producer with a CLEAN class block: merged profiles keep the clean
   block's mirror value (the §3.2 per-block merge), `owner#method(arity)`
   identity, cap UNRESOLVED (plan review round 1, finding 2).
7. `plainValuesSiteIsUnchangedFlagOn` — no-decline control: plain
   `@Profile("prod")` answers `["prod"]` both flags, no evidence, no
   cap path.
8. `proxyLaneValuesDeclineCannotFabricateDefinite` — plan review
   round 1, finding 1 (BLOCKER): the nested-profile shape on a bean
   owning an advisor-annotated method, with one active+selected proxy
   metadata row and observed metadata — pre-fix the fabricated textual
   union holds the proxy fact UNRESOLVED via `profileSelectionUnknown`;
   post-flip the emptied profiles would dispel it and grant DEFINITE
   `proxy_dispatch`; the §3.4 proxy-lane cap keeps UNRESOLVED with the
   `javacProfileAbstention` evidence on the proxy fact.

UT coverage: the new branches (conflict detection per kind, presence-gate
extension, caps, attribute families, producer merge, flag-off arms) are
exercised through these cells and the two edited pins; the 85.0 line
floor is the regression gate, and the changed-production lines target
≥90% (owner direction) — no tests added for coverage's sake alone.

## 8. Gates (after every item, per AGENTS.md)

- `make adapter-test` — zero failures.
- `make java-lint` — zero findings (pinned Temurin 17.0.21.1; the
  `BeanCandidate` constructor growth is watched here).
- `make adapter-coverage` — 85.0 line floor (and the §7 ≥90% changed-line
  target reported in EVIDENCE).
- `make e2e-test` — scenario pins green or dispositioned.
- No new `scan.diagnostics()` anywhere (scan-global blast radius): the
  evidence rides fact attributes only — stated in the GREEN commit
  message. No diagnostic is added by this slice at all.

## 9. Planning spikes (measured 2026-12-08, scratch probes, not committed)

**Spike 1 — crude fail-close blast radius.** Both `beanValues` re-guess
arms replaced with `List.of()` (no conflict conditioning), full
`make adapter-test`: 1196 tests, **4 failures, all in
`JavacFrameworkAnnotationMigrationTest`**: the two §4 pins PLUS
`springBeanAndInjectionQualifiersMatchTextualOutputFlagOn` and
`conditionsRenderFromIndexMirrorsFlagOn` — both of the latter fail on
their FLAG-OFF assertions, because with no mirrors the seam declines
(D2) and the re-guess is the flag-off textual path
(`Optional[[]]`-answered conditions and `Optional[[prod]]`-answered
profiles observed flag-on for the same fixtures). Conclusion: blanket
fail-close is wrong; the conflict-conditioned flip (§2) keeps every
non-conflict path byte-identical, and the expected RED-run failure set
is exactly the two §4 pins.

**Spike 2 — per-shape reachability and today's answers (business-level
probes).**

- **P1 escape-spelled `@Profile("prod")`, sole bean, active binding
  row:** flag-off — profiles `[]`, certainty **DEFINITE** (textual
  blind: the wrong-by-golden answer). Flag-on — profiles `[]`
  (decline → re-guess), certainty **UNRESOLVED**, carried by the
  SLICE-1 QUALIFIER decline (`javacQualifierAbstention` on the
  candidate: the truncated `Profil` capture cannot pair the `Profile`
  mirror). The values flip adds its own evidence and cap on top.
- **P2 escape-spelled `@ConditionalOnProperty`:** silent presence-gate
  skip — `conditions=[]` both flags, no question asked; flag-on
  certainty UNRESOLVED (again via the qualifier decline).
- **P3 escape-spelled route annotations:** method-level
  `@Pat\u0068("/m")` — no route at all (method extraction is
  escape-blind, matching PLAN-197 §10's method-site boundary);
  class-level escape makes the class non-routeable (textual
  `quarkusClassPath`). No wrong route fact via escape spellings.
- **P4 nested shape:** flag-on `profiles=[inner, prod]` — the
  fabricated `inner` in the production answer; the qualifier seam does
  NOT decline on this shape (both occurrences pair), so nothing but
  the values seam can retire the fabrication. With an active metadata
  row the uncertainty is dispelled (`profileSelectionUnknown` false)
  and the ladder reaches DEFINITE with the fabricated evidence value —
  the cell-3 pre-fix state.

**Spike 3 — consumer geometry (code-derived, cited lines).**
`BoundedFrameworkModelQualifierSupport.profileMatches` returns TRUE/null,
never FALSE (profiles never exclude); `hasConditions`/
`profileSelectionUnknown` drive `uncertainMetadata` only; the
`activeTypeMatchDeclined` capture sits after the profile filter and
conditions filter nothing — §3.4's derivation.

## 10. Commit plan

PLAN_202_01 (this document) → adversarial plan-review round(s)
(REVIEW_202_plan_nn, findings folded here) → RED_202_01 (the §7 cells
failing + the two §4 pin edits, expected failure set stated) →
GREEN_202_01 (minimal fix) → REFACTOR_202_01 (if needed) →
EVIDENCE_202_01 (four-gate receipts + changed-line coverage) →
REVIEW_202_nn implementation review rounds to zero new addressable
findings → PR → CodeRabbit follow-up rounds per the #200 precedent.

## 12. CodeRabbit PR-review round (PR #208)

**CR-1 (MAJOR, `JavacFrameworkAnnotationValues.java:205-206`) — VALID.**
`conditionAnnotationsOutcome` returned `DECLINED` on the FIRST
ordinarily-declined condition name, skipping conflict detection on the
remaining names. Reachable masking shape (RED cell 11): an earlier-listed
`@ConditionalOnBean(name = "a\"b")` whose decoded-quote value makes the
mirror's render unusable (the D4 decline, the #48/#85-1 guard) sorts
before `ConditionalOnProperty` in `CONDITION_ANNOTATION_NAMES`; the
early ordinary-decline return then masked a nested
`@ConditionalOnProperty` occurrence-pair conflict, the textual re-guess
restored the fabricated `inner` (and the quote-bearing value), and no
`condition_mirror_unattributed` evidence or certainty cap fired — the
wrong-value channel this slice retires, reintroduced through the
ordering interaction.

Fix design (CodeRabbit's suggestion, adopted): ordinary declines become
STICKY FLAGS — the loop continues checking every name after an ordinary
decline, a conflict on ANY name still returns the fail-closed conflict
immediately, and the ordinary decline is returned only after every name
was checked and none conflicted. The ordinary-decline fallbacks are
preserved verbatim (cell 10's D3 unresolved-type boundary, the D4
render-unusable arm exercised by cell 11's masking decline, and the
flag-off arms — a set with ordinary declines and no conflict still
declines to the textual re-guess); the all-or-nothing set semantics are
unchanged. RED cell 11 (`earlierOrdinaryDeclineMustNotMaskALaterNameConflict`)
pins the masked shape end to end: fail-closed conditions, evidence,
UNRESOLVED cap, and the values-decline limitation.

Scope check (the AGENTS weakness rule): the analogous early-return in
`arguments()` is single-name (one annotation per question), so no
masking channel exists there; `conditionName` is per-name by
construction. The fix touches only the loop controller.

## 11. Confidence score

**0.86** (raised from 0.82 by the plan-review round: the proxy-lane
BLOCKER is closed with a cap + red-first cell, the producer merge
semantics are pinned per-block, and the regex-blindness manifestation
is enumerated). Residual risks: (i) the
presence-gate extension (§3.3) newly constructs evidence where today
is silence — zero suite impact expected (escape/whitespace spellings
only) but the RED run must confirm; (ii) the `BeanCandidate`
constructor growth under PMD; (iii) the producer-site cell's
arity/identity spelling must match the `producerQualifiers` precedent
exactly (the slice-1 `<init>`-spelling lesson); (iv) cell 3's pre-fix
DEFINITE depends on metadata-observed plumbing — if the ladder will
not reach DEFINITE on the fixture, the cell degrades to pinning
UNRESOLVED-with-evidence and the wrong-DEFINITE claim narrows to the
fabricated-evidence channel; (v) the proxy-lane cell (8) fixture needs
advisor-annotated target discovery plus proxy metadata plumbing —
the scaffolding exists (slice-1 e2e and proxy tests) but the exact
row shape must be lifted from an existing proxy test during RED.
