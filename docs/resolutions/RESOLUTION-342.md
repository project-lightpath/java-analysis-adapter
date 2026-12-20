# RESOLUTION-342 — the TextLayer00 one-sided `$→.` conflation

Issue: #342 (parent #264 residual register). Branch
`342-textlayer00-conflation`, PR to follow. Plan: `PLAN-342.md`
(4 adversarial plan rounds: 0.82 → 0.86 → 0.88 → READY-FOR-RED 0.91).

## The fix

`SourceMetadataScannerTextLayer00.qualifiedDeclaredTypeCandidates`
converted declared candidates one-sidedly against a dotted source
spelling (`candidate.replace('$','.')`, plus a target-side conversion
in the package-qualified arm). The declared candidates carry BOTH
nesting joins (`demo.Outer$Inner`) and literal `$`s
(`jakarta$ws.rs.Path`, `demo.a$b`); the blanket replace conflated the
literal spellings with dotted spellings javac rejects — a false
DEFINITE feeding the javac-correlation owner resolution
(`declaredOwnerCandidates`) and the inheritance surfaces
(`resolveParentType`/`resolveParentTypes`).

The fix converts the CANDIDATE side only, with ACTUAL DECLARATION
OWNERSHIP (the CR-2 fold): `matchesNestingDotted` is
CANONICAL-OR-VERBATIM — a declared candidate matches its verbatim
binary rendering, or the full canonical dotted form produced by
converting EVERY true nesting join, where the true joins are the
positions the rendering's own `typeContaining` construction APPENDS
a `$` (threaded through a record-valued memo into
`declaredNestingJoins()`). Literal `$`s in package or type
identifiers are never joins, so they never conflate with dotted
spellings; partial join conversions are javac-rejected (P17a-d) and
declined; an unknown or conflicted rendering matches verbatim only
(fail-closed). Arm 2's target-side `dotted` conversion is deleted:
the same predicate runs against the unconverted `resolvedQualified`.
The implicit-class branch records EMPTY joins: the implicitly
declared class's name is not source-referenceable (P16), so the
pre-fix match of `Implicit.Helper` was itself a conflation and the
abstention is javac-correct.

Scope of new behavior versus pre-fix HEAD (the corrected narrowing
claim, superseding the withdrawn pure-narrowing claim): the fix
DECLINES the javac-rejected spellings HEAD's blanket replace
admitted (the #342 conflation: literal-`$` packages/types, the
partial-conversion shapes, the namesake chains R2/R4) and ADMITS the
canonical spellings of nested members with literal-`$` simple names
that HEAD's blanket replace destroyed (P12/P14b — javac-correct),
bounded at every converted `$` by actual declaration ownership.

## Cells

33 cells (26 unit + 7 consumer): nesting tolerance preserved
(N1-N4), literal-`$` conflation declines (L1/L2/L4/L5, B2-boundary,
B4, C1/C2), verbatim spellings keep resolving (V1/V2, consumer
controls), mixed literal+join and join+literal orders pinned (L3/B6),
the CR-1 coexistence and cross-package cells (P14/P15), the
canonical-or-verbatim cells (CR2-P1/P2/P4/P12/P13, probes P6/P9/P10/
P17), the positional/length boundary companions, the CR2-P10 fixture
drift guard (builder==production joins, including the compact-file
shape at release 25), the CR2-P11 compact-file consumer cell, and
the R1 abstention pin with its corrected P16 message.

## Probe receipts (javac, pinned Temurin 17.0.21.1+2)

P1-P13 in PLAN-342 §3: nesting joins legitimate (P1/P8); the dotted
spelling of a literal-`$` package/type never resolves (P4/P5c/P10/
P12b/P13c); the literal/nested binary-collision pair is
javac-illegal (P6); the prefix-declared literal namesake coexists
legally (P9/P10 — residual R2); join-then-literal canonical form
(P11/P12); blank-package shapes (P13).

## Residuals (registered in #358)

R1 — REFUTED, not a defect (P16: the implicit class's name is not
source-referenceable; the abstention is javac-correct; #358 item 5
closes). R2 and R4 — CLOSED at this seam by canonical-or-verbatim
with actual declaration ownership (#358 items 6/9; both cells now
pin the declines). Still open in #358: the cross-file sibling sites
(TextLayer18 `qualifiedThisOwner`,
AttestationReverseChainComposition `normalize`, TextLayer00
`sourceFile`, TextLayer01 `normalizeDeclaredTypeName`, the Quartz
`jobNameMatches` type-name arm — items 1-4, 7) and the pre-existing
both-spellings coexistence (item 8). R3 (local-ordinal joins
converting to unwritable `Outer.1Local` spellings) is pre-existing
and harmless, unchanged.

## Gates (final tree, HEAD 5cc88800 — the CR-2 fold head)

- `make adapter-test` (ADAPTER_TEST_PARALLELISM=8): EXIT 0, zero
  failures across the default, large-archive, and sootup lanes.
- `make java-lint`: EXIT 0, zero PMD findings (digest-verified
  Temurin 17.0.21.1; no baseline entries added or removed).
- `make adapter-coverage`: EXIT 0 — "All coverage checks have been
  met" (JaCoCo `check@coverage-floor`, BUNDLE LINE COVEREDRATIO ≥
  0.85, mixed-JVM 17+25 union).

## Review loop

Plan: rounds 1-4 (0.82/0.86/0.88/0.91-READY-FOR-RED). Implementation
review round 1: NEEDS-FINDINGS 0.86 (three hygiene folds — B4 cell,
V1 placement, plan RED enumeration). Fresh-eyes cumulative-diff
review: APPROVE 0.9 (one plan-prose fold, one receipted cost nit).
Final verification: PASS 0.92.

CodeRabbit round 1 on PR #364 (two Minor findings) + the CR-1
amendment adversarial review (0.85): the greedy canonical form
over-converts when an unrelated prefix-declared namesake coexists
with a literal-`$` nested name (probes P14/P15) — replaced by the
alignment walk; the corrected-narrowing draft was falsified by the
review's cross-package R2-namesake counterexample and re-claimed
with the R4 residual registered (#358 item 9).

CodeRabbit round 2 (threads 4994033396/4994033401) + the CR-2 plan
loop (rounds 1-4: 0.85/0.88/0.84/READY 0.92): the prefix-declaredness
heuristic replaced by ACTUAL DECLARATION OWNERSHIP — true join
positions threaded from the rendering's own construction;
canonical-or-verbatim per probes P17a-d (partial conversions
javac-rejected); probe P16 REFUTED the implicit-class finding
(the implicit class's name is not source-referenceable — the
pre-fix match was the conflation); R2/R4 close at this seam, R1
closes as refuted (#358 items 5/6/9). All folds verified green
(33/33) before the final-tree gate run.
