# RESOLUTION-439-CR1 — the first CodeRabbit round on PR #439: the sentinel-drop class

The record of the round: the six findings, the fix batch, the
receipts, and the failure classes learned. The plan of record is
PLAN-439-CR1 (r5); the fix commits are 374daf26..ca9be01c.

## The round's dispositions

| Finding | Disposition | Evidence |
|---|---|---|
| CR#1 (the @Inject sentinel veto) | Fixed — the shape-scoped facts veto | k202d (mutation-verified twice: pre-F1 locally, post-restoration on helios08) |
| CR#2 (the boundary/span rule) | Fixed — the slice distinguisher | the 9-cell boundary set; 15 probed shapes under the pinned JDKs |
| CR#3 (position coverage, #436 superseded) | Fixed — collectImportTokenPositions | balancedShortfallFailsPositionCoverage; the one-directional contract |
| CR#4 (the malformed Query decline) | Fixed — the root union + the sentinel-decline | sentinelUnitUnionsTheMalformedQueryRetain + foldedMalformedQuerySentinelDeclinesTheQueryClassification |
| CR#5 (the duplicate abstention) | Fixed — the boolean UNPROVABLE at the adjudication + the three Universe gates | sentinelSingleTypeImportAbstainsTheCanonicalProof + multiSegmentSentinelAbstainsTheUniverseImportRung (both mutation-verified) |
| CR#6 (the prefix view migration) | Fixed — the facts ∪ textual union + the folded-sentinel marker | foldedConflictingStaticImportAbstains + sentinelSingleStaticPrefixStaysInTheKindConsult + the canonical-alone controls |

## The receipts (owed by the round)

1. **CR#5's Expected reason disagreement (owner gate).** The bot
   Expected `duplicate_single_type_import:Path`; the sentinel's name
   is emptied by the parser, so the reason detail would fabricate a
   name the unit does not carry (and minting it would touch the
   frozen malformed vocabulary) — implemented as the boolean
   no-reason UNPROVABLE at WildcardBindingResolution:279 (the mint
   channel's own sentinel precedent; owner gate PLAN-439-CR1 §5).
2. **CR#1's mechanism deviation.** The bot proposed a textual
   matcher; implemented as the shape-scoped facts veto at
   MintArbitration:505-507 — the textual matcher is blind to the
   folded-keyword spellings that are the finding's own class (the
   AGENTS parser-selection ruling), and on-demand-shaped sentinels
   stay excluded per the unamended k202c pin.
3. **14ff3457's overstatement.** "CR#4 closed at the ROOT" overstated
   scope: the probe closed only the raw-spelling arm (the textual
   retain satisfies the endsWith gate only for raw spellings); the
   folded arm was invisible to the textual retain and was closed at
   queryAnnotated in 52b557de — no behavior defect; the hole is
   pinned by foldedMalformedQuerySentinelDeclinesTheQueryClassification.
4. **The F2 marker's reason detail.** The entry gate mints
   `static_import_kind_unresolved:<sentinel>` — a fixed marker riding
   the reason's detail slot (never a legal prefix: '<' is not an
   identifier); deterministic, deduplicated; the frozen malformed
   vocabulary is untouched (the entry-gate family only).
5. **The zero-length-slice exclusion.** Receipted via the CR#2
   boundary probe set (every recovery shape yields a valid span; the
   corner is unreachable) — the exclusion argument covers the three
   Universe gates and the F2 marker identically (the same slice
   predicates).
6. **The dynamicSource masking fact.** Both union arms
   (staticForName :304, staticProxy via proxyCallOffsets :392/:522)
   run over `literalMaskedSource()` — a quoted import string cannot
   false-retain on sentinel units.

## The sibling-cell dispositions (F5, Hard-rule-7 NA rows)

- **2.1 (ASW isEmpty-as-proof):** NA — the consumer rides the root
  union, pinned by balancedShortfallServesBothLanesAsTheUnion; a
  missed retain mints the ambiguity marker (a downgrade), never a
  definite.
- **2.2 (staticForName/proxy):** NA — a genuine retain is unreachable
  through the arms (clean imports admit on the facts arm; dropped
  ones fail the coverage guard and the degradation lane serves
  identically — pinned by recoveryDroppedImports...; folded spellings
  are regex-blind, baseline-covered).
- **2.4 (FMM proof consumers):** the :415 arm is NA per 2.2; the
  :252/:604 proof consumers ride the root union (pinned by the
  balanced-shortfall pair). A dedicated FMM-level sentinel cell was
  assessed and folded into the root-union pins (line-economy).
- **Span-swallow:** NA — pinned directly by the count/position guard
  cells.

## The failure classes learned (the transferable receipts)

1. **The mutation-restore deletion (the F1 incident).** A
   mutation-verify's `git checkout` restore ran BEFORE the fix commit
   and silently deleted all three Universe gates while keeping the
   cell and the helper; the interrupted local run masked it and
   helios08's remote verification caught it (the helper measured
   true while the cell failed — the isolation identified the missing
   call sites in one debug cycle). RULE: mutation-verify BEFORE
   committing; never checkout-restore uncommitted production work
   (stash or python-restore).
2. **The union pattern's folded hole.** Every union whose retain arm
   is textual has a folded hole (the escape spellings escape both
   arms); the sentinel-signal DECLINE is the pattern without it.
   Twice-observed (the round-4 admit-half; this round's F2/F3).
3. **The pin as prober.** k202c and cell 11 both corrected fix
   mechanisms their authors had reasoned sound — a breaking pin
   carries a receipt that outranks fresh reasoning; read it before
   routing around it.
4. **The concurrent-maven and host-pressure protocol.** The remote
   (helios08) verification protocol caught what the interrupted
   local run masked; the pinned-JDK bootstrap works unchanged on
   Linux x86_64.

## The gate receipts at the fix head

- adapter-test: 893 cells zero failures at ca9be01c (helios08, the
  pinned Temurin 17.0.21.1+2).
- The F1 mutation re-verify post-restoration: fail-when-gated,
  restored clean (helios08).
- java-lint / adapter-coverage: recorded on completion (helios08).
