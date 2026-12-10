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
 * <p>This is a BEHAVIOR lane as run by {@code make java25-e2e}
 * (${@code jacoco.agent} stays pom-empty there). Since #230 the same
 * surefire execution also runs armed with the JaCoCo agent as the
 * coverage-measurement leg inside {@code make adapter-coverage}
 * (writing exec data for these cells into the mixed-JVM bundle);
 * {@code make java-lint} stays pinned to Temurin 17.0.21.1 (#64), and
 * this class asserts
 * no resolver behavior ({@code JavacResolverAccuracyTest} does not run under
 * 25 and gains no 25 baseline here).
 *
 * <p>Scope note (#165, L1): the instance-main fixture now asserts its
 * RECOGNITION — a POSSIBLE {@code framework_entrypoint} root under the
 * JEP 512 launch protocol (rule {@code jvm-launch-protocol-entrypoint}),
 * recognized from the javac index. Compact source files in the analysis
 * source root (L2-L4) are recognized the same way; the pre-#165 scanner
 * crash on such files is closed.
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
    // fixture's own sources. Issue #165 (L1, sanctioned by #164's
    // assertion-free design): the instance main is now RECOGNIZED — a
    // POSSIBLE framework_entrypoint root under the JEP 512 launch protocol.
    // Safety probe (2026-12-06, SA-F2): the isolated single-class,
    // zero-facts scene ran crash-free under bounded 2g/4g.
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
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);

    List<SemanticCallFacts.Fact> entrypoints = facts.frameworkFacts().stream()
        .filter(fact -> fact.relationshipType().equals("framework_entrypoint"))
        .filter(fact -> fact.callee().equals("demo.InstanceMain#main"))
        .toList();
    assertEquals(1, entrypoints.size(), facts.frameworkFacts().toString());
    SemanticCallFacts.Fact entrypoint = entrypoints.get(0);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, entrypoint.certainty());
    assertEquals("jvm-launch-protocol-entrypoint", entrypoint.modelRule());
    assertEquals(SemanticCallFacts.Status.EMITTED, entrypoint.status());
    assertEquals("main_declaration", entrypoint.evidence().get(0).kind());
    assertEquals(List.of("void main()"), entrypoint.evidence().get(0).symbols());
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

  // === Issue #165 (L2-L4): compact source files in the ANALYSIS root ===

  /**
   * L2: compact files in the analysis source root — with and without other
   * top-level members — no longer crash the scanner (the #164 gap) and are
   * RECOGNIZED as launch-protocol entrypoint roots from the javac index.
   */
  @Test
  void compactSourceFilesInAnalysisRootEmitEntrypointRoots() throws IOException {
    requireLaneJdk25();
    Path fixtureRoot = copyFixture("compact-analyze");
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    Path classes = fixtureRoot.resolve("target/classes");
    compileFixture(sourceRoot, classes);

    Launch compact = launch(classes, "Compact");
    assertEquals(0, compact.exitValue(), compact.output());
    assertMarkerLine(compact.output(), "compact-analyze-ok");
    Launch rich = launch(classes, "RichCompact");
    assertEquals(0, rich.exitValue(), rich.output());
    assertMarkerLine(rich.output(), "rich-compact-80");

    SemanticCallFacts facts = analyzeFixture(fixtureRoot, classes,
        "java25-e2e-compact-analyze");
    assertLaunchProtocolRoot(facts, "Compact#main", List.of("void main()"));
    assertLaunchProtocolRoot(facts, "RichCompact#main", List.of("void main(String[])"));
  }

  /**
   * L3: interaction — a compact file whose top-level main uses the Quarkus
   * runner spelling (canonical import; the fixture carries a stub at the
   * canonical FQN so it compiles without a Quarkus distribution) emits the
   * runner fact, not the plain launch-protocol one.
   */
  @Test
  void compactQuarkusRunnerMainEmitsRunnerFact() throws IOException {
    requireLaneJdk25();
    Path fixtureRoot = copyFixture("compact-quarkus");
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    Path classes = fixtureRoot.resolve("target/classes");
    compileFixture(sourceRoot, classes);

    SemanticCallFacts facts = analyzeFixture(fixtureRoot, classes,
        "java25-e2e-compact-quarkus");
    List<SemanticCallFacts.Fact> matches = facts.frameworkFacts().stream()
        .filter(fact -> fact.relationshipType().equals("framework_entrypoint"))
        .filter(fact -> fact.callee().equals("QuarkusCompact#main"))
        .toList();
    assertEquals(1, matches.size(), facts.frameworkFacts().toString());
    SemanticCallFacts.Fact entrypoint = matches.get(0);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, entrypoint.certainty());
    assertEquals("quarkus-main-runner", entrypoint.modelRule());
    assertEquals("jep512-quarkus", entrypoint.evidence().get(0).attributes().get("mechanism"));
    assertTrue(entrypoint.evidence().get(0).symbols().contains("Quarkus.run("),
        entrypoint.evidence().get(0).symbols().toString());
  }

  /**
   * L4: compact files with nested member types — main-first, type-first,
   * and local-class orderings — all route to the implicit class name and
   * emit the implicit-class root; nothing is attributed to the member type.
   */
  @Test
  void compactNestedTypeOrderingsEmitImplicitClassRoots() throws IOException {
    requireLaneJdk25();
    Path fixtureRoot = copyFixture("compact-nested");
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    Path classes = fixtureRoot.resolve("target/classes");
    compileFixture(sourceRoot, classes);

    SemanticCallFacts facts = analyzeFixture(fixtureRoot, classes,
        "java25-e2e-compact-nested");
    assertLaunchProtocolRoot(facts, "MainFirst#main", List.of("void main()"));
    assertLaunchProtocolRoot(facts, "TypeFirst#main", List.of("void main()"));
    assertLaunchProtocolRoot(facts, "LocalClass#main", List.of("void main()"));
    assertTrue(facts.frameworkFacts().stream()
            .filter(fact -> fact.relationshipType().equals("framework_entrypoint"))
            .noneMatch(fact -> fact.callee().contains("Helper")
                || fact.callee().contains("Sidekick") || fact.callee().contains("#L")),
        "the implicit class owns the root, never its member types; facts: "
            + facts.frameworkFacts());
  }

  /**
   * Issue #191 (ic3 residual, classic-arm side): a member type of an
   * implicit class owns its classic main fact under the binary name
   * javac compiles ({@code Nested$Helper.class} exists), distinct from a
   * same-named real top-level {@code Helper} — and the member main is
   * launchable by its binary name, proving the identity is real, not a
   * textual artifact. The implicit no-arg main keeps the launch root.
   */
  @Test
  void compactMemberTypeClassicMainUsesBinaryOwner() throws IOException {
    requireLaneJdk25();
    Path fixtureRoot = copyFixture("compact-member-classic");
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    Path classes = fixtureRoot.resolve("target/classes");
    compileFixture(sourceRoot, classes);

    assertTrue(Files.exists(classes.resolve("Nested$Helper.class")),
        "javac compiles the member type of the implicit class to its"
            + " binary name; class files: " + classes);
    assertTrue(Files.exists(classes.resolve("MemberLaunch$Helper.class")),
        "the launch-protocol member fixture compiles to its binary name"
            + " too; class files: " + classes);
    Launch member = launch(classes, "Nested$Helper");
    assertEquals(0, member.exitValue(), member.output());
    assertMarkerLine(member.output(), "nested-helper-classic-ok");

    SemanticCallFacts facts = analyzeFixture(fixtureRoot, classes,
        "java25-e2e-compact-member-classic");
    assertEquals(1, entrypointFacts(facts, "Nested$Helper#main",
        "jvm-main-entrypoint").size(), "facts: " + facts.frameworkFacts());
    assertEquals(1, entrypointFacts(facts, "Helper#main",
        "jvm-main-entrypoint").size(), "facts: " + facts.frameworkFacts());
    assertLaunchProtocolRoot(facts, "Nested#main", List.of("void main()"));
    // Plan review r1 finding 3: the launch-protocol arm newly resolves
    // the member owner through the same-file index lookup — the member's
    // instance no-arg main emits under its binary name.
    assertLaunchProtocolRoot(facts, "MemberLaunch$Helper#main",
        List.of("void main()"));
    assertLaunchProtocolRoot(facts, "MemberLaunch#main", List.of("void main()"));
  }

  /** The entrypoint facts for one callee and model rule. */
  private static List<SemanticCallFacts.Fact> entrypointFacts(
      SemanticCallFacts facts, String callee, String modelRule) {
    return facts.frameworkFacts().stream()
        .filter(fact -> fact.relationshipType().equals("framework_entrypoint"))
        .filter(fact -> fact.callee().equals(callee))
        .filter(fact -> fact.modelRule().equals(modelRule))
        .toList();
  }

  /** Runs the full analyze path over one copied fixture under release 25. */
  private SemanticCallFacts analyzeFixture(Path fixtureRoot, Path classes, String id) {
    AnalysisContext context = AnalysisContext.builder()
        .id(id)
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
    return new JavaAnalysisAdapter().analyze(context);
  }

  /** Asserts one POSSIBLE jvm-launch-protocol-entrypoint root with symbols. */
  private static void assertLaunchProtocolRoot(
      SemanticCallFacts facts, String callee, List<String> symbols) {
    List<SemanticCallFacts.Fact> matches = facts.frameworkFacts().stream()
        .filter(fact -> fact.relationshipType().equals("framework_entrypoint"))
        .filter(fact -> fact.callee().equals(callee))
        .toList();
    assertEquals(1, matches.size(), callee + "; facts: " + facts.frameworkFacts());
    SemanticCallFacts.Fact entrypoint = matches.get(0);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, entrypoint.certainty());
    assertEquals("jvm-launch-protocol-entrypoint", entrypoint.modelRule());
    assertEquals(SemanticCallFacts.Status.EMITTED, entrypoint.status());
    assertEquals("jep512", entrypoint.evidence().get(0).attributes().get("mechanism"));
    assertEquals(symbols, entrypoint.evidence().get(0).symbols());
  }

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
