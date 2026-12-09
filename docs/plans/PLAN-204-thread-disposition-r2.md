# PLAN-204-thread-disposition-r2 — Isolate blank-value rejection in the test cells

PR: project-lightpath/java-analysis-adapter#204 (head `d0479831`)
Trigger: CodeRabbit review 2026-12-09T04:51:54Z, one Minor finding
(`LicenseInventoryGateTest.java:400–402`).

## Triage (probed against the head)

| Finding | Verified state | Action |
|---------|----------------|--------|
| The blank-annotation-KEY cell asserts `run(...) == 1`, which cannot distinguish the blank-key rejection in `loadAnnotations` from the missing-license failure that would also exit 1 if the key were (wrongly) accepted | Valid. The cell at lines 396–402 writes an annotation keyed by a whitespace-only string against a license-less component; exit 1 is ambiguous between the two failure paths. `loadAnnotations` is public and raises `InventoryError("annotation keys must be non-empty purls")` on this input | Change the cell to `assertThrows(InventoryRenderer.InventoryError.class, () -> InventoryRenderer.loadAnnotations(annotations))` |
| Weaker-spot audit (AGENTS: every manifestation, not the flagged one): cell 4 (blank annotation LICENSE field) | **Not ambiguous** (adversarial review, probe-verified): cell 4's annotation key MATCHES the component's purl, so the missing-license failure is unreachable — `run() == 1` already proves the `loadAnnotations` rejection fired. Tightened anyway for mechanism-identification and consistency with cell 5, as a precision change, NOT to resolve an ambiguity | Change to `assertThrows` on `loadAnnotations` with the message pinned |
| `emptyAnnotationKeyFails` (the empty-string-key cell) | Audited and deliberately LEFT as `run() == 1`: its component has a null purl, so if the rejection regressed, the `""` key would match and the run would exit 0 — the exit code uniquely identifies the rejection there | No change |

No production-code change: `pythonBlank` rejection behavior is correct and
green (46/46); only the cells' assertions are tightened to identify the
rejecting mechanism. Cells 1–3 (BOM-file blanks) keep their `run() == 1`
form — there the failure path is the one under test end-to-end.

## Change set

1. `LicenseInventoryGateTest.nonBreakingSpaceOnlyLicenseValuesAreBlank`:
   cells 4 and 5 call `InventoryRenderer.loadAnnotations` directly and
   assert the `InventoryError` throw WITH the message pinned (adversarial
   review: pinning is free and future-proofs the mechanism identification):
   cell 5 → `"annotation keys must be non-empty purls"`; cell 4 → substring
   `missing non-empty string 'license'`.
2. No other files.

## Review loop plan

Adversarial plan review (subagent) → implement → implementation review
(subagent, fact-grounded) → push → inline reply on the finding thread.
