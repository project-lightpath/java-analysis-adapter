package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * The capture-harness test lane machinery (issue #371, S1): compiles the
 * behavioral stub tree under {@code src/test/resources/capture/stubs/}
 * together with fixture-declared application sources into a scratch
 * directory under the caller's temp root — OUTSIDE {@code target/}, so
 * the JaCoCo bundle denominator is unaffected — loads them in a private
 * {@link URLClassLoader}, boots the stub Spring surface headlessly, and
 * exposes the {@link CaptureRun} observables plus the live loader for
 * direct mini-container probes.
 *
 * <p>Ownership (issue #371): S1 owns the stub tree semantics and this
 * machinery. S2–S6 PRs may ADD registration modes, observables, and mini
 * knobs their cells need (additive only, motivating #315 thread linked in
 * the PR body); S1 semantics must not change without a receipt.
 *
 * <p>S1 boot mode: the capture harness itself is S2 scope, so with no
 * {@link Fixture#harnessSource(Path)} the machinery boots the stub
 * surface directly, mirroring the harness's sequence — a programmatic
 * {@code setWebApplicationType(NONE)} before the boot (the setter value
 * the harness will record in S2), the default headless run argument, and
 * a reflective close of the booted context after the observables are
 * read. S2's harness mode replaces the boot caller, not these S1 legs.
 */
final class CaptureLaneSupport {

  /** The stub tree is read from the SOURCE tree (surefire's working
   *  directory is the module basedir), never the copied
   *  target/test-classes tree (AGENTS #231 stale-fixture lesson). */
  private static final Path STUB_ROOT = Path.of("src/test/resources/capture/stubs");

  /** The recall pass's helper dedup (one spelling, one edit — the two
   *  lanes' private copies had diverged: AssemblyLaneTest counted
   *  matches inline while FactoryProductLaneTest built a list).
   *  BootAndCandidateLaneTest's own copy is ROUTED through here too
   *  (the recall-4 sweep), so every lane shares one spelling. */
  static List<com.fasterxml.jackson.databind.JsonNode> candidateRows(
      com.fasterxml.jackson.databind.JsonNode envelope, String id) {
    List<com.fasterxml.jackson.databind.JsonNode> rows = new ArrayList<>();
    for (com.fasterxml.jackson.databind.JsonNode row
        : envelope.path("candidates")) {
      if (id.equals(row.path("id").asText())) {
        rows.add(row);
      }
    }
    return rows;
  }

  static com.fasterxml.jackson.databind.JsonNode candidateRow(
      com.fasterxml.jackson.databind.JsonNode envelope, String id) {
    List<com.fasterxml.jackson.databind.JsonNode> rows =
        candidateRows(envelope, id);
    if (rows.size() != 1) {
      throw new AssertionError(
          "exactly one candidates row expected for '" + id + "' but found "
              + rows.size());
    }
    return rows.get(0);
  }

  static com.fasterxml.jackson.databind.JsonNode onlyBinding(
      com.fasterxml.jackson.databind.JsonNode envelope) {
    if (envelope.path("resolvedBindings").size() != 1) {
      throw new AssertionError(
          "exactly one binding row expected but found "
              + envelope.path("resolvedBindings").size());
    }
    return envelope.path("resolvedBindings").get(0);
  }

  /**
   * The SIX capture-harness sources (AGENTS: every HARNESS-listing
   * lane must carry ALL SIX — an empty-classpath compile fails any
   * missing file; the mechanical enforcement). THE SHARED CONSTANT
   * (the recall-run dedup): five lanes carried this list as private
   * copies in lockstep — a seventh harness file would have needed
   * five synchronized edits. One constant, one edit. Read from the
   * SOURCE tree (the #231 stale-fixture lesson).
   */
  static final List<Path> HARNESS_SOURCES = List.of(
      Path.of("tools/capture/CaptureMain.java"),
      Path.of("tools/capture/ContainerSurface.java"),
      Path.of("tools/capture/CandidateScanner.java"),
      Path.of("tools/capture/BindingScanner.java"),
      Path.of("tools/capture/GenericQualifierMatcher.java"),
      Path.of("tools/capture/FactoryProductRules.java"));


  private CaptureLaneSupport() {}

  /** One cell's fixture: stub set, app sources, bean registrations. */
  static final class Fixture {
    final List<String> sources = new ArrayList<>();
    final List<String> excludedStubs = new ArrayList<>();
    final List<Object[]> beans = new ArrayList<>();
    String appPackages = "demo";
    boolean contextNull;
    boolean factoryLookupFails;
    boolean instanceRunFailsWithClassNotFound;
    String outputOverride;
    final List<String> extraArgs = new ArrayList<>();
    boolean skipHeadlessArg;
    final List<Path> harnessSources = new ArrayList<>();
    final java.util.Map<String, String> stubReplacements = new java.util.LinkedHashMap<>();

    /** S2 integration point (issue #372): the capture harness sources
     *  (CaptureMain, ContainerSurface, CandidateScanner), compiled FIRST
     *  together under --release 8 with an empty classpath and sourcepath
     *  (a direct harness reference to any stub fails that compile) and
     *  then loaded in the lane classloader — the HARNESS owns the boot
     *  sequence in this mode. Absent in S1 — the machinery boots the stub
     *  surface directly. Widened to varargs at S2: the harness is three
     *  mutually referencing files, and no S1 caller existed. */
    Fixture harnessSource(Path... sources) {
      harnessSources.addAll(List.of(sources));
      return this;
    }

    /** S2 knob (issue #372): overwrites a copied stub file with the given
     *  source AFTER the stub-tree copy — a cell can model an older Boot
     *  surface (e.g. the legacy-only SpringApplication) without touching
     *  S1's stub tree. Pair with {@link #excludeStub} semantics as
     *  needed: the replacement is written regardless. */
    Fixture replaceStub(String relativePath, String source) {
      stubReplacements.put(relativePath, source);
      return this;
    }

    /** The S1 SERVLET-boot probe: omit the default headless run argument
     *  so the modeled {@code bindToSpringApplication} property default
     *  wins over the setter (receipt: #315 thread 4962696365). */
    Fixture skipHeadlessArg() {
      this.skipHeadlessArg = true;
      return this;
    }

    Fixture sources(String... files) {
      sources.addAll(List.of(files));
      return this;
    }

    Fixture appPackages(String packages) {
      appPackages = packages;
      return this;
    }

    Fixture excludeStub(String relativePath) {
      excludedStubs.add(relativePath);
      return this;
    }

    Fixture contextNull(boolean value) {
      contextNull = value;
      return this;
    }

    /** The context's getBeanFactory throws (ClosableFailingContext). */
    Fixture factoryLookupFails(boolean value) {
      factoryLookupFails = value;
      return this;
    }

    Fixture instanceRunFailsWithClassNotFound() {
      instanceRunFailsWithClassNotFound = true;
      return this;
    }

    Fixture outputOverride(String value) {
      outputOverride = value;
      return this;
    }

    Fixture extraArgs(String... args) {
      extraArgs.addAll(List.of(args));
      return this;
    }

    Fixture bean(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "singleton", null, null, null};
      beans.add(row);
      return this;
    }

    Fixture prototype(String name, String type) {
      Object[] row = {name, type, new String[0], "prototype", null, null, null};
      beans.add(row);
      return this;
    }

    Fixture notInstantiated(String name, String type) {
      Object[] row = {name, type, new String[0], "lazy", null, null, null};
      beans.add(row);
      return this;
    }

    Fixture nonAutowireCandidate(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "nonCandidate", null, null, null};
      beans.add(row);
      return this;
    }

    Fixture producer(String name, String type, String factoryBean, String factoryMethod,
        String[] dependencies) {
      Object[] row = {name, type, dependencies, "producer", factoryBean, factoryMethod, null};
      beans.add(row);
      return this;
    }

    Fixture staticProducer(String name, String type, String factoryMethod,
        String configClass, String[] dependencies) {
      Object[] row = {name, type, dependencies, "staticProducer", configClass,
          factoryMethod, null};
      beans.add(row);
      return this;
    }

    /** A LAZY, not-instantiated static producer (CodeRabbit PR #384
     *  threads 5021624635/5021624651): getType returns the PREDICTED
     *  declared-return type — or null for the unresolved-overload shape
     *  (Spring's getTypeForFactoryMethod returns null for overloaded
     *  factory methods with unrelated returns). */
    Fixture lazyStaticProducer(String name, String predictedType,
        String factoryMethod, String configClass) {
      Object[] row = {name, predictedType, new String[0], "lazyStaticProducer",
          factoryMethod, configClass, null};
      beans.add(row);
      return this;
    }

    Fixture proxied(String name, String runtimeType, String definitionClass,
        String[] dependencies) {
      Object[] row = {name, runtimeType, dependencies, "proxied", definitionClass, null, null};
      beans.add(row);
      return this;
    }

    /** A JDK-proxied bean (issue #372, CodeRabbit thread 5009793604):
     *  the runtime type is a REAL java.lang.reflect.Proxy class created
     *  against the interface, while the definition carries the given
     *  class — the shape getType(factoryBean) faces for a JDK-proxied
     *  config bean. Thread 5010020190's case (b): the definition may
     *  name the outer HOLDER class while the producer method is declared
     *  on the product type. */
    Fixture jdkProxied(String name, String interfaceName, String definitionClass,
        String[] dependencies) {
      Object[] row = {name, interfaceName, dependencies, "jdkProxied", null,
          definitionClass, null};
      beans.add(row);
      return this;
    }

    /** Thread 5010020190's case (a): a JDK-proxy config bean produced by
     *  an INSTANCE factory method — its definition carries an EMPTY bean
     *  class name (the factory bean name and method carry the identity),
     *  exactly Spring 5.3.31's RootBeanDefinition shape for a @Bean
     *  product. */
    Fixture jdkProxiedInstanceProduct(String name, String interfaceName,
        String factoryBeanName, String factoryMethodName, String[] dependencies) {
      Object[] row = {name, interfaceName, dependencies,
          "jdkProxiedInstanceProduct", factoryBeanName, factoryMethodName, null};
      beans.add(row);
      return this;
    }

    /** Thread 5010180260: a JDK-proxy config bean produced by a STATIC
     *  factory method — Spring 5.3.31's static-factory definition names
     *  the HOLDER class (where the method lives), never the produced
     *  object's class. */
    Fixture jdkProxiedStaticProduct(String name, String interfaceName,
        String holderClass, String factoryMethodName) {
      Object[] row = {name, interfaceName, new String[0],
          "jdkProxiedStaticProduct", null, factoryMethodName, holderClass};
      beans.add(row);
      return this;
    }

    Fixture definitionLess(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "definitionLess", null, null, null};
      beans.add(row);
      return this;
    }

    Fixture factoryBean(String name, String factoryInstanceClass, String productType,
        boolean instantiated) {
      Object[] row = {name, productType, new String[0], "factory", factoryInstanceClass,
          Boolean.valueOf(instantiated), null};
      beans.add(row);
      return this;
    }

    /** A FactoryBean whose product was created and came back null
     *  (Spring's package-private NullBean sentinel under the name). */
    Fixture factoryBeanNullProduct(String name, String factoryInstanceClass,
        String productType, boolean instantiated) {
      Object[] row = {name, productType, new String[0], "factoryNullProduct",
          factoryInstanceClass, Boolean.valueOf(instantiated), null};
      beans.add(row);
      return this;
    }

    /** A factory-shaped bean with an INBOUND edge that never dereferenced
     *  the product (the {@code getBean("&name")} shape). The mode FORCES
     *  {@code productCreated} false — the row's own dependency array is
     *  INERT for this mode (the dispatch ignores it; the mini registers
     *  empty deps), so the CELL supplies a second, ordinary bean whose
     *  dependency edge is the real inbound edge while the product cache
     *  stays empty and capture must abstain without probing. */
    Fixture factoryBeanProductNotCached(String name, String factoryInstanceClass,
        String productType, boolean instantiated) {
      Object[] row = {name, productType, new String[] {name}, "factoryNoProduct",
          factoryInstanceClass, Boolean.valueOf(instantiated), null};
      beans.add(row);
      return this;
    }

    Fixture configuredCtorArgBean(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "configuredCtorArg", null, null, null};
      beans.add(row);
      return this;
    }

    /** A child definition inheriting a factory method from its parent. */
    Fixture parentFactoryMethod(String name, String type, String factoryMethodName,
        String[] dependencies) {
      Object[] row = {name, type, dependencies, "parentFactoryMethod",
          factoryMethodName, null, null};
      beans.add(row);
      return this;
    }

    Fixture secondLazyDefinition(String name, String type) {
      Object[] row = {name, type, new String[0], "secondLazy", null, null, null};
      beans.add(row);
      return this;
    }

    /** An ABSTRACT definition whose bean class is concrete and whose
     *  singleton exists — template-ness on the definition. */
    Fixture abstractTemplate(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "abstractTemplate", null, null, null};
      beans.add(row);
      return this;
    }

    /** A null-returning producer: Spring 5.3.31 caches the NullBean
     *  sentinel under the name in the SINGLETON cache while getType KEEPS
     *  the declared type (the S1/PR #377 correction) — the fixture's
     *  declared type is retained, so the lane can assert it. */
    Fixture nullBean(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "nullBean", null, null, null};
      beans.add(row);
      return this;
    }

    /** A child bean with a parent property value. */
    Fixture parentPropertyBean(String name, String type, String[] dependencies,
        String parentName, String propertyName) {
      Object[] row = {name, type, dependencies, "parentProperty", propertyName,
          parentName, null};
      beans.add(row);
      return this;
    }

    /** An explicit property value overriding a setter. */
    Fixture explicitPropertyBean(String name, String type, String[] dependencies,
        String propertyName) {
      Object[] row = {name, type, dependencies, "explicitProperty", propertyName, null, null};
      beans.add(row);
      return this;
    }

    /** A supplier-created bean. */
    Fixture supplierBean(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "supplierBean", null, null, null};
      beans.add(row);
      return this;
    }

    /** A supplier-registered FactoryBean instance (the definition names a
     *  non-FactoryBean class; the registered singleton implements it). */
    Fixture supplierFactoryBean(String name, String productType, String declaredClass,
        String instanceClass) {
      Object[] row = {name, productType, new String[0], "supplierFactory",
          instanceClass, declaredClass, null};
      beans.add(row);
      return this;
    }

    /** A @Bean method returning a FactoryBean. */
    Fixture factoryBeanProducer(String name, String productType, String factoryMethod,
        String configClass, String factoryInstanceClass, String[] dependencies,
        boolean instantiated) {
      Object[] row = {name, productType, dependencies, "factoryProducer",
          factoryInstanceClass, Boolean.valueOf(instantiated), configClass, factoryMethod};
      beans.add(row);
      return this;
    }

    /** A lazy definition with a created factory (the product's creation
     *  state is unobservable even when the factory reports eager init). */
    Fixture lazyFactoryBean(String name, String factoryInstanceClass, String productType) {
      Object[] row = {name, productType, new String[0], "lazyFactory",
          factoryInstanceClass, null, null};
      beans.add(row);
      return this;
    }
  }

  /** One capture execution's observable outcome: the five issue observables
   *  (legacyBoots, headlessEffective, getBeanCalls, typeLookupInitialized,
   *  contextClosed) plus machinery-internal exitCode/outputFile (exitCode
   *  is 0 after a completed S1 direct boot; harness mode fills it from
   *  runCapture in S2). */
  record CaptureRun(int exitCode, Path outputFile, boolean typeLookupInitialized,
      boolean contextClosed, int legacyBoots, boolean headlessEffective, int getBeanCalls) {}

  /** A booted lane: the observables plus the live classloader and factory
   *  for direct mini-container probes. Close to release the loader. */
  static final class BootSession implements AutoCloseable {
    final CaptureRun run;
    private final URLClassLoader loader;
    final Object factory;

    BootSession(CaptureRun run, URLClassLoader loader, Object factory) {
      this.run = run;
      this.loader = loader;
      this.factory = factory;
    }

    Class<?> type(String name) throws ClassNotFoundException {
      return loader.loadClass(name);
    }

    @Override
    public void close() throws IOException {
      loader.close();
    }
  }

  /** Compiles the stubs + fixture sources, boots the stub Spring surface
   *  in a private classloader, and reads the observables. */
  static BootSession compileAndBoot(Fixture fixture, Path tempRoot) throws Exception {
    Path scratch = Files.createTempDirectory(tempRoot, "capture-");
    Path classes = scratch.resolve("classes");
    Files.createDirectories(classes);
    copyStubTree(fixture, scratch);
    writeFixtureSources(fixture, scratch);
    if (!fixture.harnessSources.isEmpty()) {
      assertTrue(compilesAlone(fixture.harnessSources, classes, tempRoot),
          "the harness must compile standalone against no stubs");
    }
    compileTree(scratch, classes, tempRoot);
    // The PLATFORM class loader as parent: the application (test)
    // classpath carries the real javax.inject (via maven-resolver),
    // which would shadow the private javax stubs if it were the parent —
    // Java loads parent-first, so the lane must not see the test
    // classpath below the platform modules.
    URLClassLoader loader = new URLClassLoader(
        new java.net.URL[] {classes.toUri().toURL()},
        ClassLoader.getPlatformClassLoader());
    try {
      return fixture.harnessSources.isEmpty()
          ? bootAndObserve(fixture, loader, tempRoot)
          : bootAndObserveViaHarness(fixture, loader, tempRoot);
    } catch (Throwable bootFailure) {
      // A machinery failure must not leak the loader (and its handle on
      // the scratch classes dir) — the session never reaches the caller.
      try {
        loader.close();
      } catch (Throwable closeFailure) {
        // The close failure must not replace the original boot failure.
        bootFailure.addSuppressed(closeFailure);
      }
      throw bootFailure;
    }
  }

  /** The harness-first split-compile pass: one source ALONE, --release 8,
   *  a FRESH EMPTY classpath dir (OpenJDK 17 treats an empty-string
   *  -classpath as the working directory, so a stray compiled stub in the
   *  checkout would satisfy a direct reference) and the same empty
   *  sourcepath — a direct reference from the source to any stub fails
   *  here. Returns the compile result; the negative probe asserts false. */
  static boolean compilesAlone(Path source, Path classesOut, Path tempRoot)
      throws IOException {
    return compilesAlone(List.of(source), classesOut, tempRoot);
  }

  /** The S2 multi-file form (issue #372): the harness is three mutually
   *  referencing files compiled TOGETHER under the same empty
   *  classpath/sourcepath discipline — cross-file references resolve,
   *  any stub reference still fails. */
  static boolean compilesAlone(List<Path> sources, Path classesOut, Path tempRoot)
      throws IOException {
    for (Path source : sources) {
      assertTrue(Files.exists(source), "source must exist: " + source);
    }
    Path emptyDir = Files.createTempDirectory(tempRoot, "empty-cp-");
    JavaCompiler compiler = requireCompiler();
    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(null, null, null)) {
      return compiler.getTask(null, fileManager, null,
          List.of("--release", "8",
              "-encoding", "UTF-8",
              "-classpath", emptyDir.toString(),
              "-sourcepath", emptyDir.toString(),
              "-d", classesOut.toString()),
          null,
          fileManager.getJavaFileObjectsFromFiles(
              sources.stream().map(Path::toFile).toList())).call();
    }
  }

  private static void copyStubTree(Fixture fixture, Path scratch) throws IOException {
    assertTrue(Files.isDirectory(STUB_ROOT),
        "the behavioral stub tree must exist at " + STUB_ROOT);
    try (Stream<Path> files = Files.walk(STUB_ROOT)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        String relative = STUB_ROOT.relativize(file).toString();
        if (fixture.excludedStubs.contains(relative)) {
          continue;
        }
        Path target = scratch.resolve(relative);
        Files.createDirectories(target.getParent());
        Files.copy(file, target);
      }
    }
    for (java.util.Map.Entry<String, String> replacement
        : fixture.stubReplacements.entrySet()) {
      Path target = scratch.resolve(replacement.getKey());
      Files.createDirectories(target.getParent());
      Files.writeString(target, replacement.getValue());
    }
  }

  private static void writeFixtureSources(Fixture fixture, Path scratch) throws IOException {
    boolean hasApplication = fixture.sources.stream()
        .anyMatch(CaptureLaneSupport::declaresDemoApplication);
    List<String> allSources = new ArrayList<>(fixture.sources);
    if (!hasApplication) {
      allSources.add("package demo;\npublic class Application {}\n");
    }
    for (String source : allSources) {
      DeclaredType declared = declaredTypeOf(source);
      Path file = declared.packageName().isEmpty()
          ? scratch.resolve(declared.typeName() + ".java")
          : scratch.resolve(declared.packageName().replace('.', '/') + "/"
              + declared.typeName() + ".java");
      Files.createDirectories(file.getParent());
      Files.writeString(file, source);
    }
  }

  private static void compileTree(Path scratch, Path classes, Path tempRoot)
      throws IOException {
    List<Path> sources = new ArrayList<>();
    try (Stream<Path> files = Files.walk(scratch)) {
      files.filter(Files::isRegularFile)
          .filter(file -> file.toString().endsWith(".java"))
          .forEach(sources::add);
    }
    JavaCompiler compiler = requireCompiler();
    // A FRESH EMPTY classpath and sourcepath — the same isolation as the
    // harness-alone pass: javac's default classpath is java.class.path
    // (the TEST classpath), whose real javax.inject could silently
    // satisfy a reference the stub tree does not carry, and the
    // platform-parent loader could then not load it.
    Path emptyClasspath = Files.createTempDirectory(tempRoot, "empty-cp-");
    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(null, null, null)) {
      boolean compiled = compiler.getTask(null, fileManager, null,
          List.of("--release", "8",
              "-encoding", "UTF-8",
              "-classpath", emptyClasspath.toString(),
              "-sourcepath", emptyClasspath.toString(),
              "-d", classes.toString()),
          null,
          fileManager.getJavaFileObjectsFromFiles(
              sources.stream().map(Path::toFile).toList())).call();
      assertTrue(compiled, "capture lane compilation failed");
    }
  }

  /** Boots the stub Spring surface and reads the observables. S1 mode
   *  (no harness): the machinery itself performs the harness's sequence —
   *  programmatic setter, static run with the default headless run
   *  argument, reflective close of the booted context. */
  private static BootSession bootAndObserve(Fixture fixture, URLClassLoader loader,
      Path tempRoot) throws Exception {
    BootStage stage = prepareBootStage(fixture, loader);
    Class<?> miniFactory = stage.miniFactory;
    Object factory = stage.factory;
    Class<?> springApp = stage.springApp;
    Class<?> webType = loader.loadClass("org.springframework.boot.WebApplicationType");
    Object noneType = Enum.valueOf(webType.asSubclass(Enum.class), "NONE");
    Class<?> appClass = loader.loadClass("demo.Application");
    // The harness's programmatic setter — the value the boot's modeled
    // bindToSpringApplication may replace (S1 supplies the actor).
    Object app = springApp.getConstructor(Class[].class)
        .newInstance(new Object[] {new Class<?>[] {appClass}});
    springApp.getMethod("setWebApplicationType", webType).invoke(app, noneType);
    List<String> args = new ArrayList<>();
    if (!fixture.skipHeadlessArg) {
      args.add("--spring.main.web-application-type=none");
    }
    args.addAll(fixture.extraArgs);
    Object booted = springApp.getMethod("run", Class.class, String[].class)
        .invoke(null, appClass, (Object) args.toArray(new String[0]));

    boolean typeLookupInitialized =
        (Boolean) miniFactory.getField("TYPE_LOOKUP_INITIALIZED").get(null);
    int legacyBoots = springApp.getField("STATIC_RUN_COUNT").getInt(null);
    Object lastSet = springApp.getField("LAST_SET_WEB_APPLICATION_TYPE").get(null);
    Object effectiveType = springApp.getField("EFFECTIVE_WEB_APPLICATION_TYPE").get(null);
    boolean headlessEffective = effectiveType == null ? false
        : "NONE".equals(((Enum<?>) effectiveType).name());
    boolean setterRecorded = lastSet != null && "NONE".equals(((Enum<?>) lastSet).name());
    int getBeanCalls = miniFactory.getField("GET_BEAN_CALLS").getInt(null);

    // The harness's close-after-capture duty (machinery-owned in S1):
    // the lookup (metadata collection) happens BEFORE the close, and a
    // lookup failure must not skip the close.
    if (booted != null) {
      try {
        Method lookup = booted.getClass().getMethod("getBeanFactory");
        try {
          lookup.invoke(booted);
        } catch (InvocationTargetException lookupFailure) {
          // The modeled failing lookup (ClosableFailingContext) — the
          // close below must still run.
        }
      } catch (NoSuchMethodException noLookup) {
        // A context with no getBeanFactory() is tolerated.
      }
      try {
        Method close = booted.getClass().getMethod("close");
        close.invoke(booted);
      } catch (NoSuchMethodException notClosable) {
        // A context with no close() is tolerated (reflection-only rule).
      }
    }
    boolean contextClosed = false;
    if (fixture.factoryLookupFails) {
      contextClosed = (Boolean) loader.loadClass("minicontainer.ClosableFailingContext")
          .getField("CLOSED").get(null);
    }
    Path outputFile = fixture.outputOverride != null
        ? Path.of(fixture.outputOverride)
        : tempRoot.resolve("bindings.json");
    CaptureRun run = new CaptureRun(0, outputFile, typeLookupInitialized, contextClosed,
        legacyBoots, headlessEffective, getBeanCalls);
    assertTrue(setterRecorded,
        "the machinery's pre-boot setter must be recorded by the stub");
    return new BootSession(run, loader, factory);
  }

  /** The shared pre-boot stage (behavior-neutral extraction, issue #372):
   *  the mini factory with the fixture's registrations, the selected
   *  context parked in {@code CaptureControl.CONTEXT}, and the stub boot
   *  counters reset. Both boot modes use this — S2's harness mode replaces
   *  only the boot CALLER. */
  private static final class BootStage {
    final Class<?> miniFactory;
    final Class<?> springApp;
    final Object factory;

    BootStage(Class<?> miniFactory, Class<?> springApp, Object factory) {
      this.miniFactory = miniFactory;
      this.springApp = springApp;
      this.factory = factory;
    }
  }

  private static BootStage prepareBootStage(Fixture fixture, URLClassLoader loader)
      throws Exception {
    Object factory = loader.loadClass("minicontainer.MiniFactory")
        .getDeclaredConstructor().newInstance();
    Class<?> miniFactory = loader.loadClass("minicontainer.MiniFactory");
    miniFactory.getField("GET_BEAN_CALLS").setInt(null, 0);
    miniFactory.getField("TYPE_LOOKUP_INITIALIZED").setBoolean(null, false);
    registerBeans(fixture, loader, miniFactory, factory);
    Object context = null;
    if (fixture.factoryLookupFails) {
      context = loader.loadClass("minicontainer.ClosableFailingContext")
          .getDeclaredConstructor().newInstance();
    } else if (!fixture.contextNull) {
      context = loader.loadClass("minicontainer.MiniContext")
          .getDeclaredConstructor(miniFactory)
          .newInstance(factory);
    }
    Class<?> captureControl = loader.loadClass("org.springframework.boot.CaptureControl");
    captureControl.getField("CONTEXT").set(null, context);
    Class<?> springApp = loader.loadClass("org.springframework.boot.SpringApplication");
    springApp.getField("STATIC_RUN_COUNT").setInt(null, 0);
    try {
      springApp.getField("LAST_SET_WEB_APPLICATION_TYPE").set(null, null);
    } catch (NoSuchFieldException legacySurface) {
      // The legacy-only Boot surface (issue #372's h10d) has no
      // programmatic setter to reset.
    }
    springApp.getField("EFFECTIVE_WEB_APPLICATION_TYPE").set(null, null);
    captureControl.getField("INSTANCE_RUN_FAILURE").set(null, null);
    if (fixture.instanceRunFailsWithClassNotFound) {
      captureControl.getField("INSTANCE_RUN_FAILURE").set(null,
          new ClassNotFoundException("simulated starting-listener failure"));
    }
    return new BootStage(miniFactory, springApp, factory);
  }

  /** The S2 harness-mode boot (issue #372): the machinery performs ONLY
   *  the pre-boot stage; the capture harness — compiled into the lane
   *  classloader from the fixture's {@code harnessSource} files — owns
   *  the setter, the boot, the metadata pass, and the close. The
   *  observables are read AFTER {@code runCapture} returns, so
   *  {@code exitCode} is the harness's own exit code and
   *  {@code contextClosed} reads the stub flag the harness's close set.
   *  {@code skipHeadlessArg} is inert here: the harness always supplies
   *  its own run argument (the headlessness contract rides the argument,
   *  never the caller). */
  private static BootSession bootAndObserveViaHarness(Fixture fixture,
      URLClassLoader loader, Path tempRoot) throws Exception {
    BootStage stage = prepareBootStage(fixture, loader);
    Path outputFile = fixture.outputOverride != null
        ? Path.of(fixture.outputOverride)
        : tempRoot.resolve("bindings.json");
    List<String> args = new ArrayList<>();
    args.add("demo.Application");
    args.add("--output=" + outputFile);
    args.add("--app-packages=" + fixture.appPackages);
    args.addAll(fixture.extraArgs);
    Class<?> captureMain = loader.loadClass("CaptureMain");
    Method runCapture = captureMain.getMethod("runCapture", String[].class);
    int exitCode = (Integer) runCapture.invoke(null,
        (Object) args.toArray(new String[0]));

    boolean typeLookupInitialized =
        (Boolean) stage.miniFactory.getField("TYPE_LOOKUP_INITIALIZED").get(null);
    int legacyBoots = stage.springApp.getField("STATIC_RUN_COUNT").getInt(null);
    Object effectiveType = stage.springApp.getField("EFFECTIVE_WEB_APPLICATION_TYPE")
        .get(null);
    boolean headlessEffective = effectiveType == null ? false
        : "NONE".equals(((Enum<?>) effectiveType).name());
    int getBeanCalls = stage.miniFactory.getField("GET_BEAN_CALLS").getInt(null);
    boolean contextClosed = false;
    if (fixture.factoryLookupFails) {
      contextClosed = (Boolean) loader.loadClass("minicontainer.ClosableFailingContext")
          .getField("CLOSED").get(null);
    }
    CaptureRun run = new CaptureRun(exitCode, outputFile, typeLookupInitialized,
        contextClosed, legacyBoots, headlessEffective, getBeanCalls);
    return new BootSession(run, loader, stage.factory);
  }

  private static void registerBeans(Fixture fixture, URLClassLoader loader,
      Class<?> miniFactory, Object factory) throws Exception {
    Method addBean = miniFactory.getMethod("addBean", String.class, Class.class,
        boolean.class, boolean.class, String[].class);
    Method addBeanNonCandidate = miniFactory.getMethod("addBean", String.class, Class.class,
        boolean.class, boolean.class, String[].class, boolean.class);
    Method addProducer = miniFactory.getMethod("addProducerBean", String.class, Class.class,
        String.class, String.class, String[].class);
    Method addStaticProducer = miniFactory.getMethod("addStaticProducerBean",
        String.class, Class.class, String.class, Class.class, String[].class);
    Method addLazyStaticProducer = miniFactory.getMethod(
        "addLazyStaticProducerBean", String.class, Class.class, String.class,
        Class.class);
    Method addProxied = miniFactory.getMethod("addProxiedBean", String.class, Class.class,
        Class.class, String[].class);
    Method addDefinitionLess = miniFactory.getMethod("addDefinitionLessSingleton",
        String.class, Class.class, String[].class);
    Method addInstanceFactoryProduct = miniFactory.getMethod(
        "addInstanceFactoryProduct", String.class, Class.class, String.class,
        String.class);
    Method addFactoryBean = miniFactory.getMethod("addFactoryBean", String.class,
        Class.class, Class.class, boolean.class, boolean.class);
    Method addFactoryBeanReturningNull = miniFactory.getMethod(
        "addFactoryBeanReturningNull", String.class, Class.class, Class.class,
        boolean.class, boolean.class);
    Method addFactoryBeanProducer = miniFactory.getMethod("addFactoryBeanProducer",
        String.class, Class.class, String.class, Class.class, Class.class,
        String[].class, boolean.class, boolean.class);
    Method addSupplierBean = miniFactory.getMethod("addSupplierBean", String.class,
        Class.class, String[].class);
    Method addSupplierFactoryBean = miniFactory.getMethod("addSupplierFactoryBean",
        String.class, Class.class, Class.class, Class.class, boolean.class);
    Method addLazyFactoryBean = miniFactory.getMethod("addLazyFactoryBean",
        String.class, Class.class, Class.class, boolean.class);
    Method addNullBean = miniFactory.getMethod("addNullBean", String.class, Class.class,
        String[].class);
    Method addConfiguredCtorArgBean = miniFactory.getMethod("addConfiguredCtorArgBean",
        String.class, Class.class, String[].class);
    Method addExplicitPropertyBean = miniFactory.getMethod("addExplicitPropertyBean",
        String.class, Class.class, String[].class, String.class);
    Method addParentPropertyBean = miniFactory.getMethod("addParentPropertyBean",
        String.class, Class.class, String[].class, String.class, String.class);
    Method addParentFactoryMethod = miniFactory.getMethod("addParentFactoryMethod",
        String.class, Class.class, String.class, String[].class);
    Method addSecondLazyDefinition = miniFactory.getMethod("addSecondLazyDefinition",
        String.class, Class.class);
    Method addNotInstantiated = miniFactory.getMethod("addNotInstantiated",
        String.class, Class.class);
    Method addAbstractTemplate = miniFactory.getMethod("addAbstractTemplate",
        String.class, Class.class, String[].class);

    // The product-dereference proof: a bean referenced by another bean's
    // dependency edge had its product created (and cached).
    Set<String> referenced = new HashSet<>();
    for (Object[] row : fixture.beans) {
      for (String dep : (String[]) row[2]) {
        referenced.add(dep);
      }
    }
    for (Object[] row : fixture.beans) {
      String name = (String) row[0];
      Class<?> type = row[1] == null ? null : loader.loadClass((String) row[1]);
      String[] deps = (String[]) row[2];
      String mode = (String) row[3];
      boolean productCreated = referenced.contains(name);
      switch (mode) {
        case "producer" -> addProducer.invoke(factory, name, type, row[4], row[5], deps);
        case "staticProducer" -> addStaticProducer.invoke(factory, name, type, row[5],
            loader.loadClass((String) row[4]), deps);
        case "lazyStaticProducer" -> addLazyStaticProducer.invoke(factory, name,
            type, row[4], loader.loadClass((String) row[5]));
        case "proxied" -> addProxied.invoke(factory, name, type,
            loader.loadClass((String) row[4]), deps);
        case "jdkProxied" -> {
          Class<?> proxiedInterface = loader.loadClass((String) row[1]);
          Object proxy = java.lang.reflect.Proxy.newProxyInstance(loader,
              new Class<?>[] {proxiedInterface},
              (proxyInstance, method, args) -> null);
          addProxied.invoke(factory, name, proxy.getClass(),
              loader.loadClass((String) row[5]), deps);
        }
        case "jdkProxiedInstanceProduct" -> {
          Class<?> proxiedInterface = loader.loadClass((String) row[1]);
          Object proxy = java.lang.reflect.Proxy.newProxyInstance(loader,
              new Class<?>[] {proxiedInterface},
              (proxyInstance, method, args) -> null);
          addInstanceFactoryProduct.invoke(factory, name, proxy.getClass(),
              row[4], row[5]);
        }
        case "jdkProxiedStaticProduct" -> {
          Class<?> proxiedInterface = loader.loadClass((String) row[1]);
          Object proxy = java.lang.reflect.Proxy.newProxyInstance(loader,
              new Class<?>[] {proxiedInterface},
              (proxyInstance, method, args) -> null);
          addStaticProducer.invoke(factory, name, proxy.getClass(), row[5],
              loader.loadClass((String) row[6]), new String[0]);
        }
        case "definitionLess" -> addDefinitionLess.invoke(factory, name, type, deps);
        case "factory" -> addFactoryBean.invoke(factory, name,
            loader.loadClass((String) row[4]), type, row[5], productCreated);
        case "factoryNullProduct" -> addFactoryBeanReturningNull.invoke(factory, name,
            loader.loadClass((String) row[4]), type, row[5], productCreated);
        case "factoryNoProduct" -> addFactoryBean.invoke(factory, name,
            loader.loadClass((String) row[4]), type, row[5], Boolean.FALSE);
        case "factoryProducer" -> addFactoryBeanProducer.invoke(factory, name, type,
            row[7], loader.loadClass((String) row[6]), loader.loadClass((String) row[4]),
            deps, row[5], productCreated);
        case "lazyFactory" -> addLazyFactoryBean.invoke(factory, name,
            loader.loadClass((String) row[4]), type, productCreated);
        case "supplierBean" -> addSupplierBean.invoke(factory, name, type, deps);
        case "configuredCtorArg" -> addConfiguredCtorArgBean.invoke(factory, name, type, deps);
        case "explicitProperty" -> addExplicitPropertyBean.invoke(factory, name, type,
            deps, row[4]);
        case "parentProperty" -> addParentPropertyBean.invoke(factory, name, type, deps,
            row[5], row[4]);
        case "nullBean" -> addNullBean.invoke(factory, name, type, deps);
        case "secondLazy" -> addSecondLazyDefinition.invoke(factory, name, type);
        case "abstractTemplate" -> addAbstractTemplate.invoke(factory, name, type, deps);
        case "parentFactoryMethod" -> addParentFactoryMethod.invoke(factory, name, type,
            row[4], deps);
        case "supplierFactory" -> addSupplierFactoryBean.invoke(factory, name, type,
            loader.loadClass((String) row[5]), loader.loadClass((String) row[4]),
            productCreated);
        case "nonCandidate" -> addBeanNonCandidate.invoke(factory, name, type, true,
            false, deps, false);
        case "lazy" -> addNotInstantiated.invoke(factory, name, type);
        case "prototype" -> addBean.invoke(factory, name, type, false, false, deps);
        default -> addBean.invoke(factory, name, type, true, false, deps);
      }
    }
  }

  private static JavaCompiler requireCompiler() {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      throw new IllegalStateException("a JDK compiler is required for the capture test lane");
    }
    return compiler;
  }

  /** The declared package + top-level types of a fixture source: all
   *  names, the PUBLIC one when present (it determines the filename —
   *  JLS 7.6), and the first as fallback. */
  record DeclaredType(String packageName, java.util.List<String> typeNames,
      String publicTypeName) {

    String typeName() {
      return publicTypeName != null ? publicTypeName : typeNames.get(0);
    }

    boolean declares(String name) {
      return typeNames.contains(name);
    }
  }

  /** The default demo.Application is omitted ONLY when a fixture source
   *  actually declares it — an exact package + type match against EVERY
   *  top-level declaration, so a non-public helper declared before
   *  Application, {@code ApplicationConfig}, or a same-named type in
   *  another package still gets the default (and its own source
   *  alongside it). */
  private static boolean declaresDemoApplication(String source) {
    DeclaredType declared;
    try {
      declared = declaredTypeOf(source);
    } catch (IOException parseFailure) {
      throw new IllegalStateException(parseFailure);
    }
    return "demo".equals(declared.packageName())
        && declared.declares("Application");
  }

  /**
   * Extracts the package name and the top-level type names from a
   * fixture source by PARSING it (JavacTask#parse) — never by regex.
   * Comment text and string-literal content can never masquerade as a
   * declaration (the sharpened probe shapes: an annotation value
   * containing {@code "class Application"} or {@code "/*"} with a real
   * trailing comment), and the same parse drives the file naming —
   * using the PUBLIC top-level type when one exists (JLS 7.6: the file
   * name must match the public type) with the first type as fallback —
   * so a misread name fails the lane compile instead of silently
   * writing the wrong file.
   */
  private static DeclaredType declaredTypeOf(String source) throws IOException {
    JavaCompiler compiler = requireCompiler();
    javax.tools.DiagnosticCollector<javax.tools.JavaFileObject> diagnostics =
        new javax.tools.DiagnosticCollector<>();
    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(diagnostics, null, null)) {
      javax.tools.JavaFileObject unit = new SourceStringUnit(source);
      com.sun.source.util.JavacTask task =
          (com.sun.source.util.JavacTask) compiler.getTask(
              null, fileManager, diagnostics, List.of(), null, List.of(unit));
      String packageName = "";
      java.util.List<String> typeNames = new ArrayList<>();
      String publicTypeName = null;
      for (com.sun.source.tree.CompilationUnitTree parsed : task.parse()) {
        if (parsed.getPackageName() != null) {
          packageName = parsed.getPackageName().toString();
        }
        for (com.sun.source.tree.Tree decl : parsed.getTypeDecls()) {
          if (decl instanceof com.sun.source.tree.ClassTree classTree
              && !classTree.getSimpleName().isEmpty()) {
            String name = classTree.getSimpleName().toString();
            typeNames.add(name);
            if (publicTypeName == null
                && classTree.getModifiers().getFlags()
                    .contains(javax.lang.model.element.Modifier.PUBLIC)) {
              publicTypeName = name;
            }
          }
        }
      }
      assertTrue(!typeNames.isEmpty(), "a fixture source must declare a type");
      return new DeclaredType(packageName, typeNames, publicTypeName);
    }
  }

  /** A parse-only in-memory source unit. */
  private static final class SourceStringUnit extends javax.tools.SimpleJavaFileObject {
    private final String source;

    SourceStringUnit(String source) {
      super(java.net.URI.create("string:///capture-lane-source.java"), Kind.SOURCE);
      this.source = source;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
      return source;
    }
  }
}
