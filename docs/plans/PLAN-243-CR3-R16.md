# PLAN-243-CR3-R16 — the T5 thread's extraction-completeness requirement (4935586428, bot reply 4940410800)

Branch `issue-243-heavy-lifts-v2` (the plan head). The bot accepted the
`throws\s+` fix and K226, but holds the thread open on the ORIGINAL
finding's second requirement, verbatim: "an unmatched declaration must
not count as a certain absence. This change does not implement that
behavior." classifyRetention's leg 4 still reads a missed child
override as CERTAIN retention — a definite-capable false injection
fact (the fabrication/admit class, AGENTS's primary bug class). The
bot demands "an extraction-completeness check or equivalent
abstention."

## The miss shape (probed by run, not inspection)

The METHOD extractor misses a legal method declaration whose
type-parameter clause is followed by a TYPE-USE annotation on the
result type: `<T> @Ann234 String get() { ... }` (JLS 8.4 method
header; javac-verified — the annotation must be @Target(TYPE_USE)).
MECHANISM: the pattern's optional generic clause `(?:<[^>{}]+>\s+)?`
matches `<T> `, then the type-run `[\w.?$<>\[\], ]+` cannot consume
the `@` — no anchor replays the annotation arms after the generic
clause → no match. The control spelling `@Ann234 <T> String get()`
(annotation BEFORE the clause) extracts. Probed 2026-12-16: seven
other exotic-legal shapes all extract (nested-generic bound
`<T extends Comparable<T>>`, wildcard bound `Map<?, ?>`, multiline
throws list, etc.) — this is the known remaining miss family.

## The fix (leg-4 CERTAIN requires index attestation)

**classifyRetention's CERTAIN rides (legs 3 AND 4 — the final
`return true`, InheritedInjectionKeys:1407) may claim CERTAIN only
when the javac index ATTESTS the child's extraction completeness.**
The oracle: `JavacSourceSymbolIndex.type(typeName)` → `TypeInfo
.members()` — the index's method-member inventory for the child type
(built from javac's own `getEnclosedElements` parse). PLACEMENT (REV
2, round-1 finding 3): the guard gates the FINAL return, covering
both legs — leg 3 (proven rules-declines) is equally extraction-
completeness-dependent (a missed same-name text sibling would have
capped; its absence fabricates CERTAIN). K184 (leg 4) AND K185 (leg
3) both ride through the guarded return; their children extract
completely, so their verdicts are unchanged.

The check (ONE per child, computed in unclaimedMethodKeys beside the
declared map, threaded into classifyRetention):
- extraction-complete iff the index is enabled, the child type has an
  index entry RESOLVED BY FILE (REV 2, round-1 finding 4; REV 3
  round-2 finding 4 corrects the mechanism: `type()` returns a
  canonical+binary union list; the entry is selected by the
  per-file `typesIn(file.path())` join — the established
  in-package precedent, JavacProxyTargetTypeShapes:63 — and
  ambiguity ABSTAINS. Duplicate declarations are flagged
  `duplicate_binary_name`, which is NOT an integrity code, so
  `buildFailed()` stays false and the index still serves entries —
  the per-file join plus the ambiguity clause is what abstains
  there; `buildFailed()` abstention applies only to the genuine
  INTEGRITY_CODES, where the absent entry already abstains), and
  for EVERY BASE-MEMBER NAME
  (REV 2, round-1 finding 2: parity is scoped to
  `survey.baseNames()` — claimedByChild and the sibling cap both key
  on name, so a missed method named outside the base's names affects
  no base member's classification; an all-names comparison would
  over-cap every child that declares a `toString()` or an unrelated
  method) the index's method members so named are at most as many as
  the extractor's methods owned by the child type and so named.
  Extractor extras are harmless because the test only fails on
  index-count > extractor-count; error-typed members ARE in the
  inventory with a recorded flag (they count — a missed
  error-typed-named method is still a miss).
- The INDEX INSTANCE comes from `JavacSourceSymbolIndex.of(
  scanner.context)` (the established 10+-consumer in-package
  pattern; `ChildType.file()` already carries the scanner SourceFile
  whose path() joins the index — REV 3, round-2 finding 5).
  `of()` returns EMPTY only when the flag is off; a FAILED build
  returns a PRESENT index with empty maps, so "build failed"
  abstains through the absent-entry/buildFailed() check, never
  through of()'s emptiness.
- When the oracle cannot vouch — flag OFF, index build failed, the
  child type absent from the index, entry selection ambiguous, or the
  child's rendered name-form does not match any index canonical/
  binary key (LOCAL-class children render `demo.Outer$1Local`-proof
  mismatches — a NEW decline-direction residual, REV 2, receipted
  below) — the CERTAIN legs return BY-ABSTENTION (FALSE), never
  CERTAIN. WITHOUT AN ORACLE, ABSENCE IS NOT PROVABLE. This is the
  AGENTS safe direction and the bot's "equivalent abstention."
  The java25 lane's implicit-class name-forms fail closed the same
  way (REV 2, round-1 finding 6).

Blast radius (REV 2 evidence, round-1 finding 6): the CERTAIN rides
feed witnessRetentionAbstention=false (the uncapped ladder arm).
Cells relying on the CERTAIN legs with the index ON: K184 (leg 4) and
K185 (leg 3) — their children extract completely, the guard passes,
verdicts unchanged; K213 family (count assertions only; the
inactive-child conjunct is upstream); K188/K188b/K199/K200 family
(leg-2 CLAIMED arms, not the CERTAIN legs). Flag-off: FactsTest never
writes the flag (13 assumption guards only — verified); the plain
analyze() harness tops out at POSSIBLE with no binding rows, so the
cap is grade-invisible; the witness-cap LIMITATION string requires
definiteArmsHold which requires binding rows — flag-off cells carry
neither. Other classes' flag-off cells are other channels (observer
text keys, ServiceLoader e17, JEP-512). InheritedInjectionWitness-
LookupTest's direct cells are FIELD witnesses that never reach
classifyRetention. The e2e suite has NO injection-witness leg-4
scenario (one scoping fixture, one observer scenario — verified).
The java25 lane's implicit-class children fail closed (abstention).
The full suite is the pin.

## TDD cells (K234)

FIXTURE LEGALITY (REV 2, round-1 finding 1 — the BLOCKER): JLS
8.4.2's subsignature rule — a method that declares its own type
parameters can NEVER override a non-generic method (javac: "name
clash ... same erasure, yet neither overrides the other", probed on
BOTH pinned JDKs). The BASE must therefore be the GENERIC side — and REV 3 (round-2
findings 1+3) drops `abstract` from the METHOD and gives it a body:
`@Inject public <T> String init(Helper234 h) { return null; }` (the
base CLASS stays abstract, matching K184/K185/K226's shape). With an
abstract method, K234c/K234d's no-init children would have to be
abstract classes — which isArcBeanClassShape REJECTS, so they would
never reach classifyRetention and pin nothing; the concrete-method
base makes the no-init child legal AND the generic-over-generic
override legal (probed on both pinned JDKs; the round-1 subsignature
concern applies only to generic-over-plain). The child overrides it
with `<T> @Ann234 String init(Helper234 h)` — REV 3 (round-2
finding 2) spells the accessors to MATCH: `@Override public <T>
@Ann234 String init(Helper234 h)` (a package-private child override
of a public base is illegal Java; probed — and the extractor still
MISSES with the `public` token consumed by the modifier loop, while
the K234b control still extracts). EVERY fixture shape is javac-
verified on the pinned 17.0.21.1 AND 25 JDKs BEFORE the RED commit
(the probe whose absence produced round-1 finding 1).

- K234a (RED, index-ON default lane): base
  `@ApplicationScoped public abstract class Base234 { @Inject public
  <T> String init(Helper234 h) { return null; } }` + child
  `@ApplicationScoped class Child234 extends Base234 {
  @Override public <T> @Ann234 String init(Helper234 h)
  { return null; } }`
  (REV 4 round-3 finding 3 names the site: `@Target(ElementType
  .TYPE_USE) @interface Ann234 { }` declared as a package-private
  NESTED member of Child234 — probed: both nested and top-level
  placements compile and are index-neutral to the child's
  name-filtered selection. IMPLEMENTATION AMENDMENT (impl-review
  round-1 finding 4, receipted in GREEN_234): the nested placement
  makes the child file MULTI-TYPE, forcing the child's correlation
  to abstain (text key) so the K234b control can never claim — the
  annotation lives in its OWN top-level file (demo/Ann234.java),
  keeping every child file single-type; the round-3 "index-neutral"
  probe covered member SELECTION, not correlation). The
  extractor misses the child's override → declaredInitializerKeys
  lacks the key → the retention falls to the CERTAIN legs → pre-guard
  the fact rides uncapped (with a binding row, DEFINITE — the bot's
  exact scenario); post-guard the index's `init` member (count 1)
  exceeds the extractor's (count 0) → incomplete → BY-ABSTENTION →
  capped POSSIBLE + the witness-cap limitation. Assert BOTH the grade
  and the limitation string. Harness: analyzeVerifiedRows (one ACTIVE
  Helper234 row) in the default lane (index on), FactsTest.
- K234b (control; REV 4 round-3 finding 2 spells the accessor): the
  same shape with the child's override spelled
  `@Override public @Ann234 <T> String init(Helper234 h)`
  (annotation BEFORE the clause — the extractor sees it; the public
  accessor matches the base; probed legal and extracting) → the
  point is CLAIMED (leg 2) → suppressed, 0 facts — proving the miss
  (not the inheritance) is what the guard keys on.
- K234c (attestation arm, REV 2 re-derived): the same GENERIC base +
  a child that declares NO init at all (a plain unrelated method) →
  the absence is genuine, the child's extraction is complete (parity
  passes) → the CERTAIN ride is PRESERVED (K184/K185's class of
  verdict) — the guard does not over-cap.
- K234d (parity boundary, REV 2 round-1 finding 2; REV 4 round-3
  finding 1 re-spells the discriminating arm): K234c's shape with
  the child additionally declaring an UNRELATED method spelled in
  the extractor-MISS family with a name OUTSIDE baseNames —
  `public <T> @Ann234 String marker(Helper234 h) { return null; }`
  (no @Inject; marker ∉ baseNames). The index lists `marker` (1)
  > the extractor's count (0) → an all-names guard abstains and
  K234d REDS (over-cap) while the name-scoped guard stays green —
  the cell now DISCRIMINATES the scoping (a plain `toString()`
  extract-and-index 1==1 under both guards and pins nothing).
  M58 also reds it (never-CERTAIN).
- Mutation M57: revert the guard (the CERTAIN legs unconditional) →
  K234a reds (the DEFINITE returns); M58: guard always-false (never
  CERTAIN) → K234c + K234d + K184 + K185 red (over-cap caught by
  both the new and the standing pins).

## Residual disposition (in-tree javadoc)

The guard closes the CERTAIN-leg fabrication class for every miss
family WHENEVER the index can vouch, and abstains when it cannot.
RECEIPTED RESIDUALS (REV 2, both directions stated):
- ABSTENTION-direction (lost DEFINITEs, new): flag-off, build-failed,
  ambiguous or unmatched name-forms (local classes, implicit classes)
  — the CERTAIN legs degrade to BY-ABSTENTION. Decline-safe per
  AGENTS; no green cell pins a flag-off CERTAIN grade (the blast-
  radius evidence above).
- PARITY-PRECISION bound (round-1 finding 5): count parity's
  soundness is bounded by extractor precision — the extractor can
  mint PHANTOM methods (a `return init(h);` call statement matches
  the METHOD pattern: the type-run consumes `return`, the name group
  captures `init`, the `;` terminates — extractMethods filters only
  control-flow keywords and `return` is not excluded per the
  TextLayer13/TextLayer02 isControlFlowKeyword lists). A phantom can
  mask a real miss (index count == extractor count on a wrong
  match) — contrived, receipted in the javadoc; a per-member
  name+arity+position comparison is follow-up scope.
- The extractor's own miss list (the `<T> @Ann return` family and any
  unknown future family) remains open — the guard makes misses SAFE
  (abstention) instead of fixing extraction. Fixing the `<T> @Ann`
  miss itself is follow-up scope (the METHOD pattern's arm-replay
  redesign; the guard holds regardless).
classifyRetention's javadoc residual paragraph is RE-WORDED: the
fabrication-direction residual is CLOSED by the guard; the residuals
above replace it. K226's javadoc (FactsTest, the "classifyRetention
reads the absence as CERTAIN" mechanism prose) gains the attestation
caveat scoped to the historical pre-fix state (round-1 finding 7).

## Sibling sweep (the loop's rule)

Every OTHER absence-as-certainty consumer audited: the OBSERVER
channel's textSignatureKey/dedup walks key on TEXT (no certainty
claim from absence — suppression failure yields an EXTRA POSSIBLE
fact, decline-direction, the documented one-side over-approximation);
unclaimedMethodKeys is the ONLY leg-4 site. The mint sites never
claim certainty from absence.

## Probes (REV 2, round-1 finding 8 — enumerated, run before the RED)

(a) javac override-legality of EVERY K234 fixture shape on BOTH
pinned JDKs (17.0.21.1, 25) — the probe whose absence produced
round-1 finding 1; (b) the parity boundary cells (K234d, overloads,
a multi-type-file child side class); (c) per-file-error index
behavior: a javac error in the child's FILE — does the index fail the
build (→ abstention) or serve a partial inventory? The "complete
whenever it vouches" premise depends on this; probe by run and
receipt the outcome (if partial inventories are possible, the guard
must ALSO abstain on any index diagnostic affecting the child's
file).

IMPLEMENTATION AMENDMENT (impl-review round-1 finding 1, folded at
96c48372/f7a92d73; round-2 finding 2 receipts the deviation from
this probe's parenthetical): the probed outcome is PARTIAL
inventories (buildFailed stays false; R17 re-probe: the K234e
`int broken = ( ;` shape KEEPS the member — the unclosed-block-
comment shape is the probed DROPPING member; the family boundary
receipt lives in the R17 plan), but the guard does NOT abstain on ANY diagnostic —
that would break every stub-less-fixture attestation (K234c/K184/
K185 all record the ever-present resolution family). The refinement
(SUPERSEDED by R17/PLAN-243-CR3-R17: the check is now UNCONDITIONAL,
positive counts included, and the count-parity comparison is now a
line-anchored member match):
a ZERO index count abstains unless every recorded code is in the
MEMBER_PRESERVING_ERROR_CODES family (attribution-phase resolution:
doesnt.exist, cannot.find.symbol, cannot.access, cant.resolve,
cant.resolve.location, cant.apply.symbol — javac's Enter phase has
already entered every member when any of them fires; probed). The
allowlist direction is fail-safe (an unknown benign code
over-abstains). ORDER-NONDETERMINISM receipt: the codes a fixture
records vary with javac's unit-iteration order (a child attributed
before its superclass records cant.resolve; after, it does not) —
the family, never one observation's codes, is what the allowlist
must cover. The K234e cell (added during the fold, beyond this
plan's TDD list) pins the parse-errored shape: a NON-BRACE-
CORRUPTING parse error (`int broken = ( ;` — the first draft's `{`
broke the textual channel and minted nothing) in the child file →
the retention abstains → POSSIBLE. R17 RE-RECEIPT (mechanism
corrected, probed by run): this error shape KEEPS the override
indexed — R16 abstained via PARITY (index 1 > extractor 0); under
R17 the UNCONDITIONAL member-preserving check abstains (the
member match backstops). M57's kill list extends to it (harmless
extra kill). The residual (admit-direction, bounded by
contrivedness) was CLOSED by R17's Fix A (the unconditional check
abstains every parse-errored child file, positive counts included
— K235b); the one standing shape is the contrived same-line body
phantom, receipted in the R17 plan and the oracle javadoc.

## Gates/loop

Plan-review loop > 90 BEFORE implementation; RED (K234a red by run),
GREEN, mutations M57/M58, full gates; impl review + fresh-eyes on the
diff; push; the receipt on thread 4935586428 quotes the pushed
hashes; @coderabbitai full review re-request; never resolve the
thread ourselves.

## Revision log

- REV 1 (2026-12-16): consolidated from the bot's 4940410800 reply,
  the extractor-miss probe, and the oracle API read.
- REV 2 (2026-12-16): adversarial plan-review round 1 folded (verdict
  8 actionable, confidence 88):
  1. (BLOCKER) K234a's fixture was ILLEGAL Java — JLS 8.4.2
     subsignature: a generic method never overrides a plain one. The
     BASE is now the generic side; K234c re-derived (a child with no
     init at all); every fixture javac-probed on both pinned JDKs.
  2. (MAJOR) Parity scoped to survey.baseNames() (an all-names
     comparison over-caps children with unrelated methods); K234d
     added; the error-typed-members parenthetical corrected (they
     ARE in the inventory).
  3. (MAJOR) Guard placement fixed at the FINAL return (legs 3 AND
     4); M58's kill list corrected (K184 AND K185); the javadoc
     covers both legs.
  4. (MODERATE) Index entry selected BY FILE (TypeInfo.file() vs the
     child walk's file; ambiguity abstains); the local-class
     name-form miss receipted as the new decline-direction residual.
  5. (MODERATE) The phantom-method parity-precision bound receipted
     (extractor phantoms can mask misses; follow-up: member-level
     comparison).
  6. (MINOR) Blast-radius evidence named (13 assumption guards, the
     channel census, the e2e gap); java25 implicit-class fail-closed
     stated.
  7. (MINOR) K226's javadoc caveat added; the residual wording covers
     the NEW abstention-direction residual.
  8. (MINOR) The probe list enumerated (fixture legality on both
     JDKs; parity boundaries; per-file-error index behavior).
- REV 3 (2026-12-16): adversarial plan-review round 2 folded (5
  actionable, confidence 90 — one family, the K234 fixtures):
  1. (BLOCKER) The base's init drops `abstract` and gains a body —
     an abstract method forces abstract children, which
     isArcBeanClassShape rejects (they would never reach
     classifyRetention); the concrete-method base keeps the base
     CLASS abstract, makes the no-init child legal, and makes the
     generic-over-generic override legal (probed on both JDKs).
  2. (MAJOR) The child spellings match accessors: `@Override public
     <T> @Ann234 String init(...)` (probed: the extractor still
     misses; the control still extracts).
  3. (MODERATE) The illegal abstract-with-body inline snippet
     replaced with the concrete spelling.
  4. (MINOR) The duplicate-→buildFailed chain corrected —
     `duplicate_binary_name` is not an integrity code; the per-file
     `typesIn` join + ambiguity clause is what abstains.
  5. (MINOR) `of(scanner.context)` named as the index source; the
     empty-vs-failed semantics stated (a failed build returns a
     PRESENT index; abstention flows through the absent entry).
- REV 4 (2026-12-16): adversarial plan-review round 3 folded (3
  actionable, confidence 90):
  1. (MAJOR) K234d re-spelled to DISCRIMINATE the name-scoping — a
     plain `toString()` extracts-and-indexes 1==1 under both the
     name-scoped and the wrong all-names guard; the unrelated method
     is now a MISS-family `marker` (index 1 > extractor 0 → the
     all-names guard over-caps and reds, the name-scoped guard stays
     green).
  2. (MINOR) K234b's control accessor spelled verbatim
     (`@Override public @Ann234 <T> String init(...)`) — a literal
     package-private reading is the weaker-access error class.
  3. (MINOR) The @Ann234 declaration site named (package-private
     nested member of Child234; both placements probed legal and
     index-neutral).
