# RESOLUTION-192 — 25-record diagnostic message drift signal (message-exclusion residual)

Issue #192 (residual from #187). Branch `issue-192-message-drift-signal`,
plan `docs/plans/PLAN-192.md`. Three adversarial review rounds (r1
FIX FIRST → folded; r2 SHIP with minors → folded; r3 SHIP, one nit →
folded here); all digests in the committed record independently
recomputed by all three rounds plus the implementation session
(four reproductions, 18/18 identical).

## What changed (test-scope + record only; zero production changes)

1. **`Java25ResolverObservationHarness`** — the message-churn signal:
   - `messageDigest(cell)`: SHA-256 lowercase hex over the diagnostic
     MESSAGE multiset only — rows sorted by message text (r1 F1: NOT by
     the structural key; structural-only reorder must never fire a
     false churn alarm), each message prefixed with its UTF-16
     code-unit count and NUL-terminated (adjacent boundaries cannot
     collide: `"ab","c"` ≠ `"a","bc"`; empty set ≠ one empty message).
     Structural-only drift leaves the digest unchanged — a digest
     change always means message churn. Emitted by `observe()` as an
     additive per-cell `messageDigest` field.
   - `messageDigestReport(observation)`: `message digest <id> <hex>`
     per cell in record order.
   - `requireDeterministicMessages(first, second)`: bidirectional (r1
     F2) — refuses when any cell's messages diverge between two
     same-pin runs, when a cell exists in only one run, or (r2 F2)
     when a run carries a duplicate cell id; names the offending ids.
2. **`Java25ResolverObservationMain`** — guard wired before `write`
   (a digest over nondeterministic messages would be noise; same
   spirit as the r2 R2-3 determinism guard); report printed after
   write — the operator sees, in stdout and the record diff, exactly
   which cells' message text churned at re-record time.
3. **`spike/results/javac-symbol-resolver-observation-25.json`** —
   re-recorded under the digest-pinned Temurin 25.0.5.1+2 (GREEN_
   192_02): additive-only diff (18 `messageDigest` fields + comma
   churn; zero message/structural/javaVersion change). All 18 digests
   recompute byte-identically under the FINAL algorithm — the r1
   prediction that the r1 sort fix would force a re-record was
   empirically false for this corpus (code-order coincides with
   message order in every cell); the new lane test guards faithfulness
   permanently.
4. **`Java25ResolverObservationMessageDigestTest`** (default lane,
   11 tests) — the pyramid base: stability, churn sensitivity,
   structural immunity incl. the swapped-keys reorder probe, row-order
   canonicalization, adjacent-message boundaries, comparedView
   blindness to BOTH churn channels (message text + digest field —
   the #187 r1 F1 routine-stability contract pinned), report
   content/order, and the guard's accept/refuse matrix (divergent,
   second-run-only, duplicate-id cells; converging cells not named).
5. **`Java25ResolverAccuracyTest`** (+2 lane tests) —
   `observedCellsCarryAFaithfulMessageDigest` (emission faithful to
   the pure function) and `committedRecordMessageDigestsAreSelf
   Consistent` (r1 F3: the record's stored digests must stay faithful
   to the record's own messages — compares the record with itself,
   never against a fresh run's message text, so the #187 exclusion
   contract is untouched).

## Preflight (scratch, not committed)

Mutated both er2b messages in the committed record and ran
`Java25ResolverAccuracyTest` under the pinned 25: 5/5 green — the
#187 message exclusion made message drift genuinely invisible. Record
restored. This is the failure mode the change closes.

## TDD

- RED_192_01 (9d5b60ad): 9 unit tests + 1 lane test + behavior-neutral
  stubs; 4 red default-lane cells, 1 red lane cell (verified under the
  pinned 25).
- GREEN_192_01 (438c525a): digest, emission, report, guard, Main
  wiring.
- GREEN_192_02 (9b3d3b7b): deliberate re-record under the pinned 25.
- RED_192_03 (dc712504) / GREEN_192_03 (8cc0d15a): r1 folds (message-
  only sort, bidirectional guard, self-consistency lane test, doc
  accuracy).
- RED_192_04 (73355b22) / GREEN_192_04 (4c226dbc): r2 folds
  (duplicate-id refusal, plan TDD-sequence/coverage wording).
- EVIDENCE_192_01 (this commit): final gates, receipts, r3 nit fold
  (formatting artifact in `requireDeterministicMessages`).

## Evidence (final gates, 2026-12-08)

- `make adapter-test`: default 1190 + large-archive 1 + sootup 196,
  zero failures (BUILD SUCCESS).
- `make java-lint` (JDK_BOOTSTRAP at the pinned Temurin 17.0.21.1+2):
  `java lint gate: PASS (no findings outside the reviewed baseline)`
  (the FAIL lines in the log are the lint plugin's own self-test
  fixture, per RESOLUTION-187).
- `make adapter-coverage`: business-logic line coverage
  13393/15416 (86.8773%), floor 85.0 — PASS. (No production change;
  the number is unchanged from main, as expected for test-scope work.
  The new digest/guard logic is test-scope and covered by the 11
  unit tests + 2 lane tests.)
- `make java25-e2e` (pinned Temurin 25.0.5.1+2):
  `check_surefire_lane: OK: tests=13 failures=0 errors=0 skipped=0`.
- `make validator-test`: exit 0.
- Recording run (GREEN_192_02): Main printed all 18 per-cell digests;
  clean cells digest to SHA-256("") by design (a cell gaining its
  first diagnostic is visible); er2b `091c0cb5…`, er3 `430ef2ed…`,
  er4 `6df2c40c…`.

## Residuals (documented, deliberately unfixed)

- `sha256Hex`'s `NoSuchAlgorithmException` branch and the empty-cells
  paths of report/guard are uncovered (test-scope code outside the
  adapter-coverage denominator; SHA-256 is mandated for every JRE;
  the recording procedure always runs over the 18-cell catalog).
- A hand-edited record row with a missing `message` field NPEs inside
  `messageDigest`; unreachable from `observe()` and the recording
  procedure.
- The digest is stored and printed but never compared by a routine
  run — by design. Its consumption is the pin-advance PR review
  (record diff + Main stdout), which is the whole point: visible to
  the operator, invisible to CI stability.
