# RESOLUTION-116 — Consolidated user guide for the adapter CLI

Issue #116. Branch `issue-116-user-guide`, base origin/main @ b9d4064.
Documentation-only: `docs/user-guide.md` (new, permanent),
`docs/flpath-5002-java-adapter.md` § "Running the manual command
directly" reduced to a pointer, `README.md` one-line pointer.

## Probe receipts (session temp dir, scratch fixture, never committed)

Fixture: a five-class `demo` app (incl. nested `demo.Outer$Inner`)
compiled with JDK 17, an `analysis-context.json` mirroring the
`AnalysisContextLoaderTest` handoff shape, and a one-symbol
`attestation-manifest.json` (`demo.ServiceImpl#serve`).

- **P1a** `make manual-analysis OUTPUT=x.json` → `CONTEXT is required`,
  make exit **2** (before any build).
- **P1b** `ATTESTATION=m.json` without `ATTESTATION_OUTPUT` →
  `ATTESTATION_OUTPUT is required with ATTESTATION` on stderr, then
  `manual Java analysis failed: argument name and value must not be
  empty`, make exit **2**. Recipe quirk observed: the pairing guard's
  `exit 2` runs in a subshell, so the recipe continues to the java
  invocation, where the CLI's empty-value rejection actually fails the
  run. Outcome is still a loud failure; recorded below as a follow-up
  candidate (F-2).
- **P2** unknown flag `--attestion=x.json` → exit 1, message names the
  argument and the sorted valid list. Malformed `context=x` → exit 1
  (`arguments must use --name=value form`). Blank `--context=` → exit 1
  (`argument name and value must not be empty`).
- **P3** duplicate `--context` → exit 1 (`duplicate argument --context`).
- **P4** `--advisory="demo.A,,demo.B"` → exit 1
  (`--advisory entries must not be empty: demo.A,,demo.B`), and the
  fresh OUTPUT path was **not created** (fail-closed ordering confirmed).
- **P5** end-to-end on the fixture: without advisory, 6 provider facts,
  0 framework facts; with `--advisory=demo.VulnerableClient,demo.NoSuchType`:
  stderr `advisory analysis passed: queries=2 resolved=1`, `advisory`
  key appended last, key order `schemaVersion…limitations, advisory`;
  `jq -cS 'del(.advisory)'` of both runs byte-equal (normalized
  comparison; byte-identity itself is pinned by test E1(iv) of #108).
  Resolved query: `typeName`, one site `production/included`,
  `admittedToDefaultFacts: true`, `namedByFacts: true`, `basis` = 2 fact
  ids. Unresolved query: exactly `requestedName`, `resolved: false`,
  empty `sites`, no `namedByFacts`.
- **P6** `ADVISORY='demo.Outer$Inner' make manual-analysis …` → output
  advisory query `requestedName: "demo.Outer$Inner"` verbatim,
  `typeName: "demo.Outer"` with nestedTypeName — end-to-end proof of the
  env-only passthrough.
- **P7** make-expansion receipt (scratch Makefile): with
  `ADVISORY='demo.Outer$Inner'` in the environment, `$(ADVISORY)`
  expands to `demo.Outernner` while the recipe's `$$ADVISORY` shell
  expansion passes `demo.Outer$Inner`; with a make command-line
  assignment `make show ADVISORY='demo.Outer$Inner'`, **both** are
  mangled (`demo.Outernner`) — command-line variables are exported only
  after make expansion. This is why the guide says environment only.
- **P8** `ATTESTATION`/`ATTESTATION_OUTPUT` pair via make → chain
  document written; shape: outer `{schemaVersion, artifact:
  "AttestationAnalysis", results}` with one `AttestationReverseChain`
  per symbol (`attestation` symbol, `mappingStatus: "matched"`,
  `chains`, `entrypoints`, `unterminated` with edges, `reason:
  "no_entrypoint_reached"`); stderr `attestation analysis passed:
  symbols=1`.
- **P9** `ATTESTATION=<nonexistent>` via make → `manual Java analysis
  failed: … (No such file or directory)`, make exit **2**, and the facts
  document was already on disk (attestation runs after the facts write —
  documented in the guide's failure-ordering note).
- **P10** orphan attestation output: `ATTESTATION_OUTPUT=<chain.json>`
  without `ATTESTATION`, via **make** (probe re-run for the CodeRabbit
  round) → run SUCCEEDS (make exit 0), facts written, chain document
  NOT written; direct CLI `--attestation-output` without
  `--attestation` behaves the same. The orphan flag is silently ignored
  on both paths. See F-1.

## Gates

- `make adapter-test`: 1096 executions (floor on main, unchanged —
  docs-only change).
- `make java-lint`: zero findings.
- `make evidence-validate`: green.

## Decisions and residuals

- `OUTPUT=-` (stdout convenience in SemanticCallFactsJsonWriter) is
  intentionally not documented in the guide: make always passes a file
  path. Omission decision, recorded here.
- **F-1 (follow-up candidate, not filed as an issue)**: an orphan
  `ATTESTATION_OUTPUT` (without `ATTESTATION`) is silently ignored by
  BOTH the direct CLI (`--attestation-output` without `--attestation`)
  and the make `manual-analysis` target (the recipe only reads
  `ATTESTATION_OUTPUT` inside the `if [ -n "$(ATTESTATION)" ]` branch)
  — probe-verified on both paths: run succeeds, no chain document
  written. The make guard covers only the reverse direction
  (`ATTESTATION` without `ATTESTATION_OUTPUT`). Same "silently skipped
  input" defect class as #97. No code change in this docs-only issue
  (plan D8).
- **F-2 (follow-up candidate, not filed as an issue)**: the make
  `ATTESTATION_OUTPUT` guard's `exit 2` runs in a subshell and does not
  abort the recipe; the run is still failed loudly by the CLI's
  empty-value rejection, and a full Maven package runs before the guard
  fires. A recipe-level fix would move the guard before the build and
  drop the subshell.
- Demo repo (`java-analysis-adapter-demo`) README should link to the
  guide; external repository, out of scope here. Its `--advisory` wiring
  is already a separately filed follow-up.

## Review lineage

- Plan review round 1 (adversarial subagent): 12 findings (2 HIGH, 6
  MEDIUM, 2 LOW, 2 NIT) — attestation scope omission, missing attestation
  probes, make-vs-CLI exit-code conflation, fail-closed over-generalization,
  incomplete advisory shape, missing `schemaVersion` key, missing `go`
  prerequisite, probe-cell gaps, jq-normalization wording, D1 rationale,
  P4 path freshness. All repaired in `REVIEW_116_plan`.
- Implementation review rounds: 5 adversarial subagent rounds, findings
  12 → 3 → 1 → 2 → 1 → 0 (CLEAN). All fixes are gloss-precision or
  factual-accuracy edits in the guide.
- CodeRabbit full review (PR #117): 3 actionable findings, all
  reproduced before fixing (probe-first): (1) orphan
  `ATTESTATION_OUTPUT` is ignored by make as well as the direct CLI —
  guide pairing text and F-1/P10 corrected after a fresh make-level
  probe; (2) diagnostics gloss — non-empty diagnostics block DEFINITE
  promotion for the ServiceLoader scan (verified at
  `ServiceLoaderDescriptorScanner.isUnique`, the
  `scan.diagnostics().isEmpty()` conjunct), not "certainty was
  downgraded"; (3) same orphan-pairing wording in the flag section.
- Owner feedback (post-CodeRabbit), two rounds:
  1. "Why a script and why in a spike? How are users going to use this
     tool?" — the guide had documented the maintainer harness
     (`run-manual-integration.sh`) as the user path. Fixed: the context
     section now documents the contract (what the document must
     contain, validated fail-closed — enums `spring-boot`/`quarkus`,
     `PRODUCTION`/`TEST`, `applicationClasses` must be a directory per
     `requiredDirectory`), and the harness is a git-history reference.
     Two inaccuracies caught while verifying the contract text: scope
     enum casing and the applicationClasses form.
  2. Spike directory is being deleted (PR #58, issue #56) — all
     `run-manual-integration.sh` references removed from the guide and
     the flpath-5002 pipeline intro (PR #58 does not touch
     flpath-5002); `bootstrap-maven.sh` survives (PR #58 keeps it; the
     Makefile depends on it).
  3. "This should read as: I'm a user who wants entry points for my
     Java app" — guide rewritten task-first (what you need → get a
     context → run → read results → when something goes wrong). New
     probe P11: a `main` method in the fixture app yields a live
     `framework_entrypoint` framework fact (`external JVM launcher` →
     `demo.Application#main`, certainty `possible`), and the
     attestation chain for `demo.ServiceImpl#serve` terminates at that
     entrypoint (chain root = the entrypoint fact, 2 edges) — the
     guide's entry-point example and mechanism list are probe-verified
     or source-grounded (message listeners: KafkaListener /
     RabbitListener / JmsListener / EventListener, CDI @Observes;
     scheduled: Spring and Quarkus @Scheduled; classic main /
     CommandLineRunner shapes).
