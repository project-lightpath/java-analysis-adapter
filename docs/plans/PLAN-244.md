# PLAN-244 — Move Java/Maven coordinate evidence into the adapter

Issue: #244. Branch: `issue-244-maven-coordinate-evidence`, based on origin/main
`1b338df3`. Related-but-separate: #245 (LOADER adopts contract fields) — the
consumer/loader side is explicitly OUT of scope here; zero edits to
`AnalysisContextLoader*`, `AnalysisContext` model semantics, or any existing
test.

## Problem and boundary

VPE PR #6 (squash-merged 917018f, 2026-12-12) reduced the Go repository to the
language-neutral `AnalysisContext` contract. The pinned Maven runner, the Maven
coordinate resolver protocol, effective-POM canonicalization (XML c14n), and
Maven invocation/replay parsing were deleted from the Go repository — this
issue is the sole tracker for producing that evidence in Java. The Java adapter
must provide a helper surface that VPE prepare can invoke, producing:

- resolved Maven coordinate rows for the runtime classpath,
- artifact SHA-256 fingerprints,
- effective-POM canonicalization/fingerprint,
- Maven invocation fingerprint and active-profile replay metadata,
- pinned/offline Maven execution (offline resolution; see decision D2).

Boundary (issue): no Go code in this repo; VPE calls the helper, it does not
embed it; the helper produces evidence, VPE emits and validates the
`AnalysisContext`. Acceptance (owner comment, 2026-12-12T00:36Z): output must
satisfy `docs/analysis-context-dependency-coordinates.md` on VPE main; concrete
(non-wildcard) classpath entries; complete replay metadata; a manifest
fingerprint over the rows; no path-only fallback. Tests must cover success,
missing artifact, fingerprint mismatch, and replay mismatch. Existing
manual-analysis behavior stays intact.

## Preflight facts (verified 2026-12-12, this worktree)

### Contract state on VPE main (commit afa6151)

1. `docs/analysis-context-dependency-coordinates.md` on VPE **main now specifies
   manifest schema `0.2.0`** (updated by VPE PR #18 at 12:21Z — twelve hours
   AFTER the owner comment named `0.1.0`). VPE main code
   (`internal/analysiscontext/coordinates.go`,
   `DependencyCoordinateManifestSchemaVersion = "0.2.0"`; `context.go` decode
   rejects anything else with "re-prepare with schema 0.2.0"). Row shape is
   unchanged 0.1.0→0.2.0 (`classpathEntry`, `groupId`, `artifactId`, `version`,
   optional `classifier`, optional `fingerprint`).
2. Manifest fingerprint definition (VPE `coordinateFingerprint`):
   `FingerprintValues(base, per-row: label, groupId, artifactId, version,
   classifier, fingerprint)` where `FingerprintValues` writes each string
   followed by one NUL, and `base` = the context's provenance
   `dependencyFingerprint`. Row order: rows labeled by identity
   (`repo:<repo-relative>` for entries under the context repositoryRoot, else
   `external:<row fingerprint>` — an external row WITHOUT a fingerprint is an
   error), then stable-sorted by (label, coordinate tuple) byte-wise.
3. Replay metadata lives in `build`: `activeMavenProfiles` (must be sorted and
   unique), `mavenProfileActivationSources` (every entry must be `explicit`),
   `mavenInvocationFingerprint` and `effectivePomFingerprint` (lowercase 64-hex
   SHA-256). A Maven-tool context requires ALL replay fields present
   (`validateReplayMetadataPresence`); a non-Maven context must carry none.
4. Classpath occurrences: duplicate classpath entries are preserved and ordered;
   rows bind DISTINCT entries only; duplicate row `classpathEntry` values are
   rejected; wildcard entries are rejected, not expanded.
5. Current VPE main carries NO caller for the helper: the pinned runner was
   deleted inside PR #6 before merge. The Java side now OWNS the helper
   protocol.

### Recovered reference implementations (deleted from the Go repo, recovered
read-only from VPE PR #6 commits — NOT copied into this repo, mirrored only to
ignored scratch)

- `tools/maven-coordinate-resolver/**` at fdf7444b (deleted ad18f45b): the Java
  helper — `Main.java` (1023 lines), hand-rolled strict JSON parse + canonical
  stringify (byte-sorted keys), offline Maven Resolver 1.9.25 runtime-classpath
  resolution from the seeded repository, artifact SHA-256 rows, occurrence
  owner-index computation, invocation-fingerprint recompute-and-verify,
  effective-POM canonicalization via a DOM walk + fingerprint verify,
  remote-repository prohibition (file: under the seeded repo only).
- `analysiscontext/resolver.go` at ad18f45b (deleted 9370670): helper protocol
  — request/response schema (both `0.1.0`), helper version `0.1.0`, resolver
  `1.9.25`, row + occurrence validation, canonical JSON, invocation fingerprint
  preimage rule (fingerprint field emptied, activeProfiles sorted byte-wise,
  mount IDs sorted byte-wise with container paths `/external/<index>`).
- `analysiscontext/effective_pom.go` + `internal/c14n11/canonical.go` at
  ad18f45b (deleted 9370670): effective-POM fingerprint = SHA-256 over
  canonical bytes; c14n11-v1 byte rules (below); unstable-absolute-path
  rejection after replacement.
- `analysiscontext/pinned.go` at ad18f45b (deleted 9370670): the Docker pinned
  runner — Go, out of scope here (decision D2).

### Byte-rule divergence found in preflight (must be pinned by vectors)

The deleted Go `c14n11.Canonicalize` and the deleted Java `canonicalElement`
are NOT byte-identical in general:

- Go preserves mixed content in document order (children: elements and
  non-whitespace text interleaved); the Java DOM walk appends ALL text before
  ALL child elements.
- Go re-renders XMLSchema-instance attributes as `xsi:<local>` regardless of
  the document prefix; Java keeps the document spelling.
- Go rejects any XML directive and non-whitespace text outside the root.

They agree on the common effective-POM subset (no mixed content, no xsi
attributes). Decision D1: this repo ports the **Go c14n11-v1 semantics** (the
stricter, order-preserving rules) as the owned byte rule, pins golden vectors,
and names the canonicalizer version `project-lightpath/c14n11-v1` unchanged.
Golden vectors are generated by RUNNING the recovered Go code (Go 1.26 is on
this host; scratch module outside the tree) so the port is provably bit-equal
to the deleted reference, and the vectors land as committed test fixtures.

### Existing adapter state

- `AnalysisContext.DependencyCoordinateManifest` / entries model
  (`SUPPORTED_SCHEMA_VERSION = "0.1.0"`) and
  `DependencyCoordinateManifestValidator` are the CONSUMER side (#245's).
- `SerializedDependencyCoordinateHandoffTest` (774 lines) exercises the
  consumer model; untouched.
- `ManualAnalysisMain` is the manual CLI; untouched. Acceptance "manual analysis
  intact" = the full `make adapter-test` suite stays green (it contains
  `ManualAnalysisAdvisoryTest` etc.).
- Jackson (`jackson-databind`) is an existing runtime dep; the loader's strict
  MAPPER pattern (`STRICT_DUPLICATE_DETECTION`, `FAIL_ON_TRAILING_TOKENS`) is
  the house style for strict decode.
- Flat single package `com.projectlightpath.analysis.java`; coverage lane
  excludes only `ManualAnalysisMain.class`; JaCoCo line floor 0.85 bundle-wide.

## Design

### New classes (all in `com.projectlightpath.analysis.java`, PMD-sized)

1. `MavenEvidenceWire` — helper protocol constants: request/response schema
   `0.1.0`, helper version `0.1.0`, resolver version `1.9.25`, canonicalizer
   version `project-lightpath/c14n11-v1`, request field set (17 fields, exact
   match to the recovered protocol), occurrence keys, generated-step rules.
2. `MavenEvidenceJson` — strict JSON→`Map<String,Object>` decode (Jackson
   strict mapper + explicit field-kind validation: strings nonblank, integer
   occurrence indices via exact `BigInteger`, arrays of nonblank strings,
   scalar-string maps, no unknown/missing fields, no nulls) and canonical
   JSON stringify (byte-sorted object keys via UTF-8 byte comparison, Java
   reference escaping — no HTML escaping, numbers as originally parsed).
   Duplicate-key and trailing-token rejection ride the strict mapper.
3. `MavenInvocationFingerprint` — preimage rule: canonical stringify of the
   request object with `mavenInvocationFingerprint` forced to `""`; also
   validates that the request's `activeProfiles` are sorted+unique byte-wise
   and `mountMap` is sorted by ID with container paths exactly
   `/external/<index>` (the request MUST arrive canonical; a non-canonical
   request is a replay-mismatch error, never silently normalized).
4. `XmlC14n` — c14n11-v1 port over a namespace-aware, secure DocumentBuilder
   (disallow-doctype-decl, no external entities, XInclude off): local names,
   xmlns declarations dropped, XSI-namespace attributes rendered
   `xsi:<local>`, attributes byte-sorted, CRLF/CR→LF normalization, document
   order children (elements + non-whitespace text), one root required,
   comments/PIs/directives excluded, `& < > "` escaping. Golden vectors from
   the recovered Go implementation.
5. `EffectivePomCanonicalizer` — effective-POM → canonical bytes: read,
   CRLF/CR→LF, replace seeded-repository spelling with `${seeded-repository}`,
   workspace dir with `${workspace}`, project POM spelling with
   `${workspace}/pom.xml` (in that order), then `XmlC14n`; then reject
   unstable absolute paths (ported pattern
   `(?:^|[\x20\t\r\n="'(])/[A-Za-z0-9._-]+(?:/[A-Za-z0-9._-]+)+`); fingerprint
   = SHA-256 of the canonical bytes; verify against the request's
   `effectivePomFingerprint` (mismatch = coded failure).
6. `MavenProjectPoms` — secure namespace-aware POM reader; direct+
   active-profile dependency extraction (scope default `compile`); file-only
   repository validation (any declared repository URL must be `file:` under
   the seeded repository; `http:`/`https:` rejected BEFORE any resolver
   machinery is constructed).
7. `SeededRuntimeResolver` — offline Maven Resolver runtime resolution:
   `session.setOffline(true)`, `ignoreArtifactDescriptorRepositories(true)`,
   update policy NEVER, checksum policy FAIL, local repository manager over
   the seeded repository, remote list EMPTY, file transport only (HTTP
   transport dependency is NOT added); runtime-classpath filter
   (`JavaScopes.RUNTIME`); every unresolved artifact or resolution exception
   → coded `missing_seeded_artifact` failure (no silent skip).
8. `MavenArtifactDigests` — lowercase-hex SHA-256 of artifact files
   (NOFOLLOW open, regular-file check).
9. `MavenEvidenceRows` — occurrence loop with the recovered semantics:
   position-stable occurrence indices; absolute-normalized concrete paths
   (wildcard/relative → coded failure); coordinate binding by seeded-repo
   artifact path; missing coordinate → coded `classpath_coordinate_mismatch`;
   first-occurrence owner tracking (duplicates in the classpath preserved as
   occurrences but bound by one row); rows byte-sorted by path; response
   occurrence list emitted with (classpathEntry, occurrenceIndex, ownerIndex).
10. `MavenEvidenceService` — orchestration (`resolve(request)`): decode →
    invocation-fingerprint verify (replay mismatch) → remote-repo rejection →
    effective-POM fingerprint verify (fingerprint mismatch) → offline runtime
    resolution (missing artifact) → rows/artifact digests → response
    (identity fields echoed, `activeMavenProfiles` echoed,
    `mavenProfileActivationSources` = every active profile → `"explicit"`,
    occurrences, rows). All failures are coded, fail-closed exceptions
    (`MavenEvidenceFailure` with a stable code and message); NOTHING is
    skipped silently (AGENTS: incomplete scan visibility — here the helper
    fails the whole invocation instead of emitting partial evidence).
11. `MavenCoordinateEvidenceWriter` — evidence emission for VPE prepare:
    rows → the VPE-owned manifest JSON (schemaVersion `0.2.0`, owner
    `vulnerability-prioritization-engine/analysiscontext.Coordinator.Prepare`,
    rows serialization-sorted by classpathEntry byte-wise, `classifier` and
    `fingerprint` omitted when empty, non-empty manifest carries lowercase
    64-hex fingerprint) + the manifest fingerprint over the rows
    (`DependencyCoordinateFingerprinting` port of VPE
    `coordinateFingerprint`; identity labels `repo:<relative>` /
    `external:<row fingerprint>`; external rows without a fingerprint are
    rejected — the helper always emits row fingerprints, so this is a
    validation of its own output). This answers the acceptance's "manifest
    fingerprint over the rows" while VPE remains the validation owner.
12. `MavenEvidenceMain` — thin CLI (`--request=<path> --response=<path>`),
    mirroring `ManualAnalysisMain`'s `run()` testable-main pattern (no
    process-level exit in `run`). No fixed `/out`,`/evidence` admission
    (decision D3).

### pom.xml

Add runtime dependencies (minimal set, versions pinned as properties):
`maven-resolver-api`, `maven-resolver-util`, `maven-resolver-impl`,
`maven-resolver-connector-basic`, `maven-resolver-transport-file` at the
reference-pinned `1.9.25` (RESOLVER_VERSION was pinned 1.9.25 on both deleted
sides). Do NOT add `maven-resolver-transport-http`, `maven-embedder`,
`maven-model`, `maven-model-builder`, `maven-resolver-provider`, `xmlsec` —
unused by the ported code; the recovered helper registered the HTTP transporter
but with an empty remote list and prohibited remote repositories, so file
transport alone preserves behavior with a smaller supply-chain surface. This
expands the runtime tree → `make supply-chain-scan` and
`make license-inventory` MUST be run in GREEN before EVIDENCE (see gates); any
Trivy MEDIUM+ finding is fixed by version bump or triaged in
`.trivyignore.yaml` with expiry+statement; `THIRD-PARTY-NOTICES.md` is
regenerated with `make license-inventory-write` and committed.

### Decisions of record (to be restated in RESOLUTION-244)

- **D1 — canonical byte rules**: port Go c14n11-v1 semantics (see divergence
  above); golden vectors generated from the recovered Go code prove bit
  equality; the earlier Java DOM-walk variants (mixed-content reordering,
  document-spelling xsi attributes) are rejected as weaker.
- **D2 — "pinned/offline Maven execution"**: satisfied by the helper's OFFLINE
  resolution contract (offline session, empty remote list, file-transport-only,
  seeded-repository confinement, checksum FAIL). The DELETED Docker pinned
  runner is NOT re-implemented: VPE main is contract-only, has no runner to
  consume one, and the issue marks the item "if still required". Reintroducing
  a container runner would be a new VPE-side orchestration decision. Recorded
  as a residual with the owner.
- **D3 — path admission**: the recovered helper's hardcoded container roots
  (`/workspace`, `/seeded-repo`, `/out`, `/evidence`) are NOT kept as hardcoded
  prefixes: the pinned container that guaranteed those mounts no longer exists,
  and hardcoded `/`-roots make the helper untestable on the host lanes
  (macOS/Darwin). The request keeps container paths as DATA; admission is:
  absolute, concrete (no `*`), non-symlink wherever the filesystem is inspected
  (project POM, effective POM, seeded repo, classpath artifacts). The future
  pinned runner restores mount-discipline by controlling the request inputs.
- **D4 — manifest schema version**: emit `0.2.0` per current VPE main (fact
  1), while the issue comment's `0.1.0` names the 12-hour-older contract state.
  The row/replay fields are identical under both; only the manifest envelope's
  schemaVersion string differs and it is a single constant. Flagged to the
  owner on the PR; flipping it is a one-line change with vectors re-pinned.
- **D5 — protocol ownership**: the helper protocol (request/response schema
  `0.1.0`) is now owned by THIS repository (VPE deleted its Go counterpart).
  The canonical-JSON and invocation-fingerprint definitions are pinned here by
  committed vector tests so any future Go caller can align.

### Blast radius

- New runtime dependencies change `make supply-chain-scan` and
  `README`-referenced licensing inputs (license inventory). Both gates run in
  GREEN; failures block.
- Coverage denominator grows (new classes in the default lane; no SootUp scene
  constructed by any new test → no `sootup` tag, no 6 GB lane).
- No existing production class, test, fixture, or diagnostic is modified:
  consumer/loader surface is #245's. `ManualAnalysisMain` untouched.
- `ServiceLoaderDescriptorScanner.isUnique` blast radius (AGENTS) is NOT
  involved: the helper is not part of the adapter scan pipeline and emits no
  scan diagnostics; it is a separate evidence surface with fail-closed coded
  errors.
- The manifest-evidence writer duplicates no loader logic — it WRITES the wire
  shape the loader (post-#245) will read; strict decode conventions are shared
  in style only.

## TDD cells (RED first; NEW files only; zero edits to existing tests)

`MavenEvidenceJsonTest` (wire):
- W1 parse→stringify round trip preserves scalars/arrays/maps; W2 canonical
  key ordering is UTF-8 BYTE order (cell with non-ASCII keys where UTF-16
  code-unit order differs — kills a `String.compareTo` regression); W3
  duplicate JSON key rejected; W4 trailing tokens rejected; W5 unknown /
  missing request fields rejected by name; W6 nulls for required fields
  rejected; W7 integer occurrence index exact-rejected for fractional/overflow;
  W8 pins canonical bytes' SHA-256 (committed fixture); W9 escaping: control
  chars, `"`/`\`, no HTML escaping of `<`,`>`,`&` (kills a Jackson-default
  serialization regression).

`MavenInvocationFingerprintTest`:
- I1 SUCCESS: canonical request → pinned digest; I2 REPLAY MISMATCH: tampered
  fingerprint → coded failure naming both values; I3 preimage excludes the
  fingerprint field (changing ONLY it does not change the digest); I4
  non-sorted/duplicate profiles rejected; I5 mountMap not sorted-by-ID with
  `/external/<index>` paths rejected.

`XmlC14nTest` (c14n11-v1 port):
- C1 pin golden vectors (3+ committed fixtures generated from the recovered Go
  code: nested elements, sorted attributes, text, xsi-attribute rendering,
  mixed-content order preservation); C2 xmlns declarations omitted; C3
  comments/PIs/DOCTYPE excluded or rejected; C4 CR/LF normalization in
  attribute values and text; C5 non-whitespace text outside root rejected; C6
  multiple roots rejected (trailing garbage).

`EffectivePomCanonicalizerTest`:
- E1 SUCCESS → pinned fingerprint; E2 seeded-repo/workspace/pom replacements
  applied in order (occurrence-overlap probe: path that is both workspace and
  seeded-repo spelled one way); E3 UNSTABLE PATH: a leftover host absolute path
  → coded failure; E4 FINGERPRINT MISMATCH: wrong request fingerprint → coded
  failure; E5 CRLF-only effective POM equals LF twin's digest.

`MavenEvidenceRowsTest` (with a small seeded test repository fixture builder
in-test, port of the recovered `MainTest` harness):
- R1 SUCCESS: direct + transitive + classifier artifacts resolved, test/provided
  excluded; R2 rows cover every DISTINCT classpath entry with correct
  coordinates and 64-hex digests; R3 duplicate classpath occurrences preserved
  in occurrences list with ownerIndex = first occurrence, one row per distinct
  entry; R4 MISSING ARTIFACT (`missing_seeded_artifact`); R5 classpath entry
  not a resolved artifact (`classpath_coordinate_mismatch`); R6 wildcard entry
  rejected; R7 relative entry rejected; R8 occurrence index not
  position-stable rejected.

`SeededRuntimeResolverTest`:
- S1 runtime-scope transitives included, test/provided/system excluded;
  S2 offline: a POM declaring an `https:` repository is rejected BEFORE any
  resolver construction (`remote_repository_forbidden`); S3 `file:` repository
  outside the seeded repository rejected; S4 unresolved artifact → coded
  failure (no partial row set).

`MavenCoordinateEvidenceWriterTest`:
- M1 manifest envelope: schemaVersion `0.2.0`, owner string, rows
  serialization-sorted, empty classifier/fingerprint omitted; M2 manifest
  fingerprint equals the FingerprintValues port computed over labeled rows
  (pinned golden vector — generated by a scratch Go run of the recovered
  VPE algorithm, committed as fixture); M3 duplicate row classpathEntry
  rejected; M4 external row without fingerprint rejected; M5 empty row set
  → envelope without fingerprint.

`MavenEvidenceServiceTest` (end-to-end cells demanded by the issue):
- X1 SUCCESS (full happy path over the seeded fixture: rows + digests +
  occurrences + replay fields, activation sources all `explicit`); X2 MISSING
  ARTIFEST → `missing_seeded_artifact`; X3 FINGERPRINT MISMATCH (tampered
  effective-POM bytes) → `effective_pom_fingerprint_mismatch`; X4 REPLAY
  MISMATCH (tampered invocation fingerprint) →
  `invocation_fingerprint_mismatch`; X5 unsupported schema/helper version
  rejected; X6 canonical-JSON request arrives with shuffled keys → still
  accepted (decode is order-insensitive, fingerprint over canonical form).

`MavenEvidenceMainTest`: CLI arg parsing success/rejection (`--request`/
`--response` required, unknown rejected, duplicate rejected — #97/#108 house
fail-loud pattern), `run()` writes response atomically.

## Commit sequence (TDD)

1. `PLAN_244` — this document (documentation commit; no red-first cell needed).
2. `RED_244` — all test classes above + pom dependency additions (dependencies
   are behavior-neutral compile inputs; the recovered helper is NOT copied —
   tests are written against the new API) + minimal compile stubs for the new
   classes if needed to satisfy javac, documented in the message. Tests failing
   red (or not compiling where stubs are absent) for the right reason.
3. `GREEN_244` — the implementation, one commit. Message states: new runtime
   dependencies added (supply-chain/license gates status), no scan-diagnostic
   blast radius (helper is outside the scan pipeline), D1–D5 decisions.
   Gates: `make adapter-test` (zero failures), `make java-lint` (zero
   findings), `make adapter-coverage` (floor met), `make supply-chain-scan`,
   `make license-inventory` + `make license-inventory-write` + committed
   THIRD-PARTY-NOTICES diff.
4. `REFACTOR_244` — only if PMD forces placement; behavior-identical; own
   commit.
5. `REVIEW_244_<n>` per adversarial review rounds (fold first into plan/impl
   before EVIDENCE).
6. `EVIDENCE_244` — gate receipts (adapter-test, java-lint, coverage floor,
   supply-chain, license inventory).
7. `docs/resolutions/RESOLUTION-244.md` — decisions D1–D5, residuals (D2
   pinned-runner reintroduction, D4 owner confirmation on 0.2.0 vs 0.1.0, D5
   future Go caller alignment), boundary with #245.
8. Push, open PR against main referencing #244, post `@coderabbitai full
   review`, monitor pipeline + comments, disposition findings.

## Residuals (record in RESOLUTION-244)

- Pinned Docker runner not re-implemented (D2). Helper is invokable by any
  caller; the orchestration belongs to VPE prepare.
- D4 schema-version confirmation pending owner review on the PR.
- The manifest-evidence writer emits the envelope; VPE re-validates and
  re-derives the fingerprint. If VPE prefers raw rows only, the writer is
  additive and removable without touching the service.
- Directory classpath entries: the runtime resolution produces JAR artifacts
  only; the VPE 0.2.0 contract's tree-digest directory rows are supported by
  the fingerprint port (labels) but the helper never EMITS directory rows.
  Recorded, not implemented (no caller need identified).

## Review gates

- Adversarial plan review (subagent, engram-grounded, coderabbit style) BEFORE
  RED — loop until no new addressable findings.
- Adversarial full-implementation review AFTER EVIDENCE with a fresh subagent —
  loop until no new addressable findings.
- `@coderabbitai full review` on the PR; monitor + disposition.

Confidence: **0.86** — the recovered reference implementations remove nearly
all design ambiguity; the remaining risk sits in (a) D4 schema-version call,
(b) supply-chain gate fallout from new Maven Resolver dependencies, and
(c) PMD/coverage fit. All three are gate-caught, and the review loop below
targets them.
