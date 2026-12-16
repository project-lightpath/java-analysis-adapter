# PLAN-243-CR3-R17 — the bot's member-level escalation (4948234522 on 4935586428)

Branch `issue-243-heavy-lifts-v2` (head `ed1ccfb9`, pushed, gates green).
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
was the minimal form; the bot's residual is the same parse-error
class at positive counts (a parse error drops ONE of two overloads
while a phantom or surviving sibling keeps the count equal), and the
fix is the same abstention, unconditional. The resolution family
(attribution-phase: doesnt.exist, cannot.find.symbol, cannot.access,
cant.resolve, cant.resolve.location, cant.apply.symbol) still
attests — the stub-less fixtures' ever-present class (K234c/K184/
K185 unchanged); the allowlist's fail-safe direction (unknown benign
code over-abstains) and the ORDER-NONDETERMINISM receipt carry over
verbatim.

### Fix B — MEMBER-LEVEL matching (the phantom residual)

Replace per-name count parity with a LINE-ANCHORED member match: for
EVERY index METHOD member of the entry whose name is in
`survey.baseNames()`, an extracted declaration with the SAME NAME
must exist at the SAME SOURCE LINE. The index's `MemberPosition`
carries `startLine` (1-based, javac's own position for the member);
the extractor's `MethodInfo.start()` is a 0-based char offset — the
scanner's `SourceMetadataScanner.lineAt`-family conversion (or an
equivalent line computation over `file.source()`) maps the offset to
a 1-based line. A REAL declaration matches its indexed counterpart
line-for-line (both anchor inside the same declaration header — the
index at the member's javac position, the extractor at its METHOD
match start; both fall within the header line. PROBE REQUIRED: the
exact anchoring of each side on multi-line headers — the plan-review
must pin whether javac's startLine is the annotation line, the
modifier line, or the name line, and whether the extractor's anchor
agrees; if the anchors can legitimately differ by a line, the match
is ±1 line with the disambiguation receipted).

A PHANTOM (`return init(null);` — the METHOD pattern's type-run
consumes `return`, the name group captures `init`, the `;`
terminates; `isControlFlowKeyword` omits `return`, probed in R16)
lands on the CALL STATEMENT's line — a different line from the
indexed member's — so the phantom can never stand in for the missed
override. THE ARITY QUESTION: arity is NOT part of the match key
(line-anchoring subsumes it — two same-name overloads live on
different lines); keeping the key {name, line} minimal avoids the
receiver-parameter arity skew (the extractor counts receivers, the
index does not — an arity conjunct would need receiverTolerantArity
plumbing; line-matching does not).

Extraction extras remain harmless by construction (the check is
per-index-member: every indexed member must FIND an extracted
counterpart; extracted methods with no index counterpart are the
already-receipted phantom/unknown-code direction).

## TDD cells (K235, extending the K234 cell)

- K235a (RED, the phantom residual): the K234a shape (a missed
  `<T> @Ann234 String init(Helper235 h)` override) PLUS a call
  statement `return init(null);` in another method of the child
  (the phantom — extractor count 1 == index count 1 under count
  parity → R16 FALSE-ATTESTS; the member-level match finds the
  indexed member's line unmatched → abstains). Assert POSSIBLE +
  the witness-cap limitation. Pre-fix (count parity) this reds.
- K235b (RED, the positive-count parse residual): a child with TWO
  same-name overloads (`init(Helper235 h)` plain + `<T> @Ann234
  String init(Helper235 h)` miss-family) where a NON-BRACE-CORRUPTING
  parse error (`int broken = ( ;`, the K234e shape) sits BEFORE
  them — javac drops the second overload from the index (probed in
  R16's round-1), the extractor misses it too, and the SURVIVING
  plain overload keeps index count 1 == extractor count 1 → R16
  false-attests; Fix A's unconditional abstention (the parse codes)
  kills it. Assert POSSIBLE.
  CONSTRUCTIBILITY PROBE REQUIRED: verify by run that javac drops
  the post-error overload while keeping the pre-error one (or adjust
  the fixture order so it does).
- K235c (controls): K234c/d/e re-run green under the new guard (the
  genuine-absence attestation, the baseNames scoping, and the
  member-degraded abstention all unchanged); K234a/b re-run green.
- Mutations: M59 (revert Fix A to the zero-count-sited check) →
  K235b reds; M60 (revert Fix B to count parity) → K235a reds; M58
  (never-CERTAIN) still reds K234c/K234d/K184/K185 (kill list
  unchanged); M57 (unconditional CERTAIN) still reds K234a/K234e.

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

## Probes (run before the RED)

(a) The line-anchor probe: for a real declaration, index startLine
vs the extractor's anchor line — same line? ±1? Over multi-line
headers (annotation on its own line)? (b) The K235b constructibility
probe: does javac drop the post-error overload and keep the pre-error
one? (c) The phantom probe: `return init(null);` mints a phantom at
the call line (re-probe on the current tree); (d) the error-code
census on all fixture children with base-named methods (K184/K185/
K213's children — any out-of-family code that would newly abstain?).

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
