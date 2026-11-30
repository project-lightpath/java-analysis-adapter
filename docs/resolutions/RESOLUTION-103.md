# RESOLUTION-103 — Walk.chains() comparator: edge-tuple order, not bare concatenation

Issue: project-lightpath/java-analysis-adapter#103
Branch: `issue-103-chain-sort-separator` from `origin/main` @ `7f0b66f`.
Plan: `docs/plans/PLAN-103.md` (2 adversarial review rounds; round 1:
2 MAJOR + 2 MINOR — the false equivalence premise and a non-red
receipt fixture — all fixed; round 2 verified and returned 1 MINOR,
addressed).

## What was built

One line: `Walk.chains()`'s same-root tie key joins edge factIds with
`"\u0000"` (`Collectors.joining`) instead of bare concatenation
(`reduce("", String::concat)`), so the comparator implements its
documented order — root factId, then the edge factIds as a tuple —
with unambiguous id boundaries. NUL cannot appear in a factId; if it
ever did, the order degrades to the old concatenation behavior, never
to non-determinism.

Consumer-visible effect (implementation-review NIT 1): the `chains`
JSON array now follows the documented tuple order, so same-root prefix
fixtures flip (the `s10` chain → the `s1` chain first). The golden is
unaffected (one chain per symbol); `entrypoints()` selection is
unchanged and deterministic.

The defect it fixes: bare concatenation compares across id boundaries
(`[s1,e1]` vs `[s10,e1]` decided on `'e'` vs `'0'`, second-id
characters, emitting `s10` first) and can alias (`["a","bc"]` vs
`["ab","c"]` → tie). #100's selection was robust to this (emission
INDEX tie-break), so nothing consumer-facing was wrong — but #100's
E3 cell pinned the misread order as if intended.

## What was NOT done (and why)

- The sort was NOT removed as redundant. Plan review round 1 caught
  the false premise: `follow()` reorders in-edges independently of
  factId (descriptor-matching signature group first, signature-less
  appended after), so walk construction order can differ from the
  sorted tuple order in general. The sort is load-bearing and stays
  (byte-pinned by S17).
- `RESOLUTION-100.md` was not edited (merged history); #100's receipt
  (h) note stands as history, and its living equivalent is E12.

## TDD record

- **RED_103 `9c4d59b`**: E3 corrected to the tuple-correct expectation
  (the `s1` chain first) — the red cell, failing against the bare-concat
  comparator exactly as predicted. E11 (aliasing boundary,
  `["a","!q"]` vs `["a#z","c2"]`) and E12 (sorted-vs-construction:
  same-caller hops `z` descriptor-matching vs `a` signature-less, both
  DEFINITE, construction walks `z` first, sorted order must win) added
  as characterization pins, green pre-fix by design.
- **GREEN_103 `6c6c4c0`**: the one-line separator join. 52/52
  QueryTest + 2/2 sootup cells green; S17 golden unchanged (verified
  empirically — single chain per result), as the plan predicted.
- **Floor**: 934 → 936 (E11 + E12; E3 is an edit).
- **REVIEW_103_2 (CodeRabbit round 1)**: E13 added — a TRUE
  concatenation alias (["s1","a","bX"] and ["s1","ab","X"] both
  concatenate to "s1abX") with construction order OPPOSING tuple
  order (follow() walks the descriptor-matching "ab" before the
  signature-less "a"), so the bare-concat comparator's stable-sort
  tie resolves to the wrong order. Green at head; red under the
  bare-concat mutation (receipt (a), re-scoped: E3 AND E13) and under
  the sort-dropped mutation (receipt (c), re-scoped: E12 AND E13).
  Floor 936 → 937.

## Mutation receipts (executed, each red under exactly its own mutation)

- (a) separator removed (bare concat restored) ⇒ E3 red (flips back
  to `s10` first); re-scoped in REVIEW_103_2: E13 red too (the
  "s1abX" alias tie resolves to construction order, the wrong
  winner).
- (b) separator replaced by `'-'` (a character that CAN appear in
  factIds) ⇒ E11 red (`"a-!q"` vs `"a#z-c2"` decides at
  `'-'` 0x2D > `'#'` 0x23 — the wrong winner).
- (c) `Walk.chains()` sort dropped (construction order leaks) ⇒ E12
  red ONLY — E3, E11, E2 verified green under the same mutation
  (scoped exactly as the plan predicted); re-scoped in REVIEW_103_2:
  E13 red too (same mutation, construction order wins the alias).
- (d) selector tie-break inverted to last-wins ⇒ E3 and E12 red;
  E2 stays green (the definite preference fires before the emission
  tie).

## Gates

- `make adapter-test`: 936 executions, 0 failures (floor raised).
- `make java-lint`: PASS.
- `make evidence-validate`: PASS.

## Residuals

- None open for this issue. The demo-repo follow-up (#100 residual 2)
  was completed by the demo session (adapter pin bumped to `7f0b66f`,
  summary reading the adapter's own `entrypoints` JSON).
