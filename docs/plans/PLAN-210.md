# PLAN-210 — Javac-authority extraction, slice 4: matching-side authority

Issue: project-lightpath/java-analysis-adapter#210 (from the #197 umbrella;
slices 1-2 landed as PR #200 qualifier seam and PR #208 values seam). This
plan consolidates every seam feeding `BoundedFrameworkModel` matching and
certainty — the injection-fact type-identity ladder — into ONE authority
decision: **javac's resolved type shape is PRIMARY for erased raw type
identity; the textual resolver fills vacuums only.**

## 1. Scoping decision

**This PR flips the type-identity ladder from repair-only (PLAN-61 §3.4) to
shape-primary, on both sides of every matching disjunct that consumes an
erased raw identity.** The seams in the issue's inventory:

1. `JavacInjectionTypeShapes` + `FrameworkInjectionScanning` — the seam's
   PARTICIPATION rule inverts (shape first, textual vacuum-fill second);
   the seam's own decline guards (flag, arity, receiver, phantom, unique
   member, usable shape) are UNTOUCHED — a decline still means "javac has
   no proven shape", and the textual ladder then answers exactly as today.
   (Plan review round 3, finding 5: `FrameworkInjectionScanning` itself
   is NOT edited by this slice — the participation rule lives entirely
   in the TypeSupport/TypeMatching ladder; the scanning class is involved
   only through the `constructorInfos` guard the seam re-applies. The
   seam inventory names it because the issue's inventory groups the
   requested-side discovery with the shape seam.)
2. Bounded-model matching disjuncts — `BoundedFrameworkModelTypeMatching`
   / `MetadataMatching` / `MetadataState` / `TypeSupport`: the erased-raw
   ladder (`erasedRaw`), the contract `requested` identity, and the
   metadata-only `requested` identity become shape-primary; the
   associated-row competitor arm extends to the shape-known path.
3. `JavacAnnotationAccess` — **documented residual** (§5-R1), not flipped:
   its fallbacks are decline-shaped (correlation blocked/ambiguous →
   textual descriptor) with the #62 evidence channel already present on
   the seam-A path.

**Split line: NOT taken.** The measured blast radius (§9 spike S2) is one
coherent policy plus exactly two pin edits — one PR, per the issue's
"otherwise one PR" default.

Out of scope (unchanged from PLAN-197 §1 / PLAN-202 §1): TextLayer
hierarchy, `JavacMemberCorrelation` group-scoped rule itself,
`JavacProxyTargetTypeShapes` (#89 repair-only design, already guarded),
route scanning, advisory lane.

## 2. What "the divergence" means on this seam (measured, §9)

The textual resolver (`SourceMetadataScannerTextLayer14.resolveReferenceType`,
the 2-arg rung) resolves simple names by: explicit imports → same-package
selected files → on-demand selected files → java.lang. It has NO
nested-type / inherited-member rung (JLS 6.4.1/6.5: same-CU and inherited
member types beat single-type imports). javac resolves the truth. When both
answer and DIFFER, today the textual answer wins everywhere in the ladder
(PLAN-61 §3.4: "the both-present-divergent case keeps the pre-existing
textual answer — a documented residual"). Measured consequence (§9 S1):
a `@Component consumer extends Outer` injecting its own nested `Inner`
while the file also imports `other.Inner` yields, FLAG-ON, a **DEFINITE
fact on the WRONG callee** (`other.Inner#<init>`) while javac's index
holds the proof (`demo.Outer.Inner`) that the textual answer is wrong —
the wrong-DEFINITE and wrong-canonical-value classes the umbrella exists
to retire, on the one ladder the qualifier/values slices did not touch.

The flip set is exactly the divergent sites: where the shape and the
textual resolution AGREE (every mainline site), shape-first is
byte-identical by construction; where the shape is ABSENT (flag off,
declines), the textual ladder answers exactly as today. ONE deliberate
carve-out (plan review round 3, finding 3): §3.3a widens metadata-only
row counting at every shape-PRESENT site (including agreeing ones,
deflation-only — unresolvable simple row spellings become counted
competitors); that widening is sanctioned by §3.3a's derivation, not a
deviation from this section's claim.

## 3. Design (RED targets)

### 3.1 The ONE ladder policy (TypeSupport)

`erasedRaw(spelling, file, scanner, shape)` inverts:

```
before: canonicalType(eraseGenericArguments(spelling), file, scanner).or(shape)
after:  shape.get().or(() -> canonicalType(eraseGenericArguments(spelling), file, scanner))
```

The shape supplier's eagerness becomes BY DESIGN (the shape is the primary
path); the index is memoized per context (`JavacSourceSymbolIndex.of`
CACHE), so the cost is map/stream work. Multiplicity note (plan review
round 1, finding 4): `JavacInjectionTypeShapes.of` constructs a fresh seam
per supplier call and `producerCorrelation` is unmemoized, so
`candidateShape` runs O(candidates × parameters × ~3 ladder visits) where
pre-flip it ran only at vacuum sites — measured acceptable (both §9 S2
full-suite runs, WITH the eager mutation, completed in baseline-comparable
time); memoization per candidate (the `CONSTRUCTOR_SITES` WeakHashMap
precedent) is a REFACTOR-phase option only if EVIDENCE timing flags it. Callers (all four consumption
sites share this ONE policy, the PLAN-61 review-round-1 finding-5 rule):
`directTypeCompatibility` (both sides), `directTypesHaveDifferentRawTypes`
(both sides), `indexContract` (requested side), `injectionTypesMatch`
(source side).

### 3.2 The requested identity (TypeMatching + MetadataState)

`contractMatches` and `metadataCandidateTypeMatches` resolve `requested`
through a new shared helper (TypeSupport, package-private):

```
requestedIdentity(requestedType, file, scanner, requestedShape):
  !hasGenericArguments(requestedType) && requestedShape.isPresent()
      ? requestedShape                       // javac-proven identity
      : canonicalType(requestedType, ...)    // generics gate: erased
                                             // shapes never answer a
                                             // generic-retaining question
```

The generics gate is preserved verbatim (PLAN-61 §3.4: an erased shape
must not answer a generic-retaining textual semantics).

### 3.3 The associated-row competitor arm (TypeMatching)

Under a shape-proven requested identity the vacuum path
(`requested.isEmpty()`) no longer runs at divergent sites — but the
associated-row contract arm (CodeRabbit 4724438561: "a competitor is never
hidden") must keep counting row-contract competitors. Plan review round 1,
finding 1: the arm must NOT run unconditionally at every shape-known site
(`exactBindingSelection` grants DEFINITE on `selectedRows == 1 && matches
== 1` alone, BoundedFrameworkModel.java:377-379, without consulting
`typeMatchCertain` — an unconditionally widened match set could let a
candidate admitted only through the unresolvable-simple-name fallback
become a DEFINITE callee at AGREEING sites, where today it is not
eligible at all).

**Scope (the sole-authority condition):** the arm runs in the non-vacuum
path exactly when the shape is the SOLE authority for the requested
identity — `requestedShape.isPresent() && !hasGenericArguments(
requestedType) && !requestedShape.get().equals(textualErasedRaw)` where
`textualErasedRaw` is `canonicalType(eraseGenericArguments(requestedType),
file, scanner)` (possibly empty) — the generics gate is part of the
condition (plan review round 2, finding 1: the vacuum-path arm hard-gates
generics at TypeMatching.java:138, and the extension must not admit
erased row-contract comparisons for generic requests). This covers BOTH
shapes the S2 runs measured: the textual VACUUM (shape filled it —
today's vacuum path already runs the arm; the CR-8554 fixture is this
shape, so the scoping keeps it green) and the DIVERGENCE (shape overrode
a wrong textual raw — the flip's target). At AGREEING sites (textual raw
== shape) and for GENERIC requests the non-vacuum path is byte-identical
to today. The `forCertainty` split (CodeRabbit 4724642492) is unchanged:
the simple-name fallback stays eligibility-only.

**Residual derivation (plan review round 1, finding 1, option (a) + (b)
hybrid):** at sole-authority sites a candidate admitted ONLY through the
fallback can still be uniquely selected by a resolved binding row and
become DEFINITE via `exactBindingSelection`. Disposition: the selected
row is OBSERVED resolved-binding metadata that names this candidate for
this injection — independent external evidence vouching for the callee
(the grant's design: it trusts selection metadata over type inference,
and has never consulted `typeMatchCertain`). The vacuum-site half of
this exposure is pre-existing and unchanged; the divergence-site half is
new but carries the same vouching evidence. Recorded here as an accepted
over-approximation; the fallback stays eligibility-only so it can never
reach DEFINITE through `exactCandidateSelection`/`exactActiveSet` (both
consult `typeMatchCertain`, whose `forCertainty` arm requires the row
contract to RESOLVE).

### 3.3a The metadata-only row arm under a shape-proven identity
(MetadataState, plan review round 1, finding 3)

`indexMetadataMatch`'s textual-vacuum gate ("the row side is the TEXTUAL
arm only... the disjunct fires ONLY when the requested side is a textual
VACUUM", MetadataState.java:134-157) is RELAXED to a shape-presence gate:
when `requestedShape` is present, row spellings are compared against the
shape through the SAME `nonGenericRawEquals` policy (eligibility
fallback on) regardless of the textual vacuum — at sole-authority sites
the textual raw is empty or wrong, so the textual row arms cannot vouch
for the TRUE-identity competitors the shape proves. Safety derivation:
`metadataOnlyCandidates` feeds ONLY competitor counting
(`eligibleCandidateCount`, `metadataOnlyCandidatesInactive`) — metadata
-only rows never become callees and never establish certainty, so
counting MORE of them strictly DEFLATES certainty (the opposite of the
§3.3 match-set direction; the reason the two arms get opposite
treatments). At AGREEING shape-known sites the relaxation additionally
counts rows with unresolvable simple spellings (the `nonGenericRawEquals`
fallback) — same deflation-only direction, derived safe. The
resolved-to-WRONG-type row spelling (a row spelling that textual-resolves
to the divergent textual identity at a sole-authority site) stays
excluded — R4's textual row-resolution residual, with this manifestation
recorded there.

### 3.4 Divergence evidence and the generic-identity cap

The divergence predicate (ONE computation, in
`injectionFactsForParameter`, next to the existing `requestedShape`;
plan review round 5, finding 1 — the empty-case policy is EXPLICIT):

```
requestedShape.isPresent()
  && textualErasedRaw.isPresent()                 // a vacuum is NOT a
  && !requestedShape.get().equals(                // divergence: the shape
       textualErasedRaw.get())                    // filled it, javac
                                                  // disproved nothing
```

where `textualErasedRaw` is `canonicalType(eraseGenericArguments(
parameter.type()), injection.file(), scanner)` (the shared §3.3
computation). A literal `!shape.equals(textualRaw.orElse(null))` sketch
would classify every vacuum site as divergent — WRONG evidence on the
repair channel (S1-P4) and a false-premise generic cap; the presence
check is load-bearing.

- **Evidence:** on a divergent site the injection fact's site evidence
  carries `javacTypeShapeDivergence=true` and `javacTypeShape=<shape>`,
  and a no-match fact's limitation names the javac-proven identity.
  Plain fact attributes (the `javac`-prefixed camelCase convention), NOT
  `JavacAbstentionEvidence` — the shape is an ANSWER; the fail-closed
  family is untouched; no `scan.diagnostics()`. Attached through
  `injectionSiteAttributes` (where `javacCompetitorQualifierDeclined`
  rides today; attached unconditionally including the no-match path).
- **Shared helper (plan review round 3, finding 6; round 5, finding 1):**
  the divergence predicate and the §3.3 sole-authority condition derive
  the SAME `textualErasedRaw`; GREEN computes it through ONE
  package-private helper on TypeSupport (used by `contractMatches`'s
  scoping, the §3.4 predicate/cap, and the §3.4a row-ambiguity
  detection). The helper shares the COMPUTATION only — the two
  consumers apply DELIBERATELY OPPOSITE empty-case policies, and the
  helper's contract states both: §3.3's sole-authority INCLUDES vacuums
  (`textualErasedRaw.map(shape::equals).orElse(true)`-negated — the
  vacuum is a sole-authority site because the textual ladder answered
  nothing), while §3.4's divergence EXCLUDES them
  (`textualErasedRaw.isPresent() && !shape.equals(textualErasedRaw.get())`
  — javac must DISPROVE a non-null textual answer). The §3.3 sketch's
  `String`-vs-`Optional` comparison is likewise resolved by these
  explicit forms.
- **Generic-identity cap (plan review round 1, finding 2):** a
  generic-retaining request at a divergent site keeps its WRONG textual
  canonical identity (§3.2 generics gate — the erased shape cannot
  answer the type arguments), and `typeMatchCertain`'s contract arm
  compares against that wrong identity (TypeMatching.java:72-77,
  204-208) — a wrong-DEFINITE channel that survives the flip. The
  divergence predicate already disproves the identity's RAW, so the
  whole generic comparison is unproven: `certainty(...)` caps at
  UNRESOLVED for a divergent generic request (before `uncertainMetadata`,
  after the slice-1/2 caps), with the §3.4 evidence and a dedicated
  limitation arm ("the injection type's raw identity is javac-disproven;
  the generic identity is unverified"). Non-generic divergent requests
  need NO cap: the ladder itself is truthful (the shape answers the
  identity, §3.1/§3.2).

### 3.4a Type-ambiguous binding rows (plan review round 3, finding 1)

The §3.1 flip changes `injectionTypesMatch`'s SOURCE side (shape-first)
inside `matchingBindings`' row filter. At a sole-authority site, a
binding row that matches owner+member+parameterIndex but whose
`injectionType` spelling fails the type filter is dropped from
`bindingRows`. Both drop directions derive:

- *Vouching rows dropped* — `exactBindingSelection` denied: deflation,
  safe. (This drop is the mechanism that retires the S1-P1
  wrong-DEFINITE: the wrong bean's vouching row stops vouching.)
- *Deselecting rows dropped* (`selected()==FALSE`/`active()==FALSE`) —
  the all-deselected early return (BoundedFrameworkModel.java:305-308)
  no longer fires, matches survive, and `exactCandidateSelection` can
  grant DEFINITE where HEAD emitted no fact at all: a fabricated-fact
  channel. Runtime-observed rows denote the TRUE (javac) injection;
  their loose type spellings must not silently erase a deselection.

GREEN: at a sole-authority site, a binding row that is **newly dropped**
by the flip — it passes the owner/member/parameterIndex (null-tolerant)
/qualifier/candidate-link filters AND passed the PRE-FLIP textual
`injectionTypesMatch`, but fails the shape-first type filter — marks the
parameter `javacBindingRowTypeAmbiguous` (plan review round 4, finding 1:
the predicate must require the row to have been in HEAD's `bindingRows`;
a row that failed the type filter at HEAD too changed nothing and must
not cap). The row is still dropped from `bindingRows` (no row-semantics
change, no overload cross-talk), but `certainty(...)` caps at UNRESOLVED
— in the UNRESOLVED cap block, before the `activeTypeMatchDeclined`
POSSIBLE arm (plan review round 4, finding 2) — with the §3.4 evidence
channel and a dedicated limitation arm in `limitation()`, placed before
the generic UNRESOLVED string (the slice-2 valuesDeclined
specific-before-generic precedent; the §3.4 NO-MATCH arm lives in the
inline no-match string where `activeTypeMatchDeclined` has its arm —
plan review round 4, finding 3): "a binding row for this injection has
an unresolved type spelling; its selection state is unknown". Where HEAD
emitted a no-match fact (the all-deselected early return), the flip
emits it UNRESOLVED-and-explained instead — the AGENTS visibility
principle over silent suppression. Second manifestation (stated, plan
review round 4, finding 1): a site where a selecting row coexists with a
newly-dropped deselecting row was DEFINITE at HEAD and becomes
UNRESOLVED — principled (the runtime-observed deselection is evidence
against the match) and deflation-safe. RED cell 10 pins the deselecting
shape; §3.4a's own blast radius is measured by the S2d run (§9) before
GREEN, since S2c predates it.

**The newly-ADMITTED row direction (plan review round 5, finding 2 —
enumerated per AGENTS):** the flip also ADMITS rows that failed HEAD's
textual type filter and pass the shape-first one (a row whose
`injectionType` names the TRUE shape, rejected at HEAD because HEAD
compared against the wrong textual raw). Admission arises only at
DIVERGENT sites — at vacuum sites the pre-flip `erasedRaw` already
returned the shape (the #61 repair, `textual.or(shape)`), so the row
sets are identical there. An admitted SELECTING row is observed
selection vouching for a true-identity candidate — exactly the S1-P2
recovery the flip exists to grant, under the same vouching trust as the
accepted §3.3 residual. An admitted DESELECTING row (or one whose
candidate is unknown/inactive) fires the all-deselected early return
(BoundedFrameworkModel.java:305-308) or filters the `selectedRows`
branch (288-303) — evidence-backed deflation, never fabrication.

### 3.5 Flag semantics

`flpath.java.symbolindex=false` → the seam is empty → no shape anywhere →
every ladder arm answers textually, byte-identical to today (the §9 S2
counterfactual: the crude first mutation broke zero flag-off cells). The
opt-out golden (#66) stays non-vacuous: the flag-off wrong-but-golden
textual answers are pinned in the RED cells and the two edited pins.

## 4. Pin disposition (sanctioned test edits, enumerated)

Exactly TWO existing tests change, both in
`JavacInjectionContractMigrationTest`, both CHARACTERIZATION pins of the
residual this slice flips (they pin the JLS-WRONG textual answer as
"documented residual"):

1. `samePackagePopulatedRungKeepsTextualAnswer` (D8 populated twin) —
   renamed `samePackagePopulatedRungYieldsToNestedShape`: the flag-on arm
   moves from "callee contains itemBean" (the JLS-wrong answer: the
   consumer injects its own nested `demo.Consumer.Item`, not
   `demo.Item`) to the javac answer (no-match UNRESOLVED — nothing
   provides `demo.Consumer.Item`; the divergence evidence pins per §3.4).
   The flag-off golden ("the same-package rung answers textually") is
   UNCHANGED.
2. `javaLangRungKeepsTextualAnswerForNestedShadow` (D10) — renamed
   `javaLangRungYieldsToNestedShadow`: same move (the consumer injects its
   own nested `String`, not `java.lang.String`; `stringBean` must never be
   the flag-on callee). Flag-off golden UNCHANGED.

**The deliberate decision (issue AC):** these pins pinned textual
fallback as correctness where the pinned answer is JLS-WRONG (their own
comments say so: "the JLS-wrong nested-type resolution is a documented
residual"). The flip reverses that decision with the slice-1/2-style
argument: (i) the textual callee is a WRONG canonical value flowing into a
potentially-DEFINITE fact; (ii) the safety the pins protected (an answer
at all) is preserved flag-off and at every agreeing site; (iii) the lost
flag-on match (itemBean/stringBean) is the accepted completeness cost of
the true identity — no bean actually provides the nested type. The §9 S2
runs (BOTH the §3.1/§3.2 run and the S2c full-design run: §3.3 scoping +
§3.3a + §3.4 cap) are the enumeration boundary: NO other existing test
may change.

## 5. Documented residuals (defect class + fail-closed alternative)

- **R1 — `JavacAnnotationAccess` ambiguous/comment fallbacks stay
  textual.** `methodDescriptor` falls back to the textual descriptor when
  the file declares multiple types (a name+arity correlation cannot prove
  which declaration a textual method belongs to) or the parameter list
  carries comment text; the seam-A decline evidence (#62) rides the
  outcome, but the textual descriptor itself is unproven. Defect class:
  a textual descriptor that mismatches a row's `methodDescriptor` drops
  the row from `matchingBindings` — a hidden-competitor channel for
  `exactBindingSelection`. Fail-closed alternative (follow-up candidate):
  when the descriptor is not javac-correlated, do not let a descriptor
  MISMATCH exclude a row (trust equality only when proven). Not flipped
  here: it changes row-filtering semantics beyond the type-identity
  ladder (one authority decision per PR).
- **R2 — `injectionParameters` parity guard stays silent.**
  `raws.size() != textual.size()` declines the index correlation for the
  site (fail-closed to the textual parameter list) with NO evidence
  channel. Defect class: invisible decline (PLAN-61's participation
  design: a decline IS the textual fallback); measured unreachable in the
  corpus (§9 S1-P3: the comma-in-annotation-value shape keeps parity).
  Fail-closed alternative: a `ParametersOutcome`-style abstention —
  follow-up candidate if a parity-breaking shape is ever measured.
- **R3 — generics-retaining identity stays textual (amended, plan review
  round 1, finding 2).** The shapes are erased; every generic-argument
  comparison (`contractMatchesType`'s generic arm, the producer generic
  tail) keeps the textual canonical ladder. Defect class: at a DIVERGENT
  site a generic request keeps its WRONG textual identity (the shape
  disproves the raw but cannot answer the arguments) — a wrong-DEFINITE
  channel through `typeMatchCertain`'s contract arm; the §3.4 generic
  -identity CAP closes the certainty half (UNRESOLVED, never DEFINITE)
  and the residual is the lost/deflected match, not the certainty.
  Fail-closed alternative beyond the cap: a parameterized-type index —
  recorded, not planned.
- **R4 — metadata ROW spellings resolve textually (amended, plan review
  round 1, finding 3; round 3, finding 1).** Row
  `candidateType`/`injectionType`/contract spellings resolve through the
  textual resolver in the injection/candidate file
  (`nonGenericRawEquals`, `erasedRawContractEquals`,
  `injectionTypesMatch`'s metadata arm). Defect class: external metadata
  name resolution by text (rows have no indexed declaration); the
  simple-name fallbacks are already competitor-safe (eligibility-only,
  and §3.3a extends the shape-known row counting so UNRESOLVABLE simple
  spellings are counted). MANIFESTATIONS, enumerated per AGENTS:
  (i) a row spelling that textual-resolves to the WRONG type at a
  sole-authority site (e.g. a row spelling `Inner` that resolves to the
  divergent `other.Inner` when the true identity is `demo.Outer.Inner`)
  is EXCLUDED from competitor counting — a hidden-competitor channel
  for `exactCandidateSelection`; declined because counting a row
  against a resolution its spelling actively contradicts would
  fabricate competitors in the opposite direction (the fail-closed
  alternative: row-side shape comparison when the row's bean is itself
  indexed — the `matchingCandidateMetadata` path already does this —
  while metadata-ONLY rows have no index twin by construction);
  (ii) the §3.1 flip drops type-filter-failing rows from `bindingRows`
  in BOTH directions — vouching-row drops are safe deflation (and the
  mechanism that retires the S1-P1 wrong-DEFINITE), while
  DESELECTING-row drops would fabricate facts against observed
  deselection — closed by the §3.4a type-ambiguous cap, not accepted.
- **R5 — the candidate-side requested identity in
  `matchingBindings`/`applyBindingSelection`** re-derives
  `model.matches` per row set; it consumes the same flipped ladder, so no
  separate decision. `proxyTargetTypeMatches` stays repair-only (#89
  design; its textual TRUE arms are never overridden — untouched).
- **R6 — flag-off wrong answers remain.** The flag-off textual ladder
  keeps its JLS-wrong answers at divergent sites (the pinned goldens).
  Defect class: the opt-out contract (#66); fail-closed alternative: the
  flag itself.
- **R7 — divergence is undetectable at shape-DECLINED sites (plan review
  round 2, finding 4).** `requestedShape` returns empty on explicit
  receiver parameters, unique-member lookup ambiguity or overload arity
  mismatch, and the phantom-constructor count mismatch
  (JavacInjectionTypeShapes.java:56-58, 90-109). At such sites a wrong
  textual identity stands unchallenged: no divergence evidence, no §3.4
  generic cap. Defect class: seam declines with no disproof signal (the
  participation rule: a decline IS the textual fallback — javac asserted
  nothing). Fail-closed alternative: none short of fixing the decline
  causes themselves (each guarded for misattribution-prevention
  reasons); pre-existing, unchanged by this slice.

## 6. Defect oracle

The frozen record `spike/results/javac-symbol-resolver-observation.json`
stays byte-stable; `JavacResolverAccuracyTest` untouched and green (it ran
green inside both §9 S2 suite runs). The wrong-canonical defect class
(AN/TS cells: `demo.Route`, `demo.$Mark`, `demo.Über`, `demo.Outer.Inner`
— javac right, textual capture wrong) is exactly the divergence this flip
resolves in the matching ladder: those cells measure the resolver's
inability to see nested/non-ASCII/`$` spellings; the ladder now prefers
the javac resolution wherever the seam proves one.

## 7. Pyramid invariant / control-objective tie

Business-level only: RED cells in a new
`JavacTypeShapeAuthorityTest` (the slice-1/2 test classes are the shape
precedent — same fixture scaffolding, `@Isolated`/`SAME_THREAD` flag
discipline):

1. `nestedShadowWrongBeanCannotFabricateDefinite` — the §9 S1-P1 shape
   (consumer extends Outer, imports other.Inner, injects `Inner`; only
   the WRONG bean `other.Inner` exists, with an active binding row):
   flag-on NEVER emits `other.Inner` as callee; no-match UNRESOLVED with
   the divergence evidence (§3.4) and the javac-proven identity in the
   limitation.
2. `nestedShadowFlagOffKeepsTheTextualGolden` — flag-off: the textual
   `other.Inner` DEFINITE answer is the documented golden (the slice-1
   "Fo" precedent), no divergence evidence.
3. `trueBeanRecoveredUnderDivergentIdentity` — the S1-P2 shape (a
   `@Bean Outer.Inner trueBean()` producer exists): flag-on callee is the
   TRUE bean, never `other.Inner`; the wrong bean is not in the match
   set.
4. `competitorRowCountedUnderShapeIdentity` — a metadata-only row for the
   TRUE identity (`demo.Outer.Inner`) is COUNTED as an eligible
   competitor at a divergent site (the hidden-competitor lesson, PR #200
   CR-1): with the true bean matched, certainty stays POSSIBLE, never an
   unopposed DEFINITE.
5. `candidateSideDivergenceYieldsToShape` — a producer whose return-type
   spelling diverges (producer declared in a class extending `Outer`
   with `import other.Inner`, returning `Inner`): the candidate's raw
   identity is the shape, so it matches a `demo.Outer.Inner` injection.
6. `plainSiteIsUnchangedFlagOn` — no-decline control: plain fixture,
   both flags byte-identical answers, no divergence evidence.
7. `vacuumRepairStillWorks` — the §9 S1-P4 control: escape-spelled
   parameter TYPE (`Gr\u0065eter`) keeps the flag-on vacuum-fill repair
   (callee `demo.Greeter`), flag-off golden unchanged.
8. `genericRequestKeepsTextualIdentity` — a generic requested type at a
   divergent-capable site keeps the textual canonical identity (the
   generics gate, §3.2) AND the §3.4 generic-identity cap: the fact is
   UNRESOLVED with the divergence evidence — never a DEFINITE built on
   the disproven raw (plan review round 1, finding 2).
9. `soleAuthorityRowCompetitorsAreCounted` — plan review round 1,
   findings 1/3: at a divergent site with the true bean matched, an
   unresolvable-simple-spelling metadata-only row for the true identity
   is COUNTED (§3.3a) — certainty stays POSSIBLE, never an unopposed
   DEFINITE; and at an AGREEING site the match set is byte-identical to
   flag-on-today (the §3.3 scoping: no fallback-admitted callee at
   agreeing sites).
10. `deselectedRowWithTypeAmbiguousSpellingCannotFabricateAFact` — plan
    review round 3, finding 1: at a divergent site, a binding row that
    matches owner+member+index but whose `injectionType` spelling fails
    the (shape-first) type filter AND carries `selected=false`: the
    pre-fix flip would emit a DEFINITE fact the row's deselection should
    have suppressed; the §3.4a cap keeps the fact UNRESOLVED with the
    `javacBindingRowTypeAmbiguous` evidence and the dedicated
    limitation.

Plus the two §4 pin edits (their flag-on arms flip; flag-off goldens
retained). UT coverage: the new branches (shape-first helper, identity
helper, associated-arm extension, divergence evidence) are exercised
through these cells and the edited pins; the 85.0 line floor is the
regression gate; changed-production lines target ≥90% (owner direction).

## 8. Gates (after every item, per AGENTS.md)

- `make adapter-test` — zero failures.
- `make java-lint` — zero findings (pinned Temurin 17.0.21.1).
- `make adapter-coverage` — JaCoCo-native 85.0 line floor (#190).
- `make e2e-test` — scenario pins green (ran green inside both §9 S2
  suite runs; re-run at EVIDENCE).
- No new `scan.diagnostics()` anywhere (scan-global blast radius): the
  divergence rides fact attributes only — stated in the GREEN commit
  message.

## 9. Planning spikes (measured 2026-12-08, scratch probes, not committed)

**S1 — business-level probes (scratch `Scratch210SpikeTest`, deleted).**

- **P1 nested-shadow, wrong bean only:** flag-ON today:
  `callee=other.Inner#<init> certainty=DEFINITE` — the wrong-DEFINITE,
  wrong-canonical channel, WITH the index holding the disproving shape.
  Flag-off: same wrong answer (the textual golden).
- **P2 same + true producer bean:** flag-on today: still
  `DEFINITE callee=other.Inner` — the true bean invisible (lost fact)
  AND the wrong callee DEFINITE.
- **P3 comma-in-annotation-value parameter** (`@Foo("a,b") Greeter g`):
  parameter parse and raw/textual size parity HOLD (qualifier `Foo`,
  type `Greeter`; index correlation engaged) — the R2 parity guard is
  unreachable on this shape.
- **P4 escape-spelled parameter TYPE (control):** flag-on today:
  `callee=demo.Greeter` (the vacuum-fill repair works); flag-off:
  unresolved (textual blind). The flip must not touch this — verified
  unchanged post-mutation.

**S2 — crude flip blast radius (scratch production mutations, reverted).**
`erasedRaw` inverted to shape-first + the §3.2 identity helper in
`contractMatches`/`metadataCandidateTypeMatches`:

- FIRST run: 1211 tests, **3 failures** — the two §4 pins PLUS
  `unresolvedContractCannotEstablishCertainty` (CR-8554): the
  shape-present path skipped the vacuum path's associated-row arm, so
  the ambiguous-contract producer LEFT the match set — a hidden
  competitor. This measured failure is the §3.3 design requirement.
- SECOND run (with the unconditional §3.3 form): 1211 tests, **exactly
  the 2 §4 pin failures**.
- **S2c (plan review round 2, finding 2 — the full amended design):**
  §3.3 SCOPED to the sole-authority condition (generics-gated) +
  §3.3a's indexMetadataMatch relaxation (shape-presence gate, row
  counting widened at every shape-present site) + the §3.4
  generic-identity cap: 1207 + 1 + 203 executions, **exactly the 2 §4
  pin failures** — the round-1/2 amendments are measured
  corpus-neutral. Post-mutation probe re-runs: P1 flag-on no-match
  UNRESOLVED (wrong DEFINITE retired), P2 flag-on
  `callee=demo.Config#trueBean` (true bean recovered), P1/P2 flag-off
  byte-identical, P4 unchanged.
- **S2d (plan review round 4, finding 1 — §3.4a with the tightened
  newly-dropped predicate, measured 2026-12-09):** the FULL design
  (S2c + §3.4a's detection — owner/member/index/qualifier/candidate
  -link-passing rows that passed the pre-flip textual type filter and
  fail the shape-first one, at sole-authority sites — and its UNRESOLVED
  cap): 1207 + 1 + 203 executions, **exactly the 2 §4 pin failures**.
  The complete §3.1-§3.4a design is measured corpus-neutral; the RED
  cells and the 2 pin edits are the entire expected behavior delta.

**S3 — JLS confirmation (javac scratch compile).**
`class Consumer extends Outer` with `import other.Inner` and a
`Consumer(Inner)` constructor compiles to `demo.Consumer(demo.Outer$Inner)`
— the inherited-member shadow over the single-type import is real, javac
ground truth (the AGENTS JLS 6.4.1 precedence list, rung 4 over rung 3).

**S4 — array/varargs spelling parity (to run before GREEN, plan review
round 2, finding 5).** Inspection says both divergence-predicate arms
normalize identically (varargs → `Foo[]`, arrays → `raw + "[]"`, shapes
render dotted `canonical[]`), but AGENTS forbids inspection-only
verification of name arithmetic: one scratch probe (array-typed and
varargs injection parameters at agreeing and divergent nested sites)
must confirm the predicate classifies them correctly before GREEN.

## 10. Commit plan

PLAN_210_01 (this document) → adversarial plan-review round(s)
(REVIEW_210_plan_nn, findings folded here) → RED_210_01 → GREEN_210_01
(minimal fix: §3.1-§3.4a; the CodeRabbit 4724039692 guard's INEQUALITY
disjunct is structurally dead post-§3.1 and is removed with a comment
pointing at §3.1 — the `requestedShape.isEmpty() → decline` disjunct
STAYS: at shape-declined sites the textual raw is present and must not
build an index match against `contractShapes` (plan review round 3,
finding 2); GREEN also amends `JavacInjectionTypeShapes`'s participation
-rule javadoc to the shape-first semantics, the PLAN-197 §3.2.1
no-falsified-invariant precedent, round 3 finding 4) → REFACTOR_210_01
(if needed) → EVIDENCE_210_01 (four-gate receipts + changed-line
coverage) → REVIEW_210_nn implementation review rounds to zero new
addressable findings → PR (title per the slice-1/2 pattern) →
CodeRabbit follow-up rounds per the #200/#208 precedent.

**RED_210_01 expected failure set (plan review round 2, finding 3):**
failing at HEAD — cells 1, 3, 4, 5, 8, 9 (divergent half), 10, + the two
§4 pin edits (D8p, D10); green-at-HEAD regression guards, committed in
RED and labeled as such — cells 2, 6, 7, and cell 9's agreeing-site
half. The S4 array/varargs probe runs before GREEN (its outcome may add
a RED cell; if so, the addition is disclosed in the GREEN message).

## 12. CodeRabbit PR-review round (PR #215)

**CR-1 (MAJOR, `BoundedFrameworkModelTypeSupport.java` — the generic
tail of `directTypeCompatibility`) — VALID.** Triage (Engram-grounded,
probe-observed red-first): a fully-qualified GENERIC request (textual
raw agrees with the shape, so the §3.4 requested-side cap does not
apply) plus a shadow-spelled producer (return `Inner<String>` in a
class extending `Outer` with the shadow import: textual raw
`other.Inner`, javac shape `demo.Outer.Inner`) whose active row
declares the TRUE contract `demo.Outer.Inner<java.lang.String>`.
Post-§3.1 the raws compare EQUAL (both shapes), the generic tail
compares the DISPROVEN textual full identities into a definite FALSE,
and the equal raws keep `directTypesHaveDifferentRawTypes` false — so
`matches()` rejects the producer WITHOUT the contract arm, its
(represented) row leaves the metadata-only count too, and a clean
second producer carries an unopposed DEFINITE: the hidden-competitor
wrong-DEFINITE class (the PR #200 CR-1 lesson) on the candidate-side
generic tail.

Fix design (CodeRabbit's suggestion — treat the generic comparison as
UNKNOWN when it relies on a javac-disproven candidate raw):
`candidateRawDisproven` (shape present, textual raw present, unequal —
a vacuum is NOT a disproven raw) guards the generic tail: the
comparison returns null, eligibility falls to the contract arm (the
row contract resolves independently and retains the competitor), and
`typeMatchCertain` cannot grant through a null direct compatibility.
RED cell 12 (`genericCompetitorWithDisprovenCandidateRawStaysVisible`)
reproduced the unopposed DEFINITE verbatim; post-fix both producers
stay visible at POSSIBLE. The requested-side analog (a divergent
requested raw making the generic identity wrong) stays covered by the
§3.4 generic cap and R3's lost-match residual — the cap fires exactly
there, which is why CR-1's shape needed the requested side clean.

Scope check (the AGENTS weakness rule): the guard sits only in the
producer generic tail — the one place a disproven raw feeds a DEFINITE
negative; the non-generic arms compare the (now shape-first, truthful)
raws directly, and `directTypesHaveDifferentRawTypes` is unreachable
behind a null direct compatibility.

## 11. Confidence score

**0.87** — raised by the plan-review round (findings 1-4 addressed: the
§3.3 associated arm is scoped to the sole-authority condition so
agreeing sites stay byte-identical while the CR-8554 vacuum shape keeps
its competitor counting; the generic-identity divergence channel is
capped with a RED cell; the metadata-row counting gap is closed with a
deflation-only safety derivation; the seam multiplicity is noted with a
measured-acceptable claim). The wrong-DEFINITE channel is probe-observed
(S1-P1/P2), the blast radius is enumerated by two full suite runs
(exactly 2 sanctioned pin edits after the §3.3 coherence fix the first
run itself discovered), and the CR-8554 competitor interaction was found
and closed DURING planning rather than in review. Residual risks: (i)
the §3.3a row-counting relaxation runs at every shape-present site —
derived deflation-only, but the RED cells and implementation review must
verify no `metadataOnlyCandidates` consumer becomes a callee or
certainty grant; (ii) the divergence-evidence channel (§3.4) is new
surface — the attribute/limitation spelling must match the #62 channel
conventions exactly; (iii) the two pin RENAMES touch test names CI might
key on (none known — the java25-e2e lane's count guard was deprecated);
(iv) eager shape lookups change performance shape (measured acceptable
in both S2 runs; memoization is a REFACTOR option).
