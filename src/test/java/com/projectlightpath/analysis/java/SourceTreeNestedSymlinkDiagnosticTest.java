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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #232: a symbolic link INSIDE a surviving source root is yielded by
 * the plain {@code Files.walk} but never traversed, so every source file
 * behind it silently vanishes from the scan — the per-entry sibling of the
 * #207 root-level diagnostic ({@code SourceTreeMissingRootDiagnosticTest})
 * that no root-path check can see. The skip must be visible as a
 * scan-global {@code source_tree_unwalked_symbolic_link} diagnostic
 * (AGENTS.md: any path that silently skips a reachable input is a defect).
 * Giving the walk FOLLOW_LINKS was rejected in the #207 review record as a
 * walker blast-radius change and is NOT what this class pins.
 *
 * <p>Business level: S1/S2/S9/S14 pin the emitted diagnostic (nested
 * link-to-dir with sources behind it, dangling link, over-report shapes,
 * one-component boundary); S3/S4/S13 pin non-firing controls (a link to a
 * regular .java CONTRIBUTES — {@code Files.isRegularFile} follows links,
 * probe-verified — and the #68 excluded/scope conjuncts on recording); S5
 * and S12 pin disjointness from #207 (a symlinked DECLARED root is #207's
 * cell and never double-fires, including when the link is nested inside a
 * walked root); S15 pins #207+#232 co-fire on DIFFERENT subjects; S6 pins
 * cardinality and the {@code SemanticCallFacts} canonical (code, path,
 * detail) order; S7 pins the scan-global blast radius on service_loader
 * promotion ({@code isUnique} diagnostics clause) with a DEFINITE twin
 * control; S8 pins the generated-root shape; S10 pins the unset-mode
 * reads-as-SOURCE_TREE path; S11 pins the most-specific governing-root
 * attribution (one diagnostic per physical link under overlapping roots).
 *
 * <p>Every cell builds its OWN fixture (the class runs method-parallel and
 * a link created in a shared root would fire in sibling cells), and drives
 * the TWO-ARG analyze path with a prebuilt graph ({@code
 * AnalysisGraph.empty()} unless a fact is asserted) — no SootUp scene, so
 * the class stays in the default surefire execution under the JaCoCo agent
 * (the sootup execution is outside the coverage floor's denominator).
 */
class SourceTreeNestedSymlinkDiagnosticTest {
  private static final String CODE = "source_tree_unwalked_symbolic_link";
  private static final String MISSING_ROOT_CODE = "source_tree_missing_declared_root";
  private static final String EMPTY_SCAN_CODE = "source_tree_empty_source_scan";

  @TempDir
  static Path temp;

  /**
   * A fresh populated repository: the #207 demo trio (Provider,
   * DefaultProvider, App + the META-INF/services descriptor), compiled so
   * the S7 blast-radius cell matches the #154/#207 harness shape.
   */
  private Path newRepo(String id) throws IOException {
    Path repo = Files.createTempDirectory(temp, id);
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
    Path services = Files.createDirectories(
        repo.resolve("src/main/resources/META-INF/services"));
    Files.writeString(services.resolve("demo.Provider"), "demo.DefaultProvider\n");
    Path classes = Files.createDirectories(repo.resolve("classes"));
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "--release", "17", "-g", "-d", classes.toString(),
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
        .id("nested-symlink-232")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("nested-symlink-diagnostic-test-" + repo.getFileName())
        .javaRelease(17)
        .repositoryRoot(repo)
        .applicationClasses(repo.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", repo.resolve("src/main/java"),
            AnalysisContext.Scope.PRODUCTION, true)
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

  /**
   * S1: a nested symlink-to-directory with a source file behind it is the
   * archetypal silent drop — one diagnostic, and the surviving root's real
   * files still contribute (the scan degrades, never empties).
   */
  @Test
  void s1NestedSymlinkToDirectoryFiresAndSurvivingRootStillContributes()
      throws IOException {
    Path repo = newRepo("s1");
    Path behind = Files.createDirectories(temp.resolve("s1-behind"));
    Files.writeString(behind.resolve("Behind.java"),
        "package demo; public class Behind { }\n");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/linked-dir"), behind);
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(baseBuilder(repo).build(), AnalysisGraph.empty());
    List<SemanticCallFacts.Diagnostic> nested = code(facts.diagnostics());
    assertEquals(1, nested.size(), facts.diagnostics().toString());
    assertEquals("linked-dir", nested.get(0).path());
    assertEquals("symbolic link linked-dir inside declared source root"
            + " src/main/java [PRODUCTION, included] is not followed by the"
            + " source walk (required=true); nothing beyond it is read",
        nested.get(0).detail());
    assertFalse(facts.diagnostics().stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(EMPTY_SCAN_CODE)),
        "the surviving root still contributes; the scan is not empty");
  }

  /** S2: a dangling nested link is the same skipped-entry cell; uniform detail. */
  @Test
  void s2DanglingNestedSymlinkFires() throws IOException {
    Path repo = newRepo("s2");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/dangling-link"), repo.resolve("never-created"));
    List<SemanticCallFacts.Diagnostic> nested = diagnosticsOf(baseBuilder(repo).build())
        .stream().filter(diagnostic -> diagnostic.code().equals(CODE)).toList();
    assertEquals(1, nested.size());
    assertEquals("dangling-link", nested.get(0).path());
    assertTrue(nested.get(0).detail().contains("is not followed by the source walk"),
        nested.get(0).detail());
  }

  /**
   * S3 (control): a symlink to a REGULAR .java file CONTRIBUTES (probe:
   * {@code Files.isRegularFile} follows links), so it must NOT fire — and
   * the cell pins the contribution so it cannot go vacuous: the linked
   * file's bean candidate appears in the facts under the LINK's display
   * path.
   */
  @Test
  void s3SymlinkToRegularJavaFileContributesAndDoesNotFire() throws IOException {
    Path repo = newRepo("s3");
    Path targets = Files.createDirectories(temp.resolve("s3-targets/demo"));
    Files.writeString(targets.resolve("Linked.java"), """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped public class Linked { }
        """);
    Files.writeString(repo.resolve("src/main/java/demo/LinkedUser.java"), """
        package demo;
        import jakarta.inject.Inject;
        class LinkedUser { @Inject LinkedUser(Linked linked) { } }
        """);
    Files.createSymbolicLink(
        repo.resolve("src/main/java/demo/Linked.java"), targets.resolve("Linked.java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(baseBuilder(repo).build(), AnalysisGraph.empty());
    assertTrue(code(facts.diagnostics()).isEmpty(), facts.diagnostics().toString());
    assertTrue(facts.frameworkFacts().stream()
            .flatMap(fact -> fact.evidence().stream())
            .anyMatch(evidence -> evidence.kind().equals("bean_candidate")
                && evidence.path().equals("src/main/java/demo/Linked.java")),
        "the linked file's candidate proves the link contributed: "
            + facts.frameworkFacts());
  }

  /** S4 (control, #68 excluded conjunct): a link inside an excluded nested root governs nothing. */
  @Test
  void s4LinkInsideExcludedNestedRootDoesNotFire() throws IOException {
    Path repo = newRepo("s4");
    Files.createDirectories(repo.resolve("src/main/java/gen"));
    Files.createSymbolicLink(
        repo.resolve("src/main/java/gen/link"),
        Files.createDirectories(temp.resolve("s4-target")));
    AnalysisContext context = baseBuilder(repo)
        .generatedSourceRoot("src/main/java/gen", repo.resolve("src/main/java/gen"),
            AnalysisContext.Scope.PRODUCTION, false, false)
        .build();
    assertTrue(code(diagnosticsOf(context)).isEmpty());
  }

  /** S13 (control, #68 scope conjunct): a link inside a nested out-of-scope root governs nothing. */
  @Test
  void s13LinkInsideOutOfScopeNestedRootDoesNotFire() throws IOException {
    Path repo = newRepo("s13");
    Files.createDirectories(repo.resolve("src/main/java/it"));
    Files.createSymbolicLink(
        repo.resolve("src/main/java/it/link"),
        Files.createDirectories(temp.resolve("s13-target")));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/main/java/it", repo.resolve("src/main/java/it"),
            AnalysisContext.Scope.TEST, false)
        .build();
    assertTrue(code(diagnosticsOf(context)).isEmpty());
  }

  /**
   * S5 (control/disjoint): an INCLUDED declared root that is ITSELF a
   * symlink-to-directory is #207's cell (the walk never follows a link
   * START); #232 must not double-fire the same link.
   */
  @Test
  void s5SymlinkDeclaredRootFiresMissingRootNotNestedSymlink() throws IOException {
    Path repo = newRepo("s5");
    Path real = Files.createDirectories(temp.resolve("s5-real/demo"));
    Files.writeString(real.resolve("Real.java"), "package demo; class Real { }\n");
    Path link = Files.createSymbolicLink(repo.resolve("src/link-root"), real);
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/link-root", link, AnalysisContext.Scope.PRODUCTION, false)
        .build();
    List<SemanticCallFacts.Diagnostic> diagnostics = diagnosticsOf(context);
    assertTrue(diagnostics.stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(MISSING_ROOT_CODE)
                && diagnostic.path().equals("src/link-root")),
        diagnostics.toString());
    assertTrue(code(diagnostics).isEmpty(), diagnostics.toString());
  }

  /**
   * S12 (same-link interaction, plan-review finding 2): a POPULATED root
   * containing a nested INCLUDED declared root whose path is itself a
   * symlink — the outer root's walk yields that link, but it is a declared
   * root path, so #207 owns it and #232 stays silent for it.
   */
  @Test
  void s12SymlinkNestedDeclaredRootInsideWalkedRootIsMissingRootOnly()
      throws IOException {
    Path repo = newRepo("s12");
    Path real = Files.createDirectories(temp.resolve("s12-real/demo"));
    Files.writeString(real.resolve("Real.java"), "package demo; class Real { }\n");
    Path link = Files.createSymbolicLink(
        repo.resolve("src/main/java/nested-decl"), real);
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/main/java/nested-decl", link,
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    List<SemanticCallFacts.Diagnostic> diagnostics = diagnosticsOf(context);
    assertTrue(diagnostics.stream()
            .anyMatch(diagnostic -> diagnostic.code().equals(MISSING_ROOT_CODE)
                && diagnostic.path().equals("src/main/java/nested-decl")
                && diagnostic.detail().contains("symbolic link")),
        diagnostics.toString());
    assertTrue(code(diagnostics).isEmpty(), diagnostics.toString());
  }

  /**
   * S15: #207 and #232 co-fire on DIFFERENT subjects — one missing root
   * elsewhere, one nested link inside a surviving populated root.
   */
  @Test
  void s15MissingRootAndNestedSymlinkCoFire() throws IOException {
    Path repo = newRepo("s15");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/linked-dir"),
        Files.createDirectories(temp.resolve("s15-target")));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/typo/java", repo.resolve("src/typo/java"),
            AnalysisContext.Scope.PRODUCTION, false)
        .build();
    List<SemanticCallFacts.Diagnostic> diagnostics = diagnosticsOf(context);
    assertTrue(diagnostics.stream().anyMatch(diagnostic ->
            diagnostic.code().equals(MISSING_ROOT_CODE)
                && diagnostic.path().equals("src/typo/java")),
        diagnostics.toString());
    assertTrue(diagnostics.stream().anyMatch(diagnostic ->
            diagnostic.code().equals(CODE) && diagnostic.path().equals("linked-dir")),
        diagnostics.toString());
  }

  /**
   * S6: two links in one root yield two diagnostics in the
   * {@code SemanticCallFacts} canonical (code, path, detail) sort —
   * cardinality and per-link emission, not emission order.
   */
  @Test
  void s6TwoLinksYieldTwoDiagnosticsInCanonicalOrder() throws IOException {
    Path repo = newRepo("s6");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/a-link"),
        Files.createDirectories(temp.resolve("s6-target-a")));
    Files.createSymbolicLink(
        repo.resolve("src/main/java/b-link"),
        Files.createDirectories(temp.resolve("s6-target-b")));
    List<SemanticCallFacts.Diagnostic> nested = code(diagnosticsOf(baseBuilder(repo).build()));
    assertEquals(List.of("a-link", "b-link"),
        nested.stream().map(SemanticCallFacts.Diagnostic::path).toList(),
        nested.toString());
  }

  /**
   * S7 (blast radius): the diagnostic downgrades service_loader promotion
   * for the WHOLE scan; the twin control (same fixture, no link) keeps
   * DEFINITE and an empty diagnostics channel — both arms measured.
   */
  @Test
  void s7DiagnosticDowngradesServiceLoaderPromotion() throws IOException {
    Path repo = newRepo("s7");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/linked-dir"),
        Files.createDirectories(temp.resolve("s7-target")));
    SemanticCallFacts facts = new JavaAnalysisAdapter()
        .analyze(baseBuilder(repo).build(), graphWithServiceLoaderEdge());
    SemanticCallFacts.Fact serviceFact = serviceLoaderFact(facts);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, serviceFact.certainty(),
        serviceFact.toString());
    assertTrue(serviceFact.evidence().stream().anyMatch(evidence ->
            evidence.kind().equals("service_loader_scan_diagnostic")
                && CODE.equals(evidence.attributes().get("diagnosticCode"))),
        serviceFact.evidence().toString());

    Path controlRepo = newRepo("s7-control");
    SemanticCallFacts control = new JavaAnalysisAdapter()
        .analyze(baseBuilder(controlRepo).build(), graphWithServiceLoaderEdge());
    assertTrue(control.diagnostics().isEmpty(), control.diagnostics().toString());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, serviceLoaderFact(control).certainty(),
        serviceLoaderFact(control).toString());
  }

  /** S8: a link inside an INCLUDED generated root fires with that root's shape. */
  @Test
  void s8LinkInsideIncludedGeneratedRootFires() throws IOException {
    Path repo = newRepo("s8");
    Path generated = Files.createDirectories(repo.resolve("target/generated-sources"));
    Files.createSymbolicLink(
        generated.resolve("gen-link"), Files.createDirectories(temp.resolve("s8-target")));
    AnalysisContext context = baseBuilder(repo)
        .generatedSourceRoot("target/generated-sources", generated,
            AnalysisContext.Scope.PRODUCTION, true, false)
        .build();
    List<SemanticCallFacts.Diagnostic> nested = code(diagnosticsOf(context));
    assertEquals(1, nested.size(), nested.toString());
    assertEquals("gen-link", nested.get(0).path());
    assertEquals("symbolic link gen-link inside declared source root"
            + " target/generated-sources [PRODUCTION, included] is not followed"
            + " by the source walk (required=false); nothing beyond it is read",
        nested.get(0).detail());
  }

  /**
   * S9 (over-report decision of record): the walk cannot know what lies
   * beyond a link without following it, so a link whose target holds no
   * .java and a link pointing back INSIDE the same root both still fire.
   */
  @Test
  void s9LinksToEmptyTargetAndSelfReferentialTargetStillFire() throws IOException {
    Path repo = newRepo("s9");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/empty-target-link"),
        Files.createDirectories(temp.resolve("s9-empty")));
    Files.createSymbolicLink(
        repo.resolve("src/main/java/self-link"), repo.resolve("src/main/java"));
    List<SemanticCallFacts.Diagnostic> nested = code(diagnosticsOf(baseBuilder(repo).build()));
    assertEquals(List.of("empty-target-link", "self-link"),
        nested.stream().map(SemanticCallFacts.Diagnostic::path).toList(),
        nested.toString());
  }

  /** S10: an UNSET input mode reads as SOURCE_TREE and fires identically. */
  @Test
  void s10UnsetInputModeBehavesAsSourceTree() throws IOException {
    Path repo = newRepo("s10");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/linked-dir"),
        Files.createDirectories(temp.resolve("s10-target")));
    AnalysisContext context = baseBuilder(repo, /* setInputMode= */ false).build();
    assertEquals(AnalysisContext.InputMode.SOURCE_TREE, context.inputMode());
    assertNull(context.explicitInputMode(), "the mode must be genuinely unset");
    assertEquals(1, code(diagnosticsOf(context)).size());
  }

  /**
   * S11 (governing root): a link under an included NESTED root inside an
   * included outer root yields ONE diagnostic, attributed to the MOST
   * SPECIFIC walked root (roots walk most-specific-first; the first
   * recording wins) — never one diagnostic per overlapping root.
   */
  @Test
  void s11GoverningRootOwnsTheLinkOnce() throws IOException {
    Path repo = newRepo("s11");
    Path nested = Files.createDirectories(repo.resolve("src/main/java/nested"));
    Files.createSymbolicLink(
        nested.resolve("link"), Files.createDirectories(temp.resolve("s11-target")));
    AnalysisContext context = baseBuilder(repo)
        .sourceRoot("src/main/java/nested", nested, AnalysisContext.Scope.PRODUCTION, false)
        .build();
    List<SemanticCallFacts.Diagnostic> nestedDiagnostics = code(diagnosticsOf(context));
    assertEquals(1, nestedDiagnostics.size(), nestedDiagnostics.toString());
    assertEquals("link", nestedDiagnostics.get(0).path());
    assertTrue(nestedDiagnostics.get(0).detail()
            .contains("inside declared source root src/main/java/nested"),
        nestedDiagnostics.get(0).detail());
  }

  /**
   * S14 (boundary, AGENTS exact-boundary rule): a link DIRECTLY at the
   * walked root's top level with a SINGLE-CHARACTER name — the one-
   * component relative path, probed at the empty/one-char boundary.
   */
  @Test
  void s14SingleCharacterTopLevelLinkFiresWithOneComponentPath() throws IOException {
    Path repo = newRepo("s14");
    Files.createSymbolicLink(
        repo.resolve("src/main/java/l"), Files.createDirectories(temp.resolve("s14-target")));
    List<SemanticCallFacts.Diagnostic> nested = code(diagnosticsOf(baseBuilder(repo).build()));
    assertEquals(1, nested.size(), nested.toString());
    assertEquals("l", nested.get(0).path());
    assertEquals("symbolic link l inside declared source root"
            + " src/main/java [PRODUCTION, included] is not followed by the"
            + " source walk (required=true); nothing beyond it is read",
        nested.get(0).detail());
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
