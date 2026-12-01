# PLAN-116 — Consolidated user guide for the adapter CLI

Issue: #116 (filed from #108 close-out). Branch `issue-116-user-guide`
from origin/main @ b9d4064 (PR #113 merged). Documentation-only work.

## Problem

Users assemble the CLI picture from three places: `README.md` (build targets
only), `docs/flpath-5002-java-adapter.md` § "Manual VPE integration" →
"Running the manual command directly" (the current canonical invocation doc,
added 874c1df), and the external demo repo README. No user's guide exists.

## Goal

A single `docs/user-guide.md` that is the source of truth for running the
adapter CLI: prerequisites, context preparation, the full flag surface,
reading the output document, and exit codes / failure modes. The
flpath-5002 subsection links to it instead of duplicating.

## Decisions

- **D1 — Location.** `docs/user-guide.md` (permanent doc, repo root
  convention allows `docs/` only; the file is a permanent deliverable, so
  `docs/` is right, like the flpath-5002 doc).
- **D2 — Scope of sections** (from the issue body, binding):
  1. Prerequisites: JDK 17+ (`maven.compiler.release=17`), Maven via
     `spike/scripts/bootstrap-maven.sh` (the make target bootstraps it
     itself), python3 (validator scripts; the guide notes the CLI itself
     does not need it — only `run-manual-integration.sh` does).
  2. Preparing `analysis-context.json`: pointer to the VPE side
     (`run-manual-integration.sh` → `go run ./cmd/analysis-context -mode
     prepare-manual`); the adapter only consumes the finished document.
  3. Running: `make manual-analysis` with CONTEXT/OUTPUT required,
     ATTESTATION+ATTESTATION_OUTPUT pair, ADVISORY shell-env-only with the
     `$`-mangling quirk (make command-line assignment mangles
     `demo.Outer$Inner`; the recipe's shell expansion passes verbatim),
     duplicate/unknown/blank rejection.
  4. Reading the output: artifact/contextId/framework/runMetadata/
     providerFacts/frameworkFacts/links/mergePolicy/diagnostics/coverage/
     limitations (per SemanticCallFactsJsonWriter, in that key order),
     certainty levels (definite/possible/unresolved), and the `advisory`
     section (appended last, present only with --advisory): requestedName,
     resolved, typeName, sites (scopeLabel, admittedToDefaultFacts),
     namedByFacts + basis — fact-mention semantics, not a reachability
     proof.
  5. Exit codes and failure modes: exit 2 from the make guards (missing
     CONTEXT/OUTPUT, ATTESTATION without ATTESTATION_OUTPUT), exit 1 from
     the CLI (unknown/duplicate/blank args, load/analyze failures);
     fail-closed ordering — advisory names validate before load/analyze/
     write, so a bad --advisory leaves no success-looking artifact.
  6. Byte-identity guarantee: fact sets and diagnostics are byte-identical
     with and without ADVISORY.
- **D3 — flpath-5002 change.** The § "Running the manual command directly"
  body is replaced by a short pointer to `docs/user-guide.md`; the pipeline
  intro above it stays (it describes run-manual-integration.sh, not the
  direct command). No other flpath-5002 edits.
- **D4 — README.** Add one pointer line (no CLI section duplication): the
  guide is the single source of truth.
- **D5 — Demo repo.** External repository; out of scope here. Recorded as
  a follow-up note in RESOLUTION-116 (its `--advisory` wiring is already a
  filed follow-up).
- **D6 — Probe verification** (every command example run before commit,
  RESOLUTION-108 receipt pattern; TDD does not apply to prose):
  - P1 make guards: missing CONTEXT → exit 2; ATTESTATION without
    ATTESTATION_OUTPUT → exit 2.
  - P2 real CLI: unknown flag → exit 1, message names the argument and the
    valid list.
  - P3 real CLI: duplicate flag → exit 1.
  - P4 real CLI: blank advisory entry (`demo.A,,demo.B`) → exit 1, no
    output file written (fail-closed ordering).
  - P5 real CLI end-to-end on a scratch fixture context: success without
    --advisory; with --advisory: section appended last, fact sets
    byte-identical (compare `jq 'del(.advisory)'` outputs), advisory
    shape matches D2.4.
  - P6 make-level `$` passthrough: `ADVISORY='demo.Outer$Inner' make
    manual-analysis …` on the scratch fixture — requestedName renders
    verbatim (end-to-end proof of the env-only quirk).
  - P7 make command-line assignment mangling receipt: a scratch probe in
    the session temp dir showing `make ADVISORY='demo.Outer$Inner'`
    expansion mangles the name (documents WHY env-only; receipt pattern
    from RESOLUTION-108).
- **D7 — Gates.** `make adapter-test` floor 1096 unchanged (docs-only
  change must not move it), `make java-lint` zero findings,
  `make evidence-validate` green.
- **D8 — No code changes.** If a probe exposes a doc-vs-behavior
  contradiction, stop and report rather than fixing code.

## Work items

1. PLAN-116 (this file) + adversarial plan review loop.
2. Scratch fixture (session temp dir, never committed): mirror the
   AnalysisContextLoaderTest JSON shape against a tiny compiled demo app
   with a nested `demo.Outer$Inner` class.
3. Probes P1–P7; receipts into RESOLUTION-116.
4. Write `docs/user-guide.md` (D2 structure), shrink flpath-5002 (D3),
   add README pointer (D4).
5. Gates (D7).
6. Independent adversarial review loop (subagent, engram-only tooling).
7. PR base main, @coderabbitai full review, monitor pipeline, no merge.

## Confidence

0.85 — the CLI contract is fixed by merged, reviewed code (PR #113) and a
freshly re-verified Engram memory (8f1eea6a); the remaining risk is
doc-shape drift between memory and current head, closed by P5, and
CodeRabbit doc-accuracy findings, closed by the review loop.
