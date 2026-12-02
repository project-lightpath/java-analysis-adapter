# PLAN-112 — manual-analysis: fail-fast argument validation and build-step chaining

Issue #112 (last #97/#98 residual). Branch `issue-112-arg-validation`,
base origin/main @ 3d69434 (PR #122 merge; floor 1132).

## Binding requirements (issue #112)

1. Hoist argument validation above the build steps (mirroring the
   CONTEXT/OUTPUT guards) so a bad invocation fails in seconds, not after
   a full build.
2. Chain the build steps with `&&` through to the java invocation, so a
   failed maven step does not stop… does not let the `if`/java tail run —
   java must not run against stale `target/classes`.
3. Constraint (task brief): the #119 pairing-guard semantics (fail fast,
   both directions) must be preserved — #112 moves validation earlier and
   adds inter-step fail-fast; it must not weaken existing guards.

## Current-state facts (probe-verified this session, scratch dir, main @ 3d69434)

- Requirement 1 is ALREADY satisfied on main: the two #119 pairing-guard
  recipe lines (both directions) and the CONTEXT/OUTPUT guards sit on
  their own `@test` lines (Makefile lines 32–35) BEFORE the MAVEN_BIN
  build line (51). Probe R3/R4: orphan `ATTESTATION` and orphan
  `ATTESTATION_OUTPUT` each fail make exit 2 in ~0.07 s with zero Maven
  output lines. Nothing to hoist; #112 must not weaken this.
- Requirement 2 is NOT satisfied — the live defect. The `&&` chain
  terminates at `set --` (line 55 ends `; \`), and both `fi` lines (58,
  61) end `; \`. In POSIX sh, `A && B; C; D` runs C and D even when A
  fails: a failed `mvn package` or `dependency:build-classpath` skips
  only up to `set --`, then the `if`/java tail runs anyway.
  - Probe R1 (pre-fix): `MAVEN_BIN=/bin/false` (macOS: exit 127, "No
    such file or directory") → the tail still ran: `cat
    target/manual-analysis-classpath.txt` error printed, fake JAVA_BIN
    executed, **make exit 0**.
  - Probe R2 (pre-fix): flaky MAVEN_BIN (call 1 = package, exit 0; call
    2 = build-classpath, exit 1) → exactly 2 maven calls, then the tail
    ran, java executed with a missing classpath file
    (`-cp "target/classes:"`), **make exit 0** — the exact
    "java can run against stale `target/classes`" hazard from the issue.
- History: the `; \` separators pre-date #108 (original recipe 739607e
  used `;` everywhere; 5759406 fixed only the MAVEN_BIN/JAVA_BIN/package/
  classpath links on Nov 5). #108 review round 2 filed #112 point 2
  against this shape; #119 (PR #122) fixed only the guard placement
  half. No test locks any of it — `rg "manual-analysis|Makefile"
  src/test/java` is empty; #119's session explicitly shipped no RED
  ("the make recipe is not JUnit-reachable"). That gap is why this
  defect class survived two review cycles.

## Changes

### RED_112 — lock test (fails on current main)

New `src/test/java/com/projectlightpath/analysis/java/ManualAnalysisMakeRecipeTest.java`
reading the repo-root `Makefile` (surefire user.dir = module basedir)
and asserting the structural contract of the `manual-analysis` recipe:

- C1 `argumentGuardsPrecedeBuildSteps`: the CONTEXT-required,
  OUTPUT-required, and both ATTESTATION pairing-guard `@test` lines all
  appear before the first build line (the `MAVEN_BIN=` assignment).
  Fail-fast follows from standalone-line placement (each recipe line is
  its own shell, so a non-zero line aborts make) — this is the cell that
  locks the #119/#112 ordering semantics.
- C2 `pairingGuardsKeep119Form`: each pairing guard is its own recipe
  line in `|| { echo …; exit 2; }` brace-group form. Rationale
  (corrected per plan review F1): this is a TEXTUAL FORM lock on the
  shipped #119 shape, not the source of fail-fast — a standalone
  subshell line would also abort make (the CONTEXT/OUTPUT guards use
  that form); pre-#119 non-abortion came from the guard living inside a
  `;`-chained post-build line, which C1 now forbids. The form lock keeps
  the two pairing guards visually and structurally identical to each
  other and to the documented RESOLUTION-118 recipe.
- C3 `buildChainIsFailFastThroughToJava`: operational criterion — parse
  the recipe lines from the MAVEN_BIN line through the java
  (`ManualAnalysisMain`) line; track `if [` / `fi` nesting; a line whose
  first token is `fi` decrements depth first and is then evaluated at
  the resulting depth (equivalently: only lines strictly between `if`
  and its `fi` are exempt); a line whose first token is `if` opens a
  depth and is itself exempt — it is terminated by `; then \`, which is
  not chainable — and increments depth after evaluation; lines whose
  first non-`@`, non-whitespace character is `#` (recipe comments) are
  skipped entirely. Every
  remaining depth-0 line except the final java line must end `&& \`.
  The if-body `set -- "$@" …; \` lines (Makefile 57/60) are therefore
  exempt and must keep their `; \` form; the GREEN comment extension
  lands in the existing pre-build comment block (Makefile 36-50), not
  inside the build tail.
- Anchor discipline (per review F3/F5, repo precedent
  `SurefireTestCounterTest.fileAtReportsPathFailsLoudlyNamingThePath`):
  the test fails loudly, naming the missing anchor, when the
  `manual-analysis:` target header, the MAVEN_BIN build line, the java
  `ManualAnalysisMain` line, or any of the four guard lines is absent —
  no vacuous pass. `Path.of("Makefile")` absence likewise fails loudly.

RED state: C3 fails on current main (`set -- …; \` and `fi; \`); C1/C2
pass and act as locks. Mutation checks (scratch worktree, never
committed): M1 `&& \`→`; \` on the set-line → C3 fails; M2 same on a
`fi` → C3 fails; M3 move a pairing guard below the classpath line → C1
fails; M4 wrap a guard exit in a subshell → C2 fails. Gates at RED
(AGENTS per-item rule): `make java-lint` and `make evidence-validate`
green; `make adapter-test` expected-red exactly at C3 (count 1135, one
intended failure), fully green at GREEN.

### GREEN_112 — minimal Makefile fix

In the `manual-analysis` recipe tail, change the three depth-0 `; \`
separators to `&& \`: after `set -- --context=… --output=…`, after the
ATTESTATION `fi`, and after the ADVISORY `fi`. Extend the recipe's
comment block to state the fail-fast chaining contract (#112) and that
the `&&` chain now reaches the java invocation. No guard lines change.
Also bump the adapter-test floor at Makefile:24
(`SurefireTestCounter 1132` → `1135`) — the Makefile is touched twice
(recipe + counter); per review F4 this edit belongs to EVIDENCE_112
with the observed count, raised from the observed run.

Behavior notes: `if …; fi && cmd` is valid POSIX sh (false condition →
`fi` returns 0 → chain continues), `set --` cannot fail, so the only
behavior change is the intended one: any failed build step (or
bootstrap) aborts the recipe before java, and make reports the failure
instead of exiting 0. The #119 guard lines are untouched (requirement 3).

### EVIDENCE_112 — gates + probe receipts

- `make adapter-test`: expect 1132 + 3 = 1135 executions, 0 failures;
  floor raised 1132 → 1135.
- `make java-lint`: 0 new findings.
- `make evidence-validate`: green.
- Probe receipts (scratch, session temp dir, never committed) recorded
  in `docs/resolutions/RESOLUTION-112.md`:
  R1/R2 pre-fix build-failure tail-run (above); R5/R6 post-fix: same
  MAVEN_BIN overrides → make exit non-zero, fake JAVA_BIN never invoked;
  R3/R4 guard fast-fail unchanged pre/post (regression). Also one line
  noting the downstream beneficiary (review F6): `spike/scripts/
  run-manual-integration.sh:53` runs `make manual-analysis` under
  `set -euo pipefail`; pre-fix a build failure exited make 0 and the
  script proceeded to validate stale facts — post-fix it aborts.

### Docs

`docs/resolutions/RESOLUTION-112.md` (this plan's resolution record;
probe receipts, disposition of issue point 1 as already-satisfied-by-
#119 with proof, and the lock-test rationale).

## Out of scope

- Shell-quoting of `$(ATTESTATION)` etc. inside the recipe (make-variable
  expansion into shell) — pre-existing documented contract shape, same
  class as `--context="$(CONTEXT)"`; not an #112 requirement.
- Recipe echo (build lines are not `@`-silenced) — cosmetic, pre-existing.
- Any CLI-side change: `ManualAnalysisMain` already validates flags
  before work (#97/#118).

## Residuals / risks

- The lock test asserts recipe TEXT (structure), not executed behavior:
  running `make` from JUnit is not viable in this suite (bootstrap-maven,
  network). Text-shape + mutation receipts is the strongest automatable
  lock; behavior is covered by probe receipts.
- Brittleness: legitimate future recipe edits that add a top-level `; \`
  separator will fail C3 by design (that is the contract being locked).

## Confidence

0.88 — root cause probe-proven on main; fix is three separator edits with
POSIX-valid forms; lock-test design has four mutation anchors; main
uncertainty is reviewer taste on a text-shape test (precedent: #119
shipped no test at all, which is the gap this closes).
