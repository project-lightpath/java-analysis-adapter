package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * Issue #207: a declared, included, scope-matching source root whose path
 * is not a directory on disk silently scanned zero of its sources — the
 * diagnostic contract that makes the skip visible. Sibling of the #154
 * zero-roots diagnostic ({@code SourceTreeZeroRootsDiagnosticTest}): #154
 * covers "the scope includes none of the declared roots"; this class
 * covers "the root is included and matching but does not exist on disk".
 *
 * <p>Diagnostics are computed in {@code enrich} from the context alone, so
 * every cell here drives the TWO-ARG analyze path with a prebuilt graph
 * ({@code AnalysisGraph.empty()} unless a fact is asserted) — no SootUp
 * scene, which keeps the class in the default surefire execution under
 * the JaCoCo agent (plan-review finding 1: the sootup execution is
 * outside the coverage denominator). The one scene-earning cell (the
 * surviving root still contributing on the real graph) lives in
 * {@code SourceTreeMissingRootSceneTest}.
 *
 * <p>Business level (AGENTS.md: any path that silently skips a declared
 * input is a defect — a typo'd, not-yet-generated, or symlinked root
 * must never look like a clean run): R1/R2/R7/R8/R9/R10/R11/R12/R13 pin
 * the emitted diagnostic (missing path, present-as-file, unset mode
 * reads as SOURCE_TREE, one diagnostic per missing root in the
 * {@code SemanticCallFacts} canonical (code, path, detail) sort — see
 * R14, required and generated flags never gate, absolute declaredPath is
 * echoed to its caller, any symlink at the root path counts as missing
 * because the walk never follows a link start); R14 pins the cross-kind
 * canonical order; R4 pins the scan-global blast radius on
 * service_loader promotion (the {@code isUnique} diagnostics clause);
 * R3/R5/R6/R15 pin non-firing controls (all-present, out-of-scope,
 * excluded, transpose).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SourceTreeMissingRootDiagnosticTest {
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
    Files.writeString(services.resolve("demo.Provider"), "demo.DefaultProvider\n");
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "17",
        "-g", "-d", classes.toString(),
        sourceRoot.resolve("demo/Provider.java").toString(),
        sourceRoot.resolve("demo/DefaultProvider.java").toString(),
        sourceRoot.resolve("demo/App.java").toString()));
  }

  private AnalysisContext.Builder baseBuilder() {
    return baseBuilder(/* setInputMode= */ true);
  }

  /**
   * REVIEW_207_1: the R7 cell needs the mode genuinely UNSET, and the
   * builder rejects null, so the shared fixture carries the flag rather
   * than each cell reconstructing the builder.
   */
  private AnalysisContext.Builder baseBuilder(boolean setInputMode) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("missing-root-207")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("missing-root-diagnostic-test")
        .javaRelease(17)
        .repositoryRoot(repositoryRoot)
        .applicationClasses(classes)
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "service-loader-resources", "service_loader_descriptor",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/resources/META-INF/services"))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    if (setInputMode) {
      builder.inputMode(AnalysisContext.InputMode.SOURCE_TREE);
    }
    return builder;
  }

  private SemanticCallFacts missingRootFacts(Path path, String declaredPath) {
    AnalysisContext context = baseBuilder()
        .sourceRoot(declaredPath, path, AnalysisContext.Scope.PRODUCTION, false)
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  private List<SemanticCallFacts.Diagnostic> diagnosticsFor(
      String declaredPath, Path path) {
    return missingRootFacts(path, declaredPath).diagnostics().stream()
        .filter(diagnostic -> diagnostic.code().equals(CODE)).toList();
  }

  /** R1: a missing matching-scope included root is visible, per root. */
  @Test
  void r1MissingMatchingScopeRootEmitsTheDiagnostic() {
    SemanticCallFacts facts = missingRootFacts(
        repositoryRoot.resolve("src/typo/java"), "src/typo/java");
    List<SemanticCallFacts.Diagnostic> missing = facts.diagnostics().stream()
        .filter(diagnostic -> diagnostic.code().equals(CODE)).toList();
    assertEquals(1, missing.size(), facts.diagnostics().toString());
    assertEquals("src/typo/java", missing.get(0).path());
    assertEquals("declared source root src/typo/java [PRODUCTION, included]"
            + " is not a directory on disk (required=false);"
            + " its sources are excluded from the scan",
        missing.get(0).detail());
  }

  /** R2: a root path that IS a regular file is the same silent-skip cell. */
  @Test
  void r2RootPathPresentAsFileEmitsTheDiagnostic() throws IOException {
    Path fileRoot = repositoryRoot.resolve("src/main/as-file");
    Files.writeString(fileRoot, "not a directory\n");
    assertTrue(diagnosticsFor("src/main/as-file", fileRoot).stream()
            .anyMatch(diagnostic -> diagnostic.path().equals("src/main/as-file")),
        "a present non-directory root must be diagnosed as missing");
  }

  /**
   * R3 (control): all included roots present — no diagnostic, and the
   * prebuilt service_loader edge keeps DEFINITE.
   */
  @Test
  void r3AllRootsPresentKeepsDefiniteWithNoDiagnostic() {
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(baseBuilder().build(), graphWithServiceLoaderEdge());
    assertTrue(facts.diagnostics().isEmpty(), facts.diagnostics().toString());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, serviceLoaderFact(facts).certainty(),
        serviceLoaderFact(facts).toString());
  }

  /** R4: the diagnostic downgrades service_loader promotion for the scan. */
  @Test
  void r4DiagnosticDowngradesServiceLoaderPromotion() {
    AnalysisContext context = baseBuilder()
        .sourceRoot("src/typo/java", repositoryRoot.resolve("src/typo/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, graphWithServiceLoaderEdge());
    SemanticCallFacts.Fact serviceFact = serviceLoaderFact(facts);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, serviceFact.certainty(),
        serviceFact.toString());
    assertTrue(serviceFact.evidence().stream().anyMatch(evidence ->
            evidence.kind().equals("service_loader_scan_diagnostic")
                && CODE.equals(evidence.attributes().get("diagnosticCode"))),
        serviceFact.evidence().toString());
  }

  /** R5 (control): an out-of-scope missing root does not fire here. */
  @Test
  void r5OutOfScopeMissingRootDoesNotFire() {
    AnalysisContext context = baseBuilder()
        .sourceRoot("src/test/java", repositoryRoot.resolve("src/test/java"),
            AnalysisContext.Scope.TEST, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertFalse(facts.diagnostics().stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(CODE)),
        facts.diagnostics().toString());
  }

  /** R6 (control): an excluded generated root missing on disk does not fire. */
  @Test
  void r6ExcludedGeneratedRootMissingDoesNotFire() {
    AnalysisContext context = baseBuilder()
        .generatedSourceRoot("gen", repositoryRoot.resolve("gen"),
            AnalysisContext.Scope.PRODUCTION, false, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertFalse(facts.diagnostics().stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(CODE)),
        facts.diagnostics().toString());
  }

  /** R7: an UNSET input mode reads as SOURCE_TREE and fires identically. */
  @Test
  void r7UnsetInputModeBehavesAsSourceTree() {
    AnalysisContext context = baseBuilder(/* setInputMode= */ false)
        .sourceRoot("src/typo/java", repositoryRoot.resolve("src/typo/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    assertEquals(AnalysisContext.InputMode.SOURCE_TREE, context.inputMode());
    // REVIEW_207_1: the mode is genuinely unset - this assertion makes the
    // cell unable to regress into the explicit-mode path.
    assertNull(context.explicitInputMode(), context.toString());
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
    assertEquals(CODE, facts.diagnostics().get(0).code());
  }

  /**
   * R8: two missing application roots yield two diagnostics. The
   * consumer-observable order is the {@code SemanticCallFacts} canonical
   * (code, path, detail) sort — see R14's empirical note — so this
   * deliberately-declared a<b pair pins cardinality and per-root
   * emission, not emission order.
   */
  @Test
  void r8TwoMissingApplicationRootsYieldTwoDiagnosticsInOrder() {
    AnalysisContext context = baseBuilder()
        .sourceRoot("src/a/java", repositoryRoot.resolve("src/a/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .sourceRoot("src/b/java", repositoryRoot.resolve("src/b/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(List.of("src/a/java", "src/b/java"),
        facts.diagnostics().stream()
            .filter(diagnostic -> diagnostic.code().equals(CODE))
            .map(SemanticCallFacts.Diagnostic::path).toList(),
        facts.diagnostics().toString());
  }

  /**
   * R9: a REQUIRED root missing fires too — the required flag rides in the
   * detail but never gates the diagnostic.
   */
  @Test
  void r9RequiredRootMissingStillFires() {
    AnalysisContext context = baseBuilder()
        .sourceRoot("src/missing/java", repositoryRoot.resolve("src/missing/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().stream()
        .filter(item -> item.code().equals(CODE)).findFirst()
        .orElseThrow(() -> new AssertionError(facts.diagnostics().toString()));
    assertTrue(diagnostic.detail().contains("(required=true)"), diagnostic.detail());
  }

  /**
   * R10 (plan-review finding 4): an INCLUDED generated root missing on
   * disk — the archetypal not-yet-generated tree — fires like any other
   * included root. The detail stays uniform across root kinds (plan
   * decision): the declaredPath identifies the root and the facts output
   * serializes the generated flag separately
   * ({@code SemanticCallFactsJsonWriter}).
   */
  @Test
  void r10IncludedGeneratedRootMissingFires() {
    AnalysisContext context = baseBuilder()
        .generatedSourceRoot("target/generated-sources", repositoryRoot.resolve("gen"),
            AnalysisContext.Scope.PRODUCTION, true, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().stream()
        .filter(item -> item.code().equals(CODE)).findFirst()
        .orElseThrow(() -> new AssertionError(facts.diagnostics().toString()));
    assertEquals("target/generated-sources", diagnostic.path());
    assertEquals("declared source root target/generated-sources [PRODUCTION, included]"
            + " is not a directory on disk (required=false);"
            + " its sources are excluded from the scan",
        diagnostic.detail());
  }

  /**
   * R11 (plan-review finding 5): an ABSOLUTE declaredPath is echoed as
   * supplied — the echo decision. Unlike the #33 leak (where the ADAPTER
   * resolved and added a disk path), the declaredPath is a caller-supplied
   * string returned to the same caller; sanitizing it would corrupt the
   * identifier the caller declared. Pinned so a future refactor cannot
   * silently switch to the relative-path renderer or leak anything the
   * caller did not already know.
   */
  @Test
  void r11AbsoluteDeclaredPathIsEchoedAsSupplied() {
    Path absolute = repositoryRoot.resolve("src/absent/java").toAbsolutePath();
    SemanticCallFacts facts = missingRootFacts(absolute, absolute.toString());
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().stream()
        .filter(item -> item.code().equals(CODE)).findFirst()
        .orElseThrow(() -> new AssertionError(facts.diagnostics().toString()));
    assertEquals(absolute.toString(), diagnostic.path());
    assertTrue(diagnostic.detail().contains("[" + AnalysisContext.Scope.PRODUCTION
        + ", included]"), diagnostic.detail());
  }

  /**
   * R12: a DANGLING SYMLINK at the root path counts as missing. After the
   * round-2 predicate ordering this input fires via the
   * {@code isSymbolicLink} branch (checked BEFORE {@code isDirectory}),
   * so the assertion pins the symlink-shaped detail; the old
   * "isDirectory follows the link" observation is superseded by round 2 —
   * ALL symlink roots fire because the walk never follows a link start.
   */
  @Test
  void r12DanglingSymlinkRootIsMissing() throws IOException {
    Path link = repositoryRoot.resolve("gen-link");
    Files.createSymbolicLink(link, repositoryRoot.resolve("never-created"));
    assertTrue(diagnosticsFor("gen-link", link).stream()
            .anyMatch(diagnostic -> diagnostic.path().equals("gen-link")
                && diagnostic.detail().contains("symbolic link")),
        "a symlink to nowhere is not a directory and must be diagnosed");
  }

  /**
   * R13 (round-2 HIGH, probe-verified on this host: plain {@code
   * Files.walk(link)} yields ONLY the link entry — zero children — while
   * {@code Files.isDirectory(link)} follows the link and returns true):
   * a root that is a SYMLINK TO AN EXISTING DIRECTORY is a silent skip
   * the walk provably makes — the check must fire so check and walk
   * agree. (Round 1 inverted this: a symlink-rooted run contributes
   * zero files today, so non-firing is the false-clean cell, not the
   * legitimate-run protection.) The detail distinguishes the shape.
   */
  @Test
  void r13SymlinkToRealDirectoryIsASilentSkipAndFires() throws IOException {
    Path realRoot = Files.createDirectories(repositoryRoot.resolve("src/real-link-target"));
    Path link = repositoryRoot.resolve("src/main/java-link");
    Files.createSymbolicLink(link, realRoot);
    AnalysisContext context = baseBuilder()
        .sourceRoot("src/main/java-link", link, AnalysisContext.Scope.PRODUCTION, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    SemanticCallFacts.Diagnostic diagnostic = facts.diagnostics().stream()
        .filter(item -> item.code().equals(CODE)).findFirst()
        .orElseThrow(() -> new AssertionError(facts.diagnostics().toString()));
    assertEquals("src/main/java-link", diagnostic.path());
    assertTrue(diagnostic.detail().contains("symbolic link"), diagnostic.detail());
  }

  /**
   * R14 (implementation-review round 1, finding 3): cross-kind pairwise —
   * one missing APPLICATION root and one missing GENERATED root in the
   * same context. EMPIRICAL RESULT (the first pin assumed
   * `includedSourceRoots()`'s application-then-generated emission order
   * and failed): `SemanticCallFacts` canonicalizes diagnostics by
   * (code, path, detail), so the CONSUMER-OBSERVABLE order is
   * lexicographic by declaredPath, and that — not emission order — is
   * the contract this cell pins. A change to either the emission order
   * or the canonical sort fails here.
   */
  @Test
  void r14CrossKindMissingOrderIsCanonicallySorted() {
    AnalysisContext context = baseBuilder()
        .sourceRoot("src/a/java", repositoryRoot.resolve("src/a/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .generatedSourceRoot("gen/missing", repositoryRoot.resolve("gen/missing"),
            AnalysisContext.Scope.PRODUCTION, true, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(List.of("gen/missing", "src/a/java"),
        facts.diagnostics().stream()
            .filter(diagnostic -> diagnostic.code().equals(CODE))
            .map(SemanticCallFacts.Diagnostic::path).toList(),
        facts.diagnostics().toString());
  }

  /**
   * R15 (implementation-review round 1, finding 4): the transpose scope
   * control — TEST analysis scope with a PRESENT included TEST root and a
   * missing out-of-scope PRODUCTION root. Neither the missing-root code
   * (scope conjunct) nor the #154 zero-roots code (the included set is
   * non-empty) may fire.
   */
  @Test
  void r15TransposeScopeControlFiresNeitherDiagnostic() throws IOException {
    // Round-2 review MEDIUM: this cell must not CREATE src/test/java — R5
    // declares that same path as MISSING and the class runs method-parallel
    // on one shared @TempDir; a shared name makes both cells racy and can
    // vacuous-ify R5's scope-conjunct mutation kill.
    Path testRoot = Files.createDirectories(repositoryRoot.resolve("src/it/java-r15"));
    AnalysisContext context = baseBuilder()
        .analysisScope(AnalysisContext.Scope.TEST)
        .sourceRoot("src/it/java-r15", testRoot, AnalysisContext.Scope.TEST, true)
        .sourceRoot("src/typo/java", repositoryRoot.resolve("src/typo/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertTrue(facts.diagnostics().stream()
            .noneMatch(diagnostic -> diagnostic.code().equals(CODE)
                || diagnostic.code().equals("source_tree_zero_included_source_roots")),
        facts.diagnostics().toString());
  }

  private SemanticCallFacts.Fact serviceLoaderFact(SemanticCallFacts facts) {    return facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .findFirst().orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
  }

  private AnalysisGraph graphWithServiceLoaderEdge() {
    return new AnalysisGraph(List.of(new CallEdge(
        new MethodSymbol("demo.App", "run", "()V"),
        new MethodSymbol("demo.DefaultProvider", "record", "()V"),
        3,
        "src/main/java/demo/App.java",
        SemanticCallFacts.Certainty.DEFINITE,
        "service_loader")), List.of(),
        Set.of("demo.App", "demo.DefaultProvider"), "SootUp", "3.0.1", 1, 1);
  }
}
