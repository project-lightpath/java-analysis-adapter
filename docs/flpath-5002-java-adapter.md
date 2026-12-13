# FLPATH-5002 Java analysis adapter

This repository contains the bounded production integration boundary built from
FLPATH-5000:

```text
SootUp CHA base graph + FrameworkModel + AnalysisContext
    -> SemanticCallFacts(providerFacts, frameworkFacts)
```

`JavaAnalysisAdapter` composes the provider and framework layers. The adapter
uses SootUp 3.0.1 for the provider-owned application CHA graph and keeps
Quarkus/Spring framework enrichment in separate, provenance-bearing fact sets.

The first-class framework models cover bounded REST routes, dependency
injection, generated/client proxies, generated source, Spring Data repositories,
and Spring lifecycle callbacks. Provider and framework facts preserve
`definite`, `possible`, and `unresolved` certainty. Missing provider callers do
not prove route absence; open-world reflection and dynamic proxies remain
`unresolved`/`abstained`.

`AnalysisContext` can carry the versioned `frameworkBindingMetadata` payload
defined in `spike/contracts/framework-binding-metadata.json`. It records CDI and
Spring candidates, resolved injection rows, and proxy targets. The scanner
supports common constructor, field, and method injection; qualifiers,
alternatives/primary, producer methods, profiles, common conditions, and common
proxy/advisor annotations. An exact unique active metadata row is required for
`definite`; source-bounded candidates remain `possible` and unresolved profile,
condition, or proxy selection remains `unresolved` when the relevant metadata is
missing; an observed but non-unique or unevaluated proxy selection remains
`possible`.

Framework facts link to provider facts only through an exact `providerFactId` or
a unique non-abstained provider target identity. Links use
`enriches_without_replacing`, preserving separate provider and framework fact
sets.

## Dependency Maven coordinate handoff

`AnalysisContext` optionally accepts a versioned
`dependencyCoordinateManifest`. The adapter consumes this upstream-owned
metadata; it never derives coordinates from a filename, local Maven repository
path, archive contents, or `META-INF/pom.properties`.

The supported `0.2.0` shape is:

```json
{
  "dependencyCoordinateManifest": {
    "schemaVersion": "0.2.0",
    "owner": "vulnerability-prioritization-engine/analysiscontext.Coordinator.Prepare",
    "fingerprint": "same-value-as-provenance.dependencyCoordinateFingerprint",
    "entries": [
      {
        "classpathEntry": "/absolute/normalized/dependency.jar",
        "fingerprint": "optional-entry-fingerprint",
        "groupId": "com.example",
        "artifactId": "dependency",
        "version": "1.2.3",
        "classifier": "tests"
      }
    ]
  }
}
```

A non-empty `dependencyClasspath` REQUIRES a present manifest whose rows
cover it, and classpath entries are concrete — wildcard entries are
rejected outright (mirroring the producer; #256). The manifest is
absent only for dependency-free runs (an empty optional classpath).
When present with entries,
its fingerprint must equal `provenance.dependencyCoordinateFingerprint`, every entry path
is normalized and must match exactly one distinct normalized
`dependencyClasspath` path, and duplicate paths or missing coordinate values
are rejected. `classifier` and entry `fingerprint` may be absent. A
dependency fact keeps the existing exact `dependencyClasspathEntry` and adds
only supplied values as `dependencyGroupId`, `dependencyArtifactId`,
`dependencyVersion`, `dependencyClassifier`, and
`dependencyClasspathEntryFingerprint`; absent metadata produces no coordinate
attributes.

When the manifest is present, including a present-but-empty manifest, the same
context must also include Maven replay metadata in `build`:

```json
{
  "build": {
    "tool": "maven",
    "command": ["mvn", "package"],
    "artifact": "target/application.jar",
    "fingerprint": "build-fingerprint",
    "activeMavenProfiles": [],
    "mavenProfileActivationSources": {},
    "mavenInvocationFingerprint": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    "effectivePomFingerprint": "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"
  }
}
```

`activeMavenProfiles` must be sorted and unique. The activation-source object
must cover exactly those profiles, and every value must be `"explicit"`.
`mavenInvocationFingerprint` and `effectivePomFingerprint` must each be a
lowercase 64-character hexadecimal SHA-256 fingerprint. These fields are
required even when `activeMavenProfiles` is empty.

## Context digest

The serialized `AnalysisContext` carries a top-level `contextDigest`:
required under the authoritative 0.2.0 contract (the loader rejects its
absence with `contextDigest is required` — mirroring the producer's
`context_digest_missing`). It is the VPE-owned digest over nine
provenance inputs (profileDigest, sourceFingerprint, dependencyFingerprint,
dependencyCoordinateFingerprint, dependencyClasspathOrderFingerprint,
generatedSourceFingerprint, buildFingerprint, toolchainFingerprint,
analyzerFingerprint) with a name-token framing defined on the VPE side
(`vpe-output-contract.md`). The adapter is a pure consumer:

- **load and validate, never compute or re-emit** — the loader requires
  the field, rejects explicit JSON `null`, and validates the nonblank
  lowercase 64-hex SHA-256 shape; the adapter NEVER recomputes the digest
  from provenance (VPE verifies it before emission) and NEVER emits it in
  its output: the facts document carries no `contextDigest` key
  (binding owner ruling; VPE keys `GraphEvidenceReport` from the digest
  it computed);
- **exposed** — the validated value is readable as
  `AnalysisContext.contextDigest()`; `runMetadata.contextId` (from
  `AnalysisContext.id()`, which VPE sets from the profile id) remains the
  adapter's own run identity — a different concept from the digest;
- **programmatic contexts keep it optional** — adapter-internal contexts
  and e2e fixtures are not VPE emissions and need no digest.

Schema identity is strict: the loader accepts only context schemaVersion
0.2.0 and manifest schemaVersion 0.2.0 (owner
`vulnerability-prioritization-engine/analysiscontext.Coordinator.Prepare`);
an older context must be re-prepared by the producer. The 0.2.0 manifest
row rules: `classpathEntry` is absolute in the JSON, a row outside the
repository root carries its own row `fingerprint` (external
`external:<digest>` identity), in-root rows may omit it (repo identity),
and an empty `classifier` is accepted and normalized to absence. The
classpath-order coupling mirrors the producer:
`dependencyClasspathOrderFingerprint` is required with a non-empty
classpath under a manifest and must be absent when the classpath is
empty.

The adapter currently tolerates-and-drops three always-emitted producer
fields because it has no consumer for them yet: top-level `application`,
`fixture.repositoryPath`, and top-level `sourceRevision` (the required
`provenance.sourceRevision` is a separate field and is consumed). When the
VPE contract lands consumers for these fields, their handling must be made
explicit the same way.

## Java API versioning

The Maven module is currently `0.1.0-SNAPSHOT` and has no production release.
The public Java API, including `SemanticCallFacts`, `Fact.FrameworkInput`, and
`RunMetadata`, is therefore pre-release and has no source or binary backwards-
compatibility guarantee. Breaking API changes are allowed before the first
production release when the adapter tests and handoff evidence are updated in
the same change.

This policy covers the intentional FLPATH-5076 API change:

- positional `Fact.framework(...)` arguments were replaced by the named
  `Fact.FrameworkInput` value;
- public positional `RunMetadata` constructors were replaced by
  `RunMetadata.from(AnalysisContext, AnalysisGraph)`; and
- run metadata now derives immutable source-root information from the analysis
  context and provider graph.

No japicmp or Revapi comparison is configured because there is no released
artifact to use as a compatibility baseline. Before the first production
release, publish a stable version and add a dedicated compatibility policy and
check if downstream Java consumers require source or binary compatibility.

Route scanning expands literal class/method path arrays, HTTP method arrays, and
Spring header/parameter/media conditions. Quarkus routes require a class-level
`@Path`; method-level `@Path` narrows that root and an unregistered method-only
path is ignored. Source annotations alone produce a `possible` route candidate;
observed route registration metadata is recorded but must be matched to the
candidate before it can support `definite` certainty. Unsupported path
expressions are ignored rather than treated as literal paths. Method-less Spring
`@RequestMapping` expands to the supported HTTP methods, intersected with any
class-level method restriction.
Route evidence retains the source path and all route annotations, and route IDs
include the fully qualified owner, signature, conditions, and a stable digest so
same-named controllers do not collide.

The adapter does not add synthetic provider facts when SootUp has no incoming
caller for a framework route. The framework fact records
`providerCallerAbsence: not_evidence_of_absence` instead.

The adapter intentionally does not implement the graph engine, vulnerability
policy, controller, runtime validation, or durable repository-profile wiring.

## Manual VPE integration

The VPE `AnalysisContext` JSON handoff is loaded by
`AnalysisContextLoader`. The manual command preserves the selected profile,
production/test scope, generated-root declarations, source/build/provenance
fingerprints, and handoff limitations. It emits normalized facts with separate
provider and framework sets. The recorded pipeline (exercised by the
FLPATH-5000 spike reproduction harness, since removed from the tree with
the rest of the spike tooling — see the spike removal PR; the harness
survives as documentation in git history):

```text
source archive -> Maven package -> AnalysisContext JSON
    -> JavaAnalysisAdapter -> SemanticCallFacts JSON
    -> capability/provenance validation
```

### Running the manual command directly

The manual command (`make manual-analysis`, including the
`ATTESTATION`/`ATTESTATION_OUTPUT` pair and the environment-only
`ADVISORY` passthrough) is documented in the user guide, which is the
single source of truth for the CLI:

See the [user guide](user-guide.md) for prerequisites, the full flag
surface, output documents, and exit codes:

```sh
make manual-analysis CONTEXT=analysis-context.json OUTPUT=semantic-call-facts.json
```

See the [user guide](user-guide.md) for the full flag surface, the
output-document shape, and failure modes.

The manual runner records host toolchain limitations; it does not claim the
outer sandbox guarantees required by a production orchestrator. Tekton can be
considered only after this local chain is passing.
