package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * S2b Phase B (PLAN-354 §5.1) — the FLAG-OFF arms of the b-cell
 * matrix: b2, b4, b6-off, b5-off. The suite's test methods run
 * CONCURRENTLY (junit-platform.properties), so a
 * {@code flpath.java.symbolindex} flip is safe only inside an
 * {@code @Isolated} + {@code SAME_THREAD} class — the
 * Jep512LaunchProtocolFlagOffTest precedent; the flag-ON cells and
 * their receipts live in FrameworkEntrypointFactsTest (b1/b3/b5/b6/
 * b7/b8/b9/b10/b11).
 *
 * <p>Every cell follows the plan's R7 flag hygiene: a FRESH root and
 * context per cell, the property saved and restored around the run
 * ({@code JSSI.of} reads the property per call; the arbiter memos are
 * keyed per scanner instance, so each cell's scanner is fresh too).
 *
 * <p>All four cells are keep-behavior PINS (the k353c/WsQ precedent):
 * they pin TODAY's textual-path verdicts, which the Phase-B GREEN must
 * preserve byte-identically for flag-off deployments (the DD-001
 * accepted consequence). Expected PASS pre- and post-fix.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class MirrorCompileErrorDegradationFlagOffTest {
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir
  Path temp;

  @BeforeEach
  void optOut() {
    System.setProperty(FLAG, "false");
  }

  @AfterEach
  void restoreFlag() {
    System.clearProperty(FLAG);
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /** The P0a fixture-local jakarta stubs (see FrameworkEntrypointFactsTest). */
  private static void writeJakartaStubs(Path root) throws IOException {
    write(root, "jakarta/inject/Inject.java", """
        package jakarta.inject;
        public \u0040interface Inject { }
        """);
    write(root, "jakarta/enterprise/context/ApplicationScoped.java", """
        package jakarta.enterprise.context;
        public \u0040interface ApplicationScoped { }
        """);
  }

  private SemanticCallFacts analyzeQuarkus(Path sourceRoot) {
    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("java21-quarkus")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  private static List<SemanticCallFacts.Fact> injections(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
  }

  /**
   * B2 (PLAN-354 §5.1 b2, keep-behavior PIN — the flag-off twin of
   * b1): with the mirror opted out, the COMPILED_ERRORS-shaped file
   * (an undefined symbol beside the wildcard {@code @Inject}) MINTS
   * through the TEXTUAL degradation path — flag-off deployments keep
   * TODAY's behavior byte-identically (the DD-001 accepted
   * consequence). Expected PASS pre- and post-fix; guards the GREEN
   * consult's degradation branch.
   */
  @Test
  void b2FlagOffErrorFileMintsThroughTheDegradationPath() throws IOException {
    Path root = temp.resolve("quarkus-b2flag-off-degradation/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB2.java", """
        package demo;
        public class WidgetB2 { }
        """);
    write(root, "demo/HostB2.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB2 {
          \u0040Inject WidgetB2 widget;
          int broken() { return undefinedSymbol(); }
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(1, injections.stream()
            .filter(item -> item.caller().contains("HostB2#widget")).count(),
        "flag-off: the mirror is absent — the textual degradation path "
            + "ADMITs exactly as today (byte-identical flag-off "
            + "behavior); facts: " + injections);
  }

  /**
   * B4 (PLAN-354 §5.1 b4, keep-behavior PIN — the flag-off twin of
   * b3): with the mirror opted out, the benign-escape shape (a
   * javac-clean file whose raw source carries an eligible JLS 3.3
   * escape) DECLINES through the ARMED textual guard — the
   * degradation layer keeps the fail-closed veto the mirror would
   * retire on COMPILED_CLEAN (probe P4b: escapePresent=true,
   * wildcardSimpleNameAdmitted=false). Expected PASS pre- and
   * post-fix.
   */
  @Test
  void b4FlagOffEscapeGuardStaysArmed() throws IOException {
    Path root = temp.resolve("quarkus-b4flag-off-escape-armed/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB4.java", """
        package demo;
        public class WidgetB4 { }
        """);
    write(root, "demo/HostB4.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB4 {
          int \\u0061ux = 1;
          \\u0040Inject WidgetB4 widget;
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("HostB4#widget")).count(),
        "flag-off: the escape fail-closed guard stays ARMED in "
            + "degradation — the benign-escape decline is today's "
            + "flag-off behavior, preserved byte-identically; facts: "
            + injections);
  }

  /**
   * B6-off (PLAN-354 §5.1 b6, flag-off arm): the escape battery
   * (k368/k369/k370 shapes) DECLINES with the mirror opted out —
   * the armed textual guards own the verdicts in degradation.
   * Expected PASS pre- and post-fix.
   */
  @Test
  void b6OffEscapeBatteryDeclinesUnderTheTextualGuards() throws IOException {
    Path root = temp.resolve("quarkus-b6off-escape-battery/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB6.java", """
        package demo;
        public class WidgetB6 { }
        """);
    write(root, "demo/Host368c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static x.Outer.\\u0049nject;
        \u0040ApplicationScoped
        public class Host368c {
          \u0040Inject WidgetB6 widget;
        }
        """);
    write(root, "demo/Host369c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \\u0069mport static x.Outer.Inject;
        \u0040ApplicationScoped
        public class Host369c {
          \u0040Inject WidgetB6 widget;
        }
        """);
    write(root, "demo/Host370c.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        import static x.Outer.\\u002f\\u002ac\\u002a\\u002fInject;
        \u0040ApplicationScoped
        public class Host370c {
          \u0040Inject WidgetB6 widget;
        }
        """);
    SemanticCallFacts facts = analyzeQuarkus(root);
    List<SemanticCallFacts.Fact> injections = injections(facts);
    assertEquals(0, injections.stream()
            .filter(item -> item.caller().contains("Host368c#")
                || item.caller().contains("Host369c#")
                || item.caller().contains("Host370c#")).count(),
        "flag-off: the armed textual guards own the escape-battery "
            + "declines in degradation; facts: " + injections);
  }

  /**
   * B5-off (PLAN-354 §5.1 b5, flag-off arm): with the mirror opted
   * out, the {@code javacCompileErrorDegradedFiles} section is
   * ABSENT — no mirror, no degradation rows (the section fires only
   * when the mirror reported errors; the #108 byte-identity class:
   * no output may gain a key). Expected PASS pre- and post-fix.
   */
  @Test
  void b5OffNoDegradationRowsWithoutTheMirror() throws IOException {
    Path root = temp.resolve("quarkus-b5off-no-rows/src/main/java");
    writeJakartaStubs(root);
    write(root, "demo/WidgetB5.java", """
        package demo;
        public class WidgetB5 { }
        """);
    write(root, "demo/HostB5.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.*;
        \u0040ApplicationScoped
        public class HostB5 {
          \u0040Inject WidgetB5 widget;
          int broken() { return undefinedSymbol(); }
        }
        """);
    Path out = Files.createTempFile("b5off", ".json");
    SemanticCallFactsJsonWriter.write(analyzeQuarkus(root), null, out);
    String json = Files.readString(out);
    assertFalse(json.contains("javacCompileErrorDegradedFiles"),
        "flag-off: no mirror, no degradation rows — the section key "
            + "stays ABSENT; json head: "
            + json.substring(0, Math.min(400, json.length())));
  }
}
