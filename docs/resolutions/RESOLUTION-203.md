# RESOLUTION-203 — License-inventory gate ported to Java (single-language policy)

Issue: project-lightpath/java-analysis-adapter#203 (closes #162)
Branch/PR: `issue-203-license-gate-java`
Plan: `docs/plans/PLAN-203.md`

## Decision

Owner direction, 2026-12-08: the repository keeps build tooling in a
single language — Java. The license-inventory gate (delivered in Python
by #86/#127) is the first port. The unmerged PR #201 (Python fixes for
the CodeRabbit #148 findings, verified there) was closed unmerged; its
fixes landed during this port instead.

## What was delivered

1. **`tools/license-inventory/`** — a Maven module (pattern:
   `tools/java-lint-maven-plugin/`): `SpdxExpressions` (known-id and
   known-exception validation, paren-aware recursive-descent grammar with
   single-operator chains and a nesting cap), `InventoryRenderer`
   (fail-closed BOM/annotation loading, deterministic rendering, sha256
   content digest, annotation recovery before the raise),
   `LicenseInventoryGate` (CLI, exit codes 0/1/2), shaded into
   `license-inventory-gate.jar` for plain `java -jar` invocation.
2. **`make license-inventory` / `license-inventory-write`** keep their
   names and semantics: pinned JDK → build the shaded jar → run with the
   same arguments the Python took. CI (which calls the make target) is
   unchanged.
3. **The Python gate is deleted** (`tools/gates/generate_license_inventory.py`
   and its `test_validators.py` cells); the gate's behavior cells and
   wiring regressions live in the module's JUnit suite (42 cells).
   Dependabot covers the module (jackson ratchet).
4. **`THIRD-PARTY-NOTICES.md`**: byte-identical except the header's
   generator reference (proof: `--write` outputs of the Python and Java
   gates on the real SBOMs diff to exactly that one line), regenerated
   deliberately via `make license-inventory-write`.

## The #148/#162 findings (all four) are closed here

| # | Finding | Where it lives in the port |
|---|---------|---------------------------|
| 1 | JGraphT "dual-licensed" claim | Neutral `"; "` join with the no-fabrication comment; regression cell `multipleLicenseEntriesRenderWithoutOrClaim` |
| 2 | Parentheses dropped during grammar validation | `SpdxExpressions.parseUnit`/`parseOperand`: a group must contain a complete expression; `MIT (OR Apache-2.0)` → "(not a valid SPDX expression)" |
| 3 | Arbitrary numbers accepted as SPDX operands | WITH-slot rule against `KNOWN_SPDX_EXCEPTIONS`; `MIT OR 2` → "(name not SPDX-normalized)" |
| 4 | Annotation recovery unreachable | `licensesWithAnnotationFallback` checks the annotation before propagating the raise, in both validate and render paths |

Plus the PR #201 review-round hardening, also ported: single-operator
chains (`A OR B AND C` rejected), typed deep-nesting failure (cap 64),
empty annotation-key rejection, expression-shape annotation recovery.

## Evidence

- RED_203: 38 ported cells, 29 red against compile-only stubs.
- GREEN_203: 38/38; byte-identical proof on the real SBOMs (one header
  line differs by design).
- WIRING_203: 42/42 module cells (behavior + wiring); validator-test 74
  cells green (license cells removed with the Python); `make
  license-inventory` reports current against the regenerated file.
- Full gate receipts in the EVIDENCE_203 commit.
- History hygiene: the accidentally committed `tools/license-inventory/target/`
  build output was purged from the unpushed commits (filter-branch) and
  gitignored.

## Residuals

- The other three `tools/gates/*.py` gates (coverage floor, trivyignore
  triage, surefire lane) remain Python — a separate owner decision,
  explicitly out of scope for #203.
- `RESOLUTION-162.md` (written on the closed PR #201 branch) never
  merged; this record supersedes it.
