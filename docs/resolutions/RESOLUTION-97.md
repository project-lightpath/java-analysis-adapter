# RESOLUTION-97/#98 — Unknown CLI options rejected; attestation flags forwarded

Issues: #97, #98. Branch: `issue-97-cli-option-validation`.
Commits: RED_97, GREEN_97/#98, REVIEW_97_1 (the independent review's
findings), EVIDENCE_97.

## What changed

- `ManualAnalysisMain.options()` validates against the allow-list
  (`context`, `output`, `attestation`, `attestation-output`); unknown
  names fail fast with the full raw argument and the sorted valid
  list; an orphaned `--attestation-output` (without `--attestation`)
  is rejected with its own message. `options()` is package-private
  (the RED compile stub).
- `make manual-analysis` forwards `ATTESTATION` / `ATTESTATION_OUTPUT`
  (the companion required when the other is set), reaching the java
  invocation through `set --` + `"$@"` — space-safe quoting.

## GO evidence (gates, this branch, after the rebase onto main @ 4d65de6)

- `make adapter-test`: **924 executions** (default=808, large=1,
  sootup=115; main's floor 920 + 4 test cells — the 3 original plus
  the review round's orphaned-flag cell), zero failures; floor raised
  to 924. (The GREEN
  commit's original receipt read 901/898 — the pre-rebase numbers;
  the rebase onto #89's merge raised the floor to 920 and the final
  receipt is this one.)
- `make java-lint`: PASS, zero new findings.
- `make evidence-validate`: pass.
- Real CLI receipts: `--attestion=typo.json` exits 1 with
  `unknown argument --attestion=typo.json (valid arguments:
  --attestation, --attestation-output, --context, --output)`;
  the attestation passthrough runs the full Lightwell analysis
  end-to-end (3,753 provider facts, 271 framework facts, both
  attested symbols matched).
- Makefile guard probe (shell, this branch): `make manual-analysis
  CONTEXT=... OUTPUT=... ATTESTATION=m.json` without
  `ATTESTATION_OUTPUT` exits 2 with `ATTESTATION_OUTPUT is required
  with ATTESTATION`; with both set, the invocation receives
  `--attestation=... --attestation-output=...` quoted (verified with
  an echo-substituted java stub; space-containing paths survive).

## Mutation checks (executed)

1. Remove the allow-list check ⇒ the unknown-option cell fails
   (options accepts anything again).
2. Remove the orphaned-companion check ⇒ the orphaned-flag cell fails
   (the companion alone is accepted again).
3. Revert the `set --`/`"$@"` quoting to the unquoted accumulator ⇒
   the space-path probe word-splits (documented in the review; the
   probe receipt above is the post-fix pin).

## Review record

Independent adversarial subagent review (CodeRabbit-style,
Engram-grounded): 5 addressable findings, all incorporated in
REVIEW_97_1 — the orphaned `--attestation-output` (MEDIUM, the #97
defect class inside the fix), the unquoted Makefile accumulator
(MEDIUM), the stale gate receipt + missing plan/resolution docs
(MEDIUM — this document), the weak substring assertion (LOW — now the
full sorted list), and the untested Makefile guard (LOW — the shell
probe receipt above). One NIT recorded as residual: duplicate
`--name=value` options last-wins (pre-existing, unchanged).

## Residuals

- Duplicate options: last occurrence silently wins (pre-existing
  `result.put` overwrite; unchanged by this PR).
- The Makefile guard has no automated test lane (no Makefile test
  target exists in the repo); the shell probe receipt is the pin.
