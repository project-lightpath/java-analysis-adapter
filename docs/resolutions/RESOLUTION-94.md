# RESOLUTION-94 — Entrypoint mechanism backlog: §1 delivered, §2 designed, §3 unchanged

Issue: project-lightpath/java-analysis-adapter#94 (backlog from #84's triage).
Branch: `issue-94-entrypoint-mechanisms`. Plan: `docs/plans/PLAN-94.md`
(two adversarial review rounds, 16 findings, all addressed pre-implementation).

## What landed (§1, one PR)

**Spring listener table** (`FrameworkEntrypointScanning`): 10 new mechanisms
alongside the existing 4, all artifact-verified FQNs (PLAN-94 §0):

- StreamListener, ServiceActivator (bean gate only)
- RabbitHandler, KafkaHandler (any-of class-level co-annotation gate:
  canonical @RabbitListener / @KafkaListener on the declaring type)
- TransactionalEventListener (suffix-overlap safe, both directions pinned)
- MessageMapping + the Notification*Mapping family (Controller|RestController
  class-level gate; both 2.x and 3.x era FQNs for the AWS family)
- SqsListener (both 2.x spring-cloud-aws and 3.x io.awspring.cloud FQNs)

**Quarkus**: @ConsumeEvent (io.quarkus.vertx) as a second, method-position
listener scan with a declaration-shape gate (top-level or static-nested
declared type, no bean-defining-annotation requirement) modeling
`VertxProcessor.autoAddScope`; the Quarkus listener scan is now the union
of @Observes (bean-gated, parameter-position, unchanged) and @ConsumeEvent.
The Quarkus @Scheduled gate became bean-declared OR Arc bean-class shape
(a concrete — class or record, non-abstract, non-enum — top-level or
static-nested declaration; non-bean non-static member classes are
Arc-rejected and never scheduled), modeling both `SchedulerProcessor`
arms: a STATIC @Scheduled method emits for any declared type (the
raw-annotation-index arm has no declaring-type filter), while instance
methods require the bean arm or the shape above (auto-add-scope for
non-static methods on scope-less classes). The bean arm keeps its
documented residual (abstract/enum + bean annotation shapes).

**Emission** (`BoundedFrameworkModelEntrypointFacts`): mechanism-aware
Quarkus listener facts — @ConsumeEvent emits rule `quarkus-event-consumer`,
caller "Quarkus Vert.x event bus", evidence kind `listener_annotation`,
metadata family `quarkus-consume-event-annotations` (own id: gating it on
the observer family would fabricate POSSIBLE from an unrelated family).
All new Spring mechanisms share `spring-listener-annotations` (family
describes Spring-platform listener annotations; keeps the contract
declaration surface stable — the reviewed judgment call, PLAN-94 §7).

**Falsified by preflight and declined** (recorded so the next triage does
not re-chase them): `@SnsListener` (does not exist in any spring-cloud-aws
release; the real SNS surface is the Notification*Mapping family, added),
`@KinesisListener` (Spring Cloud Stream Kinesis binder uses @StreamListener,
already covered), `@S3EventNotification` (a payload type, not an annotation).

## Test evidence

- CodeRabbit second review (5 findings, all addressed): 3 doc
  corrections plus two behavioral fixes verified against primary sources
  by a fix-plan review subagent — (F4) the Spring Cloud AWS middle era:
  SqsListener and the Notification*Mapping family also exist under
  io.awspring.cloud.messaging.* in 2.3/2.4 (2.4.4 apidocs verified; the
  2.2→2.3 rename boundary itself was not probed — the FQN set covers
  both lines either way), all four table entries gained the middle-era
  FQN (E39/E40); (F5) VertxProcessor auto-add-scope is bean evidence for
  @Observes on the same class (the transformer promotes the whole class;
  E38/E38d/E38e), shape-gated by isArcBeanClassShape because the
  transformer has no shape filter but Arc rejects abstract/enum/local/
  inner classes (E38b/E38c pins). RESIDUAL: @Vetoed on an unscoped
  @ConsumeEvent class — the transformer still adds @Singleton but Arc
  honors the veto, so the class is not a bean; same pre-existing shape
  as the scope arm of cdiBeanDeclared, recorded not fixed.
- CodeRabbit PR review (6 findings, all addressed): 3 doc corrections
  (PLAN-94 scheduled-gate wording and ladder row; the r2a receipt wording
  in this file) and 3 behavioral fixes verified against the Quarkus 3.40.1
  sources and Arc bytecode — static @Scheduled methods emit for ANY
  declared type (the raw-index arm has no declaring-type filter; E24
  split, E34, E37), implicitly-static nested shapes emit (E29 converted,
  E31, E33), and abstract classes and enums are excluded from the
  @ConsumeEvent gate (Arc bean-discovery eligibility; E32, E35, E36
  boundary pin). Adjudicated by a fix-plan review subagent before
  implementation. RESIDUAL (flagged, not changed — pre-existing #84
  behavior outside CodeRabbit's scoped ask): an abstract class or enum
  with a bean-defining annotation and an instance @Scheduled/@Observes
  method still emits through the bean arm; for @Scheduled that shape is a
  Quarkus build error ("Non-static @Scheduled methods may not be declared
  on abstract classes and interfaces"), so the fact describes a method in
  an application that cannot deploy — a follow-up candidate, not a
  benign over-approximation.
- Round-5 verification review: 5 findings (1 MAJOR), all addressed — the
  kind guard scoped so the @Bean-registration arm stays registration
  evidence (a @Bean-registered interface's annotated methods are real
  roots: Spring's listener post-processors traverse interfaces; E30),
  E28's fixture corrected to a single multi-class file, stale gate
  description fixed, isConcreteDeclaredType local-filter deferral
  documented, the non-static-member residual extended to the @Scheduled
  bean arm.
- Round-4 verification review: 5 findings (2 MAJOR), all addressed — the
  kind gate audited onto the bean-evidence gates (isConcreteDeclaredType
  in isBeanDeclared: a bean-annotated interface no longer emits for
  @Observes/@EventListener, E25/E26), the Quarkus @Scheduled declared arm
  tightened to top-level/static-nested (non-static member classes are
  Arc-rejected and never scheduled, E27), E28 pins secondary-top-level
  emission, E29 pins the nested-record intentional abstention.
- 58 new cells (E1–E40: E1–E22b incl. E17c/E21b, E6 intentionally unused —
  reserved for the falsified @SnsListener; round-3 review cells E17d/E17e/
  E17f/E23/E24). RED_94: 17 failed against unchanged production code
  (new-mechanism positives); decline cells and container parity cells
  (E12/E13) passed as regression pins. REVIEW_94 round 3: E23/E24 (the
  interface fabrication) failed red-first before the kind gate landed;
  E17d/E17e/E17f passed as pins. The E1b fixture was corrected during
  GREEN (missing @Component — class-level @RabbitListener alone does not
  register a Spring bean, so the RED failure ran through the pre-existing
  bean gate, not the new co-annotation gate); receipt r9 (gate removal
  reddens E1c while E1b stays green) is the post-hoc RED-equivalent proof
  the cell exercises the gate.
- GREEN_94: 76/76 FrameworkEntrypointFactsTest.
- Mutation receipts r1–r9 (plus r2 split into both collapse directions),
  r10–r12 from the CodeRabbit round: r1 E2+E4; r2a E15 AND E14 (both are
  correct manifestations of the metadata collapse — collapsing the
  ConsumeEvent id onto the observer id makes every ConsumeEvent fact gate
  on the observer family, so E14's UNRESOLVED is the expected additional
  red, not an isolation failure; the receipt log's FAIL marker records
  exactly this); r2b E15b; r3 E14+E18; r4 E7; r5 E10+E11; r6 E12; r7 E17
  (E14 green); r8 E21+E22 (Q6 green); r9 E1c (E1b green); r10 static
  bypass (E24-static/E34/E37); r11 abstract/enum exclusion (E32/E35);
  r12 implicit-static credit (E29/E31/E33, E17c green).
- Round-3 adversarial implementation review: 5 findings (2 MAJOR), all
  addressed — interface-declared @ConsumeEvent/@Scheduled now decline
  (isConcreteType kind gate in both declaration-shape gates; E23/E24),
  documented declines pinned (E17d inner-member, E17e annotation-argument
  "static" boundary both directions, E17f multi-level static nesting),
  E17b/E22b made non-vacuous, E8 mechanism assertion added. The kind gate
  rewrite also fixed a latent misclassification: the file.typeName() fast
  path treated a secondary top-level class in a multi-class file as
  nested (requiring static); nesting is now detected positionally.
- Gates: `make adapter-test` 1193 executions (floor raised 1135→1193,
  +58, zero failures); `make java-lint` zero findings under the pinned
  Temurin 17.0.21.1 (one PMD-forced refactor: main-method scanning
  extracted to FrameworkMainMethodScanning, behavior identical, and
  listenerCaller switch → map; commit 36a9fd6).

## §2 design passes (registration-model-first)

1. EJB @MessageDriven: blocked on a third contract that exercises EJB.
2. Quartz: **DELIVERED** — the registration model landed on branch
   `issue-94-registration-models` (issue #158): the bounded
   `JobBuilder.newJob(X.class)` @Bean-JobDetail registrar seam with the
   two-gate entry/registrar model, 43 equivalence cells, 13 mutation
   receipts, floor 1193→1236 on the branch (1267 after the #157 e2e
   merge). Full record:
   `docs/resolutions/RESOLUTION-158.md` (plan:
   `docs/plans/PLAN-94-quartz.md`).
3. Programmatic registration (KafkaListenerEndpointRegistrar,
   ScheduledTaskRegistrar): no single bounded shape — polymorphic binding
   surfaces (string method names, lambdas, class literals). Abstention.

## §3 (technically blocked): unchanged

JEP 512 and company — re-evaluate only when the blocking condition changes.

## Residuals (documented over-approximations and gaps)

- Implicitly-static nested shapes are now EMITTED (CodeRabbit round 6,
  fix B): nested records (JLS 8.10) and classes nested in interfaces
  (JLS 9.5) carry implicit static-member evidence; E29 was converted to a
  positive and E31/E33 pin the shapes. Nested enums remain declined —
  Arc excludes enums from bean candidates entirely (E35).
- Methods in enum-constant bodies attribute to the enum type (the
  constant subclass is not modeled); characterization cell left open.
- Interfaces (and source-level @interface declarations, which parse with
  kind "interface") are declined by both declaration-shape gates and by
  the bean-evidence gates — EXCEPT the Spring @Bean-registration arm,
  which is registration evidence even for an interface (round 5, E30:
  Spring's listener post-processors select methods through interfaces) — Arc
  never registers them as bean classes and the auto-add-scope build steps
  target classes. The Quarkus raw-index static arm plausibly collects
  static @Scheduled interface methods; abstention is the safe direction
  (pinned E24, Quarkus 3.40.1 note).
- Non-static member classes with @ConsumeEvent are declined (Arc rejects
  them as bean classes — emitting would fabricate). The pre-existing
  @Observes cdiBeanDeclared gate — and the Quarkus @Scheduled bean arm,
  which routes through the same cdiBeanDeclared — has the same
  non-static-member shape unhandled on the decline side (N3 pins
  static-nested only): a non-static member class with a bean-defining
  annotation and @Observes (or @Scheduled)
  still emits — pre-existing, recorded here per the weakness-disposition
  rule.
- Private/abstract Quarkus @Scheduled methods are build-time rejected by
  validateScheduledBusinessMethods but still emit from the adapter (L9
  class).
- Class-level co-annotation gates are single-level (inherited class-level
  listeners are not followed — the #84 nested-type/inheritance residual).
- Composed user meta-annotations on the controller/co-listener side
  decline (safe abstention).
- The auto-add-scope arms model Quarkus 3.40.1 build steps; a Quarkus
  major changing them needs a re-probe.
