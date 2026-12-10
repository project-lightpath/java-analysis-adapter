package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #205 / PLAN-205-206 COVERAGE_205_01: a DEFAULT-lane (JaCoCo-
 * measured, no SootUp scene) measurement of the zero-roots firing branch
 * of {@link AdapterScanDiagnostics} and its service_loader evidence
 * conversion. The pre-#205 C9/C9b cells were the only default-lane
 * measurers of {@code source_tree_zero_included_source_roots}; the #205
 * fix removes the accidental scope mismatch they ran through, so this
 * class restores the measurement deliberately: the full Z2/Z3 fixture
 * shape from {@code SourceTreeZeroRootsDiagnosticTest} (in-JVM javac
 * compile, real META-INF/services, frameworkMetadata — the DEFINITE
 * control needs {@code isUnique}'s callSiteBound/exactly-one-provider/
 * classpathBacked conditions), with the graph HAND-BUILT so the two-arg
 * {@code analyze(context, graph)} path never touches
 * {@code SootUpBaseGraphProvider} — a scene would put this class in the
 * sootup lane by the AGENTS convention.
 *
 * <p>Pins existing correct behavior (measurement restore, not a new
 * contract — the behavioral contract is SourceTreeZeroRootsDiagnostic
 * Test's); red-first does not apply.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SceneFreeZeroRootsDiagnosticTest {
  private static final String CODE = "source_tree_zero_included_source_roots";

  @TempDir
  static Path temp;

  private Path repositoryRoot;
  private Path sourceRoot;
  private Path classes;

  @BeforeAll
  void compileFixture() throws IOException {
    repositoryRoot = Files.createTempDirectory(temp, "repo");
    sourceRoot = repositoryRoot.resolve("src/main/java");
    Path services = repositoryRoot.resolve("src/main/resources/META-INF/services");
    classes = repositoryRoot.resolve("classes");
    Files.createDirectories(sourceRoot.resolve("demo"));
    Files.createDirectories(services);
    Files.createDirectories(classes);
    Files.writeString(sourceRoot.resolve("demo/Provider.java"),
        "package demo; public interface Provider { void record(); }\n");
    Files.writeString(sourceRoot.resolve("demo/DefaultProvider.java"),
        "package demo; public final class DefaultProvider implements Provider"
            + " { public void record() { } }\n");
    Files.writeString(sourceRoot.resolve("demo/App.java"),
        "package demo;\nimport java.util.ServiceLoader;\n"
            + "class App { void run() { ServiceLoader.load(Provider.class)"
            + ".findFirst().ifPresent(p -> p.record()); } }\n");
    Files.writeString(services.resolve("demo.Provider"), "demo.DefaultProvider\n");
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "--release", "17", "-g", "-d", classes.toString(),
        sourceRoot.resolve("demo/Provider.java").toString(),
        sourceRoot.resolve("demo/DefaultProvider.java").toString(),
        sourceRoot.resolve("demo/App.java").toString()));
  }

  private AnalysisContext.Builder baseBuilder() {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("scene-free-zero-roots-205")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("scene-free-zero-roots-test")
        .javaRelease(17)
        .repositoryRoot(repositoryRoot)
        .applicationClasses(classes)
        .selectedProfile("test")
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "service-loader-resources", "service_loader_descriptor",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/resources/META-INF/services"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    // inputMode unset on purpose: unset READS as SOURCE_TREE, the fire path.
    return builder;
  }

  /**
   * The mismatch arm: TEST analysisScope over one PRODUCTION declared
   * root — the firing branch emits the diagnostic, and the diagnostic
   * surfaces as fact evidence on the (hand-supplied) service_loader
   * edge.
   */
  @Test
  void mismatchEmitsTheDiagnosticOnTheFactsAndServiceLoaderEvidence() {
    AnalysisContext mismatch = baseBuilder()
        .analysisScope(AnalysisContext.Scope.TEST)
        .build();
    assertTrue(mismatch.includedSourceRoots().isEmpty(),
        "the mismatch fixture is the firing precondition");
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(mismatch, graphWithServiceLoaderEdge());

    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().get(0);
    assertEquals(CODE, diagnostic.code());
    assertEquals("src/main/java", diagnostic.path());
    assertEquals("analysisScope TEST includes none of the 1 declared source roots"
        + " (src/main/java [PRODUCTION, included]);"
        + " zero source roots are included and the source-backed scan is empty",
        diagnostic.detail());

    SemanticCallFacts.Fact serviceFact = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .findFirst().orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, serviceFact.certainty(),
        serviceFact.toString());
    assertTrue(serviceFact.evidence().stream().anyMatch(evidence ->
            evidence.kind().equals("service_loader_scan_diagnostic")
                && CODE.equals(evidence.attributes().get("diagnosticCode"))),
        serviceFact.evidence().toString());
  }

  /**
   * The control arm: matching PRODUCTION scope over the same fixture and
   * the same hand-built graph keeps the service_loader fact DEFINITE and
   * emits nothing — both arms of the firing predicate stay measured.
   */
  @Test
  void matchingScopeControlStaysDefiniteWithNoDiagnostic() {
    AnalysisContext control = baseBuilder()
        .inputMode(AnalysisContext.InputMode.SOURCE_TREE)
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(control, graphWithServiceLoaderEdge());

    assertTrue(facts.diagnostics().isEmpty(), facts.diagnostics().toString());
    SemanticCallFacts.Fact serviceFact = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .findFirst().orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, serviceFact.certainty(),
        serviceFact.toString());
  }

  private AnalysisGraph graphWithServiceLoaderEdge() {
    return new AnalysisGraph(List.of(serviceLoaderEdge()), List.of(),
        Set.of("demo.App", "demo.DefaultProvider"), "SootUp", "3.0.1", 1, 1);
  }

  private CallEdge serviceLoaderEdge() {
    return new CallEdge(
        new MethodSymbol("demo.App", "run", "()V"),
        new MethodSymbol("demo.DefaultProvider", "record", "()V"),
        3,
        "src/main/java/demo/App.java",
        SemanticCallFacts.Certainty.DEFINITE,
        "service_loader");
  }
}
