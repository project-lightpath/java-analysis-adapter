# PLAN-118 — #116 close-out batch: orphan `--attestation-output` (#118), make guard subshell quirk (#119), README heap text (#120)

Branch `issues-118-120-closeout-batch`, base origin/main @ 2634cb9
(PR #117 merged). One PR covering all three issues (owner decision);
#121 (demo-repo guide link) is cross-repository and EXCLUDED.

## Preflight facts (verified on this checkout)

- `ManualAnalysisMain.options` accepts `attestation-output` as a known
  flag; `run` reads it only inside the `if (attestationPath != null)`
  branch → an orphan value never fails validation (issue #118 defect).
- Makefile `manual-analysis`: the ATTESTATION pairing guard sits AFTER
  the two Maven build lines and its `exit 2` runs in a `( … )` subshell
  inside the `if` body, so it does not abort the recipe (issue #119
  defect). The recipe also only forwards `--attestation-output` inside
  the `if [ -n "$(ATTESTATION)" ]` branch, so an orphan
  `ATTESTATION_OUTPUT` via make is silently dropped (issue #118's make
  half — a CLI-side fix alone CANNOT cover it).
- Makefile `adapter-test` floor on main: **1128** (`SurefireTestCounter
  1128`), not the 1096 recorded in RESOLUTION-116 (main moved).
- README.md:31 says "about 3 GB of heap per slot"; Makefile sizes
  `-Xmx$(($(ADAPTER_TEST_PARALLELISM) * 1536))m` = 1.5 GB/slot.
- AGENTS.md commit convention (updated on main after #114):
  RED_nn / GREEN_nn / REFACTOR_nn / EVIDENCE_nn; EVIDENCE carries the
  floor raise and gate receipts. Gates: `make adapter-test`,
  `make java-lint`, `make evidence-validate` (restored gate).
- Probe receipts P1b/P10 (RESOLUTION-116) establish current behavior;
  re-probed fresh here (R-probes below) — never verify shell behavior
  by inspection.

## Design decisions

- **D1 (#118, CLI)**: reject the orphan in `ManualAnalysisMain.options`
  at parse time — after the known-flag/duplicate checks, before any
  caller sees the map. Rationale: `options()` is the single validation
  chokepoint (all flags fail-closed there), it runs before context
  load / scan / any output write, and it is directly unit-testable
  without a scratch fixture. Message:
  `argument --attestation-output requires --attestation` (names the
  orphan, names the missing pair — same shape as the
  duplicate/unknown rejections). `run()` needs no change: it calls
  `options(args)` first.
- **D2 (#118, make)**: the recipe drops an orphan `ATTESTATION_OUTPUT`
  before the CLI ever sees it, so the make guard must reject BOTH
  half-set directions, not just `ATTESTATION` without
  `ATTESTATION_OUTPUT`. Guard message covers both:
  `ATTESTATION and ATTESTATION_OUTPUT must be passed together`.
- **D3 (#119)**: move the pairing guard to its own recipe line BEFORE
  the Maven build lines (next to CONTEXT/OUTPUT), in non-subshell
  `|| { echo … >&2; exit 2; }` form. Each make recipe line is its own
  shell, so the group's `exit 2` fails the line and aborts the recipe
  → fast, clear failure with no wasted build. The in-recipe guard
  after the build is removed (superseded).
  **Behavior change / blast radius** (commit message will state it):
  previously the guard printed but the recipe continued to a
  two-message CLI failure after a full Maven build; now make aborts
  immediately with the single guard message. No scan-global
  diagnostics involved (Makefile-only); the AGENTS.md diagnostic
  blast-radius rule is honored by documenting this recipe blast
  radius in the commit message and RESOLUTION-118.
- **D4 (#120)**: README "about 3 GB" → "about 1.5 GB of heap per slot"
  (matches Makefile `1536` MB/slot and its 2026-11 re-measurement
  comment). One-line doc change.
- **D5 (user-guide accuracy)**: PR #117's guide text becomes stale:
  - Step 2 pairing paragraph ("paired in one direction only … orphan
    silently ignored") → both directions now rejected (CLI exit 1 /
    make exit 2).
  - "When something goes wrong": the guard entry loses the
    two-message subshell note (now fast-fail, pre-build); the CLI
    rejection list gains the orphan pairing; the Reference flag gloss
    "only read when `--attestation` is set" → "must be paired with
    `--attestation`".
- **D6 (test cells)**: RED cells in `ManualAnalysisMainTest`
  (equivalence matrix for the pairing, derived from the flag surface):
  1. orphan `--attestation-output` without `--attestation` → rejected
     naming both flags (the #118 cell);
  2. the accepted-pair cell `everyKnownOptionIsAccepted` (all four
     flags) must STAY green (existing cell, zero edits);
  3. `--attestation` without `--attestation-output` at the `options`
     level parses fine (that direction is `run`'s `required()` +
     make-guard concern — pinned so the parser does not over-reject).
  Expected floor: 1128 + 2 = 1130.

## Implementation steps

1. Baseline gates on main: `make adapter-test` (expect 1128),
   scratch-probe current orphan behavior both paths (receipts R1/R2).
2. Commit RED_118: D6 cells 1 and 3 (cell 1 fails, cell 3 passes —
   documented in the message as a guard against over-rejection).
3. Commit GREEN_118: D1 fix in `options`. Probe R3: direct CLI orphan
   → exit 1 `manual Java analysis failed: argument
   --attestation-output requires --attestation`, no scan output.
4. Commit Makefile change (D2+D3) and README change (D4) + user-guide
   updates (D5). Probes:
   - R4: `ATTESTATION=m.json` only → make exit 2, ONLY the guard
     message on stderr, NO Maven output (fast-fail receipt);
   - R5: `ATTESTATION_OUTPUT=chain.json` only via make → make exit 2
     guard message (orphan now covered at make level too);
   - R6: full pair via make → still succeeds, chain written
     (regression receipt, cf. P8).
5. Gates: `make adapter-test` (expect ≥1130, floor raise in EVIDENCE
   commit), `make java-lint`, `make evidence-validate`.
6. Commit EVIDENCE_118: floor 1128→1130, gate + probe receipts, and
   `docs/resolutions/RESOLUTION-118.md` (batch receipts for
   #118/#119/#120).
7. Adversarial review loops (plan pre-review before implementation;
   implementation review after), Engram-grounded subagents, until no
   new addressable findings.
8. PR base `main`, head `issues-118-120-closeout-batch`, "Closes #118,
   Closes #119, Closes #120"; `@coderabbitai full review` after
   pushing; monitor CI + CodeRabbit; rebase if PR #58 lands mid-flight.

## Out of scope

- #121 (demo-repo README link, cross-repository).
- Any change to `run()`'s attestation ordering (facts document written
  before attestation analysis — documented, unchanged).
- The CONTEXT/OUTPUT guards' own subshell form: each is a standalone
  recipe line, so its `exit 2` already aborts make (verified by P1a).
  Changing them is cosmetic churn.

## Confidence

0.88. Risks: (a) shell/make guard semantics — mitigated by mandatory
empirical re-probes R4–R6; (b) PMD may flag the Makefile-adjacent Java
change placement — will keep `options()` behavior-identical in shape
and document any forced placement; (c) floor drift if main moves
(PRM #58) — rebase and re-read the floor before EVIDENCE.
