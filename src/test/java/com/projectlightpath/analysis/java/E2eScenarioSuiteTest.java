package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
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
 * directory under {@code src/test/resources/e2e/<group>/<scenario>/}
 * (issue #231: the SOURCE tree — never the maven-copied
 * {@code target/test-classes} tree, whose incremental copy never
 * deletes removed files and would keep renamed-away scenarios running
 * from a stale copy), validates the sidecar/directory pairing (the
 * orphan check — reading the source tree, so it checks git truth),
 * and asserts each scenario's pinned facts from its
 * {@code expected-facts.json} sidecar.
 *
 * <p>Every group — including service-loader — registers through directory
 * discovery; the temporary legacy method-to-fixture map used for the
 * count-neutral migration was removed once its duplicate entry was dropped
 * (PLAN-153 steps 3-4), so no group is exempt and a new scenario directory
 * can never be silently skipped.
 *
 * <p>SootUp scene lane: bounded heap and reduced parallelism in its own
 * surefire execution.
 */
@Tag("sootup")
class E2eScenarioSuiteTest {

  private static final String SIDECAR = "expected-facts.json";

  @TestFactory
  Stream<DynamicTest> scenarios() throws IOException {
    Path e2eRoot = e2eRoot();
    List<DynamicTest> tests = new ArrayList<>();
    try (Stream<Path> groups = Files.list(e2eRoot)) {
      for (Path group : groups.filter(Files::isDirectory).sorted().toList()) {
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
    List<String> compilerOptions = E2eFixtureSupport.fixtureCompilerOptions();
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
      case "quarkus-consume-event" ->
          E2eFixtureSupport.quarkusConsumeEventContext(scenarioId, fixtureRoot, classes);
      case "quarkus-observer" ->
          E2eFixtureSupport.quarkusObserverContext(scenarioId, fixtureRoot, classes);
      case "quarkus-scheduler" ->
          E2eFixtureSupport.quarkusSchedulerContext(scenarioId, fixtureRoot, classes);
      case "quarkus-event-bus" ->
          E2eFixtureSupport.quarkusEventBusContext(scenarioId, fixtureRoot, classes);
      case "spring" -> E2eFixtureSupport.springContext(scenarioId, fixtureRoot, classes);
      case "spring-binding-metadata" ->
          E2eFixtureSupport.springBindingMetadataContext(
              scenarioId, fixtureRoot, classes, sidecar.frameworkBindingMetadata());
      case "spring-listener" ->
          E2eFixtureSupport.springListenerContext(scenarioId, fixtureRoot, classes);
      case "spring-quartz" ->
          E2eFixtureSupport.springQuartzContext(scenarioId, fixtureRoot, classes);
      case "spring-webfn" ->
          E2eFixtureSupport.springWebFnContext(scenarioId, fixtureRoot, classes);
      case "generated" ->
          E2eFixtureSupport.generatedContext(scenarioId, fixtureRoot, classes,
              sidecar.includeGeneratedRoot());
      case "scoped" ->
          E2eFixtureSupport.scopedContext(scenarioId, fixtureRoot, classes,
              sidecar.contextScope());
      case "scope-mismatch" ->
          E2eFixtureSupport.scopeMismatchContext(scenarioId, fixtureRoot, classes);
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
        if (group == null || !group.getParent().equals(e2eRoot)) {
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
    // Issue #231: the SOURCE tree. The classpath copy under
    // target/test-classes is unread by design — process-test-resources
    // never deletes removed files, so a renamed/deleted upstream
    // scenario would otherwise keep executing from a stale copy with
    // its old expectations (observed on #224 after #214).
    return E2eFixtureSupport.e2eSourceRoot();
  }
}
