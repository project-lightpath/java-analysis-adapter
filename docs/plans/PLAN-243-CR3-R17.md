# PLAN-243-CR3-R17 — the bot's member-level escalation (4948234522 on 4935586428)

Branch `issue-243-heavy-lifts-v2` (the plan head; `ed1ccfb9` pushed, gates green).
The bot accepted the R16 guard's direction ("the new guard caps the
missed-override case covered by K234") but holds the thread open: the
two residuals R16 receipted as bounded-by-contrivedness are now
REQUIRED closed, verbatim:

1. "At Line 1504, equal method counts can hide a missed override
   behind a phantom same-name match." (the phantom residual)
2. "The guard also checks error codes only when the index count is
   zero, so a parse error can hide an overload when the count is
   positive." (the positive-count parse residual)

"Please match indexed members to extracted declarations and abstain
when errors can make the index incomplete. Add regression cases for
both residuals."

## The two fixes

### Fix A — UNCONDITIONAL error abstention (the positive-count parse residual)

Move the MEMBER_PRESERVING_ERROR_CODES check OUT of the
`indexCount == 0` branch to the TOP of the oracle (after entry
selection, before the name loop): the child file recording ANY code
outside the member-preserving resolution family abstains the WHOLE
attestation, regardless of counts. The R16 indexCount==0-sited check
was the minimal form; the bot's residual is the same error class at
positive counts, and the fix is the same abstention, unconditional.
The resolution family (attribution-phase: doesnt.exist,
cannot.find.symbol, cannot.access, cant.resolve, cant.resolve.
location, cant.apply.symbol) still attests — the stub-less fixtures'
ever-present class (K234c/K184/K185 unchanged); the allowlist's
fail-safe direction (unknown benign code over-abstains) and the
ORDER-NONDETERMINISM receipt carry over verbatim.

THE DROP-PREMISE CORRECTION (round-1 finding 4 — probed by run on
the pinned JDK): javac 17.0.21 KEEPS post-error members in ALL NINE
probed shapes including the exact K234e text (`int broken = ( ;`
before the miss-family override: the override IS indexed) and the
two-overload variants — the R16 claim "a parse error DROPS it from
the index" does NOT reproduce on the K234e shape (the R16 round-1
reviewer's scratch probe showed a drop, but on a DIFFERENT error
shape — the two probes disagree and the R17 nine-shape matrix is the
more systematic; the constructibility probe below arbitrates). The
CONSEQUENCES: (i) K234e currently abstains via PARITY (index init=1
> extractor=0), NOT via the zero-count branch — its javadoc, the
guard's inline comment, and the R16 plan amendment all carry the
false "DROPS" mechanism and must be RE-WORDED to the real one
(round-1 finding 7b); (ii) the bot's positive-count scenario needs a
DIFFERENT cell design (K235b, below); (iii) the UNCONDITIONAL
placement is still principled — the R16 reviewer's drop observation
stands for SOME error shape, and the family boundary (attribution =
preserving, parse = possibly-dropping) is the receipted line.

### Fix B — MEMBER-LEVEL matching (the phantom residual; REV 2 per round-1 findings 1/3/5/6/8/10)

Replace per-name count parity with a LINE-ANCHORED member match: for
EVERY index METHOD member of the entry whose name is in
`survey.baseNames()`, an extracted declaration with the SAME NAME
must exist at the SAME SOURCE LINE, OWNED by the child type.

THE EXTRACTOR ANCHOR (round-1 finding 1 — probed): `MethodInfo.line()`
DIRECTLY — 1-based, anchored at the annotation `@` when present,
else the name token; NO lineAt/start conversion (MethodInfo.start is
the MATCH-BOUNDARY char — the previous member's closing brace — and
the conversion would false-abstain every attestation including K184;
probed: javac's startLine == MethodInfo.line() on every single-line
and annotation-header shape, javac anchoring at the first annotation
line). EXACT-line matching, NEVER ±1 (round-1 finding 10 — probed:
the one divergence is a modifier-above-name header WITHOUT
annotations (javac = modifier line, extractor = name line), an
ABSTENTION-direction residual no current fixture exhibits; ±1 would
needlessly widen the phantom match window. Receipted).

THE OWNERSHIP CONJUNCT (round-1 finding 6) is KEPT: the extracted
counterpart must satisfy `typeContaining(declarationStart(...))
.equals(typeName)` — two method headers can legally share one line,
so a nested/same-file type's same-name method must not satisfy the
child's match. Already computed by the R16 code; carried into the
match.

MATCH FORM (round-1 finding 8): MULTISET CONTAINMENT per (name,
line): the index's method members at a given (name, line) must be at
most as many as the extractor's same-(name, line) declarations owned
by the child — same-name one-line overloads (probed legal) defeat
existence-matching; the multiset form is strictly stronger at the
same cost.

NULL/NON-POSITIVE POSITIONS (round-1 finding 5) FAIL CLOSED: enum
`values`/`valueOf` and record accessors index as METHOD members with
a NULL MemberPosition (probed) — a base-named METHOD member with a
null or non-positive startLine abstains. (Bridges are moot — the
index build never calls generate(); probed one member per generic
override. Receipt line.)

THE PHANTOM KILL: a call-statement phantom (`return init(null);` on
its own line — round-1 finding 2: the one-line `... call() { return
init(null); }` shape mints NOTHING, the `call` match consumes the
`{` boundary and the `;` cannot start a new match; the phantom needs
the call statement at a fresh boundary: a multi-line body. Receipt)
lands on the CALL line — a different line from the indexed member's
→ no match → abstain.

RECEIPTED RESIDUAL (round-1 finding 3 — the "can never stand in"
absolute is FALSE, probed): `@Override public <T> @Ann234 String
init(H h) { return init(h); }` — the header is extractor-missed but
the member's OWN BODY mints a phantom at the DECLARATION's line; the
{name, line} match is satisfied by the phantom and Fix B
false-attests. Contrived (the missed member's own body must mint a
same-named phantom at the declaration line); closing it needs
call-site discrimination (the phantom's captured "parameters" are the
call arguments, not the declaration formals — an arity/parameter-
shape conjunct is follow-up scope). Error-free files retain this
residual; files with out-of-family errors abstain via Fix A (the
K235b cell pins exactly that composite).

Extraction extras remain harmless by construction (per-index-member
direction).

## TDD cells (K235, extending the K234 cell; REV 2 per findings 2/4)

- K235a (RED, the phantom residual; fixture pinned per round-1
  finding 2): the K234a shape (a missed `<T> @Ann234 String
  init(Helper235 h)` override) PLUS a call statement minting a
  phantom — the call MUST sit at a FRESH boundary: a multi-line
  body, e.g.
  `public String call() {
  return init(null);
}`
  (the one-line form mints NOTHING — the `call` match consumes the
  `{` boundary and the `;` cannot start a new match; probed). The
  phantom gives extractor init-count 1 == index init-count 1 under
  count parity → R16 FALSE-ATTESTS; the member-level match finds the
  indexed member's line unmatched (the phantom is at the CALL line)
  → abstains. Assert POSSIBLE + the witness-cap limitation.
- K235b (RED, the positive-count error residual; REDESIGNED per
  round-1 finding 4 — the R16 drop-premise does not reproduce on the
  K234e shape): the finding-3 composite — the missed override whose
  OWN BODY mints a same-line phantom
  (`@Override public <T> @Ann234 String init(Helper235 h) {
  return init(h); }` — the {name, line} match PASSES on the
  error-free tree, the receipted residual) PLUS an out-of-family
  parse error elsewhere in the child file (a non-brace-corrupting
  `int broken = ( ;` in a separate member, probed to record
  non-family codes without breaking the textual channel). Under
  R16/Fix-B-only: member-match passes, counts equal → FALSE-ATTEST;
  Fix A's UNCONDITIONAL abstention (the parse codes) kills it.
  Assert POSSIBLE. This cell is M59's ONLY kill: reverting Fix A to
  the zero-count-sited check leaves the base name's index count
  POSITIVE (1) → no error check → false-attest → reds.
  CONSTRUCTIBILITY PROBE (mandatory, run before RED — the plan's own
  rule): (i) does the body-phantom shape mint at the declaration
  line (round-1 finding 3 probed YES on a scratch harness —
  re-probe on the adapter tree); (ii) does the composite's parse
  error keep the override INDEXED (so the member-match path, not
  parity, is what passes); (iii) javac legality of the composite.
- K235c (controls): K234c/d/e re-run green under the new guard (the
  genuine-absence attestation, the baseNames scoping, and the
  member-degraded abstention all unchanged — NOTE per finding 4:
  K234e abstains via the MEMBER-MATCH path now (the indexed override
  has no extractor counterpart at its line), not the zero-count
  branch; its assertion is unchanged); K234a/b re-run green.
- Mutations: M59 (revert Fix A to the zero-count-sited check) →
  K235b reds (its only kill — the cell is designed for it); M60
  (revert Fix B to count parity, Fix A retained) → K235a reds; M58
  (never-CERTAIN) still reds K234c/K234d/K184/K185 (kill list
  unchanged); M57 (unconditional CERTAIN) still reds K234a/K234e +
  K235a/K235b.

## Blast radius (must-verify)

- The line-anchor probe (Fix B's ±): every leg-consumer cell whose
  children carry base-named methods — K184/K185 (their children
  declare same-name siblings; the anchors must match), K188/K188b/
  K199/K200 (leg-2 claim arms — the guard runs after the claim, but
  the sibling cap reads the declared map, unchanged), the K213
  family (count assertions), K226 (the suppression cell). The full
  suite is the pin; the targeted neighborhood runs per item.
- The unconditional error abstention: every stub-less fixture child
  with base-named methods records the resolution family (probed:
  [doesnt.exist, cannot.find.symbol, cant.resolve] — all in-family)
  → attested. A fixture recording an out-of-family code (e.g., a
  generic-method warning?) would now abstain where R16 attested —
  the full suite catches any such cell.

## Sibling sweep (the loop's rule)

The R16 guard's sites are the only absence-as-certainty consumers
(receipted in R16's plan, re-verified by the round-1 fresh-eyes).
The escalation touches only `extractionAttestedByIndex` — no new
consumers. The line-conversion helper is NEW shared text: single-
sourced beside the guard (never a transposed copy of an existing
lineAt — the scanner's own lineAt is a SourceFile method; the guard
works on the file's source directly; PROBE which form is available
in the static context and single-source accordingly).

## Probes (run before the RED; REV 2 — the round-1 probes already ran)

(a) RESOLVED (round-1 finding 1, probed): index startLine ==
MethodInfo.line() on annotation and single-line headers; the
modifier-above-name-without-annotations divergence is the receipted
abstention-direction residual; EXACT matching adopted (finding 10).
(b) ARBITRATION OPEN (finding 4): the nine-shape matrix kept
post-error members; the R16 scratch probe showed a drop on a
different error shape — run the unclosed-block-comment candidate and
one brace-structure probe; the outcome ARBITRATES the two probes but
does NOT change the design (Fix A is unconditional regardless; the
drop premise's prose is corrected to the K234e reality per
finding 7b).
(c) RESOLVED (finding 2, probed): the phantom mints ONLY at a fresh
boundary — the multi-line call body; the fixture is pinned.
(d) EXTENDED (finding 9): the error-code census over EVERY
attestation-consuming cell the blast radius names — K184/K185/K188/
K188b/K199/K200/K226/K234's children — any out-of-family code that
would newly abstain under Fix A. Warnings are moot
(recordErrorCodesByFile records Kind.ERROR only; receipt line).
(e) NEW (finding 3, probed on scratch; re-probe on the adapter
tree): the K235b composite — the body-phantom at the declaration
line + the separate parse error; javac legality, phantom line, index
retention of the override, and the error codes recorded.

## Stale-prose obligations (round-1 finding 7 — the plan's own rule)

(a) extractionAttestedByIndex's javadoc RECEIPTED RESIDUALS (ii) and
the zero-count branch's inline receipt both say "follow-up scope"
for exactly what this round implements — rewritten at GREEN to the
closed state, pointing at K235a/K235b.
(b) The K234 cell javadoc, the guard's inline comment, and the R16
plan amendment's "parse error DROPS it from the index" mechanism —
contradicted by the finding-4 probe on the K234e shape — re-worded
to the real mechanism (the override stays indexed; K234e abstains
via the member-match/parity path, and Fix A's unconditional check
covers the drop-capable error shapes).

## Gates/loop

Plan-review loop > 90 BEFORE implementation; RED (K235a/K235b red by
run), GREEN, mutations M59/M60 (+ M57/M58 re-verified), full gates;
impl review + fresh-eyes on the diff; push; the receipt on the bot's
4948234522 reply; @coderabbitai full review re-request; never
resolve the thread ourselves.

## Revision log

- REV 1 (2026-12-16): consolidated from the bot's 4948234522 reply
  (the two escalated residuals + the member-level demand), the R16
  residual receipts, and the index/extractor API reads
  (MemberPosition.startLine, MethodInfo.start, the lineAt family).
- REV 2 (2026-12-16): adversarial plan-review round 1 folded (10
  findings — 4 blocking, all run-probed on the pinned JDK):
  1. (BLOCKER) Fix B's extractor anchor is `MethodInfo.line()`
     DIRECTLY (probed == javac startLine on real shapes);
     start+lineAt false-abstains everything including K184.
  2. (BLOCKER) The K235a phantom requires a fresh boundary — the
     one-line call shape mints nothing; the multi-line body fixture
     is pinned.
  3. (BLOCKER) The "phantom can never stand in" absolute is FALSE
     (probed: a same-line body-phantom at the declaration) —
     receipted as the contrived residual; K235b builds on it.
  4. (BLOCKER) The K235b drop-premise does NOT reproduce (nine-shape
     probe: javac keeps post-error members, including the exact
     K234e text) — K235b redesigned as the finding-3 composite +
     parse error (M59's only kill); the false "DROPS" prose in three
     places is re-worded; K234e's actual abstention path corrected.
  5. Null-position index members (enum values/valueOf, record
     accessors) fail closed.
  6. The ownership conjunct kept in the match.
  7. The stale-prose obligations enumerated (both "follow-up scope"
     residuals + the three "DROPS" sites).
  8. The match is multiset containment per (name, line).
  9. The census extended to every blast-radius cell; warnings moot.
  10. EXACT-line matching; ±1 rejected (the modifier-line divergence
      is the receipted abstention-direction residual).

## Revision log

- REV 1 (2026-12-16): consolidated from the bot's 4948234522 reply
  (the two escalated residuals + the member-level demand), the R16
  residual receipts, and the index/extractor API reads
  (MemberPosition.startLine, MethodInfo.start, the lineAt family).
