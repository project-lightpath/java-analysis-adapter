package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #207, scene lane: the missing-declared-root diagnostic on the
 * ONE-ARG analyze path (real SootUp graph), where the silent skip the
 * diagnostic reports actually happens ({@code
 * SourceMetadataScannerState.files} continues the non-directory root).
 * Everything the coverage denominator can measure lives untagged in
 * {@code SourceTreeMissingRootDiagnosticTest}; this class holds only the
 * cells that need the scene: the degrade-not-empty contract (the
 * surviving included root still contributes facts) and the end-to-end
 * clean control.
 */
@Tag("sootup")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SourceTreeMissingRootSceneTest {
  private static final String CODE = "source_tree_missing_declared_root";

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
        .id("missing-root-scene-207")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("missing-root-scene-test")
        .javaRelease(17)
        .repositoryRoot(repositoryRoot)
        .applicationClasses(classes)
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .inputMode(AnalysisContext.InputMode.SOURCE_TREE)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "service-loader-resources", "service_loader_descriptor",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/resources/META-INF/services"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
  }

  /**
   * S1: on the real graph, one missing included root is diagnosed AND the
   * surviving root still contributes — the scan degrades, never empties
   * silently. Without the diagnostic this context produced a clean run
   * over the surviving root alone: the missing root's absence was the
   * invisible part.
   */
  @Test
  void s1MissingRootIsDiagnosedWhileSurvivingRootContributes() {
    AnalysisContext context = baseBuilder()
        .sourceRoot("src/typo/java", repositoryRoot.resolve("src/typo/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().stream()
        .filter(item -> item.code().equals(CODE)).findFirst()
        .orElseThrow(() -> new AssertionError(facts.diagnostics().toString()));
    assertEquals("src/typo/java", diagnostic.path());
    assertTrue(facts.providerFacts().stream()
            .anyMatch(fact -> fact.relationshipType().equals("invokes")
                && fact.caller().equals("demo.Other#call")
                && fact.callee().equals("demo.DefaultProvider#record")),
        "the surviving root's facts keep the degrade-not-empty contract: "
            + facts.providerFacts());
    // CodeRabbit on PR #225: the invokes edge above is bytecode-derived
    // (compiled classes) and survives a source-walker regression of the
    // surviving root. The SOURCE-BACKED observation is the service_loader
    // resolution: providerEligibilityBasis=source is answered by the
    // javac index over the WALKED files (ServiceLoaderProviderEligibility
    // .eligibility: index arm first, classfile fall-back), so it can only
    // read "source" if the surviving root's files were actually walked.
    SemanticCallFacts.Fact serviceLoader = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .findFirst().orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertTrue(serviceLoader.evidence().stream().anyMatch(evidence ->
            evidence.kind().equals("service_loader_resolution")
                && "source".equals(
                    evidence.attributes().get("providerEligibilityBasis"))
                && evidence.attributes().containsKey("serviceType")),
        "the surviving root must still answer eligibility from SOURCE: "
            + serviceLoader.evidence());
  }

  /** S2 (control): the present-roots context stays clean end to end. */
  @Test
  void s2AllRootsPresentIsCleanEndToEnd() {
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(baseBuilder().build());
    assertTrue(facts.diagnostics().isEmpty(), facts.diagnostics().toString());
    assertTrue(facts.providerFacts().stream()
            .anyMatch(fact -> fact.relationshipType().equals("service_loader")),
        facts.providerFacts().toString());
  }
}
