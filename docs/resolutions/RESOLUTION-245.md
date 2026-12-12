# RESOLUTION-245 — Adopt current AnalysisContext contract fields in the loader

Issue: project-lightpath/java-analysis-adapter#245
Plan: `docs/plans/PLAN-245.md` (4 adversarial review rounds, all findings
dispositioned before implementation).

## What landed

- **`contextDigest` (the only contract field the adapter did not handle)**:
  previously a top-level `contextDigest` was silently dropped by the root
  mapper (`FAIL_ON_UNKNOWN_PROPERTIES=false`). It now follows
  validate-tolerate-passthrough:
  - absent — tolerated; output key set unchanged (contextId first, no new
    key);
  - present — nonblank lowercase 64-hex SHA-256 required;
  - explicit JSON `null` — rejected at the wire
    (`AnalysisContextLoaderLayer06.contextDigest`);
  - exposed as `AnalysisContext.contextDigest()` and emitted in
    `runMetadata` directly after `contextId`.
  The adapter never derives the digest. VPE keys `GraphEvidenceReport`
  from it; the framing lives on the VPE side
  (`vpe-output-contract.md`). `runMetadata.contextId` remains the
  profile-derived run identity — a different concept.
- **Already-adopted groups confirmed loaded and validated with dedicated
  fixture-context cells**: provenance
  `dependencyClasspathOrderFingerprint` + `dependencyCoordinateFingerprint`,
  `dependencyCoordinateManifest` (schema 0.1.0, fixed owner, fingerprint
  coupling), and the four Maven replay fields.
- **Canonical full-contract fixture** committed at
  `src/test/resources/serialized/analysis-context-canonical.json`
  (placeholder-substituted at runtime under a single repository root),
  with load/bind, round-trip, and rejection-matrix tests
  (`SerializedAnalysisContextContractTest`).
- **Documentation** (`docs/flpath-5002-java-adapter.md`): new "Context
  digest" section states the handling policy and names the remaining
  tolerated-and-dropped producer fields (`application`,
  `fixture.repositoryPath`, top-level `sourceRevision`) as explicit
  residuals.
- `AnalysisManifest` (Lightwell attestation input) remains a distinct
  type; no coupling introduced.

## Boundary decision

Top-level `sourceRevision`, `application`, and `fixture.repositoryPath`
are still tolerated-and-dropped (documented, no longer implicit-by-
silence). Dissolving them into domain fields belongs to the producer
contract landing a consumer need — tracked as a follow-up in the issue
discussion, not smuggled into #245.

## Gates

- `make adapter-test`: BUILD SUCCESS, zero failures across all surefire
  executions (full suite run twice: after GREEN_245_1 and after
  CHARACTERIZATION_245_2; the contract class reports 9/9 in the final
  run's fresh reports).
- `make java-lint`: PASS — PMD new findings 0, CPD new duplications 0,
  one baseline finding resolved; SemanticCallFacts GodClass margin
  green under the pinned Temurin 17.0.21.1.
- CI lanes (adapter-coverage 85% floor, supply-chain, license-inventory)
  run on the PR.

## Residuals

- VPE PR #18 lands the emitted `contextDigest`; if its final wire framing
  differs from the documented digest, only VPE code changes — the
  adapter's validate-tolerate-passthrough is framing-agnostic and
  schemaVersion-gated (0.1.0).
- The three tolerated-and-dropped fields above become explicit contract
  work when VPE defines consumers for them.

## Extension record — strict VPE 0.2.0 migration (#254)

PR #249 landed the 0.1.0-era adoption. VPE then merged upstream PRs #18/#28
making the live contract 0.2.0 (required `contextDigest`, manifest and
context schema pins, order-fingerprint coupling, row identity rules);
per the owner's extend-in-place decision the migration was drafted as the
reviewed extension plan in `docs/plans/PLAN-245.md` and implemented for
follow-up issue #254:

- Context and manifest schema pins 0.1.0 → strict 0.2.0; older contexts
  are rejected explicitly (dual-accept declined per the owner ruling).
- `contextDigest` REQUIRED on the serialized path ("contextDigest is
  required", mirroring `context_digest_missing`); explicit null, blank,
  and malformed values rejected; shape-only validation — the adapter
  never recomputes the digest from provenance (VPE verifies pre-emission)
  and, per the binding never-re-emit ruling, **no longer emits it**: the
  #249 runMetadata passthrough and RunMetadata surface were REMOVED; the
  facts document carries no `contextDigest` key and VPE keys
  `GraphEvidenceReport` from the digest it computed.
- `dependencyClasspathOrderFingerprint` coupling mirrored in
  `DependencyCoordinateManifestValidator`: required with a non-empty
  classpath under a manifest, forbidden when the classpath is empty.
- Manifest row identity rules: `classpathEntry` absolute in the JSON;
  external rows (outside the repository root) require a row
  `fingerprint`; in-root rows may omit it; empty `classifier` accepted
  and normalized (classifier-specific wire tolerance — the entry
  fingerprint keeps strict blank rejection).
- Programmatic builder contexts keep the digest optional (not VPE
  emissions). Data-only fixture updates in the four serialized test
  builders; the PRESENT_EMPTY 0.1.0 literal cell deliberately keeps
  pinning the schema rule and a new companion cell pins the original
  fingerprint-must-be-omitted rule at 0.2.0.
- Documented tolerances (residual): legacy path-only classpath, top-level
  unknown-field acceptance for `application`/`fixture.repositoryPath`/
  top-level `sourceRevision`, FrameworkBindingMetadata/attestation/
  SemanticCallFacts 0.1.0 schemas (separate adapter-owned artifacts).
