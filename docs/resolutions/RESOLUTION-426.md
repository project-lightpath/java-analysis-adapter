# RESOLUTION-426 — slice #426: the OCR ensemble loop register

The pre-push OCR loop for `qcr-tristate-426` (base `3f49b034`, issue #426
— the #412 QCR tri-state consult + the five census consumers' veto
policy). Plan of record: `docs/plans/PLAN-426.md` (committed `fbafca20`;
amended in-place by `bb038d86` — the probed liveness receipts). This
document is the per-round disposition ledger (GitHub threads carry only
direct responses, never this register).

## Round trend (the class lens governs; post-disposition counts)

| Round | Head | Union | >=2/4 | Post-disposition | Shape |
|-------|------|-------|-------|------------------|-------|
| 1 | 16dad305 | 9 | 0 | 0 (all fixed, FIX_02) | 1 HIGH premise-coupling + 3 MEDIUM test-hygiene + 5 LOW doc/perf/style; runs 3-4 clean |
| 2 | 302d942e | 16 | 3 | 16 OPEN - MONOTONICITY FULL STOP #1 (owner acked continue) | 0 HIGH + 2 MEDIUM doc-drift + 14 LOW (prose/perf/style/test); all four runs finding |
| 3 | f8879b39 | 10 | 1 | 0 (all fixed/dispositioned, FIX_04) | 0 HIGH + 4 MEDIUM perf/bug (one root) + 6 LOW; the count FELL |
| 4 | 2593bbf7 | 10 | 1 | 0 (all fixed/dispositioned, FIX_05) | 0 HIGH + 2 MEDIUM (test/maint) + 8 LOW; flat; classes all prose/hygiene/test |
| 5 | 2593bbf7 (pre-batch) | 18 | 2 | 18 OPEN - MONOTONICITY FULL STOP #2 | 0 HIGH + 7 MEDIUM (6 the suppression-cell silence family, 1 the Quarkus twin) + 11 LOW |

**TERMINAL STATE (round 5): the monotonicity guard FIRED a second
time** — findings_new rose 10 → 18 post-disposition. The blame-based
classification: the majority FIX-INDUCED on FIX_04/FIX_05's own ~190
lines (the flag-off cell's asymmetric condition half; the battery's
duplicate escape arm; the baseline JSON's broken fingerprint ordering;
the helper's repositoryRoot/applicationClasses divergences; the
comment's false parity claim) plus RE-DERIVED standing-receipt classes
(the declinedRows eagerness x3 — the round-3 refutation; the
mirror-named codes x1 — the FIX_05 channel receipt; the
fixture-duplication ask x1 — the scannerFor convention) plus one
CONTRADICTORY-ASK family (the suppression cells' bare-[] assertions:
round 2 demanded their removal as vacuous, round 5 demands the
artifact pin back — resolved by the family's ACTUAL convention,
facts.diagnostics().isEmpty(), which neither round's ask named) and
one legitimate gap (the Quarkus unconditioned twin — the plan's own
both-frameworks claim has no Quarkus cell). Severity: zero HIGHs for
three consecutive rounds; classes all prose/hygiene/test — zero
architecture/grammar. Escalated to the owner; the loop is PAUSED
pending arbitration.

## Fix commits

- **FIX_02 (302d942e)**: the round-1 nine - the liveness cell
  graduation (springUnresolvedRootRouteShapesSelfSuppress), the
  chain-distinction javadoc, the three silent-channel pins (later
  found vacuous - see round 2), the root-dedup fold, the FRV
  early-out reorder + the Spring hoist, the Set import. Two
  PMD-forced placements (the rows fold moved to MintArbitration
  after the same-class extraction RAISED FCPV's GodClass WMC).


## Standing dispositions (re-derive every pass, by construction)

(pending)

## Probes of record

- **The classification run** (RED_01, `84c3fbed`): all five cells RED at
  `3f49b034`, quoted in the commit message — the wrong class-prefix
  routes mint (`[/api]`, `[/api/items]`-no-media) and the
  conditioned/profiled beans mint (the fabricated DEFINITE class); the
  only failures in the full suite.
- **GREEN verification** (`f8ffce6c`): full-suite BUILD SUCCESS on
  helios08 — all six cells green, zero regressions. The first run's
  three failures were the cells' PROVEN-control expectations,
  re-derived per the pre-registered contingency (c): the media cell's
  fixture isolates the media lane (the qualified Path also bound
  through the member type); the condition/profile PROVEN controls pin
  the term's SILENCE plus the wrapper-admitted carry (the missed-shadow
  residual).
- **The sabotage matrix** (`bb038d86`'s message): all six cells fail
  with their named term disabled — cell 1 → the method-lane term; cell
  2 → methodMediaEscapeDeclined's; cell 3 → classMediaEscapeDeclined's
  (redone via the empty-set sabotage after a paren defect invalidated
  the first probe); cells 4-5 → the FCPV trigger's; cell 6 → the
  tri-state's UNRESOLVED mapping. Terms restored byte-identical
  (md5-verified against the local tree).
- **The boundary probe** (scratch, deleted before commit): the fold's
  substring arithmetic — empty set (vacuous false), no-dot entry (the
  `dot <= 0` guard, no exception), single-char root (fires),
  root==whole-name (guarded), trailing-dot (no exception, the consult
  runs), mixed set (the no-dot entry never masks the firing one). All
  held.
- **The fixture compile probes** (with stub annotations on the
  classpath): the UNRESOLVED fixtures error ONLY on the missing holder
  import; the PROVEN fixtures error ONLY at the annotation line with
  the through-the-member bind — `cannot find symbol: class ws,
  location: class jakarta` / `class springframework, location: class
  org` — the javac-truth decline's compile receipt.
- **The liveness negative controls** (scratch, deleted): every probed
  Spring route shape SELF-SUPPRESSES on the unresolved class
  (both-qualified → no routes; qualified-class + simple-method → no
  routes) — the scanner-backed enumeration drops the qualified mapping
  upstream of the value chains. The traced wrapper-admit mechanism for
  the Spring inertness was FALSIFIED; the inertness conclusions stand;
  the plan and the two in-tree comments amended (`bb038d86`).
- **saga-detector**: clean on the committed range and the worktree
  (tracker refs re-worded to the mechanism-only convention; the plan
  file carries no Java-comment-shaped lines).

## Gates

Six gates EXIT 0 at the terminal head (`93d6f2a1`), all on helios08
(clean-build runs; the adapter-coverage recipe reaching the default,
large-archive, AND sootup executions under the pinned JDKs):

- `make adapter-test` EXIT 0 — the full suite green; the last execution
  reports 337 tests zero-failure (the lane totals across the three
  report directories sum with the coverage run's 6,928 executed).
- `make java-lint` EXIT 0 — zero new findings, zero resolved (the
  re-derived baseline: the FRS GodClass entry at WMC=48, the QCR CC
  finding cleared by the REFACTOR extraction).
- `make adapter-coverage` EXIT 0 — `jacoco:check (coverage-floor)`:
  "All coverage checks have been met" (the 85% floor).
- `make java25-e2e` EXIT 0.
- `make supply-chain-scan` EXIT 0.
- `make license-inventory` EXIT 0.

(The bb038d86 chain's five green lanes + the java-lint failure that
opened the R10 Form A restructuring are receipted in REFACTOR_01's
commit message.)
