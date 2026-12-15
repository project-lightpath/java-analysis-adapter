# PLAN-266 — Registry-b: SPI super-type rows (servlets, websockets, gRPC, MessageListener, Quartz migration; hybrids dispositioned)

Issue #266, carved from the #262 close-out (PR #263; ledger entry 1
`spi-super-type-surfaces`, RESOLUTION-262's follow-up ledger). Branch:
`issue-266-spi-super-type-rows`, based on origin/main `37fe0fe7`
(verified: `git rev-parse HEAD origin/main` agree post-reset, 2026-12-14;
the worktree initially branched from the pre-pilot parent `dcb79f4e` and was
reset to origin/main BEFORE any work — the pilot artifacts were absent from
the stale base).

CONFIDENCE: 0.91 post-round-7 (rounds 1-6: 0.88/0.82/0.78/0.90/0.82/
0.80 → all folded; round 7: NEEDS-WORK 0.86 → one MAJOR + two minors
folded, and the round-7 reviewer pre-certifies the folded plan
READY-FOR-RED; the wildcard-exclusion mechanism verified implementable
and contradiction-free — importedTypes is structurally blind to
wildcards, the qualified admit path is upstream of the on-demand arms,
and the LEGACY consults are untouched). Round-7 folds: (a) the
wildcard exclusion is CLAUSE-scoped; the member-PARAMETER position
KEEPS the composite resolver's on-demand arm (javac-accurate when the
stub tree is visible, family-bounded by row 15, the quartz entryMethod
precedent) — pinned by axis 9(n); (b) matrix row 5's operative
sentence aligned with row 12 (same-package canonical is a family
DECLINE); (c) axis 8 states the stub-tree precondition that makes the
pin load-bearing. Round-6 folds: (a) the WILDCARD EXCLUSION is
named and mechanized — the NEW rows admit simple clause spellings
ONLY through the single-type-import arm (`importedTypes`-only, the
#264 annotation-adapter discipline transplanted to type references;
the on-demand arms of resolveReferenceType/resolveContractType are
explicitly excluded; axis 8 pins it) — without this sentence every
in-tree primitive would ARM the wildcard under the axis-8 fixture's
compiling condition; (b) row 4b's mechanism cell reworded per HEADER
mode's wiring; (c) the scanner facade seam is named
(`SourceMetadataScanner.spiSuperTypeEntrypoints(framework)` →
`SpiSuperTypeScanning`, the :88-90/:105-107 pattern); (d) row 16's
uppercase parenthetical corrected (uppercase package segments are
LEGAL Java — the decline is the resolver's lowercase-initial rule,
not illegality); (e) the three new test classes are named
(GeneratedSpiSuperTypeMatrixTest, SpiSuperTypeConsistencyTest,
QuartzSpiMigrationPinTest) and pinned to the default (non-sootup)
surefire lane. Round-5 folds stand: the qualified-parameter cell is a
POSITIVE pin (the offset-blind fallback ADMITS lowercase-initial
qualified spellings, TextLayer14:67-68); §0 distinguishes the
REQUIRED-SURFACE inventory (moves with the flip) from the
ANNOTATION-row inventories (zero-edit); the modifier gate cites the
METHOD-side block (`MethodInfo.annotationBlock()`, TextLayer13:33-44).
Round-4 folds stand: the enum-constant-body decline REUSES the
existing anonymous-range machinery (`appendEnumConstantBodyRanges`,
TextLayer15:161/:188-239; pinned by K59-K65/K71/P2.2e); the
MODIFIER GATE (private/static non-override members decline, matrix
row 18, axis 9(m); `final` stays admitted); the family binding is
STRUCTURAL (pass-through named for `java.lang.Throwable`;
single-spelling degradation stated); the six family strings pinned
(servlet, websocket-endpoint, websocket-handler, jms-listener,
quartz-job, quartz-job-bean — six rows, six families); the
dual-stub fixture precondition stated; `service()` visibly
dispositioned. Earlier rulings stand: gRPC DEFERS to #267
(`bindService()` is final); the NEW rows use javac-accurate HEADER
guards (`memberTypeShadowsImportForHeader` + inherited walk +
same-CU/same-package conditions) while the quartz consult pins
today's LEGACY forms behind an explicit guard-mode API; the arm-A
implements-clause gap is ADMIT/fabrication-direction;
member-parameter resolution is OFFSET-AWARE and FAMILY-BOUND (matrix
rows 14-16); the implements reader enumerates all clause elements
(row 17).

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
  entry this issue flips; `EntrySurfaceCoverageLedgerTest` carries the
  REQUIRED-SURFACE inventory that must move with the flip
  (`ledgerCoversTheIndependentRequiredSurfaceInventory`, :162-174);
  the ANNOTATION-row inventories
  (`registryRowsMatchTheIndependentRowInventory` :91-118,
  `registryRowsAreWellFormedAndUnique` :126-150 — annotation rows
  only) and `emittedFactsNeverExceedTheirRowsCeiling` (:192-213) are
  ZERO-EDIT constraints on this issue: the flip renames one surface id
  in the required set and touches nothing they assert.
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
   KIND GATE (round-1 finding 5, closed by rounds 2-4): EXTENDS
   rows accept kind "class" only (an enum cannot extend a class; a
   record cannot; an interface's `extends` lists interfaces, never a
   class). IMPLEMENTS rows accept class, enum, AND record — with the
   derived cells closed in the same change: (a) ENUM-CONSTANT BODY
   methods are DECLINED by EXISTING machinery (round-4 finding 1,
   superseding round 3's new-detector design): `extractAnonymousTypes`
   ends with `appendEnumConstantBodyRanges` (TextLayer15:161), whose
   `scanEnumConstantList` (TextLayer15:188-239) is already the JLS 8.9
   constants-region detector — literal-masked, comment-stripped
   (FileExtracts:211), depth/paren-aware to the first `;`, constant
   bodies jumped via `matchingDelimiter`. `computeTypeContaining`
   short-circuits on `anonymousTypeContaining` (TextLayer16:54-65) →
   the ANONYMOUS_OWNER marker → step 1's own `isAnonymousOwner` skip
   declines every constant-body method; pinned by the existing K59-K65/
   K71/P2.2e cells (FrameworkEntrypointFactsTest:8583-9611,
   :13482-13520). One scratch receipt proves the abstention fires for
   the new rows' shapes; NO new detector is built. The double-mint
   subcell falls out: an enum-level `onMessage` PLUS a constant-body
   override mints exactly ONCE (only the enum-level member survives
   the existing abstention); (b) IMPLICIT STATICITY: a nested
   enum/record is implicitly static (JLS 8.9/8.10) but
   `hasStaticMemberEvidence` accepts only the textual `static`
   modifier or interface enclosure (QuartzJobRegistrationScanning:
   252-259) — the static-member gate ACCEPTS enum/record kinds
   unconditionally. (An enum body with no top-level `;` cannot
   legally declare own members — JLS 8.9 — so the no-`;` shape needs
   no residual; the round-3 "declines every member" line is vacuous
   and dropped.) Interfaces DECLINE (an interface extending the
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
   WILDCARD EXCLUSION (round-6 finding 1, the row-7 mechanism): the
   NEW rows admit a SIMPLE clause spelling ONLY through the
   single-type-import arm (and a QUALIFIED spelling through the
   canonical-equality arm) — the ON-DEMAND arms of
   `resolveReferenceType`/`resolveContractType` (TL14:82-88) are
   EXPLICITLY EXCLUDED at entry gates: the clause resolution performs
   an explicit `importedTypes`-only check (the #264 annotation-adapter
   discipline transplanted to type references), because every in-tree
   resolution primitive would otherwise ARM the wildcard once the
   canonical stub tree is among the selected files (exactly the axis-8
   fixture's compiling condition). Axis 8 is the pin; the #264
   family-wide strict-gate policy carries over verbatim.
3. A row matches when a clause spelling resolves to one of the row's
   `canonicalFqns` (fixed FQNs; a qualified spelling must EQUAL one)
   under the step-2 guard composition and wildcard exclusion.
4. The member selector: for the matched type, its OWN methods (the
   Quartz `declaringTypeOf` discipline) with `name` equal, parameter
   count equal, and each parameter resolving canonically to one of the
   member's expected FQNs — MODIFIER GATE (round-4 finding 2): a
   `private` or `static` same-signature own method is NOT an override
   (javac: a new method / hiding; the container never dispatches it),
   so the selector declines `private` and `static` candidates
   (`hasModifier` on the candidate's `MethodInfo.annotationBlock()` —
   the METHOD-side block spanning modifiers and annotations,
   TextLayer13:33-44, with `hasModifier` at TextLayer12:239; the
   QuartzJobRegistrationScanning:108 pointer is TYPE-side only
   (`typeAnnotationBlock` extracts the region BEFORE the start offset,
   TextLayer11:102-109 — applied to `method.start()` it reads
   whitespace and the gate would never fire), round-5 finding 3);
   `final` stays
   admitted (a final override still dispatches) — matrix row 18, the
   same non-override fabrication class as row 15's cross-spelling
   overload. FAMILY BINDING (round-3 finding 2, structurally defined
   round-4 finding 3): paired spellings = the row's `canonicalFqns`
   share a suffix after the FIRST segment (jakarta.*/javax.* is the
   only pairing shape among the landed rows); the matched clause FQN's
   family (its first segment) intersects each parameter's expected-FQN
   set: jakarta-clause matches bind paired parameters to jakarta.*
   spellings only, javax likewise; a parameter whose expected FQNs'
   first segment matches NEITHER of the row's paired first segments
   passes through UNCHANGED (the concrete case: `java.lang.Throwable`
   in `onError`/`handleTransportError` — an empty intersection must
   not make the member unimplementable); a single-spelling row
   (WebSocketHandler) has no pairing, so the filter trivially passes.
   Otherwise a legal `doGet(javax..., jakarta...)` CROSS-SPELLING
   OVERLOAD would fabricate a member match, the primary bug class.
   RESOLVER RULING (round-2 finding 2): the parameter resolution uses
   the OFFSET-AWARE `resolveReferenceType(
   type, file, method.start())` (the Quartz `entryMethod` precedent,
   QuartzJobRegistrationScanning:197-203, TextLayer21:21-33's lexical
   nested-type precedence at one source offset) checked against the
   family-bound set — NEVER the offset-blind `resolveKnownFrameworkType`
   alone: a member/inherited namesake of a parameter type (a nested
   `class Message` inside the listener class) binds javac-side at the
   method position, and an import-only resolution would fabricate the
   member match (matrix row 14). GENERIC STRIPPING (round-3 finding 4,
   ordering corrected): `resolveReferenceType` strips balanced generic
   arguments INTERNALLY (TextLayer21:22) and `parameters()` already
   strips parameter annotations (TextLayer19:181-183) — no external
   pre-strip is required; `WebSocketMessage<?>` matches through the
   offset-aware resolver directly, and the probe list exercises the
   END-TO-END chain (`parameters()` → `resolveReferenceType`), not
   `resolveKnownFrameworkType`. Inherited or differently-shaped
   overloads are not followed (documented false-silence, §3).
   Position-awareness is per-parameter (a method with reversed
   parameter order declines). WILDCARD SCOPE (round-7 finding 1): the
   wildcard exclusion is CLAUSE-resolution-scoped; the
   member-PARAMETER position KEEPS the composite resolver's on-demand
   arm (TL14:82-88) — javac-accurate when the stub tree is visible,
   family-bounded against cross-family shapes by row 15, and the
   quartz entryMethod precedent's exact behavior. Axis 9(n) pins it:
   canonical single-type clause import + wildcard parameter import +
   simple parameter spellings → 1 fact. Axis 9(o) pins row 21:
    `doPost(HttpServletRequest request[], ...)` → 0 facts (the
    parser-seam normalization); the type-side control
    (`HttpServletRequest[] request` → 0 facts via the resolver's array
    arm) rides the same cell.
5. Emit `FrameworkEntrypointMethod` roots: kind = row family, mechanism
   = the member name, symbols = the resolved clause spelling + the
   member signature; consumed by the fact channel.

### 1.3 The fact channel

`BoundedFrameworkModelEntrypointFacts` gains `spiSuperTypeFacts(context,
scanner)` — the `listenerFacts` shape (the metadata-gated ladder via the
shared `entrypointFact` builder), added to `entrypointFacts`' assembly.
SCANNER FACADE (round-6 finding 3, the :88-90/:105-107 pattern):
`SourceMetadataScanner` gains the facade method
`spiSuperTypeEntrypoints(framework)` delegating to
`SpiSuperTypeScanning.spiSuperTypeEntrypoints(this, framework)` — the
`messageListenerMethods`/`quartzJobEntrypoints` shape.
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

### 1.5 The first rows (SIX rows, SIX families — the inventory strings
pinned, round-4 finding 5; one family id per row in the landed set)

- **servlet** (family `"servlet"`, EXTENDS):
  `jakarta.servlet.http.HttpServlet` +
  `javax.servlet.http.HttpServlet`; members doGet/doPost/doPut/doDelete/
  doHead/doOptions/doTrace ×(HttpServletRequest, HttpServletResponse —
  jakarta+javax sets per parameter); both frameworks. `service()` is
  deliberately NOT a row member: it is inherited from HttpServlet
  verbatim and is the CONTAINER's own dispatch entry (an application
  override of the two-arg service is a real dispatch-reached surface,
  bounded out as container dispatch — visibly dispositioned here, in
  §3, and in the revised ledger rationale per round-4 finding 6, not
  silently dropped).
- **websocket endpoint** (family `"websocket-endpoint"`, EXTENDS):
  `jakarta.websocket.Endpoint` +
  `javax.websocket.Endpoint`; members onOpen(Session, EndpointConfig),
  onClose(Session, CloseReason), onError(Session, Throwable — the
  pass-through `java.lang.Throwable` case, §1.2 step 4) — jakarta +
  javax parameter sets; both frameworks.
- **websocket handler** (family `"websocket-handler"`, IMPLEMENTS):
  `org.springframework.web.socket.WebSocketHandler`; members
  afterConnectionEstablished(WebSocketSession), handleMessage(
  WebSocketSession, WebSocketMessage — generic `<?>` stripped per
  §1.2 step 4), afterConnectionClosed(WebSocketSession, CloseStatus),
  handleTransportError(WebSocketSession, Throwable); spring-boot only;
  single-spelling row (no family pairing — the filter trivially
  passes).
- **JMS listener** (family `"jms-listener"`, IMPLEMENTS):
  `jakarta.jms.MessageListener` +
  `javax.jms.MessageListener`; member onMessage(Message); both
  frameworks; accepts class/enum/record implementors (§1.2 step 1).
  (Spring-Kafka/AWSSQS MessageListener interfaces are NOT covered —
  distinct packages, separate rows if chartered; §3.)
- **quartz job** (family `"quartz-job"`, IMPLEMENTS): `org.quartz.Job`,
  member execute(JobExecutionContext), spring-boot only — REGISTRY
  DATA consulted by the existing gate in LEGACY guard mode (§1.6);
  excluded from the generic fact minting.
- **quartz job bean** (family `"quartz-job-bean"`, EXTENDS):
  `org.springframework.scheduling.quartz.QuartzJobBean`, member
  executeInternal(JobExecutionContext), spring-boot only — the same
  LEGACY-consult disposition.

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
  AnnotationSurfaceRow candidate (`jakarta.ws.rs.ApplicationPath` +
  `javax.ws.rs.ApplicationPath` — the annotation identities; the
  separate `extends jakarta.ws.rs.core.Application` subclass
  requirement stays its own clause of the same follow-up) — a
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
  identity inventory (family/clause/simple-identity, exact match,
  covering ALL SIX rows — the four fact-minting families AND the two
  quartz rows, so a renamed QuartzJobBean row fails loudly too; round-3
  finding 5). LEDGER ENTRY 7's rationale text moves with the REFACTOR
  migration (the contract that comments and behavior move together):
  it re-names the identity source as the registry rows consulted in
  LEGACY mode, keeping the registrar-seam boundary sentence intact;
- SPI row well-formedness + the ceiling machine-check (every SPI row
  declares POSSIBLE; emitted SPI facts never exceed it — a NEW
  parallel cell in the NEW `SpiSuperTypeConsistencyTest` class,
  round-2 finding 7 / round-6 finding 5: the existing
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
| 4b | Simple + member namesake in an ENCLOSING type, or same-CU TOP-LEVEL namesake | the namesake | DECLINE — enclosing-chain members: `memberTypeShadowsImportForHeader` (its enclosing-chain arm); same-CU-top-level/same-package namesakes: the importedTypes-only wildcard-exclusion arm declines the simple spelling mechanically (impl-review round 1, finding 1: the header guard structurally cannot fire on a top-level namesake; with a canonical single-type import the same-CU shape is illegal Java, and same-package loses to the import per JLS 6.4.1 — every legal input declines correctly); LEGACY arm-B: `memberTypeShadowsImportFor` |
| 5 | Simple + same-package namesake (any position, unique) | the namesake | DECLINE — including when the namesake IS the canonical FQN (pathological same-package canonical, row 12, family decline per ledger 9; the importedTypes-only discipline declines the simple spelling mechanically regardless) |
| 6 | Simple + inherited member namesake (single level, cross-file) | the inherited member | DECLINE (`inheritedMemberTypeShadowsImport` — the lived arm-B fabrication bug class) — both modes |
| 7 | Simple + on-demand import of a canonical package | possibly the canonical type | DECLINE — the §1.2 step-2 wildcard exclusion: the NEW rows admit simple spellings ONLY through the single-type-import arm (`importedTypes`-only; the on-demand arms of resolveReferenceType/resolveContractType are excluded at entry gates, #264's strict-gate policy transplanted to type references; axis 8 pins it) |
| 8 | Simple + no import, no namesake, no wildcard | unresolvable | DECLINE (resolveReferenceType abstains) |
| 9 | LOCAL class declared type | n/a | vacuous by scope — local types are skipped (§1.2 step 1) and the guards exclude them (TextLayer12:97/:120-126); a local-class cell can never fire (JLS 6.3: the clause site's in-scope names are the file's, not the block's) — derived closed, not silently open |
| 10 | Type-first-segment qualified spelling (`extends Other.Base`) | import-dependent | DECLINE (never a canonical FQN — the fixed-FQN row cannot match; the gRPC shape this used to cover is deferred, §1.4) |
| 11 | Whitespace-qualified spelling | — | no occurrence (family residual, PLAN-250 §10.3) |
| 12 | Same-package CANONICAL file (`package jakarta.servlet.http;` declaring HttpServlet) | the same-package type | DECLINE (family-wide pathological, ledger 9) |
| 13 | ENUM/RECORD implementor (`enum X implements MessageListener`) | the interface | ADMIT for IMPLEMENTS rows (§1.2 step 1's kind gate; implicit staticity accepted); EXTENDS rows: impossible (enums/records cannot extend a class) — derived closed. Derived subcells: (13a) enum-constant body methods DECLINE via the EXISTING anonymous-range machinery (`appendEnumConstantBodyRanges`, TextLayer15:161/:188-239 — literal-masked, depth/paren-aware; the ANONYMOUS_OWNER marker hits step 1's `isAnonymousOwner` skip; pinned by K59-K65/K71/P2.2e); the enum-level member + constant-body override shape mints exactly ONCE; (13b) nested enum/record staticity is implicit — accepted without the textual modifier |
| 14 | METHOD-PARAMETER position: a member/inherited namesake of the parameter type inside the matched type (`class Message` nested in the listener), with the canonical import present | the namesake (JLS 6.3 body scope at the method position) | DECLINE — the offset-aware `resolveReferenceType(type, file, method.start())` resolves the namesake first (TextLayer21 lexical precedence); an import-only resolution would FABRICATE the member match (the lived bug class; round-2 finding 2) |
| 15 | CROSS-SPELLING OVERLOAD (`extends jakarta HttpServlet` + `doGet(javax..., jakarta...)`) | the overload — javac treats it as a NEW method, never an override; the container never dispatches it | DECLINE — the FAMILY BINDING (§1.2 step 4) intersects the parameter set with the matched clause FQN's package family (round-3 finding 2) |
| 16 | QUALIFIED PARAMETER spelling, no import (`onMessage(jakarta.jms.Message m)`) | the named type | ADMIT (round-5 finding 1, inverted): the composite `resolveReferenceType` falls through to the offset-blind arm whose qualified-spelling rule returns the normalized FQN whenever the first character is lowercase (TextLayer14:67-68) — `jakarta.*`/`javax.*`/`org.*` all qualify, so the member match is javac-correct (a qualified spelling is unambiguous). A positive PIN cell (1 fact) names the fallback arm. An uppercase-initial qualified spelling abstains through the resolver's own lowercase-initial rule (TL14:67-68) and declines via row 10 when the first segment is a type name — no residual (round-6 finding 4: uppercase package segments are LEGAL Java; the decline is the resolver's condition, not illegality) |
| 17 | MULTI-INTERFACE implements clause (`implements Job, Serializable` / `implements A, B<C, D>`) | each clause element separately | the reader enumerates ALL clause elements (FrameworkLayer01:83's `typeNames` discipline, unlike the extends single-element read); cell pins admit-on-the-matching-element and decline-on-the-other (round-3 finding 6) |
| 18 | PRIVATE/STATIC same-signature own member (`private doGet(...)`, `static onMessage(...)`) | a NEW method / hiding — javac never treats it as an override; the container never dispatches it | DECLINE — the modifier gate (§1.2 step 4, round-4 finding 2; the same non-override fabrication class as row 15). `final` stays admitted (a final override dispatches) |
| 19 | BOTH-namespace implementor (`implements jakarta.jms.MessageListener, javax.jms.MessageListener`, both overloads declared) | each namespace's interface separately | ADMIT BOTH — every canonical clause match returns; each namespace's callback family evaluated separately (§5 CR-3; a mixed-namespace overload still declines via the family binding) |
| 20 | QUALIFIED spelling whose FIRST SEGMENT is type-bound (a top-level/member/inherited `class jakarta`, a same-package `jakarta.java`, `import demo.jakarta;`) | the member/package-named type — the whole spelling is a member-qualified name | DECLINE — the §5 CR-4 guard: ANY type binding of the first segment declines (enclosing-chain, inherited, same-CU-top-level, same-package, importedTypes non-empty); the ordinary qualified spelling stays admitted |
| 21 | NAME-SIDE array dimensions (`doPost(HttpServletRequest request[], ...)`) | an array overload — never the scalar callback | DECLINE — the §5 CR-5 TextLayer19 normalization folds name-side dims into the type for every consumer; type-side dims already decline via the resolver's array arm |
| 22 | METHOD TYPE-PARAMETER binder (`<HttpServletRequest> void doPost(HttpServletRequest ...)`) | the type variable — in scope through the declaration, JLS 6.3 | DECLINE — the §5 CR-6 short-circuit at the TL21 seam, defeating both resolution arms; the enclosing-type type-parameter shapes join this row |
| 23 | CLASS/ENCLOSING-CLASS TYPE-PARAMETER binder at the clause (`class Foo<jakarta> implements jakarta...`, `class X<MessageListener>` + import) | uncompilable — implementing/extending a type variable is an error | Derived-closed illegal-input residual (the row-4b class); documented, optionally guardable via enclosingTypeParameterNames |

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
   + usage with NO canonical import → 0 facts. Trivially green today
   (nothing mints — the suite is RED via the admit axes' duals; the SPI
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
   0 facts, WITH the canonical stub package among the fixture's
   selected files (the compiling condition; without it the cell pins
   nothing — `onDemandImportedTypes` finds no candidate) — the #264
   strict-gate pin, SPI edition.
9. member-shape cells (all rows): matched clause + (a) no own member,
   (b) wrong parameter type, (c) wrong arity, (d) inherited member only,
   (e) abstract type → 0 facts; own correctly-shaped member → 1 fact;
   (f) generic parameter spelling (`WebSocketMessage<?>`) → 1 fact (the
   §1.2 step-4 stripping, empirically probed end-to-end); (g)
   parameter-position namesake (row 14): a nested `class Message` in
   the listener with the canonical import present → 0 facts (the
   offset-aware resolver declines); (h) enum-constant body member →
   0 facts (row 13a's EXISTING anonymous-range abstention; plus the
   enum-level-member + constant-body-override shape → exactly 1 fact);
   (i) nested enum/record implementor → 1 fact (row 13b's implicit
   staticity); (j) cross-spelling overload (row 15): jakarta clause +
   mixed javax parameter → 0 facts (the family binding); (k) qualified
   parameter spelling with no import (row 16) → 1 fact (a POSITIVE
   pin: the offset-blind fallback's qualified arm admits
   lowercase-initial packages, TextLayer14:67-68 — the pin names the
   arm so a future resolver change moves the cell); (l) multi-interface
   clause (row 17): the matching element
   admits while a sibling non-matching element declines; (m)
   private/static same-signature member (row 18) → 0 facts each
   (final stays admitted — one subcell asserts 1 fact); (n)
   wildcard-imported parameter (round-7 finding 1): canonical
   single-type clause import + wildcard parameter import + simple
   parameter spellings → 1 fact (the parameter position KEEPS the
   composite on-demand arm — clause-scoped exclusion only).
10. metadata ladder (one row): canonical fixture WITHOUT metadata
    observation → UNRESOLVED with the incomplete-metadata limitation;
    with → POSSIBLE (the #160 ladder cell).
11. quartz regression pins (round-2 finding 5): the DEDICATED NEW test
    class `QuartzSpiMigrationPinTest` (round-6 finding 5) with
    registrar-site fixtures (the `quartzJobEntrypoints` early-return on
    empty sites means the pin harness MUST build a registrar @Bean seam — the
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
canonical-held siblings. DUAL-STUB PRECONDITION (round-4 finding 4):
cells 9(j)/(k) declare BOTH canonical stub packages (jakarta and
javax servlet/http trees, or the qualified-parameter stub) in the same
per-cell root — legal Java (separate package dirs) and required for
the cross-spelling/qualified fixtures to compile. LANE PLACEMENT
(round-6 finding 5): the new test classes —
`GeneratedSpiSuperTypeMatrixTest`, `SpiSuperTypeConsistencyTest`,
`QuartzSpiMigrationPinTest` — live in the DEFAULT (non-sootup)
surefire lane, no `@Tag("sootup")` (no cell builds a SootUp scene;
in-JVM javac fixtures only, the five pilot Generated* classes'
shape).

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
- Qualified parameter spellings (row 16, round-5 finding 1 —
  INVERTED from the round-3 derivation): `onMessage(jakarta.jms.Message
  m)` with no import ADMITS through the composite resolver's
  offset-blind fallback (TextLayer14:67-68 returns the normalized FQN
  for any lowercase-initial qualified spelling) — javac-correct, pinned
  POSITIVELY by axis 9(k); no false-silence residual exists here (the
  quartz Z-cell fixtures already rely on this arm,
  FrameworkEntrypointFactsTest:4792). An uppercase-initial qualified
  spelling abstains through the resolver's own lowercase-initial rule
  and declines via row 10 — no residual (round-6 finding 4).
- The `service()` dispatch member (round-4 finding 6): not a row member
  (container dispatch — inherited verbatim; an application override of
  the two-arg service is bounded out as the container's own dispatch
  mechanism); visibly dispositioned in the servlet row rationale AND
  the revised hybrid ledger entry.
- The no-`;` enum-body shape: VACUOUS (round-4 finding 1) — an enum
  body with no top-level `;` cannot legally declare own members
  (JLS 8.9), so no residual exists; the round-3 line is dropped.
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
  EMPIRICAL BOUNDARY PROBES (round-1 finding 7 + round-3 findings 4/6/8,
  AGENTS boundary-conditions rule — scratch probes OUTSIDE the tree,
  before GREEN, receipts in the commit message): (a) the implements-clause
  reader's index arithmetic on empty/single-char/prefix-suffix-overlap
  headers (`implements` absent, `permits` adjacent, annotation arguments
  containing the words, comma-in-generics `implements A, B<C, D>` at the
  `substring(from, end)` boundary); (b) the member-parameter chain
  END-TO-END: `parameters()` → `resolveReferenceType(type, file,
  method.start())` on `WebSocketMessage<?>`, nested `Map<String,List<X>>`,
  whitespace-qualified generics, the qualified-no-import parameter
  shape (`onMessage(jakarta.jms.Message m)` — the row-16 positive pin's
  arm, TextLayer14:67-68), and ONE receipt that the existing
  anonymous-range abstention fires for the new rows' enum-constant-body
  shapes (round-4 finding 1 — no new detector, so no constants-region
  arithmetic to probe); (c) the depth-aware
  `topLevelKeywordIndex` on headers whose type-parameter bounds precede
  the clause; (d) one receipt line closing `resolveOwnerType`'s
  `imported.size() > 1` fall-through question (TextLayer21:74-84 —
  unreachable via a legal CU, decline-safety asserted with the probe,
  not without it).
- **GREEN_266_01**: production `SpiSuperTypeRegistry` + engine +
  fact channel + the #160 ceiling-table rows for the new family ids +
  ledger flip + doc updates; generator reads production
  rows. CLASS SPLIT PRE-PLANNED (round-3 finding 7, the
  InheritedSuperclassResolution GodClass precedent): the clause
  resolution (the two readers + the HEADER/LEGACY guard composition)
  lands as its OWN class (`SpiClauseResolution`) from the start — the
  engine (`SpiSuperTypeScanning`) hosts the type loop, the kind gates,
  and the member selector; any further PMD-driven placement is
  documented in the commit message. Gates after (heavy-slot protocol):
  `make adapter-test` zero failures, `make java-lint` zero findings
  (PMD headroom on the new classes).
- **REFACTOR_266_01**: the quartz gate migration (§1.6) as its own
  behavior-identical commit under green tests.
- **REVIEW**: fresh adversarial implementation review (full-tree
  re-hunt of the clause-resolution class, prose-claim audit,
  pins-nothing audit); loop to IMPL-SOUND >90% or escalate.
- **EVIDENCE_266**: `make adapter-coverage` (85% floor) receipt;
  RESOLUTION-266; push, PR, `@coderabbitai full review`, disposition
  with receipts, PR watch — NOT merging without the owner's word.

## 5. The CodeRabbit PR-#284 folds (the review's eight findings, all
triaged VALID against the tree; the owner's CodeRabbit-phase protocol
applies — plan, adversarial plan loop, implement, adversarial
implementation loop, then INLINE replies; comments are NOT resolved
without authorization)

- **CR-1 (PLAN-266 §1.7) / CR-2 (ledger entry 1) — the registry-a
  follow-up's @ApplicationPath identity is misnamed**: the text says
  `jakarta.ws.rs.core.Application + javax spelling`, but that is the
  base CLASS; the ANNOTATION-row identities are
  `jakarta.ws.rs.ApplicationPath` / `javax.ws.rs.ApplicationPath`, and
  the `extends Application` subclass requirement stays a separate
  clause of the same follow-up. Both documents corrected (doc-only).
- **CR-3 (SpiClauseResolution.implementedInterface) — only the FIRST
  canonical match returns**: a class implementing BOTH
  `jakarta.jms.MessageListener` and `javax.jms.MessageListener` has
  two legal onMessage overloads, both runtime callbacks; the
  first-match return gives facts to one namespace's overload only and
  the family filter then rejects the other (order-dependent FALSE
  SILENCE). Fix: return EVERY canonical match and evaluate each
  namespace's callback family separately (never combining the
  parameter-family sets — a mixed-namespace overload must still
  decline). MECHANICS (plan-review round 1, finding 3):
  `matchClause` becomes List<String>; `ownMemberMethod` already
  receives `matchedFqn` per call, so per-namespace evaluation is a
  loop in `rowEntrypoints`; the existing `familyBound` prevents both
  double-mint and mixed-namespace admission; fact identity holds
  (`entrypointFactId` includes `method.start()` — two same-named
  overloads mint two distinct facts). The both-interfaces cell
  asserts 2 facts via `assertSpiCount(2)` (NOT `assertSpiPossibility`,
  which asserts exactly 1) and carries the DUAL-STUB precondition.
  EXTENDS rows keep the single-element read (one superclass). Matrix
  row 19; axis home: a new both-namespaces axis group beside axis 5.
- **CR-4 (the qualified-spelling branch) — the first segment's scope is
  unchecked**: JLS 6.5.2 — the first segment of a qualified name binds
  a TYPE when one is in scope, and only then a package. GUARD SCOPE
  (plan-review round 1, finding 1 — every manifestation, not just the
  flagged one): decline the qualified spelling when ANY type binds its
  first segment: `memberTypeShadowsImportForHeader(firstSegment,
  owner)` (enclosing-chain members; the HEADER semantics are
  javac-correct here too — JDK-4901280 applies to the clause site)
  **OR** `inheritedMemberTypeShadowsImport(firstSegment)` **OR** a
  same-CU TOP-LEVEL namesake (the header guard structurally skips
  top-level declarations, TextLayer12:174-176 — a compiling
  `class jakarta { static class jms { interface MessageListener {} } }`
  top-level namesake fabricates today) **OR** a same-package namesake
  **OR** `importedTypes(firstSegment, file)` non-empty (an import
  binds the first segment to a type; the wildcard arm stays excluded
  mechanically). Decline — never resolve-elsewhere: a type-bound first
  segment makes the whole spelling a member-qualified name the
  adapter cannot resolve against the canonical set. Both HEADER clause
  forms. Matrix row 20; axis home: the axis-5 namesake group gains
  the top-level-`jakarta`-namesake and import-bound-first-segment
  cells; the ordinary qualified spelling stays admitted (axis 4 pins
  it). TYPE-PARAMETER BINDER DISPOSITION (plan-review round 2,
  finding 3, matrix row 23): class/enclosing-class type parameters
  are in scope at the header (JLS 8.1.2) and shadow imports —
  `class Foo<jakarta>` qualified-first-segment and
  `class X<MessageListener>` simple shapes are UNCOMPILABLE inputs
  (implementing/extending a type variable is an error), the same
  illegal-input residual class row 4b dispositions; documented, not
  silently skipped (a future guard can reuse
  `enclosingTypeParameterNames`).
- **CR-5 (the member selector) — name-side array dimensions**: the
  parser stores `request[]` as the NAME and bare `HttpServletRequest`
  as the type (TL19:187-196), so `doPost(HttpServletRequest request[],
  HttpServletResponse)` — a legal ARRAY OVERLOAD, never dispatched as
  the scalar callback — passes the selector (FABRICATION). SEAM RULING
  (plan-review round 1, finding 4): the normalization lands in
  TextLayer19 `parameters()` itself — javac-correct for ALL consumers
  (`request[]` is never meaningful name content; moving dims to the
  type is strictly more accurate) and mirroring CR-6's shared-seam
  discipline. BLAST RADIUS (plan-review rounds 2-3 — every consumer
  audited): (a) `FrameworkMainMethodScanning.isClassicMain`'s
  C_STYLE_STRING_ARRAY arm becomes redundant and its load-bearing
  comment ("the CommandLineRunner lifecycle path keeps its behavior")
  becomes FALSE — the GREEN commit updates the comment and retires the
  redundant arm; (b) `commandLineRunnerParameters` newly accepts
  `String args[]` — a behavior WIDENING for the CommandLineRunner
  lifecycle lane; (c) `repositoryMethodSignature` and
  `JavacOverloadBijection.resolvedParameterVector` change TEXTUAL
  IDENTITY for name-side dims — the fixtures at
  FrameworkEntrypointFactsTest:695/:707/:1349/:1709/:1826 sit in
  derangement-window cells whose today-abstaining vector mismatch may
  newly correlate; (d) `SourceMetadataScannerReflectionLayer00:146`
  (`parameter.name().equals(variable)`) WIDENS in the ADMIT direction
  — today `String args[]` stores name `args[]` so a reflection
  variable lookup for `args` declines; after the normalization the
  name becomes `args` and the lookup MATCHES — the primary bug class
  direction: the GREEN commit carries a receipt (a behavioral note or
  cell) for this widening, not silence; (e)
  `SourceMetadataScannerReflectionLayer00:202-204` (receiver
  resolution), `InheritedObserverScanning:438` (the observer-method
  identity key), and `BoundedFrameworkModelIdentity:63-64`
  (injection-point identity) change TEXTUAL IDENTITY for name-side
  dims — receipted; (f) the remaining `Parameter::type()` render sites
  — `BoundedFrameworkModel`'s fact targets/symbols/site attributes
  (~:226-:822), `BoundedFrameworkModelCandidateMetadata:167`
  (`jvmDescriptor`), `JavacRepositoryContractCorrelation:68` and
  `SourceMetadataScannerRepositoryLayer:70` (repository type tokens),
  `FrameworkInjectionScanning:383` (pass-through rebuild) — are
  TEXTUAL-IDENTITY changes receipted by the adapter-test green run
  (no fixture exercises name-side dims there); (g)
  `ReflectionLayer00:195-196` (the correlated branch's
  `declared.get(index).name().equals(variable)`) and `:203` (the
  receiver-resolution `.filter(parameter ->
  parameter.name().equals(variable))`) are BOTH (d)-class
  ADMIT-direction widenings (round-4 finding 1 — a target
  `void handle(String args[])` declines the `args` lookup today and
  matches post-normalization) — the explicit receipt covers both;
  (h) `QuartzJobRegistrationScanning:147` — `parameters.get(0).type()`
  feeds the quartz entry gate: today `execute(JobExecutionContext
  ctx[])` resolves the scalar FQN and the gate ADMITS the array
  overload (the exact CR-5 fabrication class, in the quartz lane);
  post-normalization the array arm declines — a decline-direction
  flip receipted (and a fourth fabrication CR-5 closes);
  `SpiSuperTypeScanning:190` — the #266 member selector admits the
  array overload today (`doGet(HttpServletRequest request[])` stores
  the scalar type), the same fabrication class alive in the NEW SPI
  lane; post-normalization it declines, receipted by the row-21
  axis-9 subcell (the new subcell is lettered 9(o));
  `BoundedFrameworkModelMetadataMatching:45`
  (`injectionTypesMatch` over the same parsed `Parameter`) — today a
  name-side-dim injection parameter carries the scalar type and can
  match a scalar binding row (admit-direction); post-normalization
  the `[]` type declines the row — receipted by the adapter-test
  green run (no fixture exercises name-side dims there);
  `JavacInjectionTypeShapes:77` (`hasReceiverParameter`'s
  `.name()` read) — unchanged for compilable inputs (a legal
  parameter cannot be named `this`); the uncompilable `Consumer
  this[]` shape flips non-receiver→receiver, i.e. whole-site
  abstention — decline-direction, fail-closed, receipted
  (plan-review round 6, the last straggler: the accessor-level
  sweep found no other Parameter consumer). CR-6's
  clause applies VERBATIM: no existing cell
  may flip without a behavioral receipt; where no cell covers the
  shape (the (d)/(g) widenings), the receipt names the behavior change
  explicitly. Multi-dim name-side shapes (`int grid[][]`) follow the
  strip-every-rank precedent (JavacOverloadBijection:129-135) and
  join the boundary probe list.
  Type-side dims already decline (the resolver's array arm appends
  `[]`, which `familyBound.contains` rejects — pinned by a cell).
  Matrix row 21; axis home: axis 9.
- **CR-6 (the parameter resolver) — method type parameters shadow
  imports**: `public <HttpServletRequest> void doPost(HttpServletRequest
  request, ...)` — the parameter denotes the method's TYPE VARIABLE
  (in scope through the declaration, JLS 6.3), but the resolution path
  accepts the import (TL21:63-76 checks declared lexical types, then
  imports; and the 2-arg fallback TL14:64-66 admits a single-type
  import UNCONDITIONALLY) — FABRICATION. SEAM RULING (plan-review
  round 1, finding 2 — the check must defeat BOTH arms): the
  type-parameter check SHORT-CIRCUITS the whole 3-arg resolution — an
  early `Optional.empty()` return at the TL21:31-32 seam, before
  `resolveOwnerType` AND before the offset-blind fallback — whenever
  the spelling's simple name is bound by the enclosing method's
  type-parameter clause (`JavacTypeParameterClause.parse` +
  `enclosingTypeParameterNames`, TextLayer14:106; the unparsed-clause
  abstention is already fail-closed; the enclosing-method lookup at
  an offset follows the `methodContains` precedent,
  TextLayer06:47). Blast radius (completed round 2, finding 2): the
  3-arg callers are QuartzJobRegistrationScanning:146,
  JavacReflectionReceivers:116, JavacReflectionArguments:70,
  QuartzRegistrarSiteScanning:83-85 AND :239,
  SourceMetadataScannerFrameworkLayer01:62-63,
  SpiSuperTypeScanning:189 — all decline-direction beneficiaries; the
  full adapter-test suite is the regression gate; no existing cell may
  flip without a behavioral receipt. Matrix row 22; axis home: axis 9.
- **CR-7 (the generator) — four `public class Outer` fixtures live in
  `demo/Usage.java`**: invalid filenames for javac (JLS 7.6); the
  cells PASS (the text seam reads the file regardless — the adapter
  tolerates uncompilable inputs) but the compiling-fixture discipline
  and the RED receipt's "Errors: 0 means every fixture compiled" claim
  are wrong for the nested-control, enclosing-namesake,
  inherited-namesake, and nested-enum cells. Fix: write those four
  sources to `demo/Outer.java` (writeUsage gains a file-name overload
  or the cells call write directly). No assertion changes.
- **CR-8 (QuartzSpiMigrationPinTest) — the arm-A pin's namesake extends
  org.quartz.Job**: `public interface Job extends org.quartz.Job` makes
  `NamesakeJob` transitively a REAL Quartz subtype, so the asserted
  fact is consistent with a hierarchy-aware resolver — the pin fails to
  distinguish the fabricated admission from a genuine subtype. Fix:
  the namesake interface is EMPTY (no Quartz superinterface) and the
  stub `JobBuilder.newJob` signature widens to `Class<?>` (the stub's
  signature is fixture-compilation support only; the registrar SEAM is
  textual — QuartzRegistrarSiteScanning reads the
  `JobBuilder.newJob(X.class)` pattern, not the stub's generic bound).
  The arm-B fixtures keep the Class<? extends Job> signature shape via
  the same shared stub writer (BeanJob IS a real QuartzJobBean subclass
  — `Class<?>` accepts it). The pin then proves: the gate admits
  org.quartz.Job for a class whose implements clause binds a NON-Quartz
  namesake — the fabricated-admission gap, distinguished.

**TDD protocol for the folds**: one RED commit (the new matrix rows
19/20/21/22 cells + the CR-7 filename fix + the CR-8 pin re-shape, all
failing or moving exactly as predicted), one GREEN commit (the four
production fixes + the two doc fixes), gates after each (adapter-test,
java-lint), then the adversarial plan/implementation review loops per
the owner's CodeRabbit-phase protocol, then INLINE replies to all
eight comments with the actions and receipts (no resolving without
authorization).

## 6. The CodeRabbit re-review round-2 folds (5 findings, all triaged
VALID against the tree; the same protocol)

- **CR2-1 (TL19 split) — tabs/newlines separate parameters**: the
  type/name split reads the LAST ASCII SPACE only
  (TL19:187-195), so `main(String<TAB>args[])` yields no separator and
  the parameter is DROPPED — the retired C-style arm's `\s+` accepted
  it (a lost classic-main entrypoint, FALSE SILENCE). Fix: the split
  scans for the last JAVA WHITESPACE character
  (Character.isWhitespace), preserving the CR-5 folds.
- **CR2-2 (TL19 boundary) — `String []args` corrupts the boundary**:
  the bracket-collapsing regex removes the whitespace INSIDE the
  type/name boundary too, producing `String[]args` with no separator —
  the parameter drops, arity changes, and the arity-keyed correlation
  returns `member_absent` (JavacMemberCorrelation:270-303). Fix: after
  collapsing whitespace around brackets, re-insert the type/name
  boundary when a `[]` is immediately followed by an identifier
  character (`\[\](?=[A-Za-z_$])` → `[] `) — the type-side
  `String[] args` and the name-side `String args[]` shapes both stay
  intact. The same re-insertion covers the no-whitespace
  `String[]args` shape (drops today, fixed incidentally), and the
  varargs boundary gets the same treatment (`\.\.\.(?=[A-Za-z_$])` →
  `... ` — `String...args` drops today). PROBE SET (the boundary
  cells): `String<TAB>args[]`, `String []args`, `String args []`,
  `int grid [ ] []`, `String[]args`, `String...args`, `String[]...args`,
  `final String[]args`, `Map<String, Integer> m` (the generic-comma
  control — splitArguments is per-argument, angle-depth-aware, so the
  last-whitespace split is safe).
- **CR2-3 (JavacTypeParameterBinding) — the innermost-method
  comparator is wrong**: `MethodInfo.end()` is the position of the
  opening brace (the METHOD regex ends at `{`; TL13:37-44), NOT the
  body end, so the shortest-SPAN heuristic selects an OUTER method
  when a local class's static member class carries the probed method
  (CodeRabbit's exact fixture: a method f containing local class Local
  containing static member Usage with a type-parameterized doPost).
  Fix: select the containing method with the GREATEST normalized
  declarationStart — the GENERAL nesting argument (two methods
  containing the same offset are lexically nested, so the innermost
  has the greatest start; declarationStart only skips `}`/whitespace
  forward, never moving a candidate past the offset) covers every
  caller, not just the method.start() selector (the reflection
  receivers/arguments and registrar call-site offsets included).
  TIES: a double-matched same declaration is decline-equivalent (the
  same clause answers the same binding question). The now-false
  "SHORTEST containing span" javadoc is rewritten with the greatest-
  start rule. Preserve the before-both-arms placement.
  RED cell (member-shape axis): CodeRabbit's exact fixture —
  `void f() { class Local { static class Usage extends HttpServlet
  { public <HttpServletRequest> void doPost(...) } } }` — today FALSE
  ADMIT (1 fact), post-fix decline (0 facts).
- **CR2-4 (SpiClauseResolution same-package scan) — compact sibling
  units**: at release 25, a compact `Holder.java` (implicit class)
  declaring `class jakarta {}` is NOT an unnamed-package top-level
  type — its members belong to the implicit class and cannot shadow a
  sibling CU's qualified spelling (the javac-probed
  FrameworkMainMethodScanning:287-325 precedent: the mirror compact
  String.java does not shadow java.lang.String). BLAST RADIUS (the
  weakness-disposition enumeration, plan-review round 1): the same
  hole class sits in `InheritedSuperclassResolution.
  samePackageTypeName` (:116-138) and `selectedTypeFile` (:253-263) —
  both reached by the NEW rows through the LEGACY consult's
  resolveKnownFrameworkType tail and the inherited walk. Fix: HOIST
  `isCompactUnit` into `CompactSourceFileDetection` (the helpers are
  already static/shared; strictly safer than re-deriving the
  release/unnamed-package/unenclosed triple at a second site) and
  apply the skip in ALL THREE scans (SpiClauseResolution's
  same-package loop, samePackageTypeName, selectedTypeFile) —
  javac-correct for every consumer (a compact unit's members are
  never package-level types), release-25-gated so no pre-25 cell can
  flip; the full adapter-test suite is the regression gate. The
  same-CU lexical checks stay untouched (a compact unit is its own
  CU). FOURTH MANIFESTATION (plan-review rounds 2-3, finding 1 — a
  ledger'd release-25 residual, NOT fixed in-PR): BOTH delegated
  same-package arms — `TextLayer21.resolveContractType:62-70` and
  `TextLayer14.resolveReferenceType`'s own same-package arm (:70-81) —
  match a compact unit's scanner-derived implicit-class name; the
  phantom is always UNDOTTED (TextLayer07:74-90: the compact branch
  requires no package), so BENIGN for the #266 rows via the
  dotted-canonical filters (the
  `resolveKnownFrameworkType` `.filter(canonicalTypes::contains)` tail
  and the row's family-bound sets) plus the no-import decl-anyway
  shape (a parent spelling reaching the arm has no single-type
  import — the wildcard exclusion declines it regardless); the live
  UNFILTERED consumers at release 25 are the TL22 contract sets
  (addResolvedContracts/resolveContractExpression, TextLayer22:40-76),
  resolveParentType's parent names (TL21:145), and the dynamic-proxy
  interface qualification (SourceMetadataScanner:281-285, which finds
  the compact unit's file by name and mints proxy features over its
  methods). The residual is recorded in RESOLUTION-266; closing it is
  the owner's call.
- **CR2-5 (ledger line 70) — the contradiction the round-1 reply
  claimed fixed**: the hybrid entry still names
  `jakarta.ws.rs.core.Application + javax spelling` as the
  AnnotationSurfaceRow candidate at line 70 (the round-1 fold appended
  the correct identities parenthetically at :73-76 instead of
  replacing the wrong clause). Fix: replace the wrong clause with the
  annotation identities (jakarta/javax.ws.rs.ApplicationPath), keep
  the extends-Application subclass requirement its own sentence, and
  keep the prefix-VALUE-channel sentence verbatim — eliminating the
  internal contradiction CodeRabbit flagged. NO RED CELL: no test
  pins the ledger rationale text (verified — zero hits for
  ApplicationPath over src/test); a documentation commit per AGENTS.

**RED cells for the round-2 folds** (the AGENTS matrix-derivation
completeness): CR2-1/2 ride the axis-9(o) subcell's probe set (the
tab/newline/boundary shapes, plus a classic-main tab cell asserting
the retained entrypoint); CR2-3's cell is CodeRabbit's exact fixture
(member-shape axis, FALSE ADMIT today → decline post-fix);
CR2-4's cell is a release-25 context in
SpiSuperTypeConsistencyTest (compact Holder.java sibling + qualified
clause in the unnamed package → false decline today → admit
post-fix; the text seam runs at any release, so the DEFAULT lane
suffices — the compact detection is context-gated, not JVM-gated);
CR2-5 is doc-only. The FOURTH compact-skip site
(JvmDeclarationChains.fileSetBinaries, added by the implementation
review's fifth-manifestation fold) gets its own regression cell in
JavacBinaryNameMigrationTest — a SANCTIONED EDIT to that existing
file (the reviewer's finding 2: without it the skip is unguarded —
reverting it flips no test; the cell builds a release-25 compact
sibling whose textual chain prefix-matches a canonical and asserts
the declaration-chain binary is never proven; the plan sanctions a
release-parameterized context() overload in that file for it).
