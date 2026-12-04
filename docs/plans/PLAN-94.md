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
io.quarkus.vertx.ConsumeEvent, method-position, kind `message_listener`,
gated by the existing `cdiBeanDeclared` gate. Bean-gate applicability
(the issue's open question): @ConsumeEvent methods must be business
methods of CDI bean classes in Quarkus (the reactive-messaging/Vert.x
event-bus consumer is registered by the container via CDI discovery);
a @ConsumeEvent on a non-bean class is silently inert at runtime, so the
decline is correct. The gate applies as-is.

`messageListenerMethods` for QUARKUS becomes the union of two scans:
@Observes (parameter-position, existing) and @ConsumeEvent
(method-position, new). The scan function itself is unchanged — it is
called twice with different (map, parameterPosition) inputs, the same
structure `scheduledTaskMethods` already has per framework.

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
| Quarkus event consumers | `quarkus-consume-event-annotations` not observed | observed + canonical + bean-declared | never |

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
   is upheld (org.quartz has no annotations; @Scheduled evidence never
   implies a Quartz registration).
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

- E1 Spring messaging/integration positives: StreamListener, ServiceActivator,
  RabbitHandler, KafkaHandler on beans ⇒ POSSIBLE, distinct mechanisms and
  callers (L5 precedent: one cell, four mechanisms).
- E2 TransactionalEventListener on a bean ⇒ POSSIBLE, its own caller;
  exactly ONE fact (no EventListener fabrication).
- E3 lookalike TransactionalEventListener (user-defined same-simple-name)
  ⇒ no fact.
- E4 both @EventListener and @TransactionalEventListener on one method ⇒
  two facts (suffix-overlap coexistence, I1b precedent).
- E5 MessageMapping on a bean ⇒ POSSIBLE, caller, mechanism.
- E6 lookalike MessageMapping ⇒ no fact.
- E7 SqsListener via the 2.x FQN import ⇒ POSSIBLE.
- E8 SqsListener via the 3.x FQN import ⇒ POSSIBLE.
- E9 lookalike SqsListener ⇒ no fact.
- E10 Notification*Mapping family on a @Controller (2.x FQNs) ⇒ three
  mechanisms emit with their callers.
- E11 NotificationMessageMapping via the 3.x FQN ⇒ POSSIBLE.
- E12 JmsListeners container parity ⇒ exactly one fact, mechanism JmsListener.
- E13 Spring @Schedules container parity ⇒ exactly one fact, mechanism
  Scheduled (characterization; parity already holds via inner occurrences).
- E14 ConsumeEvent on a CDI bean with consume-event metadata ⇒ POSSIBLE,
  rule quarkus-event-consumer, caller, evidence kind listener_annotation.
- E15 ConsumeEvent with only the observer metadata family observed ⇒
  UNRESOLVED (family separation).
- E16 lookalike ConsumeEvent ⇒ no fact.
- E17 ConsumeEvent on a non-bean ⇒ no fact (bean gate applies as-is).
- E18 one method with @Observes parameter and @ConsumeEvent annotation ⇒
  two facts (interaction).
- E19 cross-framework decline: @SqsListener under a Quarkus scan ⇒ no fact;
  @ConsumeEvent under a Spring scan ⇒ no fact (Q8 precedent).
- E20 AWS annotations on a @Bean-registered type ⇒ POSSIBLE (L6 parity for
  the new family).

Existing cells are not edited (zero churn gate).

## 4. Mutation receipts (planned; executed red under exactly their own mutation)

- (r1) TransactionalEventListener removed from the table ⇒ E2+E4 red, E1
  green (killable manifestation of the suffix-overlap risk).
- (r2) Quarkus listener metadata collapsed to observer-only ⇒ E15 red,
  E14 green (family separation).
- (r3) ConsumeEvent scanned at parameter position (or Observes at method
  position — the union wiring swapped) ⇒ E14+E18 red.
- (r4) SqsListener canonical list collapsed to one era FQN ⇒ E7 or E8 red.
- (r5) Notification family entry dropped ⇒ E10/E11 red.
- (r6) JmsListener entry dropped ⇒ E12 red (container parity pin).

## 5. Gates and TDD

RED_94: all E-cells failing against unchanged production code (they must
fail for the right reason — no fact / wrong mechanism — not for a fixture
syntax error). GREEN_94: minimal table + emission changes. EVIDENCE_94:
`make adapter-test` (execution count floor raised by the E-cell count,
zero failures, zero churn), `make java-lint` (zero findings),
`make adapter-coverage` (floor check; the lane exists on this branch —
if removed by a later main state, the recorded floor decision stands and
the adapter-test count is the gate), mutation receipts (r1)-(r6) each red
under exactly its own mutation. Review rounds: REVIEW_94_n commits,
red-first fixes.

## 6. Risks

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

Confidence score: **0.86** — every FQN is artifact-verified, the seam and
ladder are #84-proven, and the boundary risks are enumerated with pinned
cells; the residual 0.14 is the metadata-family judgment call, the §2
design passes being unprobed-in-code (no fixtures exercise them), and the
scope substitution on the SNS/AWS items which the issue owner has not
ratified.
