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
- **Blast radius (plan-review round 1, finding 1 — the generators are
  NOT automatic):** every stub cell that hard-codes the Boot DIRECTORY
  for the probed name (axis 10/11 in
  `GeneratedConditionSurfaceMatrixTest`) derives the path from
  `row.canonicalFqn()` instead — the Conditional row's stub lands in
  `org/springframework/context/annotation/Conditional.java` (a
  Context package declared from a Boot-path file never resolves). The
  axis-10/11 wildcard cells write BOTH wildcard imports
  (`import <row.pkg()>.*; import <siblingFqn-pkg>.*;`) so the
  cross-package sibling (Boot ConditionalOnProperty beside the
  Context Conditional row) still resolves; same-package rows write
  the import once (or twice — harmless). The axis-10 sibling stays
  `ConditionalOnProperty` for every row except that row itself
  (`ConditionalOnExpression`).

### 1.2 F2 — the wildcard marker identity

`ValuesSite` gains a `wildcardIdentity` field: the class-candidate
site (`FrameworkBeanScanning:77-83`) passes `file.typeName()` (same
as today); `producerValues:354-384` passes
`memberIdentity(scanner.ownerTypeFor(site.file(), site.method()),
method, arity)`. The marker construction (`ambiguityEvidence`) uses
`site.wildcardIdentity()` — BOTH value families (the profile arm
reads the same site field). The #202 abstention identity
(`valuesAbstention` + producerValues' own `code`/member spelling) is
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
        [SUPERSEDED by §4.2 pass-2 N2: the tag is ORDINARY evidence —
        answeredConflict is reserved for mirror-provable conflicts]
    else:                  unchanged arms — including the probe-FALSE
                           raw-visible shapes (explicit noncanonical
                           imports, in-file shadows): SKIP, exactly as
                           today (plan-review round 1, finding 3: a
                           skip->declined arm would create a new
                           CR-1 fail-close class; F4's shape takes the
                           trusted arm, so the extra arm is dropped)
```

**Threading (plan-review round 1, finding 5):** the shared core's
signature gains two parameters — `rawVisibleSources`
(`List<String>` or null) and `probeFired` (boolean, precomputed by the
caller). The Spring boolean overload passes `(null, false)` — its
armlist is untouched, byte-identical — and its javadoc plus the
set-form javadoc are revised to name the split (the shared core is no
longer "byte-identical between both forms"; the Spring FORM's behavior
is).

**Dedup semantics (plan-review round 1, finding 4):** the trusted
arm's evidence flows through the CR-1 controller, which dedups the
union (`LinkedHashSet`); the re-guess channel keeps the no-dedup
aggregation pin. A repeated wildcard spelling therefore dedups in the
trusted-arm channel — a DIVERGENCE between the two channels,
documented here and in the axis-12/13 cell comments (the re-guess pin
covers the re-guess channel; the trusted arm is a new channel, not a
pin regression).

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
- **Axis 10b RE-BASELINED (plan-review round 1, finding 2):** the
  lookalike-bound name's demo namesake is a CROSS-FILE same-package
  shadow — exactly the #264 fragment-boundary shape the probe cannot
  see and the trust-and-mark fold deliberately ADMITS WITH THE MARKER
  (the route-lane family residual, ledger entry 9; JLS 6.4.1:
  same-package wins over the on-demand import, so the trusted value
  is the JLS-correct binding). Post-plan the 10b cell asserts: the
  lookalike's raw source IS present (trusted), the marker
  `condition_values_wildcard_ambiguous` FIRES, no abstention. The
  pre-plan 10b expectations (lookalike absent, no marker) pinned the
  skip-path behavior and are superseded; the cell's OTHER pin — the
  mirror path still declines the lookalike (no `demo.`-rendered
  mirror evidence, no `javacConditionAbstention`) — is preserved.
  **Assertion split (plan-review round 2, finding 2):** the shared
  `assertNoAbstention` helper asserts `javacConditionWildcard == ""`,
  which the re-baselined 10b now VIOLATES — the 10b cell drops the
  helper for its marker assertions and asserts the abstention
  attributes directly (`javacProfileAbstention`/`javacConditionAbstention`
  empty) plus the marker PRESENT; 10a keeps the full helper. The edit
  is sanctioned here (the zero-edit rule needs the explicit list).
  RESOLUTION-268 records the reclassification: the cross-file
  same-package namesake under a wildcard is ADMIT-with-marker (entry
  9's family), not decline.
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
  tree (the block fails closed). The dedup note rides the cell
  comment (the trusted-arm channel is controller-deduped; the
  single-occurrence shape makes the divergence invisible here). The
  stub path derives from `row.canonicalFqn()` (§1.1's rule applies to
  axis 12/13 too — the Conditional row's stub lands in
  `org/springframework/context/annotation/`, plan-review round 2,
  finding 4b).
- **axis 13 (mixed resolved+unresolved wildcard, stub root)**: the
  resolved sibling is `ConditionalOnMissingClass` for every row
  except that row itself (`ConditionalOnBean` there). The prefix
  relation (`Conditional` ⊂ `ConditionalOnMissingClass`) is HARMLESS
  here for the real reason (plan-review round 2, finding 4a): the two
  assertions are SHAPE-DISTINCT — the probed name asserts its raw
  SOURCE spelling `@{Name}("x")`, the sibling asserts
  `siblingFqn + "("` (the mirror render), and there is no negative
  `demo.` assertion to collide — the axis-10 `(Conditional,
  ConditionalOnProperty)` pair passes today on exactly this shape
  distinction after the `FQN + "("` fix. Dual wildcard imports per the
  §1.1 blast-radius rule. The probed name asserts its raw SOURCE
  spelling `@{Name}("x")` (the trusted arm's channel); the sibling
  asserts `siblingFqn + "("` (the mirror-rendered channel) — the two
  shapes are distinct, no substring ambiguity. BOTH evidences
  present, no abstention, marker present. RED on the unfixed tree
  (the probed name's evidence dropped).

### 1.3b The PROFILE arm's F3 analog (plan-review round 2, finding 1)

The same fail-close regression exists on the @Profile half:
`JavacFrameworkAnnotationValues.argumentsOutcome`'s set-form
(`:305-334`, reached via `valuesOutcome` from the profile arm,
`FrameworkConditionProfileValues:108-111`) — wildcard import + a
RESOLVED no-arg `@Profile` (stub): canonical arguments empty → the
count-parity arm → set-matching mirror present → `mirrorAnswer` EMPTY
(no-args) → `ArgumentsOutcome(empty, TRUE)` → `mirrorUnattributed` →
the early return at `FrameworkConditionProfileValues:112-114` fails
the block closed and the trusted-arguments fallback at `:115-119` is
never reached, no marker. Per AGENTS (close the remaining cells of
the class in the same change), the profile arm gains the SAME
visible-wildcard gate, BEFORE the fail-close: when the canonical
arguments are EMPTY (canonical presence false) and a RAW VISIBLE
simple occurrence exists and the row's probe fires and the row's
mirror did not answer — treat the outcome as DECLINED (non-conflict)
so the EXISTING trust-and-mark fallback (`trustedArguments`, :115-119)
recovers the value and the existing marker gate fires. The
mirror-ANSWERED wildcard shape (a value-bearing stub) keeps today's
answered-from-mirror path (the axis-10a analog). A new profile cell
pins the regression (plan-review round 3, finding 1 — the corrected
expectation): no-arg `@Profile` + wildcard import + the Profile stub
→ the block does NOT fail closed (NO `javacProfileAbstention`, the
fact keeps its clean ladder answer), the profiles value is EMPTY (a
no-arg annotation has no profile names to recover — the value-bearing
wildcard shape answers from the mirror instead and is NOT the RED
shape), and the marker `profile_values_wildcard_ambiguous` is
present. RED on the unfixed tree (the unfixed arm fails the block
closed with the abstention).
**Boundary receipt (AGENTS rule):** a bare `@Profile` occurrence
yields `arguments() == ""` (TextLayer09:32-40 initializes `arguments`
to the empty string when no `(` follows the name — never null), so the
newly-reachable trusted-arguments fallback adds an empty-string
argument and `values(...)` yields an empty list; the fallback cannot
NPE. The value-bearing pin, if wanted later, needs a DIFFERENT RED
shape (a resolved stub whose mirror render is unusable while the raw
occurrence holds a value) — deliberately out of scope here; the
no-arg shape is the regression's own footprint.

### 1.4 F6 — the cap pin strengthened

Inside the `javacProfileAbstention`-present guard:
`assertEquals(UNRESOLVED, fact.certainty(), ...)` (was assertNotEquals
DEFINITE). The guard itself stays JDK-conditional.

### 1.5 The consistency cells

- `registryRowsAreWellFormedAndUnique` gains a canonical-set
  cross-check: every condition/profile row's `canonicalFqns` equals
  `SourceMetadataScanner.canonicalSpringAnnotationTypes(simpleName)`
  (the Spring map IS the independent oracle for the FQNs — package-
  private static, same package as the test; covers Profile too). This
  is the machine check that would have caught F1. The
  `registryRowsMatchTheIndependentRowInventory` strings are
  kind/simpleName only — nothing flips there (plan-review round 1,
  finding 7).

## 2. What does NOT change

- The Spring boolean form's armlist (byte-identity; the trusted arm
  and rawVisible checks live in the set-form overload only).
- The #202 abstention codes, the CR-1 dominance controller, the #209
  mirror-answer chain, the aggregation pin.
- The lookalike/wildcard-control/mixed/leak axis expectations (traced
  above; the trusted arm cannot fire without the canonical on-demand
  import).

## 3. Gates and protocol

- TDD: the axis-12/13 cells and the profile-arm cell (§1.3b) land
  RED-first (they fail on the unfixed tree — the F3/F4/F3-analog
  regression receipts); the axis-10b EXPECTATION FLIP also lands in
  the RED commit (it fails on the unfixed tree in the opposite
  direction — the plan-review round 2, finding 3 staging note), then
  GREEN with 1.3/1.3b.
- Gates after: `make adapter-test` (zero failures), `make java-lint`
  (zero findings).
- Review: adversarial subagent loop on this plan (fresh reviewer each
  round, until zero actionable findings and confidence >90%), then the
  implementation loop to the same bar.
- Commit + push; reply inline to each CodeRabbit comment with the
  action taken. Comments are NOT resolved without authorization.

## 4. The second CodeRabbit pass (two new findings on the fix branch)

### 4.1 N1 (FCPV:188) — the profile gate is broader than its spec

The §1.3b gate checks only `trusted == null`; the plan's own wording
requires "the canonical arguments are EMPTY". Two shapes leak through:

- **A canonical-present count-parity conflict**: two canonical no-arg
  `@Profile` occurrences (qualified + held) → `canonicalArguments`
  size 2 → the parity arm → value-less mirror covers blank args →
  `mirrorUnattributed` — but the probe fires (qualified occurrences
  do not count for `canonicalSimple`) and the gate recovers textual
  values where the #202 semantics demand the fail-close.
- **An unreadable VALUE-BEARING conflict**: `@Profile(MISSING)` (the
  `<error>` sentinel, an unresolved constant) beside
  `@Override(@Profile("production"))` under a wildcard import — raw
  count 2, one unreadable mirror; the historical path failed closed;
  the gate recovers "production" (CodeRabbit's javac 17.0.21.1 probe:
  the mirror retains `{"<error>"}` — a value-bearing, unreadable
  conflict).

**Fix** (plan-review round 5, findings 1-2 — the gate keeps ALL
conjuncts; the two-conjunct draft re-opened the silent-skip class):
the gate demotes ONLY when ALL FOUR hold —
1. `trusted != null` (the probe fired on a raw-visible simple
   occurrence — the escape shapes, raw-visible EMPTY, keep the
   fail-close; the vacuous all-blank of an empty occurrence set can
   never demote alone);
2. `canonicalArguments.isEmpty()` (closes leak (a): canonical-present
   parity conflicts fail closed);
3. every raw-visible SIMPLE occurrence of the name carries BLANK
   arguments — predicate pinned as
   `annotationOccurrences(rawBlock, name)` filtered to
   `annotationType == simpleName` (qualified spellings excluded; they
   are closed by conjunct 2), all `arguments().isBlank()` (closes
   leak (b): `@Profile(MISSING)` is value-bearing);
4. the covering mirror's explicit-value map is EMPTY
   (`uniqueMirror(mirrors, "Profile", canonicalSet)
   .map(m -> m.values().isEmpty()).orElse(true)` — closes the hybrid
   of an escape-spelled value-bearing occurrence beside a value-nested
   no-arg wildcard occurrence: the `{"<error>"}` mirror is
   value-bearing, so the block fails closed, exactly the #216
   sentinel semantics; the §1.3b no-arg pin's own shape — a resolved
   no-arg stub — has an empty value map and stays green).
Applied to both class and method rows.

### 4.2 N2 (JFCV:255) — the trusted arm misuses the answeredConflict tag

With symbol indexing OFF (or a mirror-absent canonically-present
sibling), a wildcard-bound trusted source beside a DECLINED sibling
trips the CR-1 dominance (`conflictPresent && declined`) and abstains
the whole block — but no mirror answered the trusted source, so the
answeredConflict tag is semantically wrong: it is ORDINARY evidence.
**Fix**: the trusted arm tags its sources as ordinary evidence
(`ConditionName(false, false, false, source)`) — mirror-provable
conflicts keep `answeredConflict`. The composition then flows the
normal DECLINED path: the re-guess recovers the trusted sources and
the marker fires. **Consequence**: the axis-14 cell's expectation
FLIPS (it pinned the fail-close composition; the corrected behavior
is no abstention + evidence via the re-guess + marker) — the axis-14
re-baseline is sanctioned here, and the RESOLUTION-268 residual entry
is superseded by the fix.

### 4.3 Cells

- A profile cell pinning N1's unreadable-value-bearing shape:
  `@Profile(MISSING)` beside `@Override(@Profile("production"))` under
  a wildcard import → `javacProfileAbstention` PRESENT (the fail-close
  preserved), the "production" value NOT minted. RED on the unfixed
  tree (the gate recovers it). Constructibility (plan-review round 5,
  finding 3): the cell carries the `demo.Override` carrier (the
  suite's NON_QUALIFIER wrap shape,
  ConditionProfileSurfaceMatrixSupport) AND the Profile STUB — MISSING
  is an unresolved CONSTANT (the #216 `<error>` shape), so an absent
  stub would make the TYPE unresolved and fire the RED for the wrong
  reason.
- The axis-14 re-baseline (N2): trusted + declined sibling → NO
  abstention, the trusted evidence present, the marker present.

### 4.3b The comment sweep (plan-review round 5, finding 4)

The N2 tag change contradicts the §1.3-era prose —
JavacFrameworkConditionValues:78 ("answeredConflict-state"), the class
javadoc :71-86, FrameworkConditionProfileValues:118-121, §1.3's own
wording, AND the axis-14 cell's comment + name
(GeneratedConditionSurfaceMatrixTest:304-312 — the pass-2 convergence
round's addendum: the cell narrates the superseded fail-close and its
name encodes it) — all revised to the ordinary-evidence semantics
(mirror-provable conflicts keep `answeredConflict`; the trusted arm's
sources are ordinary evidence).

### 4.4 Gates and loop

The same gates; the same reply protocol. This addendum goes through
one adversarial plan round, then the implementation + one
implementation round, then push + inline replies to all EIGHT
CodeRabbit comments.

## 5. The third CodeRabbit pass (comment 4934996051 — the condition-side conjunct-4 analog)

### 5.1 The finding, verified empirically

The trusted arm at `JavacFrameworkConditionValues.notPresentOutcome`
(step 2) fires BEFORE the unanswerable-mirror conflict arm (step 3),
and carries NO value-bearing-mirror conjunct — the condition-side
hybrid of the profile gate's conjunct-4 closure class: an
escape-spelled VALUE-BEARING condition
(`@ConditionalOnPropert\u0079(MISSING)` — the `<error>` sentinel, the
#216 family) beside a VISIBLE value-nested no-arg wildcard occurrence
(the row's stub present, the wildcard import). Scratch-probe receipt
on JDK 27 (this tree, the axis-12/13 harness): `conditions` carries
the trusted arm's raw source and `javacConditionWildcard` fires — NO
`javacConditionAbstention` — where javac provably held an unreadable
value and the #202 §3.3 semantics demand the fail-close.

### 5.2 The fix (the profile gate's conjunct-4 analog)

In `notPresentOutcome`, BETWEEN the answerable-mirror arm (step 1)
and the trusted arm (step 2): a set-matching mirror whose
explicit-value map is NON-EMPTY but UNANSWERABLE (step 1 already
declined it) is a VALUE-BEARING UNREADABLE conflict — the fail-close
(the `ConditionName(true, ...)` conflict outcome) precedes the
trusted arm. Value-LESS mirrors (F3's resolved no-arg stub, axis 12)
and ANSWERABLE mirrors (axis 10a) are untouched; the escape-only
shape (no raw-visible occurrence, trusted null) keeps today's
conflict arm. **A second, NEW flip class (plan-review finding,
named): a value-bearing READABLE but render-UNUSABLE mirror (a
nested annotation value in an element — renderIsUsable rejects `@`
outside quotes) also fail-closes where the trusted arm used to win
— the #202/#216 semantics ("javac held a value we cannot read")
intentionally extended; no existing cell exercises it.**
Spring byte-identity: see the blast-radius ruling below.

**Blast radius (the Spring byte-identity ruling, plan-review round
folding the citation correction):** the new arm DOES execute in the
boolean form (nothing gates it on trusted), but it is
OUTCOME-IDENTICAL there: for a value-bearing unanswerable mirror the
boolean form's trusted is null, and the new arm's product is exactly
step 3's `ConditionName(true, false, false, null)` — today's conflict
outcome. The ORDERING change (conflict before the trusted arm) only
matters when trusted != null — set-form only. Note: the citation in
the draft (JavacValuesDeclineAuthorityTest cell 1) was WRONG — cell
1's escape mirror is READABLE and answers; the value-bearing-unreadable
boolean-form escape shape has NO existing cell, so the ruling rests
on the code trace alone (JavacValuesMirrorAnswerTest's sentinel family
is @Profile-side and present-shaped, not this shape).

**A javac reliance named (plan-review note):** axes 9/13's "an
UNRESOLVED annotation type drops element values → the mirror is
value-less" premise rests on javac behavior in #64-sensitive
territory — structural reasoning (no value attribution on error
types), not an empirical pin; if a future JVM attributes values on
error-typed annotations, those cells flip and this sentence is the
audit trail.

### 5.3 The cells (axis 15, per condition row, both scopes)

`escape-hybrid-fail-close-pin`: the row's stub + the wildcard import
+ `@{Name-with-escape}(MISSING)` + `@Override(@{Name})` (the nested
no-arg visible occurrence; the Override carrier in the row's own
package shape). The arm-detection probe (the conjunct-4 pin's
pattern) guards the INDEX-ARMED state; unlike the profile pin's
no-stub fixture, THIS fixture's stub makes the escape mirror render
under the pinned 17 as well (impl-review pass-3b, finding 1 — the
strict asserts are mutation-verified live on BOTH pinned JDKs, 17
and 25; the earlier "pinned-17 vacuity" framing was an under-claim).
Where adopted, assert
`javacConditionAbstention == condition_mirror_unattributed`,
`javacConditionWildcard == ""`, and no trusted evidence; where not
adopted, the hermetic invariants (nothing minted from the sentinel).
Mutation-discrimination: removing the new arm flips the pin red on
the adopting JVMs (the trusted evidence + marker appear).

### 5.4 Loop

One adversarial plan round, implementation, one implementation round,
push, and the inline reply. The same gates.
