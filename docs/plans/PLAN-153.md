# PLAN-153 — E2E scenario suite: per-feature regression coverage and documentation examples

Issue: #153. Related: #152 (textual rollback removal — removes the only
competing resolver dimension), #154 (zero-roots SOURCE_TREE diagnostic
follow-up), FLPATH-5000 (capability matrix), FLPATH-5002 (adapter boundary).

## Goal

Turn the e2e lane from a ServiceLoader-only shape into a scenario-per-feature
suite that runs on every PR, catches regressions in existing analysis
capabilities, and doubles as documentation examples of what the analysis
captures.

Non-goals: new analysis capabilities; the VPE graph engine; changes to the
`SemanticCallFacts` schema; javac-vs-textual comparison (#152 removes the
textual path entirely); vendoring any framework runtime or baseline.

## Derivation rule

Scenarios are derived from `spike/capability-matrix.json` case IDs (the spec),
not enumerated from examples (AGENTS.md). **Every one of the 16 case IDs gets
at least one scenario** — the complete list, with the plan step that covers
it:

| Case ID | Step |
|---|---|
| `direct-call` | 4 |
| `interface-dispatch` | 4 |
| `cdi-injection` | 5 |
| `service-loader` | 5 (existing three fixtures migrate) |
| `reflection` | 5 (abstention expected) |
| `framework-entrypoint` (Quarkus) | 6 |
| `callback-lambda` | 6 |
| `spring-mvc-entrypoint` | 6 |
| `transfer-controller-to-service` | 6 |
| `transaction-service-to-audit` | 6 |
| `transaction-service-to-jpa` | 6 |
| `spring-bean-callback` | 6 |
| `startup-callback` | 6 |
| `dynamic-proxy` | 7 |
| `generated-source` | 7 (paired included/excluded) |
| `build-profile` | 8 (`context_dependent`, mapped below) |

JLS 6.5/6.3 cells follow the AGENTS.md name-resolution and scope matrices.
When one review finding exposes an open cell, close the remaining cells in the
same change. The six Spring case IDs (`spring-mvc-entrypoint`,
`transfer-controller-to-service`, `transaction-service-to-audit`,
`transaction-service-to-jpa`, `spring-bean-callback`, `startup-callback`)
appear only in the matrix's `frameworkCoverage` list, not as case objects —
they carry no `expectedRelationship`; their sidecars record provenance as
"matrix: no expectedRelationship (coverage-listed only)" and pin fully
empirically.

## Certainty-vocabulary mapping (step 2 sidecars)

Capability-matrix `expectedRelationship` values are NOT adapter certainties;
sidecars use `SemanticCallFacts.Certainty` + relationshipType + status. The
matrix dates from the JDT-era evaluation; the adapter's implemented
enrichment sometimes exceeds it (e.g. `service-loader` is `possible_or_unresolved`
in the matrix but the existing green test pins `DEFINITE`/`EMITTED`
(`ServiceLoaderEndToEndTest.java:75-80`); `cdi-injection` is `possible` in
the matrix but unique beans promote to `DEFINITE`/`container_selected_candidate`
(`BoundedFrameworkModel.java:496-507`)). Therefore the rule for every row:

- **The sidecar pins the certainty the adapter actually emits today**,
  captured empirically when the scenario is written (run, inspect, pin).
- The matrix `expectedRelationship` value is recorded in the sidecar as
  provenance metadata only, never as the assertion.
- Where emitted certainty exceeds the matrix expectation, the sidecar notes
  it; where emitted certainty is WEAKER than the matrix expectation, that is
  a review-triggering discrepancy surfaced at plan-review time, not silently
  pinned.

Guidance per matrix value (assertion target, subject to the empirical rule):

| Matrix value | Typical expected shape |
|---|---|
| `definite` | DEFINITE, EMITTED |
| `possible_or_definite` | present, certainty ∈ {POSSIBLE, DEFINITE} |
| `possible` | present, POSSIBLE (promote to DEFINITE only if enrichment proves uniqueness) |
| `framework_owned` | relationshipType pins the fact kind (`framework_entrypoint`, `lifecycle_callback`); certainty pinned empirically |
| `possible_or_unresolved` | present, certainty ∈ {POSSIBLE, UNRESOLVED}; never DEFINITE |
| `unresolved` | UNRESOLVED, abstention with evidence |
| `definite_when_included` | DEFINITE when the source root is included; fact ABSENT otherwise (paired scenario, step 7) |
| `context_dependent` | depends on `analysisScope` root filtering (see step 8: `selectedProfile` is metadata-only, `SemanticCallFacts.java:387`) |

## Steps

1. **Harness generalization + lane budget FIRST.** Before any scenario lands:
   - Extend the runner to `src/test/resources/e2e/<group>/<scenario>/`
     directories, each with fixture sources and an expected-facts sidecar;
     the runner discovers scenarios by directory and a failure names its
     scenario.
   - Decide the surefire execution placement up front: scenarios join the
     existing `sootup`-tagged execution (fixed 6 GB heap, parallelism 2 —
     same lane as `ServiceLoaderEndToEndTest` today) unless measurement in
     this step shows the added javac compilations overflow it; then they get
     their own execution instead of joining the 1.5 GB/slot default pool.
   - Compile caching: fixture javac output is cached under
     `target/e2e-compile-cache/` (wiped by `make adapter-coverage`'s `clean`;
     the coverage-lane cold-cache cost is part of this step's measurement)
     keyed by **hash(compiled source-set contents + compiler options
     including `--release`)** — NOT by fixture-directory content, so step-7
     legs that select different source-root configurations (included vs
     excluded) never share a cache entry (they compile different source
     sets); step-8 scope legs that compile the same source set may
     legitimately share one entry — harmless for a content-addressed
     cache —
     at class level (not per-test `@TempDir`). The cache is concurrent-safe:
     entries are compiled into a per-key temp directory and published with
     an atomic move; readers never see partial output. A publish that finds
     the target already present is a cache hit: the losing thread discards
     its temp dir and uses the published entry. The loser path is covered
     deterministically by the step-1 concurrency probe (a barrier-asserted
     two-thread test of the publish primitive) — lane-level co-scheduling
     of step 8's same-source-set legs is schedule-dependent and not relied
     on. Measure
     per-scenario compile cost in this step and record it.
   - Execution-count rule: the runner is a dynamic-test design where each
     scenario directory AND each paired leg registers as its own JUnit
     execution, so the suite count only grows. **Step-1 probes (mandatory,
     before committing the design):**
     (a) one throwaway `@TestFactory` with N dynamic tests, `mvn test`,
     confirm the sootup report's `tests` attribute equals N —
     `SurefireTestCounter` sums that attribute, and the count-only-grows
     bookkeeping rests on it (AGENTS.md: probe, don't inspect);
     (b) execution selection runs exactly once, in the intended execution
     and heap — probed in step 1 with the throwaway `@TestFactory` from
     probe (a) and re-verified when the real lane lands in step 3. Under
      the current group wiring, today's `-Dtest=ServiceLoaderEndToEndTest`
      lane selects the `@Tag("sootup")` class exactly once, in the sootup
      execution at 6 GB (`default-test` excludes the sootup group,
      pom.xml:88; `large-archive-test` selects only its own group,
     pom.xml:97). Verified empirically (round-8 review probe: `make e2e-test`
     on this checkout ran the class only in `sootup-test`; `default-test`
     and `large-archive-test` each ran 0 tests). The rewritten lane's
     exactly-once selection is still probe-verified as drift insurance.
   - Execution-count sequencing: step 3's migration commit converts all four
     existing methods (including `defaultResolverModeUsesJavac`) into
     dynamic tests AND registers the orphan check, so the sootup lane goes
     4 -> 5 executions and the first deliberate `SurefireTestCounter` bump
     (1135 -> 1136) happens in step 3's migration commit. Because
     there are four methods but only three fixture directories, the
     migration registers one dynamic test per legacy `@Test` method via a
     temporary method-to-fixture map (`static-import-owner` listed twice);
     pure directory-keyed discovery becomes the sole registration source
     when the duplicate is dropped in step 4's first EVIDENCE-style
     commit, which by construction adds at least one scenario, so the
     counted total never dips below 1135 at any gate point. Pin scenarios
     are never labeled RED — see the TDD section.
   - Execution placement fallback: if the sootup lane overflows, the
     separate execution uses a NEW tag; that tag is added to `default-test`'s
     `excludedGroups` (pom.xml:88) and kept out of `sootup-test`'s selection
     (pom.xml:108), so exactly one execution selects the scenarios (reusing
     the `sootup` tag would make both executions select them and
     double-count). The fallback execution writes into
     `target/surefire-reports-sootup` (the counted directory,
     `SurefireTestCounter.java:140-142` — a fourth report directory would be
     invisible to the count gate), and its argLine heap/parallelism is set
     from this step's measurement, noting that the sootup execution's
     `-Djunit...parallelism=2` argLine (pom.xml:112) shares the JVM if the
     executions are not isolated. Exactly-once execution is part of the
     step-1 probe. Extending the counter to new directories is a `src/main`
     change outside this plan and would need its own issue.
   - **Rewrite `make e2e-test`** (Makefile:29-30 currently hardcodes
     `-Dtest=ServiceLoaderEndToEndTest`) to select exactly the scenario
     suite — one runner class (e.g. `-Dtest=E2eScenarioSuiteTest`) or an
      explicit pattern matching only scenario classes; NOT a tag selection
      (`-Dgroups=sootup` would pull every non-scenario sootup test into the
      lane). KEEP the CI job's `name: ServiceLoader e2e` unchanged — GitHub
      reports the check run under the job's display name, not its id, so
      renaming the display name orphans the merge-blocking required check
      configured in branch protection (outside the repo) until an admin
      updates the rule; the lane rename lives in the make target and docs
      only. The orphan check (scenario
      directory without sidecar or vice versa) registers as its own dynamic
      test in the runner, so it executes in every lane that selects the
      runner — both `make e2e-test` and `make adapter-test` — and counts
      toward the execution gate. **All three affected
     CI job timeouts are re-evaluated from the measured per-scenario cost:**
     `ServiceLoader e2e` (15 min), `Adapter tests` (15 min — scenarios join
     the sootup execution inside `make adapter-test`), and `adapter-coverage`
     (30 min — runs the suite cold-cache because its `clean` wipes the
     compile cache).
   - **This plan sanctions editing `ServiceLoaderEndToEndTest`**: its four
     methods migrate into the generalized harness. `defaultResolverModeUsesJavac`
     is **dropped**: no production code reads `flpath.java.resolver` (dead
     flag, #152), so there is no resolver mode to assert; its real coverage
     (facts resolve through the compiler-bound path) is subsumed by every
     scenario's fact assertions, and its stale javadoc residue goes with
     #152. `doesNotAttributeASamePackageLookalike` (negative assertion:
     `invokes` present, `service_loader` absent) is expressed via sidecar
     **negative assertions** — the sidecar schema supports `expectedFacts`
     and `expectedAbsent` entries (relationshipType + callee; certainty is
     OPTIONAL). Matching rule: an entry WITHOUT certainty requires that no
     matching fact exists at any certainty (full absence). An entry WITH
     certainty must use DEFINITE only — it asserts "not promoted to
     DEFINITE", the repo's primary-bug-class guard — and a matching fact
     emitted at DEFINITE fails the entry (a weaker certainty passes).
     The shadowed-same-package sidecar uses the
     no-certainty form (full absence), matching its current assertion
     (`service_loader` absent for the lookalike while `invokes` is present).
     Fixture sources move unchanged.
2. **Sidecar schema.** Assertions pin certainty, relationship, route-selection
   criteria, provenance shape, negative expectations (`expectedAbsent`),
   and **evidence entries** — for each expected fact, the evidence kinds and
   their attribute values (the migrated service-loader assertions pin
   `service_loader_descriptor` presence and `service_loader_resolution`
   attributes `serviceType`, `providerCandidates`, `callSiteBound`;
   `ServiceLoaderEndToEndTest.java:81-87`). No full-output snapshots; no
   incidental ordering.
3. **REFACTOR checkpoint, then the harness change.** Two commits: first a
   pure mechanical REFACTOR that keeps the four existing methods green under
   a generalized runner (no behavior change, no counter change); then the
   sidecar validation, directory discovery, `make e2e-test` rewrite, and
   method migration as ONE ATOMIC EVIDENCE-style commit — the `-Dtest`
   target swap and the removal of the four `@Test` methods must land
   together, or the intermediate commit has a `-Dtest` matching a class
   that no longer exists and the lane goes red at a gate point. This
   commit is behavior-changing (neither RED — nothing fails — nor GREEN —
   no fix — nor REFACTOR — behavior changes) and is +1 on the count (see
   step 1).
4. **Dispatch group.** `direct-call`, `interface-dispatch`. First
   EVIDENCE-style commit also carries the `defaultResolverModeUsesJavac`
   drop (see step 1).
5. **Late-loading group.** `cdi-injection`, `reflection` abstention (expected
   UNRESOLVED, never guessed), and the `service-loader` scenarios' upgrade
   to full sidecars: step 3 migrated them as-is (assertions preserved,
   count-neutral); THIS step adds the step-2 schema's matrix-provenance
   metadata to their sidecars, completing the derivation-table mapping.
6. **Framework-model group.** `framework-entrypoint`, `callback-lambda`,
   `spring-mvc-entrypoint`, `transfer-controller-to-service`,
   `transaction-service-to-audit`, `transaction-service-to-jpa`,
   `spring-bean-callback`, `startup-callback`. Spring/CDI fixtures use
   **fixture-declared stub annotation types with canonical framework FQNs**
   (e.g. `package org.springframework...` source stubs) — the established
   in-repo pattern (`SootUpRepositoryDeclaredInvokeIntegrationTest`), which
   satisfies "no framework runtime vendored — source-level fixtures only"
   because the scanner resolves FQNs against fixture sources. One probe
   Spring scenario is written and verified FIRST; only after it passes does
   the rest of the group land.
7. **Dynamic group.** `dynamic-proxy` (abstention or bounded model fact per
   current behavior, pinned), `generated-source` as a **paired scenario**
   (`generated-source/included` with the generated source root in
   `AnalysisContext`, `generated-source/excluded` without it; the sidecar
   selects the source-root configuration). The excluded leg carries a
   cache-collision assertion: it must not observe the generated class in
   `applicationClasses`, proving paired legs never share a compile-cache
   entry (see step 1's cache key).
8. **Build-profile group.** `selectedProfile` is metadata-only
   (`SemanticCallFacts.java:387`; no model code filters on it) — the real
   fact-affecting lever is `analysisScope` strict-equality source-root
   filtering (`AnalysisContextAccessors.java:112,148`). The paired fixture
   therefore declares **both a PRODUCTION-scoped and a TEST-scoped source
   root** and runs twice (PRODUCTION leg, TEST leg), pinning each leg's
   facts; each leg is its own JUnit execution. Known current behavior,
   pinned as documentation, not changed: with `analysisScope=TEST` and all
   roots PRODUCTION-scoped, zero source roots are included and SOURCE_TREE
   mode does not emit a diagnostic for that (only SOURCE_ARCHIVE mode guards
   it, `AnalysisContextInputModeValidator.java:44-50`). The scenario asserts
   the designed fixture (mixed-scope roots) so the silent-skip path is never
   exercised; the zero-roots SOURCE_TREE diagnostic gap is filed as
   follow-up #154, out of scope here (this plan makes no main-code changes).
9. **Scoping group.** JLS 6.5 precedence cells and JLS 6.3 scope cells,
   pairwise interactions included (lambda x local class, catch x nested
   type, import x declaration).
10. **Diagnostic blast radius.** Scenarios already run one `analyze()` per
    fixture (isolated scans). What step 10 asserts is the **intra-fixture**
    blast radius: a diagnostic raised from one fixture input (the
    non-regular services-directory entry) suppresses DEFINITE promotion for
    a clean **service_loader** fact whose call site sits in a different
    source file — the suppression path (`isUnique`) gates only
    ServiceLoader-edge DEFINITE promotion, so a plain `invokes` fact in
    another file is NOT downgraded (`ServiceLoaderDescriptorScanner`
    `isUnique` requiring `scan.diagnostics().isEmpty()`). The
    diagnostic-inducing mechanism is a **non-regular services-directory
    entry supplied through `frameworkMetadata`** — a plain directory named
    like a binary class inside `META-INF/services` deterministically emits
    `descriptor_read_error` via `ServiceLoaderDescriptorAuthorization
    .serviceFileCandidate` (the simplest fixture-only producer; other
    scan-global producers exist — `malformed_module_info`, enumeration/
    retention/decompression limits, WAR metadata skips, javac source
    diagnostics — but the IOException route needs POSIX tricks on copied
    readable fixture files). Note malformed-entry descriptors do NOT emit
    a scan-global diagnostic — they suppress DEFINITE only for their own
    service type via the per-type `malformed` check — and javac source
    errors cannot produce a one-broken-file fixture because `compileFixture`
    compiles atomically. **Step 10 is gated on a probe** confirming the
    adapter emits that diagnostic from fixture-only inputs — if no current
    input produces one, the scenario is re-scoped rather than forcing a
    main-code change.
    Commit messages that add diagnostics state the scan-global blast radius
    (AGENTS.md).
11. **Docs page.** `docs/e2e-capability-examples.md` linking each scenario
    directory as a documentation example.

## Gates (every step, per AGENTS.md)

- `make adapter-test` (execution count must not decrease; the
  `SurefireTestCounter 1135` literal in Makefile:28 is bumped deliberately
  in the same commit that adds tests — expect this every scenario step)
- `make java-lint` (zero findings)
- `make e2e-test` (the lane under construction)
- `make adapter-coverage` at every EVIDENCE commit (merge-blocking required
  check, floor 85.0 in `config/coverage-floor.json`); this plan intends no
  main-code changes, so the floor should hold — if a floor change is ever
  needed it is a separate documented decision

TDD ordering — two distinct commit shapes, stated per scenario step:

- **Pin scenarios** (the default: the scenario documents current correct
  behavior) are NOT RED commits — a sidecar written from observed output
  passes on first run and has no failing state. Their sequence is:
  write-from-matrix-expectation → run → pin the emitted certainty, recording
  any divergence from the matrix expectation in the sidecar; committed as
  EVIDENCE-style commits with gates run.
- **RED→GREEN** applies only when a scenario is written to expose an actual
  suspected regression (failing sidecar, then the minimal fix). REFACTOR
  commits carry behavior-identical restructuring, never mixed into GREEN.

## Review

Front-load findings: plan review here, then `@coderabbitai full review` on
the PR before merge.
