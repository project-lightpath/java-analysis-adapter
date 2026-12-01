# RESOLUTION-118 — #116 close-out batch: orphan `--attestation-output` (#118), make guard subshell quirk (#119), README heap text (#120)

Issues #118, #119, #120 (one PR, owner decision). Branch
`issues-118-120-closeout-batch`, base origin/main @ 2634cb9.
Issue #121 (demo-repo guide link) is cross-repository and excluded.

## What changed

- **#118**: `ManualAnalysisMain.options` rejects an orphan
  `--attestation-output` (without `--attestation`) at flag validation
  — the fail-closed chokepoint reached before context load, scan, or
  any output write — with `argument --attestation-output requires
  --attestation` (CLI exit 1 via the existing `main` catch). The
  reverse direction stays `run()`'s `required()` concern. A REFACTOR
  commit extracts `parseArgument` (PMD forced the helper placement
  after the GREEN fix pushed `options` past the CyclomaticComplexity
  threshold; behavior identical, all cells green).
- **#119 + make half of #118**: the `manual-analysis` recipe's
  ATTESTATION pairing guard moved BEFORE the Maven build lines as two
  standalone non-subshell guard lines rejecting EITHER half-set
  direction with `ATTESTATION and ATTESTATION_OUTPUT must be passed
  together` (make exit 2). Rationale for covering the orphan at make
  level too: the recipe only forwards `--attestation-output` inside
  the `if [ -n "$(ATTESTATION)" ]` branch, so an orphan
  `ATTESTATION_OUTPUT` would be silently dropped before the CLI fix
  could ever see it.
- **#120**: README adapter-test heap text "about 3 GB" → "about
  1.5 GB" (matches `1536` MB/slot Makefile sizing).
- **User guide** (PR #117 accuracy after these fixes): Step 2 pairing
  paragraph, the make-guard troubleshooting bullet, the CLI rejection
  list, and the Reference flag gloss all updated (the orphan is no
  longer "silently ignored"; the guard is no longer a two-message
  post-build failure).

## Probe receipts (session temp dir, scratch fixture, never committed)

Fixture: three-class `demo` app (`Application#main` →
`ServiceImpl#serve`), an `analysis-context.json` mirroring the
`AnalysisContextLoaderTest` handoff shape, a one-symbol
`attestation-manifest.json`.

- **R1** (pre-fix, make): `ATTESTATION_OUTPUT=<chain.json>` only →
  make exit **0**, facts written, chain NOT written (matches
  RESOLUTION-116 P10).
- **R2** (pre-fix, direct CLI): `--attestation-output` without
  `--attestation` → exit **0**, facts written, chain NOT written
  (matches P10).
- **R3** (post-GREEN_118, direct CLI): orphan → exit **1**, `manual
  Java analysis failed: argument --attestation-output requires
  --attestation`, no output file written.
- **R4** (post-GREEN_119, make): `ATTESTATION` only → make exit **2**,
  ONLY the guard message on stderr, zero Maven output lines
  (fast-fail; pre-fix this ran a full Maven build and then failed via
  the CLI's empty-value rejection, cf. P1b).
- **R5** (post-GREEN_119, make): `ATTESTATION_OUTPUT` only → make
  exit **2**, guard message only, zero Maven output lines.
- **R6** (post-GREEN_119, make): full pair → exit **0**, facts +
  chain written, `attestation analysis passed: symbols=1`
  (regression, cf. P8).

## Gates

- `make adapter-test`: 1132 executions, 0 failures (floor raised
  1128 → 1130 in EVIDENCE_118 for the #118 orphan rejection cell and
  the over-rejection guard cell, then 1130 → 1132 in
  REVIEW_118_impl_1 for the flag-precedence ordering cell and the
  orphan×advisory pairwise cell).
  All pre-existing cells green at RED; only the new #118 cell failed,
  as expected. Suite verified green after GREEN_118, after
  REFACTOR_118, and on the batch head.
- `make java-lint`: BUILD SUCCESS, PMD new findings 0, CPD 0. The
  informational "resolved baseline findings: 1" (21 current findings
  vs 22 `config/java-lint-baseline.json` entries) pre-exists on
  origin/main — verified by running PMD on a detached worktree of
  2634cb9 (21 findings there too); a stale duplicate fingerprint in
  the baseline, not touched by this change.
- `make evidence-validate`: green (10 acceptance criteria, 3
  candidates, 10 capability cases, 21 expected relationships, 10
  observed results).

## Review lineage

- Plan review: 3 adversarial subagent rounds (Engram-grounded);
  round 1: 6 findings (2 MEDIUM, 2 LOW, 2 NIT); round 2: 4 findings
  (2 LOW, 2 NIT); round 3: 0 findings, ready for implementation.
  Plan confidence 0.88 → 0.90 after convergence.
- Implementation review round 1 (adversarial subagent, Engram-
  grounded): 4 findings (1 MEDIUM, 1 LOW, 2 NIT), all addressed in
  REVIEW_118_impl_1 — (MEDIUM) AGENTS.md carried the same stale heap
  figure #120 fixed in README (1 GB/slot → 1.5 GB/slot, 1 GB OOMs
  intermittently); (LOW) added the flag-precedence ordering cell
  (unknown flag wins over the orphan pairing check); (NIT) added the
  orphan×advisory pairwise cell; (NIT) reworded "suite green at RED"
  to "all pre-existing cells green at RED". The reviewer verified all
  other callers of `options()`/`run()` (`ManualAnalysisAdvisoryTest`)
  never pass an orphan, so no caller regressed.

## Residuals

- Values containing `"` or `$` passed to make variables are outside
  the supported path surface (pre-existing, parity with the
  CONTEXT/OUTPUT guards; ADVISORY documents the `$` class and is
  environment-only for that reason).
- `run()` still writes the facts document before the attestation
  analysis runs (documented in the guide's failure-ordering note;
  unchanged by design).
