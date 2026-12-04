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
- The entry method must be declared by T's own declaration; an
  `executeInternal`/`execute` inherited from a user superclass is NOT
  followed (documented residual, the house multi-level-inheritance
  residual).

**Registration gate** (registrar call-site shape):
- A canonical Spring `@Bean` method M, in a class that is a Spring
  component (`springComponent`, @Configuration/@Component — lite-mode @Bean
  included, mirroring `registeredSpringBeanTypes`), whose return type
  resolves to `org.quartz.JobDetail`, AND
- M's body (literal/comment-masked text) contains
  `JobBuilder.newJob(<Literal>.class)` where the receiver spelling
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
  abstained — scan-incomplete visibility). Never DEFINITE: bean
  conditions/@Profile and scheduler startup remain runtime container state.
- Attributes: `registrationMetadata` = family id and
  `registrationMetadataObserved` = `true` (the first mechanism whose facts
  carry observed registration evidence; the annotation mechanisms keep
  `annotationMetadata` + `registrationMetadataObserved: false`).
- Spring Boot scan only; the identical source shape under a Quarkus scan
  declines (E19 precedent).
- Multiple registrars for one job ⇒ exactly ONE fact, all occurrence
  spellings collected in the symbols.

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
  FrameworkEntrypointFactsTest.java` — new Q-cells only, zero edits to
  existing cells.
- `Makefile` — floor raise 1193 → 1193 + cell count.
- `docs/plans/PLAN-94-quartz.md`, `docs/resolutions/RESOLUTION-94.md`
  (§2 sharpened record), PLAN-94.md §2.5 pointer sentence only if needed.

No fixture/contract changes (synthetic temp-dir fixtures, the #84/#94
pattern). No `spike/` inputs.

## 4. Equivalence-class cells (derived from the spec, not examples)

Matrix dimensions: entry arm × canonical resolution × registration gate ×
declaration shape × ladder. New cells (Q prefix, FrameworkEntrypointFactsTest):

Entry gate:
- Q1 arm A positive: `implements org.quartz.Job` + registrar ⇒ POSSIBLE,
  `X#execute`, mechanism QuartzJob, rule/caller/kind/evidence-kind
  asserted, registrationMetadataObserved=true.
- Q2 arm A without registrar ⇒ no fact (dead code — THE §2 principle).
- Q3 arm B positive: `extends QuartzJobBean` + registrar ⇒ POSSIBLE,
  `X#executeInternal`, mechanism QuartzJobBean.
- Q4 arm B without registrar ⇒ no fact.
- Q5 lookalike Job: user-defined `demo.Job`, `implements Job` + registrar
  ⇒ no fact.
- Q6 lookalike QuartzJobBean: user `demo.QuartzJobBean` superclass +
  registrar ⇒ no fact.
- Q7 registrar targets a non-job type (`newJob(Plain.class)` where Plain
  has no Job parent) ⇒ no fact for Plain.
- Q8 abstract job class + registrar ⇒ no fact (instantiate failure).
- Q9 record job (`record X(...) implements Job`) + registrar ⇒ no fact
  (no no-arg constructor).
- Q10 static-nested job class + registrar ⇒ emits, nested callee naming
  (the `$` convention, E17f precedent).
- Q11 local class job inside a method + registrar ⇒ no fact.
- Q12 multi-level: `X implements UserJobInterface`, `UserJobInterface
  extends org.quartz.Job` ⇒ no fact (own-declaration bound; residual).
- Q13 both arms: `extends QuartzJobBean implements Job` ⇒ exactly ONE
  fact, `executeInternal` (QuartzJobBean.execute is final — verified).
- Q14 arm B without own `executeInternal` (inherits from user base) ⇒ no
  fact for the subclass; the base declares it but has no registrar ⇒ no
  fact for the base either (residual pin).
- Q15 enum job (`enum X implements Job`) + registrar ⇒ no fact.

Registration gate:
- Q16 `newJob` in a @Bean-JobDetail method of a NON-component class ⇒ no
  fact.
- Q17 `newJob(X.class)` in a plain (non-@Bean) method of a component ⇒ no
  fact.
- Q18 @Bean method with non-JobDetail return type (e.g. String) containing
  `newJob(X.class)` ⇒ no fact.
- Q19 lookalike registrar: `import demo.JobBuilder;` user class with
  static `newJob` at an otherwise valid seam ⇒ no fact.
- Q20 on-demand import `import org.quartz.*;` receiver ⇒ no fact
  (on-demand never canonical — annotation-convention mirror).
- Q21 fully-qualified `org.quartz.JobBuilder.newJob(demo.MyJob.class)` ⇒
  emits.
- Q22 boundary probes on the call-site matcher: `newJobX(` (prefix
  overlap), `jobBuilder.newJob(` lowercase receiver, `newJob( X.class )`
  with whitespace (emits — legal Java), `newJob("x")` string argument ⇒
  no fact.
- Q23 cross-file resolution: registrar in `Config.java`, job in
  `MyJob.java` — same-package simple spelling AND import-qualified
  spelling variants ⇒ emits.
- Q24 cross-framework decline: the Q1 shape under a QUARKUS scan ⇒ no
  fact.
- Q25 two registrars for one job (two @Bean JobDetail methods) ⇒ exactly
  one fact, both spellings in symbols.

Ladder:
- Q26 Q1 shape without the `spring-quartz-job-registrations` family ⇒
  UNRESOLVED, fact retained (ABSTAINED).
- Q27 family observed, no quartz shapes in the source ⇒ no fact
  (vacuity).

Estimated 27 cells ⇒ floor 1193 → 1220 (adjusted to the actual count at
EVIDENCE; the count assertion is the gate).

## 5. TDD methodology

- RED_94Q: all Q-cells committed against unchanged production code.
  Expected red: positives Q1/Q3/Q10/Q13/Q21/Q23/Q25 (no quartz mechanism
  exists) and Q26 (no fact at all today, so the UNRESOLVED retention
  fails). Decline cells (Q2/Q4/Q5/...) pass as regression pins.
- GREEN_94Q: minimal change — the scanning class, scanner wrapper,
  emission wiring, floor raise.
- REFACTOR_94Q: only if PMD forces placement changes; behavior identical,
  documented in the commit message.
- EVIDENCE_94Q: `make adapter-test` (floor raised, zero failures) +
  `make java-lint` (zero findings, pinned Temurin 17.0.21.1) + mutation
  receipts, each executed red under exactly its own mutation:
  - m1 remove the entry gate (Job/QuartzJobBean parent check) ⇒ Q5/Q6/
    Q7/Q12 red.
  - m2 remove the registrar requirement ⇒ Q2/Q4 red.
  - m3 drop the @Bean-JobDetail seam (scan all methods) ⇒ Q17/Q18 red.
  - m4 drop canonical receiver resolution ⇒ Q19/Q20 red.
  - m5 drop the concrete-class shape gate ⇒ Q8/Q9/Q15 red.
  - m6 arm-selection swap (execute ↔ executeInternal) ⇒ Q1/Q3/Q13 red.
  - m7 remove the metadata-family gate (always POSSIBLE) ⇒ Q26 red.
  - m8 collapse the family onto `spring-listener-annotations` ⇒ Q26/Q27
    red (family separation, the r2a lesson).

## 6. Gates (after every item)

- `make adapter-test` — execution count must not decrease; floor raised
  by the Q-cell count.
- `make java-lint` — zero findings under the pinned Temurin 17.0.21.1.

## 7. Residuals (documented declines — safe direction)

- `JobBuilder.newJob().ofType(X.class)` chained binding arm (false
  decline; the no-arg + ofType spelling).
- `JobDetailFactoryBean.setJobClass(X.class)` at the same @Bean seam
  (false decline; equally bounded, not in the issue's named shape).
- `MethodInvokingJobDetailFactoryBean` registrar arm (string method-name
  and bean-name binding — item-3 shapelessness; the reason this arm is
  deferred with item 3).
- Inherited `execute`/`executeInternal` from user superclasses (Q12/Q14;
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

0.87 — all library facts artifact-verified (§0), all scanner primitives
exist with precedent callers, the emission surface is a small extension of
a proven pattern; residual risk is PMD placement pressure on
BoundedFrameworkModelEntrypointFacts and review-loop findings on the
registrar matcher boundaries.
