package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * The compile-error degradation sweep's SCANNER GATE. A scanner-free
 * shape (BINARY_ARCHIVE input mode, a non-Spring framework, a
 * caller-supplied NON-BOUNDED model) reads no scanner — the sweep is
 * gated by the shared scanner's existence and must never build the
 * javac mirror for a context whose own contract declares it row-free.
 *
 * <p>The flag is pinned to an ENABLED value around the run and
 * restored verbatim after: under an inherited opt-out the index seam
 * returns before the cache insert and the cache assertion would pass
 * vacuously — the pin makes the insertion-exercising assertion
 * unconditional. The class is {@code @Isolated} + {@code SAME_THREAD}
 * because a concurrent property write from another class would race
 * the pin and the cache assertion.
 *
 * <p>The discriminating observable is the reflection probe over
 * {@code JavacSourceSymbolIndex.CACHE} (WeakHashMap, context key; the
 * test holds the strong reference): an unconditional
 * {@code files(context)} call populates the cache with an
 * EMPTY-but-BUILT index — the class-contract contradiction and the
 * wasted javac pass — so the cache must hold NO entry. The JSON
 * assert rides along as the row-free pin, and the
 * {@code declinedDeclarations} sibling gate stays empty.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class ScannerFreeDegradationGateTest {
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  private String incomingFlag;
  private String preTestFlag;

  /** Returns the incoming value; the lifecycle owns its own capture. */
  private static String pinEnabled() {
    String incoming = System.getProperty(FLAG);
    System.setProperty(FLAG, "true");
    return incoming;
  }

  /** Restores verbatim: null clears, a set value is restored. */
  private static void restore(String incoming) {
    if (incoming == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, incoming);
    }
  }

  @BeforeEach
  void pinEnabledBeforeEach() {
    preTestFlag = System.getProperty(FLAG);
    incomingFlag = pinEnabled();
  }

  /**
   * Restore-then-check: the flag reads its pre-test value after the
   * cell. The check basis is the pre-test record, captured before the
   * pin — a clobbered capture restores the wrong value and the check
   * fires.
   */
  @AfterEach
  void restoreAndCheck() {
    restore(incomingFlag);
    assertEquals(preTestFlag, System.getProperty(FLAG),
        "the flag must read its pre-test value after the cell");
  }

  @Test
  void scannerFreeShapeBuildsNoMirrorAndEmitsNoDegradationRows()
      throws IOException, ReflectiveOperationException {
    AnalysisContext context = AnalysisContext.builder()
        .id("scanner-free-degradation-gate")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("scanner-free-degradation-gate")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .inputMode(AnalysisContext.InputMode.BINARY_ARCHIVE)
        .dependencyClasspathRequired(false)
        .addDependencyClasspath(applicationJar())
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    MethodSymbol caller = new MethodSymbol("demo.App", "run", "()V");
    AnalysisGraph graph = new AnalysisGraph(
        List.of(), List.of(), Set.of("demo.App"), "SootUp", "3.0.1", 1, 1);
    FrameworkModel emptyModel = new FrameworkModel() {
      @Override
      public AnalysisContext.Framework framework() {
        return AnalysisContext.Framework.QUARKUS;
      }

      @Override
      public List<SemanticCallFacts.Fact> enrich(
          AnalysisContext selectedContext, AnalysisGraph ignored) {
        return List.of();
      }
    };
    SemanticCallFacts facts = new JavaAnalysisAdapter(
        new SootUpBaseGraphProvider(), emptyModel).analyze(context, graph);
    assertEquals(List.of(), facts.declinedDeclarations(),
        "the scanner-free shape's declined-declaration channel is empty "
            + "(the pre-existing sibling gate)");
    Path out = Files.createTempFile("scanner-free-degradation", ".json");
    SemanticCallFactsJsonWriter.write(facts, null, out);
    String json = Files.readString(out);
    assertFalse(json.contains("javacCompileErrorDegradedFiles"),
        "no degradation section on a scanner-free shape — the sweep is "
            + "gated by the shared scanner's existence; json head: "
            + json.substring(0, Math.min(300, json.length())));
    assertFalse(mirrorCachedFor(context),
        "the javac mirror was NEVER BUILT for the scanner-free context "
            + "(an unconditional files(context) call populates the cache — "
            + "the class-contract contradiction)");
  }

  /** An empty application jar satisfying BINARY_ARCHIVE's classpath validation. */
  private Path applicationJar() throws IOException {
    Path jar = temp.resolve("app.jar");
    try (java.util.zip.ZipOutputStream zip =
        new java.util.zip.ZipOutputStream(Files.newOutputStream(jar))) {
      zip.putNextEntry(new java.util.zip.ZipEntry("META-INF/"));
      zip.closeEntry();
    }
    return jar;
  }

  @SuppressWarnings("unchecked")
  private static boolean mirrorCachedFor(AnalysisContext context)
      throws ReflectiveOperationException {
    Field field = JavacSourceSymbolIndex.class.getDeclaredField("CACHE");
    field.setAccessible(true);
    Map<AnalysisContext, ?> cache = (Map<AnalysisContext, ?>) field.get(null);
    return cache.containsKey(context);
  }
}
