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
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/**
 * K211o (PLAN-243-CR3-R13 item A, thread 4923679881 — the observer
 * COMPOSITION arm of the post-name-dimension fix): with the index OFF
 * (the thread's own scenario — index-ON, javac correlation
 * distinguishes the methods and the cell is green pre-pick), a
 * witnessed observer base declaring {@code on(@Observes
 * Foo<TAB>x[])} and a child overriding {@code on(Foo x)} collapse to
 * the SAME textSignatureKey pre-fix (InheritedObserverScanning:702-712
 * keys on the TYPE only; the declarator-side {@code []} ranks stay on
 * the NAME token), the child suppresses the base witness, and the
 * inherited observer entrypoint disappears. Post-fix the keys differ
 * (Foo[] vs Foo) and the entrypoint survives. The dedicated-class
 * index-off shape (the WitnessedGenericBoundIndexOffTest /
 * Jep512LaunchProtocolFlagOffTest precedent): {@code setProperty}
 * flips the flag JVM-WIDE under the parallel config, so the cell
 * lives in its OWN {@link Isolated} {@link Execution @Execution}
 * (SAME_THREAD) class with a guaranteed {@link AfterEach} restore —
 * never inside {@code FrameworkEntrypointFactsTest}.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class ObserverTabArrayDimensionsIndexOffTest {
  @TempDir Path temp;

  /** The saved incoming flag value (K231, 4935586493). */
  private String savedIncoming;

  @BeforeEach
  void optOut() {
    // K231 (4935586493): save the incoming value first — the restore
    // must return it (clear only if initially absent), never destroy
    // an operator's -Dflpath.java.symbolindex setting.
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

  /**
   * K231 (#280 R15 T10, 4935586493 — the C7vvk leak check for THIS
   * class's save/restore pair, run with a planted incoming "false"
   * to reproduce the bug shape: a JVM started with
   * -Dflpath.java.symbolindex=false). GREEN: the pair saves the
   * previous property value and restores it (clear only if
   * initially absent — the ObserverSignatureKeyFlagStateTest
   * precedent's null-safe helper form). Pre-fix the unconditional
   * clearProperty in restore() destroyed the operator's setting —
   * RED by run here. The cell's own cleanup re-drives the pair with
   * the TRUE incoming before returning (null-safe), so the pin can
   * never leak the planted "false" JVM-wide.
   */
  @Test
  void k231RestoreReturnsTheIncomingValue() {
    // The class's @BeforeEach has ALREADY saved the JVM's true
    // incoming (and set the opt-out) by the time any cell body runs —
    // the TRUE incoming is the savedIncoming field, never a fresh
    // getProperty (which reads the @BeforeEach's own write).
    String trueIncoming = savedIncoming;
    // plant the bug shape: simulate a JVM started with
    // -Dflpath.java.symbolindex=false
    System.setProperty("flpath.java.symbolindex", "false");
    optOut();
    restore();
    assertEquals("false", System.getProperty("flpath.java.symbolindex"),
        "the restore returns the INCOMING value (unset/false/true alike) "
            + "— the C7vvk leak check; a failure here means this class "
            + "leaks its opt-out state into the JVM and destroys an "
            + "operator's -Dflpath.java.symbolindex=false (pre-fix the "
            + "unconditional clearProperty did exactly that — 4935586493)");
    // null-safe re-drive with the TRUE incoming THROUGH THE PAIR (the
    // precedent's form, REV-4 round-3 finding 5): a bare restore of
    // trueIncoming would leave savedIncoming pointing at the PLANTED
    // value, and the class @AfterEach would re-leak it — the exact
    // leak class this pin guards. Re-driving the pair makes the
    // saved field consistent with the true incoming again.
    if (trueIncoming == null) {
      System.clearProperty("flpath.java.symbolindex");
    } else {
      System.setProperty("flpath.java.symbolindex", trueIncoming);
    }
    optOut();
    restore();
    assertEquals(trueIncoming, System.getProperty("flpath.java.symbolindex"),
        "the re-drive returns the TRUE incoming (this cell's own "
            + "cleanup — the C7vvk leak check for the cleanup itself)");
  }

  @Test
  void k211oTabArrayObserverKeyCollidesTextually() throws IOException {
    Path root = temp.resolve("quarkus-k211o/src/main/java");
    write(root, "demo/Foo211.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Foo211 { }
        """);
    write(root, "demo/Base211o.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.enterprise.event.Observes;
        @ApplicationScoped
        public abstract class Base211o {
          void on(@Observes Foo211\tx[]) { }
        }
        """);
    write(root, "demo/Child211o.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        public class Child211o extends Base211o {
          void on(Foo211 x) { }
        }
        """);
    SemanticCallFacts facts = analyze(root);
    List<SemanticCallFacts.Fact> entrypoints = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().contains("Base211o#on")
            || item.callee().contains("Child211o#on"))
        .toList();
    assertTrue(entrypoints.stream()
            .anyMatch(item -> item.callee().contains("Base211o#on")),
        "the tab-array base observer's key must DIFFER from the scalar "
            + "child override (Foo[] vs Foo) post-fix, so the base "
            + "witness is NOT suppressed and the inherited entrypoint "
            + "survives the TEXT fallback (pre-fix the identical "
            + "textSignatureKey suppressed the base and the entrypoint "
            + "disappeared — 4923679881); facts: " + facts.frameworkFacts());
    assertEquals(1, entrypoints.size(),
        "exactly one entrypoint for the base observer (non-vacuity); "
            + "facts: " + facts.frameworkFacts());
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
