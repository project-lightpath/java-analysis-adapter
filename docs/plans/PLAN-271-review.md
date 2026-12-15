# PLAN-271-review — CodeRabbit review follow-up on PR #271 (#258 part B)

Status: RESIDUAL scope, round 2. The CodeRabbit finding's envelope-row
fix (RED_271CR1 d10652eb / GREEN_271CR1 e700e2fc / fold 9d4e9181,
plan `docs/plans/PLAN-271.md`) is COMPLETE and pushed by the parallel
#271 follow-up lane. This plan covers the remaining, complementary
work: closing the coercion class that PLAN-271's own fold commit
recorded as the successor-plan candidate ("the same asText() coercion
class remains in the sidecar's assertion-entry readers
(requiredText/optionalText/ExpectedEvidence.attributes/scenarioId)"),
plus the coverage cells this plan's adversarial review rounds found
missing from the committed matrix.

Trigger record: the first full CodeRabbit review landed 2026-12-14
22:49Z (review 6341039799, CHILL, run `deb96cb5…`): one inline finding
(comment 4921444184, `E2eScenarioSidecar.java:204-206` + :223 —
textual fields and array elements validated for presence/shape only,
then silently coerced via `asText()`) and one pre-merge
"Linked Issues check" warning.

## Triage (unchanged by the parallel work)

- **CR-1 (inline 4921444184)** — VALID; the envelope-row scope is
  DONE by PLAN-271 (verify: `validateBindingRow` now type-checks
  textual scalars and every array element). The weakness-disposition
  sweep (AGENTS: audit EVERY caller and path through the weak code)
  extends to the sidecar's assertion-entry readers, where the same
  silent-coercion class remains OPEN:
  - `requiredText`/`optionalText` (ExpectedFact relationshipType/
    caller/callee, ExpectedEvidence kind/path, ExpectedAbsent
    relationshipType/callee/caller, ExpectedDiagnostic code/path/
    detail) coerce via `asText()`. Worst manifestation: a mistyped
    `expectedAbsent.callee`/`caller` coerces to `"123"`, matches no
    fact, and the absence pin passes VACUOUSLY — a silent green, the
    exact defect class AGENTS names ("mistyped suite input must be
    visible").
  - `ExpectedEvidence.attributes` values coerce via `asText()` (the
    matching side is `Map<String,String>`, so a coerced `"2"` can
    false-match a `"2"` attribute), and a NON-OBJECT `attributes`
    node yields zero fields via `fields()` — silently loosening the
    match to any same-kind evidence.
  - Top-level `scenarioId` coerces via `asText(default)` (reach: it
    mislabels assertion-failure messages; the run id comes from the
    directory names, impl-review round 1 finding 3).
  - Attribute KEYS are JSON-object keys, hence strings by
    construction; a typo'd key fails loud in `matches()` — no guard
    needed (disposition).
  - `certainty`/`status` mistyped scalars already fail loudly via
    `Enum.valueOf(asText(...))` (`IllegalArgumentException`) — loud is
    loud; documented residual, not widened.
  - `schemaVersion` non-textual fails loudly by construction (no
    scalar type stringifies to `"0.1.0"`). Documented residual.
  - `matrixProvenance` and `analysisContext.note` are raw-`JsonNode`
    passthroughs — never coerced. Disposition: no guard needed.
- **CR-2 (Linked Issues warning)** — stack scope; acceptance spans
  the stacked PRs (#269 capture harness, #272 demo wiring) per
  PLAN-258 D4/F11; dispositioned in the PR thread 2026-12-14 23:20Z.
  Not actionable in #271. (PLAN-258.md/RESOLUTION-258.md live on the
  part-A branch and arrive with #269.)

## Residual fix (this plan)

All changes in `E2eScenarioSidecar.java` (harness source, additive)
plus edits to the EXISTING `E2eScenarioSidecarValidationTest` (a test
class — this plan sanctions the edit explicitly, AGENTS zero-edit
rule; new cells are namespaced f*/c8/g4+ to avoid colliding with the
committed g1-g3/c1-c7 cells).

Empirical collateral sweep (2026-12-14, Python probe over all 87
committed sidecars): zero non-textual scalars, array elements,
attribute values, non-object `attributes`, or non-textual
`scenarioId` anywhere — the tightening breaks no existing fixture.

### Changes

1. **Shared helper** `textualOrNull(JsonNode node, String field, Path
   scenarioDirectory, String entryKind)`: returns `null` for
   missing/JSON-null; requires `isTextual()` otherwise and throws
   `invalid sidecar <dir>: <entryKind> field '<f>' must be textual,
   got <NodeType>` (the committed envelope wording — one discipline,
   one message family; review round 2, finding 2).
2. **`requiredText(node, field, dir, entryKind)`**: reworked to route
   through the helper; missing/JSON-null throws the standard
   `… <entryKind> entry is missing required field '<f>'` (replacing
   the divergent context-free `sidecar field is required: <f>`
   message — review round 2, finding 4; nothing pinned the old
   wording). All four parse sites pass `dir` + entry kind
   (`expectedFact`, `evidence`, `expectedAbsent`, `expectedDiagnostic`).
3. **`optionalText`**: same routing, null for absent/JSON-null.
4. **`ExpectedEvidence.parse`**: `attributes` must be an OBJECT when
   present-non-null (`… field 'attributes' must be an object, got …`);
   every VALUE must be textual. Keys: string by construction.
5. **`scenarioId`**: present-non-null must be textual
   (`… field 'scenarioId' must be textual, got …`); absent keeps the
   directory-name default.
6. **No `E2eFixtureSupport` change** (its coercions run only on
   envelope rows already type-checked by `validateBindingRow`; sole
   caller behind `E2eScenarioSidecar.load`).
7. **Production loader stays out of scope** (verified disposition,
   review round 2): `AnalysisContextLoaderLayer02` binds the VPE
   handoff via Jackson databind `String` fields + `required()` null
   checks + `contextDigest`; a coerced id degrades to no-match →
   abstention — the safe direction. Not a #271 change.

### Test matrix (RED first; cells added to the existing class)

- **f1** `expectedAbsent[0].callee = 123` → throws `must be textual`
  (the vacuous-green closure).
- **f2** `expectedFacts[0].evidence[0].attributes = {"candidateCount": 2}`
  → throws (attribute VALUE number).
- **f3** `evidence[0].attributes = 123` → throws `must be an object`.
- **f4** `expectedDiagnostics[0].code = 7` → throws.
- **f5** `scenarioId = 99` → throws.
- **c8** `candidates[0].contracts = [{}]` (OBJECT element) → throws
  `must be textual` — the one element type the committed c5-c7 cells
  do not pin (number/boolean/null are pinned; the code path is
  uniform, so c8 pins it).
- **g4** boundary/control: empty-string required textual fields load
  (`callee: ""` on the fact AND `id: ""` on the envelope candidate —
  empty component boundary; `isTextual("")` is true, distinct from
  absent/null), and the loaded sidecar ROUND-TRIPS
  (`frameworkBindingMetadata()` non-null, ids preserved) so the
  control pins the preserved rules rather than merely not throwing
  (review round 1, finding 3c).
- **g5** `expectedFacts[0].callee = null` → throws the standard
  `missing required field` message — pins the null vs mistyped
  message distinctness on the fact side (review rounds 1-2).
- **g6** parse-order pin: one sidecar with BOTH a mistyped fact
  `callee` and a mistyped envelope `id` asserts the FACT error fires
  first — `load()` parses assertions before validating the envelope;
  deterministic, both loud (review round 2, finding 5).

RED proof: f1-f5 fail today (the readers coerce silently); c8/g4/g5/g6
pass or fail as analyzed (g5 already passes — it pins existing
`requireField` behavior on the fact side; c8 already throws — the
committed element loop is type-uniform; both are regression pins, per
the committed G-cell precedent of pinning existing rules).

### Commit sequence and gates

- This plan revision: ordinary documentation commit.
- `RED_271R2`: the f1-f5, c8, g4-g6 cells only (compiles; the f-cells
  fail against the current readers).
- `GREEN_271R2`: changes 1-5 above — the minimal change turning the
  RED cells green without loosening any committed cell.
- Gates after the GREEN item (RED cells fail the suite by design;
  the RED proof is the class-level run showing exactly the f-cells
  red): `make adapter-test` (zero failures), `make java-lint` (zero
  findings). No production file touched; the class stays in the
  default fast lane (no sootup tag); adapter-coverage unaffected by
  construction (bundle covers main classes only).
- Adversarial implementation review after GREEN; loop until
  confidence >90%; push (no force); reply inline to comment
  4921444184 with actions; no comment resolution without
  authorization.

### Adversarial loop record

- Round 1 (this plan, original scope): 6 findings (2 major, 2 minor,
  2 nit), 78% — class-scope extension, production disposition,
  matrix/boundary cells, citation dependency.
- Round 2 (against the parallel implementation): 5 findings
  (1 major — the plan contradicted the tree the parallel lane had
  built; 3 minor — message wording, attributes shape, C2 site
  accuracy; 1 nit — parse-order masking), 70%. This residual
  revision incorporates all of them.
- Implementation review round 1 (on RED_271R2/GREEN_271R2): 4
  findings at 88% — f6: non-array `expectedFacts[].evidence`
  iterates the node's values (an object's fields become rows; an
  empty object would pin zero evidence and match vacuously) — the
  same silent-loosening class, closed with an array-shape guard in
  GREEN_271R3; g7: `requiredText`'s unified missing-required branch
  pinned via `expectedAbsent.relationshipType`; g8: the
  absent-`scenarioId` load path pinned (the default value itself is
  unobservable by construction — the field feeds only failure
  messages); nit 3: the
  scenarioId comment reach corrected (failure-message labels, not
  the run id). All four closed in the same change per AGENTS.
  Round 2: one wording nit folded (this g8 note); verdict 96%,
  zero blockers/majors — push bar cleared.
