# PLAN-374 — S4 — Capture rebuild: Rule E generic-qualifier matcher (#308)

Issue: project-lightpath/java-analysis-adapter#374 (parent #308).
Branch: `rebuild-308-s4`, cut off `origin/main` @ 980a4a4c (S3, PR #379).
Receipt corpus: closed PR #315's tree (`split-258-capture-harness`,
worktree `../jaa-258`) — SEMANTICS and thread receipts only, no code.

## Scope (from the issue body)

`GenericQualifierMatcher` — Spring's generic-type-arguments-as-qualifiers
verification, behind the S3 seam
`static boolean compatible(Object factory, String bound,
Object boundMergedDefinition, Type declaredGenericType)`. The seam
SIGNATURE and S3's `BindingScanner.emitBinding` call site are FROZEN
(S3-owned); S4 owns the body and the lane. Delivered as TWO stacked PRs
(round-2 review's LOC ruling): PR1 matcher core (substitution + bounds),
PR2 producer generic identity + arrays.

Out: Rules A–D (S3, merged), factory-product observability (S5),
envelope/loader round-trip (S6).

## Verified preflight facts (code-grounded)

- The S3 seam body is `return declaredGenericType instanceof Class;` —
  raw accepted, everything else abstained. `BindingScanner.emitBinding`
  calls it BEFORE the bare-TypeVariable shape rule (which stays in
  `emitBinding` regardless of the body).
- S3 widened `CandidateScanner.factoryMethodGenericReturnType` and
  `AMBIGUOUS_FACTORY_RETURN` to package-private FOR THIS IMPORT (the
  S4 body must never re-implement the factory-return resolver). The S3
  resolver is RICHER than the corpus's (hierarchy walk with
  most-specific-per-signature shadowing, bridge/synthetic exclusion,
  interface defaults, static/instance mode filter) — verified ⊇ the
  corpus's Rule E promises: disagreeing/unreadable overloads read
  AMBIGUOUS (h43c/h46), absent declarations read null (runtime class
  stays the fallback), the mode filter only EXCLUDES other-mode
  overloads the corpus never probed.
- The mini container supports `getType(name, false)` (non-initializing;
  `TYPE_LOOKUP_INITIALIZED` set only by the initializing forms) and
  `getBeanNamesForType(Class, boolean, boolean)` — both already used by
  the merged tree; no new mini knobs are needed for any of the 48 cells.
- `CaptureLaneSupport.Fixture` carries every registration mode the 48
  fixtures need (`bean`, `staticProducer`; the generic-path lookups ride
  the existing reflective surface).
- PMD does not analyze `tools/capture` (S2-verified): the matcher lives
  there and stays Java-8, default package, reflection-only.
- Old corpus semantics (PR #315 lines 1360–2205): the Rule E entry
  resolves the bound bean's generic instantiation of the declared raw
  type through `genericArgumentsOf` (BFS over the bean's
  generic-superclass/interface closure with an accumulated substitution
  map, raw realization REJECTS), compares arguments via
  `argumentCompatible` (invariant concrete equality, covariant class
  arrays, structural generic arrays, wildcard bounds on the INJECTION
  side only, candidate-side wildcard rejects, nested raw-equal matches,
  unresolved forms reject), and the declared-return branch reads the
  factory method's DECLARED generic return type (ambiguous overloads
  abstain; same-raw compares; assignable-raw seeds and resolves through
  the return type's hierarchy).

## Design

### PR1 — matcher core (~2.0k: body ~0.7k + 34 cells)

`GenericQualifierMatcher.compatible` body REPLACED (same signature):

- `Class` member → TRUE (unchanged; S3's raw-member emitting cells).
- `TypeVariable` member → TRUE — corpus gating: the matcher verifies
  PARAMETERIZED members only, and the bare-type-variable abstention is
  owned by the member-shape rule in `emitBinding` (S3-owned, stays
  regardless of this body; h90 discriminates it). This replaces the
  interim body's own false for the shape (which had MASKED the S3
  rule); outcome-identical for every reachable member shape.
- `ParameterizedType` member → the core verification:
  `boundType = getType(bound, FALSE)` (non-initializing, h41b's slice),
  `resolution = genericArgumentsOf(declaredRaw, boundType, null)`;
  null (raw/unresolvable) REJECTS — the false-binding direction;
  otherwise `compareResolvedArguments` with the retained substitution.
  NO declared-return branch at PR1 (producer generic identity is PR2).
  Producer abstention guard (CodeRabbit thread 5011872505, added after
  the PR round): a PARAMETERIZED member bound to a factory-method
  definition abstains outright — the runtime class is never proof for
  a producer, because a CONCRETE product can be more specific than
  the declared wildcard return and Spring's definition-level
  type-match cache ordering is unobservable. (The pre-round claim
  that the unresolved-`T` reject kept every producer-shaped member
  abstained held only for GENERIC products like `GenericRepo<T>`; a
  concrete product reached the runtime-class branch — h51b is the
  red-first cell.) Raw-member pass-through and component-bean
  matching are unchanged.

Helpers ported from the corpus semantics (receipt-linked comments):
`genericArgumentsOf` (substitution-accumulating BFS, raw realization
returns null), `compareResolvedArguments`, `argumentCompatible`
(candidate-wildcard reject, wildcard bounds, mixed array forms,
nested-raw-equal, invariant classes, covariant class arrays,
exact nested raws), `wildcardAccepts` (upper and lower bounds, all four
raw/parameterized pairs, multi-hop lower bounds through the bound's
hierarchy; raw-resolution REJECTS on the lower-bound walk — h64c —
while the upper-bound walk carries NO constraint, the probed mirror
semantics pinned by h62e), `lowerArgumentAccepts` (the
round-24 direction fix), `substituteNested` (path-tracked cycle guard,
CONTINUES inside replacements, OWNER substitution h64i, Class-array
component rebuild h64j), `parameterizedWithinBound` (seeds the INCOMING
substitution first — h78), `resolveThrough` (cycle guard),
`isUnresolved`, `arrayComponentsCompatible`.

PR1 cells (38 = the issue's 34 + 4 review-closed derived cells):
qualifier semantics `h36`, `h36b`, `h90`; wildcard bounds `h37`,
`h37b`, `h62a`–`h62d`, `h62e` (derived), `h64a`–`h64e`, `h64f`–`h64j`,
`h65`, `h66`, `h66b`, `h67a`, `h67b`; nested substitution `h39`, `h78`,
`h78b`; concrete invariance `h38`, `h44`, `h44b`, `h50`; array core
`h61a`, `h61b`; raw realization `h9b` (derived); candidate wildcard
`h51` (pin-nothing-at-PR1, below); owner plain path `h64k`/`h64l`
(derived, area-2 review finding 2).

- **h51 pin-nothing-at-PR1 receipt (probe-verified, the S3 h97
  precedent):** the corpus shape uses a static producer
  (`Repo<? extends User>` declared return). A candidate wildcard can
  ONLY arise from a producer's declared return type — javac REJECTS
  `implements Repo<? extends User>` on a component bean (probed:
  "unexpected type; required: class or interface without bounds"), so
  no component-bean rebuild can reach the core's candidate-wildcard
  branch. At PR1 the producer member abstains — through the producer
  abstention guard for a CONCRETE product (h51b, CodeRabbit
  5011872505) or through the unresolved-`T` path for a generic one —
  and h51 pins nothing beyond that abstention;
  PR2's declared-return branch is its discriminating environment, and
  PR2's acceptance probe inverts the
  `resolvedBean instanceof WildcardType → reject` branch to show it.

### PR2 — producer generic identity + arrays (~1.5k: body + 14 cells)

The `ParameterizedType` branch gains the declared-return arm, IMPORTING
`CandidateScanner.factoryMethodGenericReturnType` /
`AMBIGUOUS_FACTORY_RETURN`:

- AMBIGUOUS → FALSE (h43c, h46).
- ParameterizedType return, same raw → compare arguments directly
  (h40/h40b, h43/h43b).
- ParameterizedType return, `declaredRaw.isAssignableFrom(returnRaw)` →
  seed the return type's variables and resolve through its hierarchy
  (h45/h45b); raw/unresolvable REJECTS.
- Otherwise fall through to the PR1 runtime-class path (null return,
  unrelated return, Class return).

PR2 cells (14): `h40`, `h40b`, `h41b`, `h42`, `h43`, `h43b`, `h43c`,
`h45`, `h45b`, `h46`, `h48`, `h48b`, `h49`, `h49b` — and h51's
discrimination (the candidate-wildcard branch becomes reachable only
through the declared-return path). `h42` is a born-green control at the
S3 boundary (the raw/generic parameter-count skip is S3-shipped); it
pins that the rebuild does not break it. `h41b` pins the
non-initializing lookups on both the runtime and producer paths.

### Lane (`GenericMatcherLaneTest`, S4-owned)

New test class in `com.projectlightpath.analysis.java`, mirroring
`BindingRulesLaneTest`'s `@TempDir`/`capture`/`onlyBinding` helpers and
the FIVE-file HARNESS list. No edits to S2/S3 lanes or
`CaptureLaneSupport` — the seam body swap is invisible to their
fixtures (verified: S3's parameterized-member cells all assert
ABSTENTION and stay abstained under the real matcher; its raw-member
emitting cells keep the `Class → true` arm).

### S3 lane blast radius (PR1 acceptance, binding)

PR1's acceptance MUST re-run `BindingRulesLaneTest` (S3's lane) and
must fail if any provider FQCN guard is removed from
`isBindableShape` — that re-run is where h97/h97b/h97c's
discrimination is RESTORED (at S3 the interim seam abstained their
parameterized members regardless of the guard; with the real matcher a
removed guard lets `ObjectFactory<Repo>`/`Provider<Repo>`/
`ObjectProvider<Repo>` members pass Rule E against the typed wrapper
beans and emit — probe receipts at EVIDENCE).

## Ownership contracts honored

- Seam signature `compatible(...)` and the `emitBinding` call site are
  S3's — untouched. The bare-TypeVariable member-shape rule stays in
  `emitBinding`.
- `factoryMethodGenericReturnType` / `AMBIGUOUS_FACTORY_RETURN` /
  `resolveSourceType` / `isFactoryShaped` imported from
  `CandidateScanner` — never re-implemented.
- Type lookups on the generic path are NON-INITIALIZING
  (`getType(name, false)`) — `h41b` pins it slice-side.
- The D2/F5 most-specific repository-interface question stays an OPEN
  OWNER CALL (PLAN-373's receipt) — not acted on.

## TDD sequencing and gates

- RED_374 (PR1): `GenericMatcherLaneTest` with the 34 PR1 cells against
  the INTERIM seam — the 18 positive-emission cells fail (the interim
  body abstains parameterized members); the abstention cells pass
  trivially against the interim body (their discrimination is probed by
  guard inversion at EVIDENCE, per the AGENTS mutation-probe
  discipline). Committed with receipts of which cells are red.
- GREEN_374 (PR1): the core body; lane 34/34; S3 lane re-run green.
- REFACTOR_374: only if needed.
- EVIDENCE_374 (PR1): `make adapter-test` zero failures, `make
  java-lint` zero findings, the provider-guard discrimination probes,
  LOC measurement (PR1 target ≤2k; if over, receipt in the PR body per
  the S3 precedent — the owner can order the split moved).
- PR1 opens against main; ONE CodeRabbit round; owner merges.
- RED/GREEN/EVIDENCE for PR2 on a branch stacked on PR1's; PR2 opens
  AFTER PR1 merges (base retargeted, gates re-run) per the
  merge-gated stacking policy.
- Pre-push adversarial review per kubernaut topology; OCR gate pass at
  0 before each `gh pr create`.

## Receipts (filled as the slice lands)

- RED (round 1, 056c6b20): 34 cells against the interim seam —
  observed 34 run / 16 failures, exactly the 16 positive-emission
  cells (h36b, h37b, h44b, h61a, h62a, h62c, h64a, h64e, h64f, h64h,
  h64i, h64j, h66b, h67a, h67b, h78); the abstention cells pass
  against the interim body and are probe-discriminated at EVIDENCE.
  (An initial h51 draft used a component bean `implements Repo<?
  extends User>` — a javac error, probe-verified; the cell keeps the
  corpus producer shape with the pin-nothing-at-PR1 receipt.)
- GREEN (round 1, c2ef93cc): the core body + derived h9b. Lanes 35/35,
  BindingRules 44/44, BootAndCandidate 49/49, S1 smoke 1/1.
  `make adapter-test` BUILD SUCCESS (6:16) on c2ef93cc.
- Pre-push adversarial review (2026-12-21, kubernaut fan-out): 3 areas
  (corpus conformance, test hygiene, spec coverage). Findings folded:
  - Area-1 MINOR 5 DISMISSED with a probe: `implements Repo<?>` is a
    javac error like `Repo<? extends User>` — the h51 comment's
    PR1-unreachability claim stands.
  - Area-1 MINOR 6 / area-2 INFO 5: arrayComponentsCompatible is
    PR1-reachable but pinned by PR2's h49/h49b (the issue's binding
    cell-to-PR mapping) — receipted residual, comment updated.
  - Area-3 MAJOR 1: stale INTERIM seam comment in BindingScanner —
    fixed comment-only in GREEN round 2.
  - Area-2 MAJOR 2 (owner comparison, false-DEFINITE): RED 6b055b61
    (h64k fails 0-vs-1, the fabricated binding observed), GREEN
    6f3faf2b (ownerCompatible + h64l positive control).
  - Area-3 MAJOR 2 (upper-bound raw accept unpinned): h62e born-green
    pin added in RED round 2.
  - Area-2 MAJOR 1 (h90 masked the emitBinding shape rule): the seam
    now gates corpus-faithfully (only parameterized members verified);
    h90 discriminates the shape rule (probe: rule removed → emits).
  - Area-3 MINOR 3 (arity-mismatch defaults accept in three spots):
    DISMISSED — corpus-identical quirk (area-1 verified identical),
    unreachable through reflection (same raw implies same arity).
  - Area-3 MINOR 5 (RED receipt 17-vs-16): reconciled — 17 was the
    pre-amendment observation including h51's fixture compile error;
    the amended RED tree re-observed 34/16 (commit message corrected).
  - REFACTOR: dead wildcard block under `? super` removed
    (unreachable through the unresolved gate, corpus carried it dead),
    substitution-quartet assertions strengthened to candidateId pins,
    h64d re-receipted (pins the null-resolution reject; the direction
    guard is pinned by h64a), h64j's parameterized-component claim
    struck as unpinned, h90 fixture's dead UserRepo source dropped.
  - Synthesis pass (chained, 2026-12-21): finding 1 (dedupe conflict on
    arrayComponentsCompatible PR1 reachability) — the tree carries the
    CORRECT receipt (PR1-reachable, pinned by PR2's h49/h49b);
    area-2's "PR1-dead" wording existed only in the review report.
    Finding 2 (MAJOR, mixed owner-qualified/raw form accepted — a
    false-DEFINITE candidate): RED f8e69729 (h64m fails 0-vs-1),
    GREEN — the h65 raw-equal branch abstains owner-qualified declared
    types; a real Spring probe is the receipted residual. Finding 3
    (BindingScanner class-header javadoc stale) and 4 (h64j code/test
    comment mismatch) — fixed comment-only. Finding 5 (genericArgumentsOf
    drops supertype OWNER arguments — `Inner extends Repo<T>` inside
    `Outer<T>` walked through `Outer<String>.Inner` loses T→String and
    abstains): FALSE-ABSTENTION residual, the safe direction; receipted
    here, not fixed (fixing means seeding owner arguments into the BFS
    — a behavior expansion out of PR1 scope; no corpus cell covers the
    shape).
- EVIDENCE (f00c6859): `make adapter-test` BUILD SUCCESS (7:17) —
  3040 tests, 0 failures, 0 errors across the default, large-archive
  and sootup executions; `make java-lint` exit 0 (zero findings,
  digest-verified Temurin 17.0.21.1). Final LOC: net code+test 2161
  (matcher 809 incl. the -27 interim-body removal, lane 1388,
  BindingScanner comment-only 21) — 8% over the bare 2k figure, in
  line with S3's receipted 2097 and S2's 2.02k ceilings; the overage
  is the five review-closed derived cells (h9b/h62e/h64k/h64l/h64m).
  The owner can order the derived cells moved to PR2 before merge.
- OCR gate (pre-PR, kubernaut Tier 2 loop under the
  coderabbit-review-loop skill): round 1 = 8 findings; fixed four
  classes red-first-verified-green (the three arity-accept defaults →
  abstain; BFS name-dedup → identity; owner in the rebuilt
  ParameterizedType hashCode; boundMergedDefinition PR2-reserved
  receipt; WildcardType lower-bound contract receipt) in 4d992b57;
  round 2 = 3 findings; the FOURTH arity site (the recursion branch)
  fixed in 7be0ea96; the two re-derivations of corpus-settled BFS
  semantics (diamond-path dedup, raw-vs-parameterized path order)
  WAIVED in .opencodereview/waivers.json with corpus receipts (PR
  #315 lines 1574-1636, area-1 conformance) — owner tracked under
  #374; round 3 = 0 open findings, gate OPEN.
- Final gates on 7be0ea96: `make adapter-test` BUILD SUCCESS (default
  + large-archive + sootup executions; lane-level: 39 + 44 + 49 + 1,
  zero failures); `make java-lint` PASS (no findings). Final LOC: net
  code+test ~2.19k (matcher 836, lane 1388, BindingScanner 21
  comment-only, plan 231) — receipted overage: the five derived cells
  plus the OCR hardening comments.
- CodeRabbit round (PR #380, head 02b45edc): ONE MAJOR thread
  (5011872505 — producer-bound parameterized members could emit on the
  runtime class while Spring's candidate check uses the DECLARED
  return; a CONCRETE product made the pre-round unresolved-T receipt
  incomplete). Verified valid, fixed red-first: RED (h51b fails
  0-vs-1), GREEN d8d306ca (producer abstention guard reading
  boundMergedDefinition's factory-method name; raw members and
  component beans unchanged), h51 receipt corrected, sibling sweep
  clean (no existing lane cell reaches the seam parameterized with a
  producer bound). Gates on d8d306ca: adapter-test BUILD SUCCESS,
  java-lint PASS. Inline disposition with per-requirement coverage
  map: PR comment 7937739427. Residual: the guard abstains producer
  parameterized bindings until PR2 (false abstention, safe direction).
  Thread resolution left to the owner.
- CodeRabbit incremental pass (PR #380, head 8c054657): FOUR Minor
  threads, all verified valid — 5011972551 (substituted generic-array
  candidates rejected instead of classified after substitution),
  5011972563 (the h64m mixed-owner form bypassed through both
  wildcard Class-other fallbacks — a false-ACCEPT), 5011972568 (the
  reversed lower-bound comparison left the candidate's variables
  unsubstituted), 5011972573 (the reseed self-reference clobbered an
  established substitution). Fixed red-first: seven cells (h61c,
  h64n/h64o, h64p/h64q, h64r/h64s; RED 5/7 failing pre-fix), GREEN
  daaa2400. All four were unpinned corpus gaps; the accepting fixes
  are grounded in already-probed semantics plus retained substitutions
  (receipt in the code comments). Gates on daaa2400: adapter-test
  BUILD SUCCESS, java-lint PASS. Inline disposition with
  per-requirement coverage map: PR comment 7938028636. Thread
  resolution left to the owner. Lane: 47 cells.
- CodeRabbit incremental pass 2 (PR #380, head 50ce7169): ONE Minor
  thread (5012117207 — my 5011972573 put-if-absent over-corrected: an
  EXPLICIT candidate argument must override the outer instantiation,
  only self-references retain the established binding). Verified
  valid, fixed red-first: h64t (false-ACCEPT reproduced 1-vs-0) /
  h64u (complementary bound 0-vs-1) RED, GREEN eb49faed with the
  containsVariable distinguishing rule + substituteNested-resolved
  installs; h64r/h64s unaffected (self-reference branch). Lanes
  49/49 + 44/44 + 49/49 + 1; gates green. Inline disposition: PR
  comment (coverage map). Lane: 49 cells.
- CodeRabbit incremental pass 3 (PR #380, head 57d652a2): ONE Minor
  thread (5012415207 — the 5012117207 guard ran containsVariable on
  the RAW argument, so a nested self-reference Base<List<T>> skipped
  the install; the candidate realizes Tag<List<String>>). Verified
  valid, fixed red-first: h64v (false-ACCEPT 1-vs-0) / h64w
  (complementary 0-vs-1) RED, GREEN 820f9eb8 — substituteNested BEFORE
  the cycle guard (the thread's ordering); remaining cycles still skip
  (safe). h64r/h64s/h64t/h64u unaffected. Lane: 51 cells; gates green.
  Inline disposition with coverage map posted. Thread resolution left
  to the owner.
- CodeRabbit incremental pass 4 (PR #380, head 8d27c0e6): THREE Minor
  threads — 5012540575 (the lower-bound arg-level gate rejected
  unresolved T[] before substitution — false abstention), 5012540584
  (both same-raw wildcard branches owner-blind — false ACCEPTs),
  5012540596 (unresolved candidate variables created cross-variable
  mappings — false ACCEPT). All verified valid, fixed red-first:
  h64x/h64y, h64z/h65a/h65b, h65c (RED 12 run / 4 fail), GREEN
  6341a8a8. The seed-loop rule set is now explicit-override /
  cycle-skip / unresolved-skip, each with a cell + control; the owner
  check covers all four same-raw comparison sites. Lane: 57 cells;
  gates green. Inline disposition with coverage map posted. Thread
  resolution left to the owner.
- CodeRabbit incremental pass 5 (PR #380, head 4476bf25): ONE Minor
  thread (5012686327 — the candidate's owner instantiation governs an
  inner type's supertypes; the seed sites installed only the inner
  type's own arguments, resolving Tag<O> through the stale outer
  O -> String — the inversion of Java member substitution). Verified
  valid, fixed red-first: h65d (false-ACCEPT 1-vs-0) / h65e
  (complementary 0-vs-1) RED, GREEN 9ee59937 — seedOwnerArguments
  (outermost-inward, resolved-then-guarded, installed-after) at the
  three named sites only, per the dispatcher's minimal-fix constraint
  (PR2's producer branch re-touches the seeding sites). The owner
  quartet and the seed-loop rule cells all green. Lane: 59 cells;
  gates green. Inline disposition with coverage map posted. Thread
  resolution left to the owner.
- CodeRabbit incremental pass 6 / thread completion (PR #380): the
  5012540575 thread carried TWO requirements; pass 4 had closed only
  the first (candidate substitution before the gate, h64x/h64y). The
  second — a fully resolved generic array written in the MEMBER
  declared type (List<String>[] inside Repo<? super List<List<String>[]>)
  hit the blanket isUnresolved gate and rejected solely for being a
  GenericArrayType — closed red-first: h65f (false abstention 0-vs-1)
  / h65g (component-mismatch control) RED, GREEN d045d8ba (rebased
  onto the owner's main merge 955ab107) — lowerArgumentAccepts
  dispatches a bound-side GenericArrayType through argumentCompatible
  (structural GAT-pair and mixed-array compares; unresolved candidate
  components still reject). Lane: 61 cells; gates green. Inline
  disposition posted; single review triggered on the new head.

## PR2 receipts (branch rebuild-308-s4-pr2 off main @ 440129e0)

- RED (69592a7e): 14 PR2 cells against the PR1 producer guard — 75
  run / 3 fail, exactly the three emitting producer cells (h40b, h43b,
  h45b) abstained by the guard; the abstention cells and born-green
  controls (h41b/h42/h48*/h49* — the last closing the PR1-unpinned
  arrayComponentsCompatible receipt) green as predicted.
- GREEN (c71cc0a4): the declared-return branch lifts the guard —
  AMBIGUOUS abstains (h43c/h46); same-raw direct compare with the
  corpus empty map (h40/h40b, h43/h43b); assignable-raw seeds and
  resolves (h45/h45b), null REJECTS; null/unrelated/Class returns fall
  through to the runtime-class path (the corpus's fall-through arm).
  The resolver is CandidateScanner.factoryMethodGenericReturnType BY
  IMPORT; AMBIGUOUS compared by identity. Also cleans 17 shell-escape
  comment artifacts from the PR1 round-2 python-heredoc slip.
  Lanes: 75/75 + S3 44/44 + S2 49/49 + smoke 1/1 (zero regressions).
  Probes: candidate-wildcard accept -> h51/h51b fail 2/2 (the
  pin-nothing-at-PR1 receipt CLOSES); provider guards removed ->
  h97/h97b/h97c fail 3/3 (the S3 handoff re-verified).
- Pre-push adversarial review (single area, fresh context): finding 1
  (MAJOR — the three fall-through arms unpinned) fixed with h40c
  (raw-Class declared return emits via the runtime path) / h40d (absent
  declaration emits via the runtime fallback; the corpus's
  synthetic-registration shape), probe-verified: fall-through removed
  -> both fail 2/2. Finding 2/3 (stale h51/h51b prose; PR2 receipts
  absent from the plan) fixed here. Finding 4 (h43c weakly
  discriminates the AMBIGUOUS arm; h46 carries the pin) receipted in
  the h43c javadoc. Finding 5 (arity defaults deviate from the corpus's
  accept) receipted as the PR1 arity-family disposition. Lane: 77
  cells.
- Gates: make adapter-test BUILD SUCCESS, make java-lint PASS on the
  GREEN head; final head re-gated before the PR.
- OCR gate (PR2, pre-PR): round 1 = 3 findings. The HIGH (unrelated
  parameterized declared returns fell through — a false-DEFINITE, the
  runtime class never proof for a producer) and the type-variable MEDIUM
  both verified valid and fixed red-first: h40e/h40f RED 1-vs-0 each,
  GREEN with the abstentions (Class and null returns keep the corpus
  fall-through, pinned by h40c/h40d). The owner-qualified MEDIUM was
  REFUTED by observation: h40g (producer owner mismatch through the
  same-raw direct compare) is green — argumentCompatible reaches
  ownerCompatible (the h64k rule); the cell pins it. Lane: 80 cells.
- CodeRabbit round (PR #382): THREE Minor threads, all verified valid
  against the current code (each reproduced RED 1-vs-0):
  - 5019427479 (top-level owner of the same-raw direct compare): the
    owner-qualified member and return carry their variable in the
    owner and both argument arrays are EMPTY, so an arguments-only
    compare accepted any owner. Fixed with ownerCompatible before the
    args loop; h40h (mismatch rejects, RED 1-vs-0) / h40i (matching
    owner emits, control). h40g covers the NESTED owner; h40h the top
    level.
  - 5019427494 (declaring-class type variables seeded cross-variable
    chains — the false-DEFINITE direction): an instance factory return
    Factory<B,String> installed A->B and B->String; resolveThrough
    chained A->B->String and matched Repo<String> though the factory
    bean's A=Order. Fixed by skipping BARE type-variable arguments in
    the producer seed loop (the variable stays unmapped; the
    comparison rejects downstream) — the producer-side mirror of the
    h65c rule; nested variable carriers reject through the normal
    rules (trace-receipted). h40k.
  - 5019427502 (owner identity lost through the assignable-raw walk):
    genericArgumentsOf returns only the target's arguments, so an
    owner-qualified member (Outer<String>.Base) matched a producer
    declared Outer<Order>.Narrow. Conservative fix: an owner-qualified
    member or return ABSTAINS on the assignable-raw path (owners are
    not carried through the walk; carrying them is the receipted
    heavy-lift alternative). h40j. Sibling sweep: the producer-branch
    cells h40*/h41b/h42/h43*/h45*/h46/h48*/h49*/h51* all green; lanes
    84/84 + 44/44 + 49/49 + 1/1.
- CodeRabbit incremental pass (PR #382): ONE Minor thread (5019697327 —
  h41b leaked its BootSession's URLClassLoader; compileAndBoot closes
  only on boot failure). Fixed with try-with-resources (the capture
  helper's pattern), assertions inside the scope; lane sweep clean (the
  only other compileAndBoot call site is the capture helper itself).
  Behavior-identical: 84/84.
- CodeRabbit follow-up (PR #382, thread 5019427494): the bot correctly
  re-opened the NESTED carrier — Factory<List<B>,String> seeded
  A -> List<B> and B -> String, and the comparison-time substitution
  resolved the nested B through the seed (my earlier trace was wrong:
  the seed's own B -> String install makes the nested carrier
  resolvable). Fixed red-first: h40l RED 1-vs-0, GREEN — a type
  variable ANYWHERE in the return's arguments abstains the whole
  producer comparison (containsTypeVariable; the bare-variable skip
  was insufficient and is subsumed; h40k stays green through the
  whole-branch abstention). Lane: 85 cells; all lanes green.
