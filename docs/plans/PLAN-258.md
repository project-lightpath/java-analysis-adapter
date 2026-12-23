# PLAN-258 — Supply Spring binding metadata so unique wiring grades definite

Issue: project-lightpath/java-analysis-adapter#258
Branch: `issue-258-spring-binding-metadata` from `origin/main` @ `af2993a9`.
Follow-up to VPE #38 (the consumer's composition-grade mapping) and to
PLAN-102 (the composition rule itself).

## Problem

PLAN-102's composition rule grades a composed chain `proven_by_composition`
only when every contributing wiring fact is DEFINITE, and the injection
ladder (FLPATH-5075) reaches DEFINITE only from observed binding metadata
(`exactBindingSelection` / `exactCandidateSelection` / `exactActiveSet` in
`BoundedFrameworkModel.InjectionScanning.certainty`). The Lightwell
spring-boot-example demo context carries no `frameworkBindingMetadata` rows,
so its `AccountService#<init>(AccountRepository)` injection fact grades
POSSIBLE (`unique_candidate_wiring`) — the honest ceiling for source-only
evidence. There is today NO mechanism to capture real Spring binding/bean
metadata for an application and carry it in the AnalysisContext: the
consuming side (context contract, loader, matching, grading) is complete;
the producing side does not exist.

## Verified preflight facts (code-grounded)

- The context contract already accepts `frameworkBindingMetadata` with
  `candidates` (`BindingCandidateMetadata`), `resolvedBindings`
  (`ResolvedBindingMetadata`), and `proxyTargets`
  (`spike/contracts/framework-binding-metadata.json`,
  `AnalysisContextLoaderLayer02`/`Layer06`, `AnalysisContextAccessors`).
- `BoundedFrameworkModelMetadataMatching.matchingBindings` joins a binding
  row to a source injection point on owner, member, type, parameterIndex,
  qualifiers, and candidate identity; the candidate join fires either
  directly (`row.candidateId == candidate.candidateId`) or through a
  context `candidates` row (`matchingCandidateMetadata`, type-matched).
- DEFINITE via `exactBindingSelection` requires exactly one selected+active
  binding row and exactly one surviving match — no synthesized promotion
  anywhere; abstention remains the default.
- Spring Data repository interfaces enter the scanner as bean candidates
  with `candidateId = candidateType =` the interface FQCN
  (`FrameworkBeanScanning` gate, `BeanCandidate` default id).
- **Producer rows use the DECLARED factory-method return type as
  `candidateType`** (round-9/12 rule): `@Bean Gateway gateway()` returning
  `demo.StripeGateway` emits `candidateType=demo.Gateway` — the runtime
  product class remains only the member-discovery target and the
  generated-class exclusion (PLAN-269 rounds 9-12, H56).
- The adapter pom has NO Spring dependency and must not gain one: the
  capture harness runs on the TARGET application's runtime classpath, so
  the harness is reflection-based and shipped as a standalone source file
  compiled at capture time (the e2e-lane "stub, no runtime vendored"
  doctrine).

## Settled decisions

### D1 — A standalone capture harness, not adapter code

New `tools/capture/SpringBindingMetadataCapture.java`: a single
self-contained, reflection-only Java source file (public class with
`main`). The demo (or any Spring Boot app) compiles it against the app's
runtime classpath and runs it with that classpath:

```
javac -cp <app-classes:app-runtime-classpath> -d <out> \
      tools/capture/SpringBindingMetadataCapture.java
java  -cp <out>:<app-classes:app-runtime-classpath> SpringBindingMetadataCapture \
      <app-main-class> --output=<bindings.json> --app-packages=com.example
```

Unknown `--` options abort with usage (fail closed: a typo'd flag must
not pass silently, impl-review R1-4). The source path shown is for a
command run from the repository root.

The harness boots the application via `org.springframework.boot.SpringApplication#run`
(reflectively; `spring.main.web-application-type=none` is the ONLY
property the harness sets — no web server starts, so no port is
taken), waits for context refresh, walks
the live `ConfigurableListableBeanFactory`, and writes the
`frameworkBindingMetadata` envelope JSON. It never touches adapter classes.

### D2 — What the harness observes (and what it refuses)

- **Candidates.** For every bean definition whose bean class (or factory
  method return type, resolved reflectively) is declared under the
  application's own packages (the harness takes `--app-packages=` — for
  Lightwell, `com.redhat.lightwell`; the gate FAILS CLOSED: an empty
  package list matches nothing, and a dot-less default-package bean
  class name is outside the gate — both emit no candidates rows,
  consistent with the abstention/no-synthesis doctrine, review R8-2):
  emit a `candidates` row with
  `id` = bean name, `candidateType` = the observed bean class FQCN (for
  Spring Data repository beans: the repository INTERFACE FQCN — selected
  as the app-package interface assignable to
  `org.springframework.data.repository.Repository` when that gate is
  available, else `beanFactory.getType(beanName)` when it already
  resolves to the interface; when more than one app-package interface
  qualifies and none satisfies the Repository gate, ABSTAIN (emit no
  candidates row) rather than guess — review F5: a Spring Data proxy
  implements every superinterface, and the wrong pick silently degrades
  the join; the proxy class itself is framework-generated and never a
  source candidate; every emitted name is `$`-normalized per F4), `kind`
  (`component` / `producer` /
  `repository`) — with `declaringType` and `producerMethod` on producer
  rows (R7-3; the contract and `candidateMetadataMatches` read both) —
  `active` per the instantiation rule below, `primary`
  from the bean definition. **Definition-level qualifier/profile
  evidence is a declared abstention (impl-review R1-1):** the
  bean-definition surface the harness reads does not carry
  annotation-declared qualifiers or profiles, so the rows emit NO
  qualifier/profile fields and the adapter's empty-list wildcard
  semantics apply (an absent qualifier list never filters a candidate;
  `resolvedQualifiersCompatible` treats empty as wildcard on BOTH
  sides). Non-public constructors are likewise a declared abstention
  (Spring autowires package-private constructors; the harness walks
  public ones only — impl-review R1-2).
- **Resolved bindings.** For every app bean, reflect the bean class's
  injection points (the single constructor, or the `@Autowired`-annotated
  constructor/field/setter — member names read reflectively;
  constructors are spelled `<init>`; inherited-superclass injection
  points and `@Resource`/`@Inject` members are DECLARED ABSTENTIONS —
  the harness reflects declared-class members only, and an abstained
  injection point simply keeps its source-only grade). For each
  injection point, resolve the bound bean via Spring's own recorded
  dependency edges — restricted to edge evidence that is
  injection-point-attributable (review F3): the edge is used only when
  the parameter's type-match set (`getBeanNamesForType(parameterType)`
  intersected with `getDependenciesForBean(owner)`) is a singleton;
  `getDependenciesForBean` alone is NOT selection evidence (it returns
  `@DependsOn`, BeanPostProcessor, and Aware edges too). Emit one
  `resolvedBindings` row per (owner, member, parameter):
  `id` = stable digest of owner/member/parameterIndex (loader-required,
  review F7), `injectionOwner` = owner FQCN in source `.`-spelling
  (`Class.getName()` with `$` normalized to `.`, review F4 — the exact
  arm of `metadataTypeMatches` never sees a `$`-spelled nested name and
  the simple-name arm is gated on "no dot"),
  `injectionMember` = `<init>` or field/setter name, `injectionType` =
  erased parameter type FQCN (same `$`→`.` normalization),
  `parameterIndex`, `candidateId` = the bound bean's candidates-row id,
  `selected: true`, `active: true`,
  `selectionReason: "runtime-observed container binding"`. Rows whose
  bound bean is OUTSIDE the app packages (framework-provided beans, e.g.
  an `ObjectMapper`) are emitted and inert WHEN THE BEAN NAME MATCHES NO
  SOURCE TYPE FQCN — no candidates row exists for them, so no source
  candidate joins their identity through the metadata arm, and the
  injection point keeps its source-only grade (declared manifestation,
  review R4-5; pinned by H22). The one exception: a bean NAME that
  equals a source type's FQCN joins through the DIRECT-ID arm
  (`@Bean(name="com.x.AccountRepository")`) and can grade DEFINITE —
  the declared residual G8 records this identity-claim case below. The envelope
  carries `schemaVersion: "0.1.0"` for parity with the loader's accepted
  value (a wrong value is rejected wholesale by
  `AnalysisContextLoaderLayer02`; a missing one defaults to `"0.1.0"`
  both in the loader and the record — review R4-4), and a rejected
  envelope fails the whole scan. The OUTPUT FILE is the BARE envelope
  `{schemaVersion, candidates, resolvedBindings}` using the
  contract-primary key spellings (`id`, `candidateType` — the
  loader-accepted alias of the record's `type` field — `candidates`,
  `resolvedBindings` — the HARNESS emits no other loader aliases
  (the loader itself accepts more — `beanCandidates`, `bindings`,
  `candidateId`, `beanType` — review R2-5, R10-2); the demo merge inserts that object
  as the `frameworkBindingMetadata` value of `context.json`, which takes
  precedence over legacy top-level keys per `bindingMetadata`'s
  envelope-first branch, and H12 round-trips the file as written.
- **Harness shape (review R2-4):** the entry point is
  `static int runCapture(String... args)` — returns the exit code and
  writes the output file ONLY on success — with `main` as a thin
  `System.exit(runCapture(args))` wrapper, so the test lane can assert
  non-zero exits in-process (H10) without killing the surefire fork.
- **Language level (review R2-8):** the harness compiles against the
  TARGET app's toolchain at capture time (the demo builds under JDK 17,
  but the harness must not assume it), so its source is
  Java-8-compatible syntax: no records, no switch expressions, no text
  blocks.
- **`active` means instantiated, not defined** (review F6): a candidates
  row is `active: true` only when the singleton instance is present
  (`containsSingleton`/`getSingleton` non-null); a `@Lazy` bean defined
  but never requested emits `active: false`. The container
  instantiating a bean IS the observation; a definition alone is not.
  **Non-singleton scopes are a declared abstention (review R3-3):**
  `containsSingleton`/`getSingleton` are definitionally singleton-only,
  so a prototype/session bean that WAS instantiated would still read
  `active: false` — a synthesized negative observation the "No
  synthesis" clause forbids. Non-singleton-scoped app beans therefore
  emit NO candidates row and NO binding rows referencing them, the same
  declared-abstention bucket as inherited-superclass injection points
  and `@Resource`/`@Inject` members.
- **Abstention.** Where the harness cannot observe a single bound bean
  (no recorded edge that survives the F3 restriction, ambiguous type
  match, `ObjectProvider`/`Provider` shapes, collection/array/map
  injection), it emits NO row for that injection point — an absent row
  keeps the adapter's existing POSSIBLE
  grade (fail-open is forbidden by the issue; absence is the abstention).
- **No synthesis.** The harness emits only what the live container
  reports. It never derives a binding the container did not create, never
  invents inactive rows, and exits non-zero (with a message on stderr)
  if the context fails to refresh — a failed capture must never produce
  a partial file that looks complete. **Qualification (late-registered
  eager factories):** an emitted `active:true` is not always a direct
  observation of product creation — a late-registered eager
  `SmartFactoryBean` can produce an `active:true` row before its
  product was created; this residual is documented in RESOLUTION-269
  (rounds 20-22), with #287 tracking the `factoryBeanObjectCache`
  surface that would close it.

### D3 — Adapter-side change: one minimal grading guard, plus tests

The ladder already grades DEFINITE from metadata that selects one
candidate via `exactBindingSelection`. The adversarial plan review (F2)
exposed ONE contradiction-blind arm: `exactCandidateSelection` and
`exactActiveSet` never inspect `selectedRows`, so binding rows carrying
TWO selected candidates for one injection point (an inconsistent
observation) do not block promotion. Issue #258's scope bullet — "grades
DEFINITE only when that metadata selects one candidate" — sanctions
exactly this guard and nothing more:

- **Guard (minimal production change):** in
  `BoundedFrameworkModel.InjectionScanning.certainty`, when
  `selectedRows.size() > 1` for an injection point (contradictory
  selection), `exactCandidateSelection` and `exactActiveSet` do not fire;
  the fact stays POSSIBLE (abstention direction; `exactBindingSelection`
  already requires `selectedRows.size() == 1`, and the
  `selectedRows.isEmpty()` case is untouched so all existing
  metadata-only cells are unchanged). Zero diagnostics added — no
  scan-global blast radius. The `> 1` arm also catches AGREEING
  duplicate rows (two rows selecting the same candidate); without row
  identity semantics duplicates are indistinguishable from
  contradiction, and abstention is the safe direction — deliberate,
  pinned by a G cell (review R2-6).
- Everything else in the ladder is unchanged. New tests prove the demo
  shape both ways:

  - New e2e fixture scenarios (context kind `spring-binding-metadata`)
    on the Lightwell-shaped chain: DI fact
    `AccountService#<init>(AccountRepository)` with `candidateCount=1`
    + a selected+active `resolvedBindings` row for the repository proxy
    candidate → the DI fact grades DEFINITE with the
    `bindingSelected`/`bindingMetadataId`/`selectionReason` evidence
    attributes; the same context WITHOUT the binding row keeps the DI
    fact POSSIBLE. **Pin channel (review R3-1, revised R4-3):** the sidecar's
    `assertMatches` sees only `SemanticCallFacts`, so the e2e scenarios
    pin the FACT (certainty + binding evidence attributes — the
    `ExpectedEvidence.matches` grammar already supports attribute pins).
    The chain `composition` grade for the DEFINITE-wiring shape is
    carried by PLAN-102's EXISTING C2 cell
    (`AttestationReverseChainCompositionTest.c2DefiniteWiringIsProvenByComposition`):
    a new query-level twin pinning the same grade with the same
    hand-built shape would pin nothing — C2 IS the acceptance carrier
    for `proven_by_composition`, and PLAN-102's C1 keeps the
    POSSIBLE-wiring shape at `unique_candidate_wiring`. No new
    query-level cells or edits to
    `AttestationReverseChainCompositionTest.java` are needed.
    **Carrier (review R2-1):** the scenario sidecar's `analysisContext`
    object gains a `frameworkBindingMetadata` field (bare envelope:
    `candidates` / `resolvedBindings`), added to
    `E2eScenarioSidecar`'s allowed-field set and parsed alongside the
    existing fields; a new `spring-binding-metadata` context kind is
    added to `KNOWN_CONTEXT_KINDS`, and its
    `E2eFixtureSupport` builder (built ON the existing `springContext`
    metadata families — `spring-bean-annotations` OBSERVED and friends,
    F8; NOT `springQuartzContext`, which observes only
    `spring-quartz-job-registrations`, review R3-4) reads the
    sidecar's rows into
    `AnalysisContext.FrameworkBindingMetadata`. This EXPLICITLY
    SANCTIONS edits to the existing test files
    `E2eScenarioSidecar.java`, `E2eScenarioSuiteTest.java`, and
    `E2eFixtureSupport.java` (AGENTS zero-edit rule) — additive only;
    every existing scenario's parse and context shape is unchanged.
    **Sidecar grammar discipline (review R3-6):** the new field's rows
    are parsed with the sidecar's fail-loud rules — row-level
    `rejectUnknownFields` for both `candidates` and `resolvedBindings`
    rows; a guard mirroring the `scope`/`includeGeneratedRoot` guards
    rejecting `frameworkBindingMetadata` on any kind other than
    `spring-binding-metadata`; and the builder hardcodes envelope
    `schemaVersion "0.1.0"` (the sidecar's bare envelope omits it — the
    loader requires it, so the fixture builder supplies it).
    The new scenarios run inside `E2eScenarioSuiteTest`, which is
    class-tagged `@Tag("sootup")` — the cells land in the fixed
    6 GB / parallelism-2 sootup execution by design (#206 lane rule,
    review R2-7) and their number is budgeted there.
  - Harness unit tests: the emitter's join-relevant spelling decisions
    (owner/member/type spelling, repository-interface identity, `<init>`,
    erased generics, abstention cells) tested by running the harness in a
    test lane with stub `org.springframework.*` classes on the RUNTIME
    classpath (the harness compiles with no Spring classes at all —
    D1's reflection-only rule; review R5-3;
    (no Spring dependency enters the pom). These stubs are BEHAVIORAL,
    not the e2e fixtures' inert annotation stubs (review R2-3): the stub
    `SpringApplication#run` boots a test-implemented mini
    `ConfigurableListableBeanFactory` (one support class, owned by the
    test lane) that registers beans and records dependency edges per
    the scenario, so the harness's reflection runs unchanged against
    real semantics — `getBeanNamesForType`, `getDependenciesForBean`,
    `getType`, `containsSingleton`/`getSingleton`, bean-definition
    iteration. The test lane compiles the harness into a scratch
    directory under `java.io.tmpdir` OUTSIDE `target/` (reviews F9,
    R2-7 — the AGENTS ephemeral-file hygiene rule) so the JaCoCo bundle
    denominator is provably unaffected; `tools/capture/` is not a Maven
    source root, so in-process PMD (`make java-lint`) never analyzes it
    either.

### D4 — Demo wiring is a demo-repo change (out of scope here, named)

The `run-demo.sh` step that captures and merges `frameworkBindingMetadata`
into `context.json` belongs to project-lightpath/java-analysis-adapter-demo
(separate repo, PLAN-102 precedent). This PR's EVIDENCE step runs the demo
locally with the harness merged in a scratch context to demonstrate the
acceptance; the demo-repo PR is a named follow-up. Acceptance therefore
spans MULTIPLE PRs: the capture harness lands via the split (#305-#308,
the PR #269 successor); the grading guard and the G matrix live in part
B (#271, merged); the binding-metadata characterization scenarios in
part C (#285, merged); the shippable `run-demo.sh` grades
`proven_by_composition` only after the demo-repo follow-up lands
(F11). Reviewers seeking the grading/evidence acceptance should look
at parts B/C and the sibling plan record, not this checkout (the D3
guard and G cells are named in PLAN-269's out-of-scope section;
the scratch demo EVIDENCE receipts live in RESOLUTION-258, delivered
with part C).

## Test matrix (equivalence classes)

New `SpringBindingMetadataCaptureTest` (harness emitter, stub-backed):

- H1 boot+dump happy path: one service bean with single-constructor
  repository injection → one candidates row (repository kind, interface
  FQCN identity), one selected+active binding row with `<init>`,
  parameterIndex 0, selectionReason present, envelope
  `schemaVersion: "0.1.0"` and per-row `id` (loader round-trip, F7).
- H2 component bean: candidates row `kind=component`, id=bean name,
  candidateType=class FQCN.
- H3 producer (@Bean) bean: `kind=producer`, declaringType +
  producerMethod recorded.
- H4 field injection: member = field name, parameterIndex null.
- H5 setter injection: member = method name.
- H6 ambiguous multi-candidate type: no binding row (abstention).
- H7 `ObjectProvider`/`Provider` parameter: no binding row.
- H8 collection/array/map injection: no binding row.
- H9 generics: an ABSTENTION cell (round-6 rework) — a raw
  repository bean cannot establish generic compatibility for a
  parameterized `CrudRepository<Account,Long>` member, so ZERO binding
  rows are emitted; the erased `injectionType` spelling of a COMPATIBLE
  binding is pinned by H36b instead.
- H10 context refresh failure: `runCapture` returns non-zero, stderr
  carries the message, and no output file exists (R2-4).
- H11 boundary probes (AGENTS boundary rule): empty app-packages list
  and dot-less default-package bean class → no candidates rows (the
  fail-closed gate, R8-2), single-char names, bean name that equals a
  package prefix of another bean, bean name that equals a source type's
  FQCN (`@Bean(name="com.x.AccountRepository")` — R9-1: the H lane pins
  the EMITTED SPELLING ONLY (`id` = bean name, `candidateType` = the
  observed class FQCN); the adapter-side join behavior for this shape
  is a DECLARED RESIDUAL below, not a harness assertion — the harness
  has no source model and cannot detect the collision).
- H13 `@DependsOn` edge to a same-interface bean + real constructor
  injection: no binding row for the unattributable edge (F3).
- H14 nested owner class (`com.x.Outer$Inner`): emitted owner is
  `.`-spelled `com.x.Outer.Inner` (F4).
- H15 nested candidate class: candidates-row `candidateType` is
  `.`-spelled (F4).
- H16 repository extending a custom app-package interface: the
  Repository-assignable gate picks `AccountRepository`, not the custom
  base (F5).
- H17 `@Lazy` defined-but-uninstantiated bean: candidates row
  `active: false`, and no binding row referencing it (F6).
- H12 output round-trip: wrap the harness's bare envelope as the
  `frameworkBindingMetadata` value of a minimal context JSON and load it
  through `AnalysisContextLoader` into `bindingCandidates` /
  `resolvedBindings` with the expected identities (the loader consumes
  a full context document, not a bare envelope — R4-4).
- H18 inherited-superclass injection point (e.g. `@Autowired` field on
  the parent class): no binding row (declared abstention, F10.3).
- H19 `@Resource`/`@Inject` member: no binding row (F10.4).
- H20 prototype-scoped bean instantiated via `getBean`: no candidates
  row, no binding rows referencing it (R3-3).
- H21 two app-package interfaces, Repository gate unavailable: no
  candidates row (the F5 abstention arm).
- H16b the `beanFactory.getType`-already-resolves-to-interface fallback
  leg of the repository-identity rule (F5 family).
- H22 injection bound to a framework bean (outside `--app-packages`):
  binding row emitted and inert WHEN THE BEAN NAME MATCHES NO SOURCE
  TYPE FQCN — no candidates row, no metadata-arm join; the injection
  point keeps its source-only grade (R4-5). A bean name equal to a
  source type's FQCN joins through the direct-ID arm — the G8
  declared residual, not pinned by this cell (the harness cannot
  detect the collision; it has no source model).

Adapter grading cells. **Two channels (R3-1, revised R4-3):** the e2e
scenarios (`spring-binding-metadata/`) pin the DI FACT through the sidecar
(certainty + evidence attributes); the chain `composition` grades are
carried by PLAN-102's EXISTING query-level cells — C2 pins
`proven_by_composition` for DEFINITE wiring, C1 pins
`unique_candidate_wiring` for POSSIBLE wiring (no new query-level
cells; a same-shape twin would pin nothing):

- G1 demo shape WITH observed binding rows (context carries the
  `spring-bean-annotations` OBSERVED marker via the `springContext`
  families — F8: without it `uncertainMetadata` caps every cell at
  UNRESOLVED) → DI fact DEFINITE with `bindingSelected=true`,
  `bindingMetadataId`, `selectionReason` evidence attributes
  (`proven_by_composition` for the chain is C2's existing pin).
- G2 demo shape WITHOUT binding rows → DI fact POSSIBLE (the chain's
  `unique_candidate_wiring` is PLAN-102 C1's existing pin);
  G2 pins the fact through the full adapter pipeline.
- G3 binding row `selected:false` for the only candidate → UNRESOLVED
  no-match fact, status ABSTAINED, callee the unqualified
  `AccountRepository#<unresolved-bean>` (empirical spelling, measured
  at RED; F1: `applyBindingSelection` collapses all-deselected
  rows to empty, and the empty-matches path emits the no-match fact —
  a deselected row is AUTHORITATIVE evidence, not a failed upgrade).
- G3b binding row `selected:true, active:false` → UNRESOLVED (same arm).
- G4 binding row for a DIFFERENT candidate (wrong identity) → POSSIBLE
  (R7-2): the row's `candidateId` is JOINABLE TO NOTHING — the H22
  inert shape (bean name matching no source FQCN), so
  `matchingBindings`' candidate-join filter drops it
  and the injection point keeps its source-only grade. A joinable
  same-type candidate would grade DEFINITE for Y
  (`exactBindingSelection`), an off-type joinable one UNRESOLVED
  (no-match) — never POSSIBLE — and the envelope follows the same
  `resolvedBindings`-ONLY rule as G6/G7 (with X's candidates row
  present, `exactCandidateSelection` would fire DEFINITE on the
  surviving match).
- G5a two selected rows referencing two ACTIVE candidates → POSSIBLE
  both pre- and post-guard (`applyBindingSelection` keeps both matches,
  so no exact arm fires — a characterization cell, R2-2).
- G5b the guard's RED cell (R2-2, R3-5, R4-1, R7-1): row 1 selects
  candidate X (active, with an active candidates row); row 2 is
  `selected:true` AND row-`active:true` — it must count in
  `selectedRows` (size 2) for the guard to fire — and its `candidateId`
  must be JOINABLE to a source candidate: the binding-row
  candidate-join filter (`matchingBindings`' final `anyMatch`,
  `BoundedFrameworkModelMetadataMatching.java:50-53`) drops any row
  whose candidateId matches neither a source candidate id nor a
  candidates-row id that `candidateMetadataMatches` a source candidate —
  a truly metadata-only candidate would be dropped BEFORE
  `selectedRows` is computed, leaving size 1 and a permanent red cell.
  The fixture therefore uses a SOURCE same-type candidate Y whose
  candidates row is `active:false`: Y stays in
  `qualifiedTypeMatches` (so `eligibleCandidateCount == 2`), is
  filtered from `matches` by `candidateMetadataActive != FALSE`
  (so `matches == [X]`), and the pre-guard DEFINITE fires via
  `exactActiveSet` (`metadataCoversTypeMatches` +
  `metadataSelectsOnlyMatch` X-TRUE/Y-FALSE + empty
  `metadataOnlyCandidates`) — DEFINITE pre-guard, POSSIBLE post-guard.
  X's and Y's candidates rows carry their OWN `candidateType`s
  (R9-2: Y's is Y's distinct type, type-matching the injection via the
  contract arm; a shared parameter-type spelling on both rows
  type-matches BOTH candidates, collapses
  `matchingCandidateMetadata(X)` to size 2, fails
  `metadataCoversTypeMatches`, and born-greens the cell).
  Both arms also require `typeMatchCertain(X)`; the fixture keeps the
  parameter's textual identity equal to X's `candidateType` so
  `directTypeCompatibility` is TRUE (R8-1 — a re-shaped generic or
  divergent spelling would silently produce a born-green red cell).
  (An off-type source candidate joined directly by id also works,
  preserving the `exactCandidateSelection` arm.)
- G5c two AGREEING duplicate rows selecting the same candidate →
  DEFINITE pre-guard (`matches=[X]`, `exactCandidateSelection` fires —
  R3-7), POSSIBLE post-guard; the guard's second red cell.
  **Join channel (R5-1, R6-1):** the two rows select the SAME joinable
  candidate X — either X is the source candidate and both rows carry
  `candidateId` = X's `candidateId` (direct arm), or the envelope
  carries X's candidates row (metadata arm). In BOTH shapes the
  envelope must ALSO carry X's `candidates` row with `active: true` —
  `exactCandidateSelection` requires
  `matchingCandidateMetadata(X).size() == 1` with active TRUE
  (`BoundedFrameworkModel.java:552-566`), and neither `exactBindingSelection`
  (needs `selectedRows.size() == 1`) nor `exactActiveSet` (needs
  `metadataCoversTypeMatches`) can produce the pre-guard DEFINITE
  without it — so a direct-arm-only envelope is a born-green red cell;
  the direct/metadata choice governs only the binding rows'
  `candidateId` spelling (direct: X's source candidateId; metadata: the
  candidates-row id). `exactCandidateSelection` also requires
  `typeMatchCertain(X)` — the fixture keeps the parameter's textual
  identity equal to X's `candidateType` so `directTypeCompatibility`
  is TRUE (R8-1). G1's envelope likewise
  carries the repository bean's candidates row (harness spelling:
  `candidateId` = bean name joins only through the metadata arm —
  the source candidate's id is the interface FQCN, so a direct-arm
  row would need `candidateId` = the interface FQCN).
- G6 qualifier interaction: binding row carrying a qualifier that
  conflicts with the injection point's requested qualifiers → row
  dropped by `resolvedQualifiersCompatible` → POSSIBLE (F10.1).
  EMPIRICAL AMENDMENT (measured at RED): the requested qualifier ALSO
  filters the unqualified repository proxy candidate on the source
  side, so the fixture carries a `@Qualifier("primary")` implementor
  as the surviving source-only match — the pinned fact is the
  implementor's, at POSSIBLE.
  **Envelope is `resolvedBindings`-ONLY (R3-2):** with a `candidates`
  row for the surviving source candidate present,
  `exactCandidateSelection` would fire on the surviving single match
  and grade DEFINITE — the envelope must carry only the binding rows so
  the dropped row actually degrades the grade.
- G7 parameterIndex mismatch: row `parameterIndex=1` at a 2-arg
  constructor's index 0 → row dropped → POSSIBLE (F10.2; same
  `resolvedBindings`-only envelope rule as G6).
- G8 declared-residual policy cell (R9-1): a binding row whose
  `candidateId` equals a source type's FQCN that is NOT the bound bean
  (the `@Bean(name="com.x.AccountRepository")` alias shape) joins
  through the direct id arm and grades DEFINITE via
  `exactBindingSelection` — CONTRACT-CORRECT behavior, pinned as the
  expected grade. Per `spike/contracts/framework-binding-metadata.json`
  the bean name is a "Stable framework registration identity": a bean
  whose name equals a source type's FQCN CLAIMS that identity, and the
  adapter trusts the captured metadata. This is a DECLARED RESIDUAL
  (false-DEFINITE when a capture names a bean after a foreign type),
  not a defect the D3 guard closes — the guard's scope is contradictory
  selectedRows, not identity claims; the residual is recorded here and
  in RESOLUTION-258 as a follow-up policy candidate (identity-vs-type
  cross-check at the join).
- Declared harness abstentions (D2, tested at the harness level only):
  inherited-superclass injection points, `@Resource`/`@Inject`
  members, and non-singleton-scoped beans emit no rows
  (F10.3, F10.4, R3-3).

## TDD sequencing and gates

- **RED_258**: H1–H22 (harness, against the mini-container stubs) +
  the D3 guard's red cells G5b and G5c (grading DEFINITE pre-guard);
  G1, G3, G3b, G4, G6, G7, G8 pin existing ladder behavior and are
  characterization cells (they pass as soon as the carrier exists — G8
  pins the alias-identity DEFINITE the guard does not touch);
  G2 and G5a are likewise characterization.
- **GREEN_258**: harness file + fixture scenarios + the D3
  contradiction guard, minimal.
- **REFACTOR_258** if the harness grows past one cohesive emitter.
- **EVIDENCE_258**: run the Lightwell demo (scratch checkout, outside the
  tree) with the harness output merged into a scratch context that still
  carries the `spring-bean-annotations` OBSERVED marker (F8); verify the
  `SimpleJpaRepository#save` chains grade `proven_by_composition`;
  gates re-run; `docs/resolutions/RESOLUTION-258.md`.
- Gates after every item (binding): `make adapter-test` (zero failures),
  `make java-lint` (zero findings). Coverage floor 85% applies; the
  harness file lives in `tools/capture/` (outside the JaCoCo denominator
  by not being compiled by Maven — note this is a DIFFERENT mechanism
  than ManualAnalysisMain's pom exclude, F9), and the H-lane test
  compiles it into a scratch directory outside `target/` so the bundle
  denominator is provably unaffected.

## Out of scope

- Demo-repo `run-demo.sh` wiring (named follow-up, D4).
- VPE-side consumption (VPE #38 tracks it; the reachability output shape
  is unchanged by this work).
- Proxy-target capture (`proxyTargets` rows) beyond what falls out
  naturally — the demo chain needs none; the contract stays open.
- Quarkus capture.

## Confidence score

**0.97** after ten adversarial plan-review rounds (round 1: F1-F11;
round 2: R2-1..R2-8; round 3: R3-1..R3-7; round 4: R4-1..R4-6; round 5:
R5-1 plus three INFO notes; round 6: R6-1; round 7: R7-1..R7-3; round 8:
R8-1..R8-2; round 9: R9-1..R9-2; round 10: R10-1 (G8 added to the
characterization enumeration) plus one INFO re-wording — all
incorporated. Round 10 re-verified every load-bearing code trace —
G8's DEFINITE trace, G5b's type-discrimination conjunct (including
the second born-green path through `candidateMetadataActive(Y)` null),
G5c's candidates-row precondition, the carrier/loader mechanics, and
the ledger — and held clean apart from the enumeration gap.
Round 5's implementer-dry-run cleared the plan end-to-end: D3's
pin-channel paragraph agrees with the G-cell preamble, the harness
feature set is coherently one-file, the G1 sidecar sketch authoring
probes clean against the live grammar, and all three acceptance bullets
trace to named cells/steps. Round 3 PROBED AND CLEARED the
harness's Spring-mechanics claims against Spring Framework 5.3.31
source: constructor-arg and `@Autowired` dependency edges DO reach
`getDependenciesForBean`, so the F3 intersection rule is workable for
the demo shape. The D3 guard is verified sound and non-regressive
against every existing test that builds selected rows. High on the
consuming seam, the grading guard, and the acceptance-cell test design.
**EVIDENCE-step declared residuals (R4-6):** the scratch Lightwell
checkout is a network fetch at evidence time — the exact repo URL and
commit used are recorded in `RESOLUTION-258.md`; the demo build (and
harness compile) toolchain is named there too (the adapter's pinned
Temurin 17.0.21.1 gates lint only); and booting the full Spring context
initializes the DataSource/JPA subsystem — if the Lightwell demo needs
a live database rather than an embedded one, headless capture fails at
refresh, which the non-zero-exit contract is designed to surface (a
declared, expected failure mode, not a surprise).
Escalation to the VPE team is NOT required: the interface between the
repos (the frameworkBindingMetadata contract and the reachability
composition output) is fixed and unchanged; VPE #38 consumes the existing
output. If the EVIDENCE run surfaces a contract-level gap (a fact shape
the loader rejects), that is the escalation trigger.

## Capture rebuild postscript (#308, 2026-12-22)

The capture harness was REBUILT from the closed PR #315 tree as the six
stacked slices of #308 (sub-issues #371–#376; plans
`docs/plans/PLAN-371.md` … `PLAN-376.md`, resolution record
`docs/resolutions/RESOLUTION-308.md`). Contract status against this
plan's decisions:

- UNCHANGED: the envelope contract (D2) — the bare
  `{schemaVersion: "0.1.0", candidates, resolvedBindings}` output file,
  loader-primary key spellings, wrong-value wholesale rejection,
  output-file-only-on-success. S6's `h12EnvelopeRoundTripsThroughTheContextLoader`
  proves the rebuilt writer satisfies the adapter-side
  `AnalysisContextLoader` without adapter changes.
- MOVED: the harness now lives at `tools/capture/` (six Java-8,
  default-package, reflection-only files) instead of the #315 tree's
  single-file layout; the stub mini-container and lane machinery live
  under `src/test/resources/capture/stubs/` +
  `CaptureLaneSupport` (S1, #371).
- RECEIPTED DEVIATIONS from the #315 corpus (per slice plan, not
  re-litigated here): the real NullBean FQN, the non-creating
  cache-read product evidence (never `getBean`), merged-definition
  reads, the partial-observation guard's abstract exclusion and
  product-class producer keying, and the h89 singleton-cache-sentinel
  correction.
- RESIDUALS: every owner-tracked residual of the rebuild is gathered in
  RESOLUTION-308's consolidated ledger (#385–#391, #287, #297, #374).
