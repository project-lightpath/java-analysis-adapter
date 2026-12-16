# PLAN-243-CR3-R18 — the call-site discrimination conjunct (bot 4950762814 on 4935586428)

Branch `issue-243-heavy-lifts-v2` (head `07a8d609`, pushed, gates green).
The bot's third escalation on the extraction-completeness thread,
verbatim:

"At Line 1538, a call-site phantom can satisfy the indexed member's
name-and-line match. Without a disqualifying error, classifyRetention
can then treat the missed override as certainly absent. K235b tests
that shape with a parse error, but not without one. ... An
error-free regression for the same-line case would verify a fix that
distinguishes declarations from call sites or abstains."

This is the residual R17's fresh-eyes probed and the oracle javadoc
receipted as contrived follow-up scope: a missed override whose OWN
BODY mints a same-name phantom AT THE DECLARATION LINE
(`@Override public <T> @Ann235 String init(Helper235 h) { return
init(h); }` — all on one line) satisfies the {name, line} match on
an ERROR-FREE file. The bot demands it closed in-PR.

## The fix — the ARITY conjunct (call-site discrimination)

Add to the member match: an extracted declaration counts toward an
index member ONLY if its receiver-tolerant metadata arity equals the
index member's javac parameter count —
`receiverTolerantArity(file, method, member.parameterTypes().size())`
(the existing helper, InheritedInjectionKeys:1815 — raw extractor
parameter count == effective arity, or == effective+1 with a leading
`this` receiver; javac excludes receivers, the extractor counts
them — K188/K199/K200's pinned class).

THE DISCRIMINATION (probed R17, re-probe at RED): the phantom's
captured "parameters" are the CALL ARGUMENTS — `init(h)` /
`init(null)` are single-token arguments DROPPED by the
`SourceMetadataScannerTextLayer19.parameters` separator rule
(`separator < 0 → continue`, :212-221) — so the phantom's raw arity
is 0, while the index member's javac arity is 1; 0 ≠ 1 and 0 ≠ 2
(the receiver arm) → NO tolerant match → abstain. A REAL
declaration (`init(Helper235 h)`) captures arity 1 == the index
member's 1 → attested.

MATCH FORM: per-INDEX-MEMBER greedy matching (each index METHOD
member of a base name must find one UNCONSUMED extracted declaration
with the same line AND a tolerant-arity match; a consumed declaration
cannot satisfy two index members). CANDIDATE ORDER (round-2 finding
3, for determinism and minimal over-abstention): prefer the EXACT
`raw == A` edge before the tolerant `raw == A + 1`-with-`this` edge
when both are available — any order is fail-safe (a greedy miss
over-abstains), but the exact-first order is pinned so the
implementation and its reviewers never have to ask. Direction is
fail-safe: a greedy
miss where a perfect matching exists over-abstains (safe); a greedy
match is always a real edge (each asserted edge is checked
individually). The former multiset per (name, line) is the arity-
less special case; K235a/K234's kills carry over (their abstention
paths do not depend on the arity conjunct — re-verify at GREEN).

THE RECEIVER ARM (round-1 finding 2 — the REV-1 "mandatory,
K188b/K199/K200 red" claim was FALSE, probed by sweep): K188b's
receiver is on the BASE (the child's raw 1 == index 1 — the
`raw == A` arm); K199's receiver-bearing child is multi-type;
K200's asserted grades ride the sibling cap / correlation
abstention at POSSIBLE and never consult the attestation's value.
NO existing cell's grade consults the member match with a
receiver-bearing extractor declaration — the A+1 arm is
discriminated by nothing as written. The arm is therefore PINNED
by a NEW cell (the M32/K200 precedent, option (a)): a K184-shaped
single-type child with a receiver-bearing override
(`init(Child236r this, Helper236 h)` — raw 2, index 1) plus a
genuine-absence second base member riding leg-4 CERTAIN →
DEFINITE; breaking the A+1 arm over-abstains the child's
attestation → the leg-4 member caps to POSSIBLE → reds. Mutation
M62 (the A+1-arm-only kill: `raw.size() == effectiveArity + 1`
reverted) reds this cell ONLY; the failure direction is
over-abstention (safe), so the pin is for mutation discipline,
not correctness.

RECEIPTED RESIDUAL (smaller, still admit-direction, contrived;
reworded round-1, examples CORRECTED round-2 to the shapes that
actually mint): a phantom whose call-argument list mints arity
EQUAL to the missed declaration's formal count — the reachable
colliding spellings are the WHITESPACE-BEARING captures WITHOUT
an inner `)` (`init("s")`, `init("x y")`, `init(a + b)` — an
ordinary string-literal argument colliding with a one-formal
missed declaration is the MOST REACHABLE instance), OR the
zero-formal same-line self-call (`init()` — 0 == 0, no "happens"
needed, the CANONICAL standing case). The shapes `init(new
Helper236())`/`init((Helper236) null)` are NOT reachable residual
instances — the METHOD pattern's `[^)]*` group rejects the inner
`)` and no phantom mints. The K236 fixture pins the DROPPED class
(the R17-probed `init(h)` shape); the equal-arity class is
receipted as the standing contrived residual — closing it needs
declaration-formal SHAPE discrimination (parameter type-text
matching, follow-up scope). PROBE at plan review: exactly which
argument spellings mint which arities (`init(a)` vs `init(a.b)` vs
`init(a, b)` vs `init(x[0])`).

## TDD cells

- K236 (RED, the error-free same-line composite; fixture spelling
  corrected round-1 finding 4): the K235b shape WITHOUT the parse
  error — child
  `@Override public <T> @Ann236 String init(Helper236 h) { return init(h); }`
  on ONE line, fresh k236 root, Helper236 present (the wiring
  discipline), Ann236 TOP-LEVEL IN ITS OWN FILE (the K234 javadoc
  receipt: a nested annotation makes the child file multi-type,
  forces the correlation to abstain, and voids the cell). Probed
  round-1: the composite extracts exactly ONE method (the phantom,
  arity 0) — the header is missed; both shapes compile on the
  pinned JDKs 17 AND 25. Pre-fix: the phantom satisfies the
  {name, line} match → DEFINITE (run-observed); the arity conjunct
  abstains → POSSIBLE + the witness-cap limitation. This is the
  bot's demanded "error-free regression".
- K236b (control, born-green; probed round-1): the SAME shape with
  a REAL extracted declaration — annotation BEFORE the
  type-parameter clause
  (`@Override public @Ann236 <T> String init(Helper236 h) { return
  init(h); }`) — probed: the header match CONSUMES the `{`
  terminator, so NO phantom is minted (the header is the one and
  only extraction; the REV-1 "extra harmless declaration" claim was
  FALSE and is dropped). The point is CLAIMED (leg 2, suppressed —
  0 facts). Pins that the arity conjunct does not break the claim
  path.
- K236r (the receiver-arm pin, round-1 finding 2, born-green): a
  K184-shaped single-type child with a receiver-bearing override
  `init(Child236r this, Helper236 h)` (raw 2, index 1 — the A+1
  arm) plus a genuine-absence second base member riding leg-4
  CERTAIN → DEFINITE; M62 (the A+1-arm-only kill) over-abstains
  the attestation and reds it.
- Controls re-run green: K234 a-e, K235 a-b, K184/K185/K188/K188b/
  K199/K200/K213/K226 (the full neighborhood — the arity conjunct
  must not over-abstain any existing attestation; K188b/K199/K200
  are the receiver-bearing discriminators).
- Mutations: M61 (remove the arity conjunct — revert to the R17
  multiset) → K236 reds (its only expected kill); M62 (the
  A+1-arm-only kill, round-1 finding 2) → K236r reds ONLY (the
  receiver-arm pin, the M32/K200 per-arm precedent);
  M59/M60/M57/M58 re-verified (K235b/K235a/K234+K235/K184/K185/
  K234c-d).

## Probes (before RED)

(a) RESOLVED (round-1; CORRECTED round-2 — the full two-conjunct
  rule, probed through the REAL extraction pipeline):
  (i) CAPTURE conjunct — the METHOD pattern's parameter group
  `\(([^)]*)\)` requires NO `)` inside the argument text and a
  `{`/`;`/`throws` terminator immediately after the closing paren,
  so `init(new Foo())`, `init((Helper) h)`, `init(m.get(a, b))`
  mint NO PHANTOM AT ALL (the inner `)` closes the group early
  and the terminator match fails; the round-1 probe drove
  parameters() on fragments directly and overstated these).
  (ii) ARITY conjunct — a captured argument list mints raw arity =
  the number of top-level comma-fragments whose cleaned text
  contains WHITESPACE (the `separator < 0 → continue` rule drops
  every single-token fragment). Probed table (full pipeline):
  `init(h)`/`init(null)`/`init(a, b)`/`init(a.b)`/`init(x[0])`/
  `init(this)`/`init()` → 0; `init("s")`/`init("hello world")`/
  `init(a + b)` → 1. The COLLIDING shapes are therefore
  `init("s")`, `init("x y")`, `init(a + b)` — and most reachable
  of all, the ZERO-FORMAL same-line self-call: a missed
  zero-arity declaration whose body self-calls `init()` on the
  same line mints 0 == 0, no "happens" needed. The zero-formal
  self-call is receipted as the standing residual's CANONICAL
  case (the K236 fixture pins the arity-1 class; the zero-formal
  class is the receipted remainder).
(b) The receiver arm on the conjunct: a receiver-bearing REAL
  declaration (`Child236 this` first param) with index arity A —
  tolerant match A+1-with-this (the K188b shape, by suite run).
(c) Varargs: `init(String... a)` — index parameterTypes size 1
  (erased array), extractor raw arity 1 (PROBE the captured
  parameters text).
(d) javac legality of the K236 fixtures on the pinned JDKs (the
  self-call overload resolution inside the missed override).

## Blast radius

Every attestation-consuming cell (the K184-K235 neighborhood + the
full suite): the conjunct narrows the extractor-side match set, so
the failure direction is OVER-abstention of existing DEFINITEs —
the full suite is the pin; the neighborhood runs per item. The
receiver-tolerance arm is mandatory (without it every
receiver-bearing child over-abstains — K188b/K199/K200 red).

## Stale prose (extended round-1 finding 3 — three more sites)

- extractionAttestedByIndex's javadoc: the RECEIPTED RESIDUALS (ii)
  paragraph — the same-line body phantom moves from "the one
  standing shape" to CLOSED-by-K236; the new standing shape (the
  arity-colliding phantom, canonical zero-formal self-call) receipted.
- classifyRetention's javadoc residual paragraph: same update.
- The R17 plan's residual receipts: superseded-note (the
  follow-up-scope pointer now points at R18's landed fix).
- receiverTolerantArity's OWN javadoc (:1800-1814): the "A DEFENSIVE
  site: no current shape discriminates the tolerance" claim is now
  FALSE — the member match adds a second, NON-defensive consumer
  (K236's grade and every receiver-bearing child attestation ride
  the tolerance); re-worded with both consumers named.
- The member-match javadoc paragraph (:1413-1446): "MULTISET
  containment per (name, line)" describes the form the greedy+arity
  match replaces; re-worded.
- The R17 Fix B inline comment (:1518-1527): "so it can no longer
  mask a miss at equal counts" is FALSE for the same-line body
  phantom; re-worded to the greedy+arity form.
- ROUND 2: the two helper javadocs indexMethodLineCounts
  (:1548-1550, "the index side of the (name, line) multiset") and
  extractorLineCounts (:1570-1572, "the extractor side of the
  (name, line) multiset") describe the count-multiset form the
  greedy+arity match replaces — rewritten in place at GREEN with
  the signature change (their map-of-counts shape does not
  survive the per-member greedy).

## 

## Sibling sweep

The conjunct lives in the existing member match
(extractorLineCounts / its replacement) — no new consumers of
absence-as-certainty; the R16/R17 sibling-sweep receipt carries.
The arity machinery (receiverTolerantArity) is REUSED, not copied
(single-sourced at its existing site).

## Gates/loop

Plan-review loop > 90 BEFORE implementation; RED (K236 red by run),
GREEN, mutation M61 (+ M57-M60 re-verified), full gates; impl review
+ fresh-eyes; push; receipt on the bot's 4950762814 reply;
@coderabbitai full review; never resolve the thread ourselves.

## Revision log

- REV 1 (2026-12-16): consolidated from the bot's 4950762814 reply,
  the R17 fresh-eyes probe receipts (the phantom arity-0 rule), and
  the receiverTolerantArity read (:1815-1829, its three-site
  precedent javadoc).
- REV 2 (2026-12-16): adversarial plan-review round 1 folded (4
  findings, conf 88; every probe run on the real extractor, pinned
  JDK 17):
  1. (MODERATE) The MINTING RULE corrected — fragments need
     WHITESPACE, not commas (`init(a, b)` → 0, `init(a.b)` → 0;
     `init("s")`/`init(new Foo())` → 1); the residual's canonical
     standing case is the ZERO-FORMAL same-line self-call (0 == 0);
     the probe table and the residual wording restate the probed
     rule.
  2. (MAJOR) The receiver-arm claim corrected — NO existing cell
     discriminates the A+1 arm (K188b's receiver is on the base;
     K200's grades never consult the attestation); the arm is
     pinned by the NEW K236r cell + mutation M62 (the M32/K200
     per-arm precedent).
  3. (MODERATE) The stale-prose sweep extended to three more
     sites: receiverTolerantArity's own "defensive site" javadoc
     (now a second, non-defensive consumer), the member-match
     javadoc's multiset paragraph, and the R17 Fix B inline
     comment's "no longer mask" claim.
  4. (MINOR) The K236 fixture spelling corrected to its own k236
     names (a nested annotation voids the cell); K236b's "extra
     harmless phantom" claim dropped — probed, the header match
     consumes the `{` terminator, no phantom exists.
- REV 3 (2026-12-16): adversarial plan-review round 2 folded (3
  findings, conf 91; all probes through the REAL extraction
  pipeline, pinned JDK 17):
  1. (MODERATE) The probe table had a LAYER ERROR — the round-1
     probe drove parameters() on fragments; the FULL pipeline
     (METHOD pattern) rejects inner `)` (`init(new Foo())`,
     `init((Helper) h)`, `init(m.get(a, b))` mint NO phantom at
     all). The minting rule restated as the two-conjunct form
     (capture: no-`)`-with-terminator; arity: whitespace-fragment
     counting); the residual examples re-picked to the shapes
     that actually mint (`init("s")`, `init("x y")`, `init(a +
     b)`; canonical zero-formal `init()`). The fixtures, cells,
     and mutation expectations were probed UNAFFECTED.
  2. (MINOR) The stale-prose sweep extended to the two helper
     javadocs (indexMethodLineCounts/extractorLineCounts — the
     multiset wording the greedy replaces).
  3. (MINOR) The greedy's candidate order pinned (exact raw == A
     edge first, then the tolerant A+1) — determinism, any order
     fail-safe.
