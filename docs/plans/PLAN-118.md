# PLAN-118 — #116 close-out batch: orphan `--attestation-output` (#118), make guard subshell quirk (#119), README heap text (#120)

Branch `issues-118-120-closeout-batch`, base origin/main @ 2634cb9
(PR #117 merged). One PR covering all three issues (owner decision);
#121 (demo-repo guide link) is cross-repository and EXCLUDED.

## Preflight facts (verified on this checkout)

- `ManualAnalysisMain.options` accepts `attestation-output` as a known
  flag; `run` reads it only inside the
  `if (attestationPath != null && !attestationPath.isBlank())` branch
  (`isBlank()` is defensive dead code post-trim — `options()` trims
  values and rejects empty ones) → an orphan value never fails
  validation (issue #118 defect).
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
- **D3 (#119)**: move the pairing guard BEFORE the Maven build lines
  (next to CONTEXT/OUTPUT), as two standalone `@`-prefixed recipe
  lines in non-subshell `|| { echo … >&2; exit 2; }` form, mirroring
  the CONTEXT/OUTPUT style. Exact lines:
  ```make
  @test -z "$(ATTESTATION)" || test -n "$(ATTESTATION_OUTPUT)" || { echo 'ATTESTATION and ATTESTATION_OUTPUT must be passed together' >&2; exit 2; }
  @test -z "$(ATTESTATION_OUTPUT)" || test -n "$(ATTESTATION)" || { echo 'ATTESTATION and ATTESTATION_OUTPUT must be passed together' >&2; exit 2; }
  ```
  Semantics: each line is its own shell; a non-zero exit fails the
  line and aborts make → fast, clear failure with no wasted build.
  The BOTH-EMPTY case passes both lines (plain ATTESTATION-less runs
  stay supported, user-guide:102-107). Make expansion inside the
  double quotes is space-safe; `$`-containing values are mangled by
  make expansion (pre-existing documented ADVISORY-class quirk,
  unchanged residual — ATTESTATION paths are file paths, same as
  CONTEXT/OUTPUT). The in-recipe guard after the build is removed
  (superseded). Probe-verified per R4/R5/R6 — never verified by
  inspection. The leading recipe TAB is part of each line (make
  fails with "missing separator" without it). Values containing `"`
  or `$` are outside the supported path surface — the residual
  enumeration covers every manifestation of the quoting weakness
  (parity with the pre-existing CONTEXT/OUTPUT guards' exposure),
  not just `$`.
  **Behavior change / blast radius** (commit message will state it):
  previously the guard printed but the recipe continued to a
  two-message CLI failure after a full Maven build; now make aborts
  immediately with the single guard message, in both half-set
  directions. No scan-global diagnostics involved (Makefile-only);
  the AGENTS.md diagnostic blast-radius rule is honored by
  documenting this recipe blast radius in the commit message and
  RESOLUTION-118.
- **D4 (#120)**: README "about 3 GB" → "about 1.5 GB of heap per slot"
  (matches Makefile `1536` MB/slot and its 2026-11 re-measurement
  comment). One-line doc change.
- **D5 (user-guide accuracy)**: PR #117's guide text becomes stale:
  - Step 2 pairing paragraph ("paired in one direction only … orphan
    silently ignored") → both directions now rejected: make exits 2
    with the guard message before any build; the direct CLI exits 1
    with `manual Java analysis failed: argument
    --attestation-output requires --attestation` for the orphan
    direction.
  - "When something goes wrong": the make-guard bullet is rewritten
    in full — new message text (`ATTESTATION and ATTESTATION_OUTPUT
    must be passed together`), both half-set directions, and it now
    fires pre-build like CONTEXT/OUTPUT (no Maven output, no
    follow-on CLI message). New bullet text:
    "`ATTESTATION and ATTESTATION_OUTPUT must be passed together` —
    make pairing guard, before any build runs, in either half-set
    direction (either variable without the other)."
  - The CLI rejection list (guide:256-261) gains the orphan pairing;
    the Reference flag gloss "only read when `--attestation` is set"
    → "must be paired with `--attestation`".
- **D6 (test cells)**: RED cells in `ManualAnalysisMainTest`
  (equivalence matrix for the pairing, derived from the flag surface):
  1. orphan `--attestation-output` without `--attestation` → rejected
     naming both flags: the test asserts the message contains
     `--attestation-output` AND `requires --attestation` (the #118
     cell);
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
   documented in the message as a guard against over-rejection). The
   full suite is expected-failing at RED, so the adapter-test gate is
   exempt at this commit by TDD definition; java-lint still runs
   (test code must lint clean).
3. Commit GREEN_118: D1 fix in `options`. Probe R3: direct CLI orphan
   → exit 1 `manual Java analysis failed: argument
   --attestation-output requires --attestation`, no scan output.
   **Gates immediately after GREEN_118** (AGENTS: gates after every
   item): `make adapter-test` (expect 1130) + `make java-lint`.
4. Commit GREEN_119: Makefile change (D2+D3, exact lines above). No
   RED_119 exists BY DESIGN — the make recipe is not JUnit-reachable;
   the red evidence is probe-based (RESOLUTION-116 P1b/P10 + step-1
   re-probes R1/R2), and the GREEN_119 commit message states this.
   Commit DOCS_118_120: README change (D4) + user-guide updates (D5)
   — grep-able labels; the series RED/GREEN/EVIDENCE stays intact
   and the non-TDD items carry their own labels with one-line
   justifications (make recipe behavior change; doc corrections).
   Per-item gate disposition for steps 3-4: `evidence-validate` is
   deferred to step 5 — no evidence receipts exist before
   EVIDENCE_118 — and the Makefile/docs changes of step 4 are not
   exercised by adapter-test/java-lint; they are verified by the
   R4-R6 probes instead. adapter-test + java-lint DO run after
   GREEN_118 (step 3) and after the batch head (step 5).
   Probes after both commits:
   - R4: `ATTESTATION=m.json` only → make exit 2, ONLY the guard
     message on stderr, NO Maven output (fast-fail receipt);
   - R5: `ATTESTATION_OUTPUT=chain.json` only via make → make exit 2
     guard message (orphan now covered at make level too);
   - R6: full pair via make → still succeeds, chain written
     (regression receipt, cf. P8).
5. Full gates again on the batch head: `make adapter-test` (expect
   ≥1130), `make java-lint`, `make evidence-validate`.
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
