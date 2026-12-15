# RESOLUTION-258 — Spring binding metadata capture so unique wiring grades definite

Issue: project-lightpath/java-analysis-adapter#258
Branch: `issue-258-spring-binding-metadata` (RED/GREEN/EVIDENCE commits).
Plan: `docs/plans/PLAN-258.md` as retained on branch
`issue-258-spring-binding-metadata` (tip `785c073d`, closed PR #265; that
path reaches `main` with Part A, PR #269) — 11 adversarial review rounds,
40 findings incorporated, plan confidence 0.96-0.97; round 11 closed the
loop with NO NEW ADDRESSABLE FINDINGS.

This record spans the #258 split: Part A = `issue-258-capture-harness`
(PR #269), Part B = `issue-258-composition-guard` (PR #271), Part C =
`issue-258-characterization-scenarios` (PR #272, this tree). The items
below name the part that delivers each one.

## What landed

1. **Capture harness (Part A, PR #269)** —
   `tools/capture/SpringBindingMetadataCapture.java`:
   a reflection-only, Java-8-syntax, single-file harness the target
   application compiles and runs on its own runtime classpath. It boots
   the app headlessly
   (`spring.main.web-application-type=none`), walks the live bean
   factory, and emits the bare `frameworkBindingMetadata` envelope
   (`schemaVersion 0.1.0`, `candidates`, `resolvedBindings`) using
   contract-primary key spellings. Fail-closed everywhere: empty
   `--app-packages` matches nothing, default-package classes are outside
   the gate, non-singleton and lazy-uninstantiated beans abstain,
   unattributable edges abstain, and a failed boot writes no file.
2. **One minimal production change (Part B, PR #271)** — the D3
   contradiction guard in
   `BoundedFrameworkModel.InjectionScanning.certainty`: when
   `selectedRows.size() > 1` for one injection point, the metadata-only
   arms (`exactCandidateSelection`, `exactActiveSet`) do not fire; the
   fact stays POSSIBLE. `exactBindingSelection` already required size 1;
   the `selectedRows.isEmpty()` case is untouched; zero diagnostics
   (no scan-global blast radius). This closes the issue's scope bullet
   "grades DEFINITE only when that metadata selects one candidate."
3. **Carrier (Part B, PR #271)** — the e2e sidecar grammar gains
   `analysisContext.frameworkBindingMetadata` (fail-loud row validation,
   kind-gated) and the `spring-binding-metadata` context kind
   (`E2eScenarioSidecar`, `E2eScenarioSuiteTest`, `E2eFixtureSupport`
   — the plan-sanctioned additive edits).

## Acceptance, closed

- **With observed metadata, the demo chain grades `proven_by_composition`**:
  demonstrated end-to-end against the REAL Lightwell spring-boot-example
  (EVIDENCE receipts below) and pinned in-repo by the
  `spring-binding-definite` scenario (DI fact DEFINITE + binding evidence
  attributes) together with PLAN-102's existing C2 cell.
- **Without metadata it still grades `unique_candidate_wiring`**: the
  `spring-binding-absent` scenario (full pipeline) plus PLAN-102's C1.
- **Tests cover both cases**: H1–H22/H16b plus two R1 boundary cells (28
  harness-lane cells against the test-owned mini bean factory; Part A,
  PR #269) and G1–G8 (eleven e2e scenarios across the split: the two
  Part-B red cells `spring-binding-contradictory` and
  `spring-binding-duplicate` (PR #271, present at this branch's merge
  base) plus nine scenarios new in this PR —
  `spring-binding-{absent,definite,deselected,inactive,index-mismatch,qualifier-conflict,two-active,unjoinable,identity-claim}`).

## EVIDENCE_258 receipts (scratch run, outside the tree)

- Repos: adapter = this worktree @ `73275008`; app =
  `project-lightpath/tssc-validated-pattern` @ `8e2b6d36`
  (the demo repo's pinned APP_REF), module
  `apps/spring-boot-example/application`.
- Toolchain: `/opt/homebrew/opt/openjdk` (JDK 27) for the app build and
  the harness compile/execute; the adapter gates ran under the pinned
  Temurin 17.0.21.1 (validator-verified).
- Capture: the harness booted the application headlessly — the declared
  DataSource/JPA refresh-blocker residual did NOT materialize (the demo
  uses an embedded configuration) — and captured 27 candidates + 31
  binding rows, all source-spelled.
- Adapter run on the merged 0.2.0 scratch context:
  `providerFacts=3753 frameworkFacts=271`, attestation symbols=1.
- Composition answer: 24 `SimpleJpaRepository#save` chains grade
  `proven_by_composition`.
- Evidence-driven fix that landed from this run: CGLIB-proxied beans
  (`..EnhancerBySpringCGLIB..`) kept their source identity via the bean
  definition's `getBeanClassName` (commit message of `73275008`).

## Gates (run after every item; final state green)

- `make adapter-test`: zero failures across the three lanes
  (1628 default / 1 large-archive / 332 sootup; the single skip is a
  pre-existing assumption in `JavacMainMethodAuthorityTest`, present on
  `origin/main`).
- `make java-lint`: `java lint gate: PASS (no findings outside the
  reviewed baseline)` under the pinned Temurin 17.0.21.1.
- Harness stays outside the JaCoCo denominator (not a Maven source root;
  the H lane compiles it into a `java.io.tmpdir` scratch classloader),
  so the 85% coverage floor is unaffected.

## Measured divergences from the plan (amended in the plan)

- No-match facts are `ABSTAINED` with the unqualified
  `AccountRepository#<unresolved-bean>` callee spelling (G3/G3b).
- The G6 requested qualifier filters the SOURCE side too; the fixture
  carries a `@Qualifier("primary")` implementor as the surviving match.
- H10 pins the exit code and the absent file, not the stderr message:
  a process-global `System.err` swap would race the parallel test
  methods (impl-review R3-4; the plan's "stderr carries the message"
  requirement is met by the harness printing to stderr, visible in the
  surefire log, but not asserted mechanically).
- The demo's committed `0.1.0` context template is rejected by the
  current loader — the scratch context is 0.2.0 (manifest rows with
  per-entry fingerprints outside the repo root, build object, order
  fingerprints). The demo-repo wiring follow-up must render a 0.2.0
  context.

## Declared residuals (not closed here)

- **Alias-identity (G8, R9-1):** a binding row whose `candidateId`
  equals a source type's FQCN claims that identity BY CONTRACT
  ("Stable framework registration identity") and grades DEFINITE via
  `exactBindingSelection` — a false-DEFINITE when a capture names a
  bean after a foreign type. Pinned as the expected grade by
  `spring-binding-identity-claim`; follow-up candidate: an
  identity-vs-type cross-check at the join.
- **Harness abstentions (declared, pinned):** inherited-superclass
  injection points, `@Resource`/`@Inject` members, non-public
  constructors, non-singleton scopes, `ObjectProvider`/`Provider` and
  collection shapes, and definition-level qualifier/profile evidence
  (not observable through the bean-definition surface; emitted rows
  carry no qualifier/profile fields and the adapter's empty-list
  wildcard semantics apply).
- **Binding-row digest identity (impl-review R1-6):** the row id
  digests owner/member/parameterIndex, so two same-named setter
  overloads (parameterIndex null both) share an id; the join filters
  by injectionType so each injection point still sees one row. Benign
  today (no setter overloads in the demo); revisit if one appears.
- **Demo-repo wiring** (`run-demo.sh` capture step + 0.2.0 context) is
  the named follow-up PR in project-lightpath/
  java-analysis-adapter-demo; acceptance closure spans the two repos
  (PLAN-258 D4/F11).
- **VPE #38** consumes the unchanged reachability output; no
  contract-level gap surfaced, so no escalation was required.
