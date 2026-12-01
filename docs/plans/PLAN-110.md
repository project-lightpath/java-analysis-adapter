# PLAN-110 — Advisory fact-mention join: descriptor-form mentions

Issue #110 (from the #71 disposition, PR #106 / RESOLUTION-71 residuals).
Branch `issue-110-advisory-fact-mention-join`, base main @ 34f344b (PR #107).

REVIEW_110 (adversarial plan review, 6 findings — all incorporated):
the producer-seam invariant refutation (→ decision 4), the textual-dialect
residual (→ Out of scope), the missing matrix cells (→ RED cells), the
wontfix-reason correction, the F1 commit-placement fix, and the symbol
unification (→ decision 1 now covers `evidence.symbols()`).

## Preflight (verified on this main)

- The join lives in `AdvisoryFactMentions` (extracted from
  `AdvisoryTypeLookup` at #71). Spellings of the resolved answer:
  top-level binary (`demo.Outer`), nested binary (`demo.Outer$Inner`),
  nested dotted (`demo.Outer.Inner`). Existing arms: caller/callee owner
  (dialect-prefix strip, owner-before-`#`), evidence symbols (same
  normalization), exact evidence attribute value, comma/pipe-split list
  keys with `.class` strip.
- Descriptor dialects in the fact surface:
  - `JavacShapeDescriptors.binaryJvmDescriptor` renders class
    descriptors `Ldemo/Outer;` from binary names (dots → slashes; a
    default-package binary renders `LToken;`), array `[L...;`, and
    method descriptors `(...)L...;` / `(...)V`.
  - `MethodSymbol.jvmType` and
    `BoundedFrameworkModelCandidateMetadata.jvmDescriptor` render the
    same `L<binary>;` dialect.
  - `JavacTargetEvidence.attributes` puts the JVM **method** descriptor
    into the `targetDescriptor` evidence attribute when javac-proven;
    `BoundedFrameworkModelMetadataMatching.proxyAttributes`,
    `BoundedFrameworkModelUtilities.dynamicProxyEvidenceAttributes`,
    and `BoundedFrameworkModel.candidateEvidence` emit
    `targetDescriptor` too. `callerSignature`/`calleeSignature`
    (`ProviderFactNormalizer`) carry method descriptors. All are
    evidence ATTRIBUTE VALUES — the content-based arm covers every one.
- `javacAbstention*` families (#62/#76): attribute values are
  `owner#name(arity)` member identities. REVIEW_110 refuted the naive
  invariant: on bean_candidate injection facts the
  `javacAbstentionMember` / `javacProducerTypeAbstentionMember` owner
  is the PRODUCER type (`BoundedFrameworkModel.candidateEvidence`),
  which appears in NEITHER the fact's caller (injection-point owner)
  NOR its callee (the injected bean type) — a live false-NOT-NAMED
  cell. The invariant DOES hold for `javacCallerAbstentionMember`
  (reflection/proxy provider facts) and the repository delegation
  facts, where the member owner equals the fact caller owner.

## Decisions

1. **Descriptor arm — content-based, key-independent.** Extract every
   `L<name>;` token from EVERY evidence attribute value AND every
   evidence symbol (any key, including list-valued keys, scanned on the
   whole value in addition to the existing element split), normalize
   `/` → `.`, and compare EXACTLY against the answer's spellings.
   Rationale: `L...;` tokens are an unambiguous descriptor spelling;
   key-gating would repeat the enumerated-snapshot risk (E3/E4) for a
   shape that is self-describing. A false NAMED from a coincidental
   `L...;` in prose is the over-approximation direction (safe, per the
   class contract); a missed real descriptor mention is the unsound
   direction, so the token pattern stays permissive (`L[^;\s]+;` —
   every real internal name matches; whitespace never appears inside a
   descriptor). NOT applied to the free-text fields (decision 2).
   Identities (caller, callee, evidence symbols) are scanned uniformly
   through the REFACTOR_110 `identityNamesType` helper — owner segment
   OR embedded descriptor token — so a descriptor-bearing identity
   (e.g. the D19 `calleeSignature` channel) joins; no current emitter
   puts a descriptor in a caller/callee identity (REVIEW_110 verified),
   but the arm is uniform anyway.
2. **Free-text joining: WONTFIX, with reason.** Claims and limitations
   are prose without a mention structure: substring matching yields
   false NAMED at scale (ordinary words collide with simple names);
   exact-token matching misses real mentions ("the demo.Type handler").
   The one emitter that embeds a type name in limitation prose —
   `ServiceLoaderProviderEligibility.appendLimitation` — duplicates the
   same provider binary in the same fact's `providerCandidates`
   attribute (comma-joined key, already joined), so no current
   limitation/claim is the sole mention channel. Noise in `basis`
   degrades the answer the CVE consumer reads. Recorded here, in
   RESOLUTION-110, as a code comment, and PINNED by a characterization
   cell (GREEN_110, not RED — it passes today and must keep passing).
3. **Owner-`#`-shaped attribute values: JOINED (R REVIEW_110 finding 1),
   invariant narrowed to what is true.** Every NON-LIST evidence
   attribute value is additionally normalized with the existing
   `ownerSegment` (dialect-prefix strip, owner-before-`#`) and compared
   against the spellings — the same normalization the
   caller/callee/symbol arms
   use. This closes the producer-seam false-NOT-NAMED
   (`javacAbstentionMember = demo.ProducerConfig#build(1)` on an
   injection fact whose identities name only the injection point and
   the bean) and covers `candidateId`-shaped values. Over-approximation
   direction only: extracting an owner from a value that is not
   owner-`#`-shaped yields the value itself (already compared exactly)
   or its prefix before a literal `#`. The javadoc states the narrowed
   invariant: owner-`#`-shaped attribute values were historically
   covered ONLY when duplicated in caller/callee — #110 removes that
   reliance — and future emitters get uniform coverage for free.
4. ~~arm-(b) invariant as originally drafted~~ — superseded by decision 3.

## RED cells (RED_110 — all new, zero edits to existing tests)

Descriptor arm:
- D1 (issue acceptance): `targetDescriptor = "Ldemo/Type;"` → named,
  fact in basis.
- D2 method-descriptor parameter position: `"(Ldemo/Type;)V"` → named.
- D3 return position: `"()Ldemo/Type;"` → named.
- D4 array component: `"[Ldemo/Type;"` → named.
- D5 nested binary: `"Ldemo/Outer$Inner;"` with `demo.Outer$Inner` → named.
- D6 negative control: `"Lother/Type;"` → not named.
- D7 prefix-overlap boundary: `"Ldemo/Typex;"` vs `demo.Type` → not named.
- D8 empty component: `"L;"` → not named, no exception.
- D9 key-independence: descriptor under an unlisted key → named.
- D10 list interaction: descriptor as a comma-list element
  (`providerCandidates = "Ldemo/Type;,other.X"`) → named.
- D11 multiple tokens: `"(Ljava/lang/String;Ldemo/Type;)V"` → named;
  `"(Ljava/lang/String;)V"` alone → not named (control).
- D12 (R3) unnamed package: `"()LToken;"` with `Token` → named.
- D13 (R3) multi-dimensional array: `"[[Ldemo/Type;"` → named.
- D14 (R3) return × nested pairwise: `"()Ldemo/Outer$Inner;"` with
  `demo.Outer$Inner` → named.
- D15 (R3) array × nested pairwise: `"[Ldemo/Outer$Inner;"` with
  `demo.Outer$Inner` → named.
- D16 (R3) suffix-overlap negative: `"Ldemo/Type$Inner;"` vs
  `demo.Type` → not named.
- D17 (R3) nested-descriptor vs outer answer: `"Ldemo/Outer$Inner;"`
  vs `demo.Outer` → not named.
- D18 (R3) method descriptor as a WHOLE element of a comma list
  (`parameterTypes = "(Ldemo/Type;)V,java.lang.String"`) → named.
- D19 (R3) widened channel pinned: `calleeSignature = "(Ldemo/Type;)V"`
  on a provider fact → named.
- D20 (R1/uniformity) descriptor in an evidence SYMBOL:
  symbol `"(Ldemo/Type;)V"` → named.

Owner-`#` attribute arm (decision 3):
- B1 (R1 acceptance): injection-shaped fact, caller
  `quarkus:injection:demo.Consumer#field`, callee `demo.Thing`,
  attribute `javacAbstentionMember = "demo.ProducerConfig#build(1)"`,
  answer `demo.ProducerConfig` → named.
- B2: `candidateId = "demo.ProducerConfig#build(java.lang.String value)"`
  (textual paren tail) → owner joined → named.
- B3 negative: `javacAbstentionMember = "other.Owner#build(1)"` → not named.

## GREEN cells (characterization pins, GREEN_110)

- F1 (R5): `limitation` and `claim` prose containing `demo.Type` → NOT
  named — pins decision 2 (passes today; must keep passing).

## Commits

- RED_110: the D1-D20 + B1-B3 cells (failing).
- GREEN_110: descriptor token arm (attributes + symbols), owner-`#`
  attribute arm, narrowed-invariant + wontfix javadoc comments in
  `AdvisoryFactMentions`; minimal. F1 pin added here.
- EVIDENCE_110: gates (`make adapter-test` with floor raised to this
  branch's count, `make java-lint`, `make evidence-validate`),
  RESOLUTION-110.md, probe receipts for the regex/ownerSegment boundary
  behavior, and the symbol-emitter enumeration (R6).

## Out of scope / documented residuals

- **Textual targetDescriptor dialect (R2, finding 2)**: values like
  `"(java.lang.String)"`, `"(String)"` — emitted by
  `JavacTargetEvidence`'s absent arm,
  `BoundedFrameworkModelUtilities.dynamicProxyEvidenceAttributes`, and
  `BoundedFrameworkModelMetadataMatching` when the index is off or
  abstains — remain UNJOINED. The issue scopes #110 to the JVM
  descriptor form; the textual dialect is recorded here and in
  RESOLUTION-110 as a false-NOT-NAMED residual (follow-up candidate).
- #108 (CLI surface), #109 (javac-precision variant) — parallel
  sessions; rebase if they land first.
- Multi-level inheritance and other #71 walk residuals.
- Any change to default-scan admission, diagnostics routing, or the
  javac index.

## Confidence

0.90 — the join point, dialects, and emitters are line-verified and the
plan survived one adversarial review round (6 findings incorporated,
including a refuted invariant that became a join arm). Residual risk:
an emitter surface the review's enumeration missed; the implementation
review round re-enumerates via engram search.
