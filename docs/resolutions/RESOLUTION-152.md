# RESOLUTION-152 — textual ServiceLoader resolver rollback residue removed

Issue: #152. Branch: `issue-152-remove-textual-resolver`. Plan:
`docs/plans/PLAN-152.md`.

## What changed

Test-and-docs-only removal; **zero production edits** (verified: the diff
touches no file under `src/main/`), so no diagnostic was added or removed and
there is no scan-global certainty blast radius.

1. **Dead flag gone.** `flpath.java.resolver` had no production reader since
   FLPATH-5142 (the only `flpath.*` read in `src/main` is
   `flpath.java.symbolindex`). Its last `src/` references — the
   save/set/restore block in `JavacServiceLoaderSiteResolverTest` and the
   #163 flag-guard lane in `JavacResolverAccuracyTest` — are deleted.
2. **Tombstone guard.** `ResolverFlagRemovalTest` fails if the flag's name
   reappears anywhere under `src/`, in `README.md`, `AGENTS.md`, or the
   top-level documents under `docs/` (needle composed at runtime so the
   guard cannot self-match; `docs/plans` and `docs/resolutions` keep their
   historical mentions). Configuration-surface hygiene: OWASP ASVS V14.1,
   SOC2 CC6.1, FedRAMP CM-7.
3. **`TextualShapeBaseline` / `LIVE_TEXTUAL` lane gone.** The test-only arm
   that re-ran live production textual heuristics
   (`SourceMetadataScanner.parameterType` and friends) to pair against javac
   facts was removed with its `TextualProbe`/`textualProbes` wiring. This
   also closes PLAN-26's replicated-`ANNOTATION_TOKEN` sync residual. The
   live production textual machinery itself (TextLayer01/02/03,
   `TEXTUAL_ANNOTATION_NAME`) is untouched, per the issue's out-of-scope
   list.
4. **Frozen records intact and still guarded.**
   `spike/results/javac-symbol-resolver-observation.json`,
   `-textual-baseline.json`, and `-25.json` are byte-untouched.
   `committedObservationMatchesAFreshRun` now guards the record for the
   javac path on all cells and keeps the FROZEN ServiceLoader-family
   baseline compared at fact level (family-gated `evidenceView`;
   `baselineTotals` recomputed over exactly the compared cells on both
   sides). `javacPathMeetsGoThresholdsAndTextualBaselineStaysVisible` and
   `baselineSelectionEvidenceIsExplicit` are untouched.

## Review loops (independent OpenChamber sessions, one per round)

- **Plan round 1** — 5 findings (2 MINOR, 1 MINOR-caution, 2 NIT), all
  addressed in `PLAN_152_02`: family-gated evidenceView, corrected
  flag-guard deletion rationale ("unstateable", not "subsumed"),
  coverage-as-expectation, CWD fail-fast, javadoc self-match caution.
- **Plan round 2** — **PLAN SOUND**. 1 MINOR (test-count arithmetic in the
  GREEN message) + 1 NIT (process note). The MINOR is corrected here: the
  GREEN message's "1391 (was 1394)" was a polluted count (stale surefire
  report files from pre-cleaning single-class runs). Authoritative
  measurement: **main (dcb79f4e) = 1376, HEAD = 1374, net −2** — exactly the
  plan's arithmetic (3 tests removed, 1 added), both sides measured by full
  `make adapter-test` runs with per-execution splits (HEAD: 1177 default +
  1 large-archive + 196 sootup, reproduced twice).
- **Change review** — **CHANGE SOUND**. 1 MINOR (EVIDENCE commit
  outstanding — this commit) + 2 NITs (doc-scan scope widened in
  `REVIEW_152_01`; RED-vs-GREEN guard-strengthening process note, no
  action).

## Test count

1376 (main) → 1374 (HEAD), deliberate net −2: removed
`textualRollbackFlagNoLongerDisablesJavac`,
`harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`,
`textualDefectsStayPinnedOnNewFamilyCells`; added
`ResolverFlagRemovalTest` (RED_152_01). There is no count gate (owner
direction 2026-12-08); coverage is the adequacy gate.

## Gates (EVIDENCE_152_01, final tree 4686f053)

- `make adapter-test`: **1374 tests, 0 failures, 0 errors** (1177 default +
  1 large-archive + 196 sootup; reproduced twice).
- `make java-lint`: **PASS** (no findings outside the reviewed baseline).
- `make adapter-coverage`: **86.8773%** business-logic lines (13393/15416)
  vs the 85.0 floor — above the change's expectation; the removed
  `TextualShapeBaseline` exercise of `SourceMetadataScanner.parameterType`
  was fully compensated by the existing TextLayer/qualifier suites.
- `make e2e-test`: **78/78 green** (E2eScenarioSuiteTest).
- `make validator-test`: PASS.

## Residuals

- The frozen record's textual baseline facts for the annotation/type-shape
  cells (owner="textual") remain in
  `spike/results/javac-symbol-resolver-observation.json` as history; no
  fresh run reproduces them, and the evidence view deliberately does not
  compare them (documented in `evidenceView`'s javadoc).
- `JavacResolverAccuracyTest.annotationAndVarargsParameterTypesUseJavacNotTextualHeuristics`
  still pins both the javac resolver and the live textual heuristic — that
  is live machinery, out of #152's scope by the issue's own list.
