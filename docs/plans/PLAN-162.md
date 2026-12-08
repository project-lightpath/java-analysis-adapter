# PLAN-162 — Verify CodeRabbit #148 findings against the merged #127 license inventory

Issue: project-lightpath/java-analysis-adapter#162
Branch: `issue-162-license-findings` (from origin/main)

## Scope

PR #148 was abandoned in favor of #127 (merged as f808d54), but its review
carried 4 Minor CodeRabbit findings against shapes the merged
`tools/gates/generate_license_inventory.py` still shares. This plan
verifies each against the MERGED implementation and fixes what is not
covered, under the repo's TDD + gates discipline.

## Triage (probe-verified against the merged code)

| # | Finding | Merged state | Disposition |
|---|---------|--------------|-------------|
| 1 | JGraphT "dual-licensed" claim without evidence | `render_from_components` joins multiple entries with `"; "` and an explicit neutral-rendering comment; regression test `test_multiple_license_entries_render_without_or_claim` guards it; `THIRD-PARTY-NOTICES.md` jgrapht row is neutral | Inventory FIXED on main. Residual: `docs/resolutions/RESOLUTION-86.md` prose still asserts "dual LGPL-2.1-only OR EPL-2.0" as a BOM-derived fact → amend wording (doc-only commit) |
| 2 | Parentheses dropped during grammar validation | Probe: `expression_display("MIT (OR Apache-2.0)")` returns `... (SPDX expression)` — paren-stripped alternation passes, original is invalid SPDX (group opens with an operator) | FIX: paren-aware recursive-descent grammar check |
| 3 | Arbitrary numbers accepted as SPDX operands | Probe: `expression_display("MIT OR 2")` returns `... (SPDX expression)` — the blanket `token.isdigit()` exemption launders non-identifier operands | FIX: token immediately after `WITH` must be in a `KNOWN_SPDX_EXCEPTIONS` set; every other non-operator token must be in `KNOWN_SPDX_IDS`; no digit exemption |
| 4 | Annotation recovery unreachable for unusable license entries | Probe: `component_licenses` raises on `{"license":{"name":null}}` before `validate_inventory`/`render_from_components` reach the annotation check, so a matching unexpired annotation cannot recover | FIX: per-component annotation-fallback helper around `component_licenses` in both pipelines; `component_licenses` itself keeps raising (existing contract, `test_null_license_name_fails_closed`) |

## Design constraints

- `component_licenses`' direct contract (raise on unusable entries) is
  load-bearing (existing RED_86_CR3 test); the recovery lives one level up,
  in `validate_inventory` and `render_from_components`, keyed on
  `purl in annotations` (annotations are pre-validated as unexpired by
  `load_annotations`). No annotation → original failure stands (fail-closed).
- Grammar fix must keep valid grouped expressions labeled
  (`MIT AND (Apache-2.0 OR GPL-2.0-only)`, `(MIT OR Apache-2.0) AND X`,
  nested groups, `LICENSE WITH <exception>`).
- No committed inventory row carries an expression (`THIRD-PARTY-NOTICES.md`
  checked), so the expression_display semantics change cannot drift the
  file; `make license-inventory` is still run as a receipt.
- Marker discipline preserved: unknown tokens → `(name not SPDX-normalized)`;
  structural failure → `(not a valid SPDX expression)`; `_valid_parens`
  stays (it selects the marker, the parser subsumes its acceptance set).

## Test matrix (RED, appended to `LicenseInventoryGeneratorTest`)

F2 cells: `MIT (OR Apache-2.0)` rejected; counter-cells `(A OR B) AND C`,
`A AND (B OR C)`, `A OR (B)`, `((A OR B))`, `(A) OR B` accepted;
no-space adjacency `MIT(Apache-2.0)` rejected.
F3 cells: `MIT OR 2`, `2`, `MIT OR (2)`, `A AND 2` rejected;
`GPL-2.0-only WITH Classpath-exception-2.0` accepted;
`GPL-2.0-only WITH 2` rejected. Pairwise F2×F3: parenthesized digit.
F4 cells: unusable name + unexpired annotation → CLI 0 + annotated row;
unusable non-string id + annotation → CLI 0; unusable + no annotation → 1;
direct `component_licenses` still raises (existing test, untouched).

## Commits

1. `PLAN_162` — this document.
2. `RED_162` — the failing cells above (no production change).
3. `GREEN_162` — minimal generator fix.
4. `RESOLUTION-86 amendment` — neutral jgrapht wording (finding 1 residual).
5. `EVIDENCE_162` — gates + `docs/resolutions/RESOLUTION-162.md`.

## Gates

`make validator-test`, `make supply-chain-scan` (issue acceptance), plus
`make license-inventory` (no-drift receipt), `make adapter-test`,
`make java-lint` (AGENTS-mandatory after every item).
