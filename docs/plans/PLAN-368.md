# PLAN-368 — javac-parse migration of the permits-family regex sites

Issue: [#368](https://github.com/project-lightpath/java-analysis-adapter/issues/368)
(under #264). Branch `368-javac-parse-migration`, cut from `origin/main` at
`ec4ddca7`. Status: PRE-IMPLEMENTATION — preflight, census, and feasibility
probes complete; implementation gated on the sequencing ruling (§9).

## 0. Governing rules

- The owner's 2026-12-18 parser-selection ruling (AGENTS.md "Parser
  selection") is binding: syntax facts come from `JavacTask.parse()` trees,
  parse-ONLY (never `task.analyze()`); any retained regex for Java syntax
  needs a per-site owner receipt. Import-line matching stays textual.
- PARSE vs COMPILE (the ruling's distinction): PARSE is robust and
  compile-insensitive — the right mechanism for this family (gates and
  admission decisions). The mint channel is untouched.
- The pinned cells of `WildcardSameCompilationUnitExtendsTest` are the
  behavioral contract: a migration that flips a pinned cell's verdict is
  either a fix with a receipt or a regression. Every cell re-probed under the
  parsed facts; every flip receipted. (Post-#363 rebase re-verification,
  2026-12-21: the file grew 5,042 to 6,222 lines and pinned **50** `@Test`
  cells - 44 at the `ec4ddca7` cut plus 6 added by PR #369's items;
  the item-2 kind/name migration grew the contract to **51** (the
  receipted count every items-3-6 gate ran against - the fresh-eyes
  Minor 6 reconciliation).
- Diagnostics are scan-global (AGENTS.md): a diagnostic added for
  unparseable files downgrades certainty for the WHOLE scan. Parse-error
  handling must preserve the current decline semantics without adding new
  scan-global diagnostics unless the owner rules otherwise (§8 R3).

## 1. Pre-flight receipts (done)

- Worktree `368-javac-parse-migration` at `ec4ddca7` (= origin/main); session
  linked to #368.
- No open PR for #363 yet (PR-2, parallel worktree
  `363-pr3-lexical-residuals`); the issue's own sequencing section says the
  migration is a standalone follow-up AFTER #363 merges — see §9.
- Parse-only precedent already in-tree: `AdvisoryJavacPartitioner` (parse
  loop with no `analyze()`). Pinned JDKs present in the bootstrap cache:
  `jdk-17.0.21.1+2`, `jdk-25.0.5.1+2`.

## 2. Site census (verified against `ec4ddca7`)

All sites named in the issue body exist in
`src/main/java/com/projectlightpath/analysis/java/WildcardBindingUniverse.java`
(3,916 lines; symbol-level census via Serena — the class carries every
listed member plus the `HeaderDepths`/`TypeSlices`/`ExtendsClause` helpers
and the `SiblingNaming` enum):

| Family | Sites |
|---|---|
| Clause keyword/name slicing | `entrySupertypeNamesHeader`, `supertypeClauseKeyword`, `namesInClause(Tokens\|Any\|Spelling)`, `clauseSpanNamesSpelling`, `clauseEnd`, `typeClauseSpan` |
| Matched-token extraction | `matchedClauseToken`, `entryMatchedClauseToken` |
| Modifier-prefix reads | `permitsEntryCarriesRequiredModifier`, `declarationPrefix`, `commentStrippedPrefix`, `superclassIsSealed`, `superclassIsFinal`, `extendingDeclarationHasSealedModifier`, `extendingDeclarationIsNonSealed` |
| Permits boundary classification | `positionalPermitsIndex`, `malformedPermitsIndex`, `malformedPermitsFollower`, `permitsClauseFollows`, `permitsListAdmits`, `permitsEntryMatches` |
| Sibling clause reads | `siblingNamingKind`, `classSiblingNaming`, `interfaceSiblingNaming`, `siblingClauseKindsClean`, `inferredPermitsAdmit`, `everyNamingSiblingAdmits`, `explicitPermitsCoverSiblings`, `siblingResolvesTo`, `occurrenceHasSealedSuperinterface`, `enclosingRendersOf` |
| Header slicing/depth | `implementsNamesOf`, `headerAtDeclaration`, `topLevelKeywordIndex`, `HeaderDepths`, `typeSlicesOf`, `inTypeNameSlice`, `extendsClauseOf` |
| Render matching / dotted identity | `qualifiedSupertypeIdentity`, `dottedFormOf`, `resolveDotted`, `permitsEntryIdentity`, `entryMatchesCandidate`, `permitsEntryValidatedIdentity`, `permitsEntryExtendsSealedDeclaration`, `uniqueRenderDeclaration`, `dropPackagePrefix` |
| Text layer | `SourceMetadataScannerTextLayer08.extractTypeDeclarations` + the `TYPE_DECLARATION` pattern; `SourceMetadataScannerState.TYPE_DECLARATION` state; `typeKindOfDeclaration` |

In-file census completion (adversarial review round 1, finding 1): the
render-matching and sibling rows above add `extendsClauseOf` (own clause
slicing via `topLevelKeywordIndex`/`clauseEnd`), `permitsEntryIdentity`
(own `$`/`.` substring arithmetic), `entryMatchesCandidate` (own
`entry.equals(dotted)`/`"$"` joins), `permitsEntryValidatedIdentity`,
`permitsEntryExtendsSealedDeclaration`, `enclosingRendersOf`,
`dropPackagePrefix`, `siblingResolvesTo`, `occurrenceHasSealedSuperinterface`.
`SourceMetadataScanner.typeNames`/`typeContaining` feed the family (the
extends-clause reader and sibling walks) and get an explicit disposition in
item 1: the index provides the type lists natively and the textual feeds are
either migrated or per-site receipted (R4). Ownership contracts are cut by
METHOD NAME (the #280 lesson), so every name above is in the contract.

Cross-file SAME-PATTERN siblings (verified by line, adversarial review
round 1, finding 2) — CORRECTED at item 3 (2026-12-22): the ten listed
sites (`SourceMetadataScannerConfigurationLayer.java:81`,
`FragmentLayer.java:161`, `FrameworkLayer00.java:296`,
`FrameworkLayer01.java:31,79`, `TextLayer09.java:164-166`,
`TextLayer10.java:24-35`, `TextLayer12.java:445-450`,
`TextLayer22.java:118-124`, `InheritedSuperclassResolution.java:98-102`,
`SpiClauseResolution.java:86-88`) use `SourceMetadataScanner`'s OWN legacy
two-arg `topLevelKeywordIndex`/`keywordIndexAfter` copies — NONE consume
the census family. They remain under R4 as same-pattern regex sites (the
ruling's jurisdiction: migrate to the index or per-site receipt), but they
are NOT consumers of the census members and cannot diverge from them. The
GENUINE cross-file consumer of the census family is
`WildcardBindingSuppliers` — verified by grep (lines 199-204, 213, 261-277,
1238-1278): it calls `WildcardBindingUniverse.headerAtDeclaration`,
`topLevelKeywordIndex`, and `clauseEnd` directly, so its call sites join
the item-3/5 migration surface. (Round 1's "prose-only false consumer"
disposition was wrong — the prose match at line 1069 exists, but so do the
real calls; the correction is receipted here rather than left standing.)
`CompactSourceFileDetection` (`.java:55`) already discusses
`permits`/`yield` as valid names in compact files and overlaps the proposed
`compactUnit` marker: item 1 states whether the index absorbs or coexists
with it before any behavior swap.

Post-#363 rebase re-verification (2026-12-21, post-`b86ff653` tree): the
rebase onto main `641c5dd3` was clean (docs-only branch). Every census name
above still exists in `WildcardBindingUniverse` (now 4,200 lines). PR #369
ADDED same-family members, folded into the rows above:
`superclassIsFinal` (modifier-prefix), `uniqueRenderDeclaration` (render
matching), and an `isCompactUnit` member now inside `WildcardBindingUniverse`
itself (the compact-unit disposition in §2 now has an in-file counterpart to
reconcile). Boundary noted, out of permits scope: the walk/lexical additions
`switchGroupScopeEnd`, `isSwitchLabelAt`, `blockLocalShadowsOccurrence` are
#363's items 10-13 machinery — NOT census sites, but item 1's shadow-parity
pass must not regress them (they consume the same text-layer state slot).

## 3. Feasibility probe receipts (parse-only, both pinned JDKs)

Scratch probe (ephemeral, outside the tree): `JavacTask.parse()` over
in-memory units, `--release 17` under Temurin 17.0.21.1+2 and `--release 25`
under Temurin 25.0.5.1+2. Never `analyze()`. Results retained in Engram
(query: "issue-368 feasibility probes"); load-bearing facts:

1. **Malformed record headers** (`record R(,) {}`, `record R(int x,) {}`):
   a RECORD `ClassTree` is still produced with recoverable structure; parse
   errors are counted per unit. Feasible.
2. **Literal-`$` names**: `permits` yields `IDENTIFIER:A$B`,
   `IDENTIFIER:C$D$E` natively — closes the explicit-permits literal-`$`
   over-decline (registered by PR-1 round 7).
3. **Qualified clause names**: `MEMBER_SELECT:p.A`, `q.B` with exact source
   spans; simple names stay `IDENTIFIER` — closes the qualified-spelling T-4
   abstain family (javac resolves the spelling natively; the dotted form is
   the rendered source text).
4. **Compact units**: under `--release 25` an implicit `final` class named
   after the file wraps the members; sealed/non-sealed members ride it as
   member trees. Under `--release 17` the same sources are `ERRONEOUS` —
   compact shapes REQUIRE the JDK-25 lane (the java25 lane already pins it).
5. **Malformed permits** (`permits {}`, `permits ;`, `A,,B`, `A B`): recovered
   as ZERO-LENGTH `IDENTIFIER` entries with parse errors (recovery may also
   emit `ErroneousTree`s — item 1's shadow-parity assertions pin the exact
   recovery shape before any behavior swap) — maps onto
   `malformedPermitsIndex` semantics (an empty identifier IS the malformed
   signal); `A B` collapses to one entry plus an error.
6. **`non - sealed` spaced / comment-split forms**: `ERRONEOUS` decls — javac
   requires the exact `non-sealed` token. The token-local `non - sealed`
   residual becomes a PRINCIPLED fail-closed: the source is genuinely not a
   non-sealed declaration per JLS tokenization.
7. **Unicode-escaped keywords** (`\u0073ealed`): parses with
   `flags=[sealed]` — NEW coverage the text layer structurally cannot see
   (JLS 3.3 escape translation happens before tokenization).
8. **Unbalanced-paren headers** (`class U extends B) {}`): the tree still
   carries `extends=B` with one parse error — facts survive; the error flag
   drives the decline instead of the mask.
9. **Interface supertypes**: `ClassTree.getExtendsClause()` is `null` for
   interfaces; ALL interface supertypes live in `getImplementsClause()` — a
   migration fact the current `supertypeClauseKeyword` encodes textually and
   the index must encode structurally.
10. Both JDKs behavior-identical on every non-compact case.

## 4. Design: the parse-only `PermitsAstIndex`

One parse-only pass per source file (the family's single new source of
syntax facts), producing an index consumed by `WildcardBindingUniverse`:

- **Per compilation unit**: parse-error count and ERROR POSITIONS (see the
  attribution rule below); a `compactUnit` marker when the JDK-25
  implicit-class shape is seen.
- **Per class-like tree** (`CLASS`/`INTERFACE`/`ENUM`/`RECORD`/
  `ANNOTATION_TYPE`): simple name, modifiers flags (`sealed`, `non-sealed`,
  `final`, `abstract`, visibility), kind, extends clause (tree kind +
  rendered spelling), implements/permits lists, each entry as
  `{SIMPLE|QUALIFIED, rendered spelling, dotted form, start/end span}`,
  nesting path (top-level / member-of-<owner> / local-in-<method>) — the
  canonical-name discipline `inferredPermitsAdmit` needs.
- **Permits entries and the error-attribution rule** (adversarial review
  rounds 1-2): `JavacTask.parse()` errors are per-UNIT, but the current
  `malformedPermitsIndex`/`malformedPermitsFollower` are entry-LOCAL
  predicates. The rule generalizes over ALL header clauses (round-2 finding
  1 — the unbalanced-paren closure needs it on the EXTENDS clause, where no
  permits span exists): a clause read (extends/implements/permits) is
  MALFORMED iff it contains an empty-identifier/`ErroneousTree` entry OR a
  parse-error position falls INSIDE THAT CLAUSE's span, where "clause span"
  is the HEADER WINDOW (declaration start to clause end, matching the
  current `clauseEnd` discipline) — NOT the `SourcePositions` tree extent.
  Round-3 probe receipt (PosProbe, both pinned JDKs, identical): for
  `class U extends B) {}` javac reports `{' expected` at position 17; the
  extends tree extent is `[16..17]` (the error sits exactly AT the
  boundary), while the header window `[0..19)` contains it — the
  tree-extent definition would NOT decline (the round-3 contradiction), the
  window definition does. §6's span arithmetic keeps `SourcePositions` for
  slicing; the ATTRIBUTION span is the header window.
  A parse error elsewhere in the unit (an
  unrelated broken member) must NOT poison any
  clause read it does not overlap — preserving the current local semantics.
  A unit whose parse
  yields no usable trees at all keeps the R3 text-layer declines.

Consumption discipline:

- `WildcardBindingUniverse` helpers become thin readers over the index; the
  VERDICT SEMANTICS and every pinned verdict stay (the helpers' javadoc
  receipts — r7-2/r7-3, r11-2, r13-a/c, r16-3, R351-1, R351-6 — are the
  semantics of record, not the text mechanism).
- `TextLayer08.extractTypeDeclarations` and the `TYPE_DECLARATION` pattern:
  the index becomes the kind/name source for the permits-family readers. Any
  retained textual extraction needs a per-site owner receipt (§8 R4).
- The mint channel is untouched (PARSE, not COMPILE).

## 5. Item decomposition (PR-sliceable; the plan's own numbering is the split)

1. **Index infrastructure** — DONE (2026-12-21). The parse-only
   `PermitsAstIndex` landed (RED `d1ffdcc2` 17 cells → GREEN `37e134dd` →
   lint fix `f763aed2` → shadow-parity `42912742`, 21 cells total).
   Gate receipts: `make adapter-test` BUILD SUCCESS (full suite, zero
   failures, 08:37 under machine load; earlier post-GREEN run 06:07);
   `make java-lint` PASS (no findings outside the reviewed baseline),
   both under pinned Temurin 17.0.21.1+2. No behavior change: nothing
   consumes the index yet.
2. **Kind/name migration** — DONE (2026-12-22). `PermitsTypeDeclarations`
   is the typeDeclarations memo slot's kind/name authority: the parse-only
   index list is authoritative iff the parse produced usable trees (R3
   fallback otherwise), the file is not an implicitly-declared compact
   unit (R1), and every regex `(kind,name,start,end)` tuple is covered
   (fail-closed: unbalanced sources keep the text layer whole-file).
   Position convention probe-receipted: start = kind-keyword position
   (`skipWhitespace(masked, modifiersEnd)`, NOPOS when bare), end =
   `treeEnd-1`; ANNOTATION_TYPE maps to "interface" (the
   `\binterface`-inside-`@interface` regex parity). The TextLayer15
   same-pattern sibling (appendEnumConstantBodyRanges) rides the same
   slot via the two-arg `extractAnonymousTypes`. Commit chain: RED
   `002748f1` (11 cells) → GREEN `28f2b756` (125/125 focused, zero
   pinned-cell flips) → RED `918210ca` + GREEN `42b66429` (the gate-found
   defect: on a 25+ JVM javac synthesizes an implicit wrapper named after
   the in-memory unit URI — `mem:///PermitsAstIndex.java` → phantom
   `class PermitsAstIndex` with a real extent under jvm 27, polluting the
   chain rendering; fixed by the structural kind-spelling filter, JLS 3.3
   escape-folded, plus the gates-script JDK pin — the unpinned homebrew-27
   default was the failing lane's runtime). ITEM-6 BOUNDARY: the java25-lane
   compact-unit pass must name the parse unit after the FILE and revisit
   the wrapper filter there. Gate receipts: full-lane `make adapter-test`
   BUILD SUCCESS 05:55 (exit 0) and `make java-lint` PASS, both under
   pinned Temurin 17.0.21.1+2; the failing pre-fix runs are the
   deterministic j11e repro receipts.
3. **Sealed-modifier/permits-boundary migration** — DONE (2026-12-22).
   The facts-first permits gate in `WildcardBindingUniverse`:
   `parsedFactsAt(file, start)` is the Authority lookup seam (NULL = the
   R3 fallback signal); `sealedPermitsOccurrence` splits into
   `indexOwnedPermitsOccurrence` (structural: malformed decline =
   empty-identifier/ErroneousTree permits entries OR a parse error
   inside the header window, the §4 attribution rule; clause presence
   and entry lists from the parsed permits; modifier reads from the
   ModifiersTree flags) and `textualPermitsOccurrence` (the unchanged
   pre-#368 arm). The six modifier readers
   (`superclassIsSealed`/`superclassIsFinal` — signature `(file,
   start)` — `extendingDeclarationHasSealedModifier`/
   `IsNonSealed`, `permitsEntryCarriesRequiredModifier`) read facts
   first; `permitsListAdmits`/`explicitPermitsCoverSiblings` take the
   pre-extracted entry list. CLOSED residuals (#264 register): the
   token-local `non - sealed` over-acceptance (the tree carries no
   flag — principled fail-closed on javac-rejected source) and the
   unbalanced-paren decline. NEW coverage: unicode-escaped
   `\u0073ealed`/`\u0066inal` modifiers (JLS 3.3). Commit chain: RED
   `aa2eb441` (Authority plumbing) → GREEN `2a64a1c4` → RED `8e9b93e4`
   (5 boundary cells, 4 discriminating with the pre-swap verdicts
   quoted) → GREEN `35eee645` (zero flips in 539/539 incl. the 51-cell
   pinned contract and the release-21 Quarkus arm) → REFACTOR +
   baseline `41e0567f` (the PMD-forced split; the two WBU class-level
   lint baseline entries re-derived at WMC/CC=608 — the fingerprint
   harness lesson: the gate's collectPmd relativizes pmd.xml's
   absolute paths against the worktree root). Gate receipts: full-lane
   `make adapter-test` exit 0 (05:40 final shape; the pre-extraction
   run also exit 0), `make java-lint` PASS 0 new / 0 resolved, both
   under pinned Temurin 17.0.21.1+2. The retained textual arms
   (positionalPermitsIndex/malformedPermitsIndex/permitsClauseFollows)
   are the R3 fallback, receipted here — they serve exactly the files
   the index does not own.
4. **Sibling machinery migration** — `siblingNamingKind`/naming readers/
   `siblingClauseKindsClean`/`inferredPermitsAdmit` ride the index's
   nesting path and clause facts. DONE (2026-12-22): the facts-first
   sibling sweep — `siblingNamingKind` reads the parsed clean-name
   entries through `namingOfEntries` -> `interfaceNamingOfEntries`/
   `classNamingOfEntries` (the R351-F5 pairing semantics of record);
   `everyNamingSiblingAdmits` and
   `extendingDeclarationIsLocallyEnclosed` read the parsed
   `locallyEnclosed` fact (anonymous containment stays textual —
   javac records anonymous classes as name-empty trees the index
   skips); `siblingClauseKindsClean` iterates the clean
   implement-entry spellings. `PermitsAstIndex` gained the
   `SupertypeEntry` shape (clean name by TREE DESCENT: type-use
   annotations and generic arguments stripped structurally, qualified
   spellings rebuilt from the member-select parts — a qualifier
   annotation renders into the MemberSelect slice, the Item4Probe
   receipt — unicode-escaped names folded per JLS 3.3) and the
   `locallyEnclosed` fact. LOAD-BEARING FACTS: (a) interface
   supertypes ride `getImplementsClause()` (feasibility probe 3.9,
   re-probed at item 4 via NamingProbe) — the interface sibling's
   extends naming and every kind-paired kind-gate clause read the
   implements entries; (b) the illegal interface-implements shape
   recovers with NO entries and headerErrors=1, so the naming
   carries the section-4 error-attribution rule generalized to the
   sibling side (a parse error inside the sibling's own header
   window rejects the sweep). NEW COVERAGE: type-use-annotated
   supertype entries (the text tokenizer keeps the whole
   `@Deprecated Base` slice and never sees the name),
   unicode-escaped supertype names. Commit chain: RED `3d243e99`
   (7 cells, 5 discriminating with the pre-swap SHADOWED verdicts
   quoted) -> GREEN `fd2eb4a0` (focused 107/107 incl. the 51-cell
   pinned contract ZERO-FLIP; the mid-implementation flip of
   `permitsSubinterfaceEntriesCarryTheModifier` arm (2) was fact
   (a) — bisected to the naming branch, NamingProbe receipt). Gate
   receipts: full-lane `make adapter-test` exit 0 (06:59, zero
   failures across the default/large-archive/sootup executions);
   `make java-lint` PASS after the class-level baseline
   re-derivation (WBU GodClass/total-CC re-derived at WMC/CC=639,
   PermitsAstIndex GodClass added at WMC=63 with the
   degenerate-TCC all-static rationale; fingerprints computed
   through the validator's own canonical-JSON path, the Fp368
   harness recipe), both under pinned Temurin 17.0.21.1+2.
 5. **Qualified-identity/render migration** — DONE (2026-12-22), core:
    `permitsEntryValidatedIdentity` reads the kind-paired entries (with
    the 3.9 representation fact and the section-4 candidate-side
    error-attribution decline); `permitsEntryIdentity`/
    `qualifiedSupertypeIdentity` gate through the parsed `locallyEnclosed`
    fact; `dottedFormOf` reads the new parsed `dottedName` fact;
    `matchedClauseToken` reads the kind-paired entries; and the WALK ENTRY
    (`levelInheritedVerdict`) + the enclosing consult
    (`enclosingInheritedScopeType`) parse the occurrence's extends clause
    through `extendsClauseOfDeclaration`/`extendsClauseOfFacts` — the
    empirical finding: the annotated/unicode candidate cells abstained
    BEFORE the permits gate (the occurrence-side extends read choked on
    the token), so the walk edge joined the surface. CLOSED: the T-4
    qualified-spelling family (`permits demo.Usage` was UNPROVABLE
    pre-swap — the section-6 qualified-admit flip), the candidate-side
    over-decline family (annotated/unicode candidate clauses), the
    member-shadow render pair re-probe. Boundary receipt: the countInside
    attribution is INCLUSIVE of the window end (`class G extends Base< {`
    reports its recovery error exactly AT the body-opening brace — an
    error there is always a header-termination failure). Commit chain:
    RED `2860dee5` (4 cells, 3 discriminating) → GREEN `6dcf61d9` →
    REFACTOR + baseline `d62181a4` (the PMD-forced
    `extendsClauseOfDeclaration` extraction — the method-level finding
    fixed by the extraction, the CC=17 row restored; WBU re-derived at
    WMC/CC=677, PermitsAstIndex GodClass at WMC=66). Gate receipts:
    full-lane `make adapter-test` exit 0 (04:55 on the final tree; the
    pre-refactor tree also exit 0), `make java-lint` PASS 0 new / 0
    resolved, both under pinned Temurin 17.0.21.1+2; focused 111/111 +
    FrameworkEntrypointFactsTest 457/457 zero-flip. RULED (owner, 2026-12-22): the two `WildcardBindingSuppliers`
    census-consumer blocks (lines 199-269, 1238-1278) are DEFERRED
    with the explicit R4 per-site owner receipt — see §8 R4. The `{SIMPLE|QUALIFIED, spelling,
    dotted form}` entry vision is carried by `SupertypeEntry`.
 6. **Cell re-probe + residual register + the java25-lane
    compact-unit pass** — DONE (2026-12-22). The cell re-probe: every
    pinned cell ran under the parsed facts at every item gate — the
    51-cell contract ZERO-FLIP (items 4 and 5 focused receipts,
    111/111 runs) plus FrameworkEntrypointFactsTest 457/457
    (incl. the release-21 Quarkus arm) and the full-lane exit-0 runs;
    NO pinned verdict flipped across the migration — every closure
    was a discriminating NEW cell, receipted. The #264 residual
    register closures (receipted in the item commits and the #368
    chain): the T-4 qualified-spelling family, the unbalanced-paren
    mask decline, the token-local `non - sealed`, the
    explicit-permits literal-`$` (item 1-3 receipts), the
    member-shadow render pair re-probe (item 5), and the NEW
    unicode-escaped-keyword and type-use-annotation coverage. The
    compact-unit pass (R1): the parse unit is named after the FILE
    (PermitsAstIndex.parse(source, unitName); the authority threads
    it from SourceMetadataScannerFileExtracts) — the PHANTOM-WRAPPER
    DEFECT closure (the item-2 j11e receipt: a 25+ JVM synthesizes
    the compact-unit implicit class named after the unit; probe
    receipts under pinned Temurin 25.0.5.1+2 — wrapper `[CLASS,
    file-named, final, TOP_LEVEL, NOPOS extent]`, members as MEMBER
    trees with their permits facts; the `unit PermitsAstIndex` probe
    arm is the pre-fix RED evidence). The new `@Tag("java25")`
    PermitsIndexCompactUnitTest (3 cells: the file-named wrapper +
    member permits facts, the R1 text-layer routing pin, the
    unit-name end-to-end discipline) is wired into `make java25-e2e`
    and PASSED under the pinned Temurin 25 (lane receipt: 17/17
    exit 0 — Java25EndToEndTest 7, Java25ResolverAccuracyTest 7,
    PermitsIndexCompactUnitTest 3). PENDING OWNER RULING (item 5):
    the two `WildcardBindingSuppliers` census-consumer blocks.
Each item: RED/GREEN/REFACTOR/EVIDENCE receipts; `make adapter-test` +
`make java-lint` after every item; `make adapter-coverage` before push.

## 6. Test matrix

- Contract: the 44 `WildcardSameCompilationUnitExtendsTest` methods run
  unchanged (zero sanctioned flips expected in items 1-4; any flip = fix with
  receipt or regression).
- New cells (derived from the probe receipts, not from examples): qualified
  permits admit (previously abstain — the T-4 closure flip, receipted);
  explicit-permits literal-`$` admit (the over-decline closure flip,
  receipted); unicode-escaped `sealed`/`permits` keywords; comment-separated
  and comment-split `non - sealed` (principled decline); malformed permits
  shapes (`permits {}`, `permits ;`, `A,,B`, `A B`, `permits {`);
  unbalanced-paren header; compact-unit permits under the JDK-25 lane;
  annotated-permits malformed; interface-extends-multi supertype reads;
  local-class non-canonical inference declines. The compact-unit permits
  cell is TAGGED into the java25-tests execution (the #206 lane
  discipline, round-2 finding 3): un-tagged, the JDK-17 default lane runs
  it against `ERRONEOUS` trees (probe fact 4) and fails `make adapter-test`.
- Equivalence-class probes (adversarial review round 1, finding 4 — the
  javac-first ruling's own named failure modes; each a NEW cell):
  header annotations containing `permits` (`@Mark(permits = 1)` —
  `positionalPermitsIndex`'s round-9 raison d'être must not regress);
  type-parameter bounds (`class A<T extends B> extends C permits …` —
  generic bounds are the failure mode the ruling names);
  generic record headers (`record Box<T extends …>(…)` — AGENTS names them;
  the existing probe cell covers only malformed ones);
  kind matrix beyond class/interface: `sealed enum` and
  `sealed @interface` (ANNOTATION_TYPE) are error-typed in javac — the
  index records the kind and the verdict is pinned explicitly, not implied;
  unrelated parse error elsewhere in the unit (the error-attribution rule:
  a broken member must NOT decline the permits reads — §4).
- Pairwise interactions (AGENTS "Interaction tests"): comment × qualified
  names; unicode-escape × literal-`$`; compact-unit × sealed members;
  malformed-permits × sibling inference.
- Boundary probes (AGENTS "Boundary conditions"): every span/index
  arithmetic probed empirically (empty component, single char,
  prefix/suffix overlap, exact-boundary lengths) — spans from
  `SourcePositions` still feed slice logic.

## 7. Residual closures on #264

Named probes per closure (run, not inspected): T-4 qualified-spelling family
(§6 qualified-admit cells), unbalanced-paren mask decline (§6 unbalanced-paren
cell — decline now rides the parse-error flag), token-local `non - sealed`
(§6 comment-split cells), explicit-permits literal-`$` over-decline (§6
literal-`$` cell), member-shadow render pair (the index's dotted-form +
nesting-path facts; cell re-probe). NOT closed (documented, kept): the
parse-error-unit semantics question (§8 R3) and whatever §8 R1 rules out.

## 8. Owner rulings (jordigilh, 2026-12-20 — R1-R3 RULED; R4 STANDING POLICY)

- **R1 — JDK strategy: RULED (a).** Parse under the lane JVM (JDK 17);
  compact-unit shapes ride the existing java25-lane discipline (the index
  pass under the pinned JDK 25, mirroring the coverage lane's
  two-invocation design).
- **R2 — sequencing vs #363: RULED "wait".** Implementation starts only
  after #363 merges; the branch then rebases onto the post-#363 main and the
  census/compile-dependency closure (§2) is re-verified against the merged
  tree before item 1. Pre-implementation phases (this document, probe
  receipts, adversarial plan review) proceed now.
- **R3 — parse-error units: RULED "preserve declines".** Files javac cannot
  parse keep the current text-layer declines exactly; NO new scan-global
  diagnostics in this migration (the fail-closed-with-diagnostic option is a
  separate owner-ruled change if ever wanted).
- **R4 — retained textual sites.** If any census site proves cheaper to keep
  textual, the per-site owner receipt the ruling requires will be requested
  explicitly rather than assumed. BROADENED (adversarial review round 1,
  finding 2): the receipt requirement extends to every cross-file
  same-pattern sibling in §2 (the ten verified permits-slicing sites) — each
  is migrated to the index or carries a per-site owner receipt; none is
  silently left textual.

  - **Per-site receipt — `WildcardBindingSuppliers` census-consumer
    blocks (lines 199-269 and 1238-1278), RULED DEFERRED (owner,
    2026-12-22):** the two blocks read a resolved prefix's
    single-extends-name header through `headerAtDeclaration` /
    `topLevelKeywordIndex` / `clauseEnd`. Justification: T-6 (PR #367,
    qualified-name resolution — the head qualification and the
    `$`-form discipline) restructures the exact surface these blocks
    consult; migrating them concurrently would collide with that
    in-flight rework. The migration pattern is already landed and
    mechanical (`extendsClauseOfFacts` + the interface representation
    fact + the uniform empty-slice rule). Re-verification trigger:
    #367's merge — the census for these two blocks is re-verified
    against the post-merge tree and the migration (or a refreshed
    receipt) follows there. The blocks are NOT edited.

## 9. Sequencing

Pre-implementation (this document, the probe receipts, the adversarial plan
review) — done now, no conflict with #363. Implementation is PARKED per the
R2 ruling: it starts only after #363 merges; the branch rebases onto the
post-#363 main and the census/compile-dependency closure (§2) is re-verified
against the merged tree before item 1.
