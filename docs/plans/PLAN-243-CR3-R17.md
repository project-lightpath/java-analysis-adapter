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
the round-1-observed divergence is a modifier-above-name header
WITHOUT annotations (javac = modifier line, extractor = name
line), an ABSTENTION-direction residual no current fixture
exhibits; ±1 would needlessly widen the phantom match window.
Receipted. ROUND-2 FRESH-EYES ADDITION, also receipted in the
oracle javadoc: a SECOND probed divergence — a `@` inside a
javadoc/line comment preceding the member becomes the extractor
anchor line while javac anchors past it (the METHOD match spans
the masked comment) — same abstention-direction class; the proper
fix (comment-stripped anchor resolution) is follow-up scope).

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
  finding 2 + round-2 finding 3): a FRESH k235a root with the
  wiring PINNED — base `init(Helper235 h)` generic, child
  `<T> @Ann234 String init(Helper235 h)` missed-family, the
  Helper235 FILE PRESENT (REV 3 wiring discipline; REV 4 round-3
  finding 3 splits the two hazards: K235a's mixed-wiring hazard is
  SCENARIO VALIDITY — `init(Helper235 h)` cannot be a genuine
  override of `init(Helper234 h)`, and the cell must abstain via
  the MEMBER MATCH (in-family codes are REQUIRED here, so the S9
  in-family-only observation is benign for this cell); the S9
  un-green-able hazard belongs to K235b, whose abstention must come
  from Fix A and is foreclosed when the wiring is the only error
  source) — PLUS a call statement minting a phantom — the call MUST sit at a FRESH boundary: a multi-line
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
  round-1 finding 4 — the R16 drop-premise does not reproduce on
  the K234e shape; the SAME Helper235-present wiring discipline per
  round-2 finding 3): the finding-3 composite — the missed override whose
  OWN BODY mints a same-line phantom
  (`@Override public <T> @Ann234 String init(Helper235 h) {
  return init(h); }` — the {name, line} match PASSES on the
  error-free tree, the receipted residual) PLUS an out-of-family
  parse error elsewhere in the child file (a non-brace-corrupting
  `int broken = ( ;` in a separate member, probed to record
  non-family codes without breaking the textual channel). Under
  R16/Fix-B-only: member-match passes, counts equal → FALSE-ATTEST;
  Fix A's UNCONDITIONAL abstention (the parse codes) kills it.
  Assert POSSIBLE. This cell is M59's ONLY kill (CENSUS RECEIPTED
  by run at EVIDENCE, scope-completed at the round-2 closure: M59
  and M60 were each run over the full blast-radius neighborhood —
  K184/K185/K188/K188b/K199/K200/K213/K226 — all 8 cells green
  under BOTH mutations, plus K234 (receipted in the f3141b6e
  EVIDENCE message) — so probe (d)'s "K234's children" scope is
  covered. SUPERSEDED by R18 (PLAN-243-CR3-R18 REV 4, the M59
  kill-less receipt): the ARITY conjunct backstops K235b, so M59
  no longer kills ANY cell — the exact-partition receipt for M59
  is historical; see the R18 plan's composition receipt and the
  EVIDENCE-time one-shot M59 run (zero reds expected). The mutation run is the STRONGER observable than the
  error-code enumeration for the exact-partition claim (a green
  verdict under the mutation proves no cell's grade moved, which
  subsumes the code census); the R17-era partition held at the
  time — M59 killed K235b only, M60 killed K235a only, both now
  superseded, see above):
  reverting Fix A to the zero-count-sited check leaves the base
  name's index count
  POSITIVE (1) → no error check → false-attest → reds.
  CONSTRUCTIBILITY PROBE (mandatory, run before RED — the plan's own
  rule): (i) does the body-phantom shape mint at the declaration
  line (round-1 finding 3 probed YES on a scratch harness —
  re-probe on the adapter tree); (ii) does the composite's parse
  error keep the override INDEXED (so the member-match path, not
  parity, is what passes); (iii) javac legality of the composite
  (round-2 probed LEGAL on a scratch mirror — all four legs ran);
  (iv) REV 4 (round-3 finding 2): the phantom's declared-map METADATA
  ARITY is 0 — SourceMetadataScannerTextLayer19.parameters DROPS
  single-token call arguments (`null`, `h`) at the `separator < 0 →
  continue` rule (:212-221), so the phantom's parameter list is
  EMPTY and the CR2 leg-3 sibling cap's arity conjunct (sibling
  arity == base arity 1) CANNOT fire — without this the cap would
  hold the fact at POSSIBLE pre-fix and both cells would GREEN at
  RED (a visible break against the plan's red-by-run gate). The
  RED run's REDNESS (the actual pre-fix grade DEFINITE against the
  cells' asserted POSSIBLE) subsumes the arity check — the cells
  keep asserting POSSIBLE; no DEFINITE assertion is added.
- K235c (controls): K234c/d/e re-run green under the new guard (the
  genuine-absence attestation, the baseNames scoping, and the
  member-degraded abstention all unchanged — REV 3 round-2 finding 1:
  K234e abstains via FIX A's UNCONDITIONAL check (its child records
  out-of-family codes, S4-probed) — the member match never runs on
  the fixed tree; it is the M59-path BACKSTOP only); K234a/b re-run
  green. K234e's assertion VALUE is unchanged (POSSIBLE); its
  MESSAGE is re-worded per the stale-prose obligations below.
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
consumers, and NO new shared text (REV 3, round-2 finding 4: the
REV-1 "line-conversion helper" paragraph is dead prose — Fix B
anchors to `MethodInfo.line()` DIRECTLY per round-1 finding 1; no
conversion helper exists or is built).

## Probes (run before the RED; REV 2 — the round-1 probes already ran)

(a) RESOLVED (round-1 finding 1, probed; round-2-closure finding 2
amended): index startLine == MethodInfo.line() on annotation and
single-line headers; TWO probed divergences are the receipted
abstention-direction residuals — modifier-above-name-without-
annotations (round 1) and the comment-@ anchor (round-2 fresh-eyes:
a `@` inside a preceding javadoc/line comment becomes the extractor
anchor line; proper fix is follow-up scope); EXACT matching adopted
(finding 10).
(b) REV 4 (round-3 finding 4): the unclosed-block-comment shape is
ALREADY probe-settled (S6: it DROPS the member, recording
unclosed.comment/premature.eof — out-of-family) — the
family-boundary receipt behind Fix A's unconditional placement is
probe-backed. The OPEN legs are the brace-structure probe and the
adapter-tree re-run; neither changes the design (Fix A is
unconditional regardless; the drop premise's prose is corrected to
the K234e reality per the stale-prose obligations).
(c) RESOLVED (finding 2, probed): the phantom mints ONLY at a fresh
boundary — the multi-line call body; the fixture is pinned.
(d) EXTENDED (finding 9; REV 3 round-2 finding 6 adds the K213
family): the error-code census over EVERY attestation-consuming
cell the blast radius names — K184/K185/K188/K188b/K199/K200/
K226/K213/K234's children — any out-of-family code that would newly
abstain under Fix A. K213's base declares a FIELD only (the
guard's verdict is consumed solely by the baseMethodKeys loop) —
censused anyway; the census outcome ARBITRATES the "M59's ONLY
kill" exact-partition receipt (a second positive-count
out-of-family code would gain a second cell). Warnings are moot
(recordErrorCodesByFile records Kind.ERROR only; receipt line).
(e) NEW (finding 3, probed on scratch; re-probe on the adapter
tree): the K235b composite — the body-phantom at the declaration
line + the separate parse error; javac legality, phantom line, index
retention of the override, and the error codes recorded.

## Stale-prose obligations (round-1 finding 7 + round-2 finding 2)

(a) extractionAttestedByIndex's javadoc RECEIPTED RESIDUALS (ii) and
the zero-count branch's inline receipt both say "follow-up scope"
for exactly what this round implements — rewritten at GREEN to the
closed state, pointing at K235a/K235b.
(b) The K234 cell javadoc, the guard's inline comment, and the R16
plan amendment's "parse error DROPS it from the index" mechanism —
re-worded to the real mechanism (the override STAYS indexed on the
K234e shape; the unclosed-block-comment shape DOES drop —
S6-probed — and Fix A's unconditional check covers every
drop-capable shape without inspecting which).
(c) REV 3, extended REV 4 (round-3 finding 1): the WHOLE
extractionAttestedByIndex javadoc span ~:1389-1413 — THREE sentences
in the zero-count paragraph (the "A ZERO index count abstains
unless..." description of the branch Fix A REMOVES, the "a syntax
error before a member drops it" premise — S4-disproved on the
K234e shape, and "A POSITIVE count is trustworthy" — the bot's
residual verbatim, the exact sentence Fix A retracts) AND the PARITY
paragraph ~:1403-1413 ("at most as many as", "the test only fails
on index-count > extractor-count") AND the "the index's zero
counts are clean" summary sentence ~:1399-1401 — BOTH re-worded to
the MEMBER-MATCH form (Fix B's mechanism). The THREE zero-count
sentences are re-worded to the UNCONDITIONAL form (Fix A's
mechanism — the error check runs before the name loop, regardless
of counts). The inline "no parity check is possible" escape note
(~:1459-1460) rides along with the member-match re-word.
(d) classifyRetention's javadoc (~:1550-1554) restates "the
parity-precision bound (phantom methods can mask misses at equal
counts)" — closed by Fix B up to the receipted same-line
body-phantom; re-worded.
(e) The K234e arm-(e) INLINE comment (~FactsTest:20495) and its
ASSERTION MESSAGE (~:20543: "the override dropped from BOTH
inventories" — false, S4: the index retains it; "the zero index
count attests NOTHING" — the count is 1) — both re-worded; the
expected VALUE (POSSIBLE) is unchanged. REV 4 (round-3 finding 1):
the K234d arm-(d) ASSERTION MESSAGE (~:20489: "the parity check is
SCOPED ... (index 1 > extractor 0)") — the parity mechanism Fix B
deletes — re-worded to the member-match form; the expected VALUE
(DEFINITE) is unchanged.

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
- REV 3 (2026-12-16): adversarial plan-review round 2 folded (6
  findings, conf 88; the critical probes all re-verified on the
  pinned JDK):
  1. (MAJOR) K235c and the stale-prose (b) note corrected — under
     the FULL fix K234e abstains via Fix A's unconditional check
     (out-of-family codes, S4-probed); the member match is the
     M59-path backstop only.
  2. (MAJOR) The stale-prose list extended to five sites (the
     three stale javadoc sentences incl. "A POSITIVE count is
     trustworthy" — the bot's residual verbatim; classifyRetention's
     parity-precision restatement; the K234e inline comment AND
     assertion message — "dropped from BOTH inventories" is false).
  3. (MODERATE, probed S9) The K235a/K235b wiring PINNED — a mixed
     Helper234/Helper235 wiring records only in-family codes (javac
     suppresses the @Override check on error-typed signatures) and
     the cell would false-attest under the full fix; both take
     fresh k235 roots with Helper235 present.
  4. (MODERATE) The dead REV-1 sibling-sweep helper prose deleted.
  5. (MINOR) The duplicate revision-log section removed.
  6. (MINOR) K213 added to the census; the "M59's ONLY kill"
     receipt marked census-pending.
- REV 4 (2026-12-16): adversarial plan-review round 3 folded (4
  findings, confidence 91 — all doc-only; the deep worry that the
  phantom would trip the leg-3 arity cap and defuse the RED design
  is DISCHARGED BY THE CODE):
  1. (MODERATE) The stale-prose list extended to the WHOLE
     extractionAttestedByIndex javadoc span (the parity paragraph
     and the "zero counts are clean" summary re-word to the
     member-match form; the inline escape note rides along) and the
     K234d arm-(d) assertion message.
  2. (MODERATE) The phantom-arity probe leg (iv) added — the
     single-token call arguments are DROPPED by the parameters()
     separator rule (arity 0), so the leg-3 sibling cap cannot fire;
     the RED run's DEFINITE assertion subsumes the check.
  3. (MINOR) The S9 parenthetical split — K235a's mixed-wiring
     hazard is scenario validity (in-family codes REQUIRED); the
     un-green-able hazard belongs to K235b.
  4. (MINOR) Probe (b) re-worded — the unclosed-block-comment drop
     is already S6-probe-settled; only the brace-structure probe
     and the adapter-tree re-run remain open.
- REV 5 (2026-12-16): adversarial plan-review round 4 folded (2
  prose-attribution regressions the REV 4 folds introduced,
  confidence 90):
  1. (MODERATE) Stale-prose (c)'s per-part re-word targets restored
     — the three zero-count-paragraph sentences go to the
     UNCONDITIONAL form (Fix A), the parity paragraph and the
     summary to the MEMBER-MATCH form (Fix B); REV 4 had collapsed
     both to member-match, contradicting its own log.
  2. (MINOR) The arity leg's closing sentence — the RED run's
     redness (actual DEFINITE vs the asserted POSSIBLE) subsumes
     the check; "silently" dropped (the break would be visible
     against the red-by-run gate).

