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
| 5 | 2593bbf7 (pre-batch) | 18 | 2 | 18 OPEN - MONOTONICITY FULL STOP #2 (owner acked continue) | 0 HIGH + 7 MEDIUM (6 the suppression-cell silence family, 1 the Quarkus twin) + 11 LOW |
| 6 | b5106ba1 | 7 | 0 | 0 (FIX_07) | 0 HIGH + 3 MEDIUM (the flag-off escape-arm pin, the Quarkus twin's dir, the FCPV re-derivation) + 4 LOW; the count FELL |
| 7 | 3f3ef076 | 12 | 1 | 12 raw / 8 post-absorption - MONOTONICITY FULL STOP #3 | 1 HIGH (my own FIX_07 applicationClasses path mismatch) + 4 MEDIUM + 7 LOW; 4 standing re-derivations absorbed (declinedRows x1, mirror-named x1, consumed-canonical x2); MAJORITY FIX-INDUCED - the past-the-fixed-point signal |
| 8 | f8d4bda6 | 10 | 0 | 10 -> repairs (FIX_09) + dispositions | 0 HIGH; all 1/4; the artifact tail (prose/naming/coverage asks); exit criteria first met |
| 9 | afbc275b | 11 | 1 | 11 -> the liveness gap fix (FIX_10) + dispositions | 4 HIGHs: 2 the REAL method-qualified liveness gap (fixed), 2 the Cell-2-contrast misreadings (refuted) |
| 10 | 33ba72ee | 2 | 0 | 2 -> the brace repair (FIX_11) + standing | 0 HIGH; the declinedRows at 2/4 (8th); exit criteria met |
| 11 | 8134d8ee | 7 | 1 | 7 -> the one-word count repair (FIX_12) + standing | 0 HIGH; the declinedRows at 2/4 (9th); all residue in the standing classes |
| 12 | 8134d8ee | 7 | 0 | 7 OPEN - ALL DISPOSITIONED; the 12-round checkpoint | 4 HIGHs (the pins-nothing family) + 3 MEDIUM/LOW - the HIGHs PROBE-REFUTED (the discriminating probe: all four cells FAIL with the trigger disabled), the rest standing/declined |

**TERMINAL STATE (the budget's last recorded pass): the
corroboration-scoped exit HOLDS.** Zero NEW findings at >=2/4 ✓
(all 7 at 1/4). Every HIGH probe-verified ✓ - the four pins-nothing
HIGHs REFUTED by the discriminating probe (the trigger's blindness
conjunct disabled: escapeArmAbstainsOnTheFlagOffLane,
unresolvedStaticRootConditionAbstainsOnTheFlagOffLane,
unresolvedStaticRootProfileAbstainsOnTheFlagOffLane, and
unresolvedStaticRootConditionAbstainsOnTheQuarkusLane ALL FAIL -
the abstention is the wholesale trigger's alone, never the conflict
lane's; the probe receipted in FIX-era commit messages). The
remaining residue: one coverage ask (the Spring PROVEN control -
declined per the subtractive directive, follow-up candidate) and the
standing classes (the declinedRows short-circuit - 9th re-derivation,
in-tree receipt; the mirror-vocabulary - in-tree receipt; the
proven-fixture legality - fixture-compile probes).

The loop's shape, receipted: the first four rounds consumed the real
defects (the liveness falsification, the premise contradictions, the
perf hot paths); rounds 5-12 were the loop-authored artifact tail
(prose precision, coverage asks, reviewer misreadings, my own
edit-discipline defects) - the fixed-point signal fired in the
second half of the loop
and the owner directed the reuse-first REFACTOR_02 (-134 lines)
which collapsed the tail's surface. Twelve recorded rounds, four
full stops (each owner-arbitrated), zero unresolved findings.

## Fix commits

- **FIX_02 (302d942e)**: the ensemble's first nine - the liveness cell
  graduation (springUnresolvedRootRouteShapesSelfSuppress), the
  chain-distinction javadoc, the three silent-channel pins (later
  found vacuous - the second pass's receipt), the root-dedup fold, the FRV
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

Six gates EXIT 0 at the terminal head (the OCR-loop-terminal tree),
all on helios08 (clean-build runs):

- `make adapter-test` EXIT 0 - the full suite green. ONE transient
  EXIT 2 in the first terminal-chain run: the RCA is the
  STALE-CLASS receipt (the round-12 sabotage probe compiled the
  sabotaged FCPV into target/classes; the subsequent rsync restored
  the source with an OLDER mtime; Maven's incremental compiler saw
  source-older-than-class and skipped the recompile - the run
  executed the sabotaged trigger, exactly the 12 failures' shape:
  every trigger-dependent cell failing, including pre-existing ones).
  The clean-build run on the identical tree: EXIT 0, zero failures -
  the receipt. The discipline: every gate observation after any probe
  that touches target state is clean-build-verified.
- `make java-lint` EXIT 0 - zero new findings, zero resolved (the
  re-derived baseline; the QCR CC finding cleared by REFACTOR_01).
- `make adapter-coverage` EXIT 0 - the 85% floor met (the coverage
  run recompiled under the JaCoCo agent and passed - further
  confirming the stale-class window was only the first run).
- `make java25-e2e` EXIT 0.
- `make supply-chain-scan` EXIT 0.
- `make license-inventory` EXIT 0.

The earlier six-gate run at the pre-loop head (93d6f2a1) is receipted
in EVIDENCE_01; the OCR-loop-era adapter-test+lint verifications are
receipted in the FIX commit messages (each batch verified both gates
on helios08 before its commit).
