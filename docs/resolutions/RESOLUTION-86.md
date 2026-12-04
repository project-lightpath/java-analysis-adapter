# RESOLUTION-86 — License / third-party attribution inventory

Issue: project-lightpath/java-analysis-adapter#86
Branch: `issue-86-fresh` (clean restart from `origin/main`; replaces the
non-converging PR #127 cycle — every real finding from that cycle's 18
review threads is folded into the shipped design, listed below).
Plan: `docs/plans/PLAN-86.md` (adversarial self-review on restart: no
blockers; two minors dispositioned — BOM double-generation in CI is the
accepted anti-divergence cost, and the CI drift step's `!cancelled()`
condition is deliberate so drift is reported independently of scan failure).

## What was delivered

1. **`tools/gates/generate_license_inventory.py`** — renders a deterministic
   Markdown attribution inventory from the CycloneDX SBOMs of BOTH
   redistributed trees (the adapter artifact and the java-lint gate tool,
   which is coordinate-addressable and `mvn install`-ed for downstream
   consumption). The output is a pure function of `components[]` (name,
   version, purl, licenses) and the annotations file — never `metadata.*`,
   whose timestamp churns every build (RED-proven: BOMs differing only in
   timestamp and component order render byte-identically).
   - SPDX id preferred; name-form licenses render bare only when they match
     a known SPDX id, otherwise flagged "name not SPDX-normalized";
     `expression` forms are grammar- and parenthesis-validated before
     earning the "(SPDX expression)" marker (CodeRabbit 4788880247).
   - Multi-license components render as a semicolon-joined neutral list —
     the CycloneDX `licenses` list does not state how entries relate, so no
     OR/dual-license relationship is fabricated (CodeRabbit 4786570473).
   - Fail-closed: a component without usable license data (including
     `{"name": null}` and non-string ids, CodeRabbit 4788880256) fails
     unless an annotation exists in `config/license-annotations.json`
     (purl → license + rationale + `expired_at`; annotations expire,
     mirroring the `.trivyignore.yaml` convention). Currently empty: every
     component carries POM license data.
   - Free text (names, rationales) is cell-escaped and flattened so it
     cannot break table rows (CodeRabbit 4786570427).
2. **`THIRD-PARTY-NOTICES.md`** (committed at the repo root, generated,
   never hand-maintained — AGENTS.md's permanent-files rule now names it):
   29 adapter components + 3 gate-tool components, each with version,
   normalized license display, and purl. Regenerated from THIS branch's
   BOMs (the previous cycle's file was never copied: origin/main's recent
   dependency bumps were test/build-scope only, and the content digest
   `81cf2035…` matches, confirming the runtime tree is unchanged).
3. **`make license-inventory`** (drift gate: pinned JDK → both runtime SBOMs
   with provided/system scope excluded → `--check` against the COMMITTED
   file; NEVER writes it — a write-then-check gate is tautological, the
   previous cycle's blocker catch) and **`make license-inventory-write`**
   (the deliberate developer action after dependency changes; must land in
   the same commit as any dependency or BOM-scope change). Both share the
   `license-inventory-boms` prerequisite so they cannot diverge on how the
   BOMs are produced. CI's `supply-chain` job runs the drift check per PR.

## Enforcement decision (the issue's open question)

**Inventory-only; no license allow-list gate.** An allow-list requires a
legal-policy decision the repo cannot make in a code change — the tree
contains GPL-class components (graph4j version-unspecified GPL, sootup
LGPL-2.1, jgrapht dual LGPL/EPL), and whether they are acceptable for the
adapter's distribution model is a maintainer/legal question. The inventory
makes the exposure visible and current (CM-8 / SA-9(4) / ASVS V14.1.2: an
accurate, current inventory first); the histogram below is the concrete
input for the allow-list decision. Enforcement without policy would
manufacture a false DEFINITE — the repo's primary bug class. The
repository's own `LICENSE` is likewise a maintainer decision, out of scope.

## Evidence (this branch, 2026-12-03)

- Inventory receipt: 29 adapter components + 3 gate-tool components (32
  total, content digest `81cf20356655400ef1c6d19a38586ac247693c7359ed7e0afa4f9c7cb87184f3`).
  Adapter-tree license histogram (computed from the fresh BOM):
  Apache-2.0 ×14, BSD-3-Clause ×5, LGPL-2.1 name-form ×6 (sootup tree,
  rendered with the "name not SPDX-normalized" marker), MIT ×2,
  LGPL-2.1-only + EPL-2.0 name-form ×1 (jgrapht, semicolon-joined),
  GPL name-form ×1 (graph4j, version unspecified — flagged, the first
  item for legal review). Gate-tool tree: Apache-2.0 ×3.
- RED_86_1: 25 generator cells + 4 wiring cells, all failing on the pre-GREEN
  tree (55-test run: failures=4, errors=1 — the setUpClass error masks the
  generator cells, re-verified by removing the generator). GREEN:
  `make validator-test` equivalent 81/81 (`python3 -m unittest
  tools/gates/test_validators`).
- Wiring regressions: the drift target never writes (`--check` only),
  covers both BOMs via the shared prerequisite under the pinned JDK with
  provided/system scope excluded; the write target is separate; CI checks
  drift; the committed file carries the generated header.
- **Red-first proofs** (run against the built BOMs):
  - Drift: hand-appending one line to the committed file → the gate exits 1
    with "run `make license-inventory-write` and commit the result";
    restoring the file → "THIRD-PARTY-NOTICES.md is current".
  - Unresolved license: a scratch BOM component without license data →
    exit 1 naming it ("mystery 9.9 (pkg:maven/mystery@9.9)") with the
    annotation-remedy hint.
- Gates: `make adapter-test` 1135 (recorded baseline 1135 — execution count
  preserved), `make java-lint` PASS under the pinned Temurin 17.0.21.1
  (0 new PMD findings), `make license-inventory` PASS on the committed file.

## Documented residuals

- **License data is POM self-reported**: the inventory aggregates upstream
  declarations; it cannot verify license texts. graph4j's
  version-unspecified GPL is the live example — flagged, not laundered into
  an SPDX-normal row.
- **Source distribution only**: the root file covers the source tree; a
  generated in-jar NOTICE (attribution traveling inside the artifact) is a
  follow-up.
- **Branch protection**: the drift check enforces on PRs only once
  `supply-chain` is a required check (see #74's maintainer note).
- **CI regenerates the BOMs twice per run** (`supply-chain-scan` and the
  drift step's shared prerequisite each run `makeAggregateBom`): accepted —
  the shared prerequisite is the anti-divergence guarantee, and the cost is
  one ~10 s Maven invocation.
