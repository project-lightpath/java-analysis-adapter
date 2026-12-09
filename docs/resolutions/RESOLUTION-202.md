# RESOLUTION-202 — values-seam decline authority review dispositions

Issue: project-lightpath/java-analysis-adapter#202 (slice 2 of the #197
umbrella). Commits: PLAN_202_01 (025dd476), REVIEW_202_plan_01
(84fbd014), RED_202_01 (74fc4982), GREEN_202_01 (8e6e8600),
RED_202_02 (9d7ad21e), GREEN_202_02 (31a6ef46), REVIEW_202_02 (this
commit).

## Plan review round 1 (findings addressed in REVIEW_202_plan_01)

1. **BLOCKER — the proxy lane.** `ProxyScanning.proxyFact` computes
   certainty from `profileSelectionUnknown` independently of the
   injection ladder; post-flip emptiness would dispel the uncertainty
   and grant a fabricated DEFINITE `proxy_dispatch` on the nested
   shape (the one shape where the qualifier seam does not decline).
   Addressed: `proxyProfileUnknown` also fires on the bean owner's
   `profileAbstention`, the evidence rides the proxy fact under
   `javacProfileAbstention*` keys, and RED cell 8 pins the lane.
   The pre-existing escape-shape analog (the slice-1 qualifier decline
   caps no proxy lane either) is recorded here to avoid rediscovery.
2. **MINOR — producer merge semantics unspecified.** Addressed: the
   fail-close is per BLOCK; a clean sibling block's mirror values
   survive the union under the whole-candidate cap; cells 6 and 9 pin
   both identity spellings (method-block `owner#method(arity)`,
   class-block TYPE identity).
3. **MINOR — regex-blind legal spellings.** `@`-name whitespace forms
   are capture-invisible but javac-attributed; enumerated as the R1a
   accepted over-approximation (pre/post answers identical, evidence
   and cap added — the safe direction).
4. **INFO — R2 wording.** Route escape-blindness sits at method
   extraction AND the textual name gates; fixed, conclusion verified.

## Implementation review round 1 (RED_202_02 / GREEN_202_02)

**Finding 1 (MINOR) — the limitation text misstated the reason on
values-declined facts.** Valid: post-flip, `profileUnknown` /
`conditionUnknown` go false on the emptied lists, so a values-capped
UNRESOLVED fact fell through to the generic incomplete-metadata
string. Fixed red-first: cell 3's limitation assertion (RED_202_02),
then the dedicated branch in `limitation()` (GREEN_202_02) —
"A candidate's profile or condition values are unknown (javac values
decline); the registration gate cannot be evaluated." — placed after
the still-accurate condition/profile branches and before the generic
UNRESOLVED string (the qualifier CR-1 explainability precedent).

Findings 2 (cells 9–10 added in GREEN, boundary/control cells passing
by construction — disclosed in the GREEN message, the migration pins
partially cover the same geometry) and 3 (javadoc overstated the
conflict precondition; folded into GREEN_202_02 with disclosure) are
informational, no further action.

The round-1 audit verified clean (no findings): pin edits exactly the
two sanctioned hunks with flag-off goldens retained; RED→GREEN chain
free of assertion rewrites; route byte-identity via delegation;
certainty-cap completeness across every `profiles()`/`conditions()`
consumer; no `scan.diagnostics()`; the PMD-forced extractions
(`conditionName`, `proxyProfileUnknown`, `ownerProfileAbstention`)
behavior-identical.

## Implementation review round 2

Verdict: **NO NEW ADDRESSABLE FINDINGS.** The round-2 reviewer verified
the finding-1 fix (branch placement cannot mask an accurate
pre-existing reason; `valuesDeclined` is reachable only via values
abstentions and only on UNRESOLVED facts; the competitor and values
limitation branches are mutually unreachable; `limitation(` has one
caller; the JavacQualifierDeclineAuthorityTest limitation pins stay
green 8/8) and the amended javadoc, and a fresh full pass over the
change set (signature-change callers, per-lane limitation surfaces,
branch-ordering interactions, existing pin regressions, route-flag
dropping as the documented residual, proxy-lane condition asymmetry
per the plan derivation, diagnostics blast radius) produced only two
non-addressable INFO disclosures, recorded here to avoid
rediscovery:

- **INFO-1 (cosmetic):** `conditionName`'s presence-gate arm calls
  `mirrorCovers(mirror.orElseThrow(), List.of())`, which is vacuously
  true — the guard reduces to `mirror.isPresent()`, exactly the
  §3.3 intent (presence-alone conflict for textually-absent names);
  only the predicate spelling suggests a coverage check that is not
  there. Behavior-identical; left as-is.
- **INFO-2 (precedence):** when `valuesDeclined` and unobserved
  metadata co-occur, the limitation names only the decline
  (specific-before-generic, the established `conditionUnknown`
  precedence); the string stays accurate because the decline
  independently forces UNRESOLVED.

## CodeRabbit PR-review round (RED_202_03 / GREEN_202_03)

**CR-1 (MAJOR) — an earlier ordinary condition decline masked a later
name's conflict.** Triage: valid (Engram-grounded; consolidated in
PLAN-202 §12, commit c814971a). `conditionAnnotationsOutcome` returned
`DECLINED` on the first ordinarily-declined name, so a D4
render-unusable `@ConditionalOnBean(name = "a\"b")` (which sorts before
`ConditionalOnProperty`) masked a nested occurrence-pair conflict —
the textual re-guess restored the fabricated `inner` with no evidence
and no cap. Fixed red-first (cell 11 reproduced the masked union
verbatim): ordinary declines became sticky flags; a conflict on ANY
name (including the presence-gate arm) returns the fail-closed conflict
immediately; the ordinary decline returns only after every name was
checked and none conflicted. The ordinary-decline fallbacks (D3
boundary, D4 arm, flag-off) and the all-or-nothing set semantics are
preserved; the production change is 14 lines confined to the loop
controller.

The CR follow-up review (plan §12 design + implementation, one round)
verdict: **NO NEW ADDRESSABLE FINDINGS** — the sticky-decline design
has no remaining masking or over-fire channel (every controller path
walked; the presence-gate conflict dominates from any list position;
the Quarkus arm shares the controller); the scope check was extended to
the qualifier seam (occurrence-driven, no early-return masking there).
Two INFO disclosures recorded: (i) a flag-on mixed set with a
later-name D2 decline discards earlier mirror-answered evidence —
identical to pre-CR-1 behavior, the whole set declines textually; (ii)
a §12 wording nit (cell 10 is the D3 boundary, not D4-only) — fixed.

## Gates

GREEN_202_02 receipts, superseded by GREEN_202_03 below (final HEAD
0b9b1c7a): `make adapter-test`
1206 + 1 + 203 executions, zero failures; `make java-lint` PASS
(0 new findings outside the reviewed baseline, measured under the
digest-verified Temurin 17.0.21.1 — the 5 PMD findings on the first
GREEN draft were fixed in-place and documented in GREEN_202_01's
message); `make e2e-test` 85/85; `make adapter-coverage` business-logic
line coverage 87.1673% against the 85.0 floor (config/
coverage-floor.json unchanged; no floor raise warranted). Changed-class
line coverage 95.1% (owner direction: ≥90%). The frozen record
`spike/results/javac-symbol-resolver-observation.json` is untouched;
its guard `JavacResolverAccuracyTest` ran green inside adapter-test.

GREEN_202_03 receipts (final HEAD 0b9b1c7a): `make adapter-test`
1207 + 1 + 203 executions, zero failures (cell 11 added); `make
java-lint` PASS (0 new findings); `make e2e-test` 85/85;
`make adapter-coverage` business-logic line coverage 87.1770% against
the 85.0 floor (config/coverage-floor.json unchanged).

## Deliberate decisions recorded

- **The pin flip (issue AC "existing pins green or changed only with
  documented, deliberate dispositions"):** the two nested-values pins
  pinned textual fallback as completeness. The flip reverses that
  decision: `inner` is a FABRICATED value (an argument of `@Wrapper`,
  not an annotation on the bean); the safety the pins protected was
  carried by the certainty ladder (non-empty profiles →
  `profileSelectionUnknown` → UNRESOLVED), and the abstention cap
  preserves exactly that grade — UNRESOLVED before, UNRESOLVED after,
  minus the fabrication. The lost true value (`prod`) is the accepted
  completeness cost; the mirror-answer alternative is recorded in
  PLAN-202 §5-R3 as the follow-up that recovers it.
- **Route callers stay textual** (PLAN-202 §5-R2): route values are
  direct fact values with no certainty ladder; a fail-closed empty on
  paths/http-methods means route-drop but on consumes/produces/
  headers/params means fabricated absence; `Route` records carry no
  evidence channel (AGENTS visibility principle). The nested-route
  fabrication (`/inner`) is the known residual wrong fact, with the
  per-kind geometry measured in PLAN-202 §9.
