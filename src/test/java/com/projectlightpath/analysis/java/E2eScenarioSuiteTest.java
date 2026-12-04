package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;

/**
 * Generalized e2e scenario suite (issue #153): discovers scenarios by
 * directory under {@code /e2e/<group>/<scenario>/}, validates the
 * sidecar/directory pairing (the orphan check), and asserts each scenario's
 * pinned facts from its {@code expected-facts.json} sidecar.
 *
 * <p>The ServiceLoader migration is count-neutral by construction: the four
 * legacy {@code ServiceLoaderEndToEndTest} methods are registered through a
 * temporary method-to-fixture map ({@code static-import-owner} listed twice
 * for its two legacy methods), so the sootup lane keeps four scenario
 * executions plus this runner's orphan check. Pure directory-keyed discovery
 * becomes the sole registration source when the duplicate map entry is
 * dropped alongside the first new scenario group (PLAN-153 step 4).
 *
 * <p>SootUp scene lane: bounded heap and reduced parallelism in its own
 * surefire execution.
 */
@Tag("sootup")
class E2eScenarioSuiteTest {

  /**
   * Temporary method-to-fixture map for the count-neutral migration
   * (PLAN-153 step 1): one dynamic test per legacy @Test method, replacing
   * the methods of ServiceLoaderEndToEndTest one-for-one. The
   * defaultResolverModeUsesJavac duplicate (static-import-owner listed
   * twice) was dropped with the first new-scenario commit (step 4): no
   * production code reads flpath.java.resolver (#152), so there is no
   * resolver mode to assert and every scenario's facts already resolve
   * through the compiler-bound path.
   */
  private static final List<LegacyServiceLoaderMethod> LEGACY_SERVICE_LOADER_METHODS =
      List.of(
          new LegacyServiceLoaderMethod(
              "emitsTheProviderCallbackForAValidWildcardImport", "valid-wildcard"),
          new LegacyServiceLoaderMethod(
              "resolvesTheOwnerOfAStaticOnDemandImport", "static-import-owner"),
          new LegacyServiceLoaderMethod(
              "doesNotAttributeASamePackageLookalike", "shadowed-same-package"));

  private record LegacyServiceLoaderMethod(String legacyMethod, String fixture) {}

  private static final String SIDECAR = "expected-facts.json";

  @TestFactory
  Stream<DynamicTest> scenarios() throws IOException {
    Path e2eRoot = e2eRoot();
    List<DynamicTest> tests = new ArrayList<>();
    for (LegacyServiceLoaderMethod legacy : LEGACY_SERVICE_LOADER_METHODS) {
      tests.add(DynamicTest.dynamicTest(
          "service-loader/" + legacy.fixture() + "[" + legacy.legacyMethod() + "]",
          () -> runScenario("service-loader", legacy.fixture())));
    }
    // Directory-keyed discovery for every group beyond the migrated
    // service-loader group (which is still registered through the legacy
    // method map for count neutrality; PLAN-153 step 4 drops the duplicate).
    try (Stream<Path> groups = Files.list(e2eRoot)) {
      for (Path group : groups.filter(Files::isDirectory).sorted().toList()) {
        if (group.getFileName().toString().equals("service-loader")) {
          continue;
        }
        try (Stream<Path> scenarios = Files.list(group)) {
          for (Path scenario : scenarios.filter(Files::isDirectory)
              .sorted(Comparator.comparing(Path::getFileName)).toList()) {
            String groupName = group.getFileName().toString();
            String scenarioName = scenario.getFileName().toString();
            tests.add(DynamicTest.dynamicTest(groupName + "/" + scenarioName,
                () -> runScenario(groupName, scenarioName)));
          }
        }
      }
    }
    tests.add(DynamicTest.dynamicTest("e2e/orphan-check",
        () -> assertNoOrphanScenarios(e2eRoot)));
    return tests.stream();
  }

  private void runScenario(String group, String scenario) throws IOException {
    Path runRoot = Files.createTempDirectory(Path.of("target"), "e2e-run-");
    Path fixtureRoot = runRoot.resolve(scenario);
    E2eFixtureSupport.copyFixture(group, scenario, fixtureRoot);
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    E2eFixtureCompileCache cache =
        new E2eFixtureCompileCache(Path.of("target", "e2e-compile-cache"));
    List<String> compilerOptions = List.of("--release", "17");
    E2eScenarioSidecar sidecar =
        E2eScenarioSidecar.load(e2eScenarioDirectory(group, scenario));
    String scenarioId = group + "-" + scenario;
    // The sidecar selects the source-root configuration: the included
    // generated-source leg compiles main + generated (a different source
    // set, so a different cache key by construction); the excluded leg
    // compiles main only; scoped legs compile main + test and differ only
    // in the AnalysisContext's scope filtering.
    List<Path> sourceSet = switch (sidecar.contextKind()) {
      case "generated" -> sidecar.includeGeneratedRoot()
          ? List.of(sourceRoot, fixtureRoot.resolve("src/generated/java"))
          : List.of(sourceRoot);
      case "scoped" -> List.of(sourceRoot, fixtureRoot.resolve("src/test/java"));
      default -> List.of(sourceRoot);
    };
    Path classes = cache.compiledClasses(sourceSet, compilerOptions);
    if ("generated".equals(sidecar.contextKind()) && !sidecar.includeGeneratedRoot()) {
      assertExcludedLegNeverSharesTheIncludedCacheEntry(
          cache, sourceRoot, fixtureRoot, classes, compilerOptions);
    }
    AnalysisContext context = switch (sidecar.contextKind()) {
      case "service-loader" ->
          E2eFixtureSupport.serviceLoaderContext(scenarioId, fixtureRoot, classes);
      case "cdi" -> E2eFixtureSupport.cdiContext(scenarioId, fixtureRoot, classes);
      case "quarkus-rest" ->
          E2eFixtureSupport.quarkusRestContext(scenarioId, fixtureRoot, classes);
      case "spring" -> E2eFixtureSupport.springContext(scenarioId, fixtureRoot, classes);
      case "generated" ->
          E2eFixtureSupport.generatedContext(scenarioId, fixtureRoot, classes,
              sidecar.includeGeneratedRoot());
      case "scoped" ->
          E2eFixtureSupport.scopedContext(scenarioId, fixtureRoot, classes,
              sidecar.contextScope());
      default -> E2eFixtureSupport.plainContext(scenarioId, fixtureRoot, classes);
    };
    sidecar.assertMatches(new JavaAnalysisAdapter().analyze(context));
  }

  /**
   * Cache-collision guard for the excluded generated-source leg (PLAN-153
   * step 7): the paired legs compile different source sets, so their cache
   * keys differ by construction — asserted directly — and the excluded
   * leg's compiled classes must not contain the generated class (it is not
   * the included leg's shared entry).
   */
  private static void assertExcludedLegNeverSharesTheIncludedCacheEntry(
      E2eFixtureCompileCache cache,
      Path sourceRoot,
      Path fixtureRoot,
      Path classes,
      List<String> compilerOptions) throws IOException {
    String excludedKey =
        E2eFixtureCompileCache.cacheKey(List.of(sourceRoot), compilerOptions);
    String includedKey = E2eFixtureCompileCache.cacheKey(
        List.of(sourceRoot, fixtureRoot.resolve("src/generated/java")), compilerOptions);
    assertFalse(excludedKey.equals(includedKey),
        "paired generated-source legs must never share a compile-cache entry: "
            + excludedKey + " == " + includedKey);
    assertFalse(Files.exists(classes.resolve("demo/GeneratedRepository.class")),
        "the excluded leg's compiled classes must not contain the generated class: " + classes);
  }

  /**
   * Orphan check: every scenario directory (direct child of a group) must
   * carry exactly one sidecar, and no sidecar may live anywhere else. Runs as
   * its own dynamic test so it executes and counts in every lane that
   * selects this runner.
   */
  private void assertNoOrphanScenarios(Path e2eRoot) throws IOException {
    List<String> orphans = new ArrayList<>();
    try (Stream<Path> groups = Files.list(e2eRoot)) {
      for (Path group : groups.filter(Files::isDirectory).sorted().toList()) {
        try (Stream<Path> scenarios = Files.list(group)) {
          for (Path scenario : scenarios.filter(Files::isDirectory).sorted().toList()) {
            if (!Files.isRegularFile(scenario.resolve(SIDECAR))) {
              orphans.add("scenario directory without " + SIDECAR + ": " + scenario);
            }
          }
        }
      }
    }
    try (Stream<Path> sidecars = Files.walk(e2eRoot)) {
      for (Path sidecar : sidecars
          .filter(path -> path.getFileName() != null
              && SIDECAR.equals(path.getFileName().toString()))
          .sorted().toList()) {
        Path scenario = sidecar.getParent();
        Path group = scenario.getParent();
        if (!scenario.getRoot().equals(e2eRoot.getRoot())
            || group == null || !group.getParent().equals(e2eRoot)) {
          orphans.add(SIDECAR + " outside a group/scenario directory: " + sidecar);
        }
      }
    }
    if (!orphans.isEmpty()) {
      throw new AssertionError("e2e orphan scenarios: " + orphans);
    }
  }

  private static Path e2eScenarioDirectory(String group, String scenario)
      throws IOException {
    return e2eRoot().resolve(group).resolve(scenario);
  }

  private static Path e2eRoot() throws IOException {
    URL resource = E2eScenarioSuiteTest.class.getResource("/e2e");
    if (resource == null || !"file".equals(resource.getProtocol())) {
      throw new IOException("e2e fixtures must be extracted classpath directories");
    }
    try {
      return Path.of(resource.toURI()).toAbsolutePath().normalize();
    } catch (URISyntaxException error) {
      throw new IOException("cannot locate e2e fixture root", error);
    }
  }
}
