# PLAN-266 — Registry-b: SPI super-type rows (servlets, websockets, gRPC, MessageListener, Quartz migration; hybrids dispositioned)

Issue #266, carved from the #262 close-out (PR #263; ledger entry 1
`spi-super-type-surfaces`, RESOLUTION-262's follow-up ledger). Branch:
`issue-266-spi-super-type-rows`, based on origin/main `37fe0fe7`
(verified: `git rev-parse HEAD origin/main` agree post-reset, 2026-12-14;
the worktree initially branched from the pre-pilot parent `dcb79f4e` and was
reset to origin/main BEFORE any work — the pilot artifacts were absent from
the stale base).

CONFIDENCE: 0.86 post-round-2 (round 1: NEEDS-WORK 0.88, four MAJORs
folded; round 2: NEEDS-WORK 0.82, three MAJORs + five minors folded;
§0 verified clean line-by-line across both rounds). Round-2 folds:
(a) HEADER-mode guard composition is `memberTypeShadowsImportForHeader`
+ inherited walk + same-CU/same-package conditions — the body-scoped
guard is NEVER layered in (left-edge-inclusive, would reintroduce the
self-member over-decline); (b) member-parameter resolution is
OFFSET-AWARE (`resolveReferenceType(type, file, method.start())`, the
Quartz entryMethod precedent) — the offset-blind
`resolveKnownFrameworkType` would fabricate member matches at
body-scoped namesakes (new matrix row 14); (c) the enum/record kind
gate closes its two derived cells (enum-constant-body decline via the
FV11 discipline; implicit staticity acceptance); (d) the quartz pins
move to a dedicated registrar-fixture test class, the quartz rows are
excluded from the generated fact-axis loop, the new-metadata-id
producer dependency and the JMS double-mint overlap are stated
boundaries, and the ceiling machine-check lands as a NEW cell
(zero-edit preserved). The round-1 record: gRPC DEFERS to #267 (the
generated base's only stable member `bindService()` is `public final`
— an own-method selector can never match; fixed-FQN schema); the NEW
rows use javac-accurate header-scoped guards while the quartz
consult pins today's LEGACY forms behind an explicit guard-mode API;
the arm-A implements-clause gap is ADMIT/fabrication-direction.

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
  HttpServlet/Endpoint are EXTENDS; WebSocketHandler/JMS MessageListener/
  Quartz Job are IMPLEMENTS. A row whose base can be BOTH is expressed as
  two rows sharing the family id (the one-row-per-site-form discipline,
  PLAN-262 §1.1's round-3 finding 1).
- **The schema is FIXED-FQN only** (round-1 finding 4): no
  pattern/selector field. The gRPC surface (application-specific
  generated FQNs) CANNOT be expressed without a selector, and its only
  stable base member `bindService()` is `public final` in generated
  `*ImplBase` — an own-method member selector can never match it, so a
  pattern row would be silently inert (the primary AGENTS inert-field
  prohibition). gRPC therefore stays a LEDGER sub-entry routed to #267's
  call-site rows (§1.7), where `bindService()` CALL SITES are the honest
  evidence shape. A pattern-selector field is a future schema extension
  that must land WITH a row whose member selector provably mints.
- `frameworks` is a list of framework ids ("spring-boot", "quarkus"): the
  engine mints only when the active framework is in the row's list.
  jakarta/javax standard surfaces list both; Spring-specific bases
  (WebSocketHandler, QuartzJobBean) list spring-boot only.
- The row carries NO gate/co-annotation fields: every field above is
  consumed by the engine or the consistency tests (the pilot's
  inert-field discipline — if a future row needs a field, the field
  lands with it).

### 1.2 The engine (rows, never per-family scanners)

`SpiSuperTypeScanning` (new, one generic engine):

1. For each selected file, each declared type (the Quartz loop shape:
   `typeDeclarations` × `typeContaining`): skip anonymous owners
   (`isAnonymousOwner`, the k155 decline), skip local types (a local
   class's header sits inside a method block; JLS 6.3 scope makes the
   clause-matrix cells for locals vacuous by construction — the guards
   exclude locals too, TextLayer12:97/:120-126 — so the skip IS the
   derived cell, not a silent gap), skip abstract (the Quartz shape
   gate — abstract-base false-silence recorded §3), require
   static-member evidence when nested (JLS 8.5, the Quartz helper).
   KIND GATE (round-1 finding 5, closed by round-2 finding 3): EXTENDS
   rows accept kind "class" only (an enum cannot extend a class; a
   record cannot; an interface's `extends` lists interfaces, never a
   class). IMPLEMENTS rows accept class, enum, AND record — with BOTH
   derived cells closed in the same change: (a) ENUM-CONSTANT BODY
   methods are DECLINED: `TYPE_DECLARATION` has no enum-constant arm
   (State:19-20), so a method inside `FOO { ... }` attributes to the
   enum via `typeContaining` — the engine must apply the anonymous-body
   decline (`anonymousTypeContaining(file, declarationStart(...))` non-null
   → skip, the FV11 discipline) to every candidate member, pinning the
   decline; (b) IMPLICIT STATICITY: a nested enum/record is implicitly
   static (JLS 8.9/8.10) but `hasStaticMemberEvidence` accepts only
   the textual `static` modifier or interface enclosure
   (QuartzJobRegistrationScanning:252-259) — the static-member gate
   ACCEPTS enum/record kinds unconditionally (a nested
   `enum implements MessageListener` must not be silently
   false-declined). Interfaces DECLINE (an interface extending the
   contract is not a runtime instance; the concrete implementor
   matches in its own right — documented bounded call, one clause
   level).
2. Resolve the clause spelling(s) through the §2 matrix in one of TWO
   guard modes (the round-1 finding-2/3/6 ruling):
   - `HEADER` (the NEW rows): javac-accurate — the guard composition is
     `memberTypeShadowsImportForHeader` + the same-CU-top-level and
     same-package conditions + `inheritedMemberTypeShadowsImport`.
     The HEADER form ALONE covers both scope shapes (round-2 finding 1:
     for a SELF-member namesake its second conjunct
     `!ownerNestedInEnclosing(enclosing, owner)` kills the shadow —
     JDK-4901280, TextLayer12:170-189; for an ENCLOSING-chain member
     namesake both conjuncts hold and it fires). The body-scoped
     `memberTypeShadowsImportFor` is NEVER layered into HEADER mode —
     it is left-edge-inclusive (`owner == enclosing` keeps firing,
     TextLayer12:200-201) and would reintroduce the self-member
     over-decline, failing the axis-5 pin.
   - `LEGACY` (the quartz consult only, §1.6): today's exact forms —
     arm-B: the body-scoped `memberTypeShadowsImportFor` (fires on
     self-members — the documented over-decline, pinned §2.1 axis 11);
     arm-A: `implementsNamedInterface` verbatim (NO guards — the
     ADMIT-direction gap, pinned §2.1 axis 11).
   The implements-clause reader uses the depth-aware
   `topLevelKeywordIndex`/`keywordIndexAfter` machinery (the extends
   precedent) with `permits` termination — the existing
   `implementsNamedInterface`'s plain `keywordIndex` is preserved ONLY
   inside the LEGACY arm-A consult; the empirical probe list (§4
   RED_266_01) covers the reader's boundary shapes before GREEN.
3. A row matches when a clause spelling resolves to one of the row's
   `canonicalFqns` (fixed FQNs; a qualified spelling must EQUAL one).
4. The member selector: for the matched type, its OWN methods (the
   Quartz `declaringTypeOf` discipline) with `name` equal, parameter
   count equal, and each parameter resolving canonically to one of the
   member's expected FQNs — RESOLVER RULING (round-2 finding 2): the
   parameter resolution uses the OFFSET-AWARE `resolveReferenceType(
   type, file, method.start())` (the Quartz `entryMethod` precedent,
   QuartzJobRegistrationScanning:197-203, TextLayer21:21-33's lexical
   nested-type precedence at one source offset) checked against the
   member's canonical set — NEVER the offset-blind
   `resolveKnownFrameworkType` alone: a member/inherited namesake of a
   parameter type (a nested `class Message` inside the listener class)
   binds javac-side at the method position, and an import-only
   resolution would fabricate the member match (the lived bug class,
   now derived as matrix row 14). GENERIC STRIPPING RULING (round-1
   finding 7): `stripBalancedGenericArguments`
   (FrameworkLayer00:158) runs first, so `WebSocketMessage<?>` matches
   `WebSocketMessage` — the probe list verifies `<?>`, nested
   generics, and whitespace-qualified generics empirically. Inherited
   or differently-shaped overloads are not followed (documented
   false-silence, §3). Position-awareness is per-parameter (a method
   with reversed parameter order declines).
5. Emit `FrameworkEntrypointMethod` roots: kind = row family, mechanism
   = the member name, symbols = the resolved clause spelling + the
   member signature; consumed by the fact channel.

### 1.3 The fact channel

`BoundedFrameworkModelEntrypointFacts` gains `spiSuperTypeFacts(context,
scanner)` — the `listenerFacts` shape (the metadata-gated ladder via the
shared `entrypointFact` builder), added to `entrypointFacts`' assembly.
Fact kind `framework_entrypoint`; caller identity per row family ("servlet
container (HTTP service method dispatch)" etc.); evidence kind
`spi_super_type` with mechanism/kind attributes + the #160 channel:
`metadataId` per row (a NEW family id per row family —
"servlet-entrypoints", "websocket-endpoint-entrypoints",
"websocket-handler-entrypoints", "jms-message-listener-entrypoints"; the
quartz rows keep the EXISTING "spring-quartz-job-registrations" and are
EXCLUDED from this generic minting — their facts flow through
`quartzFacts` only, §1.6); the limitation text states the
runtime-container gap per family. Ceiling POSSIBLE when the family
metadata is observed, UNRESOLVED otherwise — never DEFINITE (the #160
table; provider-lane DEFINITE ladders are out of scope). GREEN TASK
(round-1 finding 8): the new family ids are added to the #160 ceiling
table in the BFMRF javadoc (:28-60) — the contract declaration surface
must move with the rows that consume it. PRODUCER DEPENDENCY (round-2
finding 4, stated boundary): `FrameworkMetadata` arrives only via the
external handoff document (AnalysisContextLoaderLayer06:103,
Loader03:129-138) — until the VPE handoff producer learns the new ids,
real-world scans observe none of them and every SPI fact stays
UNRESOLVED (the ladder's safe direction; unit/E2E fixtures declare the
ids directly, the quartz-fixture precedent). The follow-up producer
update is recorded in the resolution, not silently deferred.

### 1.4 The gRPC ruling (round-1 findings 1+4: DEFERRAL)

The gRPC surface stays a LEDGER sub-entry, routed to #267. Grounds:
(a) the base FQNs are application-specific (`GreeterGrpc.GreeterImplBase`),
  so fixed-FQN identity is impossible by construction, and a
  pattern/ends-with selector cannot be validated against a canonical
  set — the qualified spelling's first segment is itself a name subject
  to JLS 6.4.1 (round-1 finding 9: a lookalike `import other.GreeterGrpc;`
  rebinds the whole spelling), so the admit conditions would be
  trust-the-spelling with no canonical anchor;
(b) the member selector cannot mint: the generated base's only stable
  member `bindService()` is `public final` in `*ImplBase`, so an
  application subclass can never override it — the own-method
  discipline yields zero matches and the row would be silently inert
  (AGENTS's primary prohibition);
(c) the application's service methods are named by the generated
  `bindService()` CALL SITE (the DSL/registry-c shape), which is #267's
  chartered seam.
The revised ledger entry (§1.8) carries gRPC with the #267 link and
these grounds; a future pattern-selector schema extension must land
together with a member selector that provably mints.

### 1.5 The first rows

- **servlets** (EXTENDS): `jakarta.servlet.http.HttpServlet` +
  `javax.servlet.http.HttpServlet`; members doGet/doPost/doPut/doDelete/
  doHead/doOptions/doTrace ×(HttpServletRequest, HttpServletResponse —
  jakarta+javax sets per parameter); both frameworks. (service() is the
  container's own dispatch, not an application surface; bounded out,
  documented in the row rationale.)
- **websocket Endpoint** (EXTENDS): `jakarta.websocket.Endpoint` +
  `javax.websocket.Endpoint`; members onOpen(Session, EndpointConfig),
  onClose(Session, CloseReason), onError(Session, Throwable) — jakarta +
  javax parameter sets; both frameworks.
- **websocket handler** (IMPLEMENTS):
  `org.springframework.web.socket.WebSocketHandler`; members
  afterConnectionEstablished(Session), handleMessage(Session,
  WebSocketMessage — generic `<?>` stripped per §1.2 step 4),
  afterConnectionClosed(Session, CloseStatus), handleTransportError(
  Session, Throwable); spring-boot only.
- **JMS listener** (IMPLEMENTS): `jakarta.jms.MessageListener` +
  `javax.jms.MessageListener`; member onMessage(Message); both
  frameworks; accepts class/enum/record implementors (§1.2 step 1).
  (Spring-Kafka/AWSSQS MessageListener interfaces are NOT covered —
  distinct packages, separate rows if chartered; §3.)
- **quartz migration rows** (owned boundary, §1.6): `org.quartz.Job`
  (IMPLEMENTS, member execute(JobExecutionContext)) and
  `org.springframework.scheduling.quartz.QuartzJobBean` (EXTENDS,
  member executeInternal(JobExecutionContext)), spring-boot only —
  landed as REGISTRY DATA consulted by the existing gate in LEGACY
  guard mode; excluded from the generic fact minting.

### 1.6 The Quartz boundary migration (behavior-identical, zero-edit)

The two quartz rows land as REGISTRY DATA and `QuartzJobRegistrationScanning`'s
arm-A/B gate consults the engine's clause resolution in **LEGACY guard mode**
(§1.2 step 2): arm-B's consult reproduces `extendsQuartzJobBean` exactly
(body-scoped `memberTypeShadowsImportFor` + the inherited-namesake guard +
`resolveKnownFrameworkType` against the one-FQN set), arm-A's consult
reproduces `implementsNamedInterface` verbatim (NO guards — the
ADMIT-direction gap, round-1 finding 3). ARM PRECEDENCE (round-1 finding 6):
the arm-B-wins-when-both-match rule STAYS in the quartz scanner's own flow
(it consults the engine twice — the arm-B row first, arm-A only on arm-B
decline — so no engine precedence field exists); the engine is a clause
resolver, not a precedence engine. The registrar-site DISCOVERY
(`QuartzRegistrarSiteScanning.registrarSites`), the registrar matching
(`jobNameMatches`), and the `quartzFacts` evidence shape are UNTOUCHED
(#267's seam). The quartz facts keep their richer registrar evidence and DO
NOT gain a second fact through `spiSuperTypeFacts` — the quartz rows are
EXCLUDED from the generic fact minting (their facts flow through
quartzFacts only; the engine's row set for fact-minting is the non-quartz
rows). Existing quartz tests stay green zero-edit; the migration is
REFACTOR-grade (behavior-identical), landing under green tests as its own
commit. BOTH legacy gaps are pinned as cells with boundary comments +
issue links (§2.1 axis 11), so closing either is a loud, deliberate
behavior change:
- the arm-A implements-clause gap is ADMIT/fabrication-direction: a
  member/inherited namesake `Job` binds the clause under javac while the
  gate admits `org.quartz.Job` — fact-level fabrication still requires a
  `jobNameMatches` registrar hit (the bounded seam), but the GATE-level
  match is fabricated; the primary bug class per AGENTS, preserved ONLY
  under the zero-edit constraint, owner-noted at review;
- the arm-B self-member over-decline (body-scoped guard fires on the
  type's own member namesake; javac binds the import per JDK-4901280) is
  FALSE-SILENCE-direction, likewise preserved behavior-identically.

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
rationale naming RouterFunction→#267, gRPC service bases→#267 (the §1.4
deferral grounds: application-specific FQNs + the `final` bindService
member), @ApplicationPath's two halves, @ServerEndpoint's annotation
half, Spring-Kafka MessageListener, and the member-selector residuals
of §3). The independent required-surface
inventory in `ledgerCoversTheIndependentRequiredSurfaceInventory` moves
with it (one change, per its own contract). NEW machine checks (the
pilot's consistency-test extension pattern):
- `spiRowsMatchTheIndependentRowInventory` — the reviewed SPI row
  identity inventory (family/clause/simple-identity), exact match;
- SPI row well-formedness + the ceiling machine-check (every SPI row
  declares POSSIBLE; emitted SPI facts never exceed it — a NEW
  parallel cell in the NEW SPI consistency-test class, round-2
  finding 7: the existing
  `emittedFactsNeverExceedTheirRowsCeiling` is NOT edited, zero-edit
  preserved);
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
| 4a | Simple + SAME-CU MEMBER namesake in the type's OWN body, WITH canonical import | the IMPORT (JDK-4901280: the own header is outside the member's scope; the javac-probed `memberTypeShadowsImportForHeader` form, TextLayer12:170-189) | ADMIT under HEADER mode (the NEW rows — javac-accurate); DECLINE under LEGACY arm-B (the body-scoped guard fires on self-members — the preserved over-decline, pinned axis 11) |
| 4b | Simple + member namesake in an ENCLOSING type, or same-CU TOP-LEVEL namesake | the namesake | DECLINE (shadows the import, JLS 6.4.1/6.3 — the enclosing chain is in scope at the clause; `memberTypeShadowsImportFor` + top-level guard, the InheritedSuperclassResolution order) — both modes |
| 5 | Simple + same-package namesake (any position, unique) | the namesake | DECLINE unless it IS the canonical FQN (pathological same-package canonical — family decline, ledger 9) |
| 6 | Simple + inherited member namesake (single level, cross-file) | the inherited member | DECLINE (`inheritedMemberTypeShadowsImport` — the lived arm-B fabrication bug class) — both modes |
| 7 | Simple + on-demand import of a canonical package | possibly the canonical type | DECLINE — entry gates stay strict family-wide (#264's four pins; the marker channel does not exist for facts) |
| 8 | Simple + no import, no namesake, no wildcard | unresolvable | DECLINE (resolveReferenceType abstains) |
| 9 | LOCAL class declared type | n/a | vacuous by scope — local types are skipped (§1.2 step 1) and the guards exclude them (TextLayer12:97/:120-126); a local-class cell can never fire (JLS 6.3: the clause site's in-scope names are the file's, not the block's) — derived closed, not silently open |
| 10 | Type-first-segment qualified spelling (`extends Other.Base`) | import-dependent | DECLINE (never a canonical FQN — the fixed-FQN row cannot match; the gRPC shape this used to cover is deferred, §1.4) |
| 11 | Whitespace-qualified spelling | — | no occurrence (family residual, PLAN-250 §10.3) |
| 12 | Same-package CANONICAL file (`package jakarta.servlet.http;` declaring HttpServlet) | the same-package type | DECLINE (family-wide pathological, ledger 9) |
| 13 | ENUM/RECORD implementor (`enum X implements MessageListener`) | the interface | ADMIT for IMPLEMENTS rows (§1.2 step 1's kind gate; implicit staticity accepted); EXTENDS rows: impossible (enums/records cannot extend a class) — derived closed. Two derived subcells: (13a) enum-constant body methods DECLINE (anonymous-body decline, the FV11 discipline); (13b) nested enum/record staticity is implicit — accepted without the textual modifier |
| 14 | METHOD-PARAMETER position: a member/inherited namesake of the parameter type inside the matched type (`class Message` nested in the listener), with the canonical import present | the namesake (JLS 6.3 body scope at the method position) | DECLINE — the offset-aware `resolveReferenceType(type, file, method.start())` resolves the namesake first (TextLayer21 lexical precedence); an import-only resolution would FABRICATE the member match (the lived bug class; round-2 finding 2) |

Pairwise interactions probed per row: namesake × import (rows 3/4 — the
import present vs absent), namesake × clause form (extends vs implements),
namesake × nesting (top-level subclass vs nested — the enclosing-chain
walk), SELF-member × guard mode (row 4a: HEADER admits, LEGACY arm-B
declines — the mode split IS the interaction), wildcard × namesake (row 7
with each namesake present — the wildcard never arms the gate
regardless), qualified × lookalike (row 1 against a same-package
`demo.HttpServlet`-style spelling), member-shape × clause (matched
clause + wrong member shape declines; unmatched clause + right member
shape declines), kind × clause (enum/record implementor admits on
IMPLEMENTS rows, row 13).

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
5. same-CU-namesake-decline (all rows): canonical import + member in an
   ENCLOSING type / same-CU top-level namesake → 0 facts. Plus the
   SELF-member header-scope PIN (row 4a, HEADER mode): canonical import
   + a member namesake in the type's OWN body → ADMITS (1 fact) — green
   only after GREEN (the JDK-4901280 pin; RED-exempt as a
   documented-behavior cell, noted in the commit message).
6. same-package-namesake-decline: same-package lookalike file, no import →
   0 facts (pre-GREEN trivially green; post-GREEN load-bearing).
7. inherited-namesake-decline: enclosing type's superclass contributes the
   namesake → 0 facts (the arm-B lived-bug class).
8. wildcard-decline: `import jakarta.servlet.http.*;` + simple spelling →
   0 facts (the #264 strict-gate pin, SPI edition).
9. member-shape cells (all rows): matched clause + (a) no own member,
   (b) wrong parameter type, (c) wrong arity, (d) inherited member only,
   (e) abstract type → 0 facts; own correctly-shaped member → 1 fact;
   (f) generic parameter spelling (`WebSocketMessage<?>`) → 1 fact (the
   §1.2 step-4 stripping ruling, empirically probed); (g)
   parameter-position namesake (row 14): a nested `class Message` in
   the listener with the canonical import present → 0 facts (the
   offset-aware resolver declines); (h) enum-constant body member →
   0 facts (row 13a); (i) nested enum/record implementor → 1 fact
   (row 13b's implicit staticity).
10. metadata ladder (one row): canonical fixture WITHOUT metadata
    observation → UNRESOLVED with the incomplete-metadata limitation;
    with → POSSIBLE (the #160 ladder cell).
11. quartz regression pins (round-2 finding 5): a DEDICATED NEW test
    class (e.g. `QuartzSpiMigrationPinTest`) with registrar-site
    fixtures (the `quartzJobEntrypoints` early-return on empty sites
    means the pin harness MUST build a registrar @Bean seam — the
    existing e2e quartz fixture shape), zero-edit preserved; the
    existing quartz cells stay green zero-edit. The pins assert the
    migrated gate's behavior-identity on BOTH legacy gaps — (a) the
    arm-A shadow gap: a member/inherited namesake `Job` at the
    implements clause of a Job impl STILL admits arm-A today
    (ADMIT-direction, the fabrication gap); (b) the arm-B self-member
    over-decline: a `QuartzJobBean` member namesake in the type's own
    body STILL declines arm-B today (FALSE-SILENCE-direction). Both
    pins assert today's behavior with boundary comments + issue links,
    so closing either gap later fails loudly (the pin-the-miss
    discipline). The TWO QUARTZ ROWS are EXCLUDED from the generated
    fact-axis loop (they are LEGACY-consult registry data, §1.6 — the
    loop's rows() covers the four fact-minting families only).

Per-kind harness: servlet/websocket/jms rows assert framework_entrypoint
facts; fixture-precondition rules per the pilot (§2.1's a/b/c):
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
- The quartz legacy gaps (round-1 finding 3 relabel): the MIGRATED
  arm-A implements-clause gap is ADMIT/fabrication-direction (a namesake
  binds the clause under javac while the gate admits org.quartz.Job —
  fact-level fabrication bounded by the registrar seam), and the
  arm-B self-member over-decline is FALSE-SILENCE-direction; both
  preserved behavior-identically under the zero-edit constraint and
  pinned (§2.1 axis 11) — closing either is a follow-up behavior
  change, owner's call. The NEW rows' engine runs HEADER mode and
  closes both shapes for its own sites.
- Spring-Kafka/AWSSQS MessageListener, WebSocketSessionDecorator-style
  intermediates, Servlet 3.0 `@WebServlet` (annotation identity, the
  @ServerEndpoint analog), GenericServlet/Filter, service() overrides
  (container dispatch): not chartered or bounded out; ledger'd in the
  revised hybrid entry with follow-up links / row rationales.
- JMS double-mint overlap (round-2 finding 6): a class implementing
  `jakarta.jms.MessageListener` whose `onMessage` ALSO carries
  `@JmsListener` mints two framework_entrypoint facts (listenerFacts +
  spiSuperTypeFacts, distinct ids via kind/mechanism) — DOCUMENTED as
  legitimate dual evidence (two independent declaration forms of the
  same runtime entrypoint), not deduped; the fact-id namespace keeps
  them distinct by mechanism.
- Record-header pseudo-method residue (round-2 finding 8): the METHOD
  regex matches `record X(...)` as a method named `X`
  (State:22-23) — harmless for the landed member selectors (no member
  is named like a type); boundary comment in the engine, revisited if
  a future row's member name can collide with a type name.
- gRPC service bases: DEFERRED to #267 (§1.4) — the revised hybrid
  ledger entry carries the grounds (application-specific FQNs, the
  `final` bindService member, the call-site evidence shape).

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
  EMPIRICAL BOUNDARY PROBES (round-1 finding 7, AGENTS
  boundary-conditions rule — scratch probes OUTSIDE the tree, before
  GREEN, receipts in the commit message): (a) the implements-clause
  reader's index arithmetic on empty/single-char/prefix-suffix-overlap
  headers (`implements` absent, `permits` adjacent, annotation arguments
  containing the words); (b) generic parameter stripping
  (`WebSocketMessage<?>`, nested `Map<String,List<X>>`, whitespace
  forms) through `stripBalancedGenericArguments` +
  `resolveKnownFrameworkType`; (c) the depth-aware `topLevelKeywordIndex`
  on headers whose type-parameter bounds precede the clause.
- **GREEN_266_01**: production `SpiSuperTypeRegistry` + engine +
  fact channel + the #160 ceiling-table rows for the new family ids +
  ledger flip + doc updates; generator reads production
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
