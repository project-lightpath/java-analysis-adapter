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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * K228 (#280 R15 T7, 4935586449 — Minor: spaced annotation residue in
 * observer TEXT keys). With the index OFF, a spaced qualified marker
 * {@code @jakarta . enterprise . event . Observes} is admitted as
 * {@code @Observes} (the occurrence seam's per-segment prefix), but the
 * parameter cleaner stripped only the compact prefix
 * ({@code @[A-Za-z_][\w.]*} removed exactly {@code @jakarta}), leaving
 * {@code . enterprise . event . Observes} in the parameter TYPE — the
 * base's textSignatureKey never matched the child's clean
 * {@code on(String e)} override, the suppression failed, and the base
 * was emitted as an inherited observer entrypoint it should not be.
 * GREEN: the strip uses the per-segment LINEAR form
 * ({@code @[A-Za-z_]\w*(?:\s*\.\s*[\w$]\w*)*} — never the bot's
 * {@code [\w.]*} form, which re-introduces the T8 backtracking class
 * on a hotter path). The class is the K211o index-off precedent shape
 * with the K231 T10-CORRECT save/restore pair, and every cell carries
 * a non-vacuity control (the base EMITS when no child overrides).
 * Mutation M53: revert the TextLayer19 strip → this cell reds.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class ObserverSpacedQualifiedTextKeyIndexOffTest {
  @TempDir Path temp;

  /** The saved incoming flag value (the K231 form). */
  private String savedIncoming;

  @BeforeEach
  void optOut() {
    savedIncoming = System.getProperty("flpath.java.symbolindex");
    System.setProperty("flpath.java.symbolindex", "false");
  }

  @AfterEach
  void restore() {
    if (savedIncoming == null) {
      System.clearProperty("flpath.java.symbolindex");
    } else {
      System.setProperty("flpath.java.symbolindex", savedIncoming);
    }
  }

  @Test
  void k228SpacedQualifiedObserverTextKeyMatchesOverride() throws IOException {
    // the RED arm: the spaced-qualified base observer, overridden
    // cleanly — the text keys must MATCH and the base must be
    // suppressed (pre-fix the residue kept them apart and the base
    // shipped a false inherited entrypoint).
    Path root = temp.resolve("quarkus-k228a/src/main/java");
    write(root, "demo/Base228.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public abstract class Base228 {
          void on(@jakarta . enterprise . event . Observes String e) { }
        }
        """);
    write(root, "demo/Child228.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child228 extends Base228 {
          void on(String e) { }
        }
        """);
    SemanticCallFacts facts = analyze(root);
    List<SemanticCallFacts.Fact> entrypoints = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().contains("Base228#on")
            || item.callee().contains("Child228#on"))
        .toList();
    assertEquals(0, entrypoints.size(),
        "the spaced-qualified base observer's TEXT key is CLEAN (the "
            + "per-segment strip removes the whole qualified name), so "
            + "the child's clean override MATCHES, the suppression "
            + "holds, and no inherited entrypoint ships (pre-fix the "
            + "residue `. enterprise . event . Observes' kept the keys "
            + "apart and the FALSE inherited entrypoint emitted — "
            + "4935586449); facts: " + facts.frameworkFacts());
    // the NON-VACUITY control: the same base WITHOUT an override
    // still emits through the witness channel.
    Path controlRoot = temp.resolve("quarkus-k228c/src/main/java");
    write(controlRoot, "demo/Base228.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public abstract class Base228 {
          void on(@jakarta . enterprise . event . Observes String e) { }
        }
        """);
    write(controlRoot, "demo/Child228.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child228 extends Base228 { }
        """);
    SemanticCallFacts control = analyze(controlRoot);
    List<SemanticCallFacts.Fact> controlEntrypoints =
        control.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().contains("Base228#on"))
            .toList();
    assertTrue(controlEntrypoints.size() >= 1,
        "the NON-VACUITY control: the spaced-qualified base observer "
            + "with NO override still EMITS (a bare-0 could otherwise "
            + "pass for an unrelated decline); facts: "
            + control.frameworkFacts());
  }

  private SemanticCallFacts analyze(Path sourceRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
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
            "quarkus-cdi-observer-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"));
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  private static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
