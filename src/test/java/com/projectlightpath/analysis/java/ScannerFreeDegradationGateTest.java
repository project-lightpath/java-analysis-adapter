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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * FIX batch M9 (the consolidated round, family D1 — bot 5045013073):
 * the compile-error degradation sweep's SCANNER GATE. A scanner-free
 * shape (BINARY_ARCHIVE input mode, a non-Spring framework, a
 * caller-supplied NON-BOUNDED model) read no scanner — but the sweep
 * called {@code JavacCompileErrorDegradation.files(context)}
 * unconditionally, which builds the javac mirror
 * ({@code JSSI.of(context)}) on shapes the class's own contract
 * declares row-free, and renders degradation rows for the context's
 * source files despite no scanner ever being constructed. The fix is
 * the null-guard ternary beside the declinedDeclarations sibling.
 *
 * <p>FIX_21 (round 2, bot 5048758205): the class is
 * {@code @Isolated} + {@code SAME_THREAD} (the JavacSourceSymbolIndexTest
 * / MirrorCompileErrorDegradationFlagOffTest precedent). The
 * CACHE-assertion cell below is the only check that detects a rebuilt
 * javac mirror for this context, and {@code JSSI.of} returns BEFORE
 * inserting into CACHE when the process-wide
 * {@code flpath.java.symbolindex} property reads "false" — other
 * tests set and restore that same property, and this class's
 * assertion would pass VACUOUSLY (pinning nothing) if one of those
 * writes landed during the run. Isolation removes the race.
 *
 * <p>Observable (probed): BINARY_ARCHIVE contexts are FORBIDDEN source
 * roots (AnalysisContextInputModeValidator), so no degradation ROW
 * can ever render on this shape — the discriminating observable is
 * the mirror BUILD itself: the reflection probe over
 * {@code JavacSourceSymbolIndex.CACHE} (WeakHashMap, context key; the
 * test holds the strong reference, so the key survives). Pre-fix the
 * unconditional {@code files(context)} call populated the cache with
 * an EMPTY-but-BUILT index (the class-contract contradiction and the
 * wasted javac pass); post-fix the cache holds NO entry. The JSON
 * assert rides along as the row-free pin.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
final class ScannerFreeDegradationGateTest {
  @TempDir Path temp;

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
            + "(the pre-fix unconditional JSSI.of(context) populated the "
            + "cache — the bot's class-contract contradiction)");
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
