# PLAN-271-review — CodeRabbit review follow-up on PR #271 (#258 part B)

Trigger: the first full CodeRabbit review landed 2026-12-14 22:49Z
(review 6341039799, run `deb96cb5-22d1-4557-bde6-f103d0243a69`, profile
CHILL). One inline finding and one pre-merge check warning. This plan
triages both, fixes the actionable one under the repo's TDD gates, and
records the disposition of the non-actionable one.

## Triage

### CR-1 (inline comment 4921444184, `E2eScenarioSidecar.java:206`) — VALID, NEW, FIX

**Finding (Minor / Functional Correctness / Quick win):** "Validate
textual fields and array elements before conversion." `requireField`
checks only presence: `candidates[0].id = 123` passes validation and
`E2eFixtureSupport` then silently coerces it via `asText()`. Likewise
`"contracts": [123]` passes the is-array check; a numeric (or null,
boolean, object) array element becomes a bogus text value downstream.

**Triage against the record:** the PLAN-258 review record (R3-6
"sidecar grammar discipline") established the fail-loud grammar
(unknown-field rejection, kind guard, `schemaVersion "0.1.0"`), and a
later implementation-review round ("review finding 5", cited in the
code comment at the type-discipline block) added type checks for the
fields whose Jackson coercions flip grading invisibly: booleans
(`asBoolean` → false), list-shaped fields, and `parameterIndex`. The
TEXTUAL fields were never covered, and a workspace sweep (all branches
of the #258 stack) finds no negative validation cell exercising the
envelope grammar at all — the finding is a real, unaddressed gap in
the carrier's stated fail-loud contract ("nothing else parses").

**Severity direction:** test-support code only (`E2eScenarioSidecar` /
`E2eFixtureSupport` are harness classes; no production grading path
reads the sidecar). The risk is a mistyped scenario fixture silently
passing green — the exact "stale/mistyped suite input must be visible"
defect class AGENTS.md names. Safe direction is fail-loud rejection.

### CR-2 (pre-merge "Linked Issues check", warning) — NOT ACTIONABLE IN #271

CodeRabbit flags that #258's acceptance (capture real
spring-boot-example metadata, `proven_by_composition` /
`unique_candidate_wiring` demo-chain tests) is not fully covered by the
stack it can see (#271 + #272; it rates #269 "Uncertain" because it is
not in the stack review evidence). The #258 work is deliberately split
across the stacked PRs — #269 (part A, capture harness +
`SpringBindingMetadataCaptureTest`), #271 (part B, D3 guard + carrier +
red scenarios), #272 (characterization) — per PLAN-258's D4 ruling that
acceptance spans multiple PRs, with the demo-repo `run-demo.sh` merge
step a named follow-up. Nothing in #271 can close that gap; the warning
is the stack's, not this PR's. Disposition: reply inline citing
PLAN-258 D4 and the #269 evidence; no code change.

## Fix plan for CR-1

Minimal, mirrors the existing type-discipline style in
`validateBindingRow`:

1. **Required textual fields** (`id`, `candidateType`, `kind` on
   candidates; `id`, `injectionOwner`, `injectionType`, `candidateId`
   on resolvedBindings — every field in the two `requiredFields` sets
   is textual): after the presence check, require `isTextual()`; a
   present-but-non-textual value throws
   `invalid sidecar …: frameworkBindingMetadata.<list> row field
   '<f>' must be a string, got <NodeType>`.
2. **Optional nullable textual fields** (`declaringType`,
   `producerMethod`, `producerSignature` on candidates;
   `injectionMember`, `selectionReason` on resolvedBindings): throw the
   same error when present, non-null, and not textual. Absent or JSON
   null keeps parsing to `null` (existing nullable-field rules
   preserved).
3. **Array element check**: every element of `contracts`,
   `qualifiers`, `profiles`, `conditions` must be textual (numbers,
   booleans, nulls, objects, arrays all throw
   `… element of field '<f>' must be a string, got <NodeType>`).
4. **No `E2eFixtureSupport` change**: the suite path is the only
   caller and always goes through `E2eScenarioSidecar.load`, which
   validates first; `springBindingMetadataContext` is package-private
   test support invoked solely by the suite's `spring-binding-metadata`
   arm. (Verified by sweep: no other caller on the branch.)

### Test matrix (RED first — new class, default fast lane)

New `E2eScenarioSidecarValidationTest` (no sootup tag: it builds no
scene, only loads sidecar JSON from temp dirs). Each negative cell
writes a minimal valid sidecar (`expectedFacts` non-empty, kind
`spring-binding-metadata`) with exactly one mistyped envelope field and
asserts `IllegalStateException` from `E2eScenarioSidecar.load`:

- R1 `candidates[0].id = 123` (required, NUMBER)
- R2 `candidates[0].kind = true` (required, BOOLEAN)
- R3 `resolvedBindings[0].candidateId = 12.5` (required, number)
- R4 `candidates[0].declaringType = 42` (optional textual, NUMBER)
- R5 `resolvedBindings[0].injectionMember = false` (optional textual)
- R6 `candidates[0].contracts = ["demo.A", 7]` (element NUMBER)
- R7 `resolvedBindings[0].qualifiers = [null]` (element NULL)
- C1 valid envelope with string ids, absent + null optional textuals,
  and a textual-only array loads cleanly (control — pins that the
  nullable rules are preserved and no valid fixture regresses).

Boundary probes (AGENTS boundary-condition rule): a required textual
field present as empty string stays valid (`isTextual` true — the
carrier treats empty text as text); this is probed in C1.

### Commit sequence and gates

- Documentation commit: this plan (no red-first cell needed — docs are
  ordinary commits, owner direction 2026-12-08).
- `RED_271` commit: the validation-test class only (compiles; every
  negative cell fails against the current validator, which accepts the
  mistyped rows; C1 passes).
- `GREEN_271` commit: the `validateBindingRow` extension above — the
  minimal change that turns the RED cells green.
- Gates after each code commit: `make adapter-test` (zero failures),
  `make java-lint` (zero findings). No production file is touched, so
  the adapter-coverage floor is unaffected by construction; the new
  class carries no `@Tag("sootup")` and stays out of the 6 GB lane.
- Zero edits to existing tests: the only existing file touched is
  `E2eScenarioSidecar.java` (harness source, not a test), extended
  additively inside `validateBindingRow` — sanctioned by this plan and
  already sanctioned additively by PLAN-258's R3-6 discipline.

### Adversarial loop

Plan review subagent (full-tree sweep, CodeRabbit-style, grounded in
the repo record) before implementation; implementation review
subagent after GREEN; loop until no actionable findings and
confidence >90%; then push and reply inline to comment 4921444184
(actions only — no resolution without authorization).
