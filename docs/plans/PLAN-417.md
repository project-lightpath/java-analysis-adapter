# PLAN-417 — the javac-parse migration of the import-line matcher family (S2b-0)

Issue: project-lightpath/java-analysis-adapter#417 (absorbing #403's
scope; parent #354, the DD-001 javac-first line). Branch
`javac-matchers-417`, fresh off origin/main @ `3f49b034` (slices 1a
`a2786c07` + 1b `3f49b034` merged). From-scratch mode: the frozen
reference tree `split-s2b @ 2232bdbe` and its green cells are the
SPECIFICATION (behaviors, fixture shapes, assertion targets), never a
cherry-pick source; the unmerged `s2b-0-javac-parse-imports` branch
(2026-12-25, based pre-1a/1b `f33d3858`) is a lead source for probe
SHAPES only — every probe in §6 is re-run from scratch and every census
row is re-derived against current main code, per the receipts-not-
implementations rule.

## 1. Requirements

1. Import facts are JAVAC-DERIVED (owner ruling 2026-12-24, AGENTS
   parser-selection): every remaining textual import-line arm in §3's
   census is RETIRED; the `JavacTask.parse()` + `ImportTree` facts
   already primary at every consumer (the 1a/1b facts-first consults)
   become the ONLY extraction lane. No regex for Java import syntax
   remains in the family; any textual remainder carries a per-site
   owner receipt (§8 D9).
2. PARSE-ONLY discipline (the gate's hard requirement): the import lane
   invokes `task.parse()` and NEVER `task.analyze()`. The mint channel
   stays textual-authoritative; only the IMPORT-LINE extraction moves.
3. Per-consumer semantics stay (entry-gate reason vocabulary, supplier
   prefixes, conflict sets, count/emptiness shapes); only EXTRACTION
   moves. Every behavioral divergence from the current hybrid is
   javac-probed and receipted in §8 — in BOTH directions (veto and
   admit), with a guard wherever the divergence opens a false-DEFINITE
   window.
4. The parse-error channel replaces the malformed-import regex family:
   a parse-failed unit, a coverage-failed unit (javac recovery dropped
   an import line whole), or an error-sentinel import marks the unit's
   import facts UNRELIABLE/incomplete — every mint/admit consumer of
   import facts declines at its arm head (the §5 G-rows). Body errors
   ride separately (the R3 discipline: a body-errored CU keeps exact
   import facts). Sentinel presence stays a PER-ENTRY fact consumed by
   the existing facts arms (TL05 refusal, WBR's
   `singleTypeShapedSentinelPresent` UNPROVABLE, the sentinel shape
   helpers) plus the arbiter's channel veto (§5 G2).
5. THE PRESERVATION CONTRACT (binding): PR #449's merged escape cells
   (and 1a's cells) pin the current matcher behavior. The escape-guard
   family 1a/1b landed keeps its 1a/1b OBSERVABLE byte-identically:
   `unicodeEscapeOutsideImports` keeps its own facts gate — the
   pre-slice null classes (parse-failed, implicitClass,
   containment-failed, coverage-failed) still blanket-decline INSIDE
   that view (§4.7) — so every 1a/1b escape cell passes UNEDITED.
   `unicodeEscapePresent` (blanket), the TL12 producer-admit conjunct,
   QCR's first-conjunct decline, and the arbiter's always-run tail are
   untouched outright. The cells that pin the UNION/DEGRADATION lanes
   are NOT preservation pins — they are sanctioned re-derivations
   (§7), each divergence receipted in §8; no promised behavior drops.
6. Sequencing (RE-cut 2026-12-30: #425's PR #457 was CLOSED
   UNMERGED; issue #425 stays open for a re-cut, and THIS slice
   becomes the next landing — the extraction layer lands first per
   the issue's original contract; the re-cut consult re-derives
   against ITS facts): this slice rebases onto current main (ffe4292f
   at amendment time) and re-derives its census cites and G-row
   placements at RED_01 against the then-current head. All seams the
   re-cut consult consumes stay signature-stable; the #425
   cross-slice ack (posted on this issue, 2026-12-29) is receipted:
   (a) zero direct matcher calls in their added lines (grep-verified
   against the retire list; only unicodeEscapePresent/
   unicodeEscapeOutsideImports touched, both under the 4.7 freeze);
   (b) none of their ten cells carry D2/D7/D11 divergence shapes
   (all fixtures escaped-but-legal, clean facts); (c) they do not
   rewire the escape view's inputs — the freeze composes. Their
   open flag (canonicalAnnotationOccurrences/bareQuerySpelling) is
   answered: neither retires; the G7 guard adds a decline conjunct
   inside the TL12:58 canonicalImport admit only, firing solely on
   unreliable units — their family-4 fixtures are reliable per
   their own ack (b), so the composition holds. BASE DRIFT (pre-ratification, 2026-12-29): main
   advanced past the plan's derivation base (3f49b034) by four
   merges — #444 row 1 (e75937f2), #454 (422301ae), #426 the QCR
   tri-state consult (41e54a68), #461 the AGENTS skill-loading
   ruling (ffe4292f; binding: the coderabbit-review-loop skill is
   loaded FIRST at CR-finding time, gates are owner-waivable only,
   the line-sum is checked at plan stage and before every push) — touching eight of §12's files
   (MintArbitration, QCR, ASW, the guards, TL12/16, State, plus two
   test homes) but NONE of the extraction seam
   (FileExtracts/PermitsAstIndex/TL05/TL06/MalformedImportScanning).
   The #426 slice reshapes the G6 QCR row's consult arm
   (qualifiedCanonicalRootShadows boolean → the
   qualifiedCanonicalRootShadowVerdict tri-state, the
   importedTypes(root).isEmpty() proof read intact at :140): the
   guard CLASS survives; the row's cite and the guarded answer's
   Verdict mapping re-derive at RED_01 against the then-current
   head, alongside the #425 drift. No design change — the
   mechanism, guard classes, retirements, and divergence ledger are
   untouched by the drift.

## 2. Where main already is (the re-derived baseline)

1a/1b landed the FACTS-FIRST HYBRID: `PermitsAstIndex.ImportFact`
(staticImport, qualifiedName, structural onDemand, errorSentinel,
spans, and the `typeOnDemandPackageFact`/`foldedSentinel`/
`sentinelSupplies`/`onDemandShapedSentinel` shape helpers) served from
`SourceMetadataScannerFileExtracts.importFacts(file)` under a
fail-closed coverage guard (every masked-source `import` token must
fall in a fact span — javac recovery-drop protection), memoized
`importedNames()`/`onDemandImportPackages()`, and per-consumer consults
at every §3 site. The textual arms survive as exactly two lane kinds,
both dying here:

- **The degradation lane** (`facts == null` because
  `typeDeclarationAuthority().indexUsed()` is false — parse-failed,
  implicitClass, or permits-containment failure): the pre-#366/#340
  regex matchers, byte-identical to main.
- **The union lane** (`indexUsed` AND (coverage failure — javac
  recovery-dropped an import with the index still used — OR a sentinel
  present)): textual malformed RETAINS ∪ the index's folded ADMITS.

On a covered, sentinel-free unit NOTHING changes — the facts lane is
already byte-authoritative there. The whole behavioral delta of this
slice lives on the four fallback classes and the sentinel lane, which
is what makes the preservation contract provable cell-by-cell.

## 3. The census — the remaining textual arms (retirement list)

All line numbers against `3f49b034`; the plan-review subagent
re-verifies every row.

| # | Site | Pattern(s) / arm | Consumers |
|---|------|------------------|-----------|
| C1 | `SourceMetadataScannerTextLayer06.extractImportedNames` (:79-130) + its malformed arm (:127) | forward token scan | `FileExtracts.importedNames()` union lane; `MintArbitration.unparsedImportMentionsUncached` (:720) |
| C2 | `TextLayer06.extractOnDemandImportPackages` + `ON_DEMAND_IMPORT_LINE` (:147-167) | on-demand scan | `FileExtracts.onDemandImportPackages()` union lane |
| C3 | `TextLayer06.hasOnDemandImport` (:201-212) | `CACHEABLE_PACKAGE` gate + `Pattern.quote` exact-scan fallback | TL09 :141/:145; `ScannerExtractionCacheTest` |
| C4 | `SourceMetadataScannerMalformedImportScanning` (whole class, 235 lines) | `LOOSE_IMPORT_LINE`, charset filter, collapse walks | TL05.cdiProducerImportsTextual (:129-131); C1's malformed arm |
| C5 | `TextLayer05.cdiProducerImportsTextual` (:118-151) + `CDI_PRODUCER_IMPORT` (:47-69) | tolerant explicit/on-demand scan | `importsCdiProducer`, `wildcardCdiImporter`, `explicitCdiProducerImport` (TL12, ASW, QCR consults) |
| C6 | `MintArbitration.SINGLE_STATIC_IMPORT` (:124-148; consumers :622, :727) | single-static probe | `staticImportTriState` textual arm (conjunct (e)) |
| C7 | `MintArbitration.LOOSE_TERMINATED_IMPORT` (:87-89) + `unparsedImportMentions` (:709-754) + `stripTrailingDots` (:762) | terminated loose pass | arbiter conjunct (parser-limit fail-closed, :433); TL12:470 |
| C8 | `MintArbitrationImportGuards.UNTERMINATED_IMPORT_LINE` (:380-384) + `unterminatedRelevantImportPresent` + `unterminatedBodyOf` + `onDemandStarContinuation` + `appendIdentifierCodePoints` (:418-542) | unterminated/join family | the C7 tail |
| C9 | `MintArbitrationSuppliers.STATIC_ON_DEMAND_IMPORT` (:31-37; consumer :165) + `textualHolderSupplies` (:161-175) | static-on-demand holders probe | `staticOnDemandHolderSupplies` degradation/union arms (conjunct (g)) |
| C10 | `WildcardBindingResolution.wellFormedSingleStaticPrefixes` textual arm (:818-863) | possessive static-prefix scan | the P-k kind-gate consult (WBR:255-268) |
| C11 | `WildcardBindingResolution.malformedStaticImportReasons` (:880-904) | one-segment + keyword-dot scans | WBR:269-270 abstention set |
| C12 | `WildcardBindingResolution.malformedSingleTypeImportReasons` (:928-946) | one-segment type scan | WBR:271-272 abstention set |
| C13 | `WildcardBindingResolution.singleTypeImportFqns` textual arm (:987-1029) | single-type view | `TypeImportView.of`; WildcardBindingUniverse:1141/1961/2178 |
| C14 | `WildcardBindingSuppliers.staticOnDemandSupplierReasons` textual arm (`addTextualSupplierReasons`, :1206-1238) | static-on-demand prefixes | rung 6 supplier reasons |
| C15 | `FrameworkMainMethodScanning.SINGLE_STATIC_IMPORT_STRING` (:435-436; consumers :405/:409-410) | single-static `String` probe | `singleStaticImportNamesString` degradation/union arms |
| C16 | `SourceMetadataScannerConfigurationLayer.addTextualOnDemandRetains` + the inline on-demand regex (:168-176) | on-demand package retains | `resolvableOnDependencyClasspath` degradation/union arms |
| C17 | `SourceMetadataScannerState.STATIC_FOR_NAME_IMPORT` (:175-176; consumers `SourceMetadataScanner`:257/:265) | static-forName line regex | `staticForNameImportPresent` degradation/union arms |
| C18 | `SourceMetadataScannerState.STATIC_PROXY_IMPORT` (:274-275; consumers :280/:287) | static-proxy line regex | `staticProxyImportPresent` degradation/union arms |
| C19 | `SourceMetadataScannerRepositoryLayer.queryPackageImported` textual tail (:384) | exact-text `masked.contains("import " + pkg + ".*;")` | the bare-`@Query` canonical-supply decision |
| C20 | `SourceMetadataScannerFileExtracts` union lanes (:473-547: `importedNames`, `onDemandImportPackages`, `unionOnDemandPackages`) | the union compositions | every importedNames/onDemand consumer |

KEPT (census receipts, not import-line matchers or owner-kept):

- `MintArbitrationImportGuards.unicodeEscapePresent` — the arbiter's
  whole-file escape decline; covers SIBLING files' escape-blind
  declared-type scans (owner decision #302, residual F3).
- `unicodeEscapeOutsideImports` + the import-territory machinery
  (`insideImportTerritory`, `territoryEnd`, `declarationKeywordStartsAt`)
  — the 1b-landed facts-gated escape view; the D9-window guard.
- `fileScoped` memo machinery and the `WildcardBindingSuppliers`
  field-declaration scans (member scans, not imports);
  `normalizeAnnotationText` applied post-tree where receipts demand
  (the k198 combining-mark parity).
- `PermitsAstIndex.sliceEndsWithSemicolon`, the ImportFact shape
  helpers, and the coverage guard's token census
  (`collectImportTokenPositions`) — see D9.

## 4. Design — the import lane's own authority (REUSE/EXTEND, no new index)

No new `ImportAstIndex` class: 1a/1b landed the facts machinery in
`PermitsAstIndex`, and the prior session's separate-index rationale
(imports hostage to the permits authority) is answered by DECOUPLING
instead of duplicating (the net-positive-delta gate: an added parse
class would re-mint the `MemSource`/`parseUnit`/`qualifiedName`
plumbing verbatim).

1. **`PermitsTypeDeclarations.Authority` carries the parse's import
   facts unconditionally**: the record gains `unitParseFailed`; all
   three construction sites (PermitsTypeDeclarations :95 — shared by
   the implicitClass and parseFailed paths — :103, :106) pass
   `facts.imports()` and `facts.parseFailed()`. Today the fallback
   paths pass `List.of()` — behavior-neutral now (consumers gate on
   `indexUsed`), load-bearing after (§4.2). The parse already runs for
   every file including implicitClass units (compact-unit imports parse
   exactly on both lanes — the reference tree's probe receipts; the
   java25-lane discipline rides `PermitsIndexCompactUnitTest`'s
   precedent).
2. **`FileExtracts` derives the import lane under its own rule**:
   - `importFactsUnreliable(file)` := `unitParseFailed || coverage
     failure` (the existing token-coverage guard). This replaces
     `facts == null` as the degradation signal. The coverage census
     (`collectImportTokenPositions`) and its memo MOVE to the import
     lane: they run for every unit the lane serves (today they run
     only behind `indexUsed`, FileExtracts :383-397 — the placement
     changes because !indexUsed units now serve facts).
   - `importedNames()` / `onDemandImportPackages()`: facts-only
     (non-static non-on-demand well-formed names / type-on-demand
     packages). The union lanes and `unionOnDemandPackages` DIE; a
     sentinel-present unit serves clean facts only (malformed entries
     never enter name sets — their textual garbage was never
     reproducible; D2). On a parse-failed unit the seam serves EMPTY
     facts; on a coverage-failed unit it serves the parse's incomplete
     facts — either way `importFactsUnreliable` is true and the §5
     guards own the decline; the guards, not the seam, are the
     safety mechanism (a missed guard is the review's sweep list).
   - `uncoveredIndexImports` and the sentinel-union compositions DIE;
     `importSentinelPresent` stays (the G2/G4 consults read it) — its
     DOMAIN WIDENS with the lane (implicitClass/containment-failed
     units now serve facts, so sentinel consults fire where main ran
     the textual degradation lane) — decline-direction, D7/D8-covered.
     A parse-failed unit's imports are empty BY CONSTRUCTION
     (`PermitsAstIndex.parse` returns `List.of()` on the no-tree and
     throw paths, :250/:275) — no extra blanking mechanism; a
     redundant filter would diverge from the escape view's coverage
     input.
   - implicitClass and containment-failed units KEEP facts (imports
     are javac-exact there; the permits text fallback never owned
     them); the widening is the D8 class, guarded by the untouched
     escape views (§4.7).
3. **The channel consult** replaces the C7/C8 family:
   `MintArbitration.unparsedImportMentions(scanner, file, simpleName)`
   keeps its signature and memo key; its body becomes
   `importFactsUnreliable(file) || importSentinelPresent(file)` —
   relevance-free (D3). Its live callers are exactly two today
   (MintArbitration :433, TL12 :470) and both keep their consult
   positions; QCR and TL16's tier-2 do NOT consult it (QCR :86 is a
   comment; TL16 :412-414 passes a null scanner to
   `qualifiedCanonicalRootShadows` for the ESCAPE consult) — those
   arms get the §5 G-row guards instead, which is a guard where none
   ran before on the null path, receipted in D7. The channel predicate
   is scanner-free (both inputs are file-only statics), so the
   null-scanner tier-2 routing computes directly and fail-closes.
   `stripTrailingDots` and the unterminated/join helpers die with
   their matchers (the arbiter's "unparsed" memo key stays).
4. **C11/C12 reason derivation — SLICE-LEXICAL, probe-receipted (the
   H-R2-1/MEDIUM-4 corrections)**: the ladder entry abstains on ANY
   sentinel unit first (§5 G4), so the reason details are vocabulary
   atop an already-abstaining ladder — they never carry the decline
   alone. The tree render is NON-EMPTY for these shapes (probe
   receipts, pinned 17.0.21.1+2, raw renders: `import Path;` →
   `Path.<error>` + err "'.' expected"; `import static Path;` →
   `Path.<error>`; `import static.other.X;` → `<error>.other.X`;
   `import static;` and `import ;` → `<error>.<error>`; `import
   static a..b;` → `a.<error>`; `import static x.y..z;` → `x.y`
   clean) — the sentinel fires via the `<` name-fragment check
   (`PermitsAstIndex.importFact` :317-322 already implements it), NOT
   an empty render (the first battery's blank names were the probe's
   sentinel-blanking artifact). The derivation still reads the
   entry's SOURCE SLICE, because the render CANNOT distinguish the
   shapes main's regexes separate: `import Path;` and `import a@b;`
   both render `<name>.<error>`, yet main emits a reason only for
   the first. The rules (a bounded lexical read over a
   tree-delimited, sentinel-marked span — the parse does the SYNTAX,
   the slice derives VOCABULARY; the `sliceEndsWithSemicolon`/
   `sliceContainsDot` class, per-site receipted under the AGENTS
   ruling), all reads on the RAW slice text, all emissions DEDUPED
   (main's `addDeduplicated` parity):
   - **C12** (non-static, non-on-demand sentinel entries): the slice
     is `;`-terminated, dot-free, and contains exactly ONE
     identifier token with no other punctuation ⇒ emit
     `malformed_single_type_import:<ident>`. `import Path;` → `Path`
     (main parity); `import Path` at EOF → NOT terminated ⇒ none
     (main parity — main's `\s*;` tail); `import a@b;` → the `@`
     ⇒ none (main parity); `import ;`, `import *;` → zero
     identifiers ⇒ none (main parity); `import a b.c;` → three
     identifiers ⇒ none (main parity).
   - **C11** (static, non-on-demand sentinel entries):
     (a) the slice is `;`-terminated and dot-free with exactly ONE
     identifier after the `static` keyword ⇒
     `malformed_static_import:<ident>` (`import static Path;` →
     `Path`, main's one-segment parity; `import static Path` at EOF
     ⇒ none); (b) the KEYWORD-DOT slice — `static` `\s*` `.` then a
     dot-joined identifier chain to `;` ⇒
     `malformed_static_import:<chain>` with the chain
     whitespace-stripped (`import static.other.X;` → `other.X`;
     `import static . other . X ;` → `other.X`, main's
     `replaceAll("\\s+","")` parity; `import static.Path;` → `Path`);
     the rule reads the RAW slice, so the FOLDED-keyword shape
     (`import stat\u0069c.other.X;`) emits nothing — main parity
     (main's regex saw no literal `static`). Everything else
     (degenerates `import static;`/`import static..x;`, `static
     a..b`, `static x.y..z`) emits NOTHING (main parity or the D4
     receipt — outcome identical, abstain).
   - **PLACEMENT (the H-R2-2 correction)**: G4 abstains at the LADDER
     ENTRY (:595-599), BEFORE the position where the reasons register
     today (:269-272) — the derivation runs INSIDE the G4 abstention:
     the entry registers the derived C11/C12 reasons and
     `import_region_unreliable`, then returns UNPROVABLE.
   - The slice rules are probed per shape before coding (§6); a shape
     whose slice rule and main's regex answer diverge without a D4
     receipt is a RED_1 finding, never a silent edit.
5. **C3 `hasOnDemandImport`** collapses to the seam:
   `onDemandImportPackages(file).contains(packageName)`; the
   `CACHEABLE_PACKAGE` gate and the `Pattern.quote` fallback die
   (parse handles `$`/non-ASCII/supplementary/spaced by construction).
   The `a$b` cache pin migrates to the single-path claim.
6. **C17/C18/C19/C15 facts arms already exist** — their degradation and
   union arms die; the facts filter is the spec (the two forName
   spellings, the two proxy spellings, the type-on-demand package
   membership, the `.String` single-static suffix).
7. **The escape view keeps its 1a/1b lane (the H4 freeze)**:
   `unicodeEscapeOutsideImportsUncached` (MintArbitrationImportGuards
   :238-251) currently blanket-declines when `importFacts(file) ==
   null`. Post-slice the extraction lane serves facts on
   implicitClass/containment-failed units, which would silently
   change this view's answer from blanket-blind to territory-computed
   — an admit-widening at QCR :119-122, the `@Query` admission
   (RepositoryLayer :300/:330), and WBR :426-432. The view therefore
   keeps its OWN gate: a package-private `importFactsForEscapeView`
   with the PRE-SLICE null semantics (null unless `indexUsed` AND
   covered) feeds ONLY this guard. Receipt: the escape views are the
   1a/1b contract surface; unifying them with the extraction lane is
   owner work (follow-up F7), not this slice. Every 1a/1b escape cell
   stays green unedited by construction.
8. **The truncated-recovery sentinel extension (probe-receipted,
   preservation-required)**: javac recovery TRUNCATES a tree at a
   mid-body error, leaving the entry render clean and parking the
   error ONE PAST the span end — `import static x.y..z;` renders
   `x.y`, span `[0,17)`, error at 18 (probe row
   `static-mid-double-dot`, pinned 17.0.21.1+2). The current
   `importFact` boundary rule (an error AT end counts iff the slice
   does not end with `;`) misses `end+1`, so the entry stays clean
   AND covered — no sentinel, no unreliability — while main's C7
   loose terminated matcher VETOES the shape for a relevant marker
   (`static x.y..z` ends `.z`; the relevance predicate fires): a
   preservation gap in the channel, not a hardening. The rule
   extends by one position: an error at `end + 1` counts as in-span
   IFF the slice does not end with `;` (the legal-import
   counter-shapes — a terminated import followed by same-line
   garbage — are decline-direction only, and a `;`-terminated slice
   never fires). Probed parities: `foreign..Produces` and
   `static a..b` already sentinel via the `<` name-fragment check
   (raw render `a.<error>`; same answer);
   `static x.y..z` newly sentinels (D11).

## 5. Consumer rewiring (per-consumer semantics preserved)

The G-rows: at every consumer that MINTS or ADMITS on an import-fact
read, the guarded predicate ⇒ the arm's decline/absent direction.
**The predicate rule (the H3 reconciliation):** two guard classes —

- **EMPTINESS-AS-PROOF / COUNT-MINT arms** (a read of
  `isEmpty()`/`size()==1` whose ABSENCE answer admits or mints):
  guard := `importFactsUnreliable(file) || importSentinelPresent(file)`.
  Rationale (scoped, the M-R2-1 correction): for the COUNT-MINT arms
  this reproduces main's observable decline exactly (main's union
  lane kept those reads non-empty on sentinel/coverage-failed units);
  for the MEMBERSHIP arms (QCR :123, ASW :339) it is SAFE OVER-DECLINE,
  not exact parity — main's malformed retains were never FQNs, so for
  a root they did not match, and main fell through toward the admit;
  post-slice the guard fires and answers the decline direction
  (D3/D7 name these arms). On a reliable sentinel-free unit the
  facts are complete and the emptiness read stays proof.
- **POSITIVE-MEMBERSHIP admit arms** (a clean fact's presence admits):
  guard := `importFactsUnreliable(file)` only — a malformed sibling
  line does not exist for javac and cannot unseat a clean import
  (the positive-membership principle); sentinel shapes stay
  per-consumer filtered exactly as the facts arms do today.

Guard placement is at the ARM HEAD the row names; the
implementation-round sweep re-derives each placement and direction
against the actual code (the plan-review subagent verifies the table
is complete — a missing row while a mint consumer exists is itself a
finding).

| G | Consumer (arm head) | Class | Guarded answer |
|---|---|---|---|
| G1 | TL05 `importsCdiProducer` / `wildcardCdiImporter` / `explicitCdiProducerImport` | membership+emptiness | unreliable ⇒ the refusal tri-state (explicitOther) — never explicitCdi, never cdiWildcard |
| G2 | `MintArbitration.unparsedImportMentions` (the channel consult; callers MintArbitration :433, TL12 :470) | channel | veto (true) on unreliable ∥ sentinel |
| G3 | `MintArbitration.staticImportTriState` (conjunct (e) facts arm) | membership | unreliable ⇒ vacuous (null) — the G2 veto precedes at the admit; the value lane's malformed-tolerance contract unchanged |
| G4 | WBR wildcard-bound LADDER ENTRY — the guard fires BEFORE the first import-fact read (`entryDecline`'s on-demand membership read, WBR :595-599; verified: nothing between :236's entry and :595 reads import facts), not at the :255-272 kind-consult position (a unit whose canonical on-demand import was dropped must abstain BEFORE the NOT_WILDCARD_BOUND fall-through) | entry | unreliable ∥ sentinel ⇒ register `import_region_unreliable` PLUS the derived C11/C12 reasons (§4.4's placement rule — the vocabulary registers inside this abstention, ahead of the region reason), then UNPROVABLE, never NOT_WILDCARD_BOUND (the delta vs main's textual-lane proceed is D7); `singleTypeShapedSentinelPresent` UNPROVABLE stays |
| G5 | WildcardBindingUniverse rung heads (the distinct==1 count-mint region :1141-1161; the hitOf mints behind :1962/:2179) | count-mint | abstain before the mint (rung-head guards; the :1159 same-package fall-through's isEmpty-as-PROOF read included) |
| G6 | `importedTypes`/`importedNames` EMPTINESS-AS-PROOF and count-mint consumers: QCR `qualifiedCanonicalRootShadows` (:123 the `importedTypes(root).isEmpty()` proof, :127 the value-lane static shadow — guard ⇒ return TRUE, the shadow/decline direction, on BOTH guard classes; safe over-decline per the M-R2-1 scoping), FMM `resolvesToJavaLangString` (:252-255 isEmpty ⇒ admit — guard ⇒ false, no launchability note) and the Quarkus-run import gate (:620 — guard ⇒ no admit), ASW `canonicalAmbiguity` (:339 isEmpty-as-PROOF — guard ⇒ the ambiguity probe declines trust; safe over-decline), TL14 resolver, TL21 resolver arms, SpiClauseResolution (mint + `firstSegmentBound` — the bound arm keeps TRUE: vacating would flip the qualified-spelling ADMIT), FrameworkLayer00, InheritedSuperclassResolution, TL16 Resource binding, RegistrationCallSiteTextualScanning, JavacFrameworkQualifierTable | emptiness/count | each guarded read takes its arm's decline/empty direction; direction-audited per cell |
| G7 | POSITIVE-MEMBERSHIP admit arms: ASW value lanes (`trustedOccurrences` → null; `ambiguityEvidence` → abstention evidence, never NONE); TL12 `canonicalImport` admit (:58 — `importedTypes(simpleName).anyMatch(canonical::contains)`, guarding the simple-spelling admit for EVERY caller of `canonicalAnnotationOccurrences`, the ASW lanes AND the ArcVetoScanning consult (:75) and the canonicalPathDeclared consult (FrameworkInjectionScanning :162, consumed :209/:314) sites; guard ⇒ no admit) | membership | guard on unreliable only; per-lane decline direction |
| G8 | FMM `singleStaticImportNamesString` | membership | unreliable ⇒ no shadow admit |
| G9 | Scanner static-forName / static-proxy gates | membership | gate DISARMS (no mint) — narrowing vs the line-local regex, D7 receipt |
| G10 | RepositoryLayer bare-`@Query` arms (`queryPackageImported` callers; the reject and supply arms) | membership+emptiness | no supply / reject per arm direction |
| G11 | TL09 `knownOwnerType` Proxy/Class admits (+ every `hasOnDemandImport` consumer) | membership | no resolve/admit |
| G12 | ConfigurationLayer `resolvableOnDependencyClasspath` | membership | fragment REPORTED (incomplete-scan-visible) |

The arbiter's conjunct ORDER stays (occurrence short-circuit →
ambiguity probe → inherited/interfaces → same-package → staticImport →
supplier → G2 channel veto → escape decline LAST, always-run).

## 6. Probe battery (re-run from scratch, pinned JDKs)

**First pass RUN at plan time** (scratch ImportProbe, outside the
tree, pinned Temurin 17.0.21.1+2; raw-source probe — the
comment/literal lookalike rows run against the production
comment-stripped/literal-masked census input, where those tokens do
not exist). The 17-lane receipts are in hand and match §4/§8; the
channel-defining rows re-probe under pinned Temurin 25.0.5.1+2 at
EVIDENCE. Receipts: every §6 row as a cell.

- The four import forms; whitespace-spelled (`import  p . H . * ;`,
  newline/tab/500-space/deep-spaced-deep); folded spellings
  (`\u0069mport`, `x.\u0049nject`, `\u002a`, `a\u002eb`, `B\u003b`) —
  real trees, exact names, zero errors.
- Sentinel channel: keyword-dot (`static.other.*`), escaped keyword
  (`stat\u0069c`), malformed explicit (`foreign..Produces` →
  raw render `foreign.<error>`, sentinel via the `<` check), join
  errors (`a.A import b.B;`), star-without-dot, premature EOF
  (inclusive-end attribution; the no-type-decl whole-unit region),
  one-segment static/type (RECEIPTED raw renders: `import Path;` and
  `import static Path;` → `Path.<error>` + "'.' expected" at the
  span — parse errors under parse-only discipline, sentinel via the
  `<` fragment check; the whitespace-spelled variants and the EOF
  un-terminated variants probed beside them — the EOF rows emit NO
  vocabulary under §4.4's termination condition, main parity),
  degenerate (`import static;`, `import static..x;` →
  `<error>.<error>`), recovery truncation (`static a..b` → raw
  `a.<error>`; `static x.y..z` → raw `x.y` CLEAN with the error at
  end+1 — the ONLY static family member needing the §4.8
      extension; the NON-STATIC twins probed: `import x.y..z;`
      behaves identically (raw `x.y` clean, error at end+1 — the
      extension is shape-agnostic) and `import a..b;` raw
      `a.<error>`; `static a..b` and `foreign..Produces` sentinel
      via the `<` check with or without it), the spaced keyword-dot (`import static . other . X ;` →
  `<error>.other.X` — C11(b) chain spelling receipt).
- Lookalikes (comment-resident, string-literal, `$import`,
  `foo.import` dot-preceded, late import, in-class import,
  annotation-mangled) — no tree, and the coverage guard's census
  answer per shape; body-errored CU (R3); CR/CRLF terminators; the
  folded-NEL legal/illegal pair; non-ASCII whitespace (`\u0085`,
  `\u2028`) caught; supplementary-plane and `$` identifiers;
  ignorable normalization (k198 parity: combining marks retained,
  ignorables dropped post-tree).
- C17/C18 shapes (`java.lang.Class.forName`/`Class.*`,
  `Proxy.newProxyInstance`/`Proxy.*`); C15 `.String` spellings; C19
  package membership shapes.
- The `Authority` decoupling: implicitClass units yield import facts;
  containment-failed (unbalanced-braces) units yield import facts;
  parseFailed (fabricated seam) yields the unreliable channel; the
  recovery-drop fixture (top-level garbage before imports) fails the
  coverage census.
- C11/C12 detail parities per §4.4 (every derivation-table shape
  against both the
  regex answer at HEAD and the parse answer).

## 7. Cells

1. **Index/lane cells** (extend `PermitsAstIndexTest`; a new
   `ImportFactsLaneTest` for the FileExtracts rule if the class split
   is cleaner under PMD): every §6 row as a cell; the fabricated-facts
   seam cell (the `PermitsTypeDeclarationsTest` precedent); the
   escape-view freeze cell (§4.7: `unicodeEscapeOutsideImports` keeps
   the blanket answer on an implicitClass/containment-failed
   escape-bearing unit).
2. **WsQualifiedAnnotationNameTest import-family section** (~70 call
   sites, :339-:1324, against `extractImportedNames`/
   `extractOnDemandImportPackages`/`importsCdiProducer`): SANCTIONED
   EDITS — the cells re-derive against the parse seam (a
   package-private static facade over `PermitsAstIndex.parse` + the
   name filters, default unit name), each divergence receipted in §8.
   The MALFORMED-RETAIN pins among them (:769-777, :913 — the union
   lane's garbage entries) re-derive to the sentinel-guarded decline
   (D2). This is the plan's explicit test-edit sanction (AGENTS
   zero-edits rule).
3. **ScannerExtractionCacheTest** — SANCTIONED EDITS, the full at-risk
   set, not just `a$b`: the `a$b` pin migrates to the single-path
   claim; the sentinel-retain pin (:481), the textual-retain pin
   (:601), the sentinel-union Query pin (:616), the implicitClass
   byte-identical pin (:639 `importSlotsKeepTheTextualArmsOnTheDegrad
   ationLane`), and the recovery-drop pin (:525+) re-derive to the
   post-slice lane answers, each receipted (D2/D7).
4. **WildcardBindingSkeletonTest** — the folded-static-import abstain
   cell (:1500-1518, `duplicate_single_type_import:Path` on the
   facts-null lane) re-derives to the `import_region_unreliable`
   reason (G4) — SANCTIONED EDIT, receipted (D7). Every other
   skeleton cell is classified by item 8's classes (a)-(f) —
     the item-8 classification supersedes any default here.
5. **The guard-cell family** (FrameworkEntrypointFactsTest
   unparsed/unterminated cells — bare marker, dangling-dot,
   keyword separator, CR terminator, star continuation,
   supplementary-plane — the reference tree's guard shapes):
   re-derived against the channel answer; sanctioned edits where D3/D4
   change the expectation, each receipted.
6. **G-row discriminating cells** (one per §5 row): a mixed
   well-formed+malformed fixture flipping the consumer's answer; an
   unreliable fixture pinning the decline direction; a
   reliable-but-sentinel fixture pinning the emptiness-as-PROOF
   decline (the H3 class); the recovery-drop fixture; the parseFailed
   seam fixture.
7. **E2E**: no e2e fixture carries a divergence-relevant shape
   (review-verified sweep); the suite stays green unedited.
8. **The at-risk cell sweep (first pass DONE at plan time; the RED_1
   classification run is mandatory before GREEN).** The pin homes were
   swept for the lane markers (`importLaneSource`, `union`,
   `duplicate_single_type_import`, retain/degradation prose). The
   at-risk classes:
   - **ScannerExtractionCacheTest** — the lane's own unit home
     (:450-:647): the sentinel-union cells (:478-:484, :570-:577,
     :612-:629), the textual-retain cells (:494, :587-:608), the
     malformed `import a b.c;` cell (:503), the recovery-drop cell
     (:533/:553 region), and the implicitClass byte-identical cell
     (:639-:647) — ALL sanctioned re-derivations to the post-slice
     lane answers (D2/D7); the clean-facts cells (:450, :466, :517)
     stay.
   - **WildcardBindingSkeletonTest** — SIX classes:
     (a) the CLEAN-duplicate `duplicate_single_type_import:Path`
     cells (:1218, :1554, :1625, :1762, :1831 - and :1889, which asserts the NEGATION `!contains` on a
      clean fixture; the ride-facts disposition is identical) stay; the
      facts-null fixture :1515 re-derives to `import_region_unreliable`
      (G4) — sanctioned, receipted (D7). RED_1 classifies each.
     (b) the malformed-VOCABULARY contains-pins — `:Path` asserts at
     :190, :1187, :1303, :1486, :1799, :1812, the `:Get` fixture
     (:1520-1534), the keyword-dot cell (:1560-1578, asserts
     `malformed_static_import:other.Holder.Get`), and
     `malformed_single_type_import:Path` (:1586-1594): with §4.4's
     slice rules and their G4 placement these reasons REGISTER as
     before, so the CONTAINS-assertions pass UNEDITED.
     (c) **cell 3d (:1266-1282) — SANCTIONED re-derivation, never a
     preservation pin (the HIGH-1 correction):** its fixture carries
     `import static Path;` (a sentinel per §6) beside clean duplicate
     imports; G4's entry abstention fires BEFORE the conflict walk
     where `duplicate_single_type_import` registers (WBR :310, after
     the :279 TypeImportView, all past the entry), so post-slice the
     reason list is [derived `malformed_static_import:Path`,
     `import_region_unreliable`] — the conjunctive contains at
     :1276-1278 and the indexOf ordering at :1279-1281 RE-DERIVE to
     that list. Receipt: the duplicate reason is unregisterable
     under the entry abstention; an implementer who sees this pin
     fail and weakens/moves the G4 placement reintroduces the
     round-2 defect — the re-derivation is the sanctioned path.
     (d) **the two LANE-FLIP re-derivations (the round-4 HIGH
      correction):** :1124-1134 (`escapeOutsideStarStillNeverShadows`)
      asserts PROVEN_CANONICAL on a fixture whose
      `import static \u0073tatic.other.*;` folds to a keyword-dot
      SENTINEL (the `escaped-keyword-static` probe row) — G4's
      sentinel abstention flips the assertion to UNPROVABLE, the D3
      receipt; and :1380-1422
      (`foldedStaticStaysInTheLaneWhileThePlainFormsDiscard`) pins
      `singleTypeImportFqns` exact lists on a facts-null fixture
      (top-level `int probe = 1;` before the imports ⇒ post-slice
      the unit is unreliable, the seam serves empty/partial facts) —
      the exact lists RE-DERIVE, the D7 receipt. Both are
      union/degradation-lane pins (§1 item 5's sanctioned class),
      never preservation pins.
      (e) the BODY-ESCAPE fixtures (:226 class) — preservation pins
      under the §4.7 freeze: the escape sits OUTSIDE the import
      territory of a clean unit, G4 NEVER fires (neither unreliable
      nor sentinel), and the frozen escape view owns the decline —
      the cell passes UNEDITED. (:226 appears in NO other class.)
      (f) **the VERDICT-ONLY sentinel pins (:1015, :1033, :1056,
      :1072, :1089, :1107 — the round-5 sweep):** the four sentinel
      cells among them assert UNPROVABLE pre-slice via the kind-
      consult/marker chain and G4's entry abstention yields the SAME
      verdict post-slice — pass UNEDITED; the two clean cells are
      untouched. Their javadocs pin RETIRING mechanisms (the C10
      textual prefix arm; the pre-G4 kind-consult reach) and are
      swept by the standing stale-prose audit — prose only, never
      assertions.
   - **FrameworkEntrypointFactsTest / DeclaredCandidateLiteralDollarTest /
     SpringDataDelegationLadderTest** — no union/degradation-lane pins
     in the sweep (the :22883 hit is an unrelated declaring-file union);
     their 1a/1b cells ride the escape views (§4.7-frozen) and the
     blanket guard — preservation pins.
   The 1a/1b ESCAPE cells are preservation pins BY CONSTRUCTION under
   the §4.7 freeze; the union/degradation-lane pins above are
   sanctioned re-derivations, each receipted in §8. A pin that fails
   at RED_1 outside these classes is a NEW finding — loop the
   review, never edit silently. The escape-cell homes:
   DeclaredCandidateLiteralDollarTest, SpringDataDelegationLadderTest,
   WildcardBindingSkeletonTest, WsQualifiedAnnotationNameTest,
   MintArbitrationImportGuardsTerritoryTest,
   JavacQualifierDeclineAuthorityTest, JavacValuesDeclineAuthorityTest,
   JavaAnalysisAdapterTest.
9. TDD: RED_n holds the failing cells (plus, if unavoidable, a
   behavior-neutral compile stub, documented); GREEN_n the minimal
   fix; REFACTOR per the staged gate (Form A/B); EVIDENCE the gates +
   probe receipts. Doc commits land as ordinary commits.

## 8. Divergence ledger (each javac-probed, cells pin)

- **D1 (veto-widening)** escaped-keyword/keyword-dot/static-star
  sentinel shapes are now VISIBLE to the arbiter's channel veto where
  the relevance-gated textual guard was blind — decline-direction.
- **D2 (guarded narrowing; the H3 reconciliation)** malformed entries
  leave the name sets, and the union lane's TWO roles split: its
  decline-direction role — keeping the isEmpty-as-PROOF/count-mint
  reads NON-EMPTY on sentinel/coverage-failed units — is PRESERVED by
  the §5 emptiness-class guard (`unreliable ∥ sentinel`), so the mixed
  file declines exactly where main declined (main via the polluted
  union count, the plan via the guard); its mint-direction role —
  garbage FQNs into the count-mints — DIES, and the pure-malformed
  count-mint now declines, closing the #302 count-mint residual's
  malformed arm. Cells pin both directions (§7.6).
- **D3 (over-decline)** an IRRELEVANT malformed/sentinel import now
  vetoes the wildcard admit wholesale (the relevance predicate dies);
  the mirror-COMPILED_ERRORS precedent is equally wholesale.
- **D4 (vocabulary deltas)** sentinel-only statics emit no reason;
  `import static;` reclassifies to the static branch (no reason —
  main's single-type regex captured the keyword); recovery truncation
  loses post-error segments (raw render `a.<error>`, usable `a` —
  not `a.b`; the §6 receipts distinguish raw render from usable
  name); a mid-qualifier error renders WITH the error segment joined
  (`foreign..Produces` → raw `foreign.<error>`, `x . .y` → raw
  `x.<error>.y` — the round-2 "empty-qualifier drop" hypothesis is
  DISPROVED by the receipts; no shape renders dot-free `Produces`)
  and the §4.4 slice rules keep the dotted shapes out of C12 and the
  degenerate statics out of C11 (main parity); outcome
  identical (abstain — the G4 entry guard owns the decline), and the
  registration ORDER inside the G4 abstention is receipted per the
  ordering-sensitive cells (§7.8 class (c)).
- **D5 (javac-correct narrowing)** late/in-class/dot-preceded imports
  yield no tree — the C15/C17/C18 line-anchored admits narrow exactly
  there; the coverage census fires on the token-bearing shapes
  lane-stably.
- **D6 (non-ASCII whitespace caught)** `import a.b\u0085;`-class shapes
  were invisible to every textual scanner; now sentinel/coverage ⇒
  decline (closes the PLAN-250 §10.3 residual family's parse-reachable
  arm).
- **D7 (fallback retirement)** parseFailed/coverage-failed units
  decline at the G-rows where main fell back to textual extraction —
  narrowing, decline-direction, cell-pinned per row; the WBR ladder's
  NOT_WILDCARD_BOUND fall-through on a dropped canonical on-demand
  import becomes UNPROVABLE (the G4 entry guard); implicitClass and
  containment-failed units now serve javac-exact facts where main
  served the textual lane (widening, D8-class, guarded by the §4.7
  escape-view freeze and the §5 guards). The QCR/TL16 null-scanner
  tier-2 arms gain G-row guards that never ran there (the channel is
  scanner-free and fail-closes) — a NEW decline on those arms' garbage
  inputs, decline-direction.
- **D8 (admit-widening, guarded)** folded/spaced/`$`/supplementary
  spellings arm the gated sites (C15/C17/C18/C19, the ladder) exactly
  as javac proves them; the sibling declared-type scans stay
  escape-blind — the 1b `unicodeEscapeOutsideImports`/blanket guards
  own that window, byte-identical under the §4.7 freeze.
- **D9 (per-site owner receipt, the AGENTS requirement)** the coverage
  guard's masked-source `import` token census
  (`collectImportTokenPositions`) is a hand-rolled textual Java match
  that SURVIVES: one-directional (every counted token must fall in a
  fact span; folded spellings count no token), decline-only (a
  shortfall degrades to the G-row declines, never mints), and the
  lane-stable backstop for recovery-drops whose error positions are
  NOPOS under the 17-lane JVM. Receipted here as the family's single
  surviving textual site; a tree-derived replacement is follow-up F5.
- **D10 (escape-view freeze receipt)** the extraction lane's
  decoupling (implicitClass/containment-failed units gain facts) would
  silently widen `unicodeEscapeOutsideImports`'s answers at QCR :119,
  the `@Query` admission, and WBR :426; §4.7 freezes the view's own
  gate instead. The freeze is receipted as the preservation contract's
  mechanism, not a design preference — unifying the views is F7.
- **D11 (truncated-recovery sentinel closure, preservation-required)**
  the §4.8 boundary extension sentinels the recovery-truncated shapes
  (`static x.y..z`) that main's C7 loose matcher vetoed and the
  pre-extension facts lane let through CLEAN (a live main window the
  slice inherits from 1a's facts arm — closed here because the
  retiring guard family owned that veto). Veto-widening,
  decline-direction, probe-receipted; the legal counter-shapes
  (terminated import + same-line garbage) are decline-direction.

## 9. Gates

`make adapter-test` (zero failures), `make java-lint` (zero findings;
the lint baseline re-derived — retirements must DROP methods below
PMD thresholds, verified with the lint delta), `make adapter-coverage`
(>= 0.85), `make java25-e2e`, `make supply-chain-scan`,
`make license-inventory` — serial, frozen tree, never edited mid-run.
Saga-detector pre-push (zero src hits outside one-line pointers).
OCR ensemble pass at 0 (corroboration-scoped: zero NEW findings at
>=2/4, every HIGH probe-verified) via the standing plugin, looped per
the methodology; class-lens convergence governs; the 12-round cap.

## 10. Residuals / follow-ups (registered, not fixed here)

- **F1** the G5/G6 arm-head audit's stragglers (any consumer the sweep
  finds beyond §5's table) — fixed in-slice, the table amended at RED.
- **F2** the annotation-mangled-import pseudo-decl shape (D6 family).
- **F3** the arbiter's whole-file escape decline narrowing — owner
  decision under #302.
- **F4** the well-formed count-mint residual (tracker #302).
- **F5** a tree-derived replacement for the D9 token census.
- **F6** the java25-lane compact-unit import behavior rides the
  existing `PermitsIndexCompactUnitTest` lane; re-check at the next
  java25 fixture rename (the AGENTS residual).
- **F7** unifying the escape view's gate with the extraction lane
  (the D10 freeze is deliberately conservative; owner decision).

## 11. Budget

Retirements ~1.05k (C1-C20's pattern bodies, matchers, helper
families, union compositions, javadoc blocks). Additions ~0.9-1.2k
code+test (Authority/FileExtracts lane rework ~150; C11/C12
derivation ~120; G-row guards ~150; index/lane cells ~450;
re-derived consumer cells net ~+100). Net ≈ +0.1k against the ~1.5k
ceiling — the 1a/1b hybrid already paid the wiring; this slice is
predominantly subtractive (the net-positive-delta gate's receipts ride
the RED/GREEN commit messages per hunk).

## 12. The shared surface (the #425 gate — binding report)

**Production files (20 primary + 9 guard-hunk-only):** PermitsAstIndex.java,
PermitsTypeDeclarations.java, SourceMetadataScannerFileExtracts.java,
SourceMetadataScannerTextLayer05.java, SourceMetadataScannerTextLayer06.java,
SourceMetadataScannerMalformedImportScanning.java (deleted),
MintArbitration.java, MintArbitrationImportGuards.java,
MintArbitrationSuppliers.java, WildcardBindingResolution.java,
WildcardBindingSuppliers.java, WildcardBindingUniverse.java (rung-head
guards only), FrameworkMainMethodScanning.java,
SourceMetadataScanner.java, SourceMetadataScannerState.java,
SourceMetadataScannerRepositoryLayer.java,
SourceMetadataScannerConfigurationLayer.java,
SourceMetadataScannerTextLayer09.java,
QualifiedCanonicalResolution.java (the G6 guard hunks at :123/:127),
SourceMetadataScannerTextLayer12.java (the G7 `canonicalImport` guard
at :58 AND the unparsed consult at :470), plus the G6 consumers' arm
heads (SourceMetadataScannerTextLayer14/16/21, SpiClauseResolution,
FrameworkLayer00, InheritedSuperclassResolution,
RegistrationCallSiteTextualScanning, JavacFrameworkQualifierTable,
AnnotationSurfaceWildcard — guard hunks only).

**Test homes (11):** PermitsAstIndexTest (+ the lane cells),
PermitsIndexCompactUnitTest, PermitsTypeDeclarationsTest (Authority
record constructions), ImportFactsLaneTest (new, if split),
WsQualifiedAnnotationNameTest (sanctioned import-family re-derivation),
ScannerExtractionCacheTest, FrameworkEntrypointFactsTest (the guard
family), WildcardBindingSkeletonTest, SpringDataDelegationLadderTest,
DeclaredCandidateLiteralDollarTest, MintArbitrationImportGuardsTerritoryTest
(the last three: preservation pins, zero-edit expected; the
SkeletonTest and EntrypointFacts homes carry sanctioned-edit classes
per §7.4/§7.5/§7.8).

The seams that stay signature-stable for #425: `importFacts(file)`,
`importSentinelPresent(file)`, `importFactsUnreliable(file)` (new),
`importFactsForEscapeView(file)` (new, §4.7 — internal to the escape
guard), `importedNames()`, `onDemandImportPackages()`, `hasOnDemandImport`,
`unparsedImportMentions`, `staticImportShadowsSimpleName` (+ the value
lane), `wellFormedSingleStaticPrefixes`, `malformedStaticImportReasons`,
`malformedSingleTypeImportReasons`, `singleTypeImportFqns`,
`staticOnDemandSupplierReasons`, `importsCdiProducer`,
`wildcardCdiImporter`, `explicitCdiProducerImport`,
`singleStaticImportNamesString`, the forName/proxy gate methods,
`queryPackageImported` (its `masked` parameter goes DEAD under
facts-only — a signature note for #425, removed or kept per PMD),
`resolvableOnDependencyClasspath`. **The ImportFact record does NOT
change shape** — §4.4's derivation reads the slice via the record's
existing (staticImport, onDemand, errorSentinel, start, end) fields
plus the source string; the §4.8 extension changes `importFact`'s
boundary LOGIC only. No in-tree compile ripple for #425 or the test
constructions (`PermitsAstIndexTest` :46-53 hand-built facts stay
valid verbatim).

The conflict files with #425's plan phase (both slices' hunks, different
arms): MintArbitration.java, SourceMetadataScannerTextLayer12.java
(mine: the G7 `canonicalImport` guard at :58 AND the unparsed consult
at :470; theirs: decline→consult conversions), QualifiedCanonicalResolution.java
(mine: the G6 guard hunks at :123/:127; theirs: decline→consult
conversions), SourceMetadataScannerRepositoryLayer.java,
SourceMetadataScannerTextLayer09.java, WildcardBindingUniverse.java.
Sequencing (re-cut 2026-12-30: PR #457 closed unmerged; the re-cut
consult re-derives against THIS slice's facts): this slice lands
first, rebasing onto current main and re-deriving the census cites
and G-row placements at RED_01 against the then-current head.
