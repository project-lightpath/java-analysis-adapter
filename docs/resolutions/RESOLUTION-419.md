# RESOLUTION-419 — slice 1b (#419): the OCR ensemble loop register

The pre-push OCR loop for `split-s2b-1b` (base `a2786c07`, issue #419).
Plan of record: `docs/plans/PLAN-419.md` (converged `3282ae79`; the
RED_01 amendment `f07bb13a`). This document is the per-round
disposition ledger (GitHub threads carry only direct responses,
never this register). The B-arm of the staged decline-first A/B
trial; slice 1a's register (RESOLUTION-418) is the A-baseline.

## Round trend (the class lens governs; post-disposition counts)

| Round | Head | Union | >=2/4 | Post-disposition | Shape |
|-------|------|-------|-------|------------------|-------|
| 1 | 75d8f10d | 1 | 1 (LOW/perf) | 0 | the eager-local double-parse |
| 2 | efcf28c9 | 3 | 0 | 0 | two single-run prose defects + the standing residual re-raised |
| 3 | 3c09ec0e | 2 | 1 (LOW/perf) | 0 | the receipted residual re-found at corroboration |
| 4 | a5430907 | 3 | 1 (LOW/doc) | 0 | the FIX_03 comment's own overclaim + two single-run tails |
| 5 | 28aa5037 | 0 | 0 | 0 | CLEAN — zero clusters across 4 runs |

TERMINAL STATE (round 5): zero clusters across all four runs at every
corroboration level. No HIGH ever fired (every round's highest was the
1/4 MEDIUM test-citation claim, fact-refuted in round 4). The
corroboration-scoped exit reads: zero NEW findings at >=2/4 ✓, every
HIGH probe-verified (none) ✓.

## Fix commits

- **FIX_01 (efcf28c9)**: the wildcardDependentAdmit reuse fix — the
  eager local re-ran importsCdiProducer's scan; derived from the
  already-computed wildcardCdiImporter local (equivalence proven at
  every reachable evaluation; the explicitOther divergence is
  unreachable behind the arm's own short-circuit).
- **FIX_02 (3c09ec0e)**: the two single-run prose defects — the stale
  `:416` line citation (my own javadoc insertion had shifted the
  conjunct to :439; now line-less; sibling sweep clean) and the
  ambiguous "always-run" claim on QCR's facts-gated decline.
- **FIX_03 (a5430907)**: the eager-local SUBTRACTION — the residual
  explicit scan re-found at 2/4; the local deleted, the
  wildcard-dependency inlined with the memoized escape guard FIRST
  (net-negative delta; the common lane's added cost zero).
- **FIX_04 (28aa5037)**: the FIX_03 comment's overclaim — "before any
  import scan" was false (the arm's earlier conjuncts still scan);
  the comment now claims exactly the conjunct's own added cost.

## Standing dispositions (re-derive every pass, by construction)

- **The conjunct's interim deadness**: its discriminating cells
  (m2c/m2e) ride 2a (#420's mirror-member machinery); owner-anchored
  in PLAN-419 §2.1, the in-tree comment, and GREEN_01's message; the
  arming probe (both directions, receipted in the plan §5 probe 5) is
  the interim discrimination receipt. Re-raised at 1/4 in round 2 —
  absorbed, never re-fixed in-loop (1a's terminal-state precedent).
- **The per-occurrence explicit check**: the arm's established shape
  (importsCdiProducer and unparsedImportMentions are per-occurrence
  consults); the memoized-guard-first ordering keeps the common lane
  free. 1/4 in round 4 — parity receipt.
- **The SpringData cells' missing compile-health premise**: the issue's
  pitfall clause conditions the premise on discrimination-dependence;
  the sabotage receipts prove the carriers are the escape arms (no
  compile-failure decline channel exists on this tree — 2a's
  surface); the escapes decode to legal identifiers (JLS 3.3). 1/4 in
  round 3 — convention-rejection.
- **The probe-5 citation claim**: the finding's premise misidentified
  PLAN-419 §5 probe 5 as the SpringData cell; the plan's item 5 is
  the arming probe, receipted verbatim. 1/4 MEDIUM in round 4 —
  fact-refutation.

## Probes of record

- The seven cells at HEAD: ALL KEEPER (quoted in GREEN_01).
- The sabotage matrix: 7/7 cells fail under their named guard's
  disablement (quoted in GREEN_01; the empirically corrected targets
  in PLAN-419 §5 probe 2).
- The arming probe: both directions (conjunct present: three arms
  hold; disarmed: the fail-open mint), clean-build-verified.
- The stale-class process receipt (PLAN-419 §5 probe 1): surefire:test
  without recompile serves stale classes; every terminal observation
  is clean-build-verified.
- saga-detector: EXIT 0 at every recorded head (one-line pointers
  only).

## Gates

Six gates EXIT 0 at 75d8f10d (EVIDENCE_01's receipts); re-run at the
terminal head 28aa5037 before push (the fix batches touched
production after EVIDENCE_01).
