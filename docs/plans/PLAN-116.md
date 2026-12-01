# PLAN-116 — Consolidated user guide for the adapter CLI

Issue: #116 (filed from #108 close-out). Branch `issue-116-user-guide`
from origin/main @ b9d4064 (PR #113 merged). Documentation-only work.

Plan review round 1 (adversarial subagent, ses_dcda27783ffeawmu4aEr2ln2p5):
12 findings (2 HIGH, 6 MEDIUM, 2 LOW, 2 NIT), all repaired below. Disposition
notes inline as [R#].

## Problem

Users assemble the CLI picture from three places: `README.md` (build targets
only), `docs/flpath-5002-java-adapter.md` § "Manual VPE integration" →
"Running the manual command directly" (the current canonical invocation doc,
added 874c1df), and the external demo repo README. No user's guide exists.

## Goal

A single `docs/user-guide.md` that is the source of truth for running the
adapter CLI: prerequisites, context preparation, the full flag surface,
reading the output documents (facts + attestation chain + advisory), and
exit codes / failure modes. The flpath-5002 subsection links to it instead
of duplicating.

## Decisions

- **D1 — Location.** `docs/user-guide.md`. AGENTS.md "Document hygiene"
  puts durable documents under `docs/`; the guide is a permanent
  deliverable, so it lives beside the flpath-5002 doc, not at the root
  (the root is for README/AGENTS/build config). [R11: rationale reworded
  to cite the convention accurately.]
- **D2 — Scope of sections** (from the issue body, binding):
  1. Prerequisites: JDK 17+ (`maven.compiler.release=17`), Maven — the
     make target bootstraps it via `spike/scripts/bootstrap-maven.sh`
     itself. `go` and python3 are prerequisites of the *runner*
     (`run-manual-integration.sh` runs `go run ./cmd/analysis-context`
     and python3 validators), not of the CLI; the guide says so
     explicitly. [R8]
  2. Preparing `analysis-context.json`: pointer to the VPE side
     (`run-manual-integration.sh` → `go run ./cmd/analysis-context -mode
     prepare-manual`); the adapter only consumes the finished document.
  3. Running: `make manual-analysis` with CONTEXT/OUTPUT required,
     ATTESTATION+ATTESTATION_OUTPUT pair, ADVISORY shell-env-only with the
     `$`-mangling quirk (make command-line assignment mangles
     `demo.Outer$Inner`; the recipe's shell expansion passes verbatim).
     CLI flag rejection cells, complete: unknown name, duplicate name,
     non-`--name=value` form, empty name, empty value, blank advisory
     entry. [R9]
  4. Reading the facts document — key order per
     SemanticCallFactsJsonWriter: `schemaVersion`, `artifact`,
     `contextId`, `framework`, `runMetadata`, `providerFacts`,
     `frameworkFacts`, `links`, `mergePolicy`, `diagnostics`,
     `coverage`, `limitations` [R7]; certainty levels
     (definite/possible/unresolved). The `OUTPUT=-` stdout convenience is
     intentionally NOT documented in the guide (make always passes a
     file; recorded in RESOLUTION-116 as an omission decision). [R7]
  5. Reading the attestation chain document (ATTESTATION_OUTPUT), per
     AttestationReverseChainJsonWriter: `schemaVersion`,
     `artifact: AttestationReverseChain`, `attestation`,
     `mappingStatus`, `detail`, `chains` (per chain: `edges`,
     `allEdgesDefinite`, `definite`, `composition {grade, hops}`,
     `root`), `entrypoints`, `unterminated` (per branch: `edges`,
     `reason`, `detail`); rendered from the same scan; stderr summary
     `attestation analysis passed: symbols=N`. [R1]
  6. Reading the `advisory` section (appended last, present only with
     --advisory), full shape per AdvisoryJsonSection: wrapper
     `{queries, unparsedDeclaredFiles, missingDeclaredRoots}`; per query
     `{requestedName, resolved, [typeName], [nestedTypeName,
     nestedTypeUnverified], sites, namedByFacts, basis}`; per site
     `{displayPath, sourceRootDeclaredPath, sourceRootGenerated,
     scopeLabel, admittedToDefaultFacts}`; an UNRESOLVED query renders
     exactly `requestedName`, `resolved=false`, empty `sites` — no
     typeName, no namedByFacts/basis. `namedByFacts`/`basis` are
     fact-mention semantics, not a reachability proof. [R6]
  7. Exit codes and failure modes:
     - Make guards: missing CONTEXT/OUTPUT, ATTESTATION without
       ATTESTATION_OUTPUT → make exits 2 with a `… is required` message.
     - CLI failures (unknown/duplicate/malformed/blank args, load or
       analyze failure) → the java process exits 1 with
       `manual Java analysis failed: …`; **through make, the recipe
       failure also surfaces as make exit 2** — the discriminator is the
       stderr message, not the code. [R3]
     - Fail-closed ordering is scoped to `--advisory`: advisory names
       validate before load/analyze/write, so a bad --advisory leaves no
       output. Attestation runs AFTER the facts document is written: a
       bad manifest exits 1 with the facts file already on disk. [R5]
     - Byte-identity guarantee: fact sets and diagnostics are unchanged
       with and without ADVISORY (pinned by test E1(iv)); the probe
       receipt below is a normalized comparison, worded as such. [R10]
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
  - P2 real CLI: unknown flag → exit 1, message names the argument and
    the sorted valid list; malformed form (`context=x`) → exit 1;
    blank value (`--context=`) → exit 1. [R9]
  - P3 real CLI: duplicate flag → exit 1.
  - P4 real CLI: blank advisory entry (`demo.A,,demo.B`) → exit 1, no
    output file created (fresh nonexistent OUTPUT path). [R12]
  - P5 real CLI end-to-end on a scratch fixture context: success without
    --advisory; with --advisory: section appended last, normalized
    (`jq -c 'del(.advisory)'`) comparison of both runs equal, advisory
    shape matches D2.6 with a RESOLVED and an UNRESOLVED query asserted.
    [R6, R10]
  - P6 make-level `$` passthrough: `ADVISORY='demo.Outer$Inner' make
    manual-analysis …` on the scratch fixture — requestedName renders
    verbatim (end-to-end proof of the env-only quirk).
  - P7 make command-line assignment mangling receipt: a scratch probe in
    the session temp dir showing `make ADVISORY='demo.Outer$Inner'`
    expansion mangles the name (documents WHY env-only).
  - P8 attestation success: `ATTESTATION=<manifest> ATTESTATION_OUTPUT=
    <chain.json> make manual-analysis …` on the scratch fixture — chain
    document written, shape matches D2.5, stderr summary. [R2]
  - P9 attestation failure: bad manifest path → CLI exit 1, and the make
    wrapper's exit code captured (expect make exit 2) with the facts
    file already on disk. [R2, R3]
  - P10 orphan `ATTESTATION_OUTPUT` without `ATTESTATION`: silently
    ignored on BOTH paths — the make guard is one-directional (it
    checks only `ATTESTATION` without `ATTESTATION_OUTPUT`); with
    `ATTESTATION_OUTPUT` set alone, make does not reject and no chain
    is written. Probes confirm both paths (direct CLI and make); the
    residual is recorded in RESOLUTION-116 as a follow-up candidate
    (no code change — D8). [R4, corrected per the CodeRabbit
    incremental review — the earlier text implied make protects this
    case]
- **D7 — Gates.** `make adapter-test` floor 1096 unchanged (docs-only
  change must not move it), `make java-lint` zero findings,
  `make evidence-validate` green.
- **D8 — No code changes.** If a probe exposes a doc-vs-behavior
  contradiction in EXISTING docs, stop and report rather than fixing
  code. Behavior gaps not contradicted by existing docs (e.g. P10) are
  recorded as follow-up candidates, not fixed here.

## Work items

1. PLAN-116 (this file) + adversarial plan review loop.
2. Scratch fixture (session temp dir, never committed): mirror the
   AnalysisContextLoaderTest JSON shape against a tiny compiled demo app
   with a nested `demo.Outer$Inner` class, plus a minimal attestation
   manifest.
3. Probes P1–P10; receipts into RESOLUTION-116.
4. Write `docs/user-guide.md` (D2 structure), shrink flpath-5002 (D3),
   add README pointer (D4).
5. Gates (D7).
6. Independent adversarial review loop (subagent, engram-only tooling).
7. PR base main, @coderabbitai full review, monitor pipeline, no merge.

## Confidence

0.88 — the CLI contract is fixed by merged, reviewed code (PR #113), a
freshly re-verified Engram memory (8f1eea6a), and now a full adversarial
plan-review pass whose 12 findings (attestation scope, make exit codes,
fail-closed scoping, advisory shape completeness, runner prerequisites)
are all repaired into the plan; residual risk is CodeRabbit doc-accuracy
findings, closed by the review loop.
