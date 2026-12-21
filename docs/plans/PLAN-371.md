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
    `productCreated` from the fixture's inbound edges) AND only when the
    factory reports a singleton product. `getBean` CREATES on a miss in
    the real container and counts in `GET_BEAN_CALLS` (a counter-only
    hazard probe in the mini); cells assert the harness never calls it
    (receipt: threads 4969623925/4969623937).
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
  2. Stubs + fixture sources, `--release 8`, into the scratch classes dir,
     with a FRESH EMPTY classpath and sourcepath (the same isolation as
     the harness-alone pass: javac's default classpath is
     `java.class.path`, so without an explicit empty dir the test
     classpath's real `javax.inject` could satisfy a reference the stub
     tree does not carry).
  Then boot in a private `URLClassLoader` whose parent is the PLATFORM
  class loader (never the test classloader: the test classpath carries
  the real `javax.inject` via maven-resolver, and Java's parent-first
  delegation would shadow the private javax stubs — the same isolation
  the full-tree compile enforces with its empty classpath/sourcepath),
  configure `MiniFactory` reflectively (mode dispatch; the
  `productCreated` derivation from the fixture's inbound dependency
  edges), install the context hook, reset the stub statics, and boot.
- Boot path: **S2+** (harnessSource set) invokes
  `SpringBindingMetadataCapture.runCapture(String[])` reflectively.
  **S1** (no harness yet) boots the stub directly, mirroring the harness's
  pre-boot/boot sequence: `new SpringApplication(demo.Application.class)`
  + `setWebApplicationType(NONE)` (records the setter value — S1 supplies
  the actor the harness will be in S2), then
  `SpringApplication.run(demo.Application, args)` with the SAME argument
  vector the harness will use — the machinery injects
  `--spring.main.web-application-type=none` as a DEFAULT arg (not a
  cell-level accident), so `headlessEffective` proves the run argument
  beats the modeled SERVLET property default. After the observables are
  read, the machinery CLOSES the booted context reflectively (the
  harness's close-after-capture duty is machinery-owned in S1 and becomes
  harness-owned in S2; the S1 leg stays as the permanent machinery
  smoke). The machinery reads stubs from
  `src/test/resources/capture/stubs` relative to surefire's working
  directory (= module basedir).
- `CaptureRun` carries the issue's exact five observables —
  `legacyBoots`, `headlessEffective`, `getBeanCalls`,
  `typeLookupInitialized`, `contextClosed` — plus machinery-internal
  `exitCode` and `outputFile`. S1 fill rules: `exitCode` is 0 on a
  completed direct boot (only harness mode fills it from `runCapture`);
  `outputFile` is the scratch path the harness will write (unused in S1
  beyond existence wiring).

### D4 — The smoke cell (`s1StubsCompileAndBootSmoke`)

One cell, discriminating legs:

1. Stub tree + fixture sources compile under the split-compile discipline
   (pass 2) in the scratch dir outside `target/`.
2. The harness-first pass ENFORCES the reflection-only rule mechanically:
   a test-written reflection-only probe source compiles ALONE under
   `--release 8` with the empty classpath/sourcepath, and a second
   probe that directly references a stub FQN FAILS that compile (the
   negative probe compiles into its OWN throwaway scratch dir, never the
   boot classes dir).
3. The mini container boots headlessly in the private classloader:
   `EFFECTIVE_WEB_APPLICATION_TYPE == NONE` (the machinery's default run
   argument beats the modeled SERVLET property default) with
   `LAST_SET_WEB_APPLICATION_TYPE == NONE` (the setter value the
   machinery recorded before boot), `legacyBoots == 1`, and
   `getBeanCalls == 0` / `typeLookupInitialized == false` after the boot
   (nothing probed the container yet). A SECOND boot WITHOUT the headless
   run argument pins the `bindToSpringApplication` modeling:
   `LAST_SET == NONE` but `EFFECTIVE == SERVLET` (the application
   property outranks the setter; receipt: #315 thread 4962696365) —
   `headlessEffective == false`.
4. Direct mini probes in the classloader close the S1-owned contracts:
   - `getBeanDefinition("unknown")` THROWS while
     `containsBeanDefinition("unknown")` is false (the guard contract).
   - A one-arg `getType(name)` flips `TYPE_LOOKUP_INITIALIZED`; the
     explicit `getType(name, false)` form does not (flags honored).
   - A `getBean(name)` call increments `GET_BEAN_CALLS` (the detected
     hazard is live), while `getCachedObjectForFactoryBean` on a miss
     returns null WITHOUT incrementing it (the non-creating cache read).
   - A third boot with `factoryLookupFails` produces a context whose
     `getBeanFactory()` throws; the machinery's post-boot close sets
     `ClosableFailingContext.CLOSED` — `contextClosed == true`.

Everything freshly compiled at runtime (stubs, fixture sources, probes)
uses `--release 8` syntax: no records, no text blocks, no var. The
machinery extracts each fixture source's package and first top-level
type by PARSING it (`JavacTask#parse`, round 3 — never regex), so
comment text and string-literal content can never masquerade as a
declaration, and the same parse drives the file naming; the smoke
fixture's probe shapes pin the parser against regex regressions, and
the S2 H-cells' boundary probes extend the shape matrix.

## TDD sequencing and gates

- **RED_371**: `CaptureLaneS1SmokeTest` + `CaptureLaneSupport` committed
  with the stub tree ABSENT — the cell fails (the stub copy/compile/boot
  cannot succeed). RED verified empirically by running the single test.
- **GREEN_371**: the 25 stub files land; the cell passes.
- **REFACTOR_371** only if the machinery grows past cohesive.
- **EVIDENCE_371**: `make adapter-test` (zero failures), `make java-lint`
  (zero findings) receipts in the PR body; RESOLUTION-371 if findings land.
  PR ≤ 2k LOC (issue budget ~1.9k: ~1.1k stubs + ~0.7k machinery + cell).
- Gates after every item (binding). Docs commits are ordinary commits.
- **Citation rule (binding, from the issue):** every modeled Spring
  surface in D2 carries a Javadoc citation of the real Spring 5.3.31
  behavior it models (class/method named); receipted divergences carry
  their #315 thread link. CodeRabbit re-finds uncited contracts.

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

- Round 3 (CodeRabbit resolution loop on the PR, 2026-12-21): two new
  findings on the f94bf620 head, both verified real and fixed in the
  loop batch. (A) string/comment-aware extraction: the round-1 regex
  stripper destroyed sources where a string-embedded comment marker
  shares a line with the type declaration. A first fix (a string/char
  state lexer) was then itself defeated by the bot's SHARPENED probes
  (`@SuppressWarnings("class Application")` matches inside the string;
  `@SuppressWarnings("/*") // */ class Example` — comment parsing that
  must respect string literals), so the extraction is now PARSER-based:
  `declaredTypeOf` parses the source with `JavacTask#parse` and reads
  the package + first top-level type from the AST — comment and string
  content can never masquerade as a declaration, and the same parse
  drives the file naming (a misread name fails the lane compile). The
  smoke cell pins the one-line `@SuppressWarnings("//")` declaration,
  the string-embedded `"class Application"` on an ApplicationConfig
  source, and the `"/*"`-beside-real-comment shape — all verified RED
  under the regex extraction and green under the parser. (B) the
  ordinary null-bean path no longer inserts the NullBean sentinel into
  the factory product cache (Spring 5.3.31 reserves it for
  FactoryBean-obtained objects); the sentinel stays in the singleton
  cache, and the smoke cell pins the reserved-cache miss, the
  class-name sentinel detection, and getType-null. Adversarial
  plan-review verdict: CONDITIONAL GO — blocker was a transient
  RED-demonstration state (lexer restored), sibling sweeps verified
  complete (the three extraction sites collapsed into the single
  parser; five factory-shaped productInstances insertions), the
  unterminated-string lexer residual retired with the lexer (the
  parser rejects such sources at parse), and the stale both-caches
  claim from the round-2 thread reply is corrected in the round-3
  reply.

- Round 1 (adversarial subagent pre-implementation, 2026-12-21): NO-GO on
  two Majors — `contextClosed` and `LAST_SET_WEB_APPLICATION_TYPE` had no
  S1 producer (both were harness behaviors). Incorporated: the machinery
  owns the pre-boot setter + post-boot close in S1 (D3/D3-boot), the
  smoke cell gains the factoryLookupFails boot and the no-headless-arg
  SERVLET boot (D4 legs 3-4). Minors incorporated: CaptureRun field list
  reconciled (five issue observables + machinery-internal exitCode/
  outputFile with S1 fill rules); the one-arg type-lookup side-effect and
  getBean/getCachedObjectForFactoryBean discrimination added to the D4
  probes; the headless run argument pinned as a machinery default; the
  negative probe compiles to its own scratch dir; boundary-regex
  provenance named; LOC cap + Spring 5.3.31 citation rule added to
  EVIDENCE. INFO notes (working-directory assumption, `--release 8`
  floor) folded into D3/D4. Verdict on the fixed plan: sound, high
  confidence.
