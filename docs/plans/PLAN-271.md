# PLAN-CR271-1 — Sidecar textual-type validation (CodeRabbit PR #271, inline finding 1)

## Context

CodeRabbit review on PR #271 (run 22:49Z, CHILL profile) has ONE inline
Minor finding on `E2eScenarioSidecar.java:204-206` (also :223):

> Validate textual fields and array elements before conversion. If
> `candidates[0].id` is `123`, this validator accepts the row instead of
> rejecting the wrong type. `requireField` checks only presence. The list
> check also accepts values such as `"contracts": [123]`. `E2eFixtureSupport`
> then passes these values through `asText()` rather than checking their
> types. Add textual-type checks for both row schemas, including optional
> textual fields. Check every element of `contracts`, `qualifiers`,
> `profiles`, and `conditions`. Preserve the existing nullable-field rules.

The pre-merge "Linked Issues check" warning is stack scope (PR #269 Part A
capture harness, PR #272 demo wiring) — dispositioned against RESOLUTION-258
("Demo-repo wiring is the named follow-up ... acceptance closure spans the
two repos (PLAN-258 D4/F11)"), NOT actionable in this PR.

## Grounding (Engram-verified)

- `E2eScenarioSidecar.validateBindingRow` (lines 200-236) currently checks:
  unknown fields (rejectUnknownFields), required-field PRESENCE
  (`requireField` = `hasNonNull` only), boolean types for
  active/selected/alternative/primary, array-ness for
  contracts/qualifiers/profiles/conditions, and int-ness for
  parameterIndex. NO textual-type check exists.
- `E2eFixtureSupport.springBindingMetadataContext` (lines 599-636) maps rows
  with `row.path("id").asText()` and `stringList()` (element-wise `asText()`)
  — Jackson coerces a JSON number to its string form, so a mistyped value
  flows into `AnalysisContext.BindingCandidateMetadata` /
  `ResolvedBindingMetadata` silently. This is the carrier's fail-loud
  contract (PLAN-258 R3-6) leaking: a mistyped id/candidateType could
  silently fail a join or, worse, silently match a namesake — the same
  invisible-flip class as the boolean check already guarded (impl-review
  finding 5, comment at line 208).
- NO existing test pins sidecar row validation (no
  `E2eScenarioSidecarTest`; the e2e scenarios pin the HAPPY path; an invalid
  sidecar cannot be a discovered scenario because the suite would fail).
  So the RED cells need a NEW test class.

## Change (test infrastructure only; ZERO production changes; ZERO edits to
existing tests)

### Item 0 — plan document commit (review round 1, finding 4)

This plan is committed as `docs/plans/PLAN-271.md` (ordinary documentation
commit, no red cell needed — owner direction 2026-12-08) BEFORE the RED
commit, per AGENTS document hygiene.

### Item 1 — RED: new `E2eScenarioSidecarValidationTest`

New file `src/test/java/com/projectlightpath/analysis/java/E2eScenarioSidecarValidationTest.java`.
Default fast lane (NO `@Tag("sootup")` — it only calls
`E2eScenarioSidecar.load` on temp sidecar JSON files; no SootUp scene, no
fixture compile; per #206 the cheap cells stay out of the 6 GB lane). Temp
dirs live outside `src/test/resources/e2e`, so the orphan check is untouched.

Helper (review round 1, finding 2 — load()-order constraints spelled out):
`load()` parses `expectedFacts`/`expectedAbsent`/`expectedDiagnostics`
BEFORE the envelope validation (Sidecar:75-85 vs :127), enforces non-empty
assertions (Sidecar:140), and `ExpectedFact.parse` requires
`relationshipType`/`callee` with a valid `Certainty` enum (Sidecar:340-341).
The helper therefore writes a BASE sidecar that is proven valid first: a
`scenarioId`, ONE `expectedFact` (`relationshipType: spring_bean_injection`,
`caller`/`callee` textual, `certainty: POSSIBLE`), and
`analysisContext: {kind: "spring-binding-metadata", frameworkBindingMetadata:
{...valid envelope...}}`. G1 loads this base unmutated and asserts NO throw —
that is the base-validity control every C-cell mutates. Each C-cell then
applies ONE envelope mutation to the base and asserts the throw.

Cells (each derived from the finding's equivalence classes — required vs
optional field × candidates vs resolvedBindings schema × scalar vs array
element; plus over-rejection guards):

Cells mutate the base programmatically via Jackson `ObjectNode.set`
(round 2, finding 1 — no string-replace fragility), then
`assertThrows(IllegalStateException.class, ...)` plus the message pin:
each C-cell asserts BOTH the exception type AND that the message contains
the new check's distinctive wording (`must be textual` for scalars; the
list-field/index wording for elements), so a cell cannot pass by tripping
an earlier guard
(the K127b/K123 pins-nothing class). Each cell also asserts the message
names the mutated field.

- C1 required textual scalar mistyped, candidates row: `"id": 123` → throws.
- C2 required textual scalar mistyped, resolvedBindings row:
  `"injectionOwner": true` → throws.
- C3 optional (nullable) textual scalar mistyped, candidates row:
  `"declaringType": 12.5` → throws (null/absent still allowed — preserved).
- C4 optional textual scalar mistyped, resolvedBindings row:
  `"selectionReason": []` → throws.
- C5 array ELEMENT mistyped: `"contracts": ["ok", 123]` → throws.
- C6 array element mistyped in resolvedBindings qualifiers:
  `"qualifiers": [true]` → throws; also one cell each for
  profiles/conditions (candidates-only fields).
- C7 array element null: `"contracts": [null]` → throws (null is not
  textual; `asText()` of null yields "null" today — same silent-coercion
  class).
- G1 over-rejection guard: a fully valid envelope (all textual fields, null
  optional fields, empty and non-empty arrays) loads without throwing.
- G2 boolean/int cells stay green: `"active": false`, `"parameterIndex": 1`,
  null `parameterIndex` accepted (pins that the new checks did not tighten
  the existing rules).
- G3 (round 1, finding 6) required-field present-but-null pin:
  `"id": null` → throws with `missing required field` (existing
  `requireField` behavior, previously unpinned for binding rows).

RED proof: C1-C7 fail against the current validator (it accepts the rows);
G1/G2/G3 pass (regression pins).

### Item 2 — GREEN: extend `validateBindingRow`

In `E2eScenarioSidecar.validateBindingRow`, after the existing checks:

- Per-schema textual field sets (passed in, like allowedFields/requiredFields):
  - candidates: `id, candidateType, kind` (required) + `declaringType,
    producerMethod, producerSignature` (optional/nullable)
  - resolvedBindings: `id, injectionOwner, injectionType, candidateId`
    (required) + `injectionMember, selectionReason` (optional/nullable)
- New helper `requireTextual(JsonNode row, String field, String rowLabel,
  Path dir)`: throws IllegalStateException when the node is present,
  non-null, and NOT `isTextual()`. Message mirrors the boolean check's
  shape: `"... field 'X' must be textual, got NUMBER"` (uses getNodeType()).
- Element check for the four list fields (contracts, qualifiers, profiles,
  conditions): for each element, throw when `!element.isTextual()`
  (null included — JsonNode null node is not textual). Message names the
  list field and index. NOTE (round 1, finding 5): on resolvedBindings
  rows the contracts/profiles/conditions element checks are unreachable in
  practice (those fields are not in `bindingFields`, so `rejectUnknownFields`
  fires first); the loop stays uniform over the four fields for code shape,
  with a code comment stating the check is candidates-only in practice.
- Existing rules untouched: nullable-field semantics (absent/null optional
  fields pass), boolean rule, array-ness rule, parameterIndex int rule,
  schemaVersion equality check.

### Item 3 — gates (after EVERY item — round 1, finding 3)

- `make adapter-test` (zero failures) after RED (expected: only the new
  cells fail) and after GREEN (all green).
- `make java-lint` (zero findings) after RED AND after GREEN (PMD analyzes
  test sources too; the RED commit must clear it).

### Item 4 — commits (branch issue-258-composition-guard, from the review
worktree; no force-push)

- DOCS: `docs/plans/PLAN-271.md` — this plan (ordinary documentation
  commit; lands first).
- RED_271CR1: the new test class only (documented failing).
- GREEN_271CR1: the minimal validator change.

### Item 5 — inline reply to CodeRabbit

Reply on the inline thread: valid finding, accepted; fixed in RED/GREEN
commits (SHA); note the new test class and that nullable rules are
preserved. Do NOT resolve the comment (no authorization).
Also reply to the review summary addressing the pre-merge Linked-Issues
warning with the RESOLUTION-258 stack-scope citation.
After pushing (round 2, finding 2): post `@coderabbitai full review`
per AGENTS pre-push rule (staggered behind the org's Fair-Usage window;
one trigger per window), and disposition the follow-up findings before
merge.

## Residuals / non-goals

- No blank-string validation (`"id": ""` stays accepted — the finding is
  about TYPE, not content; adding blank checks would change existing
  pinned scenario grammar).
- schemaVersion numeric coercion already rejected by the equality check.
- E2eFixtureSupport's `asText()` readers stay as-is: the sidecar validator
  is the single choke point (fail-loud at load); duplicating type checks in
  the mapper would be redundant.
- **Follow-up (impl-review round 1, finding 1 — MINOR, out of this
  finding's scope):** the same asText() silent-coercion class remains in
  the sidecar's ASSERTION-ENTRY readers — `requiredText`/`optionalText`
  (~E2eScenarioSidecar:568-577) and `ExpectedEvidence.attributes` (~:422),
  plus `scenarioId` (~:146). A mistyped `"relationshipType": 123` in
  expectedFacts flows in as "123" and fails later as a no-match instead of
  a load-time type error. The binding-envelope choke-point claim above
  covers only the frameworkBindingMetadata rows. Successor plan candidate:
  the same `must be textual` discipline on those readers.
- Impl-review round 1, finding 3 (NIT, for the record): the GREEN code
  inlines the textual loop rather than naming a `requireTextual` helper
  as this plan sketched; behavior identical, PMD placement unaffected.

## Review record

- **Round 1 (Engram-grounded adversarial subagent):** NEEDS-WORK,
  confidence 0.72 as written / ~0.93 with folds. Findings folded:
  (1) MAJOR — every C-cell must pin the exception MESSAGE (`must be
  textual` / list-field wording) plus the field name, with G1 as the
  proven-valid base every cell mutates, so no cell can pass by tripping an
  earlier guard (pins-nothing class); (2) MINOR — helper spec spells out
  load()-order constraints (expectedFacts parse before envelope
  validation, non-empty assertion, Certainty.valueOf); (3) MINOR —
  java-lint gate after RED too; (4) MINOR — plan committed as
  docs/plans/PLAN-271.md before RED; (5) NIT — code comment notes the
  contracts/profiles/conditions element checks are candidates-only in
  practice; (6) NIT — G3 pins the unpinned required-field-null boundary.
  Verified clean by round 1: field-set equivalence (exact reader match),
  committed G-scenarios unaffected, lane placement, RED-commit
  compilability, single-choke-point weakness disposition, message shape,
  schemaVersion exclusion.
- **Round 2 (same reviewer, fold verification + re-hunt):** SHIP,
  confidence 0.92. All six folds verified correct and complete (message
  wording has no collision with any existing throw site; the base sidecar
  traced line-by-line and loads clean today; gates and doc commit present;
  G3 expectation correct — required-null already fails today so it is a
  green regression pin). Two NITs folded: cells mutate via Jackson
  `ObjectNode.set` (not string replace); Item 5 adds the post-push
  `@coderabbitai full review` per AGENTS pre-push rule.

## Implementation review record

- **Round 1 (adversarial subagent, Engram-grounded):** SHIP, confidence
  0.90. Plan alignment, equivalence completeness, self-pinning, and
  boundary probes all verified green. Findings: (1) MINOR — same-class
  coercion remains in the sidecar's assertion-entry readers
  (requiredText/optionalText/ExpectedEvidence.attributes/scenarioId),
  outside this finding's scope, recorded in Residuals as a successor-plan
  candidate; (2) NIT — C6 arms 2-3 under-asserted vs the plan's letter
  (folded: each arm now also pins `must be textual`); (3) NIT — helper
  inlined instead of named `requireTextual`, behavior identical,
  recorded in Residuals; (4) reminder — Item 5's PR-side actions leave
  no repo artifact, executed on PR #271 before merge.
