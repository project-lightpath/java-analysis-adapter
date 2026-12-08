# PLAN-152 — remove the textual ServiceLoader resolver rollback residue and the dead `flpath.java.resolver` flag

Issue: #152. Base: `origin/main` @ `dcb79f4e` (worktree `issue-152-remove-textual-resolver`).

## 0. Verified ground truth (preflight, 2026-12-08)

Re-verified against the current tree, not the issue text:

- **F1.** No production code reads or writes `flpath.java.resolver`. The only
  `flpath.*` property read in `src/main` is `flpath.java.symbolindex`. The
  textual ServiceLoader resolver itself was already deleted (FLPATH-5142,
  `docs/flpath-5142-textual-removal.md`); production fails closed
  (`JavacServiceLoaderSiteResolver.sites()` returns `Optional`, no textual
  fallback).
- **F2.** `flpath.java.resolver` references in `src/` exist in exactly two
  files: `JavacServiceLoaderSiteResolverTest` (lines 31–46, the
  `textualRollbackFlagNoLongerDisablesJavac` save/set/restore block) and
  `JavacResolverAccuracyTest` (the #163 flag-guard lane:
  `RESOLVER_FLAG`/`FLAG_GUARD_SENTINEL`, `FlagGuardMain`, `FlagGuardReport`,
  `runFlagGuard`, `flagGuardScanner`, `canarySites`,
  `harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`).
- **F3.** The issue's claim of residue in `ServiceLoaderEndToEndTest` javadoc
  and `docs/user-guide.md` is STALE: neither mentions the flag today. The only
  doc mentions are in `docs/plans/*` and `docs/resolutions/*` (history — they
  stay, per the issue).
- **F4.** `TextualShapeBaseline` (test-only) implements the `LIVE_TEXTUAL`
  baseline arm for the annotation/type-shape families (AN/AA/TU/TS cells): it
  re-runs live production textual heuristics
  (`SourceMetadataScanner.parameterType`/`parseAnnotation`/
  `stripComments`/`maskStringLiterals`) and pairs them with javac facts. It is
  wired through `JavacResolverCell.TextualProbe`, `BaselineMode.LIVE_TEXTUAL`,
  `JavacResolverFixtureCatalog.shapeCell`/`probe`, and
  `JavacResolverAccuracyHarness.baseline()`.
- **F5.** The frozen records stay intact and keep their guards:
  `spike/results/javac-symbol-resolver-observation.json` (103 cells; the
  AN/AA/TU/TS cells carry textual baseline facts with `owner="textual"`),
  `spike/results/javac-symbol-resolver-textual-baseline.json` (FROZEN arm data
  for the ServiceLoader families), and
  `spike/results/javac-symbol-resolver-observation-25.json` (independent
  `Java25ResolverAccuracyTest` lane — no textual baseline, no flag; untouched).
- **F6.** Out of scope, live production machinery, NOT touched:
  `SourceMetadataScannerTextLayer01/02/03`,
  `JavacFrameworkQualifierFamilies.TEXTUAL_ANNOTATION_NAME`,
  `SourceMetadataScanner.parameterType` and friends,
  `JavacServiceLoaderSiteResolver` javadoc ("there is no textual fallback" —
  accurate current behavior), and the
  `annotationAndVarargsParameterTypesUseJavacNotTextualHeuristics` unit test
  (direct pins of live machinery on both sides, not part of the harness
  comparison lane).
- **F7.** No diagnostics are added or removed anywhere; production behavior is
  unchanged, so there is NO scan-global certainty blast radius in this change.

## 1. Change

Test-and-docs-only removal; zero production edits.

### 1.1 Tombstone guard (RED first)

New test `ResolverFlagRemovalTest` (in
`src/test/java/com/projectlightpath/analysis/java/`): walks `src/`
recursively plus the current-behavior docs (`README.md`, `AGENTS.md`, and
the top-level documents under `docs/`) and asserts the literal rollback-flag
name appears nowhere. The needle is composed at runtime
(`"flpath.java." + "resolver"`) so the guard's own source is not a
self-match; `docs/plans` and `docs/resolutions` are deliberately NOT scanned
(history records keep their mentions, per the issue). The guard's javadoc and
assertion messages must also avoid spelling the flag contiguously (review
round 1, finding 5). Working-directory precedent: `ManualAnalysisMakeRecipeTest`
already reads repo-root files under surefire; the guard fails fast with an
explanatory message when the expected roots are missing so a future CWD change
fails visibly (review round 1, finding 4 — the `tools/java-lint-maven-plugin`
module runs its tests under a different CWD, irrelevant only because this
guard lives in the adapter module, which is the repo root). Business rationale: a dead rollback flag is undocumented
configuration surface (OWASP ASVS V14.1 build/deploy surface minimization;
SOC2 CC6.1 / FedRAMP CM-7 least-functionality hygiene) — once removed, its
reintroduction must fail a gate, not pass silently.

This replaces the tombstone role of
`textualRollbackFlagNoLongerDisablesJavac`: pinning "the flag is ignored" is
meaningless once the flag no longer exists, and keeping it would keep the
flag's name alive in `src/` — the exact residue the issue removes. The
history stays in RESOLUTION-16/163 and this plan.

### 1.2 Flag residue removal

- `JavacServiceLoaderSiteResolverTest`: delete the
  `textualRollbackFlagNoLongerDisablesJavac` test (whole method, including the
  save/set/restore block).
- `JavacResolverAccuracyTest`: delete the #163 flag-guard lane —
  `harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`, `FlagGuardMain`,
  `FlagGuardReport`, `runFlagGuard`, `flagGuardScanner`, `canarySites`,
  `newFamilyCells`, `RESOLVER_FLAG`, `FLAG_GUARD_SENTINEL`, and the now-unused
  imports. Rationale (review round 1, finding 2): the guarded property —
  "the production default scan answers and is unchanged across a harness run
  while the flag is set" — becomes unstateable once the flag is deleted (no
  code can name it; the tombstone enforces that), so the guard is deleted
  rather than "subsumed" by `freshRunsProduceIdenticalFacts`, which compares
  two harness runs to each other, not the production default scan.

### 1.3 TextualShapeBaseline + textual probes removal

- Delete `TextualShapeBaseline.java`.
- `JavacResolverCell`: remove the `textualProbes` component, the
  `TextualProbe` record, and the `LIVE_TEXTUAL` enum value (FROZEN and NONE
  stay); update `alignedTo` and the javadoc.
- `JavacResolverFixtureCatalog`: remove the probe imports, the `probe()`
  helper, the `probes` parameter of `shapeCell` (shape cells become
  `BaselineMode.NONE`), and every `List.of(probe(...))` argument at the
  shape-cell call sites. The fixtures' Java sources and expectations are
  untouched — only the textual-probe pairing data goes.
- `JavacResolverAccuracyHarness`: remove the `LIVE_TEXTUAL` branch of
  `baseline()`; update its javadoc. The FROZEN arm (ServiceLoader families)
  is untouched.
- `JavacResolverAccuracyTest`:
  - delete `textualDefectsStayPinnedOnNewFamilyCells` (its subject — the live
    textual shape baseline — no longer exists) plus the now-unused
    `NEW_BASELINE_*` sets and `cellsWithMetrics` helper;
  - adapt `committedObservationMatchesAFreshRun`/`evidenceView` to guard the
    frozen record for the JAVAC PATH ONLY on the new-family cells: the fresh
    run no longer produces a live textual baseline there, so those cells'
    `baselineFacts`/`baselineAbstentions`/`baselineMetrics` cannot be compared
    against the frozen record. For the ServiceLoader families the FROZEN arm
    is unchanged and deterministic, so their baseline fields STAY in the
    compared view (review round 1, finding 1: dropping them for all cells
    would remove the only fact-level guard tying the committed record's
    ServiceLoader baseline sections to a fresh run); `baselineTotals` is
    recomputed over the compared (ServiceLoader-family) cells on both sides.
    The frozen textual ServiceLoader baseline remains additionally guarded by
    the untouched `javacPathMeetsGoThresholdsAndTextualBaselineStaysVisible`
    (exact counts + cell sets) and `baselineSelectionEvidenceIsExplicit`.
    This existing-test edit is sanctioned by the issue's acceptance criterion
    ("still guards the frozen baseline record for the javac path").
- `JavacResolverMetricsTest` and the `tooNewReleaseIsBlockedInsteadOfFailingTheGate`
  construction in `JavacResolverAccuracyTest`: drop the removed
  `textualProbes` constructor argument (mechanical arity fix, no behavior
  change; sanctioned here).

Residual closed: PLAN-26's "replicated pattern must stay in sync with both
production sites" obligation dies with `TextualShapeBaseline` — the
replicated `ANNOTATION_TOKEN` pattern is deleted, not left to drift.

### 1.4 Docs

No current-behavior doc mentions the flag (F3), so no doc edits are required.
`docs/plans/*` and `docs/resolutions/*` keep their historical mentions.

## 2. Test-count and coverage accounting

- Removed tests (3): `textualRollbackFlagNoLongerDisablesJavac`,
  `harnessRunLeavesResolverFlagAndDefaultSelectionUnchanged`,
  `textualDefectsStayPinnedOnNewFamilyCells`. Added (1):
  `ResolverFlagRemovalTest` (net −2). Per AGENTS.md there is no count gate
  (SurefireTestCounter was removed; the number of tests is not a quality
  measure) — the decrease is deliberate and documented in the commit message.
  `FlagGuardMain` was a non-JUnit nested class and never counted.
- Coverage: `adapter-coverage` (85.0 business-logic line floor) must be
  re-measured. `TextualShapeBaseline` exercised
  `SourceMetadataScanner.parameterType`/`parseAnnotation`/`stripComments`/
  `maskStringLiterals`, and it was the only DIRECT test exercise of many of
  `parameterType`'s probe shapes (review round 1, finding 3 — "heavily
  covered" is an expectation, not evidence); production callers
  (`JavacOverloadBijection`, `JavacAnnotationAccess`) are covered indirectly
  by other suites, so the floor is expected to hold. The measured value is
  recorded in the EVIDENCE commit. If it drops below the floor, the removal
  is NOT shipped as-is — the gap is investigated and closed with
  behavior-level tests before the EVIDENCE commit.

## 3. Pyramid invariant and control-objective tie

- No production behavior changes, so the existing suite continues to verify
  the adapter's business-level behavior (accurate call facts with explicit
  certainty — the product's core assurance function).
- The one new test is a business-level guard (configuration-surface hygiene),
  not coverage filler: it fails on any reintroduction of the dead flag in
  `src/` or the user guide.
- Unit-test coverage of the changed (test-support) code is exercised by the
  accuracy lane itself; the measured gate is `adapter-coverage`.

## 4. TDD trail

- `RED_152_01` — add `ResolverFlagRemovalTest`; it FAILS on current main
  (the two flag-referencing files exist). No stub needed.
- `GREEN_152_01` — the removal of §1.2 and §1.3; the tombstone goes green;
  full suite green.
- `REFACTOR_152_01` — only if the post-green tree needs behavior-identical
  tidying (e.g. import ordering); otherwise skipped.
- `EVIDENCE_152_01` — gates: `make adapter-test` (0 failures, count change
  documented), `make java-lint` (0 findings), `make adapter-coverage`
  (≥ 85.0 floor, measured value recorded), `make e2e-test` (green), plus
  `make validator-test` untouched-by-construction but run for hygiene.

## 5. Review protocol

Adversarial plan review and change review by fresh independent OpenChamber
sessions (one per round, ownWork), grounded in AGENTS.md + plan/diff, findings
must cite file-and-line evidence, Engram MCP preferred, explicit verdict.
Loop until no new addressable findings. Then PR, `@coderabbitai full review`,
pipeline monitoring, inline disposition.

## 6. Confidence

**0.9.** The removal surface is small, fully enumerated by search, and
test-only; the main risks are (a) the `JavacResolverCell` constructor arity
ripples (mechanical, compiler-caught) and (b) an unexpected coverage drop
(measured before EVIDENCE). The stale issue facts (F3) reduce scope, not
increase risk.
