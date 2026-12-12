# PLAN-256 — Close the path-only classpath tolerance: strict manifest-required dependency evidence

Issue: project-lightpath/java-analysis-adapter#256
Base: `origin/main` @ 8af5d6d3 (post-#255)
Branch: `issue-256-strict-classpath` (worktree `../java-analysis-adapter-256`)

## Preflight facts (measured, Engram + source reads)

- VPE 0.2.0 contract law (upstream/main, `validateAbsentManifest`
  context.go:499-511): a NON-EMPTY `dependencyClasspath` REQUIRES a
  `dependencyCoordinateManifest` ("non-empty dependencyClasspath requires
  dependencyCoordinateManifest"); `dependencyClasspathRequired` cannot be
  true with an empty classpath; wildcard entries are rejected outright
  ("no path-only mode"). Engram semantic triage also confirmed the replay
  rule: `validateReplayMetadataPresence` (context.go:543-557) gates
  replay metadata on `isMavenTool` — non-Maven build evidence cannot
  carry Maven replay metadata; a Maven build under a manifest requires
  complete replay. `isMavenTool` is `EqualFold(TrimSpace(tool), "maven")`
  (prepare.go:477-479).
- The Java loader (post-#255) diverges in exactly three ways:
  1. `DependencyCoordinateManifestValidator.validateAbsent` does not
     check classpath emptiness — an absent manifest with a NON-EMPTY
     classpath loads (path-only tolerance), producing dependency facts
     with no coordinate evidence.
  2. `Layer05.dependencyPath` permits wildcards exactly when the manifest
     is absent (`allowWildcard = !manifestPresent`);
     `Layer01.validWildcard`/`Layer04.validateWildcardPath` exist only to
     support that mode. The manifest-present path already rejects
     wildcards (`validator.validatePresentNonEmpty` isWildcard check).
  3. `Layer04.validateHandoffMetadata` gates replay presence on
     `manifest.present()` with NO tool check — a gradle-tool context with
     a manifest + replay metadata loads here and is rejected by VPE.
- Top-level `sourceRevision` (Engram triage of consumers, this cycle):
  VPE consumes it as a CONSISTENCY CROSS-CHECK — required non-blank
  (`validateContextIdentity`, context.go:304-306) and equal to
  `provenance.sourceRevision` (context.go:307-308; also checked against
  the matched revision in internal/analysis/stage.go:611). The Java side
  binds it in `ContextDocument` but never reads it. A validation-only
  mirror is a pure-consumer move (permitted by the binding ruling: load
  and validate; no computation, no re-emission, no new output).
- `application` / `fixture.repositoryPath`: triaged — application is
  consumed VPE-SIDE for prepare/matching identity
  (`RepositoryAnalysisProfile.ValidateFor`, profile.go:514-532;
  `TargetApplicationSet.Select`) and the AssessmentInput join is
  coordinator-side per VPE issue #35 ("the gap is the join, not the
  data"); a facts-side consumer is being defined by VPE #35/#34 right
  now. Binding speculatively stays forbidden; watch items below.
- Cells relying on the tolerance today (to be reversed, sanctioned):
  `SerializedDependencyCoordinateHandoffTest`
  `legacySerializedContextKeepsPathOnlyEvidenceAndDoesNotInferCoordinates`
  (~:98-114) and `serializedPathPolicyPreservesWildcardsAndRejectsUnsafe
  Inputs` (~:374-418, wildcard-positive cells). Dev workflows that used
  path-only contexts migrate to explicit manifest rows (the #244 helper
  is the eventual coordinate producer; fixtures carry explicit rows
  until then).

## Design

- **W1 manifest-required (WIRE only — model boundary untouched)**:
  `Layer05.addDependencyClasspath` rejects a non-empty resolved
  classpath when `inputs.manifest()` is absent, with
  "non-empty dependencyClasspath requires dependencyCoordinateManifest:
  re-prepare the context with dependency coordinates".
  `DependencyCoordinateManifestValidator.validateAbsent` is NOT touched:
  the programmatic Builder surface and the wildcard-expansion feature
  family (`SootUpInputLocationFactory` bounded expansion and its
  `dependency_enumeration_limit`/`dependency_wildcard_archive_skipped`
  diagnostics) depend on programmatic no-manifest contexts and stay
  reachable — issue #256 freezes the programmatic surface explicitly.
  (The existing `dependencyClasspathRequired`-with-empty-classpath rule
  already lives at the wire, `Layer05.addDependencyClasspath:102-104` —
  NOT in `validateAbsent`; that parenthetical was corrected from review.)
- **W2 wildcard removal (wire, concrete mechanics)**:
  (a) delete `Layer05.dependencyPath`'s wildcard early-return
  (`if (isWildcard(path)) return path;`) and its `allowWildcard`
  parameter — the path flows into `validateNormalizedPath`; (b)
  `validateNormalizedPath` gains the explicit wildcard rejection:
  `isWildcard ⇒ throw "<label> contains an invalid wildcard: <value>"`
  (the message carried today by `validateWildcardPath`, retained so
  existing wildcard-message cells keep their message); (c)
  `Layer04.validateWildcardPath` and `Layer01.validWildcard` become
  dead and are REMOVED (verified: no other wire caller passes
  `allowWildcard=true`). X2 asserts the MESSAGE, not just the exception
  class.
- **W3 Maven-tool gating (wire) — SANCTIONED OVER-STRICTNESS, not a
  mirror**: `Layer04.validateHandoffMetadata` requires, when the manifest
  is present, a Maven build tool (`trim + equalFold("maven")`). A
  non-Maven tool with replay metadata rejects with "non-Maven build
  evidence cannot carry Maven replay metadata: <tool>"; a manifest under
  a non-Maven tool with NO replay metadata rejects with "dependency
  coordinate manifest requires a Maven build tool: <tool>". RECORDED
  DIVERGENCE (review finding 5): upstream `validateReplayMetadataPresence`
  accepts manifest + non-Maven tool + no replay (early-exit nil), and it
  reclassifies PRESENT_EMPTY as absent before the tool check; the Java
  side rejects both because `present()` is presence-aware and the
  existing model coupling requires manifest⇄replay completeness. This
  is stricter than upstream in the fail-closed direction, sanctioned by
  the issue text ("manifest + non-Maven tool → reject"), documented in
  RESOLUTION-256 — a maintainer tracing "VPE symmetry" will find the
  divergence named, not hidden.
- **W4 sourceRevision validation mirror (wire)**:
  top-level `sourceRevision`: required non-blank — absent/blank rejects
  "analysis context sourceRevision is required"; must equal
  `provenance().sourceRevision()` — mismatch rejects
  "analysis context sourceRevision must match provenance.sourceRevision"
  (both messages mirror VPE verbatim). Parsed in `Layer06` alongside the
  digest/provenance binding (no raw-node scan needed — `ContextDocument`
  already binds the field; read it and compare against the bound
  provenance document). Model surface unchanged (not added to
  `AnalysisContext`).
- **Cells** (RED_256_1). New contract-test cells:
  X1 non-empty classpath + absent manifest rejected with the
  re-prepare message; X2 wildcard classpath rejected WITH the invalid-
  wildcard message, with and without a manifest; X3 manifest + gradle
  tool + complete replay rejected (replay-metadata rule); X3b manifest +
  gradle tool + NO replay rejected on the Maven-tool rule (message pins
  the rule, not the exception class); X3c PRESENT_EMPTY manifest + gradle
  tool + no replay rejected on the Maven-tool rule (pins the Java-side
  over-strictness cell — upstream would accept); X4 sourceRevision
  absent / blank / whitespace / EXPLICIT NULL (boundary probe for the
  bound-not-raw claim) / mismatch rejected; X5 a legacy-free minimal
  context (empty optional classpath, digest, 0.2.0) still loads; X6
  empty optional classpath, manifest absent, replay metadata present ->
  rejected with "replay metadata requires a dependency coordinate
  manifest" (re-homes the rule whose only current cell W1 preempts).
  Canonical cells unchanged.

  **Sanctioned existing-test edits** (each enumerated; the RED
  expectation is that EXACTLY these flip or migrate, nothing else):
  1. `SerializedDependencyCoordinateHandoffTest`
     `legacySerializedContextKeepsPathOnlyEvidenceAndDoesNotInferCoordinates`
     — flips to rejection (renamed + javadoc REWRITTEN to the new
     business objective: dependency evidence requires coordinate
     manifest coverage; no invented coordinates).
  2. `SerializedDependencyCoordinateHandoffTest`
     `serializedPathPolicyPreservesWildcardsAndRejectsUnsafeInputs` and
     the wildcard-positive cells in it — the wildcard-acceptance cells
     flip to invalid-wildcard rejections (renamed + javadoc rewritten).
  3. `AnalysisContextLoaderTest.loadsVpeContextAndPreservesBuildAnd
     ProvenanceHandoff` — its serialized fixture (non-empty classpath,
     no manifest, no replay) MIGRATES (data-only) to a manifest-positive
     context: explicit coordinate rows covering its classpath entries +
     provenance order/coordinate fingerprints + replay metadata, keeping
     the cell's handoff-preservation intent as a positive load.
  4. `SerializedDependencyCoordinateHandoffTest.writeContext`,
     `SourceArchiveInputModeTest.writeContext`,
     `ManualAnalysisAdvisoryTest.serializedContext` — each gains
     top-level `sourceRevision` equal to its provenance value
     (data-only; required by W4). The contract-test `writeContext` and
     canonical fixture already carry it.
  5. `SerializedDependencyCoordinateHandoffTest
     .serializedFreshnessIdentitiesDistinguishLegacyAndChangedReplayInputs`
     — the legacy BASELINE arm (writeContext coordinates=false:
     non-empty classpath, no manifest) can no longer serialize post-W1.
     Sanctioned redesign: the legacy arm becomes an EMPTY-optional-
     classpath, manifest-absent context (clear classpath, required=false);
     its wire-level "legacy" meaning — no coordinate/order/replay
     metadata — is what the freshness objective tests, and the
     FreshnessSnapshot assertions are unchanged.
  6. `SourceArchiveInputModeTest.loaderParsesBinaryArchiveMode` — its
     writeContext builds no manifest and the cell adds a binary jar to
     the classpath; W1 would reject — and the classpath mutation CANNOT
     be dropped: `AnalysisContextInputModeValidator
     .validateBinaryArchiveMode` requires a non-empty classpath at the
     model boundary for BINARY_ARCHIVE (AnalysisContextInputMode
     Validator:87-90), so an empty-classpath BINARY_ARCHIVE fixture is
     invalid too. Sanctioned manifest-positive migration in the item-3
     pattern: keep the binary jar, ADD a manifest row covering it
     (in-root — the jar sits under repositoryRoot temp/, so no row
     fingerprint needed) + owner + manifest fingerprint + provenance
     order/coordinate fingerprints + replay metadata + **a build object
     with tool "maven"** (this builder has NO build block at all, unlike
     the item-3 fixture — the manifest-present gate requires a build
     object (Layer04) and this same PR's W3 gate requires a Maven tool;
     replay metadata alone satisfies neither). The cell's assertions
     (inputMode, empty sourceRoots) are untouched; the W1 overlap is the
     cost of the input-mode model invariant, not a coverage choice.
  7. `SerializedDependencyCoordinateHandoffTest.replayWithoutManifest`
     — post-W1, the W1 error precedes `validateHandoffMetadata` on every
     non-empty-classpath fixture, so this cell stops exercising its
     named rule. Sanctioned: re-home the rule coverage as X6 in the
     contract test (empty optional classpath, manifest absent, replay
     fields present -> rejected with "replay metadata requires a
     dependency coordinate manifest"); the original cell stays and is
     re-asserted under the W1 message (it still rejects).
  Programmatic API and every programmatic test unchanged.
- **Docs**: user-guide dependency section (manifest required for
  non-empty classpath; no wildcards), flpath-5002 dependency-handoff
  paragraph ("optional for backward compatibility" becomes "required
  when the classpath is non-empty; absent manifest requires an empty
  optional classpath"), RESOLUTION-256.
- **Out of scope**: binding `application` / `fixture.repositoryPath`
  (watch items); programmatic `Builder` surfaces; the #244 helper.

## Contract-watch (live VPE components, re-triage triggers)

| Component | Status | Outcome | Adapter action |
|---|---|---|---|
| VPE #35 AssessmentInput join | **Asked and answered** — `docs/plans/PLAN-16-assessment-provider.md` §2.1-2.3 (VPE worktree, confidence 0.91, adversarial review in flight): the provider joins EXTERNALLY from coordinator state — matching status supplies application/revision/artifactDigest; the `AnalysisContext` (valid at decode) supplies `application.id`/`sourceRevision`/`selectedProfile`; the #34 handoff (`TargetEvidence.Application/Revision/ContextDigest`) binds artifacts to the target before the provider sees them. "Neither `SemanticCallFacts` nor the path-witness attestation must carry `TargetApplication`, application id/name/repository, or the target revision." The provider's facts-payload guarantees are the three `coverage` counters and the two `limitations` arrays — additive, optional, failed closed if absent; the adapter already emits and pins them. | **`application` and `fixture.repositoryPath` are drop-by-design, permanent** (tolerated-and-dropped; never bound, never emitted); no adapter change. This answer is plan-level until #35 lands — its own review may revise §2; a revision re-opens the watch item. `sourceRevision` stays load-boundary validation only (mirror of VPE's own decode; §2.1's "drop-by-design" concerns payloads, not loader input) |
| VPE #34 path-witness artifact | §2.3 deference: artifact kind/envelope/binding/rejection and the per-CVE verdict surface are #34's; a bytes-only #34 delivery degrades to `under_investigation`, never `known_affected` | separate cycle for the adapter attestation-output surface when #34's contract lands |
| VPE #24 artifact-subject binding | not yet schedulable (owner word) | same fork as #35's §2.1, binding side — likely resolved by the same external-join design; keep watching |

## TDD sequence

- RED_256_1: flipped + new cells (X1-X6), handoff reversals. Expected
  red: X1-X4 (incl. the X3b/X3c message pinning) and the flipped
  tolerance cells (which still load). X5 and X6 are EXPECTED-GREEN
  controls at RED (X5 pins that the rules do not over-reject; X6's
  rule — manifest-absent + replay — already fires today at Layer04 and
  the re-home exists only because W1 will preempt the ORIGINAL cell),
  and the canonical/green cells stay green.
- GREEN_256_1: W1-W4 + dead-helper removal + docs. Gates `make
  adapter-test` + `make java-lint`.
- REFACTOR_256_1 only if PMD forces; EVIDENCE_256_1 receipts + resolution
  record; PR + `@coderabbitai full review`; inline disposition.

## Boundary probes

- Wildcard boundary: `*` alone, `*.jar`, `dir/*/x.jar`, embedded `*`
  mid-name (`a*b.jar`), exactly-one-`*` old-acceptance vs new rejection;
  non-wildcard `a.jar.extra` prefix-overlap still loads.
- isMavenTool mirror: "maven", " Maven ", "MAVEN", "mvn" (must REJECT —
  tool name is not tool id), "".
- sourceRevision mirror: absent, blank, whitespace, mismatch with
  provenance, exact-equal boundary.

## Blast radius

- Behavior REMOVAL on the serialized wire only. The programmatic Builder
  surface — including the wildcard-expansion feature family and its
  diagnostics — is untouched (W1/W2 are wire-only by design).
- Every rejection is explicit with a producer-fix message. No scan
  diagnostics; no output-format change (facts keep the reviewed
  passthrough surfaces).
- The three divergences vs upstream documented in RESOLUTION-256:
  manifest-required (W1 — same rule upstream, new here at the wire),
  wildcard rejection (W2 — strictly mirrors upstream), Maven-tool
  gating (W3 — sanctioned over-strictness incl. the PRESENT_EMPTY and
  no-replay sub-cases upstream accepts).
- In-flight dependency: none blocking — VPE #35's answer affects only the
  `application` watch item, not this scope.

## Confidence

**0.93 pre-review -> revised post-review round 1** (2 blockers + 1 major
found and dispositioned: W1 moved wire-only preserving the programmatic
surface and the wildcard-expansion feature family; the complete
sanctioned-edit enumeration for all six serialized fixtures; the W4
fixture migrations for the three sourceRevision-less builders; the W3
divergence recorded as sanctioned over-strictness with its message
rules; W2 mechanics made concrete with message-pinning cells; the
explicit-null sourceRevision boundary probe). Round 2: 2 blockers + 1
minor dispositioned (the freshness legacy-baseline redesign; the
binary-archive cell redesigned manifest-positive after rounds 3-4
caught the BINARY_ARCHIVE non-empty-classpath model invariant and the
missing build/tool-maven block; the replay-without-manifest rule
re-homed as X6; red-expectation controls made explicit) — the
serialized-builder enumeration is closed and every work item has an
enforcement cell with correct red/green expectations. Every remaining
divergence verified against upstream source read this cycle (rounds:
0.30 revise -> 0.72 PAF -> 0.88 PAF -> 0.90 clean-after-fixes,
each dispositioned; reviewer stated no fifth round needed).
