# PLAN-371 — S1 capture rebuild: container surface + lane machinery

Issue: project-lightpath/java-analysis-adapter#371 (sub-issue of #308, the #269 split).
Branch: `rebuild-308-s1` off `origin/main` @ `b86ff653`. FRESH REBUILD — the
closed PR #315 tree (`split-258-capture-harness`) is the receipt corpus only;
its SEMANTICS and receipts are harvested, not its code.

## Scope (from the issue, binding)

**In:** the 25-file behavioral stub tree under
`src/test/resources/capture/stubs/`; the lane machinery (Fixture builder with
its ~20 registration modes, split-compile machinery, private-classloader
boot, `CaptureRun` observables); ONE compile-smoke cell
(`s1StubsCompileAndBootSmoke`).
**Out:** the capture harness (S2) and every H-lane behavior cell (S2–S6).

## Settled decisions

### D1 — File layout

- `src/test/resources/capture/stubs/**` — 25 stub files (below). Resource
  tree, not a Maven source root: PMD never analyzes them and they stay out of
  the JaCoCo denominator; the machinery reads them from the SOURCE tree
  (`src/test/resources/capture/stubs`), never the copied
  `target/test-classes` tree (AGENTS #231 stale-fixture lesson).
- `src/test/java/com/projectlightpath/analysis/java/CaptureLaneSupport.java`
  — package-private lane machinery: the `Fixture` builder, `compileAndBoot`,
  the `CaptureRun` record. S2–S6 PRs extend it additively (new modes,
  observables, the harness-compile pass) per the ownership contract; S1
  semantics they must not modify live here with receipt links.
- `src/test/java/com/projectlightpath/analysis/java/CaptureLaneS1SmokeTest.java`
  — the ONE S1 cell. S2–S6 cells land in their own test classes on top of
  the support class (no 4.5k-line single-file collision).

### D2 — The stub tree (25 files; Spring 5.3.31 contract model)

Mini container (`minicontainer/`):

- `MiniFactory` — models `ConfigurableListableBeanFactory` (Spring 5.3.31):
  - `getBeanDefinition(String)` THROWS for unknown names, never null
    (receipt: PR #315 thread family routing
    `h25DefinitionLessSingletonTargetAbstains`); the
    `containsBeanDefinition` guard is what makes definition-less singletons
    abstain.
  - One-arg `getType(String)` / `getBeanNamesForType(Class)` delegate to the
    explicit forms with init allowed and set the static
    `TYPE_LOOKUP_INITIALIZED` side-effect flag; the explicit forms honor
    their flags (receipt: PR #315 round-5 strengthening).
  - `getMergedBeanDefinition`/`getMergedBeanDefinitionFor` model Spring's
    merge: parent property values, inherited factory methods, and
    `isAbstract()`, `getInstanceSupplier()`,
    `hasConstructorArgumentValues()`, property names all survive the merge
    copy (receipt: #315 threads 4969623911-family, sweep-close).
  - The product cache is SEPARATE from factory instantiation:
    `getCachedObjectForFactoryBean(String)` (Spring 5.3.31
    `FactoryBeanRegistrySupport#getCachedObjectForFactoryBean`, the
    protected NON-CREATING cache read) returns null on a miss; the product
    is cached only under real creation (eager `SmartFactoryBean` at
    refresh, or a dereference edge — the machinery derives
    `productCreated` from the fixture's inbound edges). `getBean` CREATES
    on a miss and counts in `GET_BEAN_CALLS`; cells assert the harness
    never calls it (receipt: threads 4969623925/4969623937).
  - `getSingleton` never instantiates; a factory-shaped bean's singleton is
    the FACTORY instance cached under the plain name.
  - Registration knobs, one per Fixture mode (D3): `addBean` (+ autowire-
    candidate overload), `addProxiedBean`, `addProducerBean`,
    `addStaticProducerBean`, `addDefinitionLessSingleton`,
    `addFactoryBean` (+ `productCreated`), `addFactoryBeanReturningNull`
    (+ `productCreated`), `addSupplierBean`, `addSupplierFactoryBean`
    (+ `productCreated`), `addFactoryBeanProducer` (+ `productCreated`),
    `addLazyFactoryBean`, `addNullBean`, `addConfiguredCtorArgBean`,
    `addExplicitPropertyBean`, `addParentPropertyBean`,
    `addParentFactoryMethod`, `addSecondLazyDefinition`,
    `addNotInstantiated`, `addAbstractTemplate`.
- `MiniBeanDefinition` — `getBeanClassName`, `getFactoryBeanName`,
  `getFactoryMethodName`, `isSingleton`, `isPrimary`,
  `isAutowireCandidate` (Spring's autowire-candidate filter), `isLazyInit`,
  `isAbstract` (Spring 5.3.31 `BeanDefinition#isAbstract` — template-ness
  lives on the DEFINITION), `getInstanceSupplier()`
  (`AbstractBeanDefinition#getInstanceSupplier`), 
  `hasConstructorArgumentValues()` (`BeanDefinition`), `getPropertyValues()`
  → a minimal `contains(propertyName)` surface.
- `MiniContext` — exposes `getBeanFactory()`.
- `ClosableFailingContext` — `getBeanFactory()` throws, `close()` sets a
  static CLOSED flag (per-run: loaded in the fixture's private
  classloader).

Spring/javax/jakarta stubs (RUNTIME retention where reflective):

- `org.springframework.beans.factory.FactoryBean` (`getObject`,
  `getObjectType`, `isSingleton`), `SmartFactoryBean` (extends, 
  `isEagerInit` — only eager SmartFactoryBean products are created at
  refresh), `ObjectFactory`, and the PACKAGE-PRIVATE `NullBean` sentinel at
  Spring's exact FQN (a FactoryBean whose `getObject()` returns null caches
  a NullBean while type lookup keeps the advertised type; detected by class
  name only — the real class exposes no public surface).
- `org.springframework.beans.factory.annotation.Autowired` (`required`
  flag), `Qualifier` (`value`), `Value` (`value`).
- `org.springframework.context.annotation.Bean`, `Configuration`, `Lazy`
  (`value`).
- `org.springframework.data.repository.Repository` (marker interface).
- `javax.inject` / `jakarta.inject`: `Provider`, `Named`, `Qualifier`;
  `jakarta.annotation.Resource`.

Boot stubs:

- `org.springframework.boot.WebApplicationType` (NONE/SERVLET/REACTIVE).
- `org.springframework.boot.SpringApplication` — records
  `LAST_SET_WEB_APPLICATION_TYPE` (the setter value) AND models
  `bindToSpringApplication`: the EFFECTIVE type starts as SERVLET (an
  application property outranks the setter); only the command-line run
  argument `--spring.main.web-application-type=none` restores NONE
  (receipt: #315 thread 4962696365). Static `run(Class, String[])` counts
  `STATIC_RUN_COUNT` (legacy boots); instance `run(String[])` honors
  `CaptureControl.INSTANCE_RUN_FAILURE`.
- `org.springframework.boot.CaptureControl` — `CONTEXT` hook and
  `INSTANCE_RUN_FAILURE`.

### D3 — Lane machinery (`CaptureLaneSupport`)

- `Fixture` builder: sources, appPackages, excludeStub (relative path),
  contextNull, factoryLookupFails, instanceRunFailsWithClassNotFound,
  outputOverride, extraArgs, harnessSource (D4), and the registration
  modes: `bean`, `producer`, `staticProducer`, `proxied`, `definitionLess`,
  `factoryBean`, `factoryBeanNullProduct`, `factoryBeanProductNotCached`,
  `configuredCtorArgBean`, `parentFactoryMethod`, `secondLazyDefinition`,
  `abstractTemplate`, `nullBean`, `parentPropertyBean`,
  `explicitPropertyBean`, `supplierBean`, `supplierFactoryBean`,
  `factoryBeanProducer`, `lazyFactoryBean`, `nonAutowireCandidate`,
  `prototype`, `notInstantiated` (~22 modes; S2–S6 may add, motivator
  linked in their PR bodies).
- `compileAndBoot(Fixture)`: copy the stub tree (minus per-cell exclusions)
  into a scratch dir under `java.io.tmpdir` OUTSIDE `target/` (JaCoCo
  denominator untouched); write the fixture's app sources (path derived
  from the package decl; a trivial `demo.Application` is added when absent);
  compile in passes:
  1. **Harness-first split-compile** (when `harnessSource` is set):
     the harness ALONE with `--release 8`, a FRESH EMPTY classpath dir
     (OpenJDK 17 treats an empty-string `-classpath` as the working
     directory) and the same empty `-sourcepath` — a direct harness
     reference to any stub fails this compile. S1's smoke cell proves the
     discipline with test-written probe sources (D4).
  2. Stubs + fixture sources, `--release 8`, into the scratch classes dir.
  Then boot in a private `URLClassLoader` (parent = the test classloader),
  configure `MiniFactory` reflectively (mode dispatch; the
  `productCreated` derivation from the fixture's inbound dependency
  edges), install the context hook, reset the stub statics, and boot.
- Boot path: **S2+** (harnessSource set) invokes
  `SpringBindingMetadataCapture.runCapture(String[])` reflectively.
  **S1** (no harness yet) boots the stub
  `SpringApplication.run(demo.Application, args)` directly with the same
  argument vector — exercising exactly the stub surface the harness will.
  The S1 leg stays as the machinery smoke; S2 does not modify it.
- `CaptureRun` observables (the issue's exact five): `exitCode` /
  `bootOk`, `outputFile`, `legacyBoots`, `headlessEffective`,
  `getBeanCalls`, `typeLookupInitialized`, `contextClosed`.

### D4 — The smoke cell (`s1StubsCompileAndBootSmoke`)

One cell, discriminating legs:

1. Stub tree + fixture sources compile under the split-compile discipline
   (pass 2) in the scratch dir outside `target/`.
2. The harness-first pass ENFORCES the reflection-only rule mechanically:
   a test-written reflection-only probe source compiles ALONE under
   `--release 8` with the empty classpath/sourcepath, and a second
   probe that directly references a stub FQN FAILS that compile.
3. The mini container boots headlessly in the private classloader:
   `EFFECTIVE_WEB_APPLICATION_TYPE == NONE` (the run argument beats the
   modeled SERVLET default), `legacyBoots == 1`,
   `LAST_SET_WEB_APPLICATION_TYPE` records the setter value,
   `typeLookupInitialized`/`getBeanCalls` observables read (zero for the
   smoke boot), `contextClosed` observable wired.
4. The `getBeanDefinition` throw contract: an unknown-name lookup throws
   (probing the mini directly in the classloader), while
   `containsBeanDefinition` guards it.

## TDD sequencing and gates

- **RED_371**: `CaptureLaneS1SmokeTest` + `CaptureLaneSupport` committed
  with the stub tree ABSENT — the cell fails (the stub copy/compile/boot
  cannot succeed). RED verified empirically by running the single test.
- **GREEN_371**: the 25 stub files land; the cell passes.
- **REFACTOR_371** only if the machinery grows past cohesive.
- **EVIDENCE_371**: `make adapter-test` (zero failures), `make java-lint`
  (zero findings) receipts in the PR body; RESOLUTION-371 if findings land.
- Gates after every item (binding). Docs commits are ordinary commits.

## Ownership pins (for S2–S6)

S1 OWNS `src/test/resources/capture/stubs/**` semantics and the
`CaptureLaneSupport` machinery. S2–S6 may ADD modes/observables/knobs with
the motivating #315 thread linked; any SEMANTICS change is an S1 follow-up
with a receipt. Receipted divergences from real Spring carry the #315
thread link in the Javadoc (e.g. `getBeanNamesForType` matching the plain
name where Spring records `&name`).

## Out of scope

The capture harness, all H-lane behavior cells, adapter production changes,
pom changes (none needed — resource stubs and test sources only).

## Confidence

Plan written from the #371 issue body (binding contracts), PLAN-258/269
history, and the #315 receipt tree's semantics; adversarial plan-review
round recorded below.

## Review record

- Round 1 (adversarial subagent pre-implementation): recorded here when run.
