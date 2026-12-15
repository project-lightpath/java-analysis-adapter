# PLAN-268-CR — The CodeRabbit #283 review folds (6 findings: 1 Major, 5 minors)

CodeRabbit's full review of PR #283 (run d28b6abc, 19 files). Every
finding triaged against the tree below; the fixes consolidate into one
change. Per the review-comment protocol: each finding is verified, fixed
if valid, and answered inline; comments are NOT resolved without
authorization.

## 0. Triage receipts (verified in-tree at a72e830)

- **F1 (Major) — `Conditional`'s FQN is WRONG in the registry rows.**
  VERIFIED: `SourceMetadataScannerState:244` maps Conditional →
  `org.springframework.context.annotation.Conditional`; the six
  ConditionalOn* names live in
  `org.springframework.boot.autoconfigure.condition`. My #268 rows put
  ALL SEVEN names under the Boot package (`AnnotationSurfaceRegistry`,
  the `for (String condition : CONDITION_NAMES)` loop). Consequence:
  the correctly-spelled qualified
  `@org.springframework.context.annotation.Conditional(...)` DECLINES
  under the Quarkus arm (a FALSE_SILENCE regression vs the raw arm),
  and the nonexistent Boot namesake is the admitted identity (a
  wrong-identity fabrication risk). The Spring arm is unaffected (its
  merged map carries the Context FQN). The generated cells did not
  catch it because the oracle DERIVED from the same wrong row
  (self-consistent), and the support's `conditionFqn` repeated it —
  CodeRabbit F5's independence point is exactly this failure mode.
- **F2 (Minor) — the producer wildcard marker carries the TYPE
  identity, not the owner's.** VERIFIED: `producerValues` passes
  `methodIdentity(site.file().typeName(), ...)` as the site's member
  identity; the wildcard marker copies it
  (`javacProfileWildcardMember`), while the site's owner field already
  holds `ownerTypeFor(...)`. For a producer inside a nested type the
  marker names `Outer#make(...)` instead of `Outer$Factory#make(...)`.
  Visibility-only; the #202 abstention identity MUST keep its
  historical `file.typeName()` spelling (byte-identity).
- **F3 (Minor) — a resolved NO-ARGUMENT wildcard-bound condition fails
  the whole block closed.** VERIFIED by trace: wildcard import +
  `@ConditionalOnMissingBean` (no args, type RESOLVED via stub):
  canonical textual presence false (wildcard) → the `!present` arm →
  the mirror IS adopted (set-matching) but `mirrorAnswer` is EMPTY
  (no-args → empty explicit-value map) → UNPROVABLE conflict → the
  whole set fails closed (`condition_mirror_unattributed` + the #202
  UNRESOLVED cap). Pre-migration the raw arm kept the condition. A
  REGRESSION the migration introduced; the escape-spelling premise
  (textually ABSENT) does not hold for a VISIBLE wildcard occurrence.
- **F4 (Minor) — a nonempty set answer can be INCOMPLETE.** VERIFIED
  by trace: wildcard import + `@ConditionalOnClass` (resolved, mirror
  answers via `answeredConflict`) BESIDE `@ConditionalOnProperty`
  (unresolved, no mirror — skips): the Class-only answer is nonempty →
  `mirrorAnswered` → no re-guess, no marker → the Property evidence is
  silently dropped. Pre-migration the raw arm kept both. The axis-10a
  residual (marker silence) generalizes to EVIDENCE LOSS here.
- **F5 (Minor) — the test oracle is not independent for
  `Conditional`.** VERIFIED: the support's `conditionFqn` maps all
  seven names to the Boot package; `assertSpecInventory` checks the
  rows against it — a self-consistent oracle that F1 slipped through.
  Fixed by an independent per-name FQN map (Conditional → Context; the
  six others → Boot), cross-checked against
  `SPRING_BEAN_ANNOTATION_TYPES` rather than the rows.
- **F6 (Minor) — the cap pin accepts POSSIBLE where UNRESOLVED is
  required.** VERIFIED: the escape pin's guard asserts
  `assertNotEquals(DEFINITE, ...)`; the #202 cap at
  `BoundedFrameworkModel:469-473` requires UNRESOLVED exactly when
  `javacProfileAbstention` is present. Strengthen inside the guard.

## 1. The fixes

### 1.1 F1+F5 — the Conditional FQN correction

- `AnnotationSurfaceRegistry`: the two `Conditional` rows (CLASS +
  METHOD) carry `org.springframework.context.annotation.Conditional`;
  the six ConditionalOn* rows stay in the Boot package. Implementation:
  a per-name FQN map in the registry (`CONDITION_FQNS`, mirrors
  `SPRING_BEAN_ANNOTATION_TYPES`'s entries verbatim — asserted by a
  consistency cell, see 1.5) replacing the uniform `CONDITION_PKG`
  concatenation.
- `ConditionProfileSurfaceMatrixSupport.conditionFqn` becomes the
  INDEPENDENT per-name map (Context for Conditional, Boot for the six
  others) and `assertSpecInventory` cross-checks the production rows
  against it (and against `SourceMetadataScanner.canonicalSpringAnnotationTypes`
  where reachable) — the oracle no longer derives from the row under
  test for the FQN claim.
- The generators derive fixtures/stub paths from the row (automatic).
  The axis-10 sibling stays `ConditionalOnProperty` for every row
  except that row itself (`ConditionalOnExpression`) — unaffected.

### 1.2 F2 — the wildcard marker identity

`ValuesSite` gains a `wildcardIdentity` field: `addTypeCandidate`
passes `file.typeName()` (same as today); `producerValues` passes
`memberIdentity(scanner.ownerTypeFor(site.file(), site.method()),
method, arity)`. The marker construction (`ambiguityEvidence`) uses
`site.wildcardIdentity()`; the #202 abstention identity
(`valuesAbstention` + the `code`/member at producerValues:400-414) is
UNCHANGED (byte-identity). The RESOLUTION-268 "firstPresent
marker-identity merge" residual is superseded by this fix.

### 1.3 F3+F4 — the visible-wildcard occurrence arm (the unified fix)

Both findings share one root cause: the set-form core treats a
VISIBLE wildcard-bound simple occurrence like a capture-invisible one.
Fix in the set-form core ONLY (the Spring boolean form keeps its exact
armlist — byte-identity):

```
per name:
  present  = canonical textual set non-empty        (unchanged)
  rawVisible = !annotationOccurrences(block, name).isEmpty()   [new, set-form only]
  if present:            unchanged clean/mirror arms
  if !present:
    if mirror set-matching && mirrorAnswer present:
        answeredConflict (unchanged — the axis-10a shape)
    else if rawVisible && wildcardProbe(row):        [NEW trusted arm]
        evidence = the raw occurrence SOURCES; answeredConflict-state;
        (the trust-and-mark fold at the occurrence level)
    else if rawVisible && mirror set-matching:       [F3]
        declined (was: unprovable conflict)
    else if rawVisible:                              [F4]
        declined (was: skip)
    else:                  unchanged arms (skip / unprovable conflict —
                           the #202 §3.3 capture-invisible semantics)
```

- The `wildcardProbe` is `AnnotationSurfaceWildcard.canonicalAmbiguity`
  (the existing trust-and-mark probe: on-demand canonical import +
  shadow checks) — the LOOKALIKE shape (no canonical import) fails the
  probe → no trusted arm → the lookalike axis-1 decline is preserved.
- F3's shape (no-args resolved mirror): probe true → trusted arm →
  evidence = the raw source, no abstention, marker fires.
- F4's shape (unresolved Property beside answered Class): Property
  takes the trusted arm → its evidence JOINS the set answer (no
  decline → no CR-1 dominance interplay); the marker fires for
  Property (its mirror did not answer).
- Axis 9's main cell (unresolved wildcard import, no stub): trusted
  arm fires → evidence = source spelling (the same string the
  re-guess produced) → marker fires; the explicit-noncanonical and
  namesake controls fail the probe → skip → the empty answer → the
  re-guess (canonical sources, empty) → no marker. Unchanged.
- Axis 10a (both names answered from mirrors): unchanged, no marker.
- The escape shapes (raw-visible EMPTY): unchanged.

Marker wiring in `quarkusValues`: the marker loop now fires when the
outcome is empty (today) OR when the outcome answered but at least one
row has `wildcardProbe(row) && !(that row's mirror answered)` — i.e.
per-row, `mirrorAnswered(row) = uniqueMirror(mirrors, name, set).isPresent()
&& mirrorAnswer(...).isPresent()`. The re-guess fallback stays as the
empty-outcome path (still reachable via genuine declines).

New generated cells pin the two regressions (per condition row, both
scopes):
- **axis 12 (no-arg wildcard, stub root)**: wildcard import +
  `@{Name}` (no args) + the row's stub → evidence = the raw source
  `@{Name}`, NO `javacConditionAbstention`, marker
  `condition_values_wildcard_ambiguous` present. RED on the unfixed
  tree (the block fails closed).
- **axis 13 (mixed resolved+unresolved wildcard, stub root)**: wildcard
  import + `@ConditionalOnClass(String.class)` (stub) + `@{Name}("x")`
  (no stub for the probed name; the Conditional row probes with
  ConditionalOnClass as the resolved sibling and vice versa) → BOTH
  evidences present, no abstention, marker present. RED on the unfixed
  tree (the probed name's evidence dropped).

### 1.4 F6 — the cap pin strengthened

Inside the `javacProfileAbstention`-present guard:
`assertEquals(UNRESOLVED, fact.certainty(), ...)` (was assertNotEquals
DEFINITE). The guard itself stays JDK-conditional.

### 1.5 The consistency cells

- `registryRowsMatchTheIndependentRowInventory` (the existing test)
  gains nothing — but the ROW INVENTORY strings must flip:
  `CONDITION_CLASS/Conditional` FQN check happens in
  `registryRowsAreWellFormedAndUnique` — add a canonical-set
  cross-check: every condition/profile row's `canonicalFqns` equals
  `SourceMetadataScanner.canonicalSpringAnnotationTypes(simpleName)`
  (the Spring map IS the independent oracle for the FQNs). This is the
  machine check that would have caught F1.

## 2. What does NOT change

- The Spring boolean form's armlist (byte-identity; the trusted arm
  and rawVisible checks live in the set-form overload only).
- The #202 abstention codes, the CR-1 dominance controller, the #209
  mirror-answer chain, the aggregation pin.
- The lookalike/wildcard-control/mixed/leak axis expectations (traced
  above; the trusted arm cannot fire without the canonical on-demand
  import).

## 3. Gates and protocol

- TDD: the axis-12/13 cells land RED-first (they fail on the unfixed
  tree — the F3/F4 regression receipts), then GREEN with 1.3.
- Gates after: `make adapter-test` (zero failures), `make java-lint`
  (zero findings).
- Review: adversarial subagent loop on this plan (fresh reviewer each
  round, until zero actionable findings and confidence >90%), then the
  implementation loop to the same bar.
- Commit + push; reply inline to each CodeRabbit comment with the
  action taken. Comments are NOT resolved without authorization.
