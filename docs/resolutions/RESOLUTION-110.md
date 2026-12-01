# RESOLUTION-110 — Advisory fact-mention join: descriptor-form mentions

Issue #110, branch `issue-110-advisory-fact-mention-join`, base main @
34f344b (PR #107). Plan: `docs/plans/PLAN-110.md` (one adversarial plan
review round, 6 findings, all incorporated).

## What changed

`AdvisoryFactMentions` (the #71 `namedByFacts` join) gained two arms;
nothing else in production code changed:

1. **JVM-descriptor token arm (content-based).** Every evidence
   attribute value and every evidence symbol is scanned for
   `L<name>;` class-descriptor tokens (`L[^;\s]+;` — permissive name
   class: a missed real mention is the unsound false-NOT-NAMED
   direction; a coincidental prose match is only the safe
   over-approximation direction). The internal name is normalized
   (`/` → `.`) and compared exactly against the answer's spellings
   (top-level binary, nested binary, nested dotted). This joins
   `targetDescriptor` in both its emitted shapes (class descriptor
   `Ldemo/Type;` and method descriptor `(Ldemo/Type;)V` / `()Ldemo/Type;`
   / arrays), `callerSignature`/`calleeSignature`, and any future
   attribute key without a join edit — the shape is self-describing, so
   the E3/E4 enumerated-snapshot risk does not apply to it.
2. **Owner-`#` attribute arm (producer seam).** Non-list evidence
   attribute values are normalized with the existing `ownerSegment`
   (dialect-prefix strip, owner-before-`#`) and compared against the
   spellings. This closes the false-NOT-NAMED cell the plan review
   found (REVIEW_110 finding 1): a bean_candidate injection fact names
   the producer type ONLY through
   `javacAbstentionMember`/`javacProducerTypeAbstentionMember`
   (`demo.ProducerConfig#build(1)`) or `candidateId` — its caller is
   the injection point and its callee the injected bean, so the
   pre-#110 reliance on owner duplication in caller/callee was false
   for that seam. The exact-value arm is subsumed (ownerSegment of a
   no-`#` value is the value itself).

The class javadoc states the join boundaries for future emitters:
content-based descriptor coverage, owner-`#` coverage (no caller/callee
duplication required anymore), the free-text wontfix, and the textual
dialect residual.

## Decisions recorded

- **Free-text joining (claims/limitations): WONTFIX.** Prose has no
  mention structure: substring matching yields false NAMED at scale
  (ordinary words collide with simple names), exact-token matching
  misses real mentions ("the demo.Type handler"). The one emitter that
  embeds a type name in limitation prose
  (`ServiceLoaderProviderEligibility.appendLimitation`, the provider
  binary) duplicates it in the same fact's `providerCandidates`
  attribute, which is joined — so no current limitation/claim is the
  sole mention channel. Pinned green by
  `freeTextLimitationAndClaimMentionsAreNotJoined` so the decision
  cannot drift silently.
- **Textual targetDescriptor dialect: documented residual.** Values
  like `"(java.lang.String)"` (emitted by `JavacTargetEvidence`'s
  absent arm, `BoundedFrameworkModelUtilities.dynamicProxyEvidenceAttributes`,
  `BoundedFrameworkModelMetadataMatching` when the index is off or
  abstains) are not descriptor-shaped and remain unjoined — a
  false-NOT-NAMED residual and follow-up candidate, out of #110's
  scope by the issue's own framing (JVM descriptor form).

## Cells

14 RED test methods covering the 23 D/B cells (11 red-first positive
methods, 3 negative-control methods carrying the 6 negative cells):
D1–D20
descriptor forms incl. method/array/nested/unnamed-package positions,
prefix `Ldemo/Typex;` and `$`-suffix `Ldemo/Type$Inner;` overlap
negatives, empty `L;`, list elements, unlisted keys, `calleeSignature`
channel, evidence symbols; B1–B3 owner-`#` producer seam. Plus 1 GREEN
characterization pin (F1 free-text wontfix). 15 new `@Test` methods,
zero edits to existing tests.

## Evidence

- Boundary probes: the overlap/empty/multi-token cells ARE the
  empirical probes (D7/D8/D16/D17/D11) — every regex boundary in
  AGENTS.md's list (empty component, prefix/suffix overlap,
  exact-boundary) is exercised red-first in
  `AdvisoryTypeLookupTest`.
- Symbol-emitter enumeration (plan-review finding 6): dynamic-feature
  symbols (`Proxy.newProxyInstance`, `InvocationHandler`,
  `candidate=`-prefixed bean types, member-shaped reflection symbols)
  carry no descriptor form; the symbol arm applies the token scan
  uniformly anyway, so a future descriptor-bearing symbol joins
  without an edit.
- Gates: `make adapter-test` 1080 executions (floor raised from 1065,
  the main @ 34f344b baseline re-verified on this branch before RED),
  `make java-lint` zero findings, `make evidence-validate` pass.
- Review lineage: 1 adversarial plan review round (6 findings),
  implementation review rounds recorded in the PR.

## Residuals

- Textual targetDescriptor dialect unjoined (above).
- Free-text mentions unjoined by decision (above).
- Enumerated list keys (comma/pipe) remain review-gated for future
  emitters (E3/E4 doctrine, unchanged). Inside list elements the
  comparison stays exact (with the `.class` strip) — the owner-`#`
  extraction applies only to single-valued attributes; no current
  emitter puts owner-`#`-shaped elements in a list key (verified in
  REVIEW_110 round 2), but an emitter adding them must extend
  `splitNames`.
- Prose-shaped attribute values can coincidentally match an
  `L...;`-token: prose collides when it contains `L<name>;` where
  `<name>` equals a type's internal name. A PACKAGED type requires the
  fully-qualified spelling (`Ldemo.Type;`), so ordinary prose cannot
  collide; a DEFAULT-PACKAGE type can collide on a simple name —
  REVIEW_110 round-3 probe: `"ERROR in Level; done"` extracts `evel`
  (the pattern consumes the literal `L`), which would name a
  default-package type literally called `evel`. Accepted
  over-approximation.
