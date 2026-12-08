# PLAN-166 — e2e scenario groups: Spring listeners, AWS eras, Quartz registrar

Carved from #156 (part 1 of 2; no dependency on #159). Rides the #153/#157
generalized scenario harness on main (`E2eScenarioSuiteTest` +
`E2eFixtureSupport` + `E2eScenarioSidecar`). JDK 25 / JEP 512 shapes are
out of scope (#155's lane).

Revision 2 — incorporates the round-1 adversarial plan review (findings
1-7: count arithmetic, Z-residual completeness incl. Z2/Z13/Z17/Z18
promotion, E-side residual incl. E26/L8 promotion, the
absent-without-certainty rule for E2, the QuartzJobBean stub contract,
the compile-cache description, and the Makefile:28 anchor).

Revision 3 — resume refresh after rebase onto main @ 8b9d783 (the
original session's worktree was deleted mid-workflow; this branch's two
commits are docs-only, so the rebase had no textual conflicts — the
expected "Makefile floor conflict" appears as stale arithmetic instead):
- The adapter-test pin is now `Makefile:28` (`SurefireTestCounter 1361`),
  raised from 1276 by main's #165/#167/#164 merges, so this plan's floor
  arithmetic is 1361 → 1388 (27 scenarios), not 1276 → 1302. The
  Makefile:28 anchor itself is unchanged.
- Main now carries #167's groups as top-level scenario directories
  (`e2e/quarkus-event-bus`, 17 scenarios; `e2e/quarkus-scheduler`, 9) and
  the runner switch / `KNOWN_CONTEXT_KINDS` gained four new quarkus
  kinds beyond `quarkus-rest` (`quarkus-consume-event`,
  `quarkus-observer`, `quarkus-scheduler`, `quarkus-event-bus`; five
  quarkus kinds total) — exactly the additive-shape precedent this plan
  mirrors for `spring-listener` and `spring-quartz`.
- The `expectedAbsent` field allowlist on main is
  {relationshipType, callee, certainty} — `caller` is still rejected, so
  the §2.4 optional-caller extension remains additive and unconsumed by
  any existing sidecar (re-verified on main).
- Scenario directories stay top-level under `src/test/resources/e2e/`
  (`spring-listeners`, `aws-eras`, `quartz-registrar`), matching #167.

Revision 4 — round-2 review dispositions (findings 1-6): F1 (MAJOR)
§4 now pins the lookalike supertypes so `job-gate-lookalikes` compiles
(`demo.Job extends org.quartz.Job`; `demo.QuartzJobBean implements
org.quartz.Job` with a concrete execute) — the declines are preserved
because the scan matches the implements/extends clause spelling (Z12
pins that a user interface extending org.quartz.Job never satisfies arm
A, and arm B requires the canonical QuartzJobBean superclass name). F2
§0's KNOWN_CONTEXT_KINDS listing corrected to the actual 11-kind set.
F3 quarkus-event-bus scenario count corrected to 17. F4 E30 promoted as
a 27th scenario (`event-listener-bean-registered-interface`): E26 pins
the interface decline arm of the stereotype filter while E30 pins its
deliberate @Bean-registration exemption (the emit arm of the
interface × bean-evidence interaction) — counter 1361 → 1388. F5 Quartz
evidence anchor re-anchored to lines 166-238 (#165 shifted the file).
F6 the "149 cells" metric dropped (undefined basis; the file carries 210
@Test methods and the derivation cites cell IDs directly).

Revision 5 (retroactive — provenance: the closed pre-split branch's
EVIDENCE_166 commit, e7962a26, where this disposition was recorded —
in the commit message and in a plan-file edit that died with the closed
branch — but never landed in this living file): the planned Makefile
counter raise was
DROPPED. Open PR #179 removed the surefire test-count floor (counter
report-only), and the counter is a floor, so main's untouched 1361
baseline passed with the 27 new scenarios — the #166 branches carry no
Makefile change. Recorded retroactively because RESOLUTION-166.md
already cites "(plan revision 5)".

Revision 6 — after revision 5, #179 merged (counter report-only) and
#185 (owner direction: minimum code coverage, not test count) removed
`SurefireTestCounter` entirely — class, test, Makefile invocation, and
coverage-floor exclusion. The §0 Makefile-pin statement, the §1 pin
arithmetic, §3 step 3's counter raise, and the Commits paragraph's
EVIDENCE_166 parenthetical are SUPERSEDED: the `adapter-coverage` lane
(85% line floor) is the sole test-adequacy regression gate, `make
adapter-test` is just the surefire run (zero failures is the pass
condition), and the EVIDENCE receipts quote the per-lane "Tests run"
lines (e2e 85/85, sootup lane 203). The revision-2 through revision-4
paragraphs above stay as history, superseded by this note.

## 0. Verified preflight facts (code-anchored)

Every claim below was read from source on this branch (base = main @
f8d3e7d, the #161 merge; revision 3 re-anchored them on main @ 8b9d783
where the numbers moved), and re-verified independently in this session
and by the round-1 review session:

- `E2eScenarioSuiteTest` is `@Tag("sootup")`; it runs in the pom's
  `sootup-test` surefire execution (reports under
  `target/surefire-reports-sootup`), so every new scenario directory adds
  one dynamic test to BOTH `make e2e-test` and `make adapter-test`. The
  adapter-test pin is `Makefile:28` (`SurefireTestCounter 1361` after the
  rebase onto main @ 8b9d783) and must
  be raised by exactly the number of added scenarios.
  (SUPERSEDED by revision 6 in the header — SurefireTestCounter no
  longer exists; #185 removed it and the coverage floor is the gate.)
- `E2eScenarioSidecar.KNOWN_CONTEXT_KINDS` = {plain, service-loader, cdi,
  quarkus-rest, spring, generated, scoped, quarkus-consume-event,
  quarkus-observer, quarkus-scheduler, quarkus-event-bus} (11 kinds on
  main); the runner switch in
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
  list for any framework other than SPRING_BOOT (lines 43-44).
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
  registrationMetadataObserved (lines 166-238, re-anchored after #165).
- `E2eScenarioSidecar.ExpectedAbsent` matches relationshipType + callee
  only (no caller field) — see step 2 for the one harness extension this
  plan needs. When `certainty` is present it must be DEFINITE and only a
  DEFINITE fact violates (`E2eScenarioSidecar.java:301-326`); the
  listener ladder never emits DEFINITE, so an absent entry intended as
  "no fact at any certainty" MUST omit `certainty`.
- Fixtures are compiled in-JVM with `--release 17`
  (`E2eFixtureSupport.fixtureCompilerOptions`), so every scenario carries
  fixture-declared stub types at the canonical FQNs it uses (precedent:
  `e2e/framework-models/spring-mvc-entrypoint` stubs under
  `src/main/java/org/springframework/web/bind/annotation/`). The unit
  cells in `FrameworkEntrypointFactsTest` do NOT compile their sources,
  which is why the e2e fixtures add the stubs those cells omit.
- The compile cache lives at the FIXED shared path
  `target/e2e-compile-cache` (`E2eScenarioSuiteTest.java:66-67`), outside
  the per-test temp run root, with run-stable content-addressed keys and
  atomic publish (`E2eFixtureCompileCache.java:53-93`, `:117-119`). The
  key hashes the whole source set, so distinct fixtures never share
  entries: the first full run pays one fresh in-JVM javac compilation per
  scenario in the 6 GB / parallelism-2 sootup lane — same cost profile as
  the existing scenarios, monitor the first full run.
- `make adapter-coverage` deliberately does not instrument the sootup
  lane and PMD (`make java-lint`) analyzes production sources only
  (`pom.xml` `includeTests=false`), so a test-resources + test-lane
  change leaves both gates untouched.

## 1. Scope and derivation (equivalence classes, not ad hoc)

Scenarios mirror the equivalence-class cells in
`FrameworkEntrypointFactsTest` (E1-E40, Z1-Z41, plus the legacy L-cells
in this group's territory) that the #166 issue text names. Cells covered
per scenario:

### Group `spring-listeners` (new; context kind `spring-listener`)

| Scenario | Cells | Pins |
|---|---|---|
| `stream-service-activator` | E1 | StreamListener + ServiceActivator on one @Component bean: two POSSIBLE facts, callers "Spring Cloud Stream input binding" / "Spring Integration message channel", mechanism evidence |
| `handler-class-level-coannotation` | E1b | @RabbitHandler + @KafkaHandler with BOTH class-level listeners: two POSSIBLE facts with their callers |
| `handler-without-class-listener` | E1c, E1d | RabbitHandler without class-level @RabbitListener and KafkaHandler without class-level @KafkaListener: full absence |
| `handler-lookalike-class-listener` | E1e | demo.RabbitListener lookalike satisfies neither co-annotation gate: full absence |
| `transactional-event-listener-coexistence` | E2, E3, E4 | TransactionalEventListener-only method: exactly the transactional fact, NO EventListener fabrication (absent-with-caller, certainty OMITTED — see §2.4); both-annotations method: two facts; lookalike TransactionalEventListener: full absence |
| `message-mapping-controller-gate` | E5, E5b, E5c | MessageMapping on @Controller: POSSIBLE with caller "Spring message channel (WebSocket/RSocket)"; same on plain @Component: absent; demo.MessageMapping lookalike: absent |
| `event-listener-interface-decline` | E26 | @EventListener on a @Component interface: full absence (fabrication guard — Spring stereotypes never register interfaces) |
| `event-listener-bean-registered-interface` | E30 | @EventListener on a @Bean-registered interface: EMITS (round-2 finding 4 — the emit arm of the interface × bean-evidence interaction; Spring's listener post-processors select methods through interfaces, so the @Bean arm is deliberately exempt from the interface filter; guards the over-decline direction E26 alone leaves open) |
| `wildcard-import-decline` | L8 | `import org.springframework.kafka.annotation.*` on-demand import never resolves a canonical occurrence: full absence (JLS 6.4.1 name-resolution guard) |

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
| `both-arms-arm-b-wins` | Z13 | extends QuartzJobBean AND implements Job + registrar: exactly executeInternal (absent-with-callee pins the arm-A execute non-emission) |
| `nested-static-job` | Z10 | static-nested job + registrar: POSSIBLE with `demo.Jobs$NestedJob#execute` callee |
| `job-without-registrar` | Z2 | job gate satisfied, NO registrar: full absence (the two-gate model's abstention direction — the primary bug class) |
| `registrar-in-non-component` | Z17 | @Bean registrar method in a class with NO @Configuration/@Component: full absence (seam gate) |
| `registrar-in-plain-method` | Z18 | newJob in a plain (non-@Bean) method of a @Configuration: full absence (seam gate) |
| `registrar-lookalike-receiver` | Z20 | demo.JobBuilder lookalike receiver: full absence |
| `registrar-on-demand-import` | Z21 | `import org.quartz.*` receiver: full absence |
| `registrar-decoy-sibling-method` | Z23b | registrar @Bean method + decoy newJob in a sibling plain method: MyJob emits, OtherJob fully absent |
| `job-gate-lookalikes` | Z5, Z6 | lookalike demo.Job interface and lookalike demo.QuartzJobBean superclass: full absence |
| `quartz-ladder-unresolved` | Z28 | Z1 shape under the EXISTING `spring` kind (quartz family NOT observed): UNRESOLVED / ABSTAINED, registrationMetadataObserved=false |
| `quartz-quarkus-decline` | Z26 | Z1 shape under the EXISTING `plain` kind (QUARKUS framework): full absence |

27 scenarios → +27 dynamic tests → adapter-test pin 1361 → 1388
(SUPERSEDED by revision 6 — no counter exists; the per-lane "Tests run"
lines are the count evidence.)
(revision 1 said 19 with 20 rows listed — round-1 finding 1; revision 2
adds Z2/Z13/Z17/Z18 per finding 2 and E26/L8 per finding 3; revision 4
adds E30 per round-2 finding 4; the arithmetic matches the tables, and
revision 3 re-bases the pin on main @ 8b9d783's counter 1361).

### Residual — every uncovered cell, with justification

The e2e lane pins the group-level behaviors the issue names (mechanism
table, co-annotation gates, suffix-overlap coexistence, controller gate,
era-FQN table, two-gate positives AND declines, ladder); the unit matrix
(`FrameworkEntrypointFactsTest`) remains the exhaustive
per-cell coverage. Uncovered Z cells, all unit-pinned:

- Z1b, Z3b — qualified parent spellings (same gate as Z1/Z3, spelling
  variant only).
- Z4 — arm B without registrar; same abstention direction as Z2, which
  the `job-without-registrar` scenario pins for the group.
- Z7 — registrar targets a non-job type with its own execute; Z8 —
  abstract job; Z9 — record job; Z11 — local class job; Z12 —
  multi-level user interface; Z14 — inherited executeInternal; Z15 —
  enum job; Z30 — non-static member class job: shape-boundary declines,
  one representative family (`job-gate-lookalikes` + Z2) pinned at e2e.
- Z16 — job-side on-demand imports (job-file spelling variant of the
  Z21 registrar-side on-demand decline that IS covered).
- Z19/Z19b/Z19c/Z19d — @Bean return-type gate cells (emits/declines/
  lookalike/on-demand); the return-type gate is exercised transitively
  by every positive scenario.
- Z22 — fully-qualified receiver emits (spelling variant of Z1).
- Z23 — call-site matcher boundary probes (prefix/case/whitespace/
  string/continued-argument); micro-probes, unit territory.
- Z24, Z25, Z27, Z32 — cross-file/nested-configuration/multi-registrar/
  cross-file-nested seam variants; one cross-file shape is pinned by
  `two-gate-arm-a` (job and registrar in separate files).
- Z29 — vacuity (family observed, no shapes); covered in spirit by
  `quartz-quarkus-decline`'s absence direction.
- Z30b, Z31, Z33-Z41 — interface-nested job, overload parity, comment/
  type-parameter/dollar-package/member-shadowing/unicode/dot-class/
  variable-shadowing/instanceof probes: lexical micro-probes, unit
  territory (Z39-Z41 were the #158 review-round fixes; their shared
  primitives are blast-radius-covered by the full unit suite).

Uncovered E/L cells in this group's territory, unit-pinned: E12/E13
(container parity), L6 (non-bean decline), L7 (fully-qualified
spelling), L9 (private method, characterization), L10 (repeatable
container). E26 and L8 were promoted to scenarios per round-1 finding 3
and E30 per round-2 finding 4 (E26+E30 together pin both arms of the
interface × bean-evidence interaction — the stereotype filter's decline
arm and the @Bean-registration exemption's emit arm; L8 is a one-file
fixture guarding the false-DEFINITE class). The Quarkus
event-bus/scheduler cells stay in part 2 of #156 (after #159).

## 2. Harness extensions (test lane, additive)

1. `E2eFixtureSupport.springListenerContext(...)` — Spring Boot 2.7.18,
   production scope, `spring-listener-annotations` OBSERVED
   (source_annotations, src/main/java). Mirrors `quarkusRestContext`'s
   shape.
2. `E2eFixtureSupport.springQuartzContext(...)` — Spring Boot 2.7.18,
   `spring-quartz-job-registrations` OBSERVED.
3. `E2eScenarioSidecar.KNOWN_CONTEXT_KINDS` += {spring-listener,
   spring-quartz}; `E2eScenarioSuiteTest` runner switch maps both kinds
   (the `sourceSet` switch's `default` branch already compiles main
   only, so only the context switch gains cases).
4. `E2eScenarioSidecar.ExpectedAbsent` gains an OPTIONAL `caller` field
   (allowlisted, matched when present). Rationale: E2's pin is "exactly
   one fact — no EventListener fabrication" for the same callee; the
   current shape (relationshipType + callee) cannot express "no fact
   with caller X for callee Y" because the transactional fact itself
   occupies the callee. Omitting `caller` keeps full-absence semantics
   unchanged; the current allowlist rejects any `caller` key, so no
   existing sidecar carries one and none is affected. The E2 absent
   entry MUST OMIT `certainty` (review finding 4): a fabricated
   EventListener fact would land at POSSIBLE — the ladder never reaches
   DEFINITE — so an absent entry with `certainty: DEFINITE` would pass
   even if fabrication existed. The implementation updates the class
   javadoc, the field allowlist, `violates()`, and `toString()`
   together, and the E2 scenario is the guard for the extension (the
   sidecar has no separate unit test; the suite is its sole consumer —
   noted as accepted by the round-1 review).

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
3. EVIDENCE: raise the Makefile counter 1361 → 1388, run the gates
   (`make e2e-test`, `make adapter-test`, `make java-lint`), record
   receipts in the commit message.
   (SUPERSEDED by revision 6 — no counter raise; run the gates and
   record the receipts, which quote the per-lane "Tests run" lines.)

Commits: PLAN_166 (this plan; revision 2 = REVIEW_166P round 1
dispositions), SCENARIOS_166 (harness extensions + fixtures + sidecars,
one commit per group or one commit — review will adjudicate
granularity), EVIDENCE_166 (counter raise + gate receipts; SUPERSEDED by
revision 6 — the landed EVIDENCE commits carry gate receipts only, no
counter raise). If a defect
surfaces: RED_166 / GREEN_166 before EVIDENCE_166.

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

Stub bodies are minimal COMPILABLE shapes (review finding 5; round-2
finding 1 extends this to the lookalike scenario). The
QuartzJobBean stub contract is pinned: `public abstract class
QuartzJobBean implements Job` with a concrete (final) `execute(
JobExecutionContext)` delegating nowhere and `protected abstract
executeInternal(JobExecutionContext)` — required because arm-B fixtures
compile `MyBeanJob extends QuartzJobBean` and pass `MyBeanJob.class` to
`JobBuilder.newJob(Class<? extends Job>)` (the generic bound needs
QuartzJobBean to implement Job; a concrete execute keeps fixtures that
do not override it compiling; executeInternal stays abstract so the
`#executeInternal` callee exists as an override in the fixture). The
lookalike supertypes are pinned the same way (round-2 finding 1): the
unit cells' Z5/Z6 shapes do not compile against the canonical
`newJob(Class<? extends Job>)` bound, so the e2e lookalike fixture pins
`demo.Job` as an interface that `extends org.quartz.Job` and
`demo.QuartzJobBean` as an abstract class that `implements org.quartz.Job`
with a concrete execute — the declines are preserved because the scan
matches the implements/extends clause spelling (a user interface
extending org.quartz.Job never satisfies arm A, pinned by Z12, and arm
B requires the canonical
`org.springframework.scheduling.quartz.QuartzJobBean` superclass name);
widening the JobBuilder stub bound to `Class<?>` was rejected because it
would deviate the canonical stub from the registrar signature the
call-site matcher reasons about. The
JobBuilder stub is `newJob(Class<? extends Job>)` returning a JobBuilder
with `build()` → JobDetail. Annotation stubs carry exactly the members
the fixtures use, matching the unit cells: RabbitListener `String[]
queues()`, KafkaListener `String[] topics()` + `String groupId()`,
SqsListener/StreamListener/MessageMapping `String value()`,
ServiceActivator `String inputChannel()`, TransactionalEventListener
and the Notification*Mapping family no members (marker use). Lookalike
stubs (demo.* spellings) carry exactly the members the unit cells give
them.

## 5. Risks / open questions for review

- The expectedAbsent-caller extension (§2.4) is the only harness
  semantics change; the round-1 review verified it cannot weaken
  existing full-absence pins (optional field, allowlist-rejected before,
  absent in every existing sidecar).
- Compile-cache: fixed shared path with run-stable content-addressed
  keys (§0); distinct fixtures never share entries, so the first full
  run pays 27 fresh in-JVM javac compilations in the 6 GB /
  parallelism-2 sootup lane — same cost profile as the existing
  scenarios. Monitor the first full run.
- sootup-lane heap: 27 additional compilations; watch the first
  `make adapter-test` for OOM under the fixed lane sizing.
- Naming: group names `spring-listeners`, `aws-eras`, `quartz-registrar`
  follow the existing lowercase-hyphen group convention.

Confidence: 0.88 — the harness and model facts are code-verified by two
independent sessions (this one and the round-1 review); the residual
uncertainty is fixture-compilation details (stub member shapes, pinned
in §4) and first-run lane sizing.
