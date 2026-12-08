# RESOLUTION-86 — License / third-party attribution inventory

Issue: project-lightpath/java-analysis-adapter#86
Branch/PR: `issue-86-license-inventory` (stacked on `issue-74-supply-chain` /
PRs #126/#125/#123; re-targets to main as they merge).
Plan: `docs/plans/PLAN-86.md` (adversarial plan review round 1: 1 blocker +
3 majors + 4 minors, all addressed — see the plan's dispositions; the
round's central catch was that the drift gate as first specified was
tautological: writing then checking can only fail on generator
nondeterminism, never on real drift).

## What was delivered

1. **`tools/gates/generate_license_inventory.py`** — renders a deterministic
   Markdown attribution inventory from the CycloneDX SBOMs of BOTH
   redistributed trees (the adapter artifact and the java-lint gate tool,
   which is coordinate-addressable and `mvn install`-ed for downstream
   consumption — excluding it would have contradicted #74's two-BOM
   rationale). The output is a pure function of `components[]` (name,
   version, purl, licenses) — never `metadata.*`, whose timestamp churns
   every build (RED-proven: BOMs differing only in timestamp and component
   order render byte-identically).
   - Multi-license components render as a semicolon-joined neutral list
     marker (jgrapht: LGPL-2.1-only; Eclipse Public License (EPL) 2.0).
   - A license name that is not a valid SPDX expression renders with an
     explicit marker instead of passing as a normal row — live example:
     graph4j's "GNU General Public License" (version unspecified), the first
     item flagged for legal review.
   - A component without POM license data FAILS the gate unless an annotation
     exists in `config/license-annotations.json` (purl → license + rationale +
     `expired_at`; annotations expire, mirroring the reviewed
     `.trivyignore.yaml` convention).
2. **`THIRD-PARTY-NOTICES.md`** (committed at the repo root, generated, never
   hand-maintained): 29 adapter components + 11 gate-tool components, each
   with version, normalized license display, and purl. AGENTS.md's
   permanent-files rule now names it explicitly.
3. **`make license-inventory`** (drift gate: pinned JDK → both SBOMs →
   `--check` against the COMMITTED file; NEVER writes it) and
   **`make license-inventory-write`** (the deliberate developer action after
   dependency changes). CI's `supply-chain` job runs the drift check per PR.

## Enforcement decision (the issue's open question)

**Inventory-only; no license allow-list gate.** An allow-list requires a
legal-policy decision the repo cannot make in a code change — the tree
already contains GPL-class components (graph4j version-unspecified GPL,
sootup LGPL-2.1, jgrapht carrying two license entries: LGPL-2.1-only and
an EPL name-form, relationship not stated by the BOM), and whether they are acceptable
for the adapter's distribution model is a maintainer/legal question. The
inventory makes the exposure visible and current (CM-8 / SA-9(4) /
ASVS V14.1.2: an accurate, current inventory first); the license histogram
below is the concrete input for the allow-list decision. Enforcement without
policy would manufacture a false DEFINITE — the repo's primary bug class.

## Evidence

- Inventory receipt: 29 adapter components + 11 gate-tool components.
  Adapter-tree license histogram (computed from the BOM, review round 2
  corrected the earlier hand-count): Apache-2.0 ×14, BSD-3-Clause ×5,
  LGPL-2.1 name-form ×6 (sootup, flagged "name not SPDX-normalized"), MIT ×2,
  two-entry LGPL-2.1-only + EPL name-form ×1 (jgrapht; the BOM states no
  relationship between the entries), GPL name-form ×1 (graph4j,
  flagged). Components present in BOTH trees (jackson ×3) render once per
  section deliberately — each artifact redistributes them — so the total
  across sections counts them twice.
- RED_86_1: 12 generator cells (rendering, purity/determinism, missing
  license, annotations resolve + expire, dual-license OR marker, non-SPDX
  marker, no-url license, drift check, absent file, empty BOM, malformed
  BOM). GREEN: validator-test lane 62/62.
- Wiring regressions: the drift target never writes (`--check` only), covers
  both BOMs, runs under the pinned JDK; the write target is separate; CI
  checks drift; the committed file carries the generated header.
- **Red-first proofs**: hand-mutating the committed file → drift gate FAILS
  with the regenerate hint; a scratch BOM component without license data →
  gate FAILS listing it (receipts in EVIDENCE commit).
- Gates: `make adapter-test` 1132, `make java-lint` PASS under the pinned
  JDK, `make evidence-validate` green (receipts in EVIDENCE commit).

## Documented residuals

- **License data is POM self-reported**: the inventory aggregates upstream
  declarations; it cannot verify license texts. graph4j's version-unspecified
  GPL is the live example — flagged, not laundered into an SPDX-normal row.
- **Source distribution only**: the root file covers the source tree; a
  generated in-jar NOTICE (attribution traveling inside the artifact) is a
  follow-up. The repository's own `LICENSE` is a maintainer decision,
  explicitly out of scope.
- **Branch protection**: the drift check enforces on PRs only once
  `supply-chain` is a required check (see #74's maintainer note).
- **CI regenerates the BOMs twice per run** (`supply-chain-scan` and the
  drift step's shared prerequisite each run `makeAggregateBom`): accepted —
  the shared prerequisite is the anti-divergence guarantee, and the cost is
  one ~10 s Maven invocation.
