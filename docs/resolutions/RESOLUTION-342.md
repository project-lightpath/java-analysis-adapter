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

The fix converts the CANDIDATE side only, and only its nesting joins:
`matchesNestingDotted` aligns the candidate against the target
position-by-position — a `$` converts to a dot only where its prefix
`candidate.substring(0, i)` is itself a declared type rendering (the
`typeContaining` invariant — every nesting level of a declared
candidate is itself declared) AND the target carries the dot there;
any other mismatch fails, so a literal-`$` FQN never conflates with
a purely-dotted spelling. The walk subsumes verbatim equality. Arm
2's target-side `dotted` conversion is deleted: both of
`resolvedQualified`'s parts carry only literal `$`s, so the walk
aligns against the unconverted target. This admits javac's own
canonical-name conversion among the declared-consistent
segmentations (probe P5d: a nested type in a literal-`$` outer
canonicalizes to `demo.a$b.c$d`). Narrowing scope (CR-1 corrected
claim): arm 2 admits nothing new versus HEAD, and arm 1's new
matches are bounded by the R2 namesake condition on every converted
`$` — either javac-correct (the `other.Outer.He$llo` shape HEAD's
blanket replace destroyed) or the combined cross-package
namesake-chain corner registered as R4 (#358 item 9), pinned as a
residual cell.

## Cells

28 cells (23 unit + 5 consumer): nesting tolerance preserved
(N1-N4), literal-`$` conflation declines (L1/L2/L4/L5, B2-boundary,
B4, C1/C2), verbatim spellings keep resolving (V1/V2, consumer
controls), mixed literal+join and join+literal orders pinned (L3/B6),
the CR-1 coexistence and cross-package cells (P14/P15), the
positional/length boundary companions, and residual pins R1/R2/R4
anchored to #358.

## Probe receipts (javac, pinned Temurin 17.0.21.1+2)

P1-P13 in PLAN-342 §3: nesting joins legitimate (P1/P8); the dotted
spelling of a literal-`$` package/type never resolves (P4/P5c/P10/
P12b/P13c); the literal/nested binary-collision pair is
javac-illegal (P6); the prefix-declared literal namesake coexists
legally (P9/P10 — residual R2); join-then-literal canonical form
(P11/P12); blank-package shapes (P13).

## Residuals (registered in #358)

R1 implicit-class root (false abstention, safe direction, #358
item 5); R2 prefix-declared literal namesake (#358 item 6); the
sibling sites TextLayer18 `qualifiedThisOwner`,
AttestationReverseChainComposition `normalize`, TextLayer00
`sourceFile`, TextLayer01 `normalizeDeclaredTypeName`, and the
Quartz `jobNameMatches` type-name arm (#358 items 1-4, 7); the
pre-existing both-spellings coexistence (#358 item 8).

## Gates (final tree, HEAD 308fe543)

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
with the R4 residual registered (#358 item 9). All folds verified
green (28/28) before the final-tree gate run.
