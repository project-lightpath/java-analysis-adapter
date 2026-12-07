# PLAN-165 appendix B — offset-based same-line member resolution

Follow-up to appendix A: CodeRabbit's final word on the unresolved thread
frames the same-line same-arity decline as the original FUNCTIONAL finding
("can still omit a launchable main(String[])" — not marked fixed while the
behavior remains). The accepted-limitation disposition cannot close it;
the functional limitation itself is now fixed.

## Probe evidence (pinned Temurin 25.0.5.1+2, scratch probe outside the tree)

For `void main(String[] a) { } void main(int[] b) { }` on one line:
- javac member start offsets (via `Trees.getSourcePositions()`, already
  computed in `JavacMemberDiagnostics.position` and currently DISCARDED):
  main#1 start=41 end=66, main#2 start=67 end=89.
- Textual METHOD-regex match starts (the anchor char immediately before
  each declaration): 37 and 65; the anchor is always `<=` the indexed
  member's own start (the regex consumes `\s*` after the anchor; javac's
  element start is at the first modifier/annotation token).
- Discriminator: among position-matched candidates, the correct member is
  the UNIQUE one with the SMALLEST start offset `>=` the textual anchor.
  main#1: anchor 37 → candidates {41, 67} → 41 ✓. main#2: anchor 65 →
  {67} → 67 ✓. A wrong earlier sibling always starts before the anchor;
  no token can sit between the anchor and the declaration's first token.

## Design

1. **`MemberPosition` gains `startOffset`/`endOffset`** (additive record
   fields, `long`). `JavacMemberDiagnostics.position` populates them from
   the offsets it already computes; the `end < 0` arm calls
   `point(line, start)` carrying the REAL start offset (review finding 1:
   defaulting it to -1 there would let a same-line pair's
   end-NOPOSITION member be silently excluded and its sibling's shape
   borrowed — the primary bug class). `-1` is reserved for wholly-unknown
   offsets, which `position()` already collapses to `null` (start < 0).
   Existing consumers (`errorCodesForMember`) read only the lines —
   unaffected. Single construction sites; no test constructs the record
   (searched).
2. **`JavacLaunchProtocol`**: in the `correlated.size() > 1` branch
   (same-line ambiguity), BEFORE the arity fallback, disambiguate by
   offset: filter candidates with `startOffset >= method.start()` (the
   textual anchor), select the unique minimum. When that yields exactly
   one member, it is the selected declaration. The arity fallback remains
   as a DEFENSIVE-ONLY path — review finding 4: `position()` collapses
   start < 0 to null, so every candidate carries a real start offset and
   the fallback is unreachable for real declarations (no non-vacuous
   pinning cell exists; it is kept for the same reason other defensive
   arms are). Error-type rejection stays AFTER selection.
3. **Cells rewritten** (sanctioned by this round; both currently pin the
   old decline):
   - `j17` — RENAMED to `j17SameAritySameLineOverloadsResolveByOffset`
     (review finding 2: the old name encodes the decline) — same-line
     same-arity different-erasure overloads now RESOLVE:
     the `main(String[])` declaration emits with `["void main(String[])"]`
     evidence; the `main(int[])` overload declines on canonical shape.
     Exactly one fact.
   - `j14b` — RENAMED to `j14bCommentedSameLineOverloadResolvesByOffset`
     (same finding) — the comment-corrupted same-line sibling now RESOLVES by
     offset and emits (its INDEX shape is launchable; the corrupted
     TEXTUAL arity is no longer needed for identity). The cell becomes
     the improvement pin: uncountable arity no longer forces abstention
     when the offset pins the declaration. (The #62 discipline is not
     weakened elsewhere: `parameterArity`'s -1 contract is unchanged;
     only this seam gains a stronger discriminator.)
   - `j16` (error-member) outcome unchanged: the `main(Missing x)`
     declaration resolves by offset to its OWN error member and declines.
   - `j14` (different-arity same-line) outcome unchanged.
   - All separate-line cells (j1–j13, j13b, j15) unaffected: position
     correlation already yields one candidate, the offset branch never
     fires.
4. **Documents**: RESOLUTION-165 Residuals enumeration updated —
   manifestations 1 and 2 move from "declined by design" to RESOLVED by
   offset correlation (probe receipts); the enumeration keeps the
   remaining manifestations (UNKNOWN positions, same-erasure duplicates,
   offset-NOPOSITION fallback to arity). `JavacLaunchProtocol` javadoc:
   the "line-only with no column discriminator" claim is replaced by the
   offset-discriminator description. Appendix A's staleness record
   stands; this appendix supersedes its no-change disposition for the
   functional finding.

## Non-goals

- No change to the arity-fallback path beyond marking it defensive-only.
- No change to any other seam consumer of `MemberPosition`.
- PMD contingency (review finding 6): if the new fields or the
  disambiguation block trip a GodClass finding on JavacSourceSymbolIndex
  or JavacLaunchProtocol, the helper moves (e.g. into
  JavacMemberDiagnostics) as a behavior-identical placement change,
  documented in the commit per AGENTS.
- Residual note (review finding 7, pre-existing): a comment containing
  `@` between the anchor and the declaration can set the textual
  `method.line()` to the comment's line — a size==1 wrong-selection
  possible at HEAD today, out of this change's scope, recorded as a
  Residuals line.

## Gates

adapter-test (counter verified at gate — cell rewrites add no @Test, so
1324 is expected), java-lint on
the 17 pin, java25-e2e 6/6, validator-test. TDD: the j17/j14b rewrites go
RED against the current head first (they assert emission where the head
declines), then GREEN with the implementation.
