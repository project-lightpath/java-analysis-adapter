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
declines), the textual ladder answers exactly as today.

## 3. Design (RED targets)

### 3.1 The ONE ladder policy (TypeSupport)

`erasedRaw(spelling, file, scanner, shape)` inverts:

```
before: canonicalType(eraseGenericArguments(spelling), file, scanner).or(shape)
after:  shape.get().or(() -> canonicalType(eraseGenericArguments(spelling), file, scanner))
```

The shape supplier's eagerness becomes BY DESIGN (the shape is the primary
path); the index is memoized per context (`JavacSourceSymbolIndex.of`
CACHE), so the cost is map/stream work. Callers (all four consumption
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
hidden") must keep counting row-contract competitors. GREEN extends
`contractMatches`'s non-vacuum path with the SAME disjunct
(`associatedContractMatches`), so the arm runs whenever the requested
identity is shape-proven OR the textual resolution is empty (vacuum). The
arm's own `requestedShape.isEmpty() → false` guard keeps it vacuous at
shape-absent sites (flag-off byte-identity). The `forCertainty` split
(CodeRabbit 4724642492) is unchanged: the simple-name fallback stays
eligibility-only, so an added competitor can deflate certainty but never
establish it.

### 3.4 Explainability (the #62 channel shape)

When the requested shape is KNOWN and DIVERGES from the textual erased raw
(the flip condition), the injection fact's site evidence carries
`javacTypeShapeDivergence=true` and `javacTypeShape=<shape>`, and a
no-match fact's limitation names the javac-proven identity ("the injection
type resolves to <shape> per the javac index; no active bounded bean
candidate provides it"). The override is never silent — the slice-1/2
explainability precedent. No `JavacAbstentionEvidence` is constructed: the
shape is an ANSWER, not an abstention; the fail-closed family
(`qualifier_*`/`values_*`) is untouched.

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
run is the enumeration boundary: NO other existing test may change.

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
- **R3 — generics-retaining identity stays textual.** The shapes are
  erased; every generic-argument comparison (`contractMatchesType`'s
  generic arm, the producer generic tail) keeps the textual canonical
  ladder. Defect class: no javac proof of type arguments exists in the
  index; fail-closed alternative: none short of a parameterized-type
  index (recorded, not planned).
- **R4 — metadata ROW spellings resolve textually.** Row
  `candidateType`/`injectionType`/contract spellings resolve through the
  textual resolver in the injection/candidate file
  (`nonGenericRawEquals`, `erasedRawContractEquals`,
  `injectionTypesMatch`'s metadata arm). Defect class: external metadata
  name resolution by text (rows have no indexed declaration); the
  simple-name fallbacks are already competitor-safe (eligibility-only).
- **R5 — the candidate-side requested identity in
  `matchingBindings`/`applyBindingSelection`** re-derives
  `model.matches` per row set; it consumes the same flipped ladder, so no
  separate decision. `proxyTargetTypeMatches` stays repair-only (#89
  design; its textual TRUE arms are never overridden — untouched).
- **R6 — flag-off wrong answers remain.** The flag-off textual ladder
  keeps its JLS-wrong answers at divergent sites (the pinned goldens).
  Defect class: the opt-out contract (#66); fail-closed alternative: the
  flag itself.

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
   generics gate, §3.2).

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

**S2 — crude flip blast radius (scratch production mutation, reverted).**
`erasedRaw` inverted to shape-first + the §3.2 identity helper in
`contractMatches`/`metadataCandidateTypeMatches`:

- FIRST run: 1211 tests, **3 failures** — the two §4 pins PLUS
  `unresolvedContractCannotEstablishCertainty` (CR-8554): the
  shape-present path skipped the vacuum path's associated-row arm, so
  the ambiguous-contract producer LEFT the match set — a hidden
  competitor. This measured failure is the §3.3 design requirement.
- SECOND run (with §3.3): 1211 tests, **exactly the 2 §4 pin failures**
  — the enumeration boundary for §4. All e2e scenario pins,
  `JavacResolverAccuracyTest`, and every other suite cell green.
  Post-mutation probe re-runs: P1 flag-on no-match UNRESOLVED (wrong
  DEFINITE retired), P2 flag-on `callee=demo.Config#trueBean` (true bean
  recovered), P1/P2 flag-off byte-identical, P4 unchanged.

**S3 — JLS confirmation (javac scratch compile).**
`class Consumer extends Outer` with `import other.Inner` and a
`Consumer(Inner)` constructor compiles to `demo.Consumer(demo.Outer$Inner)`
— the inherited-member shadow over the single-type import is real, javac
ground truth (the AGENTS JLS 6.4.1 precedence list, rung 4 over rung 3).

## 10. Commit plan

PLAN_210_01 (this document) → adversarial plan-review round(s)
(REVIEW_210_plan_nn, findings folded here) → RED_210_01 (the §7 cells
failing + the two §4 pin edits, expected failure set stated) →
GREEN_210_01 (minimal fix: §3.1-§3.4) → REFACTOR_210_01 (if needed) →
EVIDENCE_210_01 (four-gate receipts + changed-line coverage) →
REVIEW_210_nn implementation review rounds to zero new addressable
findings → PR (title per the slice-1/2 pattern) → CodeRabbit follow-up
rounds per the #200/#208 precedent.

## 11. Confidence score

**0.84** — raised by the measured spikes: the wrong-DEFINITE channel is
probe-observed (S1-P1/P2), the blast radius is enumerated by two full
suite runs (exactly 2 sanctioned pin edits after the §3.3 coherence fix
the first run itself discovered), and the CR-8554 competitor interaction
was found and closed DURING planning rather than in review. Residual
risks: (i) the associated-arm extension (§3.3) runs at EVERY shape-known
site, not just divergent ones — measured green on the corpus, but its
eligibility widening (unresolvable row contracts counted as potential
competitors) is an accepted over-approximation the RED cells and review
must scrutinize; (ii) the divergence-evidence channel (§3.4) is new
surface — the attribute/limitation spelling must match the #62 channel
conventions exactly; (iii) the two pin RENAMES touch test names CI might
key on (none known — the java25-e2e lane's count guard was deprecated);
(iv) eager shape lookups change performance shape (memoized index; the
S2 suite runs completed in baseline-comparable time, but the large-archive
lane timing is watched at EVIDENCE).
