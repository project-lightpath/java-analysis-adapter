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

Scope ruling (plan-review round 1, finding 1 — accepted): the flagged
weakness is the SIDECAR GRAMMAR's text handling, not one row type.
Per AGENTS.md's weakness-disposition rule (close the class, not the
site), the fix extends the textual discipline to every sidecar site
that coerces a scalar via `asText()` / `requiredText` / `optionalText`.
An empirical sweep of ALL 87 committed sidecars (2026-12-14, Python
probe over `src/test/resources/e2e/**/expected-facts.json`) found ZERO
non-textual scalars or array elements anywhere — the tightening breaks
no existing fixture.

### Changes (all in `E2eScenarioSidecar.java`, additive)

1. **Shared textual helper**: `textualOrNull(JsonNode, String field,
   Path scenarioDirectory, String entryKind)` — returns `null` for
   missing/JSON-null, requires `isTextual()` otherwise, and throws the
   existing error style: `invalid sidecar <dir>: <entryKind> field
   '<f>' must be a string, got <NodeType>`.
2. **Envelope rows** (`validateBindingRow`): required fields (`id`,
   `candidateType`, `kind`; `id`, `injectionOwner`, `injectionType`,
   `candidateId`) must be textual after the presence check; optional
   nullable textual fields (`declaringType`, `producerMethod`,
   `producerSignature`, `injectionMember`, `selectionReason`) throw
   when present, non-null, and not textual (absent/JSON-null keep
   parsing to `null` — nullable rules preserved); every element of
   `contracts`, `qualifiers`, `profiles`, `conditions` must be textual
   (numbers, booleans, nulls, objects, arrays all throw
   `… element of field '<f>' must be a string, got <NodeType>`).
3. **Fact-grammar rows**: `requiredText`/`optionalText` are reworked to
   route through `textualOrNull` (they gain the `scenarioDirectory` +
   entry-kind parameters; all four parse sites — ExpectedFact,
   ExpectedEvidence, ExpectedAbsent, ExpectedDiagnostic — keep
   behavior for well-formed input). This closes the worst sibling
   manifestation: a mistyped `expectedAbsent.callee`/`caller` used to
   coerce to `"123"`, match nothing, and pass vacuously — a silent
   green. Evidence `attributes` VALUES must be textual too (the
   matching side is `Map<String,String>`, so a coerced `"123"` could
   false-match a `"123"` attribute).
4. **No `E2eFixtureSupport` change**: the suite path is the only
   caller and always goes through `E2eScenarioSidecar.load`, which
   validates first; `springBindingMetadataContext` is package-private
   test support invoked solely by the suite's `spring-binding-metadata`
   arm. (Verified by sweep: no other caller on the branch.)

### Dispositions (reviewed, no code change)

- **Production loader is out of scope** (plan-review round 1, finding
  2): `AnalysisContextLoaderLayer02.bindingMetadata` binds the VPE
  handoff via Jackson databind with `required()` null checks and a
  `contextDigest` cross-check; a numeric id coerces to a non-matching
  candidate id, which degrades to abstention — the SAFE direction per
  AGENTS (a false DEFINITE is the primary bug class; here the failure
  direction is a lost fact, visible as an unresolved/absent fact, not a
  fabricated one). The sidecar is the TEST grammar; the handoff is the
  PRODUCTION grammar with its own validation surface. Not a #271
  change; no follow-up needed beyond this record.
- **`certainty`/`status` mistyped scalars** already fail loudly via
  `Enum.valueOf(asText(...))` → `IllegalArgumentException`. A different
  exception family than the grammar's `IllegalStateException`, but loud
  is loud — a harness-load failure either way. Documented residual;
  not widened (a valueOf-tightening would add a check the enum parse
  already enforces).
- **`schemaVersion` non-textual** fails loudly by construction: no
  scalar type stringifies to `"0.1.0"`, so the equality check rejects
  it (message says "must be \"0.1.0\"", which is accurate about the
  value even when the complaint is really the type). Documented
  residual.
- **PLAN-258 citation dependency**: `docs/plans/PLAN-258.md` and
  RESOLUTION-258 live on the stack's part-A branch
  (`issue-258-spring-binding-metadata`, PR #269) and are not on this
  branch; they arrive when #269 merges. The R3-6/D4 citations above
  refer to that record.

### Test matrix (RED first — new class, default fast lane)

New `E2eScenarioSidecarValidationTest` (no sootup tag: it builds no
scene, only loads sidecar JSON from temp dirs). Each negative cell
writes a minimal valid sidecar (`expectedFacts` non-empty, kind
`spring-binding-metadata` where the envelope is probed, `plain`
otherwise) with exactly one mistyped field and asserts
`IllegalStateException` from `E2eScenarioSidecar.load`:

Envelope rows:
- R1 `candidates[0].id = 123` (required, NUMBER)
- R2 `candidates[0].kind = true` (required, BOOLEAN)
- R3 `resolvedBindings[0].candidateId = 12.5` (required, number)
- R4 `candidates[0].declaringType = 42` (optional textual, NUMBER)
- R5 `resolvedBindings[0].injectionMember = false` (optional textual)
- R6 `candidates[0].contracts = ["demo.A", 7]` (element NUMBER)
- R7 `candidates[0].contracts = [true]` (element BOOLEAN)
- R8 `candidates[0].profiles = [{}]` (element OBJECT)
- R9 `resolvedBindings[0].qualifiers = [null]` (element NULL)

Fact grammar:
- F1 `expectedAbsent[0].callee = 123` (the vacuous-green cell)
- F2 `expectedFacts[0].evidence[0].attributes {"candidateCount": 2}`
  (attribute value NUMBER)
- F3 `expectedDiagnostics[0].code = 7` (requiredText site)

Controls and boundaries:
- C1 a fully valid envelope loads AND round-trips:
  `sidecar.frameworkBindingMetadata()` non-null, candidate/binding ids
  preserved as loaded — pins the nullable rules (absent + JSON-null
  optionals) rather than just "doesn't throw" (review round 1,
  finding 3c). Includes a required textual field as EMPTY STRING
  (empty component boundary: `isTextual()` is true for `""`, so empty
  text stays legal — distinct from absent/null).
- C2 a required textual field present as JSON `null` throws the
  EXISTING "missing required field" message — pins that the null and
  non-textual failure modes stay distinguishable by message (review
  round 1, finding 5).

### Commit sequence and gates

- Documentation commit: this plan (no red-first cell needed — docs are
  ordinary commits, owner direction 2026-12-08).
- `RED_271` commit: the validation-test class only (compiles; every
  negative cell fails against the current validator, which accepts the
  mistyped rows; C1/C2 behavior as analyzed).
- `GREEN_271` commit: the `validateBindingRow` extension above — the
  minimal change that turns the RED cells green.
- Gates after each code commit: `make adapter-test` (zero failures),
  `make java-lint` (zero findings). No production file is touched, so
  the adapter-coverage floor is unaffected by construction; the new
  class carries no `@Tag("sootup")` and stays out of the 6 GB lane.
- Zero edits to existing tests: the only existing file touched is
  `E2eScenarioSidecar.java` (harness source, not a test), extended
  additively inside `validateBindingRow` and the `requiredText`/
  `optionalText` helpers — sanctioned by this plan and already
  sanctioned additively by PLAN-258's R3-6 discipline.

### Adversarial loop

Plan review subagent (full-tree sweep, CodeRabbit-style, grounded in
the repo record) before implementation; round 1 (2026-12-14) returned
6 findings (2 major, 2 minor, 2 nit) at 78% confidence — all six
addressed above: class-scope extension (finding 1), production-loader
disposition (2), matrix cells for BOOLEAN/OBJECT elements, explicit
empty-string and null-required boundary cells, and a round-tripping
control (3), PLAN-258 dependency note (4), message-distinctness cell
(5), schemaVersion disposition (6). Loop continues until zero
actionable findings and confidence >90%. Implementation review
subagent after GREEN; loop until confidence >90%; then push and reply
inline to comment 4921444184 (actions only — no resolution without
authorization).
