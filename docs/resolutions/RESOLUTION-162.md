# RESOLUTION-162 — CodeRabbit #148 findings vs. the merged #127 license inventory

Issue: project-lightpath/java-analysis-adapter#162
Branch/PR: `issue-162-license-findings`
Plan: `docs/plans/PLAN-162.md`

PR #148 was abandoned in favor of #127 (merged as f808d54), leaving its 4
Minor CodeRabbit findings un-dispositioned. Each was verified against the
MERGED `tools/gates/generate_license_inventory.py` by direct probe of the
merged code (probe receipts quoted below), then fixed red-first where not
covered.

## Dispositions

| # | Finding (CodeRabbit on #148) | Merged-state probe | Disposition |
|---|------------------------------|--------------------|------------|
| 1 | JGraphT "dual-licensed" claim without evidence | Inventory row renders `LGPL-2.1-only; Eclipse Public License (EPL) 2.0 (name not SPDX-normalized)` — neutral `"; "` join with an explicit no-fabrication comment; `test_multiple_license_entries_render_without_or_claim` (RED_86_CR2) guards it | **Verified-fixed on main** for the generated artifact. Residual: RESOLUTION-86's own prose asserted "dual LGPL-2.1-only OR EPL-2.0" as a BOM-derived fact → amended to neutral wording (commit `RESOLUTION-86 amendment`) |
| 2 | Parentheses dropped during grammar validation | `expression_display("MIT (OR Apache-2.0)")` → `MIT (OR Apache-2.0) (SPDX expression)`: `_valid_parens` passes (balanced) and the paren-stripped token stream alternates correctly, so the invalid original was laundered | **Fixed** (GREEN_162): paren-aware recursive-descent grammar (`_valid_spdx_expression`); a group must contain a complete expression |
| 3 | Arbitrary numbers accepted as SPDX operands | `expression_display("MIT OR 2")` → `MIT OR 2 (SPDX expression)`: the blanket `token.isdigit()` exemption (nominally for WITH exception args, which are never bare digits) let non-identifier operands through | **Fixed** (GREEN_162): digit exemption removed; the token after WITH must be in `KNOWN_SPDX_EXCEPTIONS` (seeded `Classpath-exception-2.0`), every other non-operator token in `KNOWN_SPDX_IDS` |
| 4 | Annotation recovery unreachable for unusable license entries | `component_licenses({"licenses": [{"license": {"name": null}}]})` raises `InventoryError` ("neither usable id nor name") before `validate_inventory`/`render_from_components` reach the annotation check, so a matching unexpired annotation cannot recover | **Fixed** (GREEN_162): `_licenses_with_annotation_fallback` checks `purl in annotations` before propagating the raise, in both pipelines; `component_licenses`' direct raise contract is unchanged (RED_86_CR3 `test_null_license_name_fails_closed` still guards it); no annotation → original fail-closed error stands |

## Evidence

- RED_162: 9 failing cells (F2 paren shapes, F3 numeric operands, F4
  annotation recovery ×2 + no-annotation counter-cell); 33 cells in the
  class, all pre-existing ones green. Counter-cells pin the kept behavior:
  grouped valid expressions, `(MIT) OR Apache-2.0`, nested groups, and a
  known WITH exception keep the `(SPDX expression)` marker.
- GREEN_162: `python3 -m unittest tools.gates.test_validators` → 111/111.
- Scratch boundary probe (AGENTS boundary discipline) over the parser's
  index arithmetic: 30 cells — empty `()`, bare `(`/`)`, adjacency
  `MIT(Apache-2.0)`, group opening with an operator, exception slot
  shapes (`MIT WITH (Apache-2.0)`, `MIT WITH WITH 2`), doubled operators,
  unbalanced/nested parens, digits plain and parenthesized — 0 mismatches.
- No committed inventory row carries an expression or WITH (checked
  `THIRD-PARTY-NOTICES.md`), so the `expression_display` semantics change
  cannot drift the file; `make license-inventory` run as a no-drift receipt.
- Gates: receipts in the EVIDENCE_162 commit message.

## Independent change review (round 1) — all findings closed in-change

No blockers or majors; 3 minors + 1 nit, all addressed (RED_162_2 /
GREEN_162_2) per AGENTS ("open cells closed in the same change"):

- **Mixed AND/OR chains** (`A OR B AND C` labeled SPDX): the SPDX ABNF
  allows one operator type per unparenthesized compound. Fixed by
  splitting the parser into `_parse_spdx_unit` (bare operand) and
  `_parse_spdx_operand` (unit + single-operator chain). The first cut of
  the fix let chain operands recursively consume a different operator's
  chain — caught by the RED cell before commit, not by inspection.
- **Deep nesting raised RecursionError** through the gate's
  `except InventoryError`: `_MAX_SPDX_NESTING = 64` fails typed (flagged
  row); probed at depth exactly 64 (valid) and 65 (rejected).
- **Open F4 cells**: expression raise shapes (`{"expression": "  "}`,
  `{"expression": 5}`, null id) recover via annotation — coverage closed;
  F2×F3 interaction (unknown exception inside a group, doubled WITH)
  covered.
- **Empty-string annotation key** would rescue every purl-less
  component: rejected at load time (red-first, purl-less component cell).
- Final suite: 116/116; scratch probes 30 + 10 cells, 0 mismatches.

## Residuals

- `KNOWN_SPDX_EXCEPTIONS` is seeded with the one exception id plausible
  for this Maven dependency set; a new exception id in a future BOM
  renders flagged (under-claiming, the safe direction) until the set is
  extended — same convention as `KNOWN_SPDX_IDS`.
