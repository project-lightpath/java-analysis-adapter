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

**classifyRetention's ABSENCE leg (leg 4) may claim CERTAIN only when
the javac index ATTESTS the child's extraction completeness.** The
oracle: `JavacSourceSymbolIndex.type(typeName)` → `members()` — the
index's method-member inventory for the child type (the index builds
from javac's own parse — its inventory is complete whenever it
vouches).

The check (ONE per child, computed in unclaimedMethodKeys beside the
declared map, threaded into classifyRetention):
- extraction-complete iff the index is enabled, the child type has an
  index entry, and EVERY index method member's NAME has at least as
  many extractor counterparts owned by the child type (count parity
  per name — a missed method leaves an index name with no extractor
  match; extractor extras are harmless: the index may exclude
  error-typed or synthetic members).
- When the oracle cannot vouch — flag OFF, index build failed, or the
  child type absent from the index — leg 4 returns BY-ABSTENTION
  (FALSE), never CERTAIN. WITHOUT AN ORACLE, ABSENCE IS NOT PROVABLE.
  This is the AGENTS safe direction and the bot's "equivalent
  abstention."

Blast radius (must-verify): leg 4's CERTAIN ride feeds
witnessRetentionAbstention=false (the uncapped ladder arm). Cells
relying on leg-4 CERTAIN with the index ON: K184/K185 (their children
extract completely — the guard passes, verdicts unchanged); K213
family (count assertions only; the inactive-child conjunct is
upstream); K188/K188b/K199/K200 family (leg-2/leg-3 arms, not leg 4).
Flag-off cells: the plain analyze() harness tops out at POSSIBLE with
no binding rows, so the cap is grade-invisible; the witness-cap
LIMITATION string requires definiteArmsHold which requires binding
rows — flag-off cells carry neither. The full suite is the pin.

## TDD cells (K234)

- K234a (RED, index-ON default lane): base
  `@ApplicationScoped public abstract class Base234 { @Inject public
  void init(Helper234 h) { } }` + child `@ApplicationScoped class
  Child234 extends Base234 { <T> @Ann234 String init(Helper234 h) {
  return null; } }` (the @Ann234 TYPE_USE annotation declared in the
  fixture file; javac-verified legal). Wait — init's shapes must
  override: base `void init(Helper234)` vs child
  `<T> @Ann234 String init(Helper234)` — different return types
  (void vs String) breaks the override. FIXTURE: base declares
  `@Inject String init(Helper234 h)` too? Simpler: base
  `@Inject public String init(Helper234 h) { return null; }`, child
  `<T> @Ann234 String init(Helper234 h) { return null; }` — same
  erasure, same return → genuine override (javac compiles). The
  extractor misses the child's method → declaredInitializerKeys lacks
  the key → leg-4 absence → CERTAIN → pre-guard the fact rides
  uncapped (with a binding row, DEFINITE — the bot's exact scenario);
  post-guard → BY-ABSTENTION → capped POSSIBLE + the witness-cap
  limitation. Assert BOTH the grade and the limitation string.
  Harness: analyzeVerifiedRows (one ACTIVE Helper234 row) in the
  default lane (index on), FactsTest.
- K234b (control): the same shape with the child's override spelled
  `@Ann234 <T> String init(...)` (annotation BEFORE the clause — the
  extractor sees it) → the point is CLAIMED (leg 2) → suppressed, 0
  facts — proving the miss (not the inheritance) is what the guard
  keys on. Also: the same extractor-visible shape with a PLAIN
  override → suppressed.
- K234c (attestation arm): a child whose extraction is complete (a
  plain override ABSENT — the child simply does not override) → leg-4
  absence with attestation → CERTAIN preserved (K184/K185's class of
  verdict) — the guard does not over-cap.
- Mutation M57: revert the guard (leg 4 unconditional TRUE) → K234a
  reds (the DEFINITE returns); M58: guard always-false (never CERTAIN)
  → K234c + K184/K185 red (over-cap caught by the standing pins).

## Residual disposition (in-tree javadoc)

The guard closes the leg-4 fabrication class for every miss family
WHENEVER the index can vouch, and abstains when it cannot. The
extractor's own miss list (the `<T> @Ann return` family and any
unknown future family) remains open — the guard makes misses SAFE
(abstention) instead of fixing extraction. Fixing the `<T> @Ann` miss
itself is follow-up scope (the METHOD pattern's arm-replay redesign;
the guard holds regardless). classifyRetention's javadoc residual
paragraph is RE-WORDED: the fabrication-direction residual is CLOSED
by the guard; what remains is only the extraction-quality follow-up.

## Sibling sweep (the loop's rule)

Every OTHER absence-as-certainty consumer audited: the OBSERVER
channel's textSignatureKey/dedup walks key on TEXT (no certainty
claim from absence — suppression failure yields an EXTRA POSSIBLE
fact, decline-direction, the documented one-side over-approximation);
unclaimedMethodKeys is the ONLY leg-4 site. The mint sites never
claim certainty from absence.

## Gates/loop

Plan-review loop > 90 BEFORE implementation; RED (K234a red by run),
GREEN, mutations M57/M58, full gates; impl review + fresh-eyes on the
diff; push; the receipt on thread 4935586428 quotes the pushed
hashes; @coderabbitai full review re-request; never resolve the
thread ourselves.
