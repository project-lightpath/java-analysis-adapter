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
javac -cp <app-classes:app-runtime-classpath> -d <out> SpringBindingMetadataCapture.java
java  -cp <out>:<app-classes:app-runtime-classpath> SpringBindingMetadataCapture \
      <app-main-class> --output=<bindings.json> [--spring.args=...]
```

The harness boots the application via `org.springframework.boot.SpringApplication#run`
(reflectively, `web-application-type=none`, `server.port=0` passed as
default properties so no port is taken), waits for context refresh, walks
the live `ConfigurableListableBeanFactory`, and writes the
`frameworkBindingMetadata` envelope JSON. It never touches adapter classes.

### D2 — What the harness observes (and what it refuses)

- **Candidates.** For every bean definition whose bean class (or factory
  method return type, resolved reflectively) is declared under the
  application's own packages (the harness takes `--app-packages=` — for
  Lightwell, `com.redhat.lightwell`): emit a `candidates` row with
  `id` = bean name, `candidateType` = the observed bean class FQCN (for
  Spring Data repository beans: the repository INTERFACE FQCN, read from
  the observed bean's implemented interfaces that are declared in the app
  packages — the proxy class itself is framework-generated and never a
  source candidate), `kind` (`component` / `producer` /
  `repository`), `active: true` (the container instantiated it — that IS
  the observation), `primary` from the bean definition, `profiles` /
  `qualifiers` when the definition carries them.
- **Resolved bindings.** For every app bean, reflect the bean class's
  injection points (the single constructor, or the `@Autowired`-annotated
  constructor/field/setter — member names read reflectively;
  constructors are spelled `<init>`). For each injection point, resolve
  the bound bean via Spring's own recorded dependency edges
  (`getDependenciesForBean`, cross-checked with
  `getBeanNamesForType(parameterType)`; where several candidates match a
  type, the recorded dependent-bean edge is the selection evidence).
  Emit one `resolvedBindings` row per (owner, member, parameter):
  `injectionOwner` = owner FQCN (source `.`-spelling via `Class.getName`),
  `injectionMember` = `<init>` or field/setter name, `injectionType` =
  erased parameter type FQCN, `parameterIndex`, `candidateId` = the bound
  bean's candidates-row id, `selected: true`, `active: true`,
  `selectionReason: "runtime-observed container binding"`.
- **Abstention.** Where the harness cannot observe a single bound bean
  (no recorded edge, ambiguous type match, `ObjectProvider`/`Provider`
  shapes, collection/array/map injection), it emits NO row for that
  injection point — an absent row keeps the adapter's existing POSSIBLE
  grade (fail-open is forbidden by the issue; absence is the abstention).
- **No synthesis.** The harness emits only what the live container
  reports. It never derives a binding the container did not create, never
  invents inactive rows, and exits non-zero (with a message on stderr)
  if the context fails to refresh — a failed capture must never produce
  a partial file that looks complete.

### D3 — Adapter-side change: only tests (grading is already correct)

No production grading change. The ladder already satisfies the issue's
"grades DEFINITE only when that metadata selects one candidate." This PR
proves it on the demo shape:

- New e2e-style fixture test (E2eFixtureSupport context grammar) on the
  Lightwell-shaped chain: DI fact `AccountService#<init>(AccountRepository)`
  with `candidateCount=1` + a selected+active `resolvedBindings` row for
  the repository proxy candidate → the DI fact grades DEFINITE and the
  `SimpleJpaRepository#save` chain grades `proven_by_composition`;
  the same context WITHOUT the binding row grades `unique_candidate_wiring`
  (pinning both acceptance cells).
- Harness unit tests: the emitter's join-relevant spelling decisions
  (owner/member/type spelling, repository-interface identity, `<init>`,
  erased generics, abstention cells) tested by compiling the harness in a
  test lane against minimal Spring-shaped stub classes (the same
  stub-at-canonical-FQN doctrine the e2e fixtures use — no Spring
  dependency enters the pom).

### D4 — Demo wiring is a demo-repo change (out of scope here, named)

The `run-demo.sh` step that captures and merges `frameworkBindingMetadata`
into `context.json` belongs to project-lightpath/java-analysis-adapter-demo
(separate repo, PLAN-102 precedent). This PR's EVIDENCE step runs the demo
locally with the harness merged in a scratch context to demonstrate the
acceptance; the demo-repo PR is a named follow-up.

## Test matrix (equivalence classes)

New `SpringBindingMetadataCaptureTest` (harness emitter, stub-backed):

- H1 boot+dump happy path: one service bean with single-constructor
  repository injection → one candidates row (repository kind, interface
  FQCN identity), one selected+active binding row with `<init>`,
  parameterIndex 0, selectionReason present.
- H2 component bean: candidates row `kind=component`, id=bean name,
  candidateType=class FQCN.
- H3 producer (@Bean) bean: `kind=producer`, declaringType +
  producerMethod recorded.
- H4 field injection: member = field name, parameterIndex null.
- H5 setter injection: member = method name.
- H6 ambiguous multi-candidate type: no binding row (abstention).
- H7 `ObjectProvider`/`Provider` parameter: no binding row.
- H8 collection/array/map injection: no binding row.
- H9 generics: parameter `CrudRepository<Account,Long>` erased to
  `CrudRepository`.
- H10 context refresh failure: non-zero exit, no output file.
- H11 boundary probes (AGENTS boundary rule): empty app-packages match,
  single-char names, bean name that equals a package prefix of another
  bean, default-package classes.
- H12 output envelope passes the context loader: the harness's JSON loads
  through `AnalysisContextLoader` into `bindingCandidates` /
  `resolvedBindings` with the expected identities (the round-trip cell).

Adapter grading cells (new e2e fixture scenario, e.g. `spring-binding-metadata/`):

- G1 demo shape WITH observed binding rows → DI fact DEFINITE
  (`container_selected_candidate`), chain `proven_by_composition`.
- G2 demo shape WITHOUT binding rows → DI fact POSSIBLE, chain
  `unique_candidate_wiring` (already pinned by PLAN-102 C1 at the query
  level; G2 pins it through the full adapter pipeline).
- G3 binding row present but `selected:false` → POSSIBLE (no upgrade
  from a present-but-unselected row).
- G4 binding row for a DIFFERENT candidate (wrong identity) → POSSIBLE.
- G5 two selected rows for one injection point → POSSIBLE (the ladder's
  `exactBindingSelection` requires exactly one).

## TDD sequencing and gates

- **RED_258**: H1–H12 + G1, G3–G5 failing (G2 may already pass — that is
  a characterization cell, allowed).
- **GREEN_258**: harness file + fixture scenarios, minimal.
- **REFACTOR_258** if the harness grows past one cohesive emitter.
- **EVIDENCE_258**: run the Lightwell demo (scratch checkout, outside the
  tree) with the harness output merged into a scratch context; verify the
  `SimpleJpaRepository#save` chains grade `proven_by_composition`;
  gates re-run; `docs/resolutions/RESOLUTION-258.md`.
- Gates after every item (binding): `make adapter-test` (zero failures),
  `make java-lint` (zero findings). Coverage floor 85% applies; the
  harness file lives in `tools/capture/` (outside the JaCoCo denominator,
  like ManualAnalysisMain), its logic measured only through the test lane
  that compiles it — stated so the floor is not silently eroded.

## Out of scope

- Demo-repo `run-demo.sh` wiring (named follow-up, D4).
- VPE-side consumption (VPE #38 tracks it; the reachability output shape
  is unchanged by this work).
- Proxy-target capture (`proxyTargets` rows) beyond what falls out
  naturally — the demo chain needs none; the contract stays open.
- Quarkus capture.

## Confidence score

**0.90** — high on the consuming seam (preflight verified the ladder,
the join grammar, and the repository-candidate identity against source),
high on the two-grade acceptance being testable in-repo, medium on the
harness's runtime-boot mechanics for the real Lightwell app (evidence-step
risk, not gate risk: the app boots a web server; `web-application-type=none`
is the standard headless boot, but a profile-gated bean or runner could
block refresh — the harness must exit non-zero rather than emit partial
metadata, and the EVIDENCE step surfaces any such blocker before merge).
Escalation to the VPE team is NOT required: the interface between the
repos (the frameworkBindingMetadata contract and the reachability
composition output) is fixed and unchanged; VPE #38 consumes the existing
output. If the EVIDENCE run surfaces a contract-level gap (a fact shape
the loader rejects), that is the escalation trigger.
