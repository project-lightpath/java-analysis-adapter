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
  **Reactive leg (round-2 finding F5, same discipline — probed, not
  assumed)**: the same scanner over stub
  `org.springframework.web.reactive.function.server` classes
  (RouterFunctions/RequestPredicates/HandlerFunction/ServerRequest/
  RouterFunction with a functional method) resolves: receiver FQN
  `…reactive.function.server.RouterFunctions`; the resolved
  executable reports exactly-2 parameters; `types.erasure` of the
  second parameter prints
  `org.springframework.web.reactive.function.server.HandlerFunction`
  (the §3 overload check's real-API basis is the ROUND-2 JAVADOC
  VERIFICATION — neither variant exposes a 1-arg route overload —
  NOT the stub, round-4 finding); instance-qualified
  `handler::handle` → bound member `demo.ReactiveHandler#handle`;
  the handler owner's SOURCE POSITION is retrievable via
  `trees.getPath(element)` (the provenance probe the §4.2 decline
  rule keys on — a class-file-origin element has no source path);
  errors: 0.
  This is the #197-lineage javac-bound member correlation, empirically
  proven for BOTH Router DSL variants before any production line is
  written.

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
GREEN mints no empty classes; the registry carries its rows AND
the TEXTUAL mechanism adapter — the javac-bound adapter stays in
the EXISTING resolver class through GREEN and is renamed only at
REFACTOR, so the two resolver test files keep compiling at GREEN):

```java
/** One declarative registration call-site row (#267, registry-c). */
record RegistrationCallSiteRow(
    String receiverFqn,        // org.quartz.JobBuilder / java.util.ServiceLoader / org.springframework...RouterFunctions
    String method,             // newJob / load / route
    Mechanism mechanism,       // TEXTUAL_RECEIVER | JAVAC_BOUND
    ArgumentShape argument,    // FIRST_ARG_CLASS_LITERAL | HANDLER_METHOD_REFERENCE
    SiteGate siteGate,         // QUARTZ_REGISTRAR_BEAN | NONE | ROUTER_BEAN_RETURN (the enclosing-site admission gate)
    String handlerInterfaceFqn,// ROUTER rows: the handler functional interface the overload's 2nd param must erase to; NULL otherwise
    String gateReturnFqn,      // ROUTER_BEAN_RETURN rows: the RouterFunction FQN the enclosing method's return type must erase to; NULL otherwise
    Channel channel,           // FRAMEWORK_ENTRYPOINT | PROVIDER_LANE
    SemanticCallFacts.Certainty ceiling,  // POSSIBLE (entrypoint channel) | DEFINITE (provider lane)
    String rationale) {}
```

The two NULLABLE payload fields (round-2 finding F1: §3's overload
disambiguation and §4.2's gate consume per-row FQNs the round-1
record had no home for) are validated in the compact constructor
against the enums: a HANDLER_METHOD_REFERENCE row REQUIRES
handlerInterfaceFqn, a SiteGate.ROUTER_BEAN_RETURN row REQUIRES
gateReturnFqn, and every other combination REQUIRES both null — a
malformed row fails at construction, never silently at scan time.
The quartz row puts null in both; the ServiceLoader row likewise;
the two Router rows carry their variant's HandlerFunction and
RouterFunction FQNs (the variant-specific payload IS the reactive
row's data).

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
  keyed by ArgumentShape.FIRST_ARG_CLASS_LITERAL. N=1 DISCLOSURE
  (round-3 finding R3-3 — the §4.1 javac-arm analog): the
  module-layer overload skip and the explicit-classloader
  classification are facts about java.util.ServiceLoader.load's
  OVERLOAD SET, not about "first argument is a class literal"
  generically — they ride the shared shape as SL-row behavior,
  acceptable at n=1 and documented here; a second
  FIRST_ARG_CLASS_LITERAL row must re-derive its overload flags
  (or they move into row data at that point), never inherit them
  silently.
- The Router branch (ArgumentShape.HANDLER_METHOD_REFERENCE): resolve
  the invoked executable; require exactly-2 parameters with the
  second parameter's `types.erasure` equal to the row's
  handlerInterfaceFqn (spike receipt, §0 — the erased binary name
  prints as the interface FQN; the real servlet and reactive
  RouterFunctions expose exactly `route()` (Builder) and the 2-arg
  `route(RequestPredicate, HandlerFunction<T>)`, so the 2-param check
  is not vacuous); the handler argument must
  be a MemberReferenceTree whose `trees.getElement` is an
  ExecutableElement METHOD with a resolvable enclosing TypeElement →
  bound member `ownerBinaryName#methodName` (spike receipt, §0);
  lambdas and null/error-typed elements DECLINE (no site).
  HANDLER PROVENANCE RULE (round-2 finding F3): the handler's
  enclosing TypeElement must resolve to a compiled SOURCE unit among
  the scanner's selected files — a class-file/jar-origin element or
  an unselected source file yields no source anchor, so the SITE
  DECLINES (the safe direction; the resolver compiles selected
  sources against `dependencyClasspath + applicationClasses`,
  JavacServiceLoaderSiteResolver:216-221, so a handler CAN legally
  resolve from the classpath — the decline keeps the evidence anchor
  defined). Declined-by-provenance sites are residual-annotated in
  §7, not silent.
  The ROUTER_BEAN_RETURN gate runs INSIDE the javac pass via element
  mirrors (round-4 finding F4-R4 — the engine is named; the
  text-seam helpers canonicalSpringAnnotation/springComponent are the
  QUARTZ gate's machinery and stay there): from the site's TreePath,
  the enclosing executable's Element gives (a) the return type, whose
  `types.erasure` must equal the row's gateReturnFqn, (b) the
  annotation mirrors, which must include
  `org.springframework.context.annotation.Bean` — an FQN mirror match
  is canonical identity BY CONSTRUCTION (the #197 javac-bound
  lineage; no textual name resolution), and (c) the enclosing type
  element's annotation mirrors for the Spring component family
  (@Component/@Configuration/@Bean-bearing @Configuration — the
  probe cell below decides the exact set). PROBE CELL (the plan's
  flagged risk (a), now explicit): WebFlux.fn router configs
  canonically live in `@Configuration` classes — a generated cell
  verifies the component-family mirror check admits `@Configuration`
  BEFORE GREEN relies on it; if the probe shows it is NOT admitted,
  the gate drops the component axis for the router rows (recorded in
  the commit message) rather than over-declining the canonical
  idiom — the decision is empirical, made at RED, receipted. The
  gate keeps helper/test-file route() calls from minting entrypoint
  roots; an @Bean method in a plain non-configuration class the
  component family declines is over-declined by design (safe
  direction). The fixtures' stub classpath must therefore carry the
  spring-context annotation types (the springQuartzContext stub
  precedent).
- Output: the resolver returns per-row site lists. The ServiceLoader
  row's output keeps the exact ServiceLoaderCallSite shape (its
  downstream readers are untouched — zero-edit boundary; verified:
  ServiceLoaderSourceCache depends only on the public `sites(scanner)`
  shape, :40-42); the Router rows' output is a new RouterRouteCallSite
  record (file, line, handlerMember, handlerSourceFile, receiver row
  id).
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
  caller "Spring WebFlux/WebMvc.fn RouterFunctions registration".
  FACT IDENTITY AND GROUPING (round-2 finding F2 — the quartz
  analog, decided here): ONE FACT PER HANDLER MEMBER per scan (NOT
  per route site): N `router_registration_call_site` evidences
  grouped per file — the first carrying the fact attributes — plus
  ONE `handler_method` evidence anchored on the handler's own
  source file (the provenance rule, §4.2, guarantees it is a
  selected file). Two `route()` sites binding the SAME handler
  member contribute two call-site evidences to the ONE fact (the
  quartzFacts per-file grouping shape, :242-265); a servlet-row and
  a reactive-row site binding the same member are two site
  evidences on the same fact (same callee; the attributes name the
  row's receiver). Fact id = the `entrypointFactId` shape
  (:339-354) over the handler entry — framework, kind
  `framework_entrypoint`, mechanism `router_dsl`, the handler's
  declaringType, the handler file's display path, the handler
  method's signature and start-position digest — so regeneration is
  stable and the e2e sidecar matching works. certainty
  metadataAvailable ? POSSIBLE : UNRESOLVED (the quartzFacts
  ladder, :238-240 verbatim); limitation sentence naming the
  residual (bean conditions, route composition, builder DSL out of
  model).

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
4b. SAME-PACKAGE type declared in ANOTHER compilation unit
   (round-2 finding F7a — JLS 6.4.1: ranks above an on-demand import,
   below a single-type import; the adversarial shape: the caller's own
   package contains a `JobBuilder` in an unselected CU, no import at
   all — the simple name binds the same-package type, NOT
   `org.quartz.JobBuilder`, so the site must DECLINE; today it does
   via the import-required check, :54-56 — pinned as an explicit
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
All generated cells pin behavior AT THE ANALYZE LEVEL (round-2
finding F8 — end-to-end through the adapter pipeline, the pilot's
Generated*SurfaceMatrixTest precedent; never against the retiring
seam's own outputs, which are deleted at GREEN).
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
arbiter (ZERO edits); the generated cells pin the row-driven
behavior AT THE ANALYZE LEVEL (round-2 finding F8: end-to-end through
the adapter pipeline — the pilot's GeneratedRouteClassSurfaceMatrixTest
:62-73 `quarkusRoutes(temp, root)` precedent — NEVER against the
seam's own outputs, which are deleted at GREEN; a cell that must call
the retiring seam is an unsanctioned existing-test edit smuggled in
through cell design).

**JAVAC_BOUND, HANDLER_METHOD_REFERENCE (Router rows):** canonical
admit (servlet + reactive fixtures, fact emitted, callee
`demo.Handler#method`, POSSIBLE under observed metadata; UNRESOLVED
without); lookalike RouterFunctions decline (owner FQN); lambda
handler decline — PINNED residual; unresolvable/error-typed handler
ref decline; classpath-origin handler decline — PINNED (round-3
finding R3-4: a fixture whose handler lives only in
applicationClasses/classpath mints nothing; the §4.2 provenance rule
gets its pinning cell); missing spring-web classpath → fail-closed
with the per-file/global diagnostics (never silent) — RECEPTED as
FOLDED into adjacent cells (round-4 verification: cell 8's per-file
javac error drives the same errors.containsKey drop at the resolver,
and the shared fail-closed diagnostics lane is pinned by the SL cells
unresolvableImportProducesAGlobalSourceDiagnostic and
classpathEntryErrorIsDiagnosedOnTheReferencingSource; a literal
no-stubs cell would duplicate cell 8's mechanism); @Bean/
return-type gate negative cells (a helper method's route() call
mints nothing; the 7b wrong-return-type cell); ceiling machine-check
cell (emitted router facts never exceed POSSIBLE on the no-metadata
fixture — the pilot's emittedFactsNeverExceedTheirRowsCeiling shape).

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

**Parallelism and budget (the pilot's round-3 finding 8 discipline,
restated — round-4 finding):** a single @TestFactory's dynamic tests
serialize, so the generated cells SPLIT across ONE TEST CLASS PER
HARNESS — three classes (quartz-textual, ServiceLoader, Router —
the mechanism arms, not the four rows) — so junit-platform's
class-level parallelism parallelizes the load. Estimated inventory:
~40-60 analyze-level cells (textual axes 1-10 + 4b with axis 8's
four variable forms × in/out-of-scope shapes; ~7 SL mechanism axes;
~8 Router cell kinds × 2 rows + 6 pairwise), each an in-JVM compile
with the javac-bound rows paying the full javac pass — plausibly
comparable to the pilot's ~116. If the RED run shows the lane budget
exploding, the per-row axes may batch into one dynamic test per
row × axis GROUP (still generated, still named per row × axis) — a
measured, documented fold, never a scope cut.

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
  anonymous members — out of charter; the follow-up ISSUE is filed
  at RED and referenced here (round-3 finding R3-5).
- **Router Builder DSL** (round-2 finding F6 — corrected): the
  BUILDER-STYLE forms are NOT discovered: `RouterFunctions.route()
  .GET("/x", handler::m).build()`, `Builder.route(...)`, and
  `RouterFunction.andRoute(...)` (owner `RouterFunction`, method ≠
  `route`). A DIRECT 2-arg `RouterFunctions.route(pred, handler::m)`
  nested inside `nest(...)`/`andOther(...)` composition IS the 2-arg
  static overload and IS discovered (owner FQN, method, argument
  shape, and the enclosing @Bean gate all pass) — the composition
  wrappers bind no handler themselves and need no rule. The pinned
  negative cell asserts the Builder forms ONLY; a pinned cell
  asserting composition-wrapped direct routes decline would FAIL
  against the plan's own discovery. The follow-up ISSUE is filed at
  RED and referenced here.
- **Classpath-origin handlers** (round-2 finding F3): a route site
  whose handler member resolves against a class-file element (jar or
  applicationClasses, not a selected source unit) DECLINES — no
  source anchor exists for the `handler_method` evidence. False-
  silence direction, residual-annotated here with its pinned cell
  (§5, R3-4); the follow-up shape is a class-file evidence anchor,
  out of charter; the follow-up ISSUE is filed at RED and referenced
  here.
- **The FLPATH-5124 inherited-member residual family flows into the
  quartz row** (round-2 finding F7b — the weakness-disposition
  enumeration, AGENTS): the simple receiver arm's
  `inheritedMemberTypeShadowsImportIncludingSelf` guard
  (QuartzRegistrarSiteScanning:118-120, moving verbatim) inherits the
  recorded residual scope — multi-level inheritance chains,
  implements clauses and superinterfaces after the first listed
  extends name, nested-type-qualified superclass references, and
  superclasses outside the selected file set are NOT followed —
  ADMIT-direction, issue link FLPATH-5124 (the #246-B boundary the
  guard documents); each manifestation is enumerated here, not just
  the flagged instance.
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
- **The annotation-identity family's top-level-namesake gap** (implementation
  review round 2, the sibling-sweep residue): the canonical-import arm of
  `canonicalAnnotationOccurrences` (TextLayer12:56-84) admits a same-CU
  top-level namesake + canonical import — the same JLS 7.5.1 fabrication
  class the axis-6 fold declines for quartz and Quarkus.run. Consumers:
  ArcVetoScanning:88-92 and AnnotationSurfaceRegistry:315-323. OUT of this
  issue's registry-c charter (annotation-identity is the #262 pilot's
  family); follow-up issue #281 carries the guard-fold decision with the
  per-consumer cells and the regression sweep over the pilot's
  header-scope/sibling-namesake pins.
- **The inherited site-key normalization asymmetry** (round-4 residue,
  carried verbatim): the resolver's sites-map keys are
  `Path.of(uri).normalize()` while the error filter keys are
  `toAbsolutePath().normalize()` — the drop relies on scanner file
  paths being absolute (true in every lane); pre-#267 code inherited
  unchanged, the new safeRouter filter copies the same pattern, and
  the router provenance check is internally consistent
  (both sides absolute-normalized). Inert; re-examine if a
  relative-root lane ever lands.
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
  BEFORE GREEN, receipted). The e2e spring-webfn scenario AND its
  three harness touchpoints land HERE, not at GREEN (round-3 finding
  R3-1: a new e2e scenario asserting router facts is a failing test
  at RED — legal and red-first; landing it at GREEN would be
  test-after-the-fix, and it cannot even load at RED without the
  KNOWN_CONTEXT_KINDS extension, E2eScenarioSidecar:104-106). The
  RED sanctioned-edit set is therefore: the
  `E2eScenarioSidecar.KNOWN_CONTEXT_KINDS` extension (:41-44), the
  context switch in E2eScenarioSuiteTest (:92-119), the new
  E2eFixtureSupport context method (spring-webfn, declaring only
  `spring-router-function-registrations` — the springQuartzContext
  precedent :520-524), the new spring-webfn scenario fixtures +
  sidecars, the generated matrix classes, and the new
  EntrySurfaceCoverageLedgerTest entry-2 STATUS-ASSERTION cell only
  (a string-literal comparison referencing the EXISTING
  EntrySurfaceCoverageLedger, red until the GREEN flip; the
  COVERED_ROWS VOCABULARY EXTENSION lands at GREEN ONLY — round-6
  finding: it is an edit to the EXISTING well-formedness cell
  (EntrySurfaceCoverageLedgerTest:65-66), required exactly when
  production entry 2 flips, and RED's "new cells only" set cannot
  house an existing-cell edit; the registry-c row-inventory and
  per-channel ceiling machine-check cells likewise reference
  production classes that do not exist at RED and LAND AT GREEN per
  the pilot's own precedent,
  EntrySurfaceCoverageLedgerTest:26-27 / PLAN-262:846-850 — round-4
  finding F4-R4). RED CELL DISCIPLINE (round-3 finding R3-2 —
  the residual path made explicit): a DECLINE-asserting cell that
  fails at RED on an ADMIT-direction shape takes ONE of exactly two
  receipted paths — (fold) the guard is extended and the cell goes
  red→green with its decline assertion intact, or (residual) the
  cell's expected value FLIPS TO THE ADMIT at RED (documenting the
  fabrication window, passing from RED onward, cross-referencing its
  §7 entry and follow-up issue) — an assertion edited mid-loop
  outside this rule is an unsanctioned test edit. GATE at RED
  (round-4 finding, AGENTS "gates after every item"): `make
  java-lint` (zero findings; adapter-test is impossible at RED by
  design — the RED cells assert against seams that GREEN deletes).
  RED receipt in the commit message.
- **GREEN_267_01**: `RegistrationCallSiteRegistry` (rows + the
  TEXTUAL adapter — round-7 finding: the javac-bound adapter is the
  EXISTING resolver class generalized in place, renamed only at
  REFACTOR, so both resolver test files keep compiling at GREEN), the
  quartz seam retirement (QuartzRegistrarSiteScanning
  deleted; QuartzJobRegistrationScanning consults the adapter), the
  javac resolver generalization (row-driven matching, NO rename —
  the rename is REFACTOR below), the Router discovery +
  `routerFacts` minting, the ledger flip + doc + consistency-test
  extension (sanctioned edits only: the status vocabulary, the
  registry-c row-inventory and per-channel ceiling machine-check
  cells — GREEN-only per the RED partition, F4-R4 —
  the e2e harness touchpoints moved to RED per R3-1, and the
  rename's test-file repoints live in REFACTOR below, NOT here —
  round-5 finding F1: GREEN keeps the old class name, so repointing
  at GREEN would not compile),
  the e2e spring-webfn fixtures'
  stub org.springframework.{servlet,reactive} functional interfaces
  ride the RED harness (springQuartzContext precedent; assertions
  pin certainty, relationship, caller, evidence kinds — never
  snapshots).
  Gates after (heavy-slot protocol — wait helper FIRST, claim within
  2 minutes, lane foreground for its whole lifetime): `make
  adapter-test` (zero failures, ALL THREE executions green —
  default, large-archive, sootup, §5's arbiter set), `make java-lint`
  (zero findings, digest-pinned Temurin 17; PMD headroom on the new
  classes and every grown class — BoundedFrameworkModelEntrypointFacts
  and the resolver are GodClass watchpoints; PMD FALLBACK for the new
  registry pre-declared: if GodClass/CouplingBetweenObjects forces a
  split, the row record + enums stay in RegistrationCallSiteRegistry
  and the textual adapter becomes a sibling class
  (RegistrationCallSiteTextualScanning — the absorbed quartz seam;
  the javac arm already lives in the resolver's own class and its
  row-driven inner SiteScanner, so it is outside this fallback); the
  placement decision is made once, at lint time, and documented in
  the commit message per AGENTS), checked against the baseline.
- **REFACTOR_267_01**: the behavior-identical rename
  JavacServiceLoaderSiteResolver → JavacRegistrationCallSiteResolver
  under green tests, with the SANCTIONED test-file repoints
  (JavacServiceLoaderSiteResolverTest, ServiceLoaderCallSiteSourceTest
  :111, and the RED-committed GeneratedServiceLoaderMatrixTest —
  which references the resolver by name and repoints with them;
  assertions untouched, name moves only).
  GATES after (round-5 finding F2 — AGENTS "gates after every item";
  the rename can trigger PMD findings that would otherwise surface
  only at PR time): `make adapter-test` (zero failures, all three
  executions) + `make java-lint` (zero findings).
- **REVIEW**: fresh adversarial implementation review (full-tree
  sweeps: every sibling site of the retired constants, prose-claim
  audit, fixture pins-nothing audit); loop to IMPL-SOUND >90% or
  escalate. REVIEW-fold sanctions (round 1): FrameworkEntrypointFactsTest
  gains two Quarkus-runner sibling-site cells (the top-level-namesake
  and lambda-parameter guards shared from the quartz folds — the
  implementation-review round-1 MAJOR; assertions mirror the M4/M5
  shape, no existing cell touched); GeneratedRouterDslMatrixTest's
  lookalike cell strengthened (the real route signature) and the
  7b wrong-return-type gate cell added.
- **EVIDENCE_267**: `make adapter-coverage` (85% floor) receipt;
  RESOLUTION-267.md; commit the resolution record.
- Push, PR, `@coderabbitai full review`, disposition findings with
  receipts; PR watch via wait.start; NOT merging without the owner's
  word.

## 9. Confidence

**CODE-RABBIT ROUND 1 FOLD SECTION — see §10 below (PR #282 review).**

**0.96 post-round-7.** Seven adversarial rounds, all findings folded:
round 1 NEEDS-WORK 0.82 (rename/test sanctions, JLS 6.5 variable
family, the real arbiter name); round 2 NEEDS-WORK 0.88 (schema
payload fields, routerFacts identity/grouping, the provenance
decline rule, e2e harness sanctions, the reactive spike RUN, the
composition residual fix, matrix cells, analyze-level pinning);
round 3 NEEDS-WORK 0.78 (e2e scenario moved to RED, the
residual-vs-fold cell path, the n=1 overload-flag disclosure, the
provenance pinning cell, follow-up-issue commitments); round 4
NEEDS-WORK 0.86 (the ledger-cell RED/GREEN partition, the Router
gate's engine named, the §0 provenance label, the parallelism/
budget discipline, the RED lint gate); round 5 NEEDS-WORK 0.88 (the
rename repoints removed from GREEN's list; the REFACTOR gates
named); round 6 NEEDS-WORK 0.82 (the COVERED_ROWS vocabulary
extension assigned to GREEN only); round 7 NEEDS-WORK 0.88 with ONE
contradiction fold landed here: §2/§8-GREEN corrected to "rows +
the TEXTUAL adapter" — the javac-bound adapter is the EXISTING
resolver class generalized in place, renamed only at REFACTOR (the
"both adapters in the registry" reading broke the compile coherence
round-5 F1 established); the PMD-fallback parenthetical aligned.
Round 7 otherwise verified clean: the round-6 fold, the §8
partition (every touch exactly once, compile-coherent), the §9/git
match, and the load-bearing §0/§5 facts. One probe-decided residue
stands (the stereotype.Component stub surface, self-correcting at
RED). The remaining unknowns are RED-stage empirical probes, not
plan defects. Escalate to the owner if any RED probe materially
changes scope.

## 10. The CodeRabbit PR-#282 review folds (round 1, reviewed head a1b801ac)

The review landed 2026-12-16T00:07Z: 5 MAJOR + 6 MINOR, every one
triaged VALID against the tree (the Engram-unavailable structural
proof stands, §0-receipt). The folds, consolidated:

**PRODUCTION FIXES (the five MAJORs):**

- **CR-M1 (TextualScanning:215 — StackOverflowError in the
  lambda-parameter guard).** The nested-quantifier regex recurses on
  long ordinary argument lists (CodeRabbit's probe: 5000 comma args
  to `sink(...)` overflows). FIX: replace the regex with a
  STACK-BOUNDED iterative scan — find each `(...)` followed by `->`
  token-wise (a bounded substring from the paren to the NEXT `->` or
  a length cap), split the parameter list on commas, trim, and
  compare tokens against the simple name. A long ordinary call is
  then merely skipped (ordinary calls never end with `)` followed by
  `->`), never a crash; a probe cell pins the 5000-arg shape.
- **CR-M2 (Resolver:590 — static-imported `route` drops the
  handler).** `import static ...RouterFunctions.route;` +
  `route(pred, handler::m)` is an IDENTIFIER select — the
  MemberSelectTree gate skips it. FIX: accept IdentifierTree selects
  for the Router rows (resolve the element; the bound-owner FQN and
  overload checks still decline lookalikes); the ServiceLoader
  syntax gate stays unchanged (behavior identity). Cell: a
  static-import admit.
- **CR-M3 (Resolver:521 — overloaded handlers collapse).** Two
  bound overloads of `handle` (servlet + reactive ServerRequest in
  one class) mint the same `binaryName#handle` string — one fact,
  one handler_method evidence. FIX: the site carries the BOUND
  SIGNATURE (the erased parameter types, `;`-joined — javac's
  descriptor shape); the fact grouping key and the fact-id digest
  include it; the DISPLAY callee stays `binaryName#name` (consumer
  contract unchanged). Cells: two overloads → two facts; two routes
  to the SAME overload → one fact.
- **CR-M4 (Resolver:415 — unresolved handler signatures mint).** A
  handler declaring `static Missing handle(...)` resolves as
  ExecutableElement METHOD; the clean-config filter never sees the
  error (it is in the HANDLER's file). FIX: reject handlers whose
  return type or any parameter type is TypeKind.ERROR before
  creating the site (the SL class-literal arm's error-decline
  precedent, :321). Cells: a two-file fixture — Missing-return
  declines, ServerResponse-return admits.
- **CR-M5 (Resolver:136 / routerFacts — router errors drop facts
  WITHOUT a diagnostic; the AGENTS incomplete-scan-visibility
  violation).** A javac error in a router config file drops its
  sites silently — and routerFacts cannot tell a FAILED compile
  from a clean no-sites scan. FIX (the design): the resolver's
  routerSites accessor gains a diagnostic surface mirroring
  `withSourceDiagnostics`: rejected router files and compile-wide
  router failures become SCAN-GLOBAL diagnostics through the same
  channel (`AdapterScanDiagnostics` — the SL lane's
  `isUnique`-requires-empty blast radius is the DOCUMENTED,
  CHARTERED semantics: one diagnostic downgrades the whole scan,
  AGENTS "state this blast radius"); routerFacts distinguishes the
  failed scan (a present-empty marker) from the clean scan. Cells:
  an erroring router config emits NO fact AND a visible diagnostic;
  a clean no-router scan emits neither.

**FIXTURE/PIN FIXES (the six MINORs):**

- **CR-m1 (QuartzMatrix:426):** the tail-lookalike fixture gains the
  canonical `import org.quartz.JobBuilder;` (so the simple-receiver
  boundary check actually runs) and the πJobBuilder Unicode case
  (PLAN-267 §5 axis 10 named it; the fixture omitted it).
- **CR-m2 (QuartzMatrix:282):** scope-boundary controls — a
  method-parameter namesake cell, a field namesake cell, and an
  out-of-scope control beside each whole-body decline (the lambda
  cell pins the known superset decline to #277 explicitly).
- **CR-m3 (SLMatrix:115):** adapter-level assertions added beside
  the resolver-level ones (the F8 analyze-level rule — the six cells
  keep their unit pins, and the lane gains analyze-level pins
  including the matched pair: DEFINITE with callSiteBound for a
  default-loader call, POSSIBLE for the same provider with an
  explicit loader — the provider-lane ladder exercised end-to-end).
- **CR-m4 (RouterMatrix:205):** the classpath-origin fixture uses
  `handler::handle` on the LibHandler field (a VALID bound
  reference — `LibHandler::handle` was an unbound ref the
  HandlerFunction arity cannot satisfy, so the cell passed on a
  compile error, not the provenance rule); the config must compile
  clean before the decline is asserted.
- **CR-m5 (RouterMatrix:195):** each decline cell asserts absence
  of THE HANDLER IT REFERENCES (Missing / LibHandler), not only
  DemoHandler — an incorrect LibHandler fact must fail the cell.
- **CR-m6 (FrameworkMainMethodScanning:586 — the anonymous-body
  regression):** the shared `sameFileTopLevelNamesake` helper must
  EXCLUDE anonymous-body-contained declarations (the
  namesakeEnclosingOwner anonymousTypes precedent — the k162 CR
  repro was THIS defect class, previously fixed for the member
  guard and re-introduced by the new shared guard at the
  Quarkus.run site). FIX: the helper skips declarations inside
  anonymous ranges; k162's assertion is STRENGTHENED (a sanctioned
  existing-test edit — this fold) to pin the `quarkus-main-runner`
  modelRule, not just the fact count. The quartz arm's axis-6 cell
  stays declining (a genuine top-level conflict).

**Protocol:** TDD — the pin cells land red-first where the behavior
changes (CR-M2/M4 admit-shapes, CR-M3's two-fact shape,
CR-M5's diagnostic), the fixes land GREEN, gates after every item;
the plan-review loop then the implementation-review loop to >90%
or escalate; push; INLINE REPLIES to each CodeRabbit comment with
the actions (NO comment resolution without the owner's
authorization).

### 10.1 The plan-review round-1 folds (the four named gaps)

- **CR-M5 design details (a)–(c), closed:** (a) the new router
  diagnostic sub-producer gates on `framework == SPRING_BOOT`
  (the routerFacts gate, BoundedFrameworkModelEntrypointFacts:337) —
  router-file errors never mint diagnostics under QUARKUS where
  the Router rows cannot fire; (b) the resolver gains a NEW
  accessor `routerDiagnostics(scanner)` (or an extended record
  field) exposing the DROPPED-set — the pre-filter difference
  between the raw collector sites and `safeRouter`, PLUS the
  handler-file error entries (the CR-M4 visibility dependency: a
  handler-file javac error that declines a site must be visible);
  the per-file diagnostic path flows through
  `AdapterScanDiagnostics` (the `ProviderFactNormalizer`
  merge-point precedent, :68-72) via a sub-producer computed
  beside `scanDiagnostics` in `JavaAnalysisAdapter.enrich` (:189-190
  — same shared scanner, same WeakHashMap compile, ONE pass);
  (c) DEDUP decision: when SL edges exist and `withSourceDiagnostics`
  ALSO emits for the same error file, the SL lane keeps its
  diagnostic and the router channel SKIPS the duplicate (the
  router channel's purpose is the NO-SL-edge case; a duplicate
  evidence entry carries no new information) — receipted in the
  cell set (a paired cell with an SL edge present asserts the
  single diagnostic).
- **CR-M1 tokens pinned:** the iterative scan compares STRICT
  whole-token equality (`JobBuilder b` in a record-deconstruction
  arrow ≠ `JobBuilder` — the switch-arrow shape declines to stay
  declined, not newly matched); the bounded scan length is a
  NAMED bounded approximation (an over-long lambda list may
  under-match — the safe direction, AGENTS boundary-condition
  discipline), receipted in the helper javadoc.
- **CR-m6 third caller covered:** the wildcard trust-and-mark arm
  (`AnnotationSurfaceWildcard:154-187`, the #283 extraction) is
  the shared helper's THIRD caller — it gains a probe cell pinning
  the anonymous-body exclusion there (a wildcard-bound value with
  an anon-contained top-level namesake still trusts-and-marks),
  completing the sibling-sweep (the #281 follow-up's scope note
  records the canonical-import arm as a separate defect).
- **CR-M3 tie-break:** `RouterSiteCollector.sites()`'s
  deterministic sort includes the bound signature after
  handlerMember (two same-line overloads order deterministically).
- **AGENTS commit-message requirement:** the GREEN commit message
  of this fold STATES the new diagnostic's scan-global blast
  radius verbatim (one router diagnostic downgrades every SL edge
  in the scan to POSSIBLE — the `isUnique` empty-diagnostics
  conjunct; AGENTS: "State this blast radius in the commit message
  when adding a diagnostic").

### 10.2 The plan-review round-2 folds

- **CR-M1 safety direction CORRECTED (round-2 finding — the round-1
  wording inverted it):** the lambda guard is a SHADOW DETECTOR
  (TRUE ⇒ decline), so a cap-hit UNDER-MATCH is the ADMIT/fabrication
  direction, never "safe". The implementation therefore makes a
  scan-length cap-hit DECLINE (fail-closed, consistent with the
  guard's superset discipline): an over-long `(...)` run that the
  bounded scan cannot decide is treated as a namesake present and
  the whole-body simple arm declines. The helper javadoc states
  this fail-closed cap; a probe cell pins it (an over-long ordinary
  call must NOT decline — ordinary calls never end `)` then `->`,
  so they exit the scan early; only a genuinely over-long LAMBDA
  parameter list can hit the cap, and that shape declines).
- **The SL-duplicate skip's mechanism named (round-2 residue):**
  the skip condition is computable synchronously at the
  sub-producer's position — `ProviderFactNormalizer:60-64`
  (`hasServiceLoaderEdges`) checks the materialized graph BEFORE
  any edge resolves; a router dropped file is by definition in
  `errors`, so "SL edges exist ∧ errors non-empty ⇒ the SL lane
  covers every error file" (the `withSourceDiagnostics:37-50`
  precedent) is deterministic.
- **The dedup rule covers the compile-wide failure entry too
  (round-2 residue):** `withSourceDiagnostics` also emits the
  `Failure` diagnostic (path "selected-sources",
  ServiceLoaderDescriptorScanner:45-46); when SL edges exist, the
  router channel skips BOTH the per-file entries and the
  compile-wide failure entry (one shared rule); when no SL edge
  exists, the router channel is the sole bearer of both.

## 11. The CodeRabbit round-2 follow-up folds (PR #282, reviewed head 53732dac)

CodeRabbit re-reviewed the fold replies: 2 threads RESOLVED (the
static-import fix and the bound-signature fix), 6 carried actionable
follow-ups (4 "not marking as addressed yet", 2 new observations) —
all triaged VALID against the tree:

- **CR2-1 (the classpath-origin cell, DSL matrix):** the precompile
  covers LibHandler + ServerRequest but the cell never verifies
  RouteConfig itself compiles clean — a config compile error would
  make the absence assertion pass on the error-drop, not the
  provenance rule. FIX: the cell precompiles RouteConfig (with the
  stub tree on its sourcepath) and asserts the compile is clean
  BEFORE asserting the provenance decline.
- **CR2-2 (the long ordinary call with a TRAILING LAMBDA argument):**
  `sink(null, ..., null, (x) -> x)` — the outer probe pairs the
  call's `(` with the LAMBDA's `)` (the first close), the arrow
  check passes, and the >4096 span cap DECLINES a legitimate
  registration. FIX: the scan tracks PAREN DEPTH from each open to
  its MATCHING close (a linear counter, still stack-bounded); only a
  matching-close followed by `->` is a lambda parameter list (the
  cap applies, fail-closed); a matching close NOT followed by an
  arrow is an ordinary call — the scan advances INSIDE it so nested
  lambdas still probe, and the over-long ordinary call never
  declines. Probe cells: the 1000-null trailing-lambda shape ADMITS.
- **CR2-3 (the SL-edge output gap + the parse-error gap):**
  (a) when SL edges exist, the resolver errors reach the SL fact
  evidence (withSourceDiagnostics) but NOT the output
  `SemanticCallFacts.diagnostics()` — the one-shared-rule skip left
  the OUTPUT channel bare. FIX: the enrich-level diagnostics list
  always carries the resolver's router-relevant errors (the skip is
  refined: the SL lane's isUnique dedup stays governed by the
  withSourceDiagnostics lane, but the OUTPUT diagnostics carry the
  router files either way — the adapter merges them into the
  diagnostics list unconditionally, and the SL-edge skip now governs
  only the RESOLVER-side emission to avoid the FACT-evidence
  duplicate, with a cell asserting the output diagnostics in BOTH
  arms). (b) a config error that prevents route() from reaching
  site collection (a parse error before the call) leaves the file
  out of routerDropped — FIXED by keying the dropped set on the
  error files that carry a route() textual marker OR collected
  sites OR handler declines (the marker scan is the fail-safe arm;
  a parse-error config with a route() call still visible in the
  masked source is caught).
- **CR2-4 (Mono<Missing> — the nested unresolved signature):** the
  top-level TypeKind of a generic return wrapping an error
  (Mono<Missing>) is DECLARED, not ERROR — signatureUnresolved must
  RECURSE into type arguments, array components, and wildcard
  bounds. FIX: a recursive error-type walk over the return type and
  every parameter type. Cells: a handler declaring
  `Mono<Missing> handle(...)` declines (the stub tree gains a
  minimal Mono type).
- **CR2-5 (the scope controls):** (a) the different-method lambda
  control uses a QUALIFIED receiver — it bypasses the simple-arm
  lambda guard entirely; FIX: `JobBuilder.newJob(...)` (simple,
  canonical import present). (b) no out-of-scope controls for
  local/catch/for-each/resource variables; FIX: paired out-of-scope
  control cells (the composite scope walk is scope-aware — a catch
  parameter in a DIFFERENT method, a resource in a helper, do not
  decline). (c) cell 8b2's call sits OUTSIDE the lambda body — it
  pins the same-method whole-body over-decline; RELABELED (8b pins
  the in-scope shape; 8b2's comment now states the whole-body
  superset it actually exercises).
- **CR2-6 (the πJobBuilder static form):** `new
  πJobBuilder().newJob(...)` puts `()` between JobBuilder and
  .newJob — the receiver pattern cannot match; FIX: the static
  `πJobBuilder.newJob(MyJob.class)` spelling with the class file
  named `πJobBuilder.java`, so the identifier boundary is genuinely
  exercised.

**Protocol:** the same fold discipline — plan review loop, red-first
cells where behavior changes, the implementation review loop, gates
after every item, push, INLINE REPLIES (no resolution without the
owner's authorization).

### 11.1 The CR2 plan-review round-1 folds

- **CR2-3(a) MADE COHERENT (the round-1 MAJOR — the two-consumer
  split):** the enrich-level diagnostics list feeds BOTH the output
  (`SemanticCallFacts.diagnostics()`) AND the SL `Scan` merge
  (`ProviderFactNormalizer:68-72`, `withAdditionalDiagnostics`) — so
  "merge unconditionally into the one list" would double-carry the
  error into the SL fact evidence in the SL-edge arm. The DESIGN:
  (1) the enrich-level list ALWAYS carries the router-relevant
  errors (the OUTPUT consumer — the CR2-3(a) gap closes); (2) the
  `ProviderFactNormalizer` merge DEDUPS against the SL lane's own
  `withSourceDiagnostics` emissions (the canonical (code,path)
  collapse at the facts boundary — the #237 one-per-root precedent;
  a diagnostic the SL lane already emitted is skipped at the merge,
  so the fact evidence carries it ONCE); (3) the skip rule is
  REMOVED from `AdapterScanDiagnostics.routerDiagnostics` (the
  isUnique blast radius becomes live — the AGENTS commit-message
  rule fires and this fold states it: one router diagnostic in the
  enrich-level list merges into the Scan and downgrades every SL
  edge in the scan to POSSIBLE; the cell set asserts the single
  evidence entry in the SL-edge arm, no duplicate).
- **CR2-2 boundary conditions closed:** the unbalanced-paren probe
  (an open with NO close at all) DECLINES fail-closed (the §10.2
  rule — under-matching a shadow detector is the ADMIT direction);
  the plan wording is "linear counter, near-linear scan" (the O(n·
  depth) residue named); the Quarkus.run sibling caller gains a
  NAMED probe cell for the trailing-lambda long-call shape (the
  AGENTS sibling-sweep rule — FrameworkEntrypointFactsTest, the
  M4/M5 harness shape).
- **CR2-3(b) marker spelling specified:** the textual marker is the
  regex `(?<![\\p{javaJavaIdentifierPart}.])route\\s*\\(` over the
  masked source of each ERRORING selected file (catches the static
  `route(` and the qualified `RouterFunctions.route(`; comments are
  blanked so no false positive; a user helper named `route` in an
  already-erroring file OVER-REPORTS — the safe direction, named
  here as the accepted approximation).
- **CR2-4 matrix completed (AGENTS derive-the-rule):** the recursive
  error-type walk covers DECLARED type arguments, ARRAY components,
  WILDCARD upper/lower bounds, TYPEVAR upper bounds, and
  INTERSECTION components; the TYPEVAR-bound shape (`<T extends
  Missing>`) gets a named cell alongside the Mono<Missing> cell.

### 11.2 The CR2 plan-review round-2 folds

- **CR2-3(a) merge dedup RE-KEYED (round-2 MAJOR — the (code,path)
  key was a no-op):** the router channel and the SL lane emit
  DIFFERENT codes for the same error file
  (`router_scan_source_error` vs `javac_source_error`), so a
  code-keyed skip never matches. The dedup key is the PATH (the
  §10.2 "the SL lane covers every error file" rule, made
  operational): at the `ProviderFactNormalizer` merge, an
  adapter-level diagnostic whose PATH matches a diagnostic the SL
  lane's `withSourceDiagnostics` emits for the same file is SKIPPED
  (the SL lane wins — its evidence rendering is the established
  one); the router channel's own code appears only in the
  no-SL-edge arm. The compile-wide entries skip on the
  `selected-sources` path. The single-evidence cell now asserts
  exactly ONE evidence entry for the error file in the SL-edge arm
  (the SL lane's `javac_source_error`) and exactly one
  `router_scan_source_error` in the no-SL-edge arm. The output-side
  `(code, path, detail)` sort+distinct stays as the final canonical
  collapse (SemanticCallFacts:620-625 — the plan's earlier
  "(code,path)" citation corrected here).
- **CR2-3(b) marker lookbehind FIXED (round-2 MAJOR — the qualified
  form silently missed):** the `.` is DROPPED from the negated
  class — `(?<![\\p{javaJavaIdentifierPart}])route\\s*\\(` — so
  `RouterFunctions.route(` matches (the canonical spelling, the
  exact shape the fail-safe arm exists for); the over-report
  approximation (a user helper named `route` in an
  already-erroring file) stays the named accepted direction, now
  covering the member-select case too.
- **§11 CR2-3(a) stale sentence SUPERSEDED:** §11's "the SL-edge
  skip now governs only the RESOLVER-side emission" is superseded
  by §11.1/§11.2 — the skip is REMOVED entirely; the path-keyed
  merge dedup is the sole dedup mechanism.

### 11.3 The CR2 plan-review round-3 folds

- **The merge skip SCOPED to the router codes (round-3 MAJOR — the
  unscoped path key over-applied):** the path-keyed skip at the
  `ProviderFactNormalizer` merge applies ONLY to the router
  channel's codes (`router_scan_source_error`, `router_scan_failure`)
  — every OTHER adapter-level diagnostic (the spring-data and
  source-tree codes) merges UNCONDITIONALLY, preserving today's
  green behavior for non-router diagnostics that co-occur with a
  javac error on the same file. §11.1(3)'s "the blast radius becomes
  live" corollary is corrected with it: the blast radius fires for
  the codes that DO merge — the router codes are deduped in the
  SL-edge arm (the SL lane wins on path), so in that arm the
  isUnique downgrade rides the SL lane's own `javac_source_error`
  entry (its established behavior); in the NO-SL-edge arm the router
  codes merge and the AGENTS commit-message rule fires as §11.1(3)
  states.
- **The cell-9 edit SANCTIONED (round-3 MINOR — the AGENTS
  zero-edits rule):** `GeneratedServiceLoaderMatrixTest` cell
  `9-sl-edge-present-skips-router-duplicate` is REWRITTEN at GREEN
  (an explicitly sanctioned existing-cell edit): the with-SL arm
  asserts the MERGE-level single evidence entry (the SL lane's
  `javac_source_error`, one entry, no router-code duplicate); the
  no-SL control asserts the router code EMITS. The sub-producer
  signature change (the graph param) rides the same edit.
- **The §10.1(c)/§10.2 skip text SUPERSEDED (round-3 residue):**
  the sub-producer skip those sections document is removed at
  GREEN; §11.1/§11.2/§11.3 govern (the chronological-fold
  convention made explicit for the linear reader).
- **The CR2-3(b) mask chain NAMED (round-3 residue):** the marker
  scans the `literalMaskedSource` view (comments AND string
  literals blanked — the `SourceMetadataScannerFileExtracts.of(file)
  .literalMaskedSource()` chain); a literal `route(` cannot fire.

## 12. The CodeRabbit round-3 follow-up folds (PR #282, reviewed head da688cda)

One thread RESOLVED (the Quartz matching-close fix); two carry
remaining checks — both triaged VALID:

- **CR3-1 (the merge-dedup thread, two checks):**
  (a) a ROUTE-THAT-FAILS-TO-BIND end-to-end cell — the existing
  erroring-config cells use an unrelated `Missing` declaration; the
  requested shape is a config whose route() call ITSELF fails to
  bind (e.g., `handler::nonexistent` — the javac error lands ON the
  route line), asserting the FINAL `router_scan_source_error`
  diagnostic (the marker arm's parse-error coverage extended to
  the bind-failure shape).
  (b) a DEFINITE-prevention control — the same clean unique-provider
  shape as cell 7 (which resolves DEFINITE) run in a scan that ALSO
  carries a router diagnostic: the isUnique empty-diagnostics
  conjunct must keep the certainty at POSSIBLE (the AGENTS
  scan-global blast-radius rule, made observable end-to-end).
- **CR3-2 (the scope-controls thread):** the 13b controls place
  every namesake in a DIFFERENT method — they pin the per-method
  boundary but NOT the in-method-out-of-scope boundary (a scanner
  that rejected every matching variable ANYWHERE in the registrar
  method would still pass them). The fix: in-method controls where
  each declaration sits in the registrar method but OUT OF SCOPE
  at the call (JLS 6.3: a local declared AFTER the call, a nested
  block's local outside the call's position) — the site must ADMIT;
  any over-broad rejection fails the cell. Where the composite walk
  is whole-body rather than positional (the lambda-parameter guard's
  documented superset), pin the residual instead.

**Protocol:** the same fold discipline — plan review, implement,
impl review, gates, push, INLINE REPLIES (no resolution without
authorization).

### 12.1 The CR3 plan-review folds (the cell-spec clarifications)

- **CR3-1(a) refined:** the assertion is PATH-SCOPED to
  `RouteConfig.java` (count-exact risks the
  `recordHandlerErrorDecline` mislabel — an error-typed handler
  symbol against a CLEAN handler owner adds the handler file to
  the dropped set; the over-report direction is the AGENTS-safe
  one, receipted as a §7 residual sentence at RED); the cell also
  asserts NO fact mints (the assertNoEntrypoint + modelRule
  noneMatch pair) and does NOT assert the absence of other router
  diagnostics.
- **CR3-1(b) refined:** the control asserts (i) the certainty
  POSSIBLE (the isUnique empty-diagnostics conjunct), (ii) the fact
  evidence carries the SL lane's `javac_source_error` ONCE and
  NEVER `router_scan_source_error` (the §11.3 merge-skip pin, the
  cell-9 pattern), and (iii) the router code appears ONLY in the
  output `diagnostics()`. The router config sits in the SAME
  source root/scan as the SL edge. An implementer naively
  asserting the router code in the fact evidence would manufacture
  a false RED — the assertion split is the cell's core.
- **CR3-2 refined:** local, catch, for-each, and resource are ALL
  POSITIONAL, block-scope-aware forms
  (`simpleLocalDeclaration`'s region cap + `declarationIsActive`'s
  block checks — TextLayer16:27-46) — each gets an
  IN-METHOD-OUT-OF-SCOPE control in the registrar method (a local
  declared after the call, a catch/for-each/resource in a sibling
  block), all ADMIT assertions. The LAMBDA-parameter guard alone is
  the whole-method superset — its in-method out-of-scope control
  takes the R3-2 residual path with the #277 link. FIELDS have NO
  legitimate in-method out-of-scope shape (JLS 6.3: a field spans
  the type body) — a field control expecting an admit would be
  vacuous by design; the note prevents writing one.
- **The RED `make java-lint` gate clause:** §12's cells land under
  the §8 gate discipline (java-lint at RED; the full adapter-test
  at GREEN).

## 12.2 The CodeRabbit round-4 fold (PR #282, review 6364567186 /
discussion_r4939640967 — the SL matrix's adapter-level gap)

CodeRabbit's finding, triaged VALID: PLAN-267 §5 (the round-2 F8
ruling) requires the generated cells to pin behavior AT THE ANALYZE
LEVEL (end-to-end through the adapter pipeline), but
GeneratedServiceLoaderMatrixTest cells 1–6 call
`JavacRegistrationCallSiteResolver.sites(scanner)` directly and
cells 7–8 call `ServiceLoaderDescriptorScanner.resolve` with a
hand-built scan — resolution-level pinning only. The requested
fold: adapter-level assertions for those cases AND the matched
loader pair, including the `callSiteBound` evidence attribute.

- **The observable:** an adapter run over a graph carrying a
  `service_loader` edge resolves the edge through
  `ProviderFactNormalizer.callFact` → `resolve`, and the resulting
  provider fact carries a `service_loader_resolution` evidence whose
  attributes expose exactly the resolver-level distinctions:
  `callSiteBound` (true iff a sole load site binds on the edge's
  statement — line-gated), `classLoaderSelection`
  (`default_context` vs `explicit`), `descriptorStatus`
  (`not_observed` without a descriptor), plus
  `service_loader_scan_diagnostic` evidence for scan-global
  diagnostics and the certainty ladder (`isUnique`).
- **The fold: SEVEN NEW adapter-level twin cells appended to the SL
  matrix (ZERO edits to cells 1–10 — the resolver-level cells stay;
  they pin the resolution contract, the twins pin the pipeline).
  Plan-review round 1 folds (NEEDS-WORK 0.80, 3 MAJOR + 3 MINOR)
  applied — the decisive one: a chained twin CANNOT load
  `Object.class` (`value.record()` does not compile), so every
  chained fixture carries `demo.Api.class` + Api.java (+
  ProviderImpl.java) as selected sources, mirroring cell 7, and the
  fixture TEXT of cells 1–8 is re-homed under the cell-10
  write()+SPRING_BOOT builder pattern (the QUARKUS scanner()
  helper cannot feed analyze):**
  - `11-canonical-site-admit-adapter-level` — cell 7's fixture
    (chained `ServiceLoader.load(demo.Api.class)` one-liner
    statement WHOLLY on file line 4, edge line 4, callee
    `demo.ProviderImpl#record`, Api/ProviderImpl compiled, NO
    descriptor): the fact carries `callSiteBound=true`,
    `classLoaderSelection=default_context`,
    `descriptorStatus=not_observed`, certainty POSSIBLE.
  - `12-owner-fqn-lookalike-decline-adapter-level` — cell 2's
    fixture text VERBATIM (no chain — a chained lookalike would not
    compile and would decline for the WRONG reason): the fact MINTS
    with the empty-hints shape (`callSiteBound=false`,
    `descriptorStatus=not_observed`, `providerCount=0`,
    `classLoaderSelection=default_context`) — the cell asserts the
    minted fact's attributes, never absence-of-fact.
  - `13-module-layer-overload-skip-adapter-level` — cell 3's
    fixture text verbatim (no chain): the overload is skipped at
    collection, `serviceTypes` stays empty, the fact mints with
    `callSiteBound=false` (the same empty-hints attribute set as
    cell 12).
  - `14-explicit-classloader-overload-adapter-level` — the two-arg
    classloader overload WITH the chain (one-liner on line 4, edge
    line 4, Api/ProviderImpl selected, NO descriptor):
    `callSiteBound=true`, `classLoaderSelection=explicit`,
    certainty POSSIBLE. NO sole-blocker claim here (without a
    descriptor `providers.size()==1` fails `isUnique`
    independently — the vacuity the round-1 review caught); the
    differential claim is cell 17's alone.
  - `15-error-typed-literal-decline-adapter-level` — cell 5's
    fixture text verbatim (no chain): `callSiteBound=false`, the
    fact evidence carries the `javac_source_error` scan diagnostic
    for the Bridge file (the withSourceDiagnostics channel at the
    pipeline), and the certainty is POSSIBLE (the ladder's
    non-UNRESOLVED arm — the meaningful pin under the
    hint discipline below).
  - `16-per-file-error-fail-closed-adapter-level` — cell 10's
    clean-twin apparatus (chained `demo.Api` load, compiled
    Api/ProviderImpl, `META-INF/services/demo.Api` under
    applicationClasses) PLUS `Broken.java` (a `Missing`
    declaration error) in the same source root: the Bridge edge
    binds (`callSiteBound=true`), the descriptor makes the provider
    unique, and the scan-global `javac_source_error` for
    Broken.java is the SOLE `isUnique` blocker keeping the
    certainty POSSIBLE while riding the fact evidence exactly once
    (the AGENTS blast-radius rule, end-to-end; the DEFINITE
    differential is cell 17's default arm — cell 10's twin proved
    the clean scan resolves DEFINITE, so the downgrade is
    attributable to the diagnostic alone). THE SOLE-BLOCKER PIN
    (round-2 MAJOR — the specified assertions alone are
    pins-nothing): the cell additionally asserts, on the
    `service_loader_resolution` evidence,
    `descriptorStatus=observed`, `providerCount=1`,
    `providerCandidates=demo.ProviderImpl`, and
    `selection=ambiguous` — `selection()` returns "ambiguous" only
    when descriptors exist AND `unique==false`, so the quadruple
    pins that every NON-diagnostic `isUnique` conjunct passed and
    the diagnostic alone blocked DEFINITE (if Broken's error had
    killed descriptor discovery, `providerCount` would be 0 and
    the cell would fail).
  - `17-provider-pair-adapter-level` — the matched pair at the
    pipeline, cell 10's clean-twin apparatus in BOTH arms: the
    default-loader arm (cell 10's twin verbatim) resolves DEFINITE
    (`callSiteBound=true`, `classLoaderSelection=default_context`),
    the explicit-loader arm (the SAME shape with the two-arg load,
    one-liner statement wholly on line 4, edge line 4) stays
    POSSIBLE (`callSiteBound=true`, `classLoaderSelection=explicit`)
    — the two-arm differential isolates the `explicitClassLoader`
    conjunct at the analyze level, and both arms assert
    `callSiteBound` (CodeRabbit's explicit ask).
  - `18-lineless-edge-keeps-provider-ambiguous` (the impl-review
    round-1 fold): the clean-twin apparatus with a LINELESS edge —
    the sole load site keeps the service-type hints
    (`providerCount=1`, descriptors observed) while
    `callSiteBound=false` is the SOLE `isUnique` blocker keeping the
    certainty POSSIBLE — the `isUnique` callSiteBound conjunct's
    DEFINITE-blocker pin, which NO other cell in the suite provided
    (deleting the conjunct flips only this cell to DEFINITE).
  - Edge-line discipline (round-1 MINOR 4): every chained twin's
    statement sits WHOLLY on one line (cell 7/10's proven shape)
    with the edge line matching it — never cell 8's two-line shape
    whose edge-line choice can pass vacuously.
  - Certainty-hint discipline (round-2 MINOR 2): EVERY twin's edge
    carries `certaintyHint=DEFINITE`, mirroring cells 7/8 — the
    `certainty()` ladder short-circuits UNRESOLVED hints before
    the unique check, so only the DEFINITE hint makes cell 17's
    DEFINITE arm and cells 11/12/13/14/15/16's POSSIBLE assertions
    pin the ladder itself.
- **RED discipline:** with the round-1 folds applied all seven pin
  CURRENT pipeline behavior, so they are expected to pass at RED
  (migration-identity pinning per §5); any RED failure is a seam
  gap folded before GREEN and receipted in the commit message. The
  measured lane cost is receipted at RED (round-1 MINOR 6: seven
  more javac passes serialize in the class's single @TestFactory).
- **Context shape:** the twins follow cell 10's proven SPRING_BOOT
  builder (no spring stubs needed — the clean twin already runs
  stubless); fixtures are written with
  `RegistrationCallSiteMatrixSupport.write`/`compile`.
- **Protocol:** the same fold discipline — plan review, implement,
  impl review, gates, push, INLINE REPLIES (no resolution without
  authorization).

## 13. The CodeRabbit round-5 folds (PR #282, review 6372138342 on 1fd52605)

The full review on the CR4 head: 1 MAJOR + 6 MINOR, ALL triaged
VALID. No new diagnostics anywhere in the fold (no blast-radius
clause). Finding-count ledger (round-2 MINOR 3): the CodeRabbit
round contributed CR5-1 (MAJOR) + CR5-2..7 (6 MINOR); the
plan-review rounds then folded their OWN findings into those
bullets (round 1: 1 MAJOR + 5 MINOR; round 2: 1 MAJOR + 4 MINOR).

- **CR5-1 MAJOR (the enclosing-type gap):**
  `UnresolvedSignature.check` walks DECLARED type arguments, arrays,
  wildcards, TYPEVAR upper bounds, and intersections — but NEVER
  `DeclaredType.getEnclosingType()`. For a handler returning
  `Outer<Missing>.Inner`, `Inner`'s mirror is top-level DECLARED with
  no arguments of its own; `Missing` rides
  `getEnclosingType()` (CodeRabbit probed Corretto 17.0.21.1). The
  signature gate passes, the error filter checks only the
  CONFIGURATION file, and a clean config mints a handler fact off an
  unresolved signature — the false-fact class. GREEN:
  `check(declared.getEnclosingType(), visited)` joins the DECLARED
  case (the same visited set; a non-inner `getEnclosingType()` is a
  NONE-kind NoType the walk returns false on). RED cells (the Router
  matrix): (a) a handler returning `Outer<Missing>.Inner` — javac
  binds the method reference, the error lands in the HANDLER file —
  the site must decline and the handler file rides the decline set
  (the recordHandlerErrorDecline channel); (b) the positive control
  `Outer<String>.Inner` still MINTS (the walk must not over-decline
  a resolved enclosing type).
- **CR5-2 MINOR (route-literal whitespace):** the site `spelling()`
  collapses `\s+` to one space ACROSS string literals —
  `GET("/a  b")` renders as `GET("/a b")`, so two distinct
  declarations can share one evidence spelling. GREEN: the
  normalizer becomes literal-aware, built on the EXISTING literal
  machinery (`JavaSourceText.LiteralMasker`/`DelimiterState` — the
  plan-review round-1 MINOR 4: it already handles string, char,
  ESCAPED QUOTES, and TEXT-BLOCK modes; a naive quote-toggle state
  machine would mispair on `"/a\"b  c"` and text blocks, the exact
  defect class being fixed). Whitespace collapses to one space only
  OUTSIDE literals; the literal interior is preserved verbatim.
  RED cells (the Router matrix): `GET("/a  b")` asserting the
  verbatim double-space spelling; the ESCAPE probe
  (`GET("/a\"b  c")`) and the TEXT-BLOCK probe (a `"""…a  b…"""`
  route literal) asserting their interiors stay verbatim — the
  impl-review round-1 fold corrects the earlier claim: under the
  pre-fold `replaceAll` these two collapse exactly like the plain
  probe AND cell 13 aborts at the plain-literal assertion first, so
  they never execute independently at RED; their regression-pin role
  is exercised only at GREEN (all three probes green at HEAD).
- **CR5-3 MINOR (bare single-parameter lambda namesakes):**
  `lambdaParameterNamesake` starts only at `(` — the
  `Quarkus -> Quarkus.run(args)` form (and
  `JobBuilder -> JobBuilder.newJob(MyJob.class)`) is invisible, so
  the shadowing lambda declines nothing and the scanner fabricates a
  registration the source never makes. GREEN: the helper recognizes
  a bare identifier immediately before `->`, with the SWITCH-LABEL
  exclusion defined in CR5-4. In-scope regressions for BOTH
  receivers (the sibling-site sweep: the Quartz registrar body at
  RegistrationCallSiteTextualScanning:147 and the Quarkus main body
  at FrameworkMainMethodScanning:587).
- **CR5-4 MINOR (parenthesized switch labels are not lambdas):**
  `case (Quarkus) -> 1` in a switch — the helper sees `(Quarkus)`
  followed by `->`, matches the strict token, and declines the whole
  body: a genuine `Quarkus.run(args)`/`JobBuilder.newJob` after the
  switch block is dropped (an over-decline that changes the OUTPUT
  classification, not an abstention). GREEN: the switch-label
  exclusion — from every `->` candidate (bare or parenthesized), the
  backward token run (identifiers, commas, AND DOTS — the plan-review
  round-1 MAJOR: `case Const.JobBuilder ->` is a valid qualified
  enum-constant label; a dot-less run would false-decline it, the
  exact class this fold removes; WHITESPACE is skipped between run
  tokens — round-2 MINOR 2: `case Const . X ->` is a legal spelling)
  is scanned; if the token before the run is the `case` keyword (or
  the candidate itself is `default`), it is a switch label — skip,
  never decline. THE RUN'S STOP SET (round-2 MAJOR — two
  false-DEFINITE shapes a generous run fabricates): the run STOPS at
  any `->` (`case 1 -> JobBuilder -> JobBuilder.newJob(...)` — a
  genuine shadowing lambda as an unbraced case body — must DECLINE,
  not be swallowed into the label), at any `(` OTHER than the
  candidate's own paren group
  (`case 1 -> foo((JobBuilder) -> JobBuilder.newJob(...))` — a
  parenthesized shadowing lambda inside a case-body invocation —
  must DECLINE), and at every other non-run char; the converse
  misread (a label treated as a lambda) is an over-decline, the safe
  direction. The 4096 window cap stays paren-span-scoped and is
  N/A to the bare form (helper javadoc states this). PROBE MATRIX
  (both receivers, per AGENTS pairwise; the Java-17 legality note
  below governs every cell): `case X ->` and `case A, X ->`
  multi-label with a genuine registration after → ADMIT;
  `case Const.X ->` and `case A, Const.X ->` qualified-constant
  labels with a genuine registration after → ADMIT (the
  GREEN-regression pin — today's code already admits them, the
  dot-extended run must keep it); `case (X) ->` with a genuine
  registration after → ADMIT (RED fails today); `case Box(X b) ->`
  record deconstruction → ADMIT (the strict token inequality,
  unchanged); the bare `X -> X.run(...)` shadowing lambda → DECLINE
  (RED fails today, CR5-3); `case 1 -> { foo(X -> X.run(...)); }` —
  a REAL shadowing lambda inside a braced case body → DECLINE (the
  lambda × switch-body pairwise cell, the plan-review round-1
  MINOR 3; today's helper misses it, the bare-identifier
  recognition is what makes it detectable); the two STOP-SET cells
  — the unbraced-case-body bare lambda and the
  case-body-invocation parenthesized lambda → DECLINE; the
  parenthesized shadowing lambda stays DECLINE (cells 8b/8e
  unchanged).
  JAVA-17 LEGALITY (round-2 MINOR 4 — the fixture-identity note):
  at `maven.compiler.release=17` the LEGAL arrow-label shapes are
  plain enum-constant labels (`case X ->`, `case A, X ->`,
  UNQUALIFIED only — `X` is a same-file ENUM CONSTANT or int
  constant named `JobBuilder`/`Quarkus`, the 17-legal form) and
  `default ->`; qualified constants (`case Const.X ->`),
  parenthesized patterns (`case (X) ->`), and record patterns
  (`case Box(X b) ->`) are Java 21+ syntax and DO NOT COMPILE at 17
  — every such fixture inherits cell 8f's committed discipline
  (GeneratedQuartzRegistrarMatrixTest:601-606: the textual lane's
  error tolerance is relied on BY DESIGN, the assertion is ADMIT so
  a fail-closed regression fails the cell, and a RED failure is
  never "fixed" by making the fixture compile).
- **CR5-5 MINOR (Quartz cell 5 — corrected premise, plan-review
  round-1 MINOR 2):** CodeRabbit's stated premise is EMPIRICALLY
  FALSE — the wildcard-only return-type gate does NOT reject before
  the receiver check: `resolveReferenceType` falls back to
  `onDemandImportedTypes`, which resolves `JobDetail` against the
  SCANNED quartz stubs, so the return gate passes under
  `org.quartz.*` (full-pipeline probed: wildcard import + qualified
  receiver ADMITS). Cell 5's decline is ALREADY load-bearing on the
  wildcard-receiver check (`importedTypes` matches explicit
  single-type imports only). The finding is a NON-DEFECT; the
  sanctioned fixture edit (explicit `org.quartz.JobDetail` import,
  `JobBuilder` stays wildcard-only) is a BEHAVIOR-NEUTRAL clarity
  edit that makes the receiver gate the sole visible variable, and
  the inline reply states the non-defect disposition.
- **CR5-6 MINOR (Quartz cell 8f's switch is outside the scanned
  body):** the switch sits in unannotated `dispatch`, but the lambda
  guard scans only the eligible `@Bean` body — a `case Box(JobBuilder
  b) ->` misclassification would still pass. FIXTURE FIX (sanctioned
  existing-cell edit, TWO cells — the plan-review round-1 MINOR 5:
  one conflated cell would decline via the genuine lambda and lose
  the ADMIT pin): (i) the switch moved INTO the registrar body with
  NO genuine lambda → ADMIT (the record-token pin, load-bearing);
  (ii) the same shape PLUS a genuine lambda namesake in the same
  scanned body → DECLINE (which also satisfies CR5-4's quartz
  lambda × switch-body pairwise arm).
- **CR5-7 MINOR (the SL twins' negative fixtures are not
  correlatable):** cells 12/13 stop at `load(...)` with no
  `record()` invocation, so even a WRONG admission leaves
  `callSiteBound=false` — the empty-hints assertions pass
  vacuously. FIXTURE FIX (cells 12/13, sanctioned): give each
  fixture a compilable provider chain ON the edge line — cell 12's
  lookalike gains `java.util.Optional<S> findFirst()` on
  `a.Tools.ServiceLoader` and loads `demo.Api.class` with
  `.findFirst().ifPresent(value -> value.record());`; cell 13 loads
  `demo.Api.class` through the module-layer overload with the same
  chain (Api.java selected in both). A wrong admission now binds
  `record()` on the edge line, `callSiteBound` flips true, and the
  cell FAILS — the decline assertions become load-bearing. Identity
  pins at RED (the correct declines keep them green).
- **RED/GREEN split (plan-review round-1 MINOR 6 correction):** RED
  commits the probe cells plus the §13 plan. FAILING at RED:
  CR5-1a (the enclosing-type decline), CR5-2's verbatim-spelling
  cell, CR5-3's bare-lambda cells (both receivers), CR5-4's
  PARENTHESIZED-switch-label admit cell and the lambda-in-case-body
  decline cell (braced form; the two STOP-SET cells pass at RED
  today — the unbraced-case-body bare lambda and the
  case-body-invocation parenthesized lambda are invisible to
  today's helper, so they are GREEN-regression pins, not seam
  gaps). PASSING at RED (identity pins / regression pins,
  never to be mis-triaged as green-at-RED anomalies):
  CR5-1b (the positive control), CR5-2's escape/text-block probes
  (unexercised at RED — the CR5-2 bullet's correction: cell 13
  aborts at the plain-literal assertion first, and the pre-fold
  collapse would fail them too; their pin role is at GREEN),
  CR5-4's unparenthesized `case X ->` and `case A, X ->` cells
  (today's helper never sees them — they pin that the GREEN
  bare-identifier recognition does NOT regress them), CR5-4's
  qualified-constant `case Const.X ->` cells (same pin role),
  CR5-5 (behavior-neutral clarity fixture), CR5-6's two cells
  (the ADMIT arm passes today — the switch now sits inside the
  scanned body but `case Box(JobBuilder b) ->` strict-token
  inequality admits; the DECLINE arm's genuine lambda uses the
  PARENTHESIZED shape, cells 8b/8e's existing decline), and
  CR5-7's strengthened fixtures. GREEN = the three production folds
  (`UnresolvedSignature` enclosing-type walk, the literal-aware
  `spelling()` normalizer on the LiteralMasker machinery, the
  `lambdaParameterNamesake` bare-identifier + switch-label
  extension with the STOP-SET rule) with the failing cells turning
  green; gates per §8; impl review; push; INLINE REPLIES (no
  resolution without authorization).
