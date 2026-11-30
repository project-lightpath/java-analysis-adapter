# PLAN-97/#98 — Reject unknown CLI options; forward the attestation flags

Issues: project-lightpath/java-analysis-adapter#97, #98 (filed from the
demo-kit build, 2026-11-30). Branch: `issue-97-cli-option-validation`
from `origin/main` @ `4d65de6`, rebased once (the #89 merge moved the
floor 898 → 920 mid-flight; resolved to 923).

## Problem

- **#97**: `ManualAnalysisMain.options()` accepted ANY `--name=value`
  and silently dropped names it did not read. Probe-verified: a pre-#83
  checkout printed `manual Java analysis passed` while silently
  ignoring `--attestation` — a typo'd or version-mismatched flag looks
  like success (the "incomplete scan must be visible" defect class in
  CLI form).
- **#98**: the `make manual-analysis` target — the documented manual
  entry point — could not forward the #83 attestation flags at all.

## Design (small; one plan round, reviewed by the implementation-review
subagent that also found the gaps folded in below)

1. `options()` validates against an allow-list (`context`, `output`,
   `attestation`, `attestation-output`); an unknown name fails fast
   with the full raw argument and the sorted valid list. Made
   package-private for testability (the RED compile stub).
2. An orphaned `--attestation-output` without `--attestation` is
   rejected (review finding 1 — the companion alone was silently
   dropped, the exact #97 defect class inside the fix).
3. The Makefile target gains `ATTESTATION` / `ATTESTATION_OUTPUT`
   passthrough; the companion-required guard mirrors the CLI rule;
   the flags reach the java invocation through `set --` + `"$@"` so
   paths with spaces stay correctly quoted (review finding 2 — the
   first cut's unquoted accumulator word-split).

## Test matrix (`ManualAnalysisMainTest`)

- Unknown option rejected with the FULL sorted valid list (not a
  substring — review finding 4).
- Every known option accepted.
- Non-option and empty arguments still rejected (pre-existing rules).
- Orphaned `--attestation-output` rejected (review finding 1, red-first).

The Makefile guard has no automated lane (the repo has no Makefile
test target); pinned by the shell probe receipt in RESOLUTION-97.

## Sanctioned existing-test edits

None.
