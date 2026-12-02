# RESOLUTION-112 — manual-analysis: fail-fast build-step chaining (+ recipe contract lock)

Issue #112, the last #97/#98 residual. Branch `issue-112-arg-validation`,
base origin/main @ 3d69434 (PR #122 merge). Closes #112.

## Disposition of the two issue points

1. **"Hoist argument validation above the build steps"** — already
   satisfied on main before this PR, by #119 (PR #122): the CONTEXT and
   OUTPUT guards and both directions of the ATTESTATION pairing guard
   are standalone `@test` recipe lines (Makefile 32–35) before the
   MAVEN_BIN build line. This PR preserves them unchanged and adds a
   regression lock (C1/C2 below) so they cannot silently regress.
   Probe receipts R3/R4.
2. **"Chain the build steps with `&&` through to the java invocation"**
   — was live on main and is fixed here. The `&&` chain terminated at
   `set --`; the `; \` after it and after both `fi` lines meant a failed
   bootstrap/package/classpath step skipped only up to `set --` and the
   `if`/java tail still ran, with make exiting 0 (POSIX sh: `A && B; C`
   runs C when A fails). Java ran against stale `target/classes` and a
   missing classpath file. Probe receipts R1/R2 (pre-fix), R5/R6 (post).

## What changed

- `Makefile` (manual-analysis recipe): the three depth-0 `; \`
  separators — after `set -- --context=… --output=…`, after the
  ATTESTATION `fi`, after the ADVISORY `fi` — become `&& \`. If-openers
  keep their mandatory `; then \`; if-body `set --` lines keep their
  `; \`; the #119 guard lines are untouched. Comment block extended with
  the fail-fast chaining contract.
- `Makefile` (adapter-test): floor raised 1132 → 1135 for the three new
  lock-test cells.
- New `ManualAnalysisMakeRecipeTest` (3 cells):
  - **C1** `argumentGuardsPrecedeBuildSteps` — CONTEXT/OUTPUT guards and
    both pairing guards precede the MAVEN_BIN build line (the #119/#112
    ordering semantics; fail-fast follows from standalone-line
    placement).
  - **C2** `pairingGuardsKeep119Form` — pairing guards keep the `|| { echo
    …; exit 2; }` brace-group form. Textual form lock only: a standalone
    subshell line would also abort make (the CONTEXT/OUTPUT guards use
    that form); pre-#119 non-abortion came from `;`-chained post-build
    placement, which C1 forbids.
  - **C3** `buildChainIsFailFastThroughToJava` — depth-0 recipe lines
    from MAVEN_BIN through the `ManualAnalysisMain` invocation all end
    `&& \` (if-openers and if-bodies exempt; a `fi`
    decrements depth first and is then evaluated; comment lines inside
    the chain are violations — M5). Loud anchor failures
    throughout (target header, build line, java line, all four guards,
    Makefile path) — no vacuous pass.
- The recipe is text, not executed behavior, and running `make` from
  JUnit is not viable in this suite (bootstrap-maven, network); the
  cells assert structure and behavior is covered by the probe receipts.

## Mutation receipts (scratch, session temp dir, never committed)

Single-class runs (`-Dtest=ManualAnalysisMakeRecipeTest`) against
in-place mutated Makefile copies, reverted after each run:

- **M1** `set --` line `&& \` → `; \` → C3 fails, naming exactly that line.
- **M2** ATTESTATION `fi && \` → `fi; \` → C3 fails, naming exactly that line.
- **M3** one pairing guard moved below the classpath line → C1 fails
  with the ordering message (C3 also flags the misplaced guard).
- **M4** one pairing guard's brace group wrapped in `( … )` → C2 fails,
  quoting the mutated line.
- **M5** (implementation-review round 1, F1) a `@#` comment line
  inserted inside the build chain → C3 fails: comment lines are not
  allowed inside the build chain (a recipe comment splits the logical
  line and can break fail-fast); comments belong in the pre-build block.
- **M6** (CodeRabbit PR #124 round 1) `set -- …; true && \` — a
  within-line `;` before a trailing `&& \` continuation, which the
  suffix check alone accepted while the `;` re-opened execution after a
  failed earlier step → C3 fails: within-line `;` separators are not
  allowed in depth-0 chain lines (if-openers' `; then` remain exempt).

## Probe receipts (scratch, session temp dir, never committed)

Fake `JAVA_BIN` touches a marker file; `MAVEN_BIN` overridden per probe.
`MAVEN_BIN=/usr/bin/false` forces the package step to fail; a flaky
maven script exits 0 on call 1 (package) and 1 on call 2
(build-classpath).

- **R1** (pre-fix): `MAVEN_BIN=/bin/false` (macOS: exit 127) → `if`/java
  tail ran (`cat target/manual-analysis-classpath.txt` error printed,
  fake java executed), **make exit 0**.
- **R2** (pre-fix): flaky maven, exactly 2 calls → tail ran, fake java
  executed with a missing classpath file, **make exit 0** — the issue's
  "java can run against stale `target/classes`" hazard.
- **R3** (pre- and post-fix, unchanged): orphan `ATTESTATION` → make
  exit 2, ~0.07 s, zero Maven output lines (the #119 fast-fail).
- **R4** (pre- and post-fix, unchanged): orphan `ATTESTATION_OUTPUT` →
  make exit 2, guard message only.
- **R5** (post-fix): `MAVEN_BIN=/usr/bin/false` → **make exit 2**, fake
  java never invoked.
- **R6** (post-fix): flaky maven, exactly 2 calls → **make exit 2**,
  fake java never invoked.

## Downstream beneficiary

`spike/scripts/run-manual-integration.sh` runs `make manual-analysis`
under `set -euo pipefail`; pre-fix, a build failure exited make 0 and
the script proceeded to its step-3 validation against stale facts.
Post-fix it aborts correctly.

## Gates (head of EVIDENCE_112)

- `make adapter-test`: 1135 executions, 0 failures (floor 1132 → 1135).
- `make java-lint`: 0 new findings.
- `make evidence-validate`: green.

## Residuals

- Values containing quotes/backslashes in make variables expand into
  the recipe shell — pre-existing documented contract shape
  (user-guide), unchanged by this PR.
- The lock test constrains recipe text: a future legitimate top-level
  `; \` separator in the build chain fails C3 by design (that is the
  contract); a future fifth guard line is unconstrained until the test
  is updated; C1's guard lookup resolves the first matching line, so a
  copy-pasted duplicate guard below the build would not be flagged
  directly (the pairing guards are protected by the exactly-two anchor
  count); `firstToken` normalizes only trailing `;`/`\`, so hypothetical
  `else`/`elif` lines would be treated as ordinary body lines (none
  exist; the balanced-if assertion still applies).
