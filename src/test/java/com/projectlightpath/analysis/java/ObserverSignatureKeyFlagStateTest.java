package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * The signature-key flag-state cells (#238 item 1, the owner-directed index-canonical key): the under-match residual of the inherited-
 * observer signature key narrows to the OPT-OUT/UN-CORRELATED set of
 * the javac index (`flpath.java.symbolindex`, default armed since
 * #66). The flag is JVM-global, so these cells cannot live in the
 * parallel FactsTest lane: the class is `@Isolated` +
 * `SAME_THREAD` (the `Jep512LaunchProtocolFlagOffTest` pattern) and
 * `@TestMethodOrder(MethodName.class)` — `SAME_THREAD` alone does
 * not fix method order (belt-and-braces only: the post-C7vvk
 * leak checks make the cells order-INDEPENDENT — each cell
 * catches its own restore breakage, so the mv15 receipt holds in
 * either method order).
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
@TestMethodOrder(MethodOrderer.MethodName.class)
class ObserverSignatureKeyFlagStateTest {

  @TempDir
  Path temp;

  /* The flag is JVM-global; save and restore the CALLER's setting in
   * each cell, never clear unconditionally. */
  @AfterEach
  void clearIndexFlag() {
    // No-op: each cell's try/finally handles save/restore
  }

  /**
   * K122 (PIN, the OPT-OUT partition; #238 item 1): with
   * `flpath.java.symbolindex=false` the key helper falls back to type
   * TEXT, the same-erasure respelling does NOT collide textually,
   * the witness stays, and BOTH registrations emit — the documented
   * under-match, now scoped to the opt-out/un-correlated arm.
   */
  @Test
  void k122OptOutRespellingResidualPinned() throws IOException {
    Path root = quarkusRoot("quarkus-k122/src/main/java");
    write(root, "demo/B122.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class B122 {
          void onEvt(@Observes String event) { }
        }
        """);
    write(root, "demo/C122.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class C122 extends B122 {
          @Override
          void onEvt(@Observes java.lang.String event) { }
        }
        """);

    String incoming = System.getProperty("flpath.java.symbolindex");
    System.setProperty("flpath.java.symbolindex", "false");
    try {
      SemanticCallFacts facts = analyze(root);
      assertEquals(1, entrypoints(facts, "demo.C122#onEvt").size(),
          "the child's own respelled override rides the direct arm; "
              + "facts: " + facts.frameworkFacts());
      assertEquals(1, entrypoints(facts, "demo.B122#onEvt").size(),
          "OPT-OUT: the text key cannot distinguish the respelling "
              + "from a genuine overload — the witness stays and "
              + "both emit, the documented residual of the opt-out/"
              + "un-correlated set; facts: " + facts.frameworkFacts());
    } finally {
      restore(incoming);
    }
    // The C7vvk leak check: compare the post-cleanup value with the
    // INCOMING value (null/unset included) — a broken restore fails
    // HERE, in the leaking cell itself, before K122b can mask the
    // pollution (K122b arms the flag explicitly, so it cannot see an
    // incoming leak).
    assertEquals(incoming, System.getProperty("flpath.java.symbolindex"),
        "the restore returns the INCOMING value exactly (unset/"
            + "false/true alike) — the C7vvk leak check; a failure "
            + "here means this cell leaks its opt-out state into "
            + "the JVM");
  }

  /**
   * K122b (the FLAG-ON canary; #238 item 1): as FactsTest's K116, in
   * this class so the pollution receipt (order-independent since the
   * C7vvk rework) has a fixed home: with the default (armed) index
   * the correlated members canonicalize, the respelling collides, and
   * the base declines while the child emits — the ArC-true partition
   * (the cell arms the flag explicitly and is the unconditional
   * canary; K116 in FactsTest is the assumption-gated twin).
   */
  @Test
  void k122bFlagOnRespellingCollidesCanonically() throws IOException {
    Path root = quarkusRoot("quarkus-k122b/src/main/java");
    write(root, "demo/B122b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class B122b {
          void onEvt(@Observes String event) { }
        }
        """);
    write(root, "demo/C122b.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public class C122b extends B122b {
          @Override
          void onEvt(@Observes java.lang.String event) { }
        }
        """);

    String incoming = System.getProperty("flpath.java.symbolindex");
    System.setProperty("flpath.java.symbolindex", "true");
    try {
      SemanticCallFacts facts = analyze(root);
      assertEquals(1, entrypoints(facts, "demo.C122b#onEvt").size(),
          "the child's override rides the direct arm; facts: "
              + facts.frameworkFacts());
      assertEquals(0, entrypoints(facts, "demo.B122b#onEvt").size(),
          "FLAG-ON (the default): the index's canonical key collides "
              + "the respelling — the base declines (the mv15 canary); "
              + "facts: " + facts.frameworkFacts());
    } finally {
      restore(incoming);
    }
    // #238 seed S2
    // ARMS the flag itself (the default-on canary must not depend on
    // the incoming JVM state — which is also why it cannot detect an
    // incoming leak, and why the leak check lives in K122's own
    // cell); leak detection HERE covers THIS cell's own restore.
    assertEquals(incoming, System.getProperty("flpath.java.symbolindex"),
        "the restore returns the INCOMING value exactly (unset/"
            + "false/true alike) — the C7vvk leak check for this "
            + "cell's own cleanup");
  }

  private static void restore(String saved) {
    if (saved == null) {
      System.clearProperty("flpath.java.symbolindex");
    } else {
      System.setProperty("flpath.java.symbolindex", saved);
    }
  }

  private Path quarkusRoot(String relative) {
    return temp.resolve(relative);
  }

  private SemanticCallFacts analyze(Path sourceRoot) throws IOException {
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
        .provenance(AnalysisContext.Provenance.forTesting());
    for (AnalysisContext.FrameworkMetadata item : List.of(new AnalysisContext.FrameworkMetadata(
        "quarkus-cdi-observer-annotations",
        "source_annotations",
        AnalysisContext.MetadataStatus.OBSERVED,
        "src/main/java"))) {
      builder.frameworkMetadata(item);
    }
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  private static List<SemanticCallFacts.Fact> entrypoints(
      SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  private static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
