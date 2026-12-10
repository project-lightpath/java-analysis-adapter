package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #233: a declared, included, scope-matching source root that IS a
 * present directory but contributes zero source files scanned clean —
 * neither {@code source_tree_zero_included_source_roots} (#154: needs the
 * included set EMPTY) nor {@code source_tree_missing_declared_root}
 * (#207: needs not-a-directory or a symlink at the root path) fires.
 * PLAN-232-233 policy decision (the plan's gate): fire ONE scan-global
 * {@code source_tree_empty_source_scan} diagnostic when the input mode
 * reads SOURCE_TREE, the included set is NON-empty, EVERY included root is
 * a present non-symlink directory, and the walk selected ZERO source
 * files. Rejected alternatives (defended in the plan): per-empty-root
 * unconditional fire (false alarms on legal not-yet-populated modules)
 * and a non-blocking limitations entry (understates the silently-clean
 * whole-scan outcome).
 *
 * <p>The predicate watches the walk's SELECTION, so emptiness has several
 * DISTINCT shapes, each its own cell (AGENTS: derive cells from the
 * equivalence classes, not examples): empty on disk (E1), resources-only
 * (E2), descriptor-only (E3), emptied by the #68 excluded conjunct (E4)
 * and scope conjunct (E12), and the generated-root kind (E13). E5 pins
 * the legal partial state; E6/E7 pin disjointness from #207/#154; E8
 * pins cardinality (ONE scan-global diagnostic, never per-root) and the
 * app-then-generated enumeration order; E9 pins the unset-mode path; E10
 * pins the DEFINITE-promotion blast radius with a populated twin control;
 * E11 pins the co-fire with #232 (its exact spec: the link-bearing root
 * contributes nothing too, so the selection is genuinely empty).
 *
 * <p>Suite-audit notes pinned here for the record (zero edits to existing
 * tests, per AGENTS): the #233 code legitimately fires inside
 * {@code SourceTreeMissingRootDiagnosticTest.r15TransposeScopeControl
 * FiresNeitherDiagnostic} — that cell asserts absence of only the #207
 * and #154 codes and stays green — and inside {@code
 * SourceTreeZeroRootsDiagnosticTest}'s Z6 context the code is SUPPRESSED
 * by its own all-present conjunct (Z6's test root is missing on disk, so
 * #207 fires there today). Both firings/non-firings are correct behavior;
 * this class is where the #233 contract lives.
 *
 * <p>Every cell builds its own fixture (method-parallel execution) and
 * drives the two-arg analyze with a prebuilt graph — no SootUp scene, so
 * the class stays in the default surefire execution under the JaCoCo
 * agent (the sootup execution is outside the coverage floor's
 * denominator).
 */
class SourceTreeEmptyRootsDiagnosticTest {
  private static final String CODE = "source_tree_empty_source_scan";
  private static final String ZERO_ROOTS_CODE = "source_tree_zero_included_source_roots";
  private static final String MISSING_ROOT_CODE = "source_tree_missing_declared_root";
  private static final String NESTED_SYMLINK_CODE = "source_tree_unwalked_symbolic_link";

  @TempDir
  static Path temp;

  /** A bare repository skeleton: dirs only, sources added per cell. */
  private Path bareRepo(String id) throws IOException {
    Path repo = Files.createTempDirectory(temp, id);
    Files.createDirectories(repo.resolve("src/main/resources/META-INF/services"));
    Files.createDirectories(repo.resolve("classes"));
    return repo;
  }

  /** The #154/#207 populated trio, compiled, for the E10 twin control. */
  private Path populatedRepo(String id) throws IOException {
    Path repo = bareRepo(id);
    Path sourceRoot = Files.createDirectories(repo.resolve("src/main/java"));
    Path demo = Files.createDirectories(sourceRoot.resolve("demo"));
    Files.writeString(demo.resolve("Provider.java"),
        "package demo; public interface Provider { void record(); }\n");
    Files.writeString(demo.resolve("DefaultProvider.java"),
        "package demo; public final class DefaultProvider implements Provider"
            + " { public void record() { } }\n");
    Files.writeString(demo.resolve("App.java"),
        "package demo;\nimport java.util.ServiceLoader;\n"
            + "class App { void run() { ServiceLoader.load(Provider.class)"
            + ".findFirst().ifPresent(p -> p.record()); } }\n");
    Files.writeString(repo.resolve("src/main/resources/META-INF/services/demo.Provider"),
        "demo.DefaultProvider\n");
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "--release", "17", "-g", "-d", repo.resolve("classes").toString(),
        demo.resolve("Provider.java").toString(),
        demo.resolve("DefaultProvider.java").toString(),
        demo.resolve("App.java").toString()));
    return repo;
  }

  private AnalysisContext.Builder baseBuilder(Path repo) {
    return baseBuilder(repo, /* setInputMode= */ true);
  }

  private AnalysisContext.Builder baseBuilder(Path repo, boolean setInputMode) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("empty-roots-233")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("empty-roots-diagnostic-test-" + repo.getFileName())
        .javaRelease(17)
        .repositoryRoot(repo)
        .applicationClasses(repo.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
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

  private List<SemanticCallFacts.Diagnostic> diagnosticsOf(AnalysisContext context) {
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty()).diagnostics();
  }

  private List<SemanticCallFacts.Diagnostic> code(
      List<SemanticCallFacts.Diagnostic> diagnostics) {
    return diagnostics.stream()
        .filter(diagnostic -> diagnostic.code().equals(CODE)).toList();
  }

  /** E1: single present EMPTY included root — the archetypal shape, pinned exactly. */
  @Test
  void e1PresentEmptyRootFires() throws IOException {
    Path repo = bareRepo("e1");
    Path emptyRoot = Files.createDirectories(repo.resolve("src/empty/java"));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/empty/java", emptyRoot, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    List<SemanticCallFacts.Diagnostic> emptyScan = code(diagnosticsOf(context));
    assertEquals(1, emptyScan.size(), emptyScan.toString());
    assertEquals("src/empty/java", emptyScan.get(0).path());
    assertEquals("the source walk selected no source files from"
            + " 1 included source roots (src/empty/java [PRODUCTION, included]);"
            + " the source-backed scan is empty",
        emptyScan.get(0).detail());
  }

  /** E2 (shape): a resources-only dir misdeclared as a source root — same observable. */
  @Test
  void e2ResourcesOnlyRootFires() throws IOException {
    Path repo = bareRepo("e2");
    Path root = Files.createDirectories(repo.resolve("src/only-resources"));
    Files.writeString(root.resolve("notes.txt"), "not a source\n");
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/only-resources", root, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    assertEquals(1, code(diagnosticsOf(context)).size());
  }

  /** E3 (shape): descriptor-only — package-info.java is excluded by design. */
  @Test
  void e3DescriptorOnlyRootFires() throws IOException {
    Path repo = bareRepo("e3");
    Path root = Files.createDirectories(repo.resolve("src/descriptor-only"));
    Files.writeString(root.resolve("package-info.java"), "package demo;\n");
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/descriptor-only", root, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    assertEquals(1, code(diagnosticsOf(context)).size());
  }

  /** E4 (shape, #68 excluded conjunct): all .java files under an excluded nested root. */
  @Test
  void e4RootEmptiedByExcludedNestedRootFires() throws IOException {
    Path repo = bareRepo("e4");
    Path walked = Files.createDirectories(repo.resolve("src/walked/java"));
    Path excluded = Files.createDirectories(walked.resolve("gen"));
    Files.writeString(excluded.resolve("Generated.java"),
        "package demo; class Generated { }\n");
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/walked/java", walked, AnalysisContext.Scope.PRODUCTION, true)
        .generatedSourceRoot("src/walked/java/gen", excluded,
            AnalysisContext.Scope.PRODUCTION, false, false)
        .build();
    assertEquals(1, code(diagnosticsOf(context)).size(),
        "post-#68 emptiness is the same observable as disk emptiness");
  }

  /** E12 (shape, #68 scope conjunct): all .java files under an out-of-scope nested root. */
  @Test
  void e12RootEmptiedByOutOfScopeNestedRootFires() throws IOException {
    Path repo = bareRepo("e12");
    Path walked = Files.createDirectories(repo.resolve("src/walked/java"));
    Path testScope = Files.createDirectories(walked.resolve("it"));
    Files.writeString(testScope.resolve("ItCase.java"),
        "package demo; class ItCase { }\n");
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/walked/java", walked, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/walked/java/it", testScope, AnalysisContext.Scope.TEST, false)
        .build();
    assertEquals(1, code(diagnosticsOf(context)).size(),
        "the #68 scope conjunct empties the walk; the scan is still silently empty");
  }

  /**
   * E13 (root kind, UNREACHABILITY pin): a context whose ONLY declared
   * root is an included generated root cannot be BUILT — the validator
   * demands at least one required application source root
   * ({@code AnalysisContextInputModeValidator}), the same construction
   * guard the #207 round-3 audit found for zero-declared-roots. The
   * empty GENERATED-root kind therefore reaches this code only alongside
   * an application root, which is exactly E8's shape (its detail
   * enumerates the generated root); this cell pins the validator so the
   * unreachability stays visible and deliberate.
   */
  @Test
  void e13GeneratedOnlyContextCannotBeBuilt() throws IOException {
    Path repo = bareRepo("e13");
    Path generated = Files.createDirectories(repo.resolve("target/generated-sources"));
    AnalysisContext.Builder builder = baseBuilder(repo)
        .generatedSourceRoot("target/generated-sources", generated,
            AnalysisContext.Scope.PRODUCTION, true, false);
    assertThrows(IllegalArgumentException.class, builder::build,
        "the validator's required-root guard makes the generated-only"
            + " empty context unreachable by construction");
  }

  /**
   * E5 (control, decision-of-record core): one empty + one CONTRIBUTING
   * root is the legal partial state (a not-yet-populated module, #207
   * decision 4) and must NOT fire.
   */
  @Test
  void e5EmptyRootAmongContributingRootsDoesNotFire() throws IOException {
    Path repo = bareRepo("e5");
    Files.createDirectories(repo.resolve("src/empty/java"));
    Path contributing = Files.createDirectories(repo.resolve("src/main/java/demo"));
    Files.writeString(contributing.resolve("Real.java"),
        "package demo; class Real { }\n");
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/empty/java", repo.resolve("src/empty/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/main/java", contributing,
            AnalysisContext.Scope.PRODUCTION, true)
        .build();
    List<SemanticCallFacts.Diagnostic> diagnostics = diagnosticsOf(context);
    assertTrue(code(diagnostics).isEmpty(), diagnostics.toString());
  }

  /**
   * E6 (disjoint from #207): a MISSING root plus an empty root — #207
   * owns the run, #233's all-present conjunct suppresses it. This is the
   * guard order the Z6 audit note relies on.
   */
  @Test
  void e6MissingRootSuppressesEmptyScanDiagnostic() throws IOException {
    Path repo = bareRepo("e6");
    Path emptyRoot = Files.createDirectories(repo.resolve("src/empty/java"));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/empty/java", emptyRoot, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/typo/java", repo.resolve("src/typo/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    List<SemanticCallFacts.Diagnostic> diagnostics = diagnosticsOf(context);
    assertTrue(diagnostics.stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(MISSING_ROOT_CODE)
                && diagnostic.path().equals("src/typo/java")),
        diagnostics.toString());
    assertTrue(code(diagnostics).isEmpty(), diagnostics.toString());
  }

  /** E7 (disjoint from #154): scope excludes every root — the zero-roots code owns it. */
  @Test
  void e7ZeroIncludedRootsSuppressesEmptyScanDiagnostic() throws IOException {
    Path repo = bareRepo("e7");
    Path emptyRoot = Files.createDirectories(repo.resolve("src/empty/java"));
    AnalysisContext context = baseBuilder(repo)
        .analysisScope(AnalysisContext.Scope.TEST)
        .sourceRoot("src/empty/java", emptyRoot, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    List<SemanticCallFacts.Diagnostic> diagnostics = diagnosticsOf(context);
    assertTrue(diagnostics.stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(ZERO_ROOTS_CODE)
                && diagnostic.path().equals("src/empty/java")),
        diagnostics.toString());
    assertTrue(code(diagnostics).isEmpty(), diagnostics.toString());
  }

  /**
   * E8 (cardinality + order): two present empty roots — application and
   * generated — yield exactly ONE scan-global diagnostic (never per-root)
   * with the first INCLUDED root as the path and both roots enumerated in
   * the app-then-generated emission order.
   */
  @Test
  void e8TwoEmptyRootsYieldOneDiagnosticEnumeratingBoth() throws IOException {
    Path repo = bareRepo("e8");
    Path app = Files.createDirectories(repo.resolve("src/app/java"));
    Path generated = Files.createDirectories(repo.resolve("target/generated-sources"));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/app/java", app, AnalysisContext.Scope.PRODUCTION, true)
        .generatedSourceRoot("target/generated-sources", generated,
            AnalysisContext.Scope.PRODUCTION, true, false)
        .build();
    List<SemanticCallFacts.Diagnostic> emptyScan = code(diagnosticsOf(context));
    assertEquals(1, emptyScan.size(), emptyScan.toString());
    assertEquals("src/app/java", emptyScan.get(0).path());
    assertEquals("the source walk selected no source files from"
            + " 2 included source roots (src/app/java [PRODUCTION, included],"
            + " target/generated-sources [PRODUCTION, included]);"
            + " the source-backed scan is empty",
        emptyScan.get(0).detail());
  }

  /** E9: an UNSET input mode reads as SOURCE_TREE and fires identically. */
  @Test
  void e9UnsetInputModeBehavesAsSourceTree() throws IOException {
    Path repo = bareRepo("e9");
    Path emptyRoot = Files.createDirectories(repo.resolve("src/empty/java"));
    AnalysisContext context = baseBuilder(repo, /* setInputMode= */ false)
        .sourceRoot("src/empty/java", emptyRoot, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    assertEquals(AnalysisContext.InputMode.SOURCE_TREE, context.inputMode());
    assertNull(context.explicitInputMode(), "the mode must be genuinely unset");
    assertEquals(1, code(diagnosticsOf(context)).size());
  }

  /**
   * E10 (blast radius): the empty scan downgrades service_loader promotion
   * for the WHOLE scan; the populated twin keeps DEFINITE and an empty
   * diagnostics channel — both arms measured.
   */
  @Test
  void e10DiagnosticDowngradesServiceLoaderPromotion() throws IOException {
    // The firing arm carries the POPULATED resources+classes (descriptor
    // observed, provider eligible) while its ONLY declared included root
    // is empty: without the #233 diagnostic the service_loader edge is
    // DEFINITE (the SceneFreeZeroRoots mismatch-arm shape), so any
    // downgrade is attributable to the new code alone — never to missing
    // metadata.
    Path repo = populatedRepo("e10");
    Path emptyRoot = Files.createDirectories(repo.resolve("src/empty/java"));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/empty/java", emptyRoot, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, graphWithServiceLoaderEdge());
    SemanticCallFacts.Fact serviceFact = serviceLoaderFact(facts);
    // RED-stage fact: with no selected sources the resolution evidence is
    // not_observed, so the certainty is POSSIBLE even BEFORE #233 exists —
    // the certainty alone cannot discriminate. The DISCRIMINATING pin is
    // the service_loader_scan_diagnostic evidence carrying THIS code: it
    // is attached only when the #233 diagnostic is in the scan channel,
    // and the DIFFERENCE from the twin control (DEFINITE) attributes the
    // downgrade.
    assertTrue(serviceFact.evidence().stream().anyMatch(evidence ->
            evidence.kind().equals("service_loader_scan_diagnostic")
                && CODE.equals(evidence.attributes().get("diagnosticCode"))),
        serviceFact.evidence().toString());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, serviceFact.certainty(),
        serviceFact.toString());

    Path controlRepo = populatedRepo("e10-control");
    AnalysisContext controlContext = baseBuilder(controlRepo)
        .sourceRoot("src/main/java", controlRepo.resolve("src/main/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .build();
    SemanticCallFacts control =
        new JavaAnalysisAdapter().analyze(controlContext, graphWithServiceLoaderEdge());
    assertTrue(control.diagnostics().isEmpty(), control.diagnostics().toString());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, serviceLoaderFact(control).certainty(),
        serviceLoaderFact(control).toString());
  }

  /**
   * E11 (co-fire with #232, exact spec per the plan review): root A is
   * present and EMPTY; root B is present, contains a nested symlink and
   * contributes NOTHING else — the walk selects zero files from present
   * roots, so BOTH the scan-global empty-scan code (once) and the
   * per-entry unwalked-link code (for B's link) fire in one facts output.
   */
  @Test
  void e11EmptyScanCoFiresWithUnwalkedSymlink() throws IOException {
    Path repo = bareRepo("e11");
    Path emptyA = Files.createDirectories(repo.resolve("src/a/java"));
    Path rootB = Files.createDirectories(repo.resolve("src/b/java"));
    Files.createSymbolicLink(
        rootB.resolve("behind-link"), Files.createDirectories(temp.resolve("e11-target")));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/a/java", emptyA, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/b/java", rootB, AnalysisContext.Scope.PRODUCTION, false)
        .build();
    List<SemanticCallFacts.Diagnostic> diagnostics = diagnosticsOf(context);
    List<SemanticCallFacts.Diagnostic> emptyScan = code(diagnostics);
    assertEquals(1, emptyScan.size(), diagnostics.toString());
    assertEquals("src/a/java", emptyScan.get(0).path());
    assertTrue(emptyScan.get(0).detail().contains("src/b/java [PRODUCTION, included]"),
        emptyScan.get(0).detail());
    assertTrue(diagnostics.stream().anyMatch(diagnostic ->
            diagnostic.code().equals(NESTED_SYMLINK_CODE)
                && diagnostic.path().equals("behind-link")),
        diagnostics.toString());
    assertFalse(diagnostics.stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(MISSING_ROOT_CODE)
                || diagnostic.code().equals(ZERO_ROOTS_CODE)),
        diagnostics.toString());
  }

  private SemanticCallFacts.Fact serviceLoaderFact(SemanticCallFacts facts) {
    return facts.providerFacts().stream()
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
