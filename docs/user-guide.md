# Java analysis adapter — user guide

You have a Java application. You want to know where execution can start
(entry points) and what calls what — with certainty labels you can trust
and abstentions you can see. This guide gets you from your built
application to that answer.

The adapter produces a `SemanticCallFacts` JSON document: framework facts
marking your entry points, call facts between your methods (with
`definite` / `possible` / `unresolved` certainty), diagnostics for
anything it could not prove, and — optionally — reverse chains from an
analysis manifest to your entry points, and lookups of types you
care about.

## What you need before you start

- **Your application, built**: compiled classes (the `applicationClasses`
  directory) and its dependency jars. The adapter analyzes what you
  built; it does not build for you.
- **Your application's source tree**: entry-point detection reads
  source annotations and declarations, not just bytecode.
- **JDK 17 or newer** on the machine running the adapter (resolved as
  `JAVA_BIN`, then `JAVA`, then `$JAVA_HOME/bin/java`, then `java` from
  `PATH`).
- **Maven**: not required beforehand — the adapter's make target
  bootstraps a pinned Maven itself (override with `MAVEN_BIN`).
- **An `analysis-context.json` describing your application** — see
  step 1. This is the input contract; the adapter will not guess it.

## Step 1 — Get an analysis context for your application

The adapter consumes a finished `analysis-context.json`: a document
that says where your sources, classes, and dependencies live, which
framework you use, and the provenance fingerprints of the build. It is
produced by the VPE side (the `analysis-context` command of the
`vulnerability-prioritization-engine` repository, or the orchestrator
wrapping it). If someone hands you a context document, you are done
with this step.

### Quick start with the demo

If you want a working end-to-end run before producing a context, use the
[`java-analysis-adapter-demo`](https://github.com/project-lightpath/java-analysis-adapter-demo)
repository. It analyzes a real Spring Boot application and carries the same
three inputs this guide describes:

- [`context.template.json`](https://github.com/project-lightpath/java-analysis-adapter-demo/blob/main/context.template.json)
  — the complete, loader-validated `analysis-context.json` shape;
- [`attestation-manifest.json`](https://github.com/project-lightpath/java-analysis-adapter-demo/blob/main/attestation-manifest.json)
  — an optional analysis manifest;
- [`run-demo.sh`](https://github.com/project-lightpath/java-analysis-adapter-demo/blob/main/run-demo.sh)
  — renders the context placeholders and runs the analysis.

```sh
git clone https://github.com/project-lightpath/java-analysis-adapter-demo
cd java-analysis-adapter-demo
./run-demo.sh
```

The template uses `@APP_ROOT@`, `@SOURCE_ROOT@`, `@CLASSPATH_ARRAY@`, and
`@APPLICATION_CLASSES@` placeholders; `run-demo.sh` replaces them with the
real checkout paths. Start from that file rather than a hand-written
skeleton: the loader validates the whole document, so a partial example
fails closed.

If you are producing one yourself, these are the fields the adapter
validates — fail-closed, with a `manual Java analysis failed: …`
message naming the problem if anything is missing or inconsistent:

- identity and profile: `schemaVersion` (`0.2.0`), a required
  `contextDigest` (lowercase 64-hex SHA-256; VPE computes it over the
  provenance fingerprints — the adapter validates it and never derives
  it), a required top-level `sourceRevision` equal to
  `provenance.sourceRevision`, `id`, `framework`
  (`spring-boot` or `quarkus`), `frameworkVersion`, `javaRelease`,
  `analysisScope` (`PRODUCTION`/`TEST`), `selectedProfile`;
- sources: `sourceRoots` (and `generatedSourceRoots`) with declared and
  resolved paths, scope, `included`/`required` flags, and fingerprints —
  paths must be absolute, resolve to real directories, stay inside the
  repository root, and not traverse symlinks;
- classpath: `dependencyClasspath` (jars — concrete absolute paths only:
  a NON-EMPTY classpath requires a covering `dependencyCoordinateManifest`,
  and wildcard entries are rejected) and `applicationClasses`
  (directory of the built application's classes);
- optional framework metadata and binding metadata (candidates,
  resolved bindings, proxy targets) with their own schema version;
- provenance: source/build/dependency/toolchain fingerprints, revision,
  freshness;
- `limitations` recorded from the handoff and echoed into the output.

The authoritative shape is the loader (`AnalysisContextLoader` and its
layers). The FLPATH-5000 spike's end-to-end reproduction harness was
removed from the tree with the rest of the spike tooling (it survives
as documentation in git history, per the #56 decision); the VPE side's
`analysis-context` command (`prepare-manual` mode) is the producer.

## Step 2 — Run the analysis

```sh
make manual-analysis CONTEXT=analysis-context.json OUTPUT=semantic-call-facts.json
```

That builds the adapter, runs the scan, and writes your results. Two
optional analyses run in the same invocation:

```sh
# which entry points can reach the methods in an analysis manifest:
make manual-analysis CONTEXT=analysis-context.json OUTPUT=semantic-call-facts.json \
  ATTESTATION=attestation-manifest.json ATTESTATION_OUTPUT=chain.json

# is this type part of my application, and does any fact mention it:
ADVISORY='demo.VulnerableClient,demo.Outer$Inner' \
  make manual-analysis CONTEXT=analysis-context.json OUTPUT=semantic-call-facts.json
```

A successful run prints one stderr line per analysis:

```text
manual Java analysis passed: context=<id> providerFacts=<n> frameworkFacts=<n> output=<path>
advisory analysis passed: queries=<n> resolved=<n> output=<path>      (only with ADVISORY)
attestation analysis passed: symbols=<n> output=<path>                (only with ATTESTATION)
```

**Set `ADVISORY` in the shell environment, never as a make
command-line argument.** Make command-line variables are exported only
after make expansion, and make expands `$` recursively — a command-line
`ADVISORY='demo.Outer$Inner'` reaches the CLI mangled as
`demo.Outernner`. The environment form passes through verbatim.

`ATTESTATION`/`ATTESTATION_OUTPUT` must be passed together: make
rejects either one without the other (exit 2, before any build runs),
and the CLI likewise rejects an orphan `--attestation-output`
without `--attestation` (exit 1, before any scan runs).

## Step 3 — Read your results

The output document's top-level keys, in order: `schemaVersion`,
`artifact`, `contextId`, `framework`, `runMetadata`, `providerFacts`,
`frameworkFacts`, `links`, `mergePolicy`, `diagnostics`, `coverage`,
`limitations` — plus `advisory` appended last when `ADVISORY` was set.

### Your entry points

Entry points are **framework facts** with
`relationshipType: "framework_entrypoint"`. For a small Spring Boot
app whose `demo.Application` has a `main` method, the run emits:

```json
{
  "caller": "external JVM launcher",
  "callee": "demo.Application#main",
  "relationshipType": "framework_entrypoint",
  "certainty": "possible",
  "status": "emitted"
}
```

The mechanisms detected from your source: classic `main` methods
(Spring Boot, with `CommandLineRunner` shapes; Quarkus runner usage is
marked), message listeners (Spring: `@KafkaListener`, `@RabbitListener`,
`@JmsListener`, `@EventListener`; Quarkus: CDI `@Observes`), and
scheduled tasks (Spring
`org.springframework.scheduling.annotation.Scheduled`; Quarkus
`io.quarkus.scheduler.Scheduled`).

### Your call graph

`providerFacts` (and `frameworkFacts`) are the normalized call facts —
kept as separate, distinguishable sets; framework facts never replace
provider facts. Each fact carries, among other fields, `id`, `caller`,
`callee`, `relationshipType` (e.g. `invokes`, `interface_dispatch`),
`certainty`, `status` (`emitted`/`abstained`), `factSet`, evidence
entries (`kind`, `path`, `symbols`, `line`, `attributes`) plus the
fact-level `evidenceOrigin`, and a `limitation` where applicable.

Certainty is the contract: `definite` means proven, `possible` means a
bounded candidate (e.g. CHA interface dispatch — "runtime selection is
not unique"), `unresolved` means the adapter declined to guess
(reflection, dynamic proxies without a unique target). Do not treat an
absent caller as disproving a route, and do not upgrade certainty
yourself.

Before trusting `definite` facts, check:

- **diagnostics** — scan-global warnings. A non-empty list blocks
  `definite` promotion for the ServiceLoader descriptor scan (the blast
  radius is the whole scan, not one archive or entry).
- **coverage** — fact counts, emitted vs. abstained, relationship
  types. A high `abstainedFactCount` means large parts of the graph
  were deliberately not claimed.
- **limitations** — handoff limitations recorded from your context.

### The attestation chain (if you set ATTESTATION)

`ATTESTATION_OUTPUT` receives an `AttestationAnalysis` envelope with
one `results` entry per manifest symbol. Each entry is an
`AttestationReverseChain`: the `attestation` symbol as matched
(`className`, `methodName`, `descriptor`, `displayName`), a
`mappingStatus` (e.g. `matched`) with `detail`, and the answer built
from the same scan:

- `chains` — entrypoint-to-attestation chains (per chain: `edges`, each
  carrying among other fields `factId`, `factSet`, `caller`, `callee`,
  `certainty`, `relationshipType`, `calleeSignature`,
  `descriptorStatus`; `allEdgesDefinite`; `definite`; `composition`
  with a grade and hops, present only when the composition holds;
  `root` — the entrypoint fact the chain terminates at, e.g. the
  `framework_entrypoint` fact for `demo.Application#main`).
- `entrypoints` — one representative chain (same shape as a `chains`
  entry) per unique entrypoint root — the deduplicated presentation
  view.
- `unterminated` — branches that ran out of graph before reaching an
  entrypoint, with `edges`, a `reason` (e.g. `no_entrypoint_reached`),
  and a `detail`.

### The advisory section (if you set ADVISORY)

Appended after `limitations`. For each queried name:

- `requestedName` — the query as you wrote it.
- `resolved` — whether a declaration was found. An **unresolved** query
  renders exactly `requestedName`, `resolved: false`, and empty
  `sites`; no type name and no `namedByFacts`.
- `typeName` (and `nestedTypeName` / `nestedTypeUnverified` for nested
  spellings like `demo.Outer$Inner`).
- `sites` — every declaration site with its
  `<scope>/<included|excluded>` `scopeLabel` and
  `admittedToDefaultFacts` — whether that site's file is published by
  the default scan (`true` or `false`; a test-scope site, for example,
  is not). The `ADVISORY` flag never changes admission: the section is
  rendered from the finished scan, it does not alter it, and advisory
  answers never become facts.
- `namedByFacts` and `basis` — whether any recorded fact names the
  type, with the naming fact ids. This is a **fact-mention result, not
  a reachability proof**: it answers "does the recorded fact set
  mention this type", not "is this type reachable from an entrypoint".

The section also reports `unparsedDeclaredFiles` and
`missingDeclaredRoots` — treat those as coverage gaps for the answer.
The fact set, diagnostics, and the rest of the document are unchanged
with and without `ADVISORY`.

## When something goes wrong

Through the make entry point, every failure surfaces as **make exit
2**; the stderr message is the discriminator:

- `CONTEXT is required` / `OUTPUT is required` — make guard, before any
  build runs.
- `ATTESTATION and ATTESTATION_OUTPUT must be passed together` — make
  pairing guard, before any build runs, in either half-set direction
  (either variable without the other).
- `manual Java analysis failed: <cause>` — the CLI itself: flag
  validation (including an orphan `--attestation-output` without
  `--attestation`), context loading, or analysis failure.

Invoking the java class directly (advanced), the CLI itself exits 1
with the same message.

The CLI accepts exactly `--context`, `--output`, `--advisory`,
`--attestation`, `--attestation-output`, each once, in `--name=value`
form with a non-empty value, and rejects loudly — **before any scan
runs** — an unknown flag (naming the argument and the sorted valid
list), a repeated flag, a malformed argument, an empty name or value,
a blank advisory entry (`--advisory="demo.A,,demo.B"`), and an orphan
`--attestation-output` without `--attestation`.

Failure ordering: advisory validation and flag validation happen
**before** anything is written — a bad `--advisory` value exits without
writing any output file. The attestation analysis runs **after** the
facts document is written — a bad manifest (missing file, empty symbol
set, unsupported dialect) exits 1 (make exit 2) with the facts document
already on disk. Check stderr, not just the output file's existence,
before treating a run as complete.

## Reference

- Flags: `--context` (required), `--output` (required), `--advisory`
  (comma-joined FQCNs), `--attestation` (manifest),
  `--attestation-output`
  (chain document; must be paired with `--attestation`).
- Make variables: `CONTEXT`, `OUTPUT` (required), `ATTESTATION`,
  `ATTESTATION_OUTPUT` (pair), `ADVISORY` (environment only).
- Pipeline background: `docs/flpath-5002-java-adapter.md`.
- Guided walkthrough with a real application: the
  [`java-analysis-adapter-demo`](https://github.com/project-lightpath/java-analysis-adapter-demo)
  repository, starting from
  [`context.template.json`](https://github.com/project-lightpath/java-analysis-adapter-demo/blob/main/context.template.json).
- Maintainer-facing design records: `docs/plans/` and
  `docs/resolutions/`.
