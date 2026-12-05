# PLAN-166 — e2e scenario groups: Spring listeners, AWS eras, Quartz registrar

Carved from #156 (part 1 of 2; no dependency on #159). Rides the #153/#157
generalized scenario harness on main (`E2eScenarioSuiteTest` +
`E2eFixtureSupport` + `E2eScenarioSidecar`). JDK 25 / JEP 512 shapes are
out of scope (#155's lane).

## 0. Verified preflight facts (code-anchored)

Every claim below was read from source on this branch (base = main @
f8d3e7d, the #161 merge):

- `E2eScenarioSuiteTest` is `@Tag("sootup")`; it runs in the pom's
  `sootup-test` surefire execution (reports under
  `target/surefire-reports-sootup`), so every new scenario directory adds
  one dynamic test to BOTH `make e2e-test` and `make adapter-test`. The
  adapter-test pin is `Makefile:27` (`SurefireTestCounter 1276`) and must
  be raised by exactly the number of added scenarios.
- `E2eScenarioSidecar.KNOWN_CONTEXT_KINDS` = {plain, service-loader, cdi,
  quarkus-rest, spring, generated, scoped}; the runner switch in
  `E2eScenarioSuiteTest.runScenario` maps each kind to an
  `E2eFixtureSupport` context builder.
- `E2eFixtureSupport.springContext` (Spring Boot 2.7.18) observes the
  spring-bean / spring-web / spring-data-repository families and NOT
  `spring-listener-annotations` or `spring-quartz-job-registrations`.
  The listener ladder keys on `spring-listener-annotations`
  (`BoundedFrameworkModelEntrypointFacts.SPRING_LISTENER_METADATA`,
  line 35) and the Quartz ladder on `spring-quartz-job-registrations`
  (`QUARTZ_JOB_METADATA`, line 38).
- The Quartz scan is Spring-only:
  `QuartzJobRegistrationScanning.quartzJobEntrypoints` returns an empty
  list for any framework other than SPRING_BOOT (line 44-46).
- All listener mechanism FQNs, co-annotation gates, and AWS era FQNs are
  as declared in `FrameworkEntrypointScanning` lines 60-115:
  - StreamListener `org.springframework.cloud.stream.annotation`
  - ServiceActivator `org.springframework.integration.annotation`
  - RabbitHandler gated by class-level RabbitListener (same package);
    KafkaHandler gated by class-level KafkaListener
  - TransactionalEventListener
    `org.springframework.transaction.event`
  - MessageMapping `org.springframework.messaging.handler.annotation`
    gated by CONTROLLER_GATE (Controller | RestController)
  - SqsListener eras: `org.springframework.cloud.aws.messaging.listener.annotation`
    (2.x), `io.awspring.cloud.messaging.listener.annotation` (2.3/2.4),
    `io.awspring.cloud.sqs.annotation` (3.x)
  - Notification{Message,Subscription,UnsubscribeConfirmation}Mapping
    eras: `org.springframework.cloud.aws.messaging.endpoint.annotation`
    (2.x), `io.awspring.cloud.messaging.endpoint.annotation` (2.3/2.4),
    `io.awspring.cloud.sns.annotation.endpoint` (3.x), all under
    CONTROLLER_GATE
- Caller identities per mechanism are pinned in
  `BoundedFrameworkModelEntrypointFacts.LISTENER_CALLERS` (lines 52-66);
  the Quartz caller is "Quartz scheduler (Spring SchedulerFactoryBean)",
  rule `spring-quartz-job`, evidence kinds `registrar_call_site` +
  `job_entry_method` with attributes mechanism/kind/registrationMetadata/
  registrationMetadataObserved (lines 159-219).
- `E2eScenarioSidecar.ExpectedAbsent` matches relationshipType + callee
  only (no caller field) — see step 2 for the one harness extension this
  plan needs.
- Fixtures are compiled in-JVM with `--release 17`
  (`E2eFixtureSupport.fixtureCompilerOptions`), so every scenario carries
  fixture-declared stub types at the canonical FQNs it uses (precedent:
  `e2e/framework-models/spring-mvc-entrypoint` stubs under
  `src/main/java/org/springframework/web/bind/annotation/`). The unit
  cells in `FrameworkEntrypointFactsTest` do NOT compile their sources,
  which is why the e2e fixtures add the stubs those cells omit.
- `make adapter-coverage` deliberately does not instrument the sootup
  lane and PMD (`make java-lint`) analyzes production sources only, so a
  test-resources + test-lane change leaves both gates untouched.

## 1. Scope and derivation (equivalence classes, not ad hoc)

Scenarios mirror the equivalence-class cells in
`FrameworkEntrypointFactsTest` (E1-E40, Z1-Z41) that the #166 issue text
names. Cells covered per scenario:

### Group `spring-listeners` (new; context kind `spring-listener`)

| Scenario | Cells | Pins |
|---|---|---|
| `stream-service-activator` | E1 | StreamListener + ServiceActivator on one @Component bean: two POSSIBLE facts, callers "Spring Cloud Stream input binding" / "Spring Integration message channel", mechanism evidence |
| `handler-class-level-coannotation` | E1b | @RabbitHandler + @KafkaHandler with BOTH class-level listeners: two POSSIBLE facts with their callers |
| `handler-without-class-listener` | E1c, E1d | RabbitHandler without class-level @RabbitListener and KafkaHandler without class-level @KafkaListener: full absence |
| `handler-lookalike-class-listener` | E1e | demo.RabbitListener lookalike satisfies neither co-annotation gate: full absence |
| `transactional-event-listener-coexistence` | E2, E3, E4 | TransactionalEventListener-only method: exactly the transactional fact, NO EventListener fabrication (absent-with-caller); both-annotations method: two facts; lookalike TransactionalEventListener: full absence |
| `message-mapping-controller-gate` | E5, E5b, E5c | MessageMapping on @Controller: POSSIBLE with caller "Spring message channel (WebSocket/RSocket)"; same on plain @Component: absent; demo.MessageMapping lookalike: absent |

### Group `aws-eras` (context kind `spring-listener`)

| Scenario | Cells | Pins |
|---|---|---|
| `sqs-listener-era-fqns` | E7, E39, E8 | One handler class per era FQN (2.x / 2.3-2.4 / 3.x): three POSSIBLE facts, caller "external SQS listener" |
| `sqs-listener-lookalike` | E9 | demo.SqsListener lookalike: full absence |
| `notification-mapping-era-fqns` | E10, E40, E11 | One @Controller per era (2.x and 2.3/2.4 with the full three-annotation family, 3.x with NotificationMessageMapping): POSSIBLE facts with the three SNS callers |
| `notification-mapping-controller-gate` | E10b | NotificationMessageMapping on a plain @Component: full absence |
| `aws-bean-registered` | E20 | @SqsListener (3.x) on a @Bean-registered type (no stereotype): POSSIBLE |

### Group `quartz-registrar` (context kind `spring-quartz`, see step 2)

| Scenario | Cells | Pins |
|---|---|---|
| `two-gate-arm-a` | Z1 | implements Job + cross-file @Bean JobDetail JobBuilder.newJob registrar: POSSIBLE, callee #execute, both evidence kinds, mechanism QuartzJob, registrationMetadataObserved=true |
| `two-gate-arm-b` | Z3 | extends QuartzJobBean + registrar: POSSIBLE, callee #executeInternal, mechanism QuartzJobBean |
| `nested-static-job` | Z10 | static-nested job + registrar: POSSIBLE with `demo.Jobs$NestedJob#execute` callee |
| `registrar-lookalike-receiver` | Z20 | demo.JobBuilder lookalike receiver: full absence |
| `registrar-on-demand-import` | Z21 | `import org.quartz.*` receiver: full absence |
| `registrar-decoy-sibling-method` | Z23b | registrar @Bean method + decoy newJob in a sibling plain method: MyJob emits, OtherJob fully absent |
| `job-gate-lookalikes` | Z5, Z6 | lookalike demo.Job interface and lookalike demo.QuartzJobBean superclass: full absence |
| `quartz-ladder-unresolved` | Z28 | Z1 shape under the EXISTING `spring` kind (quartz family NOT observed): UNRESOLVED / ABSTAINED, registrationMetadataObserved=false |
| `quartz-quarkus-decline` | Z26 | Z1 shape under the EXISTING `plain` kind (QUARKUS framework): full absence |

19 scenarios → +19 dynamic tests → adapter-test pin 1276 → 1295.

Residual (documented, not covered here): the remaining Z cells
(Z1b/Z3b qualified spellings, Z8-Z9/Z11-Z15/Z19* arm-boundary declines,
Z23a/Z23c matcher probes, Z24-Z25/Z27/Z30-Z41 seam variants) and the
Quarkus event-bus/scheduler cells stay unit-pinned; part 2 of #156 (after
#159) covers the Quarkus groups. The e2e lane pins the group-level
behaviors the issue names (mechanism table, co-annotation gates,
suffix-overlap coexistence, controller gate, era-FQN table, two-gate
positives, registrar-gate declines, ladder); the unit matrix remains the
exhaustive cell coverage.

## 2. Harness extensions (test lane, additive)

1. `E2eFixtureSupport.springListenerContext(...)` — Spring Boot 2.7.18,
   production scope, `spring-listener-annotations` OBSERVED
   (source_annotations, src/main/java). Mirrors `quarkusRestContext`'s
   shape.
2. `E2eFixtureSupport.springQuartzContext(...)` — Spring Boot 2.7.18,
   `spring-quartz-job-registrations` OBSERVED.
3. `E2eScenarioSidecar.KNOWN_CONTEXT_KINDS` += {spring-listener,
   spring-quartz}; `E2eScenarioSuiteTest` runner switch maps both kinds.
4. `E2eScenarioSidecar.ExpectedAbsent` gains an OPTIONAL `caller` field
   (allowlisted, matched when present). Rationale: E2's pin is "exactly
   one fact — no EventListener fabrication" for the same callee; the
   current shape (relationshipType + callee) cannot express "no fact with
   caller X for callee Y" because the transactional fact itself occupies
   the callee. Omitting `caller` keeps full-absence semantics unchanged;
   every existing sidecar is unaffected (no field added to them).

No production (`src/main`) changes are planned. Any scenario that runs
red is a FINDING to adjudicate (fabrication or over-decline), not a
sidecar to relax — the pin-lane discipline from PLAN-153.

## 3. TDD shape

This is a pin lane (EVIDENCE-style, the PLAN-153 classification): the
scenarios assert behavior that #94/#151/#161 already delivered and the
unit matrix already pins. Sequence:

1. RED-style probe (local, not committed as a failing state): land the
   harness extensions + all fixtures/sidecars, run
   `make e2e-test`. Expected green; any red is adjudicated first against
   the unit cell (is the e2e shape different in a load-bearing way —
   e.g. compilation vs source-only scanning — or is it a real adapter
   defect?).
2. GREEN: only if a defect is found, minimal production fix with its own
   RED unit cell (zero edits to existing tests).
3. EVIDENCE: raise the Makefile counter 1276 → 1295, run the gates
   (`make e2e-test`, `make adapter-test`, `make java-lint`), record
   receipts in the commit message.

Commits: PLAN_166 (this plan), SCENARIOS_166 (harness extensions +
fixtures + sidecars, one commit per group or one commit — review will
adjudicate granularity), EVIDENCE_166 (counter raise + gate receipts).
If a defect surfaces: RED_166 / GREEN_166 before EVIDENCE_166.

## 4. Fixture stub inventory (all fixture-declared, canonical FQNs)

- spring-listeners: org.springframework.stereotype.{Component,Controller},
  cloud.stream.annotation.StreamListener,
  integration.annotation.ServiceActivator,
  amqp.rabbit.annotation.{RabbitListener,RabbitHandler},
  kafka.annotation.{KafkaListener,KafkaHandler},
  context.event.EventListener,
  transaction.event.TransactionalEventListener,
  messaging.handler.annotation.MessageMapping.
- aws-eras: the above stereotype stubs plus
  org.springframework.cloud.aws.messaging.listener.annotation.SqsListener,
  io.awspring.cloud.messaging.listener.annotation.SqsListener,
  io.awspring.cloud.sqs.annotation.SqsListener, and the three
  Notification*Mapping annotations in each of the three era packages.
- quartz-registrar: org.quartz.{Job,JobExecutionContext,
  JobExecutionException,JobDetail,JobBuilder},
  org.springframework.scheduling.quartz.QuartzJobBean,
  org.springframework.context.annotation.{Bean,Configuration}.

Stub bodies are minimal compilable shapes (annotations with the members
the fixtures use; JobBuilder.newJob(Class<? extends Job>) returning a
JobBuilder with build() → JobDetail). Lookalike stubs (demo.* spellings)
carry exactly the members the unit cells give them.

## 5. Risks / open questions for review

- The expectedAbsent-caller extension (step 2.4) is the only harness
  semantics change; review must confirm it cannot weaken existing
  full-absence pins (it cannot: the field is optional and absent in all
  existing sidecars — but verify).
- Compile-cache: new fixtures get fresh cache keys by construction
  (content hash); no shared-state risk.
- sootup-lane heap: 19 additional in-JVM javac compilations under the
  6 GB / parallelism-2 lane — the compile cache is per-run (target/
  e2e-compile-cache under a fresh temp run root per test), same cost
  profile as the existing 31 scenarios. Monitor the first full run.
- Naming: group names `spring-listeners`, `aws-eras`, `quartz-registrar`
  follow the existing lowercase-hyphen group convention.

Confidence: 0.82 — the harness and model facts are code-verified; the
residual uncertainty is fixture-compilation details (stub member shapes)
and whether the review wants more Z cells promoted to e2e.
