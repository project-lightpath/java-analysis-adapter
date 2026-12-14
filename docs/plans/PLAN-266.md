# PLAN-266 — Registry-b: SPI super-type rows (servlets, websockets, gRPC, MessageListener, Quartz migration; hybrids dispositioned)

Issue #266, carved from the #262 close-out (PR #263; ledger entry 1
`spi-super-type-surfaces`, RESOLUTION-262's follow-up ledger). Branch:
`issue-266-spi-super-type-rows`, based on origin/main `37fe0fe7`
(verified: `git rev-parse HEAD origin/main` agree post-reset, 2026-12-14;
the worktree initially branched from the pre-pilot parent `dcb79f4e` and was
reset to origin/main BEFORE any work — the pilot artifacts were absent from
the stale base).

CONFIDENCE: 0.83 pre-review. Every §0 site was read in THIS tree at the
pilot-merged base. Residual risks the review loop must rule on: (a) the
gRPC pattern selector's admit conditions (application-specific generated
FQNs — the fabrication/abstention trade is a judgment call, §1.4); (b) the
framework-applicability shape (§1.2); (c) the Quartz gate migration's
behavior-identity proof surface (§1.6 — zero-edit on existing tests is the
binding constraint); (d) implements-clause shadow-guard scope forms (§2
row 4 — the extends precedent's guard pair must be re-derived for the
implements site, not assumed).

## 0. Preflight facts (verified in the tree, 2026-12-14, base 37fe0fe7)

- **Engram unavailability (recorded deviation):** the session's runtime
  exposes NO engram/zvec tools (Code Mode catalog searched by namespace
  `engram` and by query `zvec`/`semantic` — zero results; the CLI is absent
  from PATH). The workspace-retrieval gate on shell grep was satisfied by
  this proof and native tools were used. Adversarial reviewers receive the
  same instruction and the same fallback.
- **The pilot's registry shape is live**: `AnnotationSurfaceRegistry`
  (rows 118-165; adapters `surfaceDeclared`/`surfaceOccurrenceArguments`/
  `surfaceOccurrenceSources`/`wildcardTrustedArguments`), the
  `AnnotationSurfaceRow` record (75-96: simpleName, canonicalFqns, scope,
  kind, gate, coAnnotations, ceiling, rationale), `Scope {CLASS_HEADER,
  METHOD_BLOCK}`, `Kind` with seven constants, `Gate` re-declared (FES's
  own enum untouched).
- **The ledger and its machine checks**: `EntrySurfaceCoverageLedger`
  entry 1 (`spi-super-type-surfaces`, FALSE_SILENCE, NOT_COVERED) is the
  entry this issue flips; `EntrySurfaceCoverageLedgerTest` carries TWO
  independent inventories that must move with it —
  `ledgerCoversTheIndependentRequiredSurfaceInventory` (the 12-surface
  required set, :162-174) and `registryRowsMatchTheIndependentRowIdentity`
  (:91-118, annotation rows only), plus `registryRowsAreWellFormedAndUnique`
  (:126-150, the 17-count and per-kind ceiling check) and
  `emittedFactsNeverExceedTheirRowsCeiling` (:192-213).
- **The extends-clause name-resolution precedent**:
  `QuartzJobRegistrationScanning.extendsQuartzJobBean` (130-179) —
  depth-aware `topLevelKeywordIndex`, clause ends at `implements`/`permits`,
  the SIMPLE-spelling shadow-decline guards (`memberTypeShadowsImportFor`
  + `InheritedSuperclassResolution.inheritedMemberTypeShadowsImport`,
  the inherited-namesake MAJOR that once FABRICATED arm-B facts), then
  `resolveKnownFrameworkType` against a one-FQN set. The richer general
  resolver `InheritedSuperclassResolution.extendedSuperclass` (35-94) adds
  same-CU top-level, same-package-any-position, and the no-single-type-
  import condition; its inherited-member walk covers EVERY lexical
  enclosing scope (159-182, the P2.15 F3 extend), with the
  `IncludingSelf` receiver-arm variant (196-203) NOT applicable at header
  sites (the type's own superclass members are not in scope at its own
  header — JDK-4901280).
- **The implements-clause precedent**: `implementsNamedInterface`
  (SourceMetadataScannerFrameworkLayer01:73-87) has NO shadow guards —
  it goes straight to `resolveKnownFrameworkType` per interface spelling.
  The Quartz arm-A gate rides it (`implementsNamedInterface(file,
  typeName, QUARTZ_JOB)`). The SPI engine must NOT inherit this gap
  blindly: the shadow-decline matrix (§2) applies at the implements
  clause too, and the Quartz arm-A migration must preserve today's
  behavior exactly (zero-edit) — the matrix cells derive whether the
  gap is load-bearing for arm-A's one-FQN set (see §2 row 4 note).
- **The fact channel**: `BoundedFrameworkModelEntrypointFacts.
  entrypointFacts` assembles listener/scheduled/main/quartz (93-101);
  `entrypointFact` (303-336) is the metadata-gated ladder (POSSIBLE when
  observed, UNRESOLVED otherwise, #160 ceiling table 28-60: no
  entrypoint family ever reaches DEFINITE); quartzFacts (230-290) keeps
  its richer registrar-evidence shape. `FrameworkEntrypointMethod`
  (State:723-733) is the root record (file, method, declaringType, kind,
  mechanism, symbols).
- **The Quartz boundary (owned vs #267's)**: this issue owns the arm-A/B
  ENTRY GATE (`QuartzJobRegistrationScanning.entryMethod`/`
  extendsQuartzJobBean`/the arm-A consult) and the quartzFacts minting
  seam; it does NOT touch `QuartzRegistrarSiteScanning` (the registrar
  DISCOVERY seam, #267's), the registrar matching (`jobNameMatches`),
  or `RegistrarSite`.
- **The #264 wildcard boundary**: wildcard-bound simple spellings at
  ENTRY GATES stay family-wide DECLINE (the four contract pins:
  `wildcardImportListenerIsSuppressed`, `k53VetoedWildcardImportEmits`,
  the two SpringDataDelegationLadder shadows). The SPI engine's gates are
  entry gates → strict. Trust-and-mark exists ONLY for the route VALUE
  arms; nothing here mints values, so no marker channel is added.
- **The generated-matrix vehicle**: five `Generated*SurfaceMatrixTest`
  classes (@TestFactory, per-harness split for class-level parallelism —
  the round-3 finding-8 budget discipline). The SPI generator follows the
  same shape; fixtures compile in-JVM; per-cell fresh roots (the #259
  discipline).
- **No SPI-super-type modeling exists anywhere in src/main** (servlets,
  websocket Endpoint/WebSocketHandler, gRPC ImplBase, JMS MessageListener,
  @ServerEndpoint, @ApplicationPath: zero matches) — the FALSE_SILENCE
  claim in ledger entry 1 is accurate.

## 1. The GREEN change — the SpiSuperTypeRow schema with its first rows

### 1.1 The schema (production, src/main)

A new standalone registry `SpiSuperTypeRegistry` (the annotation registry
stays untouched — different identity domain, different occurrence engine):

```java
/** One declarative SPI super-type row (#266, registry-b). */
record SpiSuperTypeRow(
    String family,                  // row-family identity, e.g. "servlet"
    List<String> canonicalFqns,     // jakarta + javax spellings of the super-type
    ClauseForm clause,              // EXTENDS | IMPLEMENTS
    List<String> frameworks,        // framework ids the row applies to
    List<EntrypointMember> members, // the member selector
    String metadataId,              // the #160 family id gating the ceiling
    SemanticCallFacts.Certainty ceiling,  // POSSIBLE, machine-checked
    String rationale) {}            // javadoc-preservation rule

/** One entrypoint member of the base: name + canonical parameter FQNs. */
record EntrypointMember(
    String name,
    List<List<String>> parameterFqns) {}  // per-parameter canonical sets (jakarta/javax)
```

Design notes:
- `canonicalFqns` is a SET (jakarta + javax spellings) exactly like the
  annotation rows; a qualified-clause spelling must equal one of them.
- `ClauseForm` is per-row because the charter's surfaces split cleanly:
  HttpServlet/Endpoint/gRPC bases are EXTENDS; WebSocketHandler/JMS
  MessageListener/Quartz Job are IMPLEMENTS. A row whose base can be BOTH
  is expressed as two rows sharing the family id (the one-row-per-site-form
  discipline, PLAN-262 §1.1's round-3 finding 1).
- `frameworks` is a list of framework ids ("spring-boot", "quarkus"): the
  engine mints only when the active framework is in the row's list.
  jakarta/javax standard surfaces list both; Spring-specific bases
  (WebSocketHandler, QuartzJobBean) list spring-boot only.
- The gRPC pattern row adds a `MatchSelector` field? NO — the pattern is
  a SCHEMA-FIT decision the charter routes to plan review: §1.4 rules it
  as a separate `endsWith` selector field ONLY IF the ruling lands it
  (see below); the default schema above stays fixed-FQN.

### 1.2 The engine (rows, never per-family scanners)

`SpiSuperTypeScanning` (new, one generic engine):

1. For each selected file, each declared type (the Quartz loop shape:
   `typeDeclarations` × `typeContaining`): skip anonymous owners
   (`isAnonymousOwner`, the k155 decline), skip non-class kinds for
   EXTENDS rows (an interface cannot extend a class; IMPLEMENTS rows
   accept class kinds only too — interfaces implementing an interface
   transitively still need a concrete class at runtime; bounded: classes
   only, documented), skip local types, skip abstract (the Quartz shape
   gate — abstract-base false-silence recorded §3), require static-member
   evidence when nested (JLS 8.5, the Quartz helper).
2. Resolve the clause spelling(s) through the §2 matrix (the guards
   reuse `InheritedSuperclassResolution.extendedSuperclass` machinery
   for EXTENDS and a parallel implements-clause reader for IMPLEMENTS;
   both consult the SAME guard set — see §2).
3. A row matches when a clause spelling resolves to one of the row's
   `canonicalFqns` (or the §1.4 pattern rule for gRPC).
4. The member selector: for the matched type, its OWN methods (the
   Quartz `declaringTypeOf` discipline) with `name` equal and parameter
   count equal and each parameter resolving canonically
   (`resolveKnownFrameworkType` with the member's per-parameter set) to
   the expected FQN — the `execute(JobExecutionContext)` precedent
   (entryMethod 186-208). Inherited or differently-shaped overloads are
   not followed (documented false-silence, §3).
5. Emit `FrameworkEntrypointMethod` roots: kind = row family (e.g.
   "servlet"), mechanism = the member name, symbols = the resolved
   clause spelling + member signature; consumed by the fact channel.

### 1.3 The fact channel

`BoundedFrameworkModelEntrypointFacts` gains `spiSuperTypeFacts(context,
scanner)` — the `listenerFacts` shape (the metadata-gated ladder via the
shared `entrypointFact` builder), added to `entrypointFacts`' assembly.
Fact kind `framework_entrypoint`; caller identity per row family ("servlet
container (HTTP service method dispatch)" etc.); evidence kind
`spi_super_type` with attributes mechanism/kind + annotationMetadata? NO —
the #160 channel: `metadataId` per row (a NEW family id per row family,
e.g. "servlet-entrypoints", "websocket-endpoint-entrypoints",
"websocket-handler-entrypoints", "jms-message-listener-entrypoints",
"grpc-service-base-entrypoints", and the EXISTING
"spring-quartz-job-registrations" for the migrated quartz rows); the
limitation text states the runtime-container gap per family. Ceiling
POSSIBLE when the family metadata is observed, UNRESOLVED otherwise —
never DEFINITE (the #160 table; provider-lane DEFINITE ladders are out
of scope).

### 1.4 The gRPC pattern ruling (the charter's schema-fit call)

Proposed ruling (plan-review rules): the gRPC row uses a conservative
`ends-with` selector on the EXTENDS-clause spelling, admitted when BOTH
(a) the spelling matches `*Grpc.*ImplBase` (qualified nested form, both
segments — a bare `*ImplBase` simple spelling never matches), and (b)
the simple-spelling shadow guards of §2 all decline (no single-type
import conflict, no same-CU/same-package/inherited namesake) — the
generated outer class is application-specific, so canonical-FQN identity
is impossible by construction. The base's own package is unresolvable in
the fragment when generated sources are unselected: the row trusts the
qualified nested SPELLING pattern (admit-direction, bounded by the
pattern's two-segment shape), ceiling metadata-gated POSSIBLE with the
limitation naming the pattern trust. Fabrication risk: an application
class coincidentally matching `XxxGrpc.XxxImplBase` that is not a gRPC
base — accepted as a bounded POSSIBLE with the limitation stated
(abstention-safe: the row cannot be DEFINITE and the pattern is
two-segment constrained). If review rejects this, the fallback is a
ledger sub-entry deferring gRPC (the schema then lands without the
selector field and gRPC stays declared-not-covered).

### 1.5 The first rows

- **servlets** (EXTENDS): `jakarta.servlet.http.HttpServlet` +
  `javax.servlet.http.HttpServlet`; members doGet/doPost/doPut/doDelete/
  doHead/doOptions/doTrace ×(HttpServletRequest, HttpServletResponse —
  jakarta+javax sets per parameter); both frameworks. (service() is the
  container's final dispatch entry — deliberately NOT a row member: it
  is inherited from HttpServlet verbatim and a user override is the
  container's own dispatch, not an application surface; review rules.)
- **websocket Endpoint** (EXTENDS): `jakarta.websocket.Endpoint` +
  `javax.websocket.Endpoint`; members onOpen(Session, EndpointConfig),
  onClose(Session, CloseReason), onError(Session, Throwable) — jakarta +
  javax parameter sets; both frameworks.
- **websocket handler** (IMPLEMENTS):
  `org.springframework.web.socket.WebSocketHandler`; members
  afterConnectionEstablished(Session), handleMessage(Session,
  WebSocketMessage), afterConnectionClosed(Session, CloseStatus),
  handleTransportError(Session, Throwable); spring-boot only.
- **JMS listener** (IMPLEMENTS): `jakarta.jms.MessageListener` +
  `javax.jms.MessageListener`; member onMessage(Message); both
  frameworks. (Spring-Kafka/AWSSQS MessageListener interfaces are NOT
  covered — distinct packages, separate rows if chartered; §3.)
- **gRPC service base** (EXTENDS, pattern — §1.4): members are
  bindService()? NO — the APPLICATION surface is the generated base's
  abstract methods (e.g. `sayHello`), whose names are application-
  specific: the member selector for the pattern row is the type's own
  methods that OVERRIDE a base member — unprovable in the fragment. The
  bounded member selector: the type's own `bindService()` override plus
  … ruling needed: the row mints the TYPE-level entrypoint evidence
  (the extends match) and lists as symbols the extends spelling; the
  member-level fact is minted only for methods the fragment CAN prove
  are overrides: NONE today → the row's member list is EMPTY and the
  fact anchors on the type's own no-arg … NO. Decision: the gRPC row
  anchors the framework_entrypoint fact on the class-level declaration
  with an EMPTY member list is not expressible in
  `FrameworkEntrypointMethod` (method is required). RULING: the gRPC
  row mints facts ONLY for the type's own methods annotated
  `@io.grpc.stub.annotations.RpcMethod` — also generated-specific. The
  honest bounded call: gRPC member selection requires call-site
  evidence (registry-c's bindService() call sites, #267's natural
  shape). gRPC therefore lands as: the ROW schema carries the pattern
  selector; the row is DECLARED but its member selector is the type's
  own `bindService()` (the one base member with a stable name) —
  minting a fact for `X#bindService` as the reachable surface, with the
  limitation naming that service methods are minted by #267's
  call-site rows. Review rules this; fallback = ledger deferral (§1.4).
- **quartz migration** (owned boundary, §1.6): `org.quartz.Job`
  (IMPLEMENTS, member execute(JobExecutionContext)) and
  `org.springframework.scheduling.quartz.QuartzJobBean` (EXTENDS,
  member executeInternal(JobExecutionContext)), spring-boot only.

### 1.6 The Quartz boundary migration (behavior-identical, zero-edit)

`QuartzJobRegistrationScanning`'s arm-A/B gate consults the SPI engine's
clause resolution (the two quartz rows), replacing `extendsQuartzJobBean`'s
inline resolution and the `implementsNamedInterface` arm-A consult — the
registrar-site DISCOVERY (`QuartzRegistrarSiteScanning.registrarSites`),
the registrar matching (`jobNameMatches`), and the `quartzFacts` evidence
shape are UNTOUCHED (#267's seam). The quartz facts keep their richer
registrar evidence and DO NOT gain a second fact through
`spiSuperTypeFacts` — the quartz rows are EXCLUDED from the generic fact
minting (their facts flow through quartzFacts only; the engine's row set
for fact-minting is the non-quartz rows). Existing quartz tests stay
green zero-edit; the migration is REFACTOR-grade (behavior-identical),
landing under green tests as its own commit. Arm-A's shadow-guard gap
(§0: implementsNamedInterface has no guards) is PRESERVED for arm-A in
the migration (behavior-identity) and the matrix cell (§2 row 4) pins it
as a documented decline-direction residual — closing it is a behavior
change that needs its own charter note (review ruling).

### 1.7 The hybrid dispositions (the charter's plan-review calls)

- **RouterFunction beans** → registry-c / #267. The entrypoints are
  DSL-referenced handlers (call-site evidence), not base members; the
  SpiSuperType member selector cannot express them. Stays in the ledger
  (revised entry, issue link #267).
- **@ApplicationPath** → split: the ANNOTATION half is an
  AnnotationSurfaceRow candidate (jakarta.ws.rs.core.Application +
  javax spelling; identity-bearing annotation at a class header) — a
  follow-up registry-a row addition, NOT this schema; the PREFIX-VALUE
  half needs the annotation-value channel this schema has no field for.
  Both stay in the ledger with sharpened rationale.
- **@ServerEndpoint** → annotation-identity matrix (the annotation
  carries its own identity; a CLASS_HEADER AnnotationSurfaceRow
  candidate for jakarta.websocket.ServerEndpoint + javax spelling) —
  follow-up; stays in the ledger. The SUPER-TYPE half of the websocket
  surface (Endpoint/WebSocketHandler) IS this issue's rows.

### 1.8 The ledger flip + consistency-test moves

Ledger entry 1 flips: `spi-super-type-surfaces` (NOT_COVERED) is REPLACED
by `spi-super-type-hybrid-surfaces` (FALSE_SILENCE, NOT_COVERED,
rationale naming RouterFunction→#267, @ApplicationPath's two halves,
@ServerEndpoint's annotation half, Spring-Kafka MessageListener, and the
member-selector residuals of §3). The independent required-surface
inventory in `ledgerCoversTheIndependentRequiredSurfaceInventory` moves
with it (one change, per its own contract). NEW machine checks (the
pilot's consistency-test extension pattern):
- `spiRowsMatchTheIndependentRowInventory` — the reviewed SPI row
  identity inventory (family/clause/simple-identity), exact match;
- SPI row well-formedness + the ceiling machine-check (every SPI row
  declares POSSIBLE; emitted SPI facts never exceed it — the
  `emittedFactsNeverExceedTheirRowsCeiling` shape extended with one SPI
  fixture);
- the existing 17-row annotation inventories are UNTOUCHED (zero-edit).
The flip + doc updates land in the GREEN commit (the pilot's transition
note discipline), stated in both commit messages.

## 2. The superclass-reference name-resolution matrix (JLS 6.4.1/6.5 — per row)

Decision at each extends/implements-clause occurrence of the base's
spelling, for the clause form in force. The guards are the
Quartz/FLPATH-5124 machinery applied at the clause site:

| # | Binding form | javac binds | Result |
|---|---|---|---|
| 1 | Qualified spelling (`extends jakarta.servlet.http.HttpServlet`, `implements jakarta.jms.MessageListener`) | the named type | ADMIT when the FQN is in the row's canonical set; DECLINE otherwise (a qualified lookalike package never matches) |
| 2 | Simple + canonical single-type import | the import | ADMIT (resolveKnownFrameworkType import arm) |
| 3 | Simple + NONcanonical single-type import | the import | DECLINE (the import resolves first; binds elsewhere — ambiguity abstains empty) |
| 4 | Simple + same-CU namesake (member or top-level) | the namesake | DECLINE at the clause (shadows the import, JLS 6.4.1; the member guard `memberTypeShadowsImportFor` + top-level guard, the InheritedSuperclassResolution order) |
| 5 | Simple + same-package namesake (any position, unique) | the namesake | DECLINE unless it IS the canonical FQN (pathological same-package canonical — family decline, ledger 9) |
| 6 | Simple + inherited member namesake (single level, cross-file) | the inherited member | DECLINE (`inheritedMemberTypeShadowsImport` — the lived arm-B fabrication bug class) |
| 7 | Simple + on-demand import of a canonical package | possibly the canonical type | DECLINE — entry gates stay strict family-wide (#264's four pins; the marker channel does not exist for facts) |
| 8 | Simple + no import, no namesake, no wildcard | unresolvable | DECLINE (resolveReferenceType abstains) |
| 9 | Type-first-segment qualified spelling (`extends GreeterGrpc.GreeterImplBase`) | import-dependent | gRPC pattern row only: the §1.4 ruling; fixed-FQN rows DECLINE (never a canonical FQN) |
| 10 | Whitespace-qualified spelling | — | no occurrence (family residual, PLAN-250 §10.3) |
| 11 | Same-package CANONICAL file (`package jakarta.servlet.http;` declaring HttpServlet) | the same-package type | DECLINE (family-wide pathological, ledger 9) |

Pairwise interactions probed per row: namesake × import (rows 3/4 — the
import present vs absent), namesake × clause form (extends vs implements),
namesake × nesting (top-level subclass vs nested — the enclosing-chain
walk), wildcard × namesake (row 7 with each namesake present — the
wildcard never arms the gate regardless), qualified × lookalike (row 1
against a same-package `demo.HttpServlet`-style spelling), member-shape ×
clause (matched clause + wrong member shape declines; unmatched clause +
right member shape declines).

## 2.1 Cells — GENERATED per row (the mandatory trust mechanism)

`GeneratedSpiSuperTypeMatrixTest` (+ per-harness split if the lane budget
demands — the pilot's §2.1 batching fold governs): for EVERY SPI row ×
applicable axis, one named dynamic test with a fresh fixture root:

1. lookalike-decline (all rows): `demo/{Name}.java` same-package lookalike
   + usage with NO canonical import → 0 facts. RED today (nothing mints —
   these are POSITIVE-control RED for the admit axes' duals; the SPI
   surface mints nothing at all today, so every ADMIT axis is RED and
   every DECLINE axis is trivially green pre-GREEN — the RED discipline:
   the RED commit carries the generator + test-declared row specs; the
   ADMIT axes fail (0 facts minted today), the DECLINE axes pass (also 0
   facts); the receipt records both).
2. canonical-admit (all rows): jakarta import + real member shape → 1
   fact, POSSIBLE under observed metadata, callee `Type#member`,
   mechanism = member name.
3. javax-admit (rows with javax spellings).
4. qualified-admit (all rows): fully qualified clause spelling, no import.
5. same-CU-namesake-decline (all rows): canonical import + member/top-level
   namesake → 0 facts.
6. same-package-namesake-decline: same-package lookalike file, no import →
   0 facts (pre-GREEN trivially green; post-GREEN load-bearing).
7. inherited-namesake-decline: enclosing type's superclass contributes the
   namesake → 0 facts (the arm-B lived-bug class).
8. wildcard-decline: `import jakarta.servlet.http.*;` + simple spelling →
   0 facts (the #264 strict-gate pin, SPI edition).
9. member-shape cells (all rows): matched clause + (a) no own member,
   (b) wrong parameter type, (c) wrong arity, (d) inherited member only,
   (e) abstract type → 0 facts; own correctly-shaped member → 1 fact.
10. metadata ladder (one row): canonical fixture WITHOUT metadata
    observation → UNRESOLVED with the incomplete-metadata limitation;
    with → POSSIBLE (the #160 ladder cell).
11. quartz regression pins (migration, §1.6): the existing quartz cells
    stay green zero-edit; NEW pins assert the migrated gate's
    behavior-identity on the arm-A shadow gap (§1.6) — a lookalike
    member namesake at the implements clause of a Job impl STILL admits
    arm-A today (the gap) → the pin asserts today's behavior with a
    boundary comment + issue link, so closing the gap later fails
    loudly (the pin-the-miss discipline).

Per-kind harness: servlet/websocket/jms rows assert framework_entrypoint
facts; the gRPC pattern row (if ruled in) asserts its bounded member
selector; fixture-precondition rules per the pilot (§2.1's a/b/c):
per-cell roots, arm isolation (only the probed name is lookalike),
canonical-held siblings.

## 3. Boundary / residual ledger (decline-direction unless noted)

- Abstract-base classes and inherited entry methods: the Quartz shape
  gates decline abstract types; a concrete subclass does not inherit the
  row match (only the type's OWN clause is read) — a `Sub extends
  AbstractServlet extends HttpServlet` chain mints NOTHING for Sub's
  inherited doGet (one-level clause reading, the FLPATH-5124-family
  documented residual; multi-level inheritance is the recorded
  family-wide miss). False-silence, ledger'd, issue link #266 close-out.
- On-demand-import gate decline (row 7): family-wide, ledger 9; the SPI
  axis-8 cells pin it per row.
- The implements-clause shadow gap (arm-A quartz + the NEW implements
  rows): the NEW rows' engine CLOSES the gap for their own sites (the §2
  guards run at both clause forms); the MIGRATED quartz arm-A preserves
  today's gap behavior-identically and PINS it (§2.1 axis 11) — closing
  it is a follow-up behavior change, owner's call.
- Spring-Kafka/AWSSQS MessageListener, WebSocketSessionDecorator-style
  intermediates, Servlet 3.0 `@WebServlet` (annotation identity, the
  @ServerEndpoint analog), GenericServlet/Filter: not chartered;
  ledger'd in the revised hybrid entry with follow-up links.
- gRPC pattern trust (§1.4): admit-direction bounded by the
  two-segment pattern + POSSIBLE ceiling + limitation text; fallback =
  deferral (review ruling).
- The service() dispatch member: not a row member (container dispatch);
  documented in the servlet row's rationale.

## 4. TDD protocol and gates (AGENTS.md)

- **PLAN_266_01**: this plan (documentation-only commit; docs need no
  red-first cell).
- **Plan review**: fresh adversarial subagent (CodeRabbit-style,
  fact-grounded), full fact-check of §0 and every cell prediction
  against the tree; loop fresh reviewers until zero addressable
  findings and confidence >90%, else escalate to the owner.
- **RED_266_01**: the generated matrix + test-declared row specs +
  the consistency-test extensions that can land pre-production (the
  revised ledger entry + inventories CAN'T land pre-GREEN — the rows
  don't exist; the RED commit carries the generator and the SPI row
  SPECS in test code, the pilot's RED discipline). Receipt: the
  axis-prediction table's empirical result in the commit message.
- **GREEN_266_01**: production `SpiSuperTypeRegistry` + engine +
  fact channel + ledger flip + doc updates; generator reads production
  rows. Gates after (heavy-slot protocol): `make adapter-test` zero
  failures, `make java-lint` zero findings (PMD headroom on the new
  classes).
- **REFACTOR_266_01**: the quartz gate migration (§1.6) as its own
  behavior-identical commit under green tests.
- **REVIEW**: fresh adversarial implementation review (full-tree
  re-hunt of the clause-resolution class, prose-claim audit,
  pins-nothing audit); loop to IMPL-SOUND >90% or escalate.
- **EVIDENCE_266**: `make adapter-coverage` (85% floor) receipt;
  RESOLUTION-266; push, PR, `@coderabbitai full review`, disposition
  with receipts, PR watch — NOT merging without the owner's word.
