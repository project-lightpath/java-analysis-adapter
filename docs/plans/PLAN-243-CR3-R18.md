# PLAN-243-CR3-R18 — the call-site discrimination conjunct (bot 4950954454 on 4935586428; the superseded earlier escalation 4950762814)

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
them — K188/K199/K200's pinned class). SUPERSEDED by the
impl-review round-1 fold (REV 8): the member match's tolerant edge
moved to the TYPED form (receiverTypedTolerantArity — the
receiverDropped type conjunct, K236d/M63); the helper above stays
the LOCATOR's untyped form.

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

RECEIPTED RESIDUAL — RE-DERIVED ROUND 3 BY RUN (the probes P1-P3,
  scratch cells on the pre-R18 tree, force-clean): the equal-arity
  same-line phantom is NOT an admit-direction residual — the
  leg-3 sibling cap abstains it UPSTREAM of the attestation (P3:
  `init("s")` self-call, no parse error → POSSIBLE with the
  witness-cap limitation — the phantom's garbage-param un-proved
  text sibling carries arity 1 == base 1 and caps; the member
  match PASSES but never matters). P1 (the same + a parse error)
  → POSSIBLE the same way. P2 (the zero-formal composite: base
  `init()`, child missed-family `init()` with a same-line
  self-call) → NO FACT AT ALL — a zero-arg @Inject initializer
  has no parameter to bind, so the zero-formal shape is
  UNREACHABLE through the witness channel. STRUCTURAL GUARANTEE
  (round-4 finding 7): a same-line body phantom can NEVER borrow
  the real member's canonical domain — the windowed
  declaration-identity check (JavacMemberCorrelation:248-274)
  requires the index member's startOffset inside the EXTRACTED
  declaration's window, and the real member's javac start (the
  header) always precedes the call text, so the correlation
  always declines and the phantom key is always TEXT — the
  `init(Foo .class)`-shaped whitespace-bearing fragment (the one
  spelling that would otherwise prove identity and escape the
  cap) is closed by this same mechanism. The post-R18
  same-line-phantom family is therefore FULLY CLOSED: non-
  colliding arity → the arity conjunct abstains; colliding
  arity → the leg-3 cap abstains upstream; zero-formal → no
  fact channel. NO standing admit-direction residual remains
  from this family. The standing residuals after R18 are
  receipted as: the two ABSTENTION-direction anchor divergences
  (modifier-above-name; comment-@) and the extractor's own miss
  families — all decline-direction. The declaration-formal
  SHAPE follow-up pointer is DROPPED (nothing admit-direction
  remains to close). RESOLVED: the minting table lives in Probes (a).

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
  are the receiver-bearing CONTROL cells — none discriminates the
  A+1 arm, the REV-2 finding-2 receipt).
- Mutations (re-derived round 3 by run; DISAMBIGUATED round 8 by
  run — the two recipes were conflated; M61 RE-RUN round 9
  post-fold, by run with the arm-(a) pass-through): M61 (remove
  the arity conjunct — revert to the R17 multiset) → K236 arms
  (a) AND (d) (the round-3 derivation confirmed: the P4d phantom
  passes the line-only multiset a fortiori; the EVIDENCE-era
  "K236 reds" receipt was pre-K236d and the round-8 "arm (a)
  only" sharpening was un-run — corrected here by run); M62 (the
  A+1-ARM kill: the tolerant pass removed entirely) → K236r
  arm (c) only (re-run against the typed helper post-fold); M63
  (the TYPE-CONJUNCT kill: name-only revert) → K236d arm (d) only;
  M57/M58 re-verified (K234+K235/K184/K185/K234c-d). M59 IS
  KILL-LESS POST-R18 — RECEIPTED, not a mutation: its R17 kill
  (K235b) dies because the arity conjunct backstops it (phantom
  arity 0 vs index 1 → the member match abstains under ANY
  error-check placement), and NO alternative kill shape exists
  (probed: equal-arity phantoms are leg-3-capped upstream — P1/
  P3 read POSSIBLE under the pre-R18 tree; the zero-formal shape
  mints no fact — P2; a zero-index-count name keeps M59's
  zero-count-sited check; a genuinely-complete extraction makes
  attesting CORRECT, so the divergence there is over-abstention,
  the decline direction). COMPOSITION RECEIPT (round-4 finding 6,
  the "no probe by inspection" rule): K235b-under-M59 ≡ K236-
  post-R18 — the identical composite (the parse error is
  M59-invisible at a positive count, and the arity conjunct
  abstains the same phantom either way), so K236's GREEN run
  exercises exactly the M59 path; an EVIDENCE-time one-shot M59
  run over K236/K235b + the neighborhood (expecting ZERO reds)
  receipts the equivalence by run, not inspection alone. The R17 exact-partition receipt (M59
  kills K235b) is SUPERSEDED at GREEN with a pointer here; Fix
  A's unconditional placement is RECEIPTED as defensive with a
  decline-direction-only difference post-R18 (its live pin
  migrates to the SATURATION GUARD (bot finding 4950954445 —
  treat ≥10000 captured ERROR diagnostics as a failed build;
  NOT yet landed: the -Xmaxerrs/-Xmaxwarns RAISE landed in R17,
  the guard is this PR's pending follow-up decision)). M60 re-verified per its own R17 receipt
  (K235a's phantom is at the CALL line — the arity conjunct
  never sees it; the line match still abstains).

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
  self-call — the canonical case of the R17-era standing
  residual — is receipted CLOSED by P2 (no fact channel); the
  K236 fixture pins the arity-1 class, and the zero-formal class
  needs no fixture (REV-7: the REV-2 framing is superseded by the
  REV-4 closure receipt — no admit-direction remainder exists).
(b) The receiver arm on the conjunct: a receiver-bearing REAL
  declaration (`Child236 this` first param) with index arity A —
  tolerant match A+1-with-this (the K188b shape, by suite run).
(c) RESOLVED by subsumption (round-6 finding 6, receipted): the
  admit-direction varargs spelling is EQUAL-ARITY (raw 1 == index
  1, the raw-String[]-fold and the erased-javac-arity agree,
  probed round-1) — subsumed by P3's leg-3-cap receipt (the
  equal-arity phantom caps upstream); a MISMATCHED varargs
  spelling over-abstains (the safe direction). No separate run
  needed; the P4d probe series additionally receipts the
  TYPED-tolerant-arm channel (see the impl-review round-1
  finding-4 fold).
(d) RESOLVED (round-1, by run on BOTH pinned JDKs 17 AND 25;
  receipted in the K236/K236b cell entries): javac legality of
  the K236 fixtures (the self-call overload resolution inside
  the missed override).

## Blast radius

Every attestation-consuming cell (the K184-K235 neighborhood + the
full suite): the conjunct narrows the extractor-side match set, so
the failure direction is OVER-abstention of existing DEFINITEs —
the full suite is the pin; the neighborhood runs per item. The
receiver-tolerance arm is pinned by K236r/M62 ALONE (REV-2
finding 2: no existing cell consults the A+1 arm — K188b's
receiver is on the base, K199/K200's grades never reach the
attestation value); its failure direction is over-abstention
(safe).

## Stale prose (extended round-1 finding 3 — three more sites)

- extractionAttestedByIndex's javadoc: the RECEIPTED RESIDUALS (ii)
  paragraph — the same-line body phantom family moves to
  CLOSED-by-K236 (round-3 re-derivation: no admit-direction
  remainder exists; the residual list keeps only the
  abstention-direction anchor divergences and the extractor miss
  families).
- ROUND 4: the ERROR-COMPLETENESS javadoc paragraph's
  "(K235b pins the positive-count arm)" citation (:1407) —
  FALSIFIED by the M59 kill-less receipt (the arity conjunct
  backstops K235b; nothing pins the unconditional placement) —
  re-worded at GREEN with a pointer at the R18 plan.
- classifyRetention's javadoc residual paragraph: same update.
- The R17 plan's residual receipts: superseded-note (the
  follow-up-scope pointer now points at R18's landed fix).
- receiverTolerantArity's OWN javadoc (:1800-1814): the "A DEFENSIVE
  site: no current shape discriminates the tolerance" claim is now
  FALSE — the member match adds a second, NON-defensive consumer
  (K236's grade and every receiver-bearing child attestation ride
  the tolerance); re-worded with both consumers named. SUPERSEDED
  (round-3 finding 5): the round-1 fold moved the member match to
  the TYPED helper — the final javadoc names ONE consumer (the
  locator) with the M62-pin migration note; the two-consumers
  wording above is the GREEN-era intermediate, historical.
- The member-match javadoc paragraph (:1413-1446): BOTH the
  "MULTISET containment per (name, line)" phrase AND the
  "Extractor extras are harmless (the test only fails on index
  count > extractor count at a line)" parenthetical (:1443-1444)
  — the latter is falsified by the greedy+arity form (K236 fails
  at EQUAL counts); both re-worded.
- The R17 Fix B inline comment (:1518-1527): "so it can no longer
  mask a miss at equal counts" is FALSE for the same-line body
  phantom; re-worded to the greedy+arity form.
- ROUND 3: the K235 cell javadoc (FactsTest:20802-20826) — arm
  (b)'s "the {name, line} match passes on the error-free tree",
  "so only the UNCONDITIONAL error check abstains", and "the
  guard is load-bearing in both arms" all go stale post-R18
  (arm (b)'s guard is redundant with the arity backstop) —
  re-worded at GREEN.
- ROUND 2: the two helper javadocs indexMethodLineCounts
  (:1548-1550, "the index side of the (name, line) multiset") and
  extractorLineCounts (:1570-1572, "the extractor side of the
  (name, line) multiset") describe the count-multiset form the
  greedy+arity match replaces — rewritten in place at GREEN with
  the signature change (their map-of-counts shape does not
  survive the per-member greedy).


## Sibling sweep

The conjunct lives in the existing member match
(extractorLineCounts / its replacement) — no new consumers of
absence-as-certainty; the R16/R17 sibling-sweep receipt carries.
The arity machinery (receiverTolerantArity) is REUSED, not copied
(single-sourced at its existing site). HISTORICAL MARKER (REV 8, the
impl-review round-1 finding-4 fold): the member match's tolerant
edge moved to the TYPED form (receiverTypedTolerantArity, the
receiverDropped type conjunct — the untyped arm false-attested the
P4d shape); the locator keeps the untyped helper, so there are now
TWO arity helpers with DIFFERENT contracts, not a single source —
the typed form is the member-match-specific strengthening, pinned
by K236d/M63.

## Gates/loop

Plan-review loop > 90 BEFORE implementation; RED (K236 red by run),
GREEN, mutations M61 + M62 (+ M57/M58/M60 re-verified), full gates;
the ONE-SHOT M59 run at EVIDENCE over K236/K235b + the neighborhood
(zero reds expected — the composition receipt, by run not
inspection); impl review + fresh-eyes; push; the receipt on the
bot's 4950954454 reply (the open demand thread; 4950762814 is the
superseded earlier escalation); @coderabbitai full review; never
resolve the thread ourselves.

## Revision log

- REV 1 (2026-12-16; the demand thread later re-escalated as
  4950954454 — the REV-6 disambiguation): consolidated from the
  bot's 4950762814 reply,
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
- REV 4 (2026-12-16): adversarial plan-review round 3 folded (4
  findings, conf 89; findings 1+2 resolved by RUN — scratch probe
  cells P1/P2/P3 on the pre-R18 tree, force-clean):
  1. (MAJOR) M59's kill dies post-R18 (the arity conjunct
     backstops K235b; no alternative shape diverges in the admit
     direction — probed) — M59 RECEIPTED kill-less; the R17
     exact-partition receipt superseded at GREEN; Fix A's
     unconditional placement receipted defensive
     (decline-direction-only difference).
  2. (MODERATE) The equal-arity residual receipt was WRONG by
     direction — probed: init("s") shapes are leg-3-capped
     upstream (P3/P1 → POSSIBLE with the witness-cap limitation);
     the zero-formal shape mints no fact (P2). The post-R18
     same-line-phantom family is FULLY closed; the standing
     residuals are all abstention-direction; the
     declaration-formal-SHAPE follow-up pointer dropped.
  3. (MINOR) The K235 cell javadoc added to the stale-prose sweep.
  4. (MINOR) The "Extractor extras are harmless" parenthetical
     named in the member-match sweep item (K236 falsifies it at
     EQUAL counts).
- REV 5 (2026-12-16): adversarial plan-review round 4 folded (7
  doc-level findings, conf 90; the REV-4 substance verified
  CORRECT — the M59 walk complete, the closure claim sound, the
  K236 RED premise intact):
  1. (MODERATE) The blast-radius section's stale REV-1 claim
     ("receiver-tolerance arm mandatory, K188b/K199/K200 red")
     corrected — the arm is pinned by K236r/M62 alone.
  2. (MODERATE) The sweep gained the ERROR-COMPLETENESS javadoc's
     "(K235b pins the positive-count arm)" citation — falsified
     by the M59 receipt.
  3. (MINOR) The dead "PROBE at plan review" prose replaced with
     a RESOLVED pointer.
  4. (MINOR) The orphan empty heading removed.
  5. (MINOR) The saturation-guard receipt clarified: the
     -Xmaxerrs RAISE landed in R17; the GUARD (bot 4950954445)
     is pending; the IDs disambiguated (4950954445 = saturation,
     4950954454 = the R18 arity demand).
  6. (MINOR) The M59 kill-less receipt gains the COMPOSITION
     statement (K235b-under-M59 ≡ K236-post-R18) plus an
     EVIDENCE-time one-shot M59 run over the neighborhood — by
     run, not inspection.
  7. (MINOR) The residual paragraph gains the windowed-check
     structural guarantee (the phantom key is always TEXT — the
     init(Foo .class) spelling is closed by the same mechanism).
- REV 6 (2026-12-16): adversarial plan-review round 5 folded (5
  doc-level findings, conf 91; all seven REV-5 folds verified
  landed, the design substance verified exact against the code):
  1. (MODERATE) The demand-comment ID made consistent — the body
     now cites 4950954454 (the open demand thread) at the title
     and the receipt step; 4950762814 annotated as the superseded
     earlier escalation; the REV-1 log entry annotated.
  2. (MODERATE) The Gates/loop mutation checklist corrected —
     M62 added (the receiver-arm's only mutation pin), M59
     removed from the mutation list (receipted kill-less) and
     the EVIDENCE-time one-shot M59 run added to the operational
     sequence (zero reds expected).
  3. (MINOR) The TDD-cells "receiver-bearing discriminators"
     wording corrected — K188b/K199/K200 are CONTROL cells
     (none discriminates the A+1 arm).
  4. (MINOR) Probes (d) marked RESOLVED with a pointer (the
     round-1 by-run receipt on both JDKs).
  5. (MINOR) The fold-6 "receiptes" typo fixed.
- REV 7 (2026-12-16): adversarial plan-review round 6 folded (1
  MINOR doc finding, conf 93; all five REV-6 folds verified
  landed, the mutation matrix coherent, every code anchor
  re-verified exact): probe (a)'s final sentence reworded from
  the superseded REV-2 framing (the zero-formal self-call as a
  "standing residual's canonical case") to the CLOSED framing
  (receipted CLOSED by P2; the K236 fixture pins the arity-1
  class; no admit-direction remainder exists per the REV-4
  closure receipt).
- REV 8 (2026-12-16, post-implementation — the impl-review
  round-1/round-2 folds, receipted in the 11d920cf and follow-up
  commit messages): the untyped A+1 tolerant arm FALSE-ATTESTED
  the P4d shape (a compiling error-free phantom whose call
  arguments mint a this-named first parameter — probed by run,
  the probe series P4a-d receipts the near-miss shapes); the
  member match's tolerant edge is now TYPED
  (receiverTypedTolerantArity — the receiverDropped type
  conjunct). New K236d arm (the P4d shape) + mutation M63; M62
  disambiguated from M63 BY RUN (the ARM kill → arm (c) only;
  the TYPE-CONJUNCT kill → arm (d) only — the round-2 reviewer's
  expected outcome was corrected by the run). The three lost
  prose folds (a fold-script abort) landed for real. The
  residual-reachability derivation (round 2): the typed
  conjunct's phantom escape requires a first fragment whose
  split type text ends in the child's simple name — every legal
  error-free expression form yields surviving punctuation (=,
  ., )) — structurally unreachable as far as derivable from
  the split code; the receipt conservatively keeps it
  documented.
