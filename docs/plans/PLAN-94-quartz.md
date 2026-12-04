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
  abstract X is a runtime instantiate failure), and, when nested, carries
  **static-member evidence** (explicit `static` modifier, record kind, or
  an immediately-enclosing interface — the `hasStaticMemberEvidence`
  treatment, round-2 finding 1: a non-static member class's only
  constructor takes the enclosing instance synthetically, so Quartz can
  never instantiate it; emitting would fabricate a root — Z30 pins the
  decline, Z30b the implicitly-static nested-in-interface positive).
- Arm A ("QuartzJob"): an interface parent spelling of T resolves
  canonically to `org.quartz.Job`. Entry method: the method named
  `execute` declared by T itself.
- Arm B ("QuartzJobBean"): T's superclass — the EXTENDS-CLAUSE arm of
  `addClassParents` (`superclass.get(0)`, TextLayer10; when `extends` is
  absent there is no arm-B candidate at all — `parentSpellings` element 0
  would be the first interface and must NOT be tested against
  QuartzJobBean, round-2 finding 8) — resolves canonically to
  `org.springframework.scheduling.quartz.QuartzJobBean`. Entry method: the
  method named `executeInternal` declared by T itself (QuartzJobBean's
  `execute` is final and dispatches to `executeInternal`).
- If both arms match (legal: `extends QuartzJobBean implements Job` is
  redundant but compiles), arm B wins — exactly one fact, `executeInternal`.
- The entry method must be declared by T's own declaration: the
  `MethodInfo`'s declaring type (`typeContaining(file,
  declarationStart(file, method.start()))`, the `registeredSpringBeanTypes`
  precedent) must equal T — with the nested-type DIALECT normalized
  (a cross-file class literal resolves to the dotted `demo.Outer.Inner`
  spelling while declaring types render `$`-joined; the resolved name is
  normalized to the `$` dialect before the equality check, the
  `JavacReflectionArguments.canonicalThroughIndex` precedent — round-2
  finding 5, pinned Z32). The match is by method name AND parameter
  shape (round-2 finding 4): exactly ONE parameter whose type resolves
  canonically to `org.quartz.JobExecutionContext` (explicit import or
  qualified spelling; on-demand declines, the Z16 mirror). A Job
  implementor must declare `execute(JobExecutionContext)` to compile, so
  this is a strict refinement, not an extra gate; an extra `execute(String)`
  or zero-arg overload is NOT a root (Z31) — Quartz dispatches only the
  `JobExecutionContext` overload, and the id digest would otherwise keep
  both as distinct facts. Constructor-shaped `MethodInfo`s are filtered by
  name, the `springProxyMethod` precedent. An `executeInternal`/`execute`
  inherited from a user superclass is NOT followed (documented residual,
  the house multi-level-inheritance residual).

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
- The call-site matcher regex shape (round-2 finding 11; the boundary
  cells have this as their target): searched on the offset-preserving
  literal/comment-masked source, the qualified arm is
  `(?<![\w$.])org\.quartz\.JobBuilder\s*\.\s*newJob\s*\(` and the simple
  arm is `(?<![\w$.])JobBuilder\s*\.\s*newJob\s*\(` — the left guard
  rejects word characters, dots, AND `$` (a legal Java identifier part —
  `My$JobBuilder.newJob(` and the user-package tail
  `xorg.quartz.JobBuilder.newJob(` both decline; round-3 finding 5) —
  and the simple arm additionally requires the file to carry the
  canonical explicit `import org.quartz.JobBuilder;`. Whitespace around
  the dot and before the paren is tolerated (legal Java — `JobBuilder
  . newJob ( X.class )` emits). The first-argument shape is
  `\(\s*([A-Za-z_][\w.$]*)\s*\.class\b` — a string, variable, or empty
  argument is not registration evidence.
- A `newJob` occurrence with no class-literal first argument (no-arg +
  `.ofType(...)`, `newJob(someVariable)`, string argument) is NOT
  registration evidence for any type (bounded shape; residuals).

**Emission** (POSSIBLE ceiling, registration-observed):
- Fact: `framework_entrypoint`, callee `T#execute` / `T#executeInternal`,
  mechanism `QuartzJob` / `QuartzJobBean`, kind `quartz_job`, rule
  `spring-quartz-job`, caller `Quartz scheduler (Spring SchedulerFactoryBean)`.
- TWO evidences (round-3 finding 7 — the registrar's file and the job's
  file are different files by construction in Z24/Z27/Z32, so one
  evidence cannot be anchored correctly on both), and the registrar side
  carries its own carrier across the scanning→emission boundary
  (round-4 finding 2): `QuartzJobRegistrationScanning` returns a
  quartz-specific record — `QuartzJobEntrypoint(FrameworkEntrypointMethod
  entry, List<RegistrarSite> registrarSites)` with
  `RegistrarSite(SourceFile file, int line, String spelling)` in
  `SourceMetadataScannerState` — because `FrameworkEntrypointMethod`
  holds exactly one file and the emission layer reads only
  `entrypoint.file()`/`entrypoint.method()`. Emission then emits: (1) ONE
  `registrar_call_site` (new kind) evidence PER REGISTRAR FILE —
  path/line of that file at its `newJob` occurrence(s), symbols = that
  file's exact `JobBuilder.newJob(X.class)` spellings — with the fact
  attributes (mechanism/kind/registrationMetadata/
  registrationMetadataObserved) riding on the FIRST registrar evidence;
  and (2) `job_entry_method` (new kind) — path/line anchored on the entry
  method declaration in the JOB's file, symbols = the entry member
  spelling (`T#execute` / `T#executeInternal`).
  `SemanticCallFacts.Fact.framework` already takes a list of evidences
  (the listener emission passes one; every current consumer iterates the
  list — verified by the round-4 reviewer).
- Certainty ladder: new metadata family `spring-quartz-job-registrations`
  (own family — the r2a E15 lesson: never gate on an unrelated family).
  Family observed ⇒ POSSIBLE; not observed ⇒ UNRESOLVED (fact retained,
  abstained — scan-incomplete visibility; the `registrar_call_site`
  evidence kind and symbols are kept, only certainty abstains, the
  existing UNRESOLVED message path). Never DEFINITE: bean
  conditions/@Profile and scheduler startup remain runtime container state.
- Attributes: `registrationMetadata` = family id; and
  `registrationMetadataObserved` TRACKS THE LADDER — `true` when the family
  is observed (POSSIBLE), `false` when not (UNRESOLVED). The tracking
  precedent is the ROUTE-fact behavior
  (`BoundedFrameworkModelRouteFacts` writes
  `Boolean.toString(registrationMetadataAvailable)`), not today's
  entrypoint behavior, which hardcodes `"false"` unconditionally and is
  what this change replaces (round-2 finding 9; zero-churn verified — no
  existing test asserts `registrationMetadataObserved` on an entrypoint
  fact). This is the first mechanism whose facts carry observed
  registration evidence; the annotation mechanisms keep
  `annotationMetadata` + `registrationMetadataObserved: false`.
- Spring Boot scan only. The framework guard sits in the scanning wrapper
  (`quartzJobEntrypoints(framework)` mirrors `messageListenerMethods`,
  which dispatches on framework at `FrameworkEntrypointScanning:140`), so
  the Z26 cross-framework cell declines at extraction and the emission
  layer stays framework-agnostic.
- Multiple registrars for one job ⇒ exactly ONE fact: merging is the
  scanning class's responsibility (one `QuartzJobEntrypoint` per job
  entry method, registrarSites = ALL `JobBuilder.newJob(X.class)`
  occurrences across registrars — `entrypointFactId` does not include
  symbols, and duplicate fact ids THROW (`SemanticCallFacts` rejects
  duplicate ids), so unmerged duplicates are a hard correctness failure,
  not a cosmetic one). Z27's two registrars may live in one or two
  files; either way one fact with one `registrar_call_site` evidence per
  registrar file results.
- Family declaration surface (round-2 finding 10, so the follow-up
  contract work is specified): a contract declares
  `spring-quartz-job-registrations` like the existing families — a
  metadata declaration with that id and kind `source_annotations`,
  attesting that the contract's source annotation metadata (rooted at
  `src/main/java`) covers the Quartz registrar call sites. The loader
  accepts arbitrary ids (no whitelist), so no loader change is needed;
  until a contract declares it, production quartz facts stay UNRESOLVED.

## 3. Files touched

- `src/main/java/com/projectlightpath/analysis/java/
  QuartzJobRegistrationScanning.java` (new; keeps
  FrameworkEntrypointScanning under the PMD GodClass ceiling) — entry-gate
  and registrar-shape extraction, returning a list of
  `FrameworkEntrypointMethod` (kind `quartz_job`) built from the job's own
  file/method plus the registrar occurrence symbols — the wrapper returns
  `List<QuartzJobEntrypoint>` (the registrar-site carrier, round-4
  finding 2; `SourceMetadataScannerState.java` gains the
  `QuartzJobEntrypoint` and `RegistrarSite` records, listed below). The
  static-member-evidence predicate is RE-EXPRESSED here as a
  package-private helper (the `hasStaticMemberEvidence` treatment —
  static modifier, record kind, immediately-enclosing interface — is
  private to FrameworkEntrypointScanning with a TypeInfo signature;
  duplicating the three-arm check is behavior-identical and keeps
  FrameworkEntrypointScanning untouched, round-3 finding 10. The record
  arm is unreachable under the class-only entry gate and is kept for
  parity with the Arc shape helper).
- `SourceMetadataScannerState.java` — the two new records
  `QuartzJobEntrypoint` / `RegistrarSite` (registrar-site carrier).
- `SourceMetadataScanner.java` — one delegating wrapper
  `quartzJobEntrypoints(framework)` (mirror of `messageListenerMethods`).
- `BoundedFrameworkModelEntrypointFacts.java` — `quartzFacts` emission
  wired into `entrypointFacts` for SPRING_BOOT. The quartz path builds
  its facts through `SemanticCallFacts.Fact.framework` DIRECTLY with its
  own evidence list (N `registrar_call_site` evidences with per-file
  lines plus one `job_entry_method` evidence — the shared
  `entrypointFact`/`EntrypointEmission` builder hardcodes exactly one
  evidence from `entrypoint.file()`/`method().line()` and cannot express
  that, round-5 finding 4), reusing `entrypointFactId` (and the
  `slug`/`digest` primitives); the quartz attribute map
  (`registrationMetadata` + ladder-tracked `registrationMetadataObserved`)
  is built NEW — the inline annotation-semantics map in `entrypointFact`
  (annotationMetadata + registrationMetadataObserved:"false") is not
  reusable (round-6 finding 3); the `EntrypointEmission` record and the
  annotation-mechanism paths are unchanged. If PMD forces extraction,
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
existing cells. Assertion standard (round-3 finding 4): every EMITTING
cell asserts the full fact shape — callee, mechanism, kind, rule, caller,
certainty POSSIBLE, and registrationMetadataObserved=true — never
presence-only; every decline cell asserts the absence of any
`quartz_job`-kind fact (not just of one id).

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
- Z5 lookalike Job: user-defined `demo.Job` interface that itself
  declares `void execute(org.quartz.JobExecutionContext)` (qualified —
  the fixture compiles without quartz imports; the subclass overrides
  it), `implements Job` + registrar ⇒ no fact. Fixture pin (round-4
  finding 3): the lookalike interface carries the canonically-shaped
  entry method so the cell isolates the parent gate — under m1/m9 the
  subclass emits and the cell reddens.
- Z6 lookalike QuartzJobBean: user `demo.QuartzJobBean` ABSTRACT
  superclass declaring `abstract void executeInternal(
  org.quartz.JobExecutionContext)` (compilation then forces the subclass
  to override it — the fixture pins an own, correctly-shaped entry
  method, round-4 finding 3) + registrar ⇒ no fact.
- Z7 registrar targets a non-job type (`newJob(Plain.class)` where Plain
  is a concrete class declaring an OWN canonically-shaped
  `execute(org.quartz.JobExecutionContext)` but NO Job parent —
  round-4 finding 3 pin, so m1 reddens this cell) ⇒ no fact for Plain.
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
- Z16 job-side on-demand import (TWO fixtures, one @Test method —
  round-3 finding 6; fixture pins from round-4 finding 3): (a)
  `import org.quartz.*;` + `implements Job` + registrar, with
  `JobExecutionContext` EXPLICITLY imported so only the parent is
  on-demand (the cell isolates the parent gate; m9's Z16 claim depends
  on it) ⇒ no fact (on-demand never canonical for a library type —
  mirror of the annotation convention); (b) MIXED: explicit
  `import org.quartz.Job;` (parent canonical) with the
  `JobExecutionContext` parameter type available only through
  `import org.quartz.*;` ⇒ no fact (the parameter-shape gate declines —
  its own open cell, now closed).
- Z30 non-static member class job (`public class Outer { public class
  InnerJob implements Job ... }`) + registrar ⇒ no fact (the synthetic
  enclosing-instance constructor makes Quartz instantiation impossible —
  round-2 finding 1, the fabrication guard).
- Z30b implicitly-static nested job (a job class nested directly in an
  interface) + registrar ⇒ emits (implicit static-member evidence,
  the E31 precedent).
- Z31 extra overload: a job declaring BOTH
  `execute(JobExecutionContext)` and `execute(String)` + registrar ⇒
  exactly ONE fact, for the `JobExecutionContext` overload only
  (parameter-shape match, round-2 finding 4).
- Z32 cross-file nested job (THREE fixtures, one @Test method —
  round-6 finding 4 adds the multi-level depth probe): (a) static-nested
  `Outer.Inner` job in another file, registered as `Outer.Inner.class` ⇒
  emits; (b) the `import demo.Outer.Inner` spelling variant ⇒ emits;
  (c) MULTI-LEVEL: `Outer.Middle.Inner.class` (two levels) ⇒ emits with
  callee `demo.Outer$Middle$Inner#execute` (the dialect normalization is
  name arithmetic and is probed at depth > 1, the E17f precedent).
- Z33 arm-B interface shape: `class T implements demo.QuartzJobBean`
  (user INTERFACE, no extends clause) + registrar ⇒ no fact (the
  extends-clause arm has no candidate; round-2 finding 8).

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
- Z19d @Bean return type on-demand: `import org.quartz.*;` (no explicit
  JobDetail import, no qualified spelling) + otherwise-valid seam +
  arm-A job ⇒ no fact (the third canonical-resolution surface pinned —
  round-5 finding 5 closes the matrix's own declared dimension).
  Isolation pin (round-6 finding 1): the fixture keeps the receiver
  canonical — fully-qualified `org.quartz.JobBuilder.newJob(...)` or an
  explicit `import org.quartz.JobBuilder;` — so the return type is the
  ONLY on-demand surface; under m3 the cell reddens.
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
- Z23c receiver-boundary probes (round-2 finding 11 + round-3 finding 5;
  one @Test method, six fixtures): user-qualified receiver
  `demo.JobBuilder.newJob(X.class)` with NO import ⇒ no fact;
  suffix-overlap receiver `MyJobBuilder.newJob(X.class)` with canonical
  JobBuilder import ⇒ no fact; `$`-overlap receiver
  `My$JobBuilder.newJob(X.class)` with canonical import ⇒ no fact;
  user-package qualified receiver `xorg.quartz.JobBuilder.newJob(
  X.class)` ⇒ no fact; whitespace receiver `JobBuilder . newJob (
  X.class )` with canonical import ⇒ emits; `JobBuilder .newJob("x")`
  string argument ⇒ no fact.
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
- Z28 Z1 shape with `spring-listener-annotations` OBSERVED and the
  quartz family ABSENT ⇒ UNRESOLVED, fact retained (ABSTAINED),
  registrationMetadataObserved=false (the observed-unrelated-family pin,
  the E15/r2a precedent — round-6 finding 2; an unrelated observed
  family must not promote the quartz fact, and this is what makes m8's
  Z28-red receipt hold).
- Z29 family observed, no quartz shapes in the source ⇒ no fact
  (vacuity).

41 cells — Z1 through Z33, of which Z1b/Z3b/Z19b/Z19c/Z19d/Z23b/Z23c/
Z30b are lettered variants (33 numbered + 8 lettered), each ONE @Test
method (Z23's four probes and Z23c's SIX fixtures share one method
each; Z16's two fixtures share one method) ⇒ floor 1193 → 1234
(adjusted to the actual count at EVIDENCE; the count assertion is the
gate).

## 5. TDD methodology

- RED_94Q: all Z-cells committed against unchanged production code.
  Expected red: every emitting cell — Z1/Z1b/Z3/Z3b/Z10/Z13/Z19b/Z22/
  Z23(whitespace variant)/Z23b/Z24/Z25/Z27/Z30b/Z31/Z32/Z23c(whitespace
  fixture), 17 cells (no quartz mechanism exists; Z23b and Z31 assert a
  present fact, so they are emitting cells too — round-4 finding 1) — and
  Z28 (no fact at all today, so the UNRESOLVED retention fails; RED total
  18). Decline cells (Z2/Z4/Z5/...) pass as regression pins.
- GREEN_94Q: minimal change — the scanning class, scanner wrapper,
  emission wiring, floor raise.
- REFACTOR_94Q: only if PMD forces placement changes; behavior identical,
  documented in the commit message.
- EVIDENCE_94Q: `make adapter-test` (floor raised, zero failures) +
  `make java-lint` (zero findings, pinned Temurin 17.0.21.1) +
  `make adapter-coverage` (85.0 floor re-verified, round-4 finding 6) +
  mutation receipts, each executed red under exactly its own mutation, with the
  mutation boundary stated precisely:
  - m1 remove the entry gate (the Job/QuartzJobBean parent check,
    everything else unchanged) ⇒ Z5/Z6/Z7/Z12/Z16 red, and Z33 red (its
    fixture is a concrete class with an own correctly-shaped
    `executeInternal` plus a registrar — with the parent check gone it
    emits; round-3 finding 2).
  - m2 remove the registrar requirement (entry gate alone emits) ⇒ Z2/Z4
    red AND every registrar-gate decline cell whose fixture carries a
    canonical job type: Z14 (base), Z17, Z18, Z19, Z19c, Z19d, Z20, Z21,
    Z23's no-fact probes, Z23b (OtherJob also emits), Z23c's no-fact
    fixtures (round-3 finding 1 — the same blast-set defect class round
    2 corrected on m8).
  - m3 remove ONLY the @Bean + JobDetail-return requirement (the
    springComponent check on the declaring type and the method-body
    containment STAY) ⇒ Z18/Z19/Z19c/Z19d red, and Z23b red (the decoy
    sits in a plain method of the same component, which then qualifies;
    round-3 finding 3); Z17 stays green (the component check still
    declines it).
  - m4 drop canonical receiver IMPORT resolution only (the regex
    receiver shape, including the `(?<![\w$.])` left guard, stays
    untouched — round-5 finding 3 narrows the boundary) ⇒ Z20/Z21 red;
    Z23/Z23c stay green (their receiver probes decline at the regex
    guard, not at import resolution).
  - m9 drop canonical JOB-PARENT resolution (name-only parent match) ⇒
    Z5/Z16 red (and Z6 — one receipt, its own cells).
  - m5 drop the kind and abstract filters (the local and
    static-member-evidence filters STAY — round-3 finding 9) ⇒ Z8/Z9/Z15
    red.
  - m6 arm-selection swap (execute ↔ executeInternal) ⇒ EVERY emitting
    cell red (all 17 — an arm-A fixture declares only `execute`, so the
    swapped lookup finds nothing, and an arm-B fixture cannot declare
    `execute` at all since QuartzJobBean's is final; same blast-set
    completeness class as m2/m8, round-5 finding 1).
  - m7 remove the metadata-family gate (always POSSIBLE) ⇒ Z28 red.
  - m8 collapse the family id onto `spring-listener-annotations` ⇒
    Z28 red AND every emitting cell red (Z1/Z1b/Z3/Z3b/Z10/Z13/Z19b/Z22/
    Z23(whitespace)/Z23b/Z24/Z25/Z27/Z30b/Z31/Z32/Z23c(whitespace
    fixture) — every emitting cell asserts certainty POSSIBLE and
    registrationMetadataObserved=true, not presence-only (round-3
    finding 4; Z23b/Z31 added by round-4 finding 1); their fixtures
    declare only the quartz family, so the collapsed gate sees the
    listener family unobserved and every fact abstains to UNRESOLVED;
    the r2a lesson restated with the true blast set, round-2 finding 2).
    Z29 stays green (shapes drive emission, the family gates certainty).
  - m10 drop the local-class filter ⇒ Z11 red (round-2 finding 6).
  - m11 accept inherited entry methods (drop the declaring-type
    equality) ⇒ Z14 red.
  - m12 search the whole file instead of the @Bean method body ⇒ Z23b
    red.
  - m13 drop the parameter-shape check (name-only match) ⇒ Z31 red and
    Z16 red (Z16b's sole decline reason IS the parameter gate — parent
    explicitly canonical, registrar present; round-5 finding 2).

## 6. Gates (after every item)

- `make adapter-test` — execution count must not decrease; floor raised
  by the Z-cell count.
- `make java-lint` — zero findings under the pinned Temurin 17.0.21.1.
- `make adapter-coverage` at EVIDENCE (round-4 finding 6): the new
  production code (QuartzJobRegistrationScanning, the state records,
  the emission arm) enters the measured denominator, and the Z-cells
  exercise it directly; the 85.0 floor in config/coverage-floor.json
  must still hold (re-verified, raised only if the measured baseline
  climbs).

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
- A concrete job class whose only constructor takes arguments (no no-arg
  constructor) still emits — Quartz would fail at runtime with
  InstantiateException, but constructor-arity scanning is out of the
  bounded shape; recorded as an OVER-approximation per the
  weakness-disposition rule, not a safe decline (round-2 finding 7).
- JLS 6.5 variable shadowing of the receiver: a local/field/parameter
  named `JobBuilder` whose type exposes a static `newJob` legally
  shadows the type alongside an (unused) canonical
  `import org.quartz.JobBuilder;` — the matcher then emits for a call
  that dispatches to the user variable's type. Constraint bounding the
  fabrication (round-4 finding 4, weakness-disposition record): the
  variable's type must itself expose a matching static `newJob`, and
  the enclosing seam must otherwise qualify, so the shape requires a
  deliberate same-name collision. Scope analysis (JLS 6.5 variable vs
  type disambiguation at the occurrence) is out of the bounded shape;
  recorded over-approximation, not fixed.
- Trigger wiring (`CronTriggerFactoryBean` etc.) — a JobDetail without a
  live trigger is still a registered bean; Boot's
  SchedulerFactoryBeanCustomizer path and conditional beans
  (@Profile/@ConditionalOnProperty) remain runtime state, stated in the
  limitation string.
- No bounded contract declares `spring-quartz-job-registrations` today;
  production quartz facts are UNRESOLVED until a contract does (the
  ladder's contract-level visibility rule).

## 8. Confidence

0.90 — all library facts artifact-verified (§0), all scanner primitives
exist with precedent callers (verified against the code by the round-2
through round-6 reviewers), the emission surface is a small extension of
a proven pattern, and six adversarial review rounds (10 + 11 + 10 + 6 +
5 + 4 findings, 1 MAJOR each in rounds 1-5, none in round 6) are fully
addressed above. Residual risk is PMD
placement pressure on BoundedFrameworkModelEntrypointFacts and
implementation-review findings on the registrar matcher boundaries.

## 9. Review record

- Round 6 (full adversarial plan review, fresh subagent): 4 findings
  (2 MINOR, 2 NIT), all addressed — Z19d receiver-canonical isolation
  pin (m3 receipt), Z28 observed-unrelated-family pin (m8 receipt,
  E15/r2a precedent), §3 attribute-map wording corrected (quartz map
  built new), Z32 multi-level depth probe added (third fixture, same
  @Test method, floor unchanged). Everything else verified clean: the
  registration model's fabrication safety, Fact.framework reuse,
  41-cell enumeration, all blast sets recomputed, §2–§9 consistency.
- Round 5 (full adversarial plan review, fresh subagent): 5 findings
  (1 MAJOR, 4 MINOR), all addressed in this revision — (1) MAJOR m6
  blast set restated (all 17 emitting cells); (2) m13 gains Z16;
  (3) m4 boundary narrowed to import-resolution-only; (4) §3 emission
  corrected (quartzFacts builds facts through Fact.framework directly
  with its own evidence list; EntrypointEmission unchanged); (5) Z19d
  on-demand seam-return cell closes the declared matrix dimension
  (41 cells, floor 1234; m2/m3 gain Z19d). The reviewer verified the §2
  registration model clean of fabrication risk and every load-bearing
  code claim probed (wrapper fit, carrier representability, Evidence
  line, duplicate-id throw, brace anchor, extends-arm selection, floor
  arithmetic, RED/m8 set identity, fixture pins).
- Round 4 (full adversarial plan review, fresh subagent): 6 findings
  (1 MAJOR, 3 MINOR, 2 NIT), all addressed in this revision — (1) MAJOR
  Z23b/Z31 added to RED_94Q and m8 (both are emitting cells; 17
  emitting, RED total 18); (2) registrar-site carrier specified
  (`QuartzJobEntrypoint`/`RegistrarSite` records; one
  `registrar_call_site` evidence per registrar file; Z27 unpinned from
  one file); (3) lookalike-fixture shape pins (Z5/Z6/Z7/Z16a) so
  m1/m9 blast sets are actually killable; (4) JLS 6.5 receiver-shadowing
  over-approximation recorded; (5) cell-count sentence corrected (six
  Z23c fixtures; 33 numbered + 7 lettered = 40); (6) adapter-coverage
  added to EVIDENCE. The reviewer verified clean: two-evidence
  representability (all consumers iterate), fixed-width lookbehind
  support, Z16 mixed-fixture legality, floor arithmetic and
  SurefireTestCounter semantics, m2/m3/m5/m12/m13 blast sets, and the
  decline-cell assertion standard's implementability.
- Round 3 (full adversarial plan review, fresh subagent): 10 findings
  (1 MAJOR, 6 MINOR, 3 NIT), all addressed in this revision — (1) MAJOR
  m2 blast set restated (every job-carrying decline cell); (2) Z33 added
  to m1; (3) Z23b added to m3; (4) per-cell assertion standard stated
  (emitting cells assert certainty, not presence-only), RED list and m8
  extended with Z19b/Z23/Z23c; (5) `(?<![\w$.])` left guard on both
  receiver arms + two new Z23c fixtures (`My$JobBuilder`, `xorg.quartz`);
  (6) Z16 mixed on-demand parameter cell; (7) two-evidence emission
  (`registrar_call_site` on the registrar file + `job_entry_method` on
  the job file); (8) m12 parenthetical struck; (9) m5 boundary
  restated (kind+abstract only); (10) static-member-evidence predicate
  re-expression sanctioned in §3. The reviewer verified the round-2
  amendment claims hold (parameter parsing, masking, dialect mismatch,
  addClassParents arm order, duplicate-id throw) and stated the plan is
  ready after these fixes.
- Round 2 (full adversarial plan review, fresh subagent): 11 findings
  (1 MAJOR, 7 MINOR, 3 NIT), all addressed in this revision — (1) MAJOR
  non-static nested job fabrication: static-member-evidence gate + Z30/
  Z30b; (2) m8 blast set corrected (all positives + Z28); (3) floor
  recomputed 34→40 cells with the round-2 additions, 1233; (4)
  parameter-shape entry-method match + Z31; (5) cross-file nested
  dialect normalization + Z32; (6) m10/m11/m12 receipts for Z11/Z14/
  Z23b; (7) no-arg-constructor over-approximation residual; (8) arm-B
  extends-clause primitive named + Z33; (9) route-fact tracking
  precedent cited; (10) family declaration surface specified; (11)
  receiver-boundary regex shape stated + Z23c. The reviewer also
  verified load-bearing claims hold: MethodInfo.end() opens the body,
  on-demand imports never resolve library types, lite-mode @Bean mirror,
  Z25 writability, zero-churn on attribute keys, duplicate-id THROW.
- Round 1 (full adversarial plan review): 10 findings — Z-prefix rename
  (Quarkus Q-cells collide), body-containment primitive pinned + Z23b
  co-location cell, m3/m8 receipt boundaries corrected, job-side/
  seam-side canonical-resolution cells added (Z1b/Z16/Z19b/Z19c),
  static-import and on-demand-return residuals, attribute
  ladder-tracking, framework guard location pinned, own-declaration
  method-match pinned, multi-registrar merge responsibility pinned, floor
  recomputed. All addressed in that revision.
