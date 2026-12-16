# RESOLUTION-295 — AnalysisManifest: per-language kind vocabulary

Issue: #295. Branch: `issue-295-constructor-kind`.
Plan: `docs/plans/PLAN-295.md` (converged PLAN-SOUND, confidence 0.95,
after four adversarial review rounds).

## What changed

- `AnalysisManifest.validate()` now validates `kind` against a
  per-language-profile vocabulary (`KINDS_BY_LANGUAGE`: java →
  `[method, constructor]`), with the language check running FIRST so the
  profile lookup always hits a known profile. A missing `language` still
  defaults to the consumer's java target. The vocabulary is an ordered
  `List` so the validation message is deterministic across the JDK 17/25
  lanes; a null `kind` is a validation error, never an NPE.
- The error message names the profile and lists its vocabulary
  (acceptance bullet 2):
  `attestation symbol kind must be one of the java profile vocabulary
  [method, constructor] (kind is a profile-scoped property): <kind>`.
- Join/walk untouched: `Symbol.toAttestationSymbol()` never reads `kind`
  (verified: `kind()` has exactly one production reader, `validate()`).
- `example-analysis-manifest.json` gained the constructor entry
  (`org.yaml.snakeyaml.Yaml`, `<init>`, `()V`) — the CVE-2022-1471
  real-world case. Sanctioned follow-ons: S17 `assertEquals(2→3)` and the
  regenerated `expected-attestation-analysis.json` (third result:
  `no_match` with symbol-naming detail, empty chains/entrypoints/
  unterminated, sorted last; existing results byte-identical).

## TDD record

- `PLAN_295_01..05` — plan + four adversarial review rounds (round 1:
  PLAN-UNSOUND 0.90, S17/golden coupling; round 2: PLAN-UNSOUND 0.88,
  RED-state contradictions; round 3: PLAN-UNSOUND 0.91, M13 pin defeated
  by template wording; round 4: PLAN-SOUND 0.95).
- `RED_295_01` (8d83a489) — cells M9–M16 failing exactly as the plan's
  RED-state table predicted: M9/M10 error on today's kind rejection;
  M11/M12/M13/M15 fail on message assertions; M14/M16 green pre-GREEN
  pinning null-guard and boundary behavior.
- `GREEN_295_01` (430d9232) — minimal `validate()` change + sanctioned
  S17/golden edits.
- `EVIDENCE_295_01` — this record.

## Gates (local, 2026-12-15)

- `make adapter-test` — zero failures across all three executions
  (default 2101 cells, large-archive 332, sootup 2; one transient
  disk-pressure flake in `ServiceLoaderCoverageTest` passed in isolation
  and in the full rerun; disk freed before the receipt run).
- `make java-lint` — PASS (no findings outside the reviewed baseline).
- `make adapter-coverage` runs in CI (merge-blocking, 85% floor); the
  new `validate()` branch is measured. Receipt to be appended from the
  PR pipeline.

## Residuals (documented, not done)

- R1: only the java profile exists; vocabulary scoping is proven with a
  python-only kind (M11/M15), not a real second profile.
- R2: `LanguageProfile` type promotion deferred (PLAN-295 D3) — a second
  language adds a map entry, not a new `if`.
- R3: the VPE mirror is vulnerability-prioritization-engine#53,
  blocked on this issue (VPE#53 proves the FLPATH-5007 fixture ingests).
- R4: out of scope by issue: `relationship` enum, R2 coverage /
  attestation envelope (FLPATH-5202).
