# Java analysis adapter — user guide

This guide is the single source of truth for running the adapter's
manual-analysis command line: prerequisites, preparing the analysis
context, the full flag surface, reading the output documents, and exit
codes / failure modes. Maintainer-facing design records live in
`docs/plans/` and `docs/resolutions/`; the pipeline background lives in
`docs/flpath-5002-java-adapter.md`.

## What the command does

`make manual-analysis` builds the adapter, loads a VPE-prepared
`analysis-context.json`, runs the Java analysis (SootUp CHA as the
provider graph, composed with the context's framework model), and writes a
`SemanticCallFacts` JSON document: normalized call facts in separate
`providerFacts` and `frameworkFacts` sets, preserving `definite`,
`possible`, and `unresolved` certainty. Optionally, in the same run:

- an **attestation** reverse-chain analysis (`ATTESTATION` /
  `ATTESTATION_OUTPUT`) joins an attestation manifest onto the same scan,
  and
- an **advisory** lookup (`ADVISORY`) appends a scope-labeled answer
  section to the output document.

## Prerequisites

- **JDK 17 or newer** (resolved as `JAVA_BIN`, then `JAVA`, then
  `$JAVA_HOME/bin/java`, then `java` from `PATH`).
- **Maven**: not required beforehand — the target bootstraps a pinned
  Maven via `spike/scripts/bootstrap-maven.sh` (override with `MAVEN_BIN`).
- **go and python3** are needed only by the end-to-end runner
  `spike/scripts/run-manual-integration.sh` (see below), not by
  `make manual-analysis` itself.

## Preparing the analysis context

The adapter does not prepare inputs. The `analysis-context.json` handoff
(profile, scope, source roots, dependency classpath, application classes,
provenance fingerprints) is produced by the VPE side:

```sh
spike/scripts/run-manual-integration.sh
```

That runner requires a checkout of the VPE repository (default
`../vulnerability-prioritization-engine` relative to this repository,
overridable with `VPE_ROOT`). It prepares an immutable source snapshot
and Maven build, emits the context, runs `make manual-analysis` on it,
and validates the output.
To run the adapter directly on a context you already have, use the command
below. A missing, malformed, or inconsistent context fails the run with a
`manual Java analysis failed: …` message.

## Running the analysis

```sh
make manual-analysis CONTEXT=analysis-context.json OUTPUT=semantic-call-facts.json
```

- `CONTEXT` — path to the VPE `analysis-context.json` (required).
- `OUTPUT` — path for the `SemanticCallFacts` document (required).
- `ATTESTATION=<manifest.json>` — attestation manifest to join onto the
  scan. Requires the companion `ATTESTATION_OUTPUT=<chain.json>`, which
  receives the reverse-chain document. The pairing is checked in one
  direction only: make rejects `ATTESTATION` without
  `ATTESTATION_OUTPUT`. An orphan `ATTESTATION_OUTPUT` without
  `ATTESTATION` is silently ignored by both make and a direct java
  invocation — no chain document is written and the run still succeeds,
  so check for the chain file (or the `attestation analysis passed`
  stderr line) if you expected one.
- `ADVISORY` — advisory type names (comma-joined FQCNs). Read from the
  shell **environment only** — see the `$` note below.

A successful run prints one stderr summary line per analysis:

```text
manual Java analysis passed: context=<id> providerFacts=<n> frameworkFacts=<n> output=<path>
advisory analysis passed: queries=<n> resolved=<n> output=<path>      (only with ADVISORY)
attestation analysis passed: symbols=<n> output=<path>                (only with ATTESTATION)
```

### The ADVISORY environment-only rule

Set `ADVISORY` in the shell environment, not as a make command-line
argument:

```sh
ADVISORY='demo.VulnerableClient,demo.Outer$Inner' make manual-analysis \
  CONTEXT=analysis-context.json OUTPUT=semantic-call-facts.json
```

Reason: make command-line variables are exported to the recipe only after
make expansion, and make expands `$` recursively — a command-line
`ADVISORY='demo.Outer$Inner'` reaches the CLI mangled as
`demo.Outernner`. The environment form passes through the recipe's shell
expansion verbatim, `$` included. (Same reasoning as the `$`-passthrough
receipt in `docs/resolutions/RESOLUTION-108.md`.)

### Flag validation (fail-closed)

The CLI accepts exactly `--context`, `--output`, `--advisory`,
`--attestation`, `--attestation-output`, each once, in `--name=value`
form with a non-empty value. It rejects loudly, before any scan runs:

- an unknown flag, naming the rejected argument and the valid list
  (`manual Java analysis failed: unknown argument --attestion=x.json
  (valid arguments: --advisory, --attestation, --attestation-output,
  --context, --output)`),
- a repeated flag (`duplicate argument --context`),
- a malformed argument (`arguments must use --name=value form: …`) or an
  empty name/value (`argument name and value must not be empty`),
- a blank advisory entry, e.g. `--advisory="demo.A,,demo.B"`
  (`--advisory entries must not be empty: demo.A,,demo.B`).

Advisory names validate **before** load/analyze/write: a bad `--advisory`
value exits without writing any output file.

## Reading the output document

The `OUTPUT` document has these top-level keys, in this order:
`schemaVersion`, `artifact`, `contextId`, `framework`, `runMetadata`,
`providerFacts`, `frameworkFacts`, `links`, `mergePolicy`,
`diagnostics`, `coverage`, `limitations` — plus `advisory` appended last
when `ADVISORY` was set.

- **providerFacts / frameworkFacts** — the normalized call facts, kept
  as separate sets. Each fact carries, among other fields, `id`,
  `caller`, `callee`, `relationshipType`, `certainty` (`definite` /
  `possible` / `unresolved`), `status` (`emitted` / `abstained`),
  `factSet`, evidence entries (`kind`, `path`, `symbols`, `line`,
  `attributes`) plus the fact-level `evidenceOrigin`, and a `limitation`
  where applicable.
- **mergePolicy** — the composition guarantees, among other keys:
  provider and framework facts remain distinguishable; framework facts
  never replace provider facts; unresolved dynamic behavior remains
  unresolved.
- **diagnostics** — scan-global warnings. A non-empty list blocks
  `definite` promotion for the ServiceLoader descriptor scan (the blast
  radius is the whole scan, not one archive or entry): read it before
  trusting `definite` facts.
- **coverage** — fact counts, emitted vs. abstained, relationship types.
- **limitations** — handoff limitations recorded from the context.

### The advisory section

Present only with `ADVISORY`, appended after `limitations`. For each
queried name:

- `requestedName` — the query as you wrote it.
- `resolved` — whether a declaration was found. An **unresolved** query
  renders exactly `requestedName`, `resolved: false`, and empty `sites`;
  no type name and no `namedByFacts`.
- `typeName` (and `nestedTypeName` / `nestedTypeUnverified` for nested
  spellings like `demo.Outer$Inner`).
- `sites` — every declaration site with its
  `<scope>/<included|excluded>` `scopeLabel` and
  `admittedToDefaultFacts` — whether that site's file is published by
  the default scan (`true` or `false`). The `ADVISORY` flag never
  changes admission: the section is rendered from the finished scan, it
  does not alter it, and advisory answers never become facts.
- `namedByFacts` and `basis` — whether any recorded fact names the type,
  with the naming fact ids. This is a **fact-mention result, not a
  reachability proof**: it answers "does the recorded fact set mention
  this type", not "is this type reachable from an entrypoint".

The section also reports `unparsedDeclaredFiles` and
`missingDeclaredRoots` — files or roots that could not be parsed during
the advisory lookup; treat them as coverage gaps for the answer.

The fact set, diagnostics, and the rest of the document are unchanged
with and without `ADVISORY`.

### The attestation chain document

`ATTESTATION_OUTPUT` receives an `AttestationAnalysis` envelope with one
`results` entry per manifest symbol. Each entry is an
`AttestationReverseChain`: the `attestation` symbol as matched
(`className`, `methodName`, `descriptor`, `displayName`), a
`mappingStatus` (e.g. `matched`) with `detail`, and the reverse-chain
answer built from the same scan:

- `chains` — entrypoint-to-attestation chains (per chain: `edges`, each
  carrying among other fields `factId`, `factSet`, `caller`, `callee`,
  `certainty`, `relationshipType`, `calleeSignature`,
  `descriptorStatus`; `allEdgesDefinite`; `definite`; `composition`
  with a grade and hops, present only when the composition holds;
  `root`).
- `entrypoints` — one representative chain (same shape as a `chains`
  entry) per unique entrypoint root — the deduplicated presentation
  view of where chains terminate.
- `unterminated` — branches that ran out of graph before reaching an
  entrypoint, with `edges`, a `reason` (e.g. `no_entrypoint_reached`),
  and a `detail`.

## Exit codes and failure modes

Through the make entry point, every failure surfaces as **make exit 2**;
the stderr message is the discriminator:

- `CONTEXT is required` / `OUTPUT is required` — make guard, before any
  build runs.
- `ATTESTATION_OUTPUT is required with ATTESTATION` — make pairing
  guard. Note the guard message is followed by the CLI's empty-value
  rejection (`argument name and value must not be empty`): the guard
  flags the mistake, the CLI fail-closed rejection stops the run.
- `manual Java analysis failed: <cause>` — the CLI itself: flag
  validation, context loading, or analysis failure.

Invoking the java class directly (advanced), the CLI itself exits 1 with
the same `manual Java analysis failed: …` message.

Failure ordering to be aware of: advisory validation and flag validation
happen **before** anything is written. The attestation analysis, however,
runs **after** the facts document is written — a bad manifest (missing
file, empty symbol set, unsupported dialect) exits 1 (make exit 2) with
the facts document already on disk. Check stderr, not just for the output
file's existence, before treating a run as complete.

## Where to go next

- End-to-end runner with preparation and validation:
  `spike/scripts/run-manual-integration.sh`.
- Pipeline background: `docs/flpath-5002-java-adapter.md`.
- Guided walkthrough with a real application: the
  `java-analysis-adapter-demo` repository.
