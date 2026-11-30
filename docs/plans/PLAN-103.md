# PLAN-103 — Walk.chains() comparator: edge-tuple order, not bare concatenation

Issue: project-lightpath/java-analysis-adapter#103
Branch: `issue-103-chain-sort-separator` from `origin/main` @ `7f0b66f`
(PR #101 merge; floor on main: 934).

## Problem

`AttestationReverseChainWalk.chains()` sorts same-root chains by
`root().factId()`, then by the **bare concatenation** of edge factIds
(`reduce("", String::concat)`). Concatenation compares across id
boundaries, so the emitted order is not the documented order (root
factId, then the edge factIds as a tuple):

- **Prefix case (the observable defect):** chains `[s1, e1]` and
  `[s10, e1]` compare as `"s1e1"` vs `"s10e1"` — the comparator decides
  on `'e'` vs `'0'`, characters of the *second* factId, emitting the
  `s10` chain first when the edge-tuple order (`"s1" < "s10"`) says the
  `s1` chain is first. Issue #100's E3 cell
  (`fullTieKeepsEmissionOrderVerbatim`) pins this misread order as if
  intended.
- **Alias case:** edge sets that concatenate identically (e.g.
  `["a","!q"]` and any chain starting `"a!..."`) tie in the comparator
  and fall to stable-sort construction order — deterministic only by
  accident.

#100's selection is robust to all of this (its final tie-break is the
emission INDEX over the sorted list — PLAN-100 D3 boundary note), so
nothing consumer-facing is wrong; the comparator fails to implement
its own documented contract, and E3 pins the wrong order.

## Fix

Join the edge factIds with `"\u0000"` (a character that cannot appear
in a factId: ids are generated from hashes, rule names, and labels —
alphanumerics, dashes, dots, colons, `/`; never a NUL) so the
comparator key is the edge-tuple order with unambiguous boundaries.
Even if a NUL ever appeared in a factId, the order would degrade to
the old concatenation behavior — never to non-determinism (stable sort
over a deterministic construction list).

## Sorted-vs-construction order (corrected after plan review round 1)

The sort is NOT redundant: `follow()` reorders in-edges independently
of factId (descriptor-matching signature group first, signature-less
edges appended after — `AttestationReverseChainWalk.follow`), so walk
construction order can differ from the sorted tuple order in general
(a node whose signature-less in-edge has a smaller factId than its
descriptor-matching in-edge is walked descriptor-first but sorts
signature-less-first). The sort stays load-bearing (it is what makes
`chains()` the documented tuple order, byte-pinned by S17).

What DOES change with the fix: on #100's E3 fixture (`s1`/`s10`, both
chains fully tied), sorted order becomes equal to construction order
(start edges are visited `sortedById`, and `"s1\0" < "s10\0"`), so E3
can no longer distinguish an emission-index tie-break from a
construction-order tie-break. That distinction moves to a new cell
(E12) whose fixture exploits the `follow()` reorder. #100's receipt
(h) is historical (RESOLUTION-100 is merged and not edited); its
living equivalent is E12's receipt (c) below.

Structural note (probe-derived): a chain and its strict extension
(prefix path) can never share a root fact — a root fact has exactly
one callee, so both paths would have to terminate at the same node,
but the shorter path already terminates there. The prefix-extension
boundary of the join is therefore unreachable; prefix-ID boundaries
(E3) and equal-length boundaries (E11) are the reachable cells.

## Test cells

- **E3 correction** (sanctioned edit of #100's cell, the red cell):
  the representative for the full tie is now the `s1` chain (the
  tuple-correct first), and the cell's commentary is corrected: the
  cell pins first-wins over the `chains()` list, verbatim passthrough,
  and the tuple order; it no longer distinguishes emission from
  construction order (E12 does). RED against the current comparator.
- **E11** (new, alias/boundary cell): two chains to one root, edge
  sets `["a", "!q"]` (start edge `a`: `demo.A#a → demo.X#save`,
  `calleeSignature` = the attestation descriptor, `callerSignature`
  `(I)V`; hop `!q`: `demo.R#r → demo.A#a`, `calleeSignature (I)V`)
  and `["a#z", "c2"]` (start edge `a#z`: `demo.B#b → demo.X#save`,
  `callerSignature (J)V`; hop `c2`: `demo.R#r → demo.B#b`,
  `calleeSignature (J)V`); root fact at `demo.R#r`, both chains
  2 edges, all edges definite (full tie). Boundary arithmetic:
  tuple order `"a" < "a#z"` → the `["a","!q"]` chain is first;
  bare concat `"a!q"` vs `"a#zc2"` decides at `'!'`(0x21) < `'#'`(0x23)
  → same winner pre-fix (the accident this cell pins as contract);
  a `-` separator would decide at `'-'`(0x2D) > `'#'`(0x23) → the
  WRONG winner — this is receipt (b)'s red. Asserts the `["a","!q"]`
  chain is `chains().get(0)` and the representative.
- **E12** (new, sorted-vs-construction pin): node `M` (descriptor
  `(I)V`) with two in-edges from the SAME caller `demo.R#r` — hop `z`
  carrying `calleeSignature (I)V` (descriptor-matching, followed
  first by `follow()`) and hop `a` signature-less (no
  `calleeSignature`, appended after by `follow()`); both hops
  `DEFINITE` (signature-less is a descriptor qualification, NOT a
  certainty — certainty is passthrough, and the representative
  assertion needs the full tie); root at `demo.R#r`; both chains
  `[s1, z]` and `[s1, a]`, 2 edges, full tie.
  Construction walks `z` first; the sorted tuple order puts `[s1, a]`
  first (`"s1\0a" < "s1\0z"`). Asserts `chains().get(0)` is the
  `[s1, a]` chain and it is the representative — red if the sort is
  dropped (construction order leaks) or if the selector tie-break
  inverts to last-wins.
- **S17 golden**: expected unchanged (single chain per result — verify
  empirically at RED).

## Implementation

One line in `AttestationReverseChainWalk.chains()`: replace
`reduce("", String::concat)` with a `"\u0000"`-joined key. Nothing
else; `unterminated()` has no concatenation; the selector, JSON, and
query seams are untouched.

## EVIDENCE

- Mutation receipts:
  (a) separator removed (bare concat restored) ⇒ corrected E3 red
  (the flip back to `s10` first);
  (b) separator replaced by `'-'` (a character that CAN appear in
  factIds) ⇒ E11 red (the `'#'`-vs-`'-'` boundary above misorders);
  (c) `Walk.chains()` sort dropped (construction order leaks into
  `chains()`) ⇒ E12 red;
  (d) selector tie-break inverted to last-wins ⇒ E3 and E12 red.
- Gates after every item: `make adapter-test` (floor 934 → 936:
  E11 and E12 add two cells, E3 is an edit), `make java-lint`,
  `make evidence-validate`.

## Review plan

Adversarial Engram-grounded plan review to 0 findings (round 1 found
2 MAJOR + 2 MINOR, addressed in this revision), then implement, then
an independent implementation review round; loop if findings. PR with
`@coderabbitai full review`; no merge (user decides).

## Confidence

**0.88** — the defect and its fix are mechanically verifiable (the E3
flip is the red proof), the boundary arithmetic for E11/E12 is spelled
out byte-by-byte above, and the blast radius was verified cell-by-cell
(single-chain `chains().get(0)` consumers; root-factId-ordered cells
unaffected; golden order-insensitive). Residual risk: an undiscovered
consumer of chains() order that the flip breaks — mitigated by the
full-suite gate and the golden.
