# PLAN-267 — Registry-c: registration call-site rows (Quartz registrar + ServiceLoader generalized into rows; Router DSL added)

Issue #267, carved from #262's close-out (PR #263, RESOLUTION-262's
follow-up ledger; ledger entry 2: `registration-call-site-surfaces`).
Branch: `issue-267-registration-call-site-rows`, based on origin/main
`37fe0fe7` (verified: HEAD == origin/main after reset, 2026-12-14;
the worktree's stale pointer was 37 commits behind and was hard-reset).

## Session-mechanics receipt (Engram-first)

The Engram retrieval tools (`zvec_grep_search`/`zvec_grep_rg`) are NOT
available in this session: no engram tools in the Code Mode catalog
(search receipt), no `engram` CLI on PATH, no engram MCP server among
the session's MCP resources (`tools.opencode.list_mcp_resources`
receipt), and the shell hook rejects raw grep with the Engram-first
proof error. The proof demanded (>90% confidence they cannot satisfy
the need) is therefore established structurally: the tools do not
exist in this environment. Preflight used the dedicated read/grep
tools instead; every §0 fact below cites file:line in THIS tree.

## 0. Preflight facts (each verified in the tree, 2026-12-14)

- **The charter's pointer receipts verify.** Ledger entry 2
  (`registration-call-site-surfaces`) at EntrySurfaceCoverageLedger
  :64-78 (COVERED_LEGACY_SEAM, bounded-seam boundary sentence); entry
  7 (`quartz-job-entrypoints`) at :127-138 (the registry-b boundary:
  the arm-A/B inheritance gate and quartzFacts minting are #266's).
  PLAN-262 §1.0 :246-248 defers registry-b/c row schemas to their
  first rows — this issue is that landing for registry-c.
- **The Quartz registrar seam** (QuartzRegistrarSiteScanning, 253
  lines, read in full): QUALIFIED_REGISTRAR/SIMPLE_REGISTRAR/
  CLASS_LITERAL_ARGUMENT patterns; the @Bean + JobDetail-return +
  Spring-component site gate (:75-88); the simple arm's shadow guards
  (member type :106-108, local class in method body :109, inherited
  member :118-120, in-scope variable + anonymous/local-body scope
  :227-231, whitespace qualification dot :214-218); the masked-view
  body-end discipline (:189-198). All of this is RECEIVER-NAME
  RESOLUTION + argument binding — exactly the row's data (receiver
  `org.quartz.JobBuilder`, method `newJob`, first-arg class literal).
- **The Quartz downstream stays** (the #266 boundary):
  QuartzJobRegistrationScanning keeps the arm-A/B entry gate
  (:114-122 `implements org.quartz.Job` / `extendsQuartzJobBean`
  :130-179), the shape gates, `jobNameMatches` dialect matching
  (:232-244); BoundedFrameworkModelEntrypointFacts.quartzFacts
  :230-290 mints `framework_entrypoint` facts, metadata-gated
  POSSIBLE (spring-quartz-job-registrations; :238-240), invoked at
  :99.
- **The ServiceLoader discovery seam** is javac-bound:
  JavacServiceLoaderSiteResolver.sites:76 (WeakHashMap cache keyed on
  scanner, :68-69/:90-92); SiteScanner.visitMethodInvocation :262-296
  — owner-FQN check `java.util.ServiceLoader` + method `load`
  (:303-312), first-arg class literal at index 0 with the
  module-layer overload skipped (`classLiteralIndex != 0` :280-283),
  explicit-class-loader detection (:291-292), error-typed mirror
  decline (:321), anonymous nesting decline (:329-331), per-file error
  fail-closed (:146-168), global/unaddressable error fail-closed
  (:134-144), javac-unavailable fail-closed (:113-117).
- **The ServiceLoader DEFINITE ladder is downstream of discovery and
  stays untouched**: ServiceLoaderCallSiteReader.read:65-94 (the
  `callSiteBound()` hint at :89-93), ServiceLoaderDescriptorScanner
  .resolve:69-95 → isUnique:136-151 → certainty:153-158 (`unique ?
  DEFINITE : POSSIBLE`) — the per-channel ceiling that must NEVER be
  downgraded (attestation chains require DEFINITE roots). The
  scan-global diagnostic blast radius (withSourceDiagnostics :37-50)
  is the AGENTS "incomplete scans must be visible" rule in this lane.
- **The #160 entrypoint ceiling table** (BoundedFrameworkModel
  EntrypointFacts :28-60) already names the split this issue
  implements: "the adapter's existing DEFINITE-from-metadata precedents
  (… unique service-loader descriptors …) capture artifacts that ARE
  the invocation binding", while entrypoint families cap at POSSIBLE.
  spring-quartz-job-registrations is the :52-59 row — the transferring
  precedent for the Router row's metadata family.
- **RouterFunction has ZERO modeling today** (grep receipt: no
  production occurrence of RouterFunction/RouterFunctions outside the
  ledger's prose) — the FALSE_SILENCE surface the charter names.
- **SPIKE RECEIPT (run outside the tree, pinned Temurin 17.0.21.1,
  /private/var/.../opencode/spike267)**: a TreePathScanner over a
  fixture with stub `org.springframework.web.servlet.function`
  classes resolves, via `trees.getElement` on the MemberReferenceTree
  argument of `RouterFunctions.route(...)`:
  - receiver FQN `org.springframework.web.servlet.function
    .RouterFunctions` (the method-select element's enclosing type);
  - instance-qualified ref `handler::handle` → bound member
    `demo.DemoHandler#handle` (the QUALIFIER EXPRESSION does not
    matter to member identity — javac resolves the target method);
  - static ref `DemoHandler::staticHandle` → `demo.DemoHandler#
    staticHandle`;
  - a lambda argument is a distinct tree kind (JCLambda) — structurally
    distinguishable, decline-safe;
  - an UNBOUND instance-method ref (`DemoHandler::handle` against
    `T handle(ServerRequest)`) does NOT compile — javac fails it, so
    the shape cannot appear in valid analyzed code;
  - errors: 0 on the compiling fixture.
  This is the #197-lineage javac-bound member correlation, empirically
  proven for the Router DSL before any production line is written.

## 1. The boundaries (charter items, load-bearing)

1. **RETIREMENT BOUNDARY.** This issue retires the registrar-site
   DISCOVERY seams only: QuartzRegistrarSiteScanning's hardcoded
   receiver identity (constants + patterns) and the ServiceLoader
   SiteScanner's hardcoded `java.util.ServiceLoader`/`load` matching.
   It does NOT touch: the arm-A/B inheritance entry gate
   (QuartzJobRegistrationScanning.entryMethod/extendsQuartzJobBean),
   the quartzFacts minting, the jobNameMatches dialect matching
   (ledger entry 7 = #266's REGISTRY-B boundary, possibly in flight in
   a parallel session), or the provider-lane ladder
   (ServiceLoaderCallSiteReader / ServiceLoaderDescriptorScanner /
   ServiceLoaderProviderEligibility / descriptor machinery).
2. **PER-CHANNEL CEILING.** Rows minting `framework_entrypoint` facts
   are metadata-gated POSSIBLE (quartzFacts:238-240 precedent; the
   #160 entrypoint-ladder ceiling). The ServiceLoader row's
   provider-lane facts KEEP their existing ladder — the javac-bound
   uniqueness gate legitimately reaches DEFINITE
   (ServiceLoaderDescriptorScanner:157, isUnique:136-151); the row
   must preserve `callSiteBound()` and the plan NEVER downgrades it.
   Machine-checked per row (the pilot's consistency-test extension).
3. **NAME RESOLUTION.** The textual receiver arm follows the
   #264-boundary rules (qualified/import/namesake/wildcard — decline
   or trust-and-mark, never silent trust); the javac-bound arms'
   member correlation is the #197-lineage precedent. The trust matrix
   is derived PER BINDING MECHANISM, not from the annotation-identity
   template.
4. **MIGRATION DISCIPLINE.** The two existing seams stay until their
   rows land, then retire IN THIS CHANGE (within boundary 1).
5. **ROUTER DSL LANDS HERE** (the #266 hybrid-fit call): the
   DSL-REFERRED handler members (RouterFunctions.route call sites)
   are registry-c rows; RouterFunction BEAN implementations
   (`implements RouterFunction`) stay #266's SPI super-type rows. The
   dependency call is recorded in BOTH issues' terms: #266 entry keeps
   the bean-implementation shape; this issue's rows cover the DSL
   call-site shape.
6. **LEDGER ENTRY 2 FLIPS** from COVERED_LEGACY_SEAM to rows when the
   migration lands; the independent-inventory consistency tests move
   with it (§6).

## 2. The registry schema (production, src/main)

A NEW standalone registry class `RegistrationCallSiteRegistry` (the
pilot's LEDGER-HOME and schema-homes-with-first-rows rulings apply —
GREEN mints no empty classes; the registry carries its rows AND the
two mechanism adapters):

```java
/** One declarative registration call-site row (#267, registry-c). */
record RegistrationCallSiteRow(
    String receiverFqn,        // org.quartz.JobBuilder / java.util.ServiceLoader / org.springframework...RouterFunctions
    String method,             // newJob / load / route
    Mechanism mechanism,       // TEXTUAL_RECEIVER | JAVAC_BOUND
    ArgumentShape argument,    // FIRST_ARG_CLASS_LITERAL | HANDLER_METHOD_REFERENCE
    SiteGate siteGate,         // QUARTZ_REGISTRAR_BEAN | NONE | ROUTER_BEAN_RETURN (the enclosing-site admission gate)
    Channel channel,           // FRAMEWORK_ENTRYPOINT | PROVIDER_LANE
    SemanticCallFacts.Certainty ceiling,  // POSSIBLE (entrypoint channel) | DEFINITE (provider lane)
    String rationale) {}
```

Row identity = (receiverFqn, method) — one row per consumed receiver ×
method. The row carries NO binding logic: the two mechanism adapters
below consume rows; per-row rationale cites #267, the seam it retires,
and the precedent (the javadoc-rigor preservation rule). The channel
selects the FACT CHANNEL (§4) and is machine-checked against the
ceiling (§6).

## 3. The rows (schema lands with its first rows)

1. **Quartz registrar row** — receiver `org.quartz.JobBuilder`,
   method `newJob`, TEXTUAL_RECEIVER, FIRST_ARG_CLASS_LITERAL,
   SiteGate QUARTZ_REGISTRAR_BEAN, Channel FRAMEWORK_ENTRYPOINT,
   ceiling POSSIBLE. Retires QuartzRegistrarSiteScanning's hardcoded
   identity; behavior identical (§4.1).
2. **ServiceLoader row** — receiver `java.util.ServiceLoader`,
   method `load`, JAVAC_BOUND, FIRST_ARG_CLASS_LITERAL, SiteGate
   NONE, Channel PROVIDER_LANE, ceiling DEFINITE (the preserved
   ladder). Retires the SiteScanner's hardcoded matching; behavior
   identical (§4.2).
3. **Router DSL rows (TWO)** — receivers
   `org.springframework.web.servlet.function.RouterFunctions` and
   `org.springframework.web.reactive.function.server.RouterFunctions`,
   method `route`, JAVAC_BOUND, HANDLER_METHOD_REFERENCE,
   SiteGate ROUTER_BEAN_RETURN, Channel FRAMEWORK_ENTRYPOINT,
   ceiling POSSIBLE. NEW coverage (the FALSE_SILENCE surface).

Four rows total. `route` overloads are disambiguated by the resolved
executable: exactly-2 parameters with the second parameter's erasure
equal to the row's handler functional interface
(`…servlet.function.HandlerFunction` /
`…reactive.function.server.HandlerFunction`); the zero/one-arg
overloads and the Builder chain (`RouterFunctions.route().GET(…)
.build()`) are OUT (§7 residuals).

## 4. The mechanism adapters (one engine, two arms)

### 4.1 TEXTUAL_RECEIVER (the Quartz row; the generalized seam)

The QuartzRegistrarSiteScanning logic MOVES into the registry's
textual adapter, parameterized by row data (receiver simple name
derived from the FQN, canonical import check, the two patterns built
from receiverFqn/method, the class-literal argument shape) — the
guards (member/local/inherited/variable shadows, the
qualification-dot decline, the masked-view body containment,
typeInDeclaringScope) are generic receiver-name-resolution machinery
and move verbatim. The QUARTZ_REGISTRAR_BEAN site gate (spring
@Bean-annotation + JobDetail return + component gate) is dispatched
from the row's SiteGate value — quartz-scoped CONTENT, generic
dispatch (the pilot's migration discipline: rows are consulted, not
substituted; only one textual row exists today, and the adapter's
shape keeps a second textual row from forking a new scanner).
QuartzRegistrarSiteScanning is DELETED; QuartzJobRegistrationScanning
consults the registry's adapter (its only caller today — grep receipt:
`QuartzRegistrarSiteScanning.registrarSites` has exactly one
production caller, QuartzJobRegistrationScanning:48). Behavior
identical: the arbiter is E2eScenarioSuiteTest's directory-discovered
`src/test/resources/e2e/quartz-registrar/*` scenarios plus the
FrameworkEntrypointFactsTest Z-cells (:4529+), ZERO test edits.

### 4.2 JAVAC_BOUND (the ServiceLoader + Router rows; the generalized seam)

The resolver generalizes to a row-driven compile pass (ONE javac
invocation discovers ALL javac-bound rows' sites — the cache, the
options, the fail-closed diagnostics, the per-file error dropping all
move verbatim):

- The SiteScanner's visitMethodInvocation matches a row by
  (method identifier, owner FQN) instead of the hardcoded constants;
  the ServiceLoader branch keeps its EXACT argument logic (class
  literal at index 0, module-layer overload skip, explicit class
  loader detection, anonymous-nesting decline) — moved verbatim,
  keyed by ArgumentShape.FIRST_ARG_CLASS_LITERAL.
- The Router branch (ArgumentShape.HANDLER_METHOD_REFERENCE): resolve
  the invoked executable; require the 2-arg overload with the
  handler-interface second parameter (§3); the handler argument must
  be a MemberReferenceTree whose `trees.getElement` is an
  ExecutableElement METHOD with a resolvable enclosing TypeElement →
  bound member `ownerBinaryName#methodName` (spike receipt, §0);
  lambdas and null/error-typed elements DECLINE (no site).
  The ROUTER_BEAN_RETURN gate: the enclosing method's return-type
  erasure resolves to the row's RouterFunction FQN AND the enclosing
  method passes the canonical Spring @Bean annotation check
  (canonicalSpringAnnotation — the already-canonical #259-era seam)
  AND the declaring type passes the `springComponent` gate (the
  quartz gate structure, decline-safe direction — round-1 finding 5
  resolved: the gate mirrors QuartzRegistrarSiteScanning:75-88 in
  full, not just @Bean + return). PROBE CELL (the plan's flagged
  risk (a), now explicit): WebFlux.fn router configs canonically
  live in `@Configuration` classes — a generated cell verifies
  `springComponent` admits `@Configuration` BEFORE GREEN relies on
  it; if the probe shows @Configuration is NOT admitted, the gate
  drops the component axis for the router rows (recorded in the
  commit message) rather than over-declining the canonical idiom —
  the decision is empirical, made at RED, receipted. The gate keeps
  helper/test-file route() calls from minting entrypoint roots; an
  @Bean method in a plain non-configuration class that
  springComponent declines is over-declined by design (safe
  direction).
- Output: the resolver returns per-row site lists. The ServiceLoader
  row's output keeps the exact ServiceLoaderCallSite shape (its
  downstream readers are untouched — zero-edit boundary; verified:
  ServiceLoaderSourceCache depends only on the public `sites(scanner)`
  shape, :40-42); the Router rows' output is a new RouterRouteCallSite
  record (file, line, handlerMember, handlerFile-display identity,
  receiver row id).
- The class RENAME (`JavacServiceLoaderSiteResolver` →
  `JavacRegistrationCallSiteResolver`) is a REFACTOR_267 commit, NOT
  GREEN (round-1 review finding 1 + AGENTS: REFACTOR commits never
  mix into GREEN). The rename forces test-file repoints that the
  plan SANCTIONS BY NAME: `JavacServiceLoaderSiteResolverTest.java`
  (the whole class references the name and its
  `sourcePath`/`hasUnaddressableError` statics — :33, :58, :76, :94,
  :114, :189-190, :292, :344) and `ServiceLoaderCallSiteSourceTest
  .java:111`; assertions are untouched, only the type name moves.
  Its two production callers (ServiceLoaderSourceCache:40,
  ServiceLoaderDescriptorScanner:38-40) repoint at the same commit;
  the sites/errors/failure API keeps its shapes so the provider
  lane's fail-closed diagnostics are byte-identical.

### 4.3 The fact channels (per row, named)

- **Quartz row** — unchanged channel: QuartzJobRegistrationScanning →
  quartzFacts → `framework_entrypoint` (metadata-gated POSSIBLE).
  NO minting change; only the discovery consults the registry.
- **ServiceLoader row** — unchanged channel: the provider lane
  (ServiceLoaderCallSiteReader → descriptor resolution → the
  uniqueness-gated certainty ladder). NO ladder change.
- **Router rows** — NEW minting: `routerFacts` in
  BoundedFrameworkModelEntrypointFacts (framework gate SPRING_BOOT,
  invoked in entrypointFacts beside quartzFacts): fact kind
  `framework_entrypoint`, mechanism `router_dsl`, metadata family
  `spring-router-function-registrations` (a new row in the #160
  ceiling table javadoc — POSSIBLE, the entrypoint-ladder ceiling),
  caller "Spring WebFlux/WebMvc.fn RouterFunctions registration";
  evidence: one `router_registration_call_site` (file, spelling,
  line, attributes) + one `handler_method` evidence anchored on the
  handler's own file when selected; certainty metadataAvailable ?
  POSSIBLE : UNRESOLVED (the quartzFacts ladder, :238-240 verbatim);
  limitation sentence naming the residual (bean conditions, route
  composition, builder DSL out of model).

## 5. The trust matrix (per binding mechanism — generated + bespoke)

**TEXTUAL_RECEIVER (Quartz row):** the receiver-name-resolution
matrix, from the #264-boundary rules. Existing coverage already pins:
cross-file registrar positive (Z1), arm-B contract (Z3), arm-B-wins +
#execute absence pin (Z13), nested static job binary name (Z10),
sibling-method decoy body containment (Z23b), job-gate lookalikes
(Z5/Z6) — the Z-cells live in FrameworkEntrypointFactsTest (:4529+)
and the e2e suite is the directory-discovered
`src/test/resources/e2e/quartz-registrar/*` scenarios under
E2eScenarioSuiteTest. The plan AUDITS this inventory against the
FULL JLS 6.4.1/6.5 matrix and adds generated cells (per row × axis,
@TestFactory over the row's data, the pilot's harness discipline):
1. qualified receiver admit;
2. simple + canonical explicit import admit;
3. simple + NO import decline;
4. simple + NON-CANONICAL single-type import
   (`import demo.JobBuilder;`) decline (round-1 finding 3: a distinct
   cell from axis 3 — today it declines via the
   `contains(QUARTZ_JOB_BUILDER)` import check, :54-56; pinned as a
   matrix cell, not left to a happens-to);
5. simple + ON-DEMAND import decline (the explicit-imports family
   residual, #264 boundary — decline, never silent trust; a textual
   receiver has no javac mirror authority);
6. SAME-CU TOP-LEVEL namesake + canonical import (round-1 finding 3:
   a JLS 7.5.1 compile-time conflict — uncompilable source; the guard
   `memberTypeShadowsImportFor` deliberately skips top-level
   declarations, TextLayer12:138-158, so today's simple arm ADMITS —
   an ADMIT-direction fabrication from uncompilable code; RED probes
   it, GREEN folds the guard or pins it as a residual with an issue
   link per the decline-direction rule);
7. member/local/inherited namesake declines (existing guard behavior,
   newly generated as matrix cells);
8. the JLS 6.5 VARIABLE FAMILY in full (round-1 finding 2): the guard
   `hasVisibleValueNamed` (SourceMetadataScannerReflectionLayer03:
   97-103) covers parameter/local/field ONLY — catch parameters
   (span the catch block only), lambda parameters (span the lambda
   body only), for-each variables (span the for statement), and
   try-with-resources variables (span the try block) are NOT seen;
   a `catch (… JobBuilder …)` or lambda parameter named JobBuilder
   in scope at the call is not declined today — the call would not
   compile (a variable cannot carry a static invocation), so the
   shape is an ADMIT-direction fabrication from uncompilable code;
   one generated cell per variable form, scope-correct per JLS 6.3
   (in-scope-at-call vs out-of-scope control shapes); RED probes,
   GREEN folds the guard extension or pins residuals with issue
   links;
9. whitespace-qualified decline;
10. receiver-tail lookalike (`MyJobBuilder`, `πJobBuilder`) decline.
RED discipline: the generated cells that today's seam already
satisfies pass at RED (they pin the migration is
behavior-identical); any cell that FAILS at RED is a seam gap the
plan folds before GREEN or pins as a residual with an issue link
(the RED run is the empirical probe; every fold/residual decision
is receipted in the commit message).

**JAVAC_BOUND, FIRST_ARG_CLASS_LITERAL (ServiceLoader row):** javac
is the binding authority — the annotation-JLS axes are MOOT; the
mechanism axes are: owner-FQN lookalike decline (a same-package
`demo.ServiceLoader` binds the lookalike, not java.util — the
owner-FQN check declines); module-layer overload skip; explicit
class-loader overload; error-typed literal decline; javac-unavailable
fail-closed; per-file error fail-closed (the scan-global diagnostic
blast radius — AGENTS). The existing provider-lane suite is the green
arbiter (ZERO edits); the generated cells assert row-driven behavior
equality against the seam's outputs on the same fixtures.

**JAVAC_BOUND, HANDLER_METHOD_REFERENCE (Router rows):** canonical
admit (servlet + reactive fixtures, fact emitted, callee
`demo.Handler#method`, POSSIBLE under observed metadata; UNRESOLVED
without); lookalike RouterFunctions decline (owner FQN); lambda
handler decline — PINNED residual; unresolvable/error-typed handler
ref decline; missing spring-web classpath → fail-closed with the
per-file/global diagnostics (never silent); @Bean/return-type gate
negative cells (a helper method's route() call mints nothing);
ceiling machine-check cell (emitted router facts never exceed
POSSIBLE on the no-metadata fixture — the pilot's
emittedFactsNeverExceedTheirRowsCeiling shape).

Pairwise: gate × handler-kind (method-ref vs lambda), receiver
variant (servlet vs reactive) × admit, gate × component-ness
(@Configuration vs plain class vs non-component helper), overload ×
handler position.

**Green-arbiter set (all lanes):** the quartz migration's behavior
identity and the provider lane's preserved ladder must hold in the
default execution, the large-archive execution, AND the sootup
execution (ServiceLoaderSafetyLifetimeTest is @Tag("sootup") and
exercises the provider lane end-to-end under the fixed 6 GB heap;
the sootup execution carries the JaCoCo agent, so the new Router
discovery code is coverage-measured there — AGENTS #206 lane
convention). A green `make adapter-test` spans all three report
directories.

## 6. The ledger flip (Track 2 moves with the rows)

- Ledger entry 2: status COVERED_LEGACY_SEAM → **COVERED_ROWS** (a
  NEW residual-status vocabulary value; the consistency test's status
  list is extended — a SANCTIONED edit of EntrySurfaceCoverage
  LedgerTest, recorded here); rationale rewritten: the four rows carry
  quartz-registrar/ServiceLoader/Router-DSL coverage; the remaining
  residuals are enumerated (§7) with issue links; the #266 boundary
  sentence (RouterFunction BEAN rows stay registry-b) is explicit.
- The consistency test gains the registry-c independent row inventory
  (channel/receiver/method identities, the pilot's
  registryRowsMatchTheIndependentRowInventory shape) and the
  per-channel ceiling machine-check (FRAMEWORK_ENTRYPOINT rows
  declare POSSIBLE; the PROVIDER_LANE row declares DEFINITE).
- `docs/entry-surface-coverage.md` re-renders entry 2 and adds the
  router-dsl surface to the covered side.
- The independent required-surface inventory (ledgerCoversThe
  IndependentRequiredSurfaceInventory) keeps
  `registration-call-site-surfaces` — the surface stays DECLARED, its
  status flips.

## 7. Boundary / residual ledger (decline-direction unless noted; never fixed in-PR)

- **On-demand-import receiver** (textual arm): `import org.quartz.*;`
  + simple `JobBuilder` declines — the explicit-imports family
  residual, #264 boundary; no lane-only wildcard arm (the no-forking
  rationale, PLAN-262 §3 verbatim).
- **Router lambda handlers**: `route(GET("/x"), req -> …)` binds an
  inline lambda — no member identity; DECLINE (false-silence
  direction, pinned cell). A follow-up may model lambda bodies as
  anonymous members — out of charter.
- **Router Builder DSL**: `RouterFunctions.route().GET("/x",
  handler::m).build()` and `nest`/`path` composition chains are NOT
  discovered (only the direct 2-arg route overload); the inner
  handler refs inside composition ARE missed — declared miss, pinned
  cell, false-silence direction.
- **Router bean-implementation surface**: `implements RouterFunction`
  beans are #266's SPI super-type rows (the dependency call, §1.5).
- **Unresolvable classpath**: javac-bound rows decline sites whose
  receiver/handler is error-typed; the per-file/global diagnostics
  keep the miss VISIBLE (the fail-closed receipt, §4.2); when
  spring-web is absent from the classpath the Router surface is
  silent BY DECLARATION here (a boundary sentence in the coverage
  doc + the router limitation sentence).
- **The general registration-call-site surface**: arbitrary receiver
  × method bindings beyond the four rows (Kafka Streams builder,
  `RequestMappingHandlerMapping` registration, etc.) remain declared
  NOT covered inside entry 2's rationale — the rows are the coverage,
  the entry is the enumeration.
- **Quartz/ServiceLoader behavior identity**: any Z-scenario or
  provider-lane red at GREEN is a migration defect, not a residual.

## 8. TDD protocol and gates

- **PLAN_267_01**: this plan (documentation-only commit).
- **Plan review loop**: fresh adversarial subagents (CodeRabbit
  style), fact-grounded, loop to zero addressable findings and
  confidence >90% or escalate to the owner.
- **RED_267_01**: the generated matrix + the Router cells + the
  row-declared specs in test code; ZERO production edits. Router
  cells RED (no facts mint today); quartz/SL generated cells are
  behavior-identity pins (pass today; a failure = a seam gap to fold
  BEFORE GREEN, receipted). RED receipt in the commit message.
- **GREEN_267_01**: `RegistrationCallSiteRegistry` (rows +
  adapters), the quartz seam retirement (QuartzRegistrarSiteScanning
  deleted; QuartzJobRegistrationScanning consults the adapter), the
  javac resolver generalization (row-driven matching, NO rename —
  the rename is REFACTOR below), the Router discovery +
  `routerFacts` minting, the ledger flip + doc + consistency-test
  extension (sanctioned edits only: the status vocabulary, the new
  inventory cells, and the two test-file repoints named in §4.2),
  the e2e spring-webfn fixture harness
  (stub org.springframework.{servlet,reactive} functional interfaces
  — the springQuartzContext precedent; assertions pin certainty,
  relationship, caller, evidence kinds — never snapshots).
  Gates after (heavy-slot protocol — wait helper FIRST, claim within
  2 minutes, lane foreground for its whole lifetime): `make
  adapter-test` (zero failures, ALL THREE executions green —
  default, large-archive, sootup, §5's arbiter set), `make java-lint`
  (zero findings, digest-pinned Temurin 17; PMD headroom on the new
  classes and every grown class — BoundedFrameworkModelEntrypointFacts
  and the resolver are GodClass watchpoints; PMD FALLBACK for the new
  registry pre-declared: if GodClass/CouplingBetweenObjects forces a
  split, the row record + enums stay in RegistrationCallSiteRegistry
  and the two mechanism adapters become sibling classes
  (RegistrationCallSiteTextualScanning — the absorbed quartz seam —
  and the resolver's row-driven scanner already is one); the
  placement decision is made once, at lint time, and documented in
  the commit message per AGENTS), checked against the baseline.
- **REFACTOR_267_01**: the behavior-identical rename
  JavacServiceLoaderSiteResolver → JavacRegistrationCallSiteResolver
  under green tests, with the SANCTIONED test-file repoints
  (JavacServiceLoaderSiteResolverTest, ServiceLoaderCallSiteSourceTest
  :111 — name moves only, assertions untouched).
- **REVIEW**: fresh adversarial implementation review (full-tree
  sweeps: every sibling site of the retired constants, prose-claim
  audit, fixture pins-nothing audit); loop to IMPL-SOUND >90% or
  escalate.
- **EVIDENCE_267**: `make adapter-coverage` (85% floor) receipt;
  RESOLUTION-267.md; commit the resolution record.
- Push, PR, `@coderabbitai full review`, disposition findings with
  receipts; PR watch via wait.start; NOT merging without the owner's
  word.

## 9. Confidence

**0.86 post-round-1.** Round 1 (fresh adversarial reviewer,
fact-grounded): verdict NEEDS-WORK 0.82 — every §0 receipt verified;
three MAJOR plan defects folded: the rename's unsanctioned test-file
edits (now a REFACTOR_267_01 commit with the two test files
sanctioned by name), the missing JLS 6.5 variable-family +
same-CU-top-level-namesake + non-canonical-import matrix cells (now
§5 axes 4/6/8), and the invented "SCENARIOS_166B" arbiter name
(corrected to the e2e quartz-registrar/* scenarios + the
FrameworkEntrypointFactsTest Z-cells). The minor folds: the sootup
lane named in the arbiter set, the ROUTER_BEAN_RETURN component-axis
ruling with its @Configuration probe cell, and the PMD fallback
pre-declared. Open design judgments remaining for the loop:
(a) the Router gate conjunction (probe cell decides at RED);
(b) the reactive-variant row landing now vs residual;
(c) the COVERED_ROWS vocabulary extension vs reusing an existing
status;
(d) the textual adapter absorbing the quartz site gate's CONTENT
(one textual row today — is the dispatch shape the right
generalization, or over-structuring for n=1?).
(e) is RESOLVED (rename = REFACTOR commit, round-1 ruling).
Escalate to the owner if any ruling materially changes scope.
