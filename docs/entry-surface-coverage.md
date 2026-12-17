# Entry-surface coverage declaration (#262)

The adapter's facts feed a vulnerability-prioritization engine that
decides whether a symbol impacts an entrypoint. For that consumer
BOTH failure directions are expensive: **fabrication** (a fabricated
rest/route evidence — wasted analyst attention, misprioritization)
and **false silence** (a real runtime entrypoint never declared — a
real risk drops off the board). This document is the human rendering
of the machine-checkable declaration:

**Consumer contract: every entry-surface class the adapter models is
either a REGISTRY ROW (`AnnotationSurfaceRow` — covered, ceiling
declared, rationale cited, full generated JLS matrix) or an explicit
`EntrySurfaceCoverageLedger` entry below (name, direction-of-failure,
residual status, issue link, rationale). A surface in neither place
is a defect.** The consistency test
(`EntrySurfaceCoverageLedgerTest`) enforces the ledger's
well-formedness; the generated matrix enforces the rows' trust.

## Rows (the registry pilot, GREEN_262_01 — annotation surfaces; the condition/profile lane, GREEN_268_01)

Thirty-three rows across five surfaces — identity, occurrence scope,
gate, co-annotations, ceiling and rationale carried per row:

| Surface | Rows | Direction closed |
|---|---|---|
| Quarkus REST class gate (`@Path` class header) | 1 | fabrication (K81 lookalike family) |
| Quarkus REST class values (`@Path("/prefix")`) | 1 | fabrication |
| Quarkus REST method values (`@Path` on methods + the `:344` presence) | 1 | fabrication |
| Quarkus REST verbs (`@GET @POST @PUT @PATCH @DELETE @HEAD @OPTIONS`) | 7 | fabrication |
| Quarkus REST media (`@Consumes`/`@Produces`, class + method blocks) | 4 | fabrication |
| Injection markers (`@Inject @Autowired @Resource`) | 3 | fabrication |
| Quarkus condition/profile lane (`@Profile` + the seven `@Conditional*` names, class header + producer method block) | 16 | fabrication (#268) |

Each row generates its full JLS matrix (lookalike decline, canonical
admit, javax admit, qualified admit, namesake-shadow decline,
header-scope pin, nested-value gate decline, mixed-occurrence
values, leak pin) — no family can skip a cell.

## Rows (registry-b, GREEN_266_01 — SPI super-type surfaces)

Six rows across six families (`SpiSuperTypeRegistry`) — clause form,
canonical FQNs, framework applicability, member selector, metadata
family and ceiling carried per row:

| Surface | Row | Clause | Members | Frameworks |
|---|---|---|---|---|
| Servlets | `servlet` | extends `jakarta/javax.servlet.http.HttpServlet` | doGet/doPost/doPut/doDelete/doHead/doOptions/doTrace ×(HttpServletRequest, HttpServletResponse) | both |
| WebSocket endpoints | `websocket-endpoint` | extends `jakarta/javax.websocket.Endpoint` | onOpen/onClose/onError | both |
| WebSocket handlers | `websocket-handler` | implements `org.springframework.web.socket.WebSocketHandler` | afterConnectionEstablished/handleMessage/afterConnectionClosed/handleTransportError | spring-boot |
| JMS listeners | `jms-listener` | implements `jakarta/javax.jms.MessageListener` | onMessage | both |
| Quartz jobs (LEGACY-consult) | `quartz-job` | implements `org.quartz.Job` | execute | spring-boot |
| Quartz job beans (LEGACY-consult) | `quartz-job-bean` | extends `QuartzJobBean` | executeInternal | spring-boot |

Each fact-minting row generates its full superclass-reference JLS
matrix (`GeneratedSpiSuperTypeMatrixTest`: lookalike/wildcard/namesake
declines, canonical/javax/qualified admits, the JDK-4901280
header-scope pin, member-shape cells, the #160 metadata ladder). The
quartz rows are LEGACY-consult registry data: the existing Quartz
gate consults their identity; their facts keep the registrar
evidence shape (`quartzFacts`), never the generic SPI channel.
## Registration call-site rows (`RegistrationCallSiteRegistry.rows()`, #267)

The registry-c rows — receiver type + method pattern → bound member.
Each row declares its binding mechanism, argument shape, site gate,
fact channel, and certainty ceiling (machine-checked per channel):

| Row | Mechanism | Channel | Ceiling |
|---|---|---|---|
| `org.quartz.JobBuilder#newJob` (the retired QuartzRegistrarSiteScanning seam) | TEXTUAL_RECEIVER | framework_entrypoint | POSSIBLE |
| `java.util.ServiceLoader#load` (the retired hardcoded javac matching) | JAVAC_BOUND | provider lane | DEFINITE (the javac-bound uniqueness ladder — never downgraded) |
| `…servlet.function.RouterFunctions#route` (WebMvc.fn DSL-referenced handlers) | JAVAC_BOUND | framework_entrypoint | POSSIBLE |
| `…reactive.function.server.RouterFunctions#route` (WebFlux.fn) | JAVAC_BOUND | framework_entrypoint | POSSIBLE |

Each row generates its mechanism matrix (the #264-boundary
receiver-resolution cells for the textual arm; the javac authority
cells — owner-FQN lookalike, overload selection, error-typed and
classpath-origin declines, fail-closed diagnostics — for the javac
arms). The remaining registration-call-site residuals (lambda and
Builder-DSL handler bindings #275, classpath-origin handlers #276,
the textual over-decline guards #277) are enumerated in ledger
entry 2.

## Ledger entries (`EntrySurfaceCoverageLedger.entries()`)

| # | Surface | Direction | Status | Follow-up |
|---|---|---|---|---|
| 1 | SPI super-type HYBRID surfaces (gRPC bases, RouterFunction, @ApplicationPath, @ServerEndpoint — the ill-fitting remainders; servlets/websockets/JMS are registry-b rows above) | false-silence | NOT_COVERED | #267 (gRPC call-site rows, RouterFunction), registry-a follow-ups (@ApplicationPath, @ServerEndpoint) |
| 2 | Registration call-sites (Quartz registrar + ServiceLoader + Router DSL `route` handlers — COVERED BY THE REGISTRY-C ROWS; lambda/Builder-DSL bindings #275, classpath-origin handlers #276, the general receiver×method surface remain declared residuals) | both | COVERED_ROWS | #275 #276 #277 |
| 3 | Route selection: inherited + nested handler methods | false-silence | NOT_COVERED, PINNED (3 cells) | selection-rule change, owner's call |
| 4 | Spring route identity | both | COVERED_LEGACY_SEAM | migrate to rows |
| 5 | Annotation-mechanism entrypoints (FES registries; ConsumeEvent/Scheduled inherited shapes probed) | both | COVERED_LEGACY_SEAM | schema unification |
| 6 | Main methods | false-silence | COVERED_LEGACY_SEAM | — |
| 7 | Quartz jobs (inheritance-based identity; registry-b rows, LEGACY consult) | false-silence | COVERED_LEGACY_SEAM | registry-b rows landed (#266, LEGACY consult); guard-gap closures are the owner's call |
| 8 | Spring lifecycle callbacks (`@Bean`, `CommandLineRunner.run`) | false-silence | COVERED_LEGACY_SEAM | — |
| 9 | Canonical-family residuals (on-demand imports RESOLVED by #264 for the opted-in lanes — FES mechanism/co-annotation, Arc veto, Spring Data delegation, Quarkus route values — over the full type universe; the marker narrows to the genuinely UNPROVABLE shapes; whitespace spellings, same-package canonicals, java.lang, undeclared-binary/§1a shapes, the stays-strict lanes, and the FLPATH-5124 single-level window remain) | both | RESIDUAL_DECLINE | per-entry |
| 10 | VALUE-nested extraction leak + FES schema boundary | fabrication | RESIDUAL_PINNED | raw-slicing redesign |
| 11 | REMOVED at #268 — the Quarkus condition/profile lane became sixteen registry rows (the wildcard trust-and-mark residual rides entry 9's family; the VALUE-nested leak rides entry 10's family, pinned per row) | — | — | — |
| 12 | Injection qualifier enrichment (a lookalike @Resource/@Named on an admitted point still fabricates default-name qualifier evidence — TL19 + JFQF) | fabrication | NOT_COVERED | registry-row candidate |

## Boundary sentences (both directions, never silent)

- Inherited handler methods and nested-type handlers of BOTH route
  frameworks are pinned misses (ledger 3): `Base`'s own routes are
  emitted; `Sub extends Base` mounts no inherited handler routes
  today — a real runtime surface the adapter does not declare.
- All decline-direction residuals carry issue links in their ledger
  entries; the leak-pin axis makes the one admit-direction residual
  (ledger 10) fail loudly if ever silently closed. The pre-pilot
  simple-name textual-parity read of the Quarkus value arms was
  closed by the pilot (ledger 9); the Quarkus condition/profile lane's
  simple-name identity was closed at #268 (sixteen rows, the same
  trust-and-mark and leak-pin residuals as the route lane).

This document moves with the ledger and the pin cells — the
consistency test cross-checks their citations.
