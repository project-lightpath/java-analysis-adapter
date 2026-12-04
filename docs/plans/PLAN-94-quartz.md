# PLAN-94-quartz — §2 item 2: Quartz job registration model

Issue: project-lightpath/java-analysis-adapter#94 §2 (registration-model-first
entrypoint mechanisms). Branch: `issue-94-registration-models` (from the
PR #151 merge, c8278a5). This plan covers ONLY the Quartz item; the §2
design passes for all three items live in PLAN-94.md §2.5 /
RESOLUTION-94.md and are not repeated here except where this preflight
sharpened them.

## 0. Preflight: artifact-verified library facts (§0 rule)

Every FQN and semantic below was verified against downloaded Maven Central
artifacts (quartz 2.3.2, spring-context-support 5.3.31,
spring-boot-autoconfigure 2.7.18 — the Boot line of the fsi-spring-boot
contract), javap on the actual classes:

- `org.quartz.Job` — interface; `void execute(JobExecutionContext) throws
  JobExecutionException`. The Quartz entry method.
- `org.quartz.JobBuilder` — **NOT** `org.quartz.impl.JobBuilder` (that was
  the 1.x package; the 2.x jar puts JobBuilder in `org.quartz`). Verified:
  `public static JobBuilder newJob(Class<? extends Job>)` and
  `public JobDetail build()`. Also `newJob()` (no-arg) + `ofType(Class)`
  exists — see residuals.
- `org.quartz.JobDetail` — interface; `getJobClass()` returns
  `Class<? extends Job>`.
- `org.springframework.scheduling.quartz.QuartzJobBean` — abstract class
  implementing Job; `public final void execute(JobExecutionContext)` and
  `protected abstract void executeInternal(JobExecutionContext)`. `final`
  matters: a user class extending QuartzJobBean CANNOT declare its own
  `execute`; the user entry method is `executeInternal`. The Quartz support
  classes live in **spring-context-support**, not spring-context.
- Boot 2.7.18 `QuartzAutoConfiguration.quartzScheduler` bytecode: takes
  `ObjectProvider<JobDetail>` and calls
  `SchedulerFactoryBean.setJobDetails([JobDetail)` — **every JobDetail
  bean in the Spring context is registered with the scheduler** under
  spring-boot-starter-quartz. This is the load-bearing registration
  semantics: a `@Bean`-exposed `JobDetail` IS observable scheduler
  registration.
- `MethodInvokingJobDetailFactoryBean` (same package) extends
  `ArgumentConvertingMethodInvoker` and binds via
  `setTargetObject`/`setTargetMethod(String)`/`setTargetBeanName(String)` —
  string and bean-reference binding surfaces, exactly the polymorphic
  shapelessness that keeps §2 item 3 and this arm deferred.

## 1. Preflight triage of the three §2 items

1. **EJB @MessageDriven** — still **blocked on a third contract**: the
   checked-in bounded contracts are fsi-spring-boot and java21-quarkus
   only; neither exercises EJB. Registration is app-server deployment,
   unobservable in the bounded model. Not implemented.
2. **Quartz jobs** — **tractable, selected**. The bounded registrar shape
   is `JobBuilder.newJob(X.class)` inside a canonical Spring `@Bean`
   method of a Spring component whose return type resolves to
   `org.quartz.JobDetail`. Every needed scanner primitive already exists
   with precedent: `parentSpellings` + `resolveKnownFrameworkType`
   (implements/extends resolution), `springBeanAnnotation` +
   `springComponent` (the @Bean seam, the `registeredSpringBeanTypes`
   precedent), `resolveReferenceType` (class-literal target resolution),
   `canonicalAnnotationOccurrences` conventions (lookalike/wildcard
   semantics to mirror).
3. **Programmatic listener/scheduler registration** — still **no single
   bounded shape**; freshly re-confirmed by the MIJDFB bytecode above
   (string method names, bean-name references). Abstention.

## 2. The registration model (spec)

Primary bug class restated: `implements Job` alone is NOT entrypoint
evidence — an unregistered Job implementation is unreachable dead code. A
fact is emitted only when BOTH gates hold:

**Entry gate** (on the declared type T, in T's own declaration):
- T is a declared **class** (not interface, enum, record — Quartz
  instantiates jobs through a no-arg constructor; records have none, and
  interfaces/enums are not instantiable), **not local**, **not abstract**
  (Quartz cannot instantiate an abstract job; `newJob(X.class)` on an
  abstract X is a runtime instantiate failure).
- Arm A ("QuartzJob"): an interface parent spelling of T resolves
  canonically to `org.quartz.Job`. Entry method: the method named
  `execute` declared by T itself.
- Arm B ("QuartzJobBean"): T's superclass spelling (first parent of the
  class header) resolves canonically to
  `org.springframework.scheduling.quartz.QuartzJobBean`. Entry method: the
  method named `executeInternal` declared by T itself (QuartzJobBean's
  `execute` is final and dispatches to `executeInternal`).
- If both arms match (legal: `extends QuartzJobBean implements Job` is
  redundant but compiles), arm B wins — exactly one fact, `executeInternal`.
- The entry method must be declared by T's own declaration: the
  `MethodInfo`'s declaring type (`typeContaining(file,
  declarationStart(file, method.start()))`, the `registeredSpringBeanTypes`
  precedent) must equal T, and the match is by METHOD NAME ONLY — arity is
  not checked (a Job implementor must declare `execute(JobExecutionContext)`
  to compile; the parent + registrar gates bound the risk). Constructors
  cannot collide with `execute`/`executeInternal` names in practice; the
  lookup still filters constructor-shaped `MethodInfo`s by name, the
  `springProxyMethod` precedent. An `executeInternal`/`execute` inherited
  from a user superclass is NOT followed (documented residual, the house
  multi-level-inheritance residual).

**Registration gate** (registrar call-site shape):
- A canonical Spring `@Bean` method M, in a class that is a Spring
  component (`springComponent`, @Configuration/@Component — lite-mode @Bean
  included, mirroring `registeredSpringBeanTypes`), whose return type
  resolves to `org.quartz.JobDetail` (any spelling that
  `resolveReferenceType` resolves to that FQN: simple + explicit import,
  or fully-qualified `org.quartz.JobDetail`; on-demand imports never
  resolve a library type — residual), AND
- M's BODY contains `JobBuilder.newJob(<Literal>.class)`. The body is
  delimited by the `MethodInfo` containment primitive
  (`methodContains`/`matchingDelimiter` anchored at `method.end() - 1`,
  which is the opening brace — `MethodInfo.end()` is NOT the body end);
  the search text is the literal/comment-masked source. Searching only
  `start()..end()` would silently decline every positive (header-only);
  searching the whole file would fabricate from a decoy `newJob` in a
  sibling method — both directions are pinned by cells (Z23b). The
  receiver spelling
  resolves canonically to `org.quartz.JobBuilder` — fully-qualified
  spelling, or simple name with a canonical explicit import
  (`import org.quartz.JobBuilder;`), the `canonicalAnnotationOccurrences`
  convention. An on-demand import (`import org.quartz.*;`) does NOT make
  the receiver canonical (mirrors annotation semantics; pinned cell), and
  `<Literal>` resolves via `resolveReferenceType` at the occurrence offset
  to the job type T.
- A `newJob` occurrence with no class-literal first argument (no-arg +
  `.ofType(...)`, `newJob(someVariable)`, string argument) is NOT
  registration evidence for any type (bounded shape; residuals).

**Emission** (POSSIBLE ceiling, registration-observed):
- Fact: `framework_entrypoint`, callee `T#execute` / `T#executeInternal`,
  mechanism `QuartzJob` / `QuartzJobBean`, kind `quartz_job`, rule
  `spring-quartz-job`, caller `Quartz scheduler (Spring SchedulerFactoryBean)`,
  evidence kind `registrar_call_site` (new), symbols = the exact
  `JobBuilder.newJob(X.class)` source spellings (all occurrences), evidence
  path/line anchored on the entry method declaration.
- Certainty ladder: new metadata family `spring-quartz-job-registrations`
  (own family — the r2a E15 lesson: never gate on an unrelated family).
  Family observed ⇒ POSSIBLE; not observed ⇒ UNRESOLVED (fact retained,
  abstained — scan-incomplete visibility; the `registrar_call_site`
  evidence kind and symbols are kept, only certainty abstains, the
  existing UNRESOLVED message path). Never DEFINITE: bean
  conditions/@Profile and scheduler startup remain runtime container state.
- Attributes: `registrationMetadata` = family id; and
  `registrationMetadataObserved` TRACKS THE LADDER — `true` when the family
  is observed (POSSIBLE), `false` when not (UNRESOLVED), mirroring how
  `annotationMetadata`/`registrationMetadataObserved` behave today. This is
  the first mechanism whose facts carry observed registration evidence;
  the annotation mechanisms keep `annotationMetadata` +
  `registrationMetadataObserved: false`.
- Spring Boot scan only. The framework guard sits in the scanning wrapper
  (`quartzJobEntrypoints(framework)` mirrors `messageListenerMethods`,
  which dispatches on framework at `FrameworkEntrypointScanning:140`), so
  the Z26 cross-framework cell declines at extraction and the emission
  layer stays framework-agnostic.
- Multiple registrars for one job ⇒ exactly ONE fact: merging is the
  scanning class's responsibility (one `FrameworkEntrypointMethod` per job
  entry method, symbols = the union of all `JobBuilder.newJob(X.class)`
  occurrence spellings — `entrypointFactId` does not include symbols, so
  unmerged duplicates would collide on one id).

## 3. Files touched

- `src/main/java/com/projectlightpath/analysis/java/
  QuartzJobRegistrationScanning.java` (new; keeps
  FrameworkEntrypointScanning under the PMD GodClass ceiling) — entry-gate
  and registrar-shape extraction, returning a list of
  `FrameworkEntrypointMethod` (kind `quartz_job`) built from the job's own
  file/method plus the registrar occurrence symbols.
- `SourceMetadataScanner.java` — one delegating wrapper
  `quartzJobEntrypoints(framework)` (mirror of `messageListenerMethods`).
- `BoundedFrameworkModelEntrypointFacts.java` — `quartzFacts` emission
  wired into `entrypointFacts` for SPRING_BOOT; `EntrypointEmission` gains
  a registration-evidence flag that swaps the attribute keys
  (`registrationMetadata`/`registrationMetadataObserved:true` instead of
  `annotationMetadata`/`...Observed:false`). If PMD forces extraction,
  the emission moves to a sibling layer class behavior-identically
  (documented in the commit message).
- `src/test/java/com/projectlightpath/analysis/java/
  FrameworkEntrypointFactsTest.java` — new Z-cells only, zero edits to
  existing cells.
- `Makefile` — floor raise 1193 → 1193 + cell count.
- `docs/plans/PLAN-94-quartz.md`, `docs/resolutions/RESOLUTION-94.md`
  (§2 sharpened record), PLAN-94.md §2.5 pointer sentence only if needed.

No fixture/contract changes (synthetic temp-dir fixtures, the #84/#94
pattern). No `spike/` inputs.

## 4. Equivalence-class cells (derived from the spec, not examples)

Matrix dimensions: entry arm × canonical resolution (job side, registrar
receiver, seam return type) × registration gate × declaration shape ×
ladder. New cells use the **Z prefix** (the Q prefix is taken by the
Quarkus cells at FrameworkEntrypointFactsTest:302-595); zero edits to
existing cells:

Entry gate:
- Z1 arm A positive: explicit `import org.quartz.Job;`, `implements Job` +
  registrar ⇒ POSSIBLE, `X#execute`, mechanism QuartzJob, rule/caller/
  kind/evidence-kind asserted, registrationMetadataObserved=true.
- Z1b arm A positive, QUALIFIED parent spelling `implements org.quartz.Job`
  (no import) ⇒ emits.
- Z2 arm A without registrar ⇒ no fact (dead code — THE §2 principle).
- Z3 arm B positive: explicit
  `import org.springframework.scheduling.quartz.QuartzJobBean;`,
  `extends QuartzJobBean` + registrar ⇒ POSSIBLE, `X#executeInternal`,
  mechanism QuartzJobBean.
- Z3b arm B positive, qualified superclass spelling ⇒ emits.
- Z4 arm B without registrar ⇒ no fact.
- Z5 lookalike Job: user-defined `demo.Job`, `implements Job` + registrar
  ⇒ no fact.
- Z6 lookalike QuartzJobBean: user `demo.QuartzJobBean` superclass +
  registrar ⇒ no fact.
- Z7 registrar targets a non-job type (`newJob(Plain.class)` where Plain
  has no Job parent) ⇒ no fact for Plain.
- Z8 abstract job class + registrar ⇒ no fact (instantiate failure).
- Z9 record job (`record X(...) implements Job`) + registrar ⇒ no fact
  (no no-arg constructor).
- Z10 static-nested job class + registrar ⇒ emits, nested callee naming
  (the `$` convention, E17f precedent).
- Z11 local class job inside a method + registrar ⇒ no fact.
- Z12 multi-level: `X implements UserJobInterface`, `UserJobInterface
  extends org.quartz.Job` ⇒ no fact (own-declaration bound; residual).
- Z13 both arms: `extends QuartzJobBean implements Job` ⇒ exactly ONE
  fact, `executeInternal` (QuartzJobBean.execute is final — verified).
- Z14 arm B without own `executeInternal` (inherits from user base) ⇒ no
  fact for the subclass; the base declares it but has no registrar ⇒ no
  fact for the base either (residual pin).
- Z15 enum job (`enum X implements Job`) + registrar ⇒ no fact.
- Z16 job-side on-demand import: `import org.quartz.*;` + `implements
  Job` + registrar ⇒ no fact (on-demand never canonical for a library
  type — mirror of the annotation convention).

Registration gate:
- Z17 `newJob` in a @Bean-JobDetail method of a NON-component class ⇒ no
  fact.
- Z18 `newJob(X.class)` in a plain (non-@Bean) method of a component ⇒ no
  fact.
- Z19 @Bean method with non-JobDetail return type (e.g. String) containing
  `newJob(X.class)` ⇒ no fact.
- Z19b @Bean return type spelled fully-qualified `org.quartz.JobDetail` ⇒
  emits.
- Z19c @Bean return type lookalike `demo.JobDetail` ⇒ no fact.
- Z20 lookalike registrar: `import demo.JobBuilder;` user class with
  static `newJob` at an otherwise valid seam ⇒ no fact.
- Z21 on-demand import `import org.quartz.*;` receiver ⇒ no fact
  (on-demand never canonical — annotation-convention mirror).
- Z22 fully-qualified `org.quartz.JobBuilder.newJob(demo.MyJob.class)` ⇒
  emits.
- Z23 boundary probes on the call-site matcher: `newJobX(` (prefix
  overlap), `jobBuilder.newJob(` lowercase receiver, `newJob( X.class )`
  with whitespace (emits — legal Java), `newJob("x")` string argument ⇒
  no fact.
- Z23b body-containment co-location: a valid @Bean-JobDetail seam
  registering `MyJob`, plus `newJob(OtherJob.class)` in a PLAIN method of
  the same component (OtherJob implements Job) ⇒ exactly one fact, for
  `MyJob` only — pins that the search is method-body-bounded, not
  file-bounded (round-1 review, finding 2).
- Z24 cross-file resolution: registrar in `Config.java`, job in
  `MyJob.java` — same-package simple spelling AND import-qualified
  spelling variants ⇒ emits.
- Z25 nested registrar seam: static-nested `@Configuration` class holding
  the @Bean-JobDetail method ⇒ emits (springComponent handles nested
  types; previously untested at this seam).
- Z26 cross-framework decline: the Z1 shape under a QUARKUS scan ⇒ no
  fact.
- Z27 two registrars for one job (two @Bean JobDetail methods) ⇒ exactly
  one fact, both spellings in symbols.

Ladder:
- Z28 Z1 shape without the `spring-quartz-job-registrations` family ⇒
  UNRESOLVED, fact retained (ABSTAINED), registrationMetadataObserved=
  false.
- Z29 family observed, no quartz shapes in the source ⇒ no fact
  (vacuity).

31 cells ⇒ floor 1193 → 1224 (adjusted to the actual count at
EVIDENCE; the count assertion is the gate).

## 5. TDD methodology

- RED_94Q: all Z-cells committed against unchanged production code.
  Expected red: positives Z1/Z1b/Z3/Z3b/Z10/Z13/Z22/Z23(whitespace
  variant)/Z24/Z25/Z27 (no quartz mechanism exists) and Z28 (no fact at
  all today, so the UNRESOLVED retention fails). Decline cells (Z2/Z4/
  Z5/...) pass as regression pins.
- GREEN_94Q: minimal change — the scanning class, scanner wrapper,
  emission wiring, floor raise.
- REFACTOR_94Q: only if PMD forces placement changes; behavior identical,
  documented in the commit message.
- EVIDENCE_94Q: `make adapter-test` (floor raised, zero failures) +
  `make java-lint` (zero findings, pinned Temurin 17.0.21.1) + mutation
  receipts, each executed red under exactly its own mutation, with the
  mutation boundary stated precisely:
  - m1 remove the entry gate (the Job/QuartzJobBean parent check,
    everything else unchanged) ⇒ Z5/Z6/Z7/Z12/Z16 red.
  - m2 remove the registrar requirement (entry gate alone emits) ⇒ Z2/Z4
    red.
  - m3 remove ONLY the @Bean + JobDetail-return requirement (the
    springComponent check on the declaring type and the method-body
    containment STAY) ⇒ Z18/Z19/Z19c red; Z17 stays green (the component
    check still declines it).
  - m4 drop canonical receiver resolution (any `newJob` receiver counts) ⇒
    Z20/Z21 red.
  - m9 drop canonical JOB-PARENT resolution (name-only parent match) ⇒
    Z5/Z16 red (and Z6 — one receipt, its own cells).
  - m5 drop the concrete-class shape gate ⇒ Z8/Z9/Z15 red.
  - m6 arm-selection swap (execute ↔ executeInternal) ⇒ Z1/Z3/Z13 red.
  - m7 remove the metadata-family gate (always POSSIBLE) ⇒ Z28 red.
  - m8 collapse the family id onto `spring-listener-annotations` ⇒ Z28
    red ONLY (Z29 stays green: shapes drive emission, the family gates
    certainty — round-1 review, finding 3).

## 6. Gates (after every item)

- `make adapter-test` — execution count must not decrease; floor raised
  by the Z-cell count.
- `make java-lint` — zero findings under the pinned Temurin 17.0.21.1.

## 7. Residuals (documented declines — safe direction)

- `import static org.quartz.JobBuilder.newJob;` + bare `newJob(X.class)`
  — legal, idiomatic Quartz; the bounded receiver-spelling shape declines
  it (round-1 review, finding 5).
- `JobBuilder.newJob().ofType(X.class)` chained binding arm (false
  decline; the no-arg + ofType spelling).
- `JobDetailFactoryBean.setJobClass(X.class)` at the same @Bean seam
  (false decline; equally bounded, not in the issue's named shape).
- `MethodInvokingJobDetailFactoryBean` registrar arm (string method-name
  and bean-name binding — item-3 shapelessness; the reason this arm is
  deferred with item 3).
- On-demand `import org.quartz.*;` for the @Bean method's `JobDetail`
  return type: `onDemandImportedTypes` resolves only scanned source
  types, so the seam declines (same for the job-side parent and the
  receiver — pinned Z16/Z21).
- Inherited `execute`/`executeInternal` from user superclasses (Z12/Z14;
  the house multi-level-inheritance residual).
- Trigger wiring (`CronTriggerFactoryBean` etc.) — a JobDetail without a
  live trigger is still a registered bean; Boot's
  SchedulerFactoryBeanCustomizer path and conditional beans
  (@Profile/@ConditionalOnProperty) remain runtime state, stated in the
  limitation string.
- No bounded contract declares `spring-quartz-job-registrations` today;
  production quartz facts are UNRESOLVED until a contract does (the
  ladder's contract-level visibility rule).

## 8. Confidence

0.88 — all library facts artifact-verified (§0), all scanner primitives
exist with precedent callers, the emission surface is a small extension of
a proven pattern, and round-1 plan review (10 findings: 3 MAJOR, 4 MINOR,
3 INFO) is fully addressed above. Residual risk is PMD placement pressure
on BoundedFrameworkModelEntrypointFacts and implementation-review
findings on the registrar matcher boundaries.

## 9. Review record

- Round 1 (full adversarial plan review): 10 findings — Z-prefix rename
  (Quarkus Q-cells collide), body-containment primitive pinned + Z23b
  co-location cell, m3/m8 receipt boundaries corrected (m8 reddens Z28
  only), job-side/seam-side canonical-resolution cells added (Z1b/Z16/
  Z19b/Z19c), static-import and on-demand-return residuals, attribute
  ladder-tracking, framework guard location pinned, own-declaration
  method-match pinned, multi-registrar merge responsibility pinned, floor
  recomputed (31 cells → 1224). All addressed in this revision.
