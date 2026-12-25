# PLAN-434 — The #367 split (umbrella)

Owner ruling 2026-12-25: #367 closed unmerged. Successors rebuild FRESH
OFF MAIN (the #300-#3 precedent — not sliced from the reference branch).
The reference branch (t6-qualified-name-resolution) and its audits are
the content map; commits are cherry-picked as content, not rebased.

## The binding rule

Every successor PR follows AGENTS.md's line-level economy section:
demand-traced lines, one-line receipts in code, ADHD comment style,
de-bloat as its own REFACTOR commit. A PR whose review delta exceeds
1/3 process-artifact lines stops and routes new findings to issues.

## The cut (with the follow-up issues baked in — they LAND here)

Every follow-up issue filed from #367 lands in the successor that owns
its code, implemented as part of that PR (not deferred again):

```
PR    Scope (production)                    Follow-up issues that LAND   Depends on
─────────────────────────────────────────────────────────────────────────────────────────
S1    Qualified-name resolution ladder:     #403 import-matchers          —
      Universe's resolution machinery       migration (ImportTree)
      (uniqueRenderDeclaration,             #405 prefix accessibility
      firstNameVerdict, tailWalk,           #406 E2 inherited-member
      facts-first/textual-fallback,         package-access check
      parsedFactsAt plumbing)               #413 head's own-superclass
                                           check (tailWalk owner check)
                                           The four #264-ledger residuals
                                           (PR #381 discussion 5022453498):
                                           single-type-import head check,
                                           matchedClauseToken dead-path
                                           revisit, interface-occurrence
                                           over-decline, JLS 6.5.2/6.4.1
                                           import/inherited-shadow/cross-file
                                           head resolution
                                           Tests: QNR matrix (77 cells,
                                           zero filler)
S2    Sealed/permits kind gates +           #383 PermitsAstIndex          S1
      supplier/binary consults              javac-parse seam migration
      (WildcardBindingSuppliers,            #399 wildcard-present flag
      modifier-gate family)                 #400 duplicate-supertype
                                           sibling shapes
                                           #404 permits-on-ordinary
                                           interface arm
                                           #407 binary-FOUND abstention
                                           preservation
                                           #408 archive-entry memoization
                                           #414 canonical kind check
                                           #415 one-segment binary probe
                                           Tests: rung Q17 matrix,
                                           same-CU extends
S3    Unicode-escape consult:               #401 structural-signature      S1
      consult + sentinel + JavaSource-      blindness (type-use heads,
      Text transforms (dead masker          literal-boundary,
      family already deleted)               chained-escape false decline)
                                           Tests: skeleton boundary
                                           cells + PermitsAstIndexTest
S4    Route/annotation surface:             #402 marker plumbing +        S2, S3
      FrameworkRoute*, AnnotationSurface-   probe specs (incl. the
      Wildcard, text layers                 accessibility pair, the
                                           qualified in-literal escape)
                                           #416 placeholder media values
                                           Tests: route surface matrices
S5    Capture-harness touches:              (none — untouched by the      —
      tools/capture (S6, ~200 lines)        #367 findings)
                                           Tests: six capture lanes
```

Sequencing rationale: S1 first (the substrate); S2 and S3 parallelize
after it; S4 needs both. Each issue's own charter text (the probe
specs, fixture demands, and fix shapes already receipted in the issue
bodies) is the successor plan's input — the expanding subagent reads
the issue, not just the umbrella line.

## What each successor seeds from

- The reference branch's audited files (post-de-bloat working tree,
  including the in-flight comment economy).
- The round-26/27 fixes: the sealed kind matrix (5048972771/2788
  family, 5052243161), the plan marker (5052243153), the fixture
  hygiene (5051057319), the assertion tightenings.
- The test cells verbatim (audited: zero removable).

## Thread disposition

Nothing is deferred. Verified-fixed threads carry with their code into
the owning successor; every deferral-receipted thread's issue closes
by IMPLEMENTATION in the successor named in the cut table (#383, #399,
#400, #401, #402, #403, #404-#408, #413-#416). When a successor
merges, its issues close with the PR hash as the receipt.

## Main baseline (the #368 chain reconciliation)

Current main (f33d3858) ALREADY CONTAINS the #381 merge (0b15126d):
the permits family, PermitsAstIndex/PermitsTypeDeclarations parse-only
facts, the 52-cell WildcardSameCompilationUnitExtendsTest. Successors
rebase over it natively — consumable, not conflicting. The R4 standing
receipt (the two Suppliers census blocks left TEXTUAL) is inherited
surface: S2 re-verifies and migrates or refreshes per its charter.

## The regex deprecation ledger (javac-first, per the AGENTS parser-selection ruling)

Every textual matcher that parses Java SYNTAX migrates to javac-parse
facts in the successor that owns it. Textual fallbacks retire when the
parse index owns the file; guards become degradation-only (DD-001).

```
Textual site                                    Replaced by                  Lands in
────────────────────────────────────────────────────────────────────────────────────────
Import matchers: onDemandImportedPackages,       ImportTree (probe           S1 (#403)
singleTypeImportFqns,                            receipts in the issue)
staticOnDemandSupplierReasons' possessive
regex (Suppliers:1710, Resolution:133/90)
The two Suppliers census blocks                  extendsClauseOfFacts +       S2 (#383)
(headerAtDeclaration/topLevelKeywordIndex/        the supertypes-ride-
clauseEnd — the R4 receipt)                       implementsClause fact
The modifier-boundary regex family (x7 in        parsedFactsAt coverage —     S2
Universe: 4094, 5099, 5138, 5258, 5291,           the textual fallbacks
5936, 5942)                                       die when the index owns
                                                  the file (extend ownership,
                                                  do not patch the regex)
The escaped-keyword blindspots (permits,     the parse index's            S2
escaped extends/implements spellings)             already-folded facts
Annotation-surface wrapper/occurrence            javac annotation trees        S4 (#383's
matchers (ANNOTATION_OCCURRENCE etc.)                                           seam tail)
Malformed-import textual guards                  degradation-only              S1 (DD-001)
                                                  signals, never silence
```

DELIBERATELY TEXTUAL (no migration — they feed javac or gate it):
the unicode-escape sentinel (presence gate; the consult owns every
decision), JavaSourceText's transforms (they CONSTRUCT the view javac
parses), comment/hyphen boundary handling inside fallbacks that remain
after index coverage (each carries a one-line #264-residual receipt).

## Harness cautions (the #368 chain receipts)

1. Pin JAVA_HOME to Temurin 17.0.21.1+2 on EVERY gate run —
   make adapter-test does not pin it (PR #367's local JDK-27 lint
   divergence is the same receipt).
2. Name in-memory parse units after the FILE — a 25+ JVM synthesizes
   a compact-unit wrapper named after the unit.
3. The java-lint baseline re-derivation uses the sorted-key
   canonical-JSON fingerprint recipe (PR #381 ac20cf5e's three-wrong-
   digest receipts; PR #367's FpTool reconciliation independently
   confirmed both quirks: ORDER_MAP_ENTRIES_BY_KEYS + repo-root
   relativization).

## Process per successor

1. Subagent expands this umbrella's section into a full PLAN
   (verbatim requirements, sibling sweeps, probes, RED cells).
2. Lead validates the plan against this cut + the audits.
3. TDD build fresh off main; the ocr-gate-loop ensemble is the
   pre-push gate; one CodeRabbit loop per PR.
4. Findings beyond scope route to new issues, never in-tree receipts.
