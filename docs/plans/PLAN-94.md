# PLAN-94 — Entrypoint mechanism backlog: feasible extensions

Issue: project-lightpath/java-analysis-adapter#94 (backlog from #84's triage).
Driver: #71 (advisory-driven visibility / CVE reachability). The security
objective: every framework-invoked root the reverse reachability walk starts
from must be *accurate with explicit certainty* — a fabricated mechanism (a
canonical FQN that does not exist, or a gate dropped) is the primary bug
class (false-reachability → wrong CVE answer); a silent decline of a real
mechanism loses a reachability root. This ties directly to the FedRAMP/
SOC2/OWASP ASVS control objectives the reachability answer serves: the
entrypoint set is the trust boundary of the "who can invoke this" question.

Branch: `issue-94-entrypoint-mechanisms` from `origin/main` @ `1a26ab6`.

## 0. Preflight findings (empirical, jars inspected)

Every candidate FQN was verified against a real artifact (Maven Central jar
listing or a local `~/.m2` jar), because a fabricated canonical FQN is the
primary bug class:

| Mechanism | Canonical FQN(s) | Evidence |
|---|---|---|
| StreamListener | org.springframework.cloud.stream.annotation.StreamListener | spring-cloud-stream-3.2.9.jar (removed in 4.x — the only FQN that ever existed) |
| ServiceActivator | org.springframework.integration.annotation.ServiceActivator | spring-integration-core-6.5.0.jar |
| RabbitHandler | org.springframework.amqp.rabbit.annotation.RabbitHandler | spring-rabbit-3.2.4.jar |
| KafkaHandler | org.springframework.kafka.annotation.KafkaHandler | spring-kafka-3.2.4.jar |
| JmsListeners (container) | org.springframework.jms.annotation.JmsListeners | spring-jms-6.1.14.jar |
| KafkaListeners (container) | org.springframework.kafka.annotation.KafkaListeners | spring-kafka-3.2.4.jar |
| TransactionalEventListener | org.springframework.transaction.event.TransactionalEventListener | local spring-tx jar |
| Schedules (Spring, container) | org.springframework.scheduling.annotation.Schedules | local spring-context jar |
| MessageMapping | org.springframework.messaging.handler.annotation.MessageMapping | spring-messaging-6.1.14.jar |
| SqsListener | org.springframework.cloud.aws.messaging.listener.annotation.SqsListener (2.x), io.awspring.cloud.sqs.annotation.SqsListener (3.x+) | spring-cloud-aws-messaging-2.2.6.RELEASE.jar + docs.awspring.io 3.x javadoc |
| NotificationMessageMapping / NotificationSubscriptionMapping / NotificationUnsubscribeConfirmationMapping | org.springframework.cloud.aws.messaging.endpoint.annotation.* (2.x), io.awspring.cloud.sns.annotation.endpoint.* (3.x) | spring-cloud-aws-messaging-2.2.6.RELEASE.jar + spring-cloud-aws-sns-3.3.1.jar |
| ConsumeEvent | io.quarkus.vertx.ConsumeEvent | local quarkus-vertx-3.40.1.jar |

**Falsified by preflight (declined — the named annotation does not exist):**

- `@SnsListener` — no such class exists in any spring-cloud-aws release.
  The 2.x artifact line ends at 2.2.6.RELEASE
  (org.springframework.cloud:spring-cloud-aws-messaging) and its jar contains
  no SnsListener; the 3.x/4.x io.awspring.cloud SNS module is send-only plus
  the HTTP endpoint annotations. Third-party tutorials claiming
  `org.springframework.cloud.aws.messaging.listener.annotation.SnsListener`
  are wrong. **Scope substitute:** the *actual* SNS listener surface is the
  `@NotificationMessageMapping` family (SNS HTTP endpoint controllers) —
  verified in both eras. Adding the real mechanism serves the issue's intent
  ("AWS / cloud listener mechanisms"); the nonexistent name is recorded as
  declined.
- `@KinesisListener` — not in spring-cloud-aws in any release. Kinesis
  consumption on Spring is the separate Spring Cloud Stream Kinesis binder
  project, which uses `@StreamListener` (already covered by this PR's table
  entry). Declined.
- `@S3EventNotification` — not an annotation in any release; it is a payload
  type (com.amazonaws.services.s3.event.S3EventNotification in SDK v1,
  software.amazon.awssdk services/s3-event-notifications in v2, awspring
  issue #1278 discusses its deserialization). A payload type is not
  entrypoint evidence. Declined.

## 1. Scope decision

- **§1 (cheap table entries): implement**, batched per framework family as
  the issue suggests — but as ONE PR covering both families, since both
  share the identical seam (`FrameworkEntrypointScanning.entrypointMethods`
  + `BoundedFrameworkModelEntrypointFacts` emission) and one review cycle
  covers the shared risk classes (suffix overlaps, metadata families,
  bean-gate applicability). The per-family batching in the issue is about
  pull triggers; the owner (this issue's execution) pulls the whole §1.
- **§2 (registration-model-first): design pass only, documented here and in
  RESOLUTION-94.** No annotation-match-without-gate may land (that would
  fabricate reachability), and the registration models need their own
  design + fixture work that no #71 estate currently drives.
- **§3 (technically blocked): unchanged**, re-evaluated only when the
  blocking condition changes.

## 2. Design

### 2.1 Mechanism table additions (FrameworkEntrypointScanning)

`SPRING_LISTENER_ANNOTATIONS` gains (all kind `message_listener`,
method-position, existing Spring bean gate):

- StreamListener, ServiceActivator, RabbitHandler, KafkaHandler,
  TransactionalEventListener, MessageMapping (single FQN each)
- SqsListener (both 2.x and 3.x FQNs — the javax/jakarta @Observes
  precedent: both spellings are canonical names of the same mechanism, and
  the era-mix avoids a false decline for a Boot 3 estate scanning under the
  era-agnostic table)
- NotificationMessageMapping, NotificationSubscriptionMapping,
  NotificationUnsubscribeConfirmationMapping (both era FQNs each)

`QUARKUS_LISTENER_ANNOTATIONS` (new map): ConsumeEvent →
io.quarkus.vertx.ConsumeEvent, method-position, kind `message_listener`.
Bean-gate applicability (the issue's open question, answered from the
Quarkus 3.40.1 sources): `VertxProcessor.autoAddScope()` registers an
`AutoAddScopeBuildItem` with `containsAnnotations(ConsumeEvent)` and
default scope `@Singleton` — a class with no bean-defining annotation
but a @ConsumeEvent method is auto-promoted to a bean and its consumer
registered (`collectEventConsumers` iterates class beans). So the
canonical @ConsumeEvent is itself bean-registration evidence; gating on
`cdiBeanDeclared` would silently drop real consumers (a reachability
root loss — the primary bug class). Gate for ConsumeEvent: the declaring
  type must be a declared, non-local, static-nested-or-top-level type
  (round 2, finding 3: non-static member classes are rejected by Arc as
  bean classes — collectEventConsumers iterates classBeans() and never
  sees them — so emitting for them would fabricate a root). NO
  bean-defining-annotation requirement. The @Observes cdiBeanDeclared gate
  has the same non-static-member residual (N3 pins static-nested only);
  recorded as a pre-existing residual. [CodeRabbit round 7 amendment:
  @Observes keeps `cdiBeanDeclared` as its base gate, EXTENDED by the
  VertxProcessor auto-add-scope build step — a canonical @ConsumeEvent
  method on an Arc bean-class shape is bean evidence for the whole class,
  so an unscoped class with both mechanisms emits both roots (E38).]

**Same weakness, existing mechanism (audit per AGENTS.md):**
`SchedulerProcessor.autoAddScope()` (Quarkus 3.40.1) adds @Singleton to
any class with a NON-STATIC @Scheduled/@Schedules method and no scope —
so the existing Quarkus @Scheduled bean gate over-declines the same way.
No existing cell pins the non-bean Quarkus @Scheduled decline (verified:
Q6/Q7/Q8/Q10 all use beans or lookalikes), so the fix causes zero
existing-test churn. Quarkus @Scheduled gate becomes: bean-declared OR
Arc bean-class shape [final form after the review rounds: class or
record, non-abstract, non-enum, non-local, top-level or effectively
static; a STATIC @Scheduled method emits for any declared type — the
raw-index arm has no declaring-type filter] (round 2, finding 1: SchedulerProcessor's static-method
collection arm iterates the raw annotation index BEFORE the bean stream,
producing ScheduledBusinessMethodItem(null, method) with an invokeStatic
invoker — static @Scheduled on a scope-less non-bean class IS a real
reachability root; the !static predicate in autoAddScope only governs
scope promotion, not scheduling). Static and non-static are both emitted
on both arms. [CodeRabbit round 6 amendment: the static arm carries NO
declaring-type filter at all — static @Scheduled methods emit for any
declared type (interface, abstract, enum, inner, local; JEP 395 makes
static members legal there and the raw index has no nesting/kind check).
Instance methods require the Arc bean-class shape: class or record,
non-abstract, non-enum, non-local, top-level or effectively static —
non-static @Scheduled on an interface or abstract class is a Quarkus
build error, so those decline.] Private/abstract @Scheduled methods are build-time rejected
by validateScheduledBusinessMethods but still emit from the adapter —
the L9 over-approximation class (round 2, finding 6).

**Per-mechanism class-level co-annotation gates (review round 1,
finding 4):** three of the new mechanisms are runtime-inert without a
class-level co-annotation, and emitting for them on any bean would
fabricate reachability roots:
- @RabbitHandler dispatches only inside a class-level @RabbitListener
  (spring-amqp multi-method listener model) → require canonical
  class-level @RabbitListener on the declaring type.
- @KafkaHandler likewise → require canonical class-level @KafkaListener.
- @MessageMapping dispatches only in @Controller-annotated handler
  classes (SimpAnnotationMethodMessageHandler.isHandler /
  RSocketMessageHandler both check @Controller; @RestController is
  meta-annotated @Controller and qualifies) → require canonical
  @Controller or @RestController on the declaring type.
- The @Notification*Mapping family maps via the SNS controller-mapping
  infrastructure (a RequestMappingHandlerMapping variant; handler
  detection requires @Controller) → same @Controller/@RestController
  gate.
@StreamListener, @ServiceActivator, @TransactionalEventListener and
@SqsListener register via BeanPostProcessors on any bean — the existing
bean gate is sufficient for them. Table representation: the map value
becomes a small record (canonical FQNs + optional list of
(simpleName, canonicalSet) class-level co-annotation requirements),
checked at the same `isBeanDeclared` seam via `typeAnnotationBlock`.

`messageListenerMethods` for QUARKUS becomes the union of two
`entrypointMethods` scans for ONE framework — @Observes
(parameter-position, existing) and @ConsumeEvent (method-position, new)
— concatenated inside `FrameworkEntrypointScanning.messageListenerMethods`;
the `SourceMetadataScanner.messageListenerMethods` facade is a
pass-through and needs no change (this is a new union structure, not the
one-map-per-framework selection `scheduledTaskMethods` uses — review
round 1, finding 7).

**Map construction (review round 1, finding 2):** 14 Spring entries
exceed `Map.of`'s 10-pair ceiling — the table moves to `Map.ofEntries`
(behavior-identical). Implementation guard (round 2, finding 7):
  `Map.entry` rejects null values — the co-annotation record's "optional
  requirements" is always `List.of()` for mechanisms without co-annotation
  gates, never null.

Containers (@JmsListeners, Spring @Schedules, @ServiceActivators): no table
entries. The container spelling already resolves through the inner
repeated annotations present in the same annotation block (the #84 L10/Q10
pins). §1 asks for "parity" cells, i.e. pins that the parity holds — see
§3 cells.

### 2.2 Emission (BoundedFrameworkModelEntrypointFacts)

- `listenerCaller` gains cases: StreamListener → "Spring Cloud Stream
  input binding"; ServiceActivator → "Spring Integration message channel";
  RabbitHandler → "external RabbitMQ listener"; KafkaHandler → "external
  Kafka listener"; TransactionalEventListener → "Spring transaction event
  dispatcher"; MessageMapping → "Spring message channel (WebSocket/RSocket)";
  SqsListener → "external SQS listener"; NotificationMessageMapping →
  "SNS HTTP endpoint"; NotificationSubscriptionMapping → "SNS subscription
  endpoint"; NotificationUnsubscribeConfirmationMapping → "SNS unsubscribe
  endpoint". Default stays "Spring message listener container".
- Quarkus listener facts become mechanism-aware (today they hardcode the
  observer rule/caller/kind):
  - Observes (unchanged): rule `cdi-observer-method`, caller "CDI event
    dispatcher", evidence kind `observer_parameter_annotation`, metadata id
    `quarkus-cdi-observer-annotations`.
  - ConsumeEvent (new): rule `quarkus-event-consumer`, caller "Quarkus
    Vert.x event bus", evidence kind `listener_annotation`, metadata id
    `quarkus-consume-event-annotations`.
- Metadata-family decision: all new Spring-boot mechanisms share the
  existing `spring-listener-annotations` family (the family describes
  "Spring-platform listener annotations observed in the contract's source
  annotation metadata"; the AWS ones are Spring-ecosystem listener
  annotations used inside Spring Boot applications — spring-cloud-aws is a
  Spring Cloud project). One family per (framework, kind) keeps contract
  metadata declarations stable (RESOLUTION-84's caller-facing note asks
  contracts to declare the four existing ids; new ids would multiply that
  surface). Quarkus ConsumeEvent gets its own id because gating it on the
  observer family would fabricate POSSIBLE from an unrelated family
  observation (the same reason Spring and Quarkus scheduled ids are split).

### 2.3 Certainty ladder (unchanged in shape)

| Family | UNRESOLVED | POSSIBLE | DEFINITE |
|---|---|---|---|
| Spring listeners (incl. all new mechanisms) | `spring-listener-annotations` not observed | observed + canonical + bean-declared | never |
| CDI observers | `quarkus-cdi-observer-annotations` not observed | observed + canonical + bean-declared | never |
| Quarkus event consumers | `quarkus-consume-event-annotations` not observed | observed + canonical + Arc bean-class shape (class/record, non-abstract, top-level or effectively static — NOT bean-declared; E17) | never |

No new family reaches DEFINITE (the contract-level ladder ceiling,
RESOLUTION-84 §"certainty ladder", unchanged).

### 2.4 Boundary conditions probed

- Suffix overlap `EventListener` ⊂ `TransactionalEventListener`: the
  occurrence matcher (TextLayer09) is `@(?:[A-Za-z_][\w.]*\.)?NAME\b` —
  "@TransactionalEventListener" cannot match name "EventListener" (the
  optional prefix requires a trailing dot), and `importedTypes("EventListener")`
  matches imports by exact simple-name suffix `.EventListener`, so a
  TransactionalEventListener import never satisfies the EventListener
  canonical-import arm. Cells pin both directions.
- Prefix overlap `KafkaListener` ⊂ `KafkaListeners` (and JmsListener ⊂
  JmsListeners): `\b` after the quoted name rejects the container spelling
  for the singular mechanism (r→s is not a word boundary) — the container
  resolves only through its inner repeated annotations. Pinned by the
  existing L10 and the new JmsListeners/Schedules parity cells.
- `MessageMapping` simple name is shared by the AWS meta-annotation usage
  inside library source, but user source imports resolve canonically only
  against org.springframework.messaging.handler.annotation.MessageMapping;
  an io.awspring-cloud import of MessageMapping does not exist as a public
  API surface (verified: awspring jars expose no such annotation), so no
  ambiguity cell is needed beyond the standard lookalike cell.
- New pair introduced by this PR (review round 1, finding 6):
  `MessageMapping` ⊂ `NotificationMessageMapping`. Probed against the
  occurrence matcher and `importedTypes`: `@NotificationMessageMapping`
  cannot match name "MessageMapping" (the optional qualified prefix
  requires a trailing dot), and an awspring NotificationMessageMapping
  import does not end with `.MessageMapping`-as-simple-name in a way that
  satisfies the MessageMapping canonical arm — safe in both directions;
  pinned by E5/E10 fixture distinctness.
- `Controller` is a SUFFIX of `RestController` (round 2, finding 2: the
  original claim "not a substring relation" was false). The gate is safe
  for the real reason: the occurrence matcher's optional prefix must end
  in a dot, so `@RestController` cannot match name `Controller`, and
  `importedTypes("Controller")` matches only imports ending `.Controller`
  — never `.RestController`. The co-annotation gate accepts both spellings
  (@RestController is meta-annotated @Controller) by checking canonical
  occurrences of either simple name.

### 2.5 §2 design passes (no implementation in this PR)

1. **EJB @MessageDriven / JCA activation specs.** Registration is app-server
   deployment (annotations processed by the container, optionally
   ejb-jar.xml). A bounded MDB model would need (a) a declared-type gate
   (canonical @MessageDriven FQN — verifiable) and (b) a registration
   observation the bounded contracts can capture. Neither checked-in
   contract (fsi-spring-boot, java21-quarkus) exercises EJB; the issue
   itself states a fixture that does is a prerequisite. Classification:
   **blocked on a third contract**; design sketch (declared-type gate +
   `ejb-mdb-annotations` metadata family + container-deployment limitation
   string) recorded for the owner who pulls it.
2. **Quartz jobs.** Entry requires registration: the bounded shapes are
   `JobBuilder.newJob(X.class)` / `MethodInvokingJobDetailFactoryBean` at
   a @Bean registrar seam; `implements Job`/`QuartzJobBean` alone is NOT
   entrypoint evidence (an uninstantiated job class is unreachable). The
   registrar seam is imperative code needing call-site shape analysis;
   no bounded contract exercises Quartz. Classification: **bounded shape
   exists (class-literal registrar arm) but unproven and undriven —
   deferred**; the @Scheduled-shaped Quartz confusion note from the issue
   is upheld with one correction (review round 1, finding 5): org.quartz
   DOES have class-level annotations (@DisallowConcurrentExecution,
   @PersistJobDataAfterExecution, since 2.0) but NO registration or
   scheduling annotation — so @Scheduled evidence never implies a Quartz
   registration; the accurate phrasing is "no registration annotation."
3. **Programmatic listener/scheduler registration.** Probed the registrar
   seams conceptually: `KafkaListenerEndpointRegistrar.registerEndpoint`
   takes endpoints whose bean/method binding is setter-chained
   (MethodKafkaListenerEndpoint with setBean + setMethod(String) or
   reflection literals); `ScheduledTaskRegistrar` takes Runnable lambdas /
   method references. Classification: **no single bounded shape** — the
   binding surfaces are polymorphic (string method names, lambdas, class
   literals). Abstention is the safe direction; a bounded extraction would
   need per-registrar probes with fixtures, well beyond a table entry.
   Deferred until an #71 estate uses one.

### 2.6 Files touched (honest list)

- `src/main/java/com/projectlightpath/analysis/java/FrameworkEntrypointScanning.java`
  (map entries + Quarkus union scan)
- `src/main/java/com/projectlightpath/analysis/java/BoundedFrameworkModelEntrypointFacts.java`
  (mechanism-aware Quarkus emission, metadata map, caller map)
- `src/test/java/com/projectlightpath/analysis/java/FrameworkEntrypointFactsTest.java`
  (new cells, no edits to existing cells)
- `docs/plans/PLAN-94.md`, `docs/resolutions/RESOLUTION-94.md`
- `Makefile` (floor raise only, if the count assertion lives there — to be
  confirmed against the actual floor mechanism)

No fixture/contract changes (the cells are synthetic temp-dir fixtures, the
#84 pattern). No `spike/` inputs.

## 3. Equivalence-class cells (the test matrix)

New cells (FrameworkEntrypointFactsTest, prefixed E for extension):

- E1 Spring messaging positives: StreamListener, ServiceActivator on
  beans ⇒ POSSIBLE, distinct mechanisms and callers (bean gate only).
- E1b RabbitHandler + KafkaHandler on beans WITH canonical class-level
  @RabbitListener/@KafkaListener ⇒ POSSIBLE with their callers.
- E1c RabbitHandler on a @Component WITHOUT class-level @RabbitListener
  ⇒ no fact (co-annotation gate).
- E1d KafkaHandler likewise without class-level @KafkaListener ⇒ no fact.
- E1e lookalike class-level listener (user-defined RabbitListener) with
  canonical @RabbitHandler ⇒ no fact (lookalike at the co-annotation).
- E2 TransactionalEventListener on a bean ⇒ POSSIBLE, its own caller;
  exactly ONE fact (no EventListener fabrication).
- E3 lookalike TransactionalEventListener (user-defined same-simple-name)
  ⇒ no fact.
- E4 both @EventListener and @TransactionalEventListener on one method ⇒
  two facts (suffix-overlap coexistence, I1b precedent).
- E5 MessageMapping on a @Controller bean ⇒ POSSIBLE, caller, mechanism.
- E5b MessageMapping on a plain @Component ⇒ no fact (controller gate).
- E5c lookalike MessageMapping ⇒ no fact.
- E6 (intentionally unused — the original numbering reserved it for the
  falsified @SnsListener; the Notification*Mapping family occupies E10+).
- E7 SqsListener via the 2.x FQN import ⇒ POSSIBLE.
- E8 SqsListener via the 3.x FQN import ⇒ POSSIBLE.
- E9 lookalike SqsListener ⇒ no fact.
- E10 Notification*Mapping family on a @Controller (2.x FQNs) ⇒ three
  mechanisms emit with their callers.
- E10b NotificationMessageMapping on a plain @Component ⇒ no fact
  (controller gate).
- E11 NotificationMessageMapping via the 3.x FQN on a @Controller ⇒
  POSSIBLE.
- E12 JmsListeners container parity ⇒ exactly one fact, mechanism JmsListener.
- E13 Spring @Schedules container parity ⇒ exactly one fact, mechanism
  Scheduled (characterization; parity already holds via inner occurrences).
- E14 ConsumeEvent on a CDI bean with consume-event metadata ⇒ POSSIBLE,
  rule quarkus-event-consumer, caller, evidence kind listener_annotation.
- E15 ConsumeEvent with only the observer metadata family observed ⇒
  UNRESOLVED (family separation).
- E15b @Observes with only the consume-event metadata family observed ⇒
  UNRESOLVED (mirror of E15 — review round 1, finding 3).
- E16 lookalike ConsumeEvent ⇒ no fact.
- E17 ConsumeEvent on a class with NO bean-defining annotation ⇒ POSSIBLE
  (auto-add-scope promotion; review round 1, finding 1 — inverted from
  the original design).
- E17b ConsumeEvent in a method-local class ⇒ no fact (local classes are
  never bean classes).
- E17c ConsumeEvent in a static nested class with no scope ⇒ POSSIBLE
  (auto-add-scope applies to static nested classes; round 2, finding 8).
- E18 one method with @Observes parameter and @ConsumeEvent annotation ⇒
  two facts (interaction).
- E19 cross-framework decline: @SqsListener under a Quarkus scan ⇒ no fact;
  @ConsumeEvent under a Spring scan ⇒ no fact (Q8 precedent).
- E20 AWS annotations on a @Bean-registered type ⇒ POSSIBLE (L6 parity for
  the new family).
- E21 Quarkus @Scheduled on a class with NO bean-defining annotation,
  non-static method ⇒ POSSIBLE (SchedulerProcessor auto-add-scope).
- E21b Quarkus @Scheduled static method on a bean-declared type ⇒ POSSIBLE
  (static parity pin — round 2, finding 4).
- E22 Quarkus @Scheduled static method on a non-bean class ⇒ POSSIBLE
  (round 2, finding 1: the static collection arm schedules it; the original
  plan incorrectly asserted no-fact based on the autoAddScope !static
  predicate, which only governs scope promotion).
- E22b Quarkus @Scheduled in a method-local class ⇒ no fact (local filter
  applies on the auto-add arm; the raw-index arm is bounded by the N4
  local-class filter, same as ConsumeEvent)

Existing cells are not edited (zero churn gate). Verified: no existing
cell pins the Quarkus non-bean @Scheduled decline or any behavior this
plan changes (Q5 pins Observes non-bean, which keeps its gate).

## 4. Mutation receipts (planned; executed red under exactly their own mutation)

- (r1) TransactionalEventListener removed from the table ⇒ E2+E4 red, E1
  green (killable manifestation of the suffix-overlap risk).
- (r2) Quarkus listener metadata collapsed to a single id (either
  direction: observer-only or consume-event-only) ⇒ E15 and E15b each red
  under their own half (review round 1, finding 3).
- (r3) ConsumeEvent scanned at parameter position (or Observes at method
  position — the union wiring swapped) ⇒ E14+E18 red.
- (r4) SqsListener canonical list collapsed to one era FQN ⇒ E7 or E8 red.
- (r5) Notification family entry dropped ⇒ E10/E11 red.
- (r6) JmsListener entry dropped ⇒ E12 red (container parity pin).
- (r7) ConsumeEvent auto-add arm removed (bean-defining gate restored) ⇒
  E17 red, E14 green.
- (r8) Quarkus @Scheduled auto-add arm removed ⇒ E21+E22 red, Q6 green.
- (r9) class-level co-annotation gate dropped (RabbitHandler arm) ⇒
  E1c red, E1b green.

## 5. Gates and TDD

RED_94: all E-cells failing against unchanged production code (they must
fail for the right reason — no fact / wrong mechanism — not for a fixture
syntax error). GREEN_94: minimal table + emission changes. EVIDENCE_94:
`make adapter-test` (execution count floor raised from 1135 — the
hard-coded `SurefireTestCounter 1135` argument, Makefile line 28 — by the
E-cell count, zero failures, zero churn), `make java-lint` (zero
findings), `make adapter-coverage` (the lane exists on this branch:
Makefile lines 149-174, floor 85.0 in config/coverage-floor.json — the
E-cells exercise the new table and gate arms directly, so the new code
lands covered), mutation receipts (r1)-(r9) each red under exactly its
own mutation. Review rounds: REVIEW_94_n commits, red-first fixes.

## 6. Review record

- Round 2 (Engram-grounded adversarial subagent): 8 findings (1 MAJOR, 3
  MINOR, 4 NIT), all addressed in this amendment: (1) MAJOR — Quarkus
  @Scheduled static methods ARE scheduled on non-bean classes
  (SchedulerProcessor's static collection arm precedes the bean stream);
  gate simplified to bean-declared OR declared-non-local (static dropped
  from emission entirely), E22 inverted to positive, E21b added, r8
  updated; (2) Controller/RestController boundary corrected to suffix
  relation with the real matcher-safety reason; (3) ConsumeEvent gate
  tightened to static-nested-or-top-level (non-static member classes are
  Arc-rejected, emitting would fabricate); @Observes residual recorded;
  (4) E21b static-parity pin added; (5) E6 numbering gap documented;
  (6) private/abstract @Scheduled residual recorded; (7) Map.entry null
  guard stated; (8) E17c static-nested ConsumeEvent cell added.
- Round 1 (Engram-grounded adversarial subagent): 8 findings (1 MAJOR, 4
  MINOR, 3 NIT), all addressed in this amendment: (1) MAJOR — the
  ConsumeEvent bean-gate premise was false (Quarkus VertxProcessor
  auto-add-scope; independently re-verified against the 3.40.1 sources),
  gate inverted to declared-non-local-only, E17 inverted, E17b added, the
  same weakness audited onto the existing Quarkus @Scheduled gate (E21/
  E22/E22b, zero existing-cell churn verified); (2) Map.of ceiling →
  Map.ofEntries; (3) E15b mirror cell + r2 both halves; (4) class-level
  co-annotation gates for RabbitHandler/KafkaHandler/MessageMapping/
  Notification* (E1b-E1e, E5b, E10b); (5) Quartz sentence corrected;
  (6) MessageMapping ⊂ NotificationMessageMapping pair recorded; (7)
  union-wiring wording corrected (facade is a pass-through, no change);
  (8) floor stated exactly (1135) and the coverage lane made definite.

## 7. Risks

- The metadata-family sharing decision (§2.2) is a judgment call: a
  contract declaring `spring-listener-annotations` observed now vouches
  for AWS/Spring-Integration mechanisms too. Reviewed adversarially; the
  alternative (per-mechanism ids) multiplies contract declarations for no
  ladder-semantics difference.
- The @SnsListener → Notification*Mapping substitution changes the issue's
  literal scope; recorded with falsification evidence so the owner can
  re-triage.
- ConsumeEvent is not in either checked-in contract's dependency set; the
  cells are synthetic (the #84 precedent — every listener cell is
  synthetic), and the ladder keeps the fact UNRESOLVED unless a contract
  declares the new metadata id.
- The auto-add-scope arms model the Quarkus 3.40.1 build steps
  (VertxProcessor, SchedulerProcessor); a Quarkus major that changes
  those build steps would need a re-probe. The static-@Scheduled-on-bean
  and static-@ConsumeEvent over-approximations stay in the L9
  private-method residual class.
- The class-level co-annotation gates are single-level (the declaring
  type's own annotation block; inherited class-level listeners are not
  followed — the documented nested-type/inheritance residual from #84
  applies unchanged).

Confidence score: **0.91** (round 2 raised it: the @Scheduled static
falsification was caught BEFORE implementation, not after — the plan
review is doing its job) — every FQN is artifact-verified, both
Quarkus build-step facts are verified against the 3.40.1 sources, the
seam and ladder are #84-proven, the boundary risks are enumerated with
pinned cells, and round 1's MAJOR is closed with its weakness audited
across every manifestation. The residual 0.10: the metadata-family
judgment call, §2 design passes remaining unprobed-in-code, the scope
substitution awaiting owner ratification, and the single-level
co-annotation gate.
