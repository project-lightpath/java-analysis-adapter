package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * End-to-end JDK 25 behavior lane (issue #164, carved from #155 part 1).
 *
 * <p>Launchability proof: the pinned Temurin 25 ({@code make java25-e2e}
 * bootstraps it and runs this class in its own surefire execution) compiles
 * AND RUNS real Java 25 fixtures — the classic static main, a JEP 512
 * instance main, and a JEP 512 compact source file. The lane then runs the
 * adapter's full analyze path (the javac CHA) under 25 over the fixtures
 * that can enter it today: the classic-main fixture with full entrypoint
 * assertions, and the instance-main fixture assertion-free (CodeRabbit
 * round 1, CR-1) — compact source files never enter {@code analyze()}.
 *
 * <p>This is a BEHAVIOR lane only, never a measurement lane: {@code make
 * java-lint} stays pinned to Temurin 17.0.21.1 (#64), and this class asserts
 * no resolver behavior ({@code JavacResolverAccuracyTest} does not run under
 * 25 and gains no 25 baseline here).
 *
 * <p>Scope note (#165): instance-main and compact-source-file RECOGNITION is
 * deliberately not asserted — {@code isClassicMain} requires {@code public
 * static}, so an instance main emits no entrypoint fact today, and a compact
 * source file in the analysis source root makes the scanner throw
 * "Java source has no top-level type". Both gaps are recorded in
 * docs/plans/PLAN-164.md for #165; this lane asserts only what exists today,
 * so #165 is free to add recognition without editing this class.
 */
@Tag("java25")
class Java25EndToEndTest {

  @TempDir Path temp;

  @Test
  void classicMainCompilesRunsAndChaEmitsEntrypointRoot() throws IOException {
    requireLaneJdk25();
    Path fixtureRoot = copyFixture("run-and-analyze");
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    Path classes = fixtureRoot.resolve("target/classes");
    compileFixture(sourceRoot, classes);

    // Launchability: the classic protocol runs under 25.
    Launch classic = launch(classes, "demo.App");
    assertEquals(0, classic.exitValue(), classic.output());
    assertMarkerLine(classic.output(), "classic-static-main-ok");
    assertMarkerLine(classic.output(), "ping");

    // The javac CHA over the same sources under 25: the framework_entrypoint
    // root emits, and the call graph genuinely traverses the 25-compiled
    // classes (a DEFINITE invokes edge out of the root).
    AnalysisContext context = AnalysisContext.builder()
        .id("java25-e2e-run-and-analyze")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("java25-e2e")
        .javaRelease(25)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);

    List<SemanticCallFacts.Fact> entrypoints = facts.frameworkFacts().stream()
        .filter(fact -> fact.relationshipType().equals("framework_entrypoint"))
        .filter(fact -> fact.callee().equals("demo.App#main"))
        .toList();
    assertEquals(1, entrypoints.size(), facts.frameworkFacts().toString());
    SemanticCallFacts.Fact entrypoint = entrypoints.get(0);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, entrypoint.certainty());
    assertEquals("jvm-main-entrypoint", entrypoint.modelRule());
    assertEquals(SemanticCallFacts.Status.EMITTED, entrypoint.status());

    assertTrue(facts.providerFacts().stream()
        .anyMatch(fact -> fact.relationshipType().equals("invokes")
            && fact.caller().equals("demo.App#main")
            && fact.callee().equals("demo.Helper#ping")
            && fact.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        facts.providerFacts().toString());
  }

  @Test
  void instanceMainCompilesAndRuns() throws IOException {
    requireLaneJdk25();
    // Launchability: the instance main runs under 25.
    Path fixtureRoot = copyFixture("instance-main");
    Path classes = fixtureRoot.resolve("target/classes");
    compileFixture(fixtureRoot.resolve("src/main/java"), classes);

    Launch instanceMain = launch(classes, "demo.InstanceMain");
    assertEquals(0, instanceMain.exitValue(), instanceMain.output());
    assertMarkerLine(instanceMain.output(), "instance-main-ok");

    // CR-1 (CodeRabbit round 1): the javac CHA also runs under 25 over this
    // fixture's own sources. ASSERTION-FREE by design: instance-main
    // emission recognition is #165, so this deliberately asserts NOTHING
    // about the resulting facts — not even that none exist. The call's value
    // is that the full analyze path (SootUp scene + CHA) accepts JEP 512
    // instance-main sources under 25 without throwing; a throw here is a
    // loud, correct failure. Safety probe (2026-12-06, SA-F2): the isolated
    // single-class, zero-facts scene ran crash-free under bounded 2g/4g.
    AnalysisContext context = AnalysisContext.builder()
        .id("java25-e2e-instance-main")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("java25-e2e")
        .javaRelease(25)
        .repositoryRoot(fixtureRoot)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", fixtureRoot.resolve("src/main/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    new JavaAnalysisAdapter().analyze(context);
  }

  @Test
  void compactSourceFileCompilesAndRuns() throws IOException {
    requireLaneJdk25();
    // Launchability only, from a launch-only root: a compact source file in
    // the ANALYSIS source root makes the scanner throw today (the #165 gap),
    // so this fixture never enters analyze().
    Path fixtureRoot = copyFixture("compact-launch");
    Path classes = fixtureRoot.resolve("target/launch-classes");
    compileFixture(fixtureRoot.resolve("src/launch/java"), classes);

    Launch compact = launch(classes, "Compact");
    assertEquals(0, compact.exitValue(), compact.output());
    assertMarkerLine(compact.output(), "compact-source-ok");
  }

  /** One launched process: exit value plus combined stdout/stderr. */
  private record Launch(int exitValue, String output) {}

  /**
   * Hard guard, not an assumption: a silently mis-wired run (for example this
   * class executed under the 17 lane JVM) must fail loudly, because the
   * {@code --release 25} compilation below requires a 25 javac.
   */
  private static void requireLaneJdk25() {
    assertEquals(25, Runtime.version().feature(),
        "the java25-e2e lane must run under the pinned Temurin 25 "
            + "(make java25-e2e wires it; an IDE run under another JDK is a "
            + "misconfiguration, not a skip condition)");
  }

  private Launch launch(Path classes, String mainClass) throws IOException {
    Path javaBin = Path.of(System.getProperty("java.home"), "bin", "java");
    Process process;
    try {
      process = new ProcessBuilder(
          javaBin.toString(), "-cp", classes.toString(), mainClass)
          .redirectErrorStream(true)
          .start();
    } catch (IOException error) {
      throw new IOException("cannot launch " + mainClass + " with " + javaBin, error);
    }
    String output;
    try {
      // readAllBytes BEFORE waitFor: the child's (small) output is drained
      // first, so the pipe cannot fill and deadlock the wait.
      output = new String(process.getInputStream().readAllBytes());
      process.waitFor();
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      process.destroyForcibly();
      throw new IOException("interrupted while waiting for " + mainClass, error);
    } catch (IOException error) {
      process.destroyForcibly();
      throw new IOException("cannot read output of " + mainClass, error);
    }
    return new Launch(process.exitValue(), output);
  }

  /**
   * Asserts the marker appears as a whole line of the launched process's
   * combined output: exact whole-output equality would be brittle against
   * JVM stderr noise (for example a warning line after a Temurin re-pin),
   * while a plain contains() would accept the marker inside an error
   * message.
   */
  private static void assertMarkerLine(String output, String marker) {
    assertTrue(output.lines().anyMatch(marker::equals),
        "expected marker line \"" + marker + "\" in output: " + output);
  }

  private Path copyFixture(String fixture) throws IOException {
    // Lane-owned resource root (/java25-e2e), deliberately NOT under /e2e/:
    // E2eScenarioSuiteTest (#153) discovers every /e2e/<group>/<scenario>/
    // directory as a scenario requiring an expected-facts.json sidecar and
    // runs under the default (JDK 17) lane, where --release 25 fixtures
    // cannot compile.
    URL resource = getClass().getResource("/java25-e2e/" + fixture);
    assertFalse(resource == null, "missing java25 e2e fixture: " + fixture);
    assertEquals("file", resource.getProtocol(),
        "java25 e2e fixtures must be extracted classpath directories: " + resource);
    Path root;
    try {
      root = Path.of(resource.toURI()).toAbsolutePath().normalize();
    } catch (URISyntaxException error) {
      throw new IOException("cannot locate java25 e2e fixture " + fixture, error);
    }
    Path destination = temp.resolve(fixture);
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path source : paths.sorted().toList()) {
        Path target = destination.resolve(root.relativize(source).toString());
        if (Files.isDirectory(source, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
          Files.createDirectories(target);
        } else {
          Files.createDirectories(target.getParent());
          Files.copy(source, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
              java.nio.file.LinkOption.NOFOLLOW_LINKS);
        }
      }
    }
    return destination;
  }

  private static void compileFixture(Path sourceRoot, Path classes) throws IOException {
    Files.createDirectories(classes);
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      throw new IllegalStateException("a JDK compiler is required for the java25 e2e fixture");
    }
    try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, null)) {
      List<Path> sources;
      try (Stream<Path> paths = Files.walk(sourceRoot)) {
        sources = paths.filter(path -> path.toString().endsWith(".java")).sorted().toList();
      }
      assertFalse(sources.isEmpty(), "no sources under " + sourceRoot);
      boolean compiled = compiler.getTask(
          null,
          manager,
          null,
          List.of("--release", "25", "-d", classes.toString()),
          null,
          manager.getJavaFileObjectsFromPaths(sources)).call();
      assertTrue(compiled, "java25 e2e fixture compilation failed: " + sourceRoot);
    }
  }
}
