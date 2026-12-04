# E2E capability examples

Every scenario in the e2e lane is a self-contained documentation example of
what the analysis captures: the fixture sources show the Java input, and the
`expected-facts.json` sidecar shows exactly which `SemanticCallFacts` the
adapter emits for it — relationship, certainty, status, and evidence. Run the
whole suite with `make e2e-test` (CI job `ServiceLoader e2e`).

Scenario directories live under
`src/test/resources/e2e/<group>/<scenario>/`. The sidecar also records the
capability-matrix provenance (`spike/capability-matrix.json` case ID and its
JDT-era `expectedRelationship`) — where the adapter's emitted certainty
exceeds or diverges from the matrix expectation, the sidecar says so.

## Dispatch

| Scenario | Shows |
|---|---|
| [`dispatch/direct-call`](../src/test/resources/e2e/dispatch/direct-call) | direct call → `invokes` DEFINITE with SootUp CHA evidence |
| [`dispatch/interface-dispatch`](../src/test/resources/e2e/dispatch/interface-dispatch) | interface receiver → `interface_dispatch` POSSIBLE (dispatch set, not a unique target) |

## Late loading

| Scenario | Shows |
|---|---|
| [`late-loading/cdi-injection`](../src/test/resources/e2e/late-loading/cdi-injection) | `@Inject` constructor over a unique `@Named` bean → `dependency_injection` DEFINITE / `container_selected_candidate` when the Arc registry and an exact binding are supplied; the interface dispatch through the injected bean stays POSSIBLE |
| [`late-loading/reflection`](../src/test/resources/e2e/late-loading/reflection) | `Class.forName` → source-proven target `reflection` DEFINITE (the target's shape) alongside the graph-level `reflection` UNRESOLVED abstention (no unique dynamic target) — never a guess |
| [`service-loader/*`](../src/test/resources/e2e/service-loader) | ServiceLoader late loading: valid wildcard import, static-import owner resolution, and a same-package lookalike that must NOT be attributed (full-absence negative assertion) |

## Framework models

| Scenario | Shows |
|---|---|
| [`framework-models/framework-entrypoint`](../src/test/resources/e2e/framework-models/framework-entrypoint) | Quarkus `@Path` REST route → `framework_entrypoint` POSSIBLE |
| [`framework-models/callback-lambda`](../src/test/resources/e2e/framework-models/callback-lambda) | lambda callback: the direct edge is DEFINITE; across the invokedynamic boundary no callback edge exists at any certainty — a pinned, documented limit |
| [`framework-models/spring-mvc-entrypoint`](../src/test/resources/e2e/framework-models/spring-mvc-entrypoint) | Spring MVC `@GetMapping` route → `framework_entrypoint` POSSIBLE |
| [`framework-models/transfer-controller-to-service`](../src/test/resources/e2e/framework-models/transfer-controller-to-service) | controller → service transfer: direct edge DEFINITE, constructor injection POSSIBLE |
| [`framework-models/transaction-service-to-audit`](../src/test/resources/e2e/framework-models/transaction-service-to-audit) | `@Transactional` boundary → `proxy_dispatch` POSSIBLE with advisor evidence |
| [`framework-models/transaction-service-to-jpa`](../src/test/resources/e2e/framework-models/transaction-service-to-jpa) | Spring Data repository call → `delegated_implementation` DEFINITE (crudBacking ladder) + `generated_implementation` POSSIBLE |
| [`framework-models/spring-bean-callback`](../src/test/resources/e2e/framework-models/spring-bean-callback) | `@Bean` factory → `lifecycle_callback` POSSIBLE |
| [`framework-models/startup-callback`](../src/test/resources/e2e/framework-models/startup-callback) | `CommandLineRunner` → `lifecycle_callback` POSSIBLE |

Spring/CDI fixtures declare stub annotation types at canonical framework
FQNs (source-level only — no framework runtime is vendored).

## Dynamic behavior

| Scenario | Shows |
|---|---|
| [`dynamic/dynamic-proxy`](../src/test/resources/e2e/dynamic/dynamic-proxy) | `java.lang.reflect.Proxy` → `proxy_dispatch` UNRESOLVED/ABSTAINED (open-world policy; a never-DEFINITE guard pins the safe direction) |
| [`dynamic/generated-source-included`](../src/test/resources/e2e/dynamic/generated-source-included) | generated source root included → `generated_implementation` DEFINITE |
| [`dynamic/generated-source-excluded`](../src/test/resources/e2e/dynamic/generated-source-excluded) | same fixture without the generated root → no generated facts at all (paired leg; also proves paired legs never share a compile-cache entry) |

## Build profile / analysis scope

| Scenario | Shows |
|---|---|
| [`build-profile/production-scope`](../src/test/resources/e2e/build-profile/production-scope) | PRODUCTION-scope leg: graph edges with in-scope source attribution |
| [`build-profile/test-scope`](../src/test/resources/e2e/build-profile/test-scope) | TEST-scope leg: same edges, attribution moves to the test-scoped root |

`selectedProfile` is metadata-only; the fact-affecting lever is `analysisScope`
source-root filtering.

## Language scoping (JLS 6.5 / 6.3)

Ten scenarios in [`scoping/`](../src/test/resources/e2e/scoping) pin
name-resolution precedence and scope cells: wildcard imports never shadow
(JLS 6.4.1), single-type import beats same-package, same-compilation-unit and
inherited member types beat imports, local classes, local variables shadowing
fields, catch parameters scoped to the catch block only, lambda parameters
spanning the lambda body only, and lambda × switch interactions. Calls inside
lambda bodies emit as `callback` facts at POSSIBLE — the invokedynamic
boundary caps certainty, pinned as a positive fact plus negative assertions.

## Diagnostic blast radius

| Scenario | Shows |
|---|---|
| [`diagnostics/blast-radius`](../src/test/resources/e2e/diagnostics/blast-radius) | a services-directory entry that is a directory named like a binary class emits a scan-global `descriptor_read_error` and downgrades a CLEAN `service_loader` fact in another file to POSSIBLE — while a plain `invokes` fact in that file stays DEFINITE. A recorded scratch-probe control run (same fixture with the entry removed) verified the clean fact at DEFINITE/unique selection, isolating the diagnostic as the sole cause |

## Adding a scenario

1. Create `src/test/resources/e2e/<group>/<scenario>/src/main/java/...` with
   the fixture sources.
2. Add `expected-facts.json` pinning what the adapter emits (write it from
   the capability-matrix expectation, run, then pin the emitted certainty —
   record any divergence in `matrixProvenance`).
3. The runner discovers the directory automatically; the orphan check fails
   the lane if a directory lacks a sidecar or vice versa.
4. Run `make e2e-test`, then `make adapter-test` (bump the
   `SurefireTestCounter` literal in the Makefile to the new total) and
   `make java-lint`.
