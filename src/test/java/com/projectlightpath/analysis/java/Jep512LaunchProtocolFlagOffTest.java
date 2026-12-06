package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Issue #165 J8: the JEP 512 launch-protocol arm is index-gated, so the
 * explicit {@code flpath.java.symbolindex=false} opt-out must silently
 * decline the launch-protocol facts while the TEXTUAL classic arm keeps
 * emitting (the flag-off bisection contract shared by every javac seam).
 *
 * <p>The system property is process-global and the default lane runs test
 * classes concurrently, so this class follows the established isolated
 * flag-writing shape ({@code JavacTypeShapeMigrationTest},
 * {@code JavacSymbolIndexDefaultOnTest}): {@link Isolated} +
 * {@link Execution @Execution}(SAME_THREAD) with a guaranteed
 * {@link AfterEach} restore. It deliberately does NOT live in
 * {@code FrameworkEntrypointFactsTest}.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class Jep512LaunchProtocolFlagOffTest {
  private final Path temp = Path.of(System.getProperty("java.io.tmpdir"),
      "jep512-flagoff-" + System.nanoTime());

  @BeforeEach
  void optOut() throws IOException {
    Files.createDirectories(temp);
    System.setProperty("flpath.java.symbolindex", "false");
  }

  @AfterEach
  void restore() {
    System.clearProperty("flpath.java.symbolindex");
  }

  /** J8: with the index off, the launch-protocol arm silently declines. */
  @Test
  void j8FlagOffDeclinesLaunchProtocolFacts() throws IOException {
    Path root = temp.resolve("src/main/java");
    write(root, "demo/InstanceNoArg.java", """
        package demo;
        public class InstanceNoArg {
          void main() { }
        }
        """);

    SemanticCallFacts facts = analyze(root, 25);
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .noneMatch(item -> item.callee().equals("demo.InstanceNoArg#main")),
        "the launch protocol is recognized from the javac index only;"
            + " facts: " + facts.frameworkFacts());
  }

  /** J8b: the textual classic arm is unaffected by the opt-out. */
  @Test
  void j8bFlagOffKeepsClassicMainFacts() throws IOException {
    Path root = temp.resolve("src/main/java");
    write(root, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) { }
        }
        """);

    SemanticCallFacts facts = analyze(root, 25);
    assertEquals(1,
        facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.App#main"))
            .count(),
        "the classic arm is textual and flag-independent; facts: "
            + facts.frameworkFacts());
  }

  private SemanticCallFacts analyze(Path sourceRoot, int release) {
    AnalysisContext context = AnalysisContext.builder()
        .id("jep512-flagoff")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(release)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
