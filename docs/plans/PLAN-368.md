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
- The 44 methods of `WildcardSameCompilationUnitExtendsTest` are the
  behavioral contract: a migration that flips a pinned cell's verdict is
  either a fix with a receipt or a regression. Every cell re-probed under the
  parsed facts; every flip receipted.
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
| Modifier-prefix reads | `permitsEntryCarriesRequiredModifier`, `declarationPrefix`, `commentStrippedPrefix`, `superclassIsSealed`, `extendingDeclarationHasSealedModifier`, `extendingDeclarationIsNonSealed` |
| Permits boundary classification | `positionalPermitsIndex`, `malformedPermitsIndex`, `malformedPermitsFollower`, `permitsClauseFollows`, `permitsListAdmits`, `permitsEntryMatches` |
| Sibling clause reads | `siblingNamingKind`, `classSiblingNaming`, `interfaceSiblingNaming`, `siblingClauseKindsClean`, `inferredPermitsAdmit`, `everyNamingSiblingAdmits`, `explicitPermitsCoverSiblings` |
| Header slicing/depth | `implementsNamesOf`, `headerAtDeclaration`, `topLevelKeywordIndex`, `HeaderDepths`, `typeSlicesOf`, `inTypeNameSlice` |
| Render matching | `qualifiedSupertypeIdentity`, `dottedFormOf`, `resolveDotted` |
| Text layer | `SourceMetadataScannerTextLayer08.extractTypeDeclarations` + the `TYPE_DECLARATION` pattern; `SourceMetadataScannerState.TYPE_DECLARATION` state; `typeKindOfDeclaration` |

Cross-file consumers touched by the census (compile-dependency closure must
be re-traced before implementation): `SpiClauseResolution`,
`InheritedSuperclassResolution`, `WildcardBindingSuppliers`,
`SourceMetadataScannerConfigurationLayer/FileExtracts/FragmentLayer/FrameworkLayer00/01`,
`TextLayer12/15/22` (each matches at least one census symbol by name — the
implementation-phase re-trace distinguishes the permits-family riders from
unrelated same-name matches).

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
   as ZERO-LENGTH `IDENTIFIER` entries with parse errors — maps onto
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

- **Per compilation unit**: parse-error count (and, if needed for decline
  fidelity, the error positions); a `compactUnit` marker when the JDK-25
  implicit-class shape is seen.
- **Per class-like tree** (`CLASS`/`INTERFACE`/`ENUM`/`RECORD`/
  `ANNOTATION_TYPE`): simple name, modifiers flags (`sealed`, `non-sealed`,
  `final`, `abstract`, visibility), kind, extends clause (tree kind +
  rendered spelling), implements/permits lists, each entry as
  `{SIMPLE|QUALIFIED, rendered spelling, dotted form, start/end span}`,
  nesting path (top-level / member-of-<owner> / local-in-<method>) — the
  canonical-name discipline `inferredPermitsAdmit` needs.
- **Permits entries**: empty identifiers and entries with parse errors are
  flagged malformed — the structural equivalent of `malformedPermitsIndex`.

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

1. **Index infrastructure** — the parse-only wrapper (mirroring
   `AdvisoryJavacPartitioner`'s parse-only loop), per-unit/unit-error/per-tree
   facts, JDK strategy per §8 R1. No behavior change yet (index built,
   shadow-read, asserted against the text layer's answers).
2. **Kind/name migration** — `extractTypeDeclarations`/`TYPE_DECLARATION`
   feeding `typeKindOfDeclaration` and the universe's kind readers; the
   text-layer state slot updated. Shadow-parity receipts before the swap.
3. **Sealed-modifier/permits-boundary migration** — the
   `positionalPermitsIndex`/`malformedPermitsIndex`/`permitsClauseFollows`/
   `permitsListAdmits`/modifier-prefix family reads the index. Malformed
   semantics = empty-identifier/parse-error flags.
4. **Sibling machinery migration** — `siblingNamingKind`/naming readers/
   `siblingClauseKindsClean`/`inferredPermitsAdmit` ride the index's
   nesting path and clause facts.
5. **Qualified-identity/render migration** —
   `qualifiedSupertypeIdentity`/`dottedFormOf`/matched-token readers use the
   index's `{SIMPLE|QUALIFIED, spelling, dotted form}` entries; closes T-4
   and the member-shadow render pair.
6. **Cell re-probe + residual register** — every pinned cell re-probed under
   parsed facts; flips receipted; #264 residual register updated with the
   closures (T-4 family, unbalanced-paren mask decline, token-local
   `non - sealed`, explicit-permits literal-`$`, member-shadow render pair)
   and the NEW unicode-escaped-keyword coverage.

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
  local-class non-canonical inference declines.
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

## 8. Open rulings needed from the owner

- **R1 — JDK strategy for the in-process parse.** The adapter-test lane runs
  under JDK 17, where compact units are `ERRONEOUS` (probe fact 4). Options:
  (a) parse under the lane JVM; compact-unit shapes ride the existing
  java25-lane discipline (a second index pass under the pinned JDK 25,
  mirroring the coverage lane's two-invocation design); (b) parse everything
  under a pinned JDK 25 in-process (release 25 accepts all earlier syntax —
  but that puts a JDK-25 dependency on the 17 lane). Recommendation: (a).
- **R2 — sequencing vs #363.** The issue says the migration lands AFTER #363
  merges. #363 has no PR yet. This plan's pre-implementation phases are
  complete; implementation is parked until the owner confirms (wait for
  #363's merge and rebase, or reorder).
- **R3 — parse-error units.** The text layer produces answers for files
  javac cannot parse (unbalanced parens: mask decline). Options: (a) preserve
  the current declines exactly (decline-direction, no new diagnostics);
  (b) fail-closed with a diagnostic — but diagnostics are SCAN-GLOBAL (a
  certainty downgrade for the whole scan, not one file). Recommendation: (a)
  for this migration; (b) only as a separate owner-ruled change.
- **R4 — retained textual sites.** If any census site proves cheaper to keep
  textual (e.g. `commentStrippedPrefix` where the tree already answers), the
  per-site owner receipt the ruling requires will be requested explicitly
  rather than assumed.

## 9. Sequencing

Pre-implementation (this document, the probe receipts, the adversarial plan
review) — done now, no conflict with #363. Implementation phases start only
after R2 is ruled; if "after #363", the branch rebases onto the post-#363
main and the census/compile-dependency closure (§2) is re-verified against
the merged tree before item 1.
