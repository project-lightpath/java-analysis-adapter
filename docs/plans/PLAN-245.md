# PLAN-245 — Adopt current AnalysisContext contract fields in the loader

Issue: project-lightpath/java-analysis-adapter#245
Base: `origin/main` @ 1b338df3
Branch: `issue-245-context-contract` (worktree `../java-analysis-adapter-245`)

## Preflight facts (measured, Engram + source reads)

- The current VPE contact surface (Go,
  `vulnerability-prioritization-engine/internal/analysiscontext/context.go`, and
  `docs/vpe-output-contract.md`) lists these consumer-facing additions:
  top-level `contextDigest`, provenance `dependencyClasspathOrderFingerprint`
  and `dependencyCoordinateFingerprint`, `dependencyCoordinateManifest`
  (schemaVersion 0.1.0, fixed owner), and build Maven replay metadata
  (`activeMavenProfiles`, `mavenProfileActivationSources`,
  `mavenInvocationFingerprint`, `effectivePomFingerprint`).
- The Java loader ALREADY loads and validates everything except
  `contextDigest`:
  - `ProvenanceDocument` carries both provenance fingerprints;
    `Layer03.optionalFingerprint` validates optional lowercase 64-hex and
    `Layer03.provenance` binds them; `SemanticCallFactsJsonWriter.provenance`
    re-emits both with `putIfPresent`.
  - `Layer06.dependencyCoordinateManifest` decodes the manifest
    presence-aware with strict unknown-field rejection
    (`MANIFEST_FIELDS`/`ENTRY_FIELDS`); fingerprint required iff entries are
    non-empty.
  - `Layer04` gates replay metadata: manifest-present ⇒ all four replay
    fields required and validated (sorted/unique profiles, exact
    "explicit" source coverage, two fingerprints); replay fields without a
    manifest are rejected. The writer re-emits all four via `putIfPresent`
    and TreeMap-sorted activation sources.
- `contextDigest` TODAY: absent from `ContextDocument`, so (root mapper has
  `FAIL_ON_UNKNOWN_PROPERTIES=false`, and `rejectManifestAliases` rejects
  only three legacy manifest aliases) a context carrying `contextDigest`
  loads, but the field is silently dropped — not read, validated, exposed,
  or emitted. That is an implicit skip of a contract field; this issue
  makes the tolerance explicit.
- [SUPERSEDED by the extension plan below: VPE main now defines and
  emits contextDigest; 0.2.0 is authoritative] Contract framing
  (VPE `docs/vpe-output-contract.md`): `GraphEvidenceReport`
  is keyed BY `contextDigest`; the digest is defined over nine fingerprint
  inputs (profileDigest, sourceFingerprint, dependencyFingerprint,
  dependencyCoordinateFingerprint, dependencyClasspathOrderFingerprint,
  generatedSourceFingerprint, buildFingerprint, toolchainFingerprint,
  analyzerFingerprint) with a name-token framing distinct from
  `FingerprintValues`. It is NOT yet emitted or defined on VPE main
  (`context.go` has no field; the contract doc says it "must be defined
  before this artifact can be keyed"). `AnalysisContext.id` cannot serve
  (set from profile id on the Go side). Consequence for THIS repo: the
  adapter must never derive or fabricate `contextDigest`; it validates and
  passes it through, and `runMetadata.contextId` (from `context.id()`)
  remains the adapter's own run key — a different concept.
- Null-strictness rationale (analogy, not a verified contract rule): the
  VPE Go decode rejects explicit JSON `null` for the *provenance*
  fingerprints and requires lowercase 64-hex when present
  (`validateProvenancePresence`, context.go:97-109); the adapter's own wire
  convention is the same via `Layer03.optionalFingerprint` (absent → null,
  present-but-null → rejected through `requiredText`). The adapter's
  `contextDigest` validation follows that precedent: absent = tolerated,
  present = required nonblank + validated fingerprint, explicit null =
  rejected. Since the field is not yet defined on VPE main, this is the
  adapter choosing a consistent strictness, documented as such.
- The writer re-emits build replay metadata: the two replay fingerprints
  via `putIfPresent` (writer:175-176); `activeMavenProfiles` and
  `mavenProfileActivationSources` via null-checked puts with a TreeMap for
  the sources map (writer:167-174).

## Design

1. **Domain surface**: `AnalysisContext` is a builder-built class (not a
   record) whose field surface lives in `AnalysisContextAccessors`; the
   accessor gains an optional `contextDigest` (String, null when absent),
   a `Builder.contextDigest(String)` setter, and shape validation in the
   accessor constructor using the existing `optionalFingerprint` shape rule
   (null or `[0-9a-f]{64}`). Because the serialized form must reject
   explicit null/blank rather than normalize it away, the LOADER does the
   strict wire check (same split as `dependencyClasspathRequired`:
   wire-level strictness in layers, model-level shape validation on the
   class).
2. **Loader (raw-node parse only — the manifest precedent)**
   [SUPERSEDED by extension E1c: absent is now REJECTED with
   "contextDigest is required"]:
   `Layer06.contextInputs` parses `contextDigest` off the raw root
   JsonNode — the presence-aware source of truth — exactly like
   `dependencyCoordinateManifest`, which has NO `ContextDocument`
   component. No `ContextDocument.contextDigest` record component is
   added (a populated-never-read component would be dead surface).
   Wire check: absent ⇒ null; explicit null ⇒
   `IllegalArgumentException("contextDigest must not be null")`; present ⇒
   nonblank + `Layer00.validateFingerprint` (lowercase SHA-256). Parsed in
   `Layer06.contextInputs` and passed to the builder via
   `Layer03.baseBuilder`.
3. **Output passthrough** [SUPERSEDED and REVERSED by extension E1d
   per the owner's never-re-emit ruling: the RunMetadata field AND the
   writer emission are REMOVED in GREEN_245_3; do not re-implement
   emission]: `SemanticCallFacts.RunMetadata` gains
   `contextDigest`; `SemanticCallFactsJsonWriter.runMetadata` emits
   `contextDigest` with `putIfPresent` immediately after `contextId`.
   `RunMetadata` carries a hand-written equals/hashCode/toString — the new
   field touches six places (field, accessor, PRIVATE CONSTRUCTOR
   assignment, equals, hashCode, toString), and forgetting the constructor
   assignment ships a never-assigned field while forgetting the equals
   term silently corrupts value-based tests, so GREEN_245_1 must include
   all six edits.
   Documented meaning (5 below): passthrough of VPE's context identity, not
   consumed by `analyze`, not the GraphEvidenceReport key the adapter
   computes — VPE keys it. Existing output stays compatible for contexts
   without the field: the emitted key SET is unchanged (contextId first,
   no new key) — there is no committed byte-golden of writer output in the
   repo, so key-set/absence assertions are the assertable compatibility
   claim, not byte identity.
4. **Naming boundary kept**: `AnalysisManifest` (Lightwell attestation
   input) and `AnalysisContext` (VPE contract consumer) stay distinct
   types; no new coupling is introduced. Stated explicitly here because the
   issue's fourth scope bullet asks for it.
5. **Documentation**: `docs/flpath-5002-java-adapter.md` gains a short
   "Context digest" section: what `contextDigest` is, that the adapter
   validates-tolerates-passes-through and never derives it, that VPE keys
   `GraphEvidenceReport` from it (per `vpe-output-contract.md`), and that
   `runMetadata.contextId` remains the profile-derived run identity.
6. **Canonical contract fixture**: a committed fixture
   (`src/test/resources/serialized/analysis-context-canonical.json`)
   containing every current contract field — schemaVersion 0.1.0, id,
   fixture (id, javaRelease, repositoryPath), profile, **application**
   (id, name, repository — always emitted by the producer,
   `context.go:23`, no omitempty), framework + version + javaRelease,
   repositoryRoot + sourceRevision, selectedProfile, analysisScope,
   applicationClasses, sourceRoots + generatedSourceRoots,
   dependencyClasspath + required flag + both provenance fingerprints, the
   dependencyCoordinateManifest (non-empty, fixed owner, fingerprint), the
   four replay fields, frameworkMetadata, provenance, limitations, and
   contextDigest — with a fixed 64-hex digest value. The adapter
   tolerates-and-drops `application`, `fixture.repositoryPath`, and
   top-level `sourceRevision` today exactly as it did `contextDigest`
   pre-change (no `ContextDocument` components for the first two;
   `sourceRevision` is bound in `ContextDocument` but never read —
   `provenance.sourceRevision` is a separate required field the fixture
   still carries); including them in the fixture makes the round trip
   producer-realistic, and the test asserts load+output success WITH them
   present (explicit tolerance), without asserting their values in
   runMetadata (they are dropped by design until the contract lands them).
   The fixture MUST satisfy the model-boundary couplings in
   `DependencyCoordinateManifestValidator` and the loader-side build
   gating in `Layer04` to load at all:
   (a) manifest fingerprint == `provenance.dependencyCoordinateFingerprint`;
   (b) the manifest entry set == the normalized `dependencyClasspath` set
   (concrete, no wildcards, non-empty classpath);
   (c) all four replay fields, inside a build object, with sorted/unique
   `activeMavenProfiles` and `mavenProfileActivationSources` exactly
   `"explicit"` covering them in both directions;
   (d) non-empty concrete dependency classpath — the `required` flag is
   unconstrained by the validator (absent defaults to true at
   `Layer00.dependencyClasspathRequired`).
   All path placeholders resolve under a SINGLE substituted
   `repositoryRoot`: `sourceRoots[]`/`generatedSourceRoots[]` as
   subdirectories inside it (Layer05:35 requires
   `startsWith(repositoryRoot)`), and the `dependencyClasspath[]` and
   `manifest.entries[].classpathEntry` placeholders substitute to the
   SAME paths so coupling (b) survives normalization. The substituted
   document is written to a temp file before `AnalysisContextLoader.load`
   (which takes a `Path`), and the fixture resource is read by its exact
   classpath name (no directory discovery, so the copied-tree/#217/#231
   phantom-arm class cannot fire). The committed
   resource-with-placeholders mechanism is NEW (modeled on, not identical
   to, `SerializedDependencyCoordinateHandoffTest`'s in-memory ObjectNode
   with live @TempDir paths); placeholders in: `repositoryRoot`,
   `applicationClasses`, `sourceRoots[].path`,
   `generatedSourceRoots[].path`, `dependencyClasspath[]`,
   `dependencyCoordinateManifest.entries[].classpathEntry`. Round-trip:
   fixture → substitute → `AnalysisContextLoader.load` → domain
   assertions → `new JavaAnalysisAdapter().analyze(context,
   AnalysisGraph.empty())`+`SemanticCallFactsJsonWriter.write`
   (runMetadata-only assertions need no SootUp scene, so the cell stays
   untagged per the #206 lane convention) → runMetadata assertions
   (every loader-read contract field THAT THE WRITER EMITS in runMetadata;
   `frameworkMetadata` and `dependencyClasspath` are asserted at the
   domain level, not in the output document). New tests carry the repo's objective-mapping doc convention (FedRAMP/SOC 2/ASVS).

## TDD sequence (RED → GREEN → REFACTOR → EVIDENCE)

- **RED_245_1** contextDigest loader/model/writer cells [the
  emission-related cells are SUPERSEDED/REVERSED by extension E1d; and
  cell (f)'s "legacy minimal context still loads" claim is ALSO
  REVERSED — by E1a/E1c via E2 cells S2/D2: a 0.1.0 schema or an
  absent digest now rejects]
  (`SerializedAnalysisContextContractTest`):
  (a) absent ⇒ loads, `context.contextDigest()` null, output omits the
  key and the runMetadata key sequence is unchanged (contextId first);
  (b) present valid ⇒ exposed and emitted immediately after contextId;
  (c) explicit null ⇒ rejected; (d) blank ⇒ rejected; (e) uppercase /
  63-hex / 65-hex / non-hex ⇒ rejected with the fingerprint message;
  (f) legacy minimal context (no new fields at all) still loads and its
  output omits `contextDigest` (the assertable compatibility claim —
  no committed byte-golden exists, so key-set/absence is the contract).
  Cells (a)/(b) assert on `context.contextDigest()`, which does not yet
  exist, so RED_245_1 includes a behavior-neutral compile stub — an
  accessor returning null with NO builder/loader/writer wiring (cells
  (b)–(e) remain red, which is the red) — documented in the commit
  message per AGENTS.md.
- **GREEN_245_1** [the RunMetadata/writer edit is REVERSED by
  extension E1d in GREEN_245_3]: design items 1–3, minimal edit list:
  accessor field +
  shape validation (`AnalysisContextAccessors` + Builder setter),
  `ContextInputs` record component, `Layer03.baseBuilder` setter call,
  `Layer06` raw-node parse, `RunMetadata` six-part edit (field, accessor,
  constructor assignment, equals, hashCode, toString) + writer
  `putIfPresent` line. Measure the PMD GodClass margin for
  `SemanticCallFacts` inside this item's `make java-lint` gate — the
  class is 673 lines with a 17-field hand-written-equals RunMetadata, so
  the margin is unknown until lint runs and drives the REFACTOR_245
  decision.
- **CHARACTERIZATION_245_2 (no RED: every cell asserts existing
  behavior, so no red cell can exist — AGENTS TDD waiver documented in
  the commit message)**: canonical fixture + round-trip/characterization
  tests:
  (a) fixture loads; every field binds to the expected domain value
  (digest, both provenance fingerprints, manifest entry, four replay
  values); (b) `new JavaAnalysisAdapter().analyze(context,
  AnalysisGraph.empty())`→write output carries all of them in runMetadata
  (untagged lane per #206 — no scene needed); (c) mutating each CONTRACT
  FIELD GROUP to an invalid shape in the fixture is rejected
  (parameterized: digest null [re-asserts RED_245_1(c) in fixture
  context — defense in depth], manifest bad owner, manifest
  missing fingerprint with entries, replay missing activation source,
  unsorted profiles, short provenance fingerprint) — full-matrix
  rejection cells for the acceptance criterion "invalid
  fingerprints/manifests are rejected with explicit errors". The digest
  cells are the only new-field cells; the rest characterize existing
  rejection behavior.
- **REFACTOR_245**: only if PMD/god-class pressure forces it; behavior
  identical, documented in the commit message.
- **EVIDENCE_245**: `make adapter-test`, `make java-lint`,
  `make adapter-coverage` receipts + floor check.

## Boundary probes (AGENTS class: name/index arithmetic)

- `contextDigest` validation probed empirically for: exact 64 length, 63,
  65, uppercase hex, non-hex characters, blank, whitespace-only, explicit
  JSON null, absent field. Regex is `[0-9a-f]{64}` (no index arithmetic);
  probes confirm the regex cells rather than replace them. (No
  empty-object probe: an empty object fails earlier at schemaVersion /
  context id, so it cannot exercise digest handling.)
- `putIfPresent` emission probed for absent field (key omitted) and present
  field (key present, order immediately after contextId).

## Blast radius

[SUPERSEDED by the extension plan below: strict 0.2.0 means 0.1.0
contexts are rejected and VPE-main 0.2.0 contexts are the supported
wire.]

- No diagnostics added or removed (no certainty downgrade for any scan).
- Wire compatibility (at the time this section was written): additive
  only; superseded for the 0.2.0 extension.
- RunMetadata consumers: additive key, conditional — the contextDigest
  key itself is later REMOVED by the extension per the owner's
  never-re-emit ruling.

## Confidence

**0.94.** All six field groups verified against BOTH sides of the contract
(Java loader layers read in full; Go struct + decode validation + contract
doc read in full). Adversarial plan-review rounds 1–3 (independent
subagents) returned 0 blockers; the 8+9+6 findings (notably: raw-node-only
parse, fixture validator/loader couplings, the applicationClasses and
`application`/`fixture.repositoryPath` fixture omissions [majors], the
single-repositoryRoot placeholder containment invariant, RED compile stub,
six-part RunMetadata edit, lane choice, characterization naming) were all
dispositioned by plan edits in the same change. The sole remaining
uncertainty is VPE PR #18 landing an emitted `contextDigest` framed
differently than the documented digest — validation-tolerate-passthrough
is agnostic to that (the framing lives in VPE), and schemaVersion 0.1.0
gates the shape. JDK17 bootstrap lanes' runtime is the only environmental
dependency (pinned by `make`).

## Extension plan — strict VPE 0.2.0 reconciliation in PR #249 (owner decision)

Owner decision (this session, 2026-12-12): extend PR #249 in place. While
the PR was in review, VPE merged upstream PRs #18 and #28; the live
contract is now context schemaVersion 0.2.0 + manifest schemaVersion
0.2.0 with a REQUIRED top-level contextDigest. The owner rulings
(recorded in PR #251's RESOLUTION-244, ratified by jordigilh) bind this
extension: VPE owns the contract and computes contextDigest and the
coordinate/order fingerprints; the Java loader is a pure consumer — load
and validate, never compute or RE-EMIT; strict 0.2.0 preferred over
dual-accept. The duplicate #245 preflight's plan (bc768612, now
incorporated here; its branch and worktree will be deleted) supplies the
C1-C6 change set, adapted below.

### E1. Production changes (strict, no dual-accept)

- E1a context schema pin: `AnalysisContextLoaderSupport
  .SUPPORTED_SCHEMA_VERSION` 0.1.0 → 0.2.0 (loader rejects older
  contexts; VPE's own decode is equally strict — "re-prepare the
  context").
- E1b manifest schema pin: `AnalysisContext
  .DependencyCoordinateManifest.SUPPORTED_SCHEMA_VERSION` 0.1.0 → 0.2.0.
- E1c contextDigest REQUIRED on the serialized path: absent → explicit
  "contextDigest is required" (mirrors VPE's `context_digest_missing`);
  present → nonblank lowercase 64-hex (existing wire check); explicit
  null/blank/malformed rejected (existing cells stay). The programmatic
  Builder path keeps the digest OPTIONAL (adapter-internal contexts and
  e2e fixtures are not VPE emissions).
- E1d never compute or re-emit (ruling): the adapter does NOT verify the
  digest against provenance (VPE does, pre-emission), and — REVERSING
  the earlier passthrough — `SemanticCallFactsJsonWriter` must NOT emit
  contextDigest; the RunMetadata field/accessor added in GREEN_245_1 is
  REMOVED (dead surface once emission goes); `AnalysisContext
  .contextDigest()` accessor + loader remain the consumer surface.
  runMetadata continues to carry no digest and to key by context.id();
  VPE keys GraphEvidenceReport by the contextDigest it computed. Scope
  of the re-emit ban: it applies to `contextDigest` — the
  GraphEvidenceReport key VPE validates pre-emission; the runMetadata
  manifest/provenance/replay mirror is the pre-existing, already
  reviewed passthrough surface the owner did not withdraw. R-cell
  addition: pin that the serialized handoff.schemaVersion now mirrors
  0.2.0 in runMetadata (previously 0.1.0; deliberate drift, unpinned
  today). The earlier docs section and RED/GREEN cells asserting
  emission are updated to pin NON-emission (output compatibility with
  the ruling).
- E1e order-fingerprint coupling (mirror of VPE
  validateManifestPresence/validateAbsentManifest): manifest
  PRESENT_NONEMPTY ⇒ provenance dependencyClasspathOrderFingerprint
  REQUIRED; manifest ABSENT or PRESENT_EMPTY ⇒ it must be NULL
  (non-empty classpath outside VPE emission is impossible; empty
  classpath means the fingerprint is absent by contract). Enforced in
  `DependencyCoordinateManifestValidator`.
- E1f manifest row strictness (VPE 0.2.0 row identities): row
  `classpathEntry` must be ABSOLUTE in the JSON (no silent
  repositoryRoot resolution — explicit error on relative rows); a row
  OUTSIDE repositoryRoot requires its row `fingerprint` (external
  identity `external:<digest>`); in-root rows may omit it (repo
  identity). `classifier` becomes BLANK-TOLERANT at the wire (absent or
  blank "" → null, mirroring upstream decodeCoordinateRow, which accepts
  "" with no classifier validation; today Layer05.manifestEntry rejects
  "" via optionalText→requiredText — the M5 cell needs this fix); the
  blank tolerance is a CLASSIFIER-SPECIFIC read (new helper or
  field-scoped call), never a change to `optionalText`, which the
  entry-fingerprint and provenance fields keep rejecting blanks;
  the model's optionalValue blank→null normalization then applies.
  Boundary probe: lexical startsWith prefix-overlap (/repo vs /repo2)
  stays guarded by the existing per-component startsWith path
  semantics, verified empirically before GREEN.
- OUT OF SCOPE (documented tolerances, per the incorporated plan):
  legacy path-only classpath tolerance (no manifest + non-empty
  classpath, wildcards only when manifest absent) remains — VPE enforces
  manifest-required before emission, and the tolerance serves
  adapter-internal dev contexts and existing cells; removing it exceeds
  the issue's acceptance and is recorded as a residual follow-up.
  Top-level unknown-field tolerance remains (it is what accepts the
  producer's application/fixture.repositoryPath/sourceRevision).
  FrameworkBindingMetadata 0.1.0, SemanticCallFacts artifact 0.1.0, and
  AnalysisManifest/attestation 0.1.0 are separate adapter-owned
  artifacts — untouched.

### E2. Test matrix (RED cells; extend SerializedAnalysisContextContractTest)

- S1 0.2.0 full-contract context loads (canonical fixture, updated).
- S2 0.1.0 context rejected explicitly; S3 manifest 0.2.0 accepted,
  0.1.0/9.9.9 rejected explicitly (behavior change pinned).
- D1 valid digest exposed; D2 ABSENT → "contextDigest is required"
  (REVERSES the earlier absent-tolerance cell); D3 malformed rejected;
  D4 schema error precedence pinned.
- F1–F6 order-fingerprint coupling: PRESENT_NONEMPTY+order-fp loads;
  +absent rejected; ABSENT/PRESENT_EMPTY with order-fp rejected; legacy
  absent+absent loads; coordinate-fingerprint mismatch still fires.
- M1 in-root row without row fingerprint loads; M2 external row with
  fingerprint loads; M3 external row without fingerprint rejected;
  M4 relative row rejected (boundary probes: single-char relative,
  degenerate, exact boundary); M5 classifier "" tolerated (normalized).
- R1 round trip: canonical fixture → analyze → facts output carries
  manifest (0.2.0) + replay + fingerprints and does NOT contain a
  contextDigest key; R2 every issue-named field read on the model;
  R3 serialized handoff.schemaVersion mirrors 0.2.0 in runMetadata
  (deliberate drift from the pre-extension 0.1.0; pin it).
- Reversal cells: the earlier "absent digest tolerated / emitted after
  contextId" cells are REWRITTEN to the required/non-emitted contract
  (edits to SerializedAnalysisContextContractTest are sanctioned — it
  is this PR's own file).

### E3. Sanctioned existing-test fixture edits (GREEN, data only)

Files carrying serialized 0.1.0 context fixtures (anchored by rule,
not stale line numbers; GREEN locates them by compile/RED failure and
each literal is re-read before editing; upstream VPE contract
literals are read via `git show upstream/main:internal/analysiscontext/...`
in the sibling checkout — its working tree is on a PRE-0.2.0 fork
branch, NEVER read from the checked-out tree): `AnalysisContextLoaderTest` (the
serialized context schemaVersion literal only — its
frameworkBindingMetadata "0.1.0" literal is binding metadata, NOT
context schema, and stays), `SourceArchiveInputModeTest`,
`ManualAnalysisAdvisoryTest`, and `SerializedDependencyCoordinate
HandoffTest` (root schemaVersion + manifest schemaVersion + the
programmatic Handoff/manifest constructor literals). NO E2eFixtureSupport
edit exists (reviewer-verified phantom: its only "0.1.0" is binding
metadata). Each serialized builder gets exactly: schemaVersion → "0.2.0"
(context and manifest), a valid canonical contextDigest, and — for the
HandoffTest coordinate fixtures, whose PRESENT_NONEMPTY manifests pair
with fingerprints — a valid canonical
provenance.dependencyClasspathOrderFingerprint (E1e makes it REQUIRED;
without this, every positive load in that file goes red and its
assertThrows cells would pass for the wrong rule — a masked weakening).
The mutation-rejection cells must still fire on their ORIGINAL rules:
the implementer re-runs and confirms each assertThrows error message
class unchanged. The SAME data-only treatment applies to
`SerializedAnalysisContextContractTest`'s own `writeContext` helper
literals (root schemaVersion and manifest schemaVersion → 0.2.0; the
digest default is already present), with the same message-class
re-confirmation for its digest-rejection cells. Assertions are NOT weakened; only fixture input data
moves. The handoff test's PRESENT_EMPTY manifest-construction cell
DELIBERATELY KEEPS its "0.1.0" manifest literal (it keeps throwing on
the model schema pin — and the NEW companion cell constructs the same
PRESENT_EMPTY manifest with 0.2.0 + a fingerprint and pins the original
fingerprint-must-be-omitted rule). The programmatic Handoff
constructor literals update to 0.2.0 (Handoff does not validate
schemaVersion — behavior-neutral either way). The legacy path-only cell
keeps loading (out-of-scope tolerance pinned by F5-style cells). FrameworkBindingMetadata "0.1.0" literals (JavaAnalysis
AdapterTest etc.), AnalysisManifestTest, AttestationReverseChainJson
Writer, and SemanticCallFactsJsonWriter schema constants are NOT context
schema — untouched.

### E4. Documentation

flpath-5002-java-adapter.md "Context digest" section rewritten:
0.2.0 pins; required-on-serialized-path; the nine provenance inputs and
VPE's GraphEvidenceReport keying; the consumer split (format+presence
only, never compute, never re-emit — analyze does not consume the
digest); tolerated-and-dropped fields unchanged. The SAME file's
dependency-handoff section keeps a "supported 0.1.0 shape" example with
a 0.1.0 manifest — updated to 0.2.0 (else the doc teaches producing a
context the loader rejects). docs/user-guide.md's hand-produced-context
field list pins "schemaVersion (0.1.0)" — updated to 0.2.0 with the
required-contextDigest note. RESOLUTION-245.md gains the extension
record and the rejected-passthrough ruling reversal.

### E5. TDD sequence

- RED_245_3: all new/reversed failing cells + updated canonical fixture.
- GREEN_245_3: E1 plus the sanctioned fixture-data edits; gates
  `make adapter-test` + `make java-lint`.
- REFACTOR_245_3 only if forced; EVIDENCE_245_3 gate receipts; docs.
- Delete the duplicate preflight's branch issue-245-loader-contract-
  fields and worktree (local only; relay-sanctioned cleanup).
- Reply to CodeRabbit on the PR when the new CI run completes.

Confidence (post plan-review round 1: 6 findings — 2 majors — all
  dispositioned in this edit): 0.9 — every wire rule is read from upstream
VPE main source (context.go/profile.go/coordinates.go), the duplicate's
independently-derived plan corroborates the change set, and the reuse
surfaces (loader, validator, my contract test) are already read in full.
Open for review: the RunMetadata-removal reversal (compile impact on
equals/hashCode/toString and any consumers) and the full-tree sweep for
other serialized 0.1.0 fixtures (e2e/java25 resources).

## Disposition plan — CodeRabbit PR-249 review (single unresolved thread)

CodeRabbit's full review of PR #249 left exactly one unresolved inline
thread (Minor / Functional Correctness / quick win), at
`SerializedAnalysisContextContractTest.canonicalContext`
(lines 294–301): the fixture's path placeholders are substituted by raw
string replacement into the JSON text before parsing, so a temp path
containing `"` or `\` produces invalid JSON and all three canonical cells
fail before the loader runs — on a path class the loader itself permits.

Triage (Engram attempt + source read): VALID and worth fixing. JUnit's
`@TempDir` names are safe on default TMPDIRs, but the failure mode does
not depend on JUnit — any hostile TMPDIR breaks the cells, and the
harness defines correctness for future fixture growth. Disposition:
ACCEPT.

### WI-D1 (test-harness only; no production code)

Refactor `canonicalContext` to parse the fixture FIRST and substitute
through Jackson node APIs:

1. Read the fixture resource bytes → `JSON.readTree` → recursive
   `substitutePlaceholders(JsonNode, Map<String, String>)` walk that
   replaces each placeholder token inside text-node values
   (`ObjectNode.put` / `ArrayNode.set`), so Jackson performs any
   escaping at write time — then apply the mutation consumer and
   serialize.
2. Substitution is a SINGLE regex pass over each text value with tokens
   alternated LONGEST-FIRST (`Matcher.appendReplacement` never rescans
   inserted text), so a token-shaped literal inside a substituted value
   cannot be re-replaced, and a future token that prefixes another
   cannot corrupt the longer one. Placeholders keep substring semantics
   within a text value (they are whole values in the fixture today).
3. New probe cell (AGENTS escape/hostile-character + token-overlap probe
   class): `placeholderSubstitutionKeepsJsonHostilePathsValid` —
   substituting a value containing `"`, `\`, AND a token-shaped literal
   (`@sourceRoot@`) through the same node-API helper, serialize,
   re-parse, and assert the value survived intact — including the
   token-shaped literal, pinning both escaping and no double
   substitution; no loader call (existence checks would reject the fake
   path — the probe targets JSON validity, not path policy).
4. The three existing canonical cells keep their assertion content —
   they now exercise the tree-based path; class re-run 9+1 cells green;
   the commit message documents the harness-only blast radius (no
   production surface, no diagnostics, no lane changes).

RED/GREEN note: this is a test-harness hardening disposition, not a
production behavior change — per the repo's review-disposition
precedent (commits e3d2d277, 56c4bfab), one disposition commit carries
the refactor + probe cell + re-run receipt; a degenerate RED on test
code itself would test the test harness, not behavior.

Confidence: **0.95** (five-line harness change in our own new test
file; the failure mode and the fix are verified against the code at
lines 294–301, and the fix is exactly the one CodeRabbit specified).
