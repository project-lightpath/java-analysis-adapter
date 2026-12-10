package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #154: a SOURCE_TREE run whose analysisScope includes none of the
 * declared source roots silently scanned zero sources — the diagnostic
 * contract that makes the skip visible.
 *
 * <p>Business level (AGENTS.md: incomplete scans must be visible; the
 * adapter feeds vulnerability attestation, so an empty source scan must
 * never look like a clean one): Z1/Z5/Z7 pin the emitted diagnostic,
 * Z2/Z3/Z8 pin the scan-global blast radius on service_loader promotion
 * (the {@code isUnique} diagnostics clause), Z4/Z6 pin non-firing and
 * non-downgrade controls. Lane convention (#206/#231 fold-in): the
 * five scene-building cells (Z1/Z4/Z5/Z6/Z7, the one-arg analyze
 * path) carry method-level {@code @Tag("sootup")} per the AGENTS
 * mixed-class convention; the cheap non-scene cells (Z2/Z3 two-arg
 * analyze, Z8 scanner-direct, Z9 builder) stay in the fast default
 * lane (their zero-roots firing-branch coverage is carried by the
 * untagged SceneFreeZeroRootsDiagnosticTest).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SourceTreeZeroRootsDiagnosticTest {
  private static final String CODE = "source_tree_zero_included_source_roots";

  @TempDir
  static Path temp;

  private Path repositoryRoot;
  private Path sourceRoot;
  private Path classes;
  private Path generatedRoot;
  private Path testRoot;

  @BeforeAll
  void compileFixture() throws IOException {
    repositoryRoot = Files.createTempDirectory(temp, "repo");
    sourceRoot = repositoryRoot.resolve("src/main/java");
    testRoot = repositoryRoot.resolve("src/test/java");
    generatedRoot = repositoryRoot.resolve("gen");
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
    Files.writeString(sourceRoot.resolve("demo/Other.java"),
        "package demo; class Other { void call() { new DefaultProvider().record(); } }\n");
    Files.writeString(services.resolve("demo.Provider"), "demo.DefaultProvider\n");
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "17",
        "-g", "-d", classes.toString(),
        sourceRoot.resolve("demo/Provider.java").toString(),
        sourceRoot.resolve("demo/DefaultProvider.java").toString(),
        sourceRoot.resolve("demo/App.java").toString(),
        sourceRoot.resolve("demo/Other.java").toString()));
  }

  private AnalysisContext.Builder baseBuilder() {
    return AnalysisContext.builder()
        .id("zero-roots-154")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("zero-roots-diagnostic-test")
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
  }

  private AnalysisContext mismatchContext() {
    return baseBuilder()
        .analysisScope(AnalysisContext.Scope.TEST)
        .inputMode(AnalysisContext.InputMode.SOURCE_TREE)
        .build();
  }

  private AnalysisContext controlContext() {
    return baseBuilder()
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .inputMode(AnalysisContext.InputMode.SOURCE_TREE)
        .build();
  }

  /** Z1: the mismatch emits exactly one diagnostic naming the cause per root. */
  @Tag("sootup")
  @Test
  void z1MismatchEmitsTheZeroRootsDiagnostic() {
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(mismatchContext());
    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().get(0);
    assertEquals(CODE, diagnostic.code());
    assertEquals("src/main/java", diagnostic.path());
    assertEquals("analysisScope TEST includes none of the 1 declared source roots"
        + " (src/main/java [PRODUCTION, included]);"
        + " zero source roots are included and the source-backed scan is empty",
        diagnostic.detail());
  }

  /** Z2: the diagnostic surfaces as fact evidence on a service_loader edge. */
  @Test
  void z2DiagnosticSurfacesOnServiceLoaderFactEvidence() {
    SemanticCallFacts facts = new JavaAnalysisAdapter()
        .analyze(mismatchContext(), graphWithServiceLoaderEdge());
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

  /** Z3 (behavior control): a matching scope keeps DEFINITE and emits nothing. */
  @Test
  void z3MatchingScopeControlStaysDefiniteWithNoDiagnostic() {
    SemanticCallFacts facts = new JavaAnalysisAdapter()
        .analyze(controlContext(), graphWithServiceLoaderEdge());
    assertTrue(facts.diagnostics().isEmpty(), facts.diagnostics().toString());
    SemanticCallFacts.Fact serviceFact = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .findFirst().orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, serviceFact.certainty(),
        serviceFact.toString());
  }

  /**
   * Z4: non-service_loader facts are not downgraded by the diagnostic —
   * the plain invokes fact stays DEFINITE and the source-attribution loss
   * keeps its pre-existing interface_dispatch POSSIBLE shape.
   */
  @Tag("sootup")
  @Test
  void z4NonServiceLoaderFactsAreNotDowngraded() {
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(mismatchContext());
    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
    SemanticCallFacts.Fact invokes = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("invokes")
            && fact.caller().equals("demo.Other#call")
            && fact.callee().equals("demo.DefaultProvider#record"))
        .findFirst().orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, invokes.certainty(), invokes.toString());
    SemanticCallFacts.Fact dispatch = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("interface_dispatch"))
        .findFirst().orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, dispatch.certainty(), dispatch.toString());
  }

  /** Z5: an unset input mode reads as SOURCE_TREE and fires identically. */
  @Tag("sootup")
  @Test
  void z5UnsetInputModeBehavesAsSourceTree() {
    AnalysisContext context = baseBuilder()
        .analysisScope(AnalysisContext.Scope.TEST)
        .build();
    assertEquals(AnalysisContext.InputMode.SOURCE_TREE, context.inputMode());
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
    assertEquals(CODE, facts.diagnostics().get(0).code());
  }

  /**
   * Z9 (implementation-review round 1, finding 1, disposition): a null
   * analysisScope cannot build — the requireNonNull in the
   * AnalysisContextAccessors constructor is the first link of the
   * SOURCE_ARCHIVE-unreachability chain the zero-roots javadoc relies on,
   * so the "analysisScope null" detail cell is unreachable by construction.
   * (baseBuilder never sets a scope, so the unset builder is the null case.)
   */
  @Test
  void z9NullScopeCannotBuild() {
    NullPointerException error = assertThrows(NullPointerException.class,
        baseBuilder()::build,
        "a context without an analysis scope must fail to build, never reach the scan");
    assertEquals("analysis scope", error.getMessage(),
        "the failure is the scope requireNonNull, not another unset field");
  }

  /** Z6: a matching root among the declared set means no diagnostic. */
  @Tag("sootup")
  @Test
  void z6MatchingRootAmongDeclaredRootsEmitsNoZeroRootsDiagnostic() {
    AnalysisContext context = baseBuilder()
        .analysisScope(AnalysisContext.Scope.TEST)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, false)
        .build();
    assertTrue(context.includedSourceRoots().stream()
        .anyMatch(root -> root.declaredPath().equals("src/test/java")));
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    assertFalse(facts.diagnostics().stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(CODE)),
        facts.diagnostics().toString());
  }

  /**
   * Z7 (plan review round 1, finding 1): an excluded generated root of the
   * matching scope still leaves the scan empty — the diagnostic fires and
   * the detail names the exclusion per root, never claiming no TEST root
   * exists.
   */
  @Tag("sootup")
  @Test
  void z7ExcludedGeneratedRootOfMatchingScopeFiresWithPerRootCause() {
    AnalysisContext context = baseBuilder()
        .analysisScope(AnalysisContext.Scope.TEST)
        .generatedSourceRoot("gen", generatedRoot,
            AnalysisContext.Scope.TEST, false, false)
        .build();
    assertTrue(context.includedSourceRoots().isEmpty());
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().get(0);
    assertEquals(CODE, diagnostic.code());
    assertEquals("analysisScope TEST includes none of the 2 declared source roots"
        + " (src/main/java [PRODUCTION, included], gen [TEST, excluded]);"
        + " zero source roots are included and the source-backed scan is empty",
        diagnostic.detail());
  }

  /**
   * Z8 (plan review round 2, finding 1): the isUnique diagnostics clause in
   * isolation — the same scan with one injected zero-roots diagnostic
   * (mirroring the production conversion in ProviderFactNormalizer) is the
   * only delta between DEFINITE and POSSIBLE.
   */
  @Test
  void z8InjectedDiagnosticAloneBlocksUniquePromotion() {
    AnalysisContext control = controlContext();
    CallEdge edge = serviceLoaderEdge();
    ServiceLoaderDescriptorScanner.Scan scan =
        ServiceLoaderDescriptorScanner.scan(control);
    SourceMetadataScanner scanner = new SourceMetadataScanner(control);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        ServiceLoaderDescriptorScanner.resolve(control, edge, scan, scanner).certainty());
    ServiceLoaderDescriptorScanner.Scan poisoned = scan.withAdditionalDiagnostics(
        List.of(new ServiceLoaderDescriptorScanner.Diagnostic(
            CODE, "src/main/java", "analysisScope TEST includes none of the"
            + " 1 declared source roots (src/main/java [PRODUCTION, included]);"
            + " zero source roots are included and the source-backed scan is empty")));
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        ServiceLoaderDescriptorScanner.resolve(control, edge, poisoned, scanner).certainty());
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
