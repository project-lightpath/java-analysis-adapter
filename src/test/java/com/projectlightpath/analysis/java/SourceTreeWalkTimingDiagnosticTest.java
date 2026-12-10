package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #237 item C (PLAN-237 §4.3): the check-vs-walk TOCTOU cells.
 * The lazily-cached per-instance walk of {@link SourceMetadataScanner}
 * makes both single-threaded race orderings deterministic — force the
 * shared scanner's walk (walk-only via {@code skippedSymbolicLinks()},
 * walk+read via {@code files()}), mutate the disk, then derive the
 * root-state consumers from THAT SAME instance: the walk's logical
 * time is under the test's control, no injection hooks, no threads.
 *
 * <p>Lane placement (the boundary is the LANE BUDGET, not coverage —
 * the sootup lane is instrumented too, per the AGENTS #206 ruling):
 * every cell except TC8 is scene-free (package-private seams and the
 * two-arg {@code analyze(context, graph)} / direct seam calls) and has
 * no reason to pay the sootup execution's fixed 6 GB heap /
 * parallelism-2 budget, so it runs UNTAGGED in the fast default
 * execution. TC8 needs the one-arg SOURCE_ARCHIVE routing (a real
 * extraction + SootUp base graph — a scene by the AGENTS convention)
 * and carries {@code @Tag("sootup")}, paying that lane's budget; its
 * execution data still joins the coverage measurement like every
 * instrumented execution.
 *
 * <p>RED receipt (PLAN-237 §4.3 table): TC1, TC2 main arm, TC3, and
 * TC5's interplay arm FAIL for the right reason against the
 * behavior-neutral stubs; TC2's control twin, TC4, TC5's plain arm,
 * TC6, TC7 and TC8 are GREEN at RED (controls).
 */
class SourceTreeWalkTimingDiagnosticTest {
  private static final String MISSING_ROOT = "source_tree_missing_declared_root";
  private static final String EMPTY_SCAN = "source_tree_empty_source_scan";

  @TempDir
  Path temp;

  // ---------------------------------------------------------------------
  // helpers
  // ---------------------------------------------------------------------

  private Path rootDirectory(String id) throws IOException {
    return Files.createDirectories(temp.resolve(id));
  }

  private void write(Path root, String relative, String content) throws IOException {
    Path file = root.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }

  private void deleteRecursively(Path directory) throws IOException {
    try (Stream<Path> paths = Files.walk(directory)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    }
  }

  private AnalysisContext.Builder builder(
      String id, Path repositoryRoot, AnalysisContext.Framework framework,
      String frameworkVersion) {
    return AnalysisContext.builder()
        .id("walk-timing-" + id)
        .framework(framework)
        .frameworkVersion(frameworkVersion)
        .fixtureId("walk-timing-test")
        .javaRelease(17)
        .repositoryRoot(repositoryRoot)
        .applicationClasses(repositoryRoot.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
  }

  private List<String> codes(List<SemanticCallFacts.Diagnostic> diagnostics) {
    return diagnostics.stream().map(SemanticCallFacts.Diagnostic::code).toList();
  }

  private List<String> pathsOf(
      List<SemanticCallFacts.Diagnostic> diagnostics, String code) {
    return diagnostics.stream()
        .filter(diagnostic -> diagnostic.code().equals(code))
        .map(SemanticCallFacts.Diagnostic::path)
        .toList();
  }

  // ---------------------------------------------------------------------
  // TC1 — check-vs-walk vanish (the #207 D6 residual)
  // ---------------------------------------------------------------------

  /**
   * TC1 (FAIL at RED): a root ABSENT at the shared walk, CREATED before
   * the (old) check instant: the diagnostics derived from the shared
   * scanner must still fire {@code source_tree_missing_declared_root}
   * — the walk is the run's root-state truth, and the walked facts
   * excluded that root's sources. The pre-check sees the freshly
   * created directory and used to stay silent while the facts excluded
   * it — the silent divergence of record.
   */
  @Test
  void tc1VanishedBetweenWalkAndCheckStillFiresFromWalkTruth() throws IOException {
    Path repository = rootDirectory("tc1");
    Path main = repository.resolve("src/main/java");
    write(main, "demo/App.java", "package demo; public class App {}");
    Path extra = repository.resolve("src/extra/java");
    AnalysisContext context = builder("tc1", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    // Force the walk ONLY (no entries exist under the missing root, so
    // no read is ever attempted for it): the walk records its truth.
    scanner.skippedSymbolicLinks();
    // The race window, made deterministic: the root appears AFTER the
    // walk that governs the run.
    Files.createDirectories(extra.resolve("demo"));

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, scanner);
    assertEquals(List.of("src/extra/java"), pathsOf(diagnostics, MISSING_ROOT),
        codes(diagnostics).toString());
  }

  // ---------------------------------------------------------------------
  // TC2 — over-report honesty (D-C2) + the both-instants control
  // ---------------------------------------------------------------------

  /**
   * TC2 main arm (FAIL at RED): a root PRESENT at the shared walk+read
   * (its source selected and snapshotted), DELETED before the (old)
   * check instant: no missing-root fire — the walk snapshot is the
   * scan's input inventory and the shared consumers emit from it, so
   * the old fire asserted "its sources are excluded from the scan"
   * while the facts kept them.
   */
  @Test
  void tc2WalkedRootVanishingBeforeTheCheckDoesNotFire() throws IOException {
    Path repository = rootDirectory("tc2");
    Path main = repository.resolve("src/main/java");
    write(main, "demo/App.java", "package demo; public class App {}");
    Path extra = repository.resolve("src/extra/java");
    write(extra, "demo/Helper.java", "package demo; public class Helper {}");
    AnalysisContext context = builder("tc2", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    assertEquals(2, scanner.files().size(), "walk + read snapshot of both roots");
    deleteRecursively(extra);

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, scanner);
    assertEquals(List.of(), pathsOf(diagnostics, MISSING_ROOT),
        "the walked-and-read root is in the scan's inventory: " + codes(diagnostics));
  }

  /**
   * TC2 control twin (GREEN at RED): a root missing at BOTH instants
   * still fires — the pin against over-correcting into silence.
   */
  @Test
  void tc2ControlRootMissingAtBothInstantsStillFires() throws IOException {
    Path repository = rootDirectory("tc2-control");
    Path main = repository.resolve("src/main/java");
    write(main, "demo/App.java", "package demo; public class App {}");
    Path extra = repository.resolve("src/extra/java");
    AnalysisContext context = builder("tc2-control", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    scanner.skippedSymbolicLinks();

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, scanner);
    assertEquals(List.of("src/extra/java"), pathsOf(diagnostics, MISSING_ROOT),
        codes(diagnostics).toString());
  }

  // ---------------------------------------------------------------------
  // TC3 — the enrich-side seams read the SHARED walk snapshot
  // ---------------------------------------------------------------------

  /** The service_loader resolution attributes carried by a provider fact. */
  private List<java.util.Map<String, String>> resolutionAttributes(
      List<SemanticCallFacts.Fact> facts) {
    List<java.util.Map<String, String>> result = new ArrayList<>();
    for (SemanticCallFacts.Fact fact : facts) {
      for (SemanticCallFacts.Evidence evidence : fact.evidence()) {
        if (evidence.kind().equals("service_loader_resolution")) {
          result.add(evidence.attributes());
        }
      }
    }
    return result;
  }

  private String attribute(
      java.util.Map<String, String> attributes, String key) {
    return attributes.get(key);
  }

  /**
   * TC3a (FAIL at RED), normalize seam (W3): the service_loader call
   * site lives in a root that is walked+read by the shared scanner and
   * deleted afterwards — the shared normalize overload still resolves
   * the call site attributes from the walk snapshot; the
   * construct-fresh control (the existing overload) loses them, which
   * is the two-walk divergence of record.
   */
  @Test
  void tc3aNormalizeSeamReadsTheSharedWalkSnapshot() throws IOException {
    Path repository = rootDirectory("tc3a");
    Path main = repository.resolve("src/main/java");
    Path extra = repository.resolve("src/extra/java");
    write(main, "demo/Provider.java",
        "package demo; public interface Provider { void record(); }\n");
    write(extra, "demo/Bridge.java", """
        package demo;
        import java.util.ServiceLoader;
        class Bridge { void audit() { ServiceLoader.load(Provider.class).findFirst().ifPresent(p -> p.record()); } }
        """);
    AnalysisContext context = builder("tc3a", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    Path bridgeRelative = Path.of("src/extra/java/demo/Bridge.java");
    // The load site sits on Bridge.java line 3 — the resolver binds a
    // site only when site.line() <= edge.line(), so the edge must carry
    // the real statement line.
    CallEdge edge = new CallEdge(
        new MethodSymbol("demo.Bridge", "audit", "()V"),
        new MethodSymbol("demo.Provider", "record", "()V"),
        3,
        bridgeRelative.toString().replace('\\', '/'),
        SemanticCallFacts.Certainty.DEFINITE,
        "service_loader");
    AnalysisGraph graph = new AnalysisGraph(
        List.of(edge), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 0, 1);

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    assertEquals(2, scanner.files().size(), "walk + read snapshot before the delete");
    deleteRecursively(extra);

    List<SemanticCallFacts.Fact> shared = ProviderFactNormalizer.normalize(
        context, graph,
        () -> SootUpInputLocationFactory.dependencyResolution(context),
        List.of(), scanner);
    List<java.util.Map<String, String>> sharedAttributes = resolutionAttributes(shared);
    assertEquals(1, sharedAttributes.size(), shared.toString());
    assertEquals("true", attribute(sharedAttributes.get(0), "callSiteBound"),
        "the shared walk snapshot owns the call site: " + sharedAttributes.get(0));
    assertEquals("demo.Provider", attribute(sharedAttributes.get(0), "serviceType"),
        sharedAttributes.get(0).toString());
  }

  /**
   * TC3a's construct-fresh control (GREEN at RED): the EXISTING
   * overload constructs its own scanner after the delete and loses the
   * call site — pinning that the divergence is observable, so the
   * shared seam is the fix, not a refactor.
   */
  @Test
  void tc3aControlFreshNormalizeLosesTheDeletedCallSite() throws IOException {
    Path repository = rootDirectory("tc3a-control");
    Path main = repository.resolve("src/main/java");
    Path extra = repository.resolve("src/extra/java");
    write(main, "demo/Provider.java",
        "package demo; public interface Provider { void record(); }\n");
    write(extra, "demo/Bridge.java", """
        package demo;
        import java.util.ServiceLoader;
        class Bridge { void audit() { ServiceLoader.load(Provider.class).findFirst().ifPresent(p -> p.record()); } }
        """);
    AnalysisContext context = builder("tc3a-control", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    Path bridgeRelative = Path.of("src/extra/java/demo/Bridge.java");
    CallEdge edge = new CallEdge(
        new MethodSymbol("demo.Bridge", "audit", "()V"),
        new MethodSymbol("demo.Provider", "record", "()V"),
        3,
        bridgeRelative.toString().replace('\\', '/'),
        SemanticCallFacts.Certainty.DEFINITE,
        "service_loader");
    AnalysisGraph graph = new AnalysisGraph(
        List.of(edge), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 0, 1);
    SourceMetadataScanner warmup = new SourceMetadataScanner(context);
    assertEquals(2, warmup.files().size());
    deleteRecursively(extra);

    List<SemanticCallFacts.Fact> fresh = ProviderFactNormalizer.normalize(
        context, graph,
        () -> SootUpInputLocationFactory.dependencyResolution(context));
    List<java.util.Map<String, String>> freshAttributes = resolutionAttributes(fresh);
    assertEquals(1, freshAttributes.size(), fresh.toString());
    assertFalse("true".equals(attribute(freshAttributes.get(0), "callSiteBound")),
        "the post-delete fresh walk cannot see the call site: " + freshAttributes.get(0));
  }

  /**
   * TC3b (FAIL at RED), framework-model seam (W4): a Spring route
   * whose controller lives in a root walked+read by the shared
   * scanner, deleted afterwards — the shared enrich overload still
   * emits the route fact from the snapshot; the construct-fresh enrich
   * control loses it.
   */
  @Test
  void tc3bModelSeamReadsTheSharedWalkSnapshot() throws IOException {
    Path repository = rootDirectory("tc3b");
    Path main = repository.resolve("src/main/java");
    Path extra = repository.resolve("src/extra/java");
    write(main, "demo/App.java", "package demo; public class App {}");
    write(extra, "demo/RouteB.java", """
        package demo;
        import org.springframework.web.bind.annotation.RestController;
        import org.springframework.web.bind.annotation.GetMapping;
        @RestController
        public class RouteB {
          @GetMapping("/orders")
          public String orders() { return "ok"; }
        }
        """);
    AnalysisContext context = builder("tc3b", repository,
            AnalysisContext.Framework.SPRING_BOOT, "2.7.18")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-web-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    assertEquals(2, scanner.files().size(), "walk + read snapshot before the delete");
    deleteRecursively(extra);

    List<SemanticCallFacts.Fact> shared =
        ((BoundedFrameworkModel) FrameworkModels.forContext(context.framework()))
            .enrich(context, AnalysisGraph.empty(), scanner);
    assertTrue(shared.stream().anyMatch(fact ->
            fact.callee().equals("demo.RouteB#orders")),
        "the shared walk snapshot still emits the deleted root's route: " + shared);
  }

  /** TC3b's construct-fresh control (GREEN at RED). */
  @Test
  void tc3bControlFreshEnrichLosesTheDeletedRoute() throws IOException {
    Path repository = rootDirectory("tc3b-control");
    Path main = repository.resolve("src/main/java");
    Path extra = repository.resolve("src/extra/java");
    write(main, "demo/App.java", "package demo; public class App {}");
    write(extra, "demo/RouteB.java", """
        package demo;
        import org.springframework.web.bind.annotation.RestController;
        import org.springframework.web.bind.annotation.GetMapping;
        @RestController
        public class RouteB {
          @GetMapping("/orders")
          public String orders() { return "ok"; }
        }
        """);
    AnalysisContext context = builder("tc3b-control", repository,
            AnalysisContext.Framework.SPRING_BOOT, "2.7.18")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-web-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .build();

    SourceMetadataScanner warmup = new SourceMetadataScanner(context);
    assertEquals(2, warmup.files().size());
    deleteRecursively(extra);

    List<SemanticCallFacts.Fact> fresh =
        ((BoundedFrameworkModel) FrameworkModels.forContext(context.framework()))
            .enrich(context, AnalysisGraph.empty());
    assertFalse(fresh.stream().anyMatch(fact ->
            fact.callee().equals("demo.RouteB#orders")),
        "the post-delete fresh walk cannot see the route: " + fresh);
  }

  // ---------------------------------------------------------------------
  // TC4 — the context-only entry stays pre-check green
  // ---------------------------------------------------------------------

  /**
   * TC4 (control, GREEN at RED): without a shared scanner the context-
   * only entry point behaves exactly as the #207 R-cells pin — the
   * delegate shape must preserve every existing consumer.
   */
  @Test
  void tc4ControlContextOnlyEntryFiresAsBefore() throws IOException {
    Path repository = rootDirectory("tc4");
    Path main = repository.resolve("src/main/java");
    write(main, "demo/App.java", "package demo; public class App {}");
    Path extra = repository.resolve("src/extra/java");
    AnalysisContext context = builder("tc4", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .build();

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context);
    assertEquals(List.of("src/extra/java"), pathsOf(diagnostics, MISSING_ROOT),
        codes(diagnostics).toString());
  }

  // ---------------------------------------------------------------------
  // TC5 — the #233 conjunct reads walk state
  // ---------------------------------------------------------------------

  /**
   * TC5 interplay arm (FAIL at RED): every included root PRESENT during
   * a zero-selection walk (the all-present conjunct captured from walk
   * state), one root deleted afterwards — the empty-scan diagnostic
   * still fires from the walk's all-present truth and the vanished
   * root contributes NO missing-root fire (it was walked, present).
   */
  @Test
  void tc5InterplayAllPresentCapturedAtWalkSurvivesTheDelete() throws IOException {
    Path repository = rootDirectory("tc5");
    Path main = repository.resolve("src/main/java");
    Path extra = repository.resolve("src/extra/java");
    Files.createDirectories(main);
    Files.createDirectories(extra);
    AnalysisContext context = builder("tc5", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/extra/java", extra, AnalysisContext.Scope.PRODUCTION, true)
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    // Walk-only force: both roots present, zero files selected — the
    // all-present conjunct and the emptiness both come from THIS walk.
    scanner.skippedSymbolicLinks();
    deleteRecursively(extra);

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, scanner);
    assertEquals(List.of(), pathsOf(diagnostics, MISSING_ROOT),
        "the vanished root was present at the walk: " + codes(diagnostics));
    assertEquals(1, codes(diagnostics).stream()
            .filter(code -> code.equals(EMPTY_SCAN)).count(),
        "the walk's all-present truth still fires the empty-scan code: "
            + codes(diagnostics));
  }

  /** TC5 plain arm (control, GREEN at RED): no mutation. */
  @Test
  void tc5ControlEmptyScanFiresWithoutMutation() throws IOException {
    Path repository = rootDirectory("tc5-control");
    Path main = repository.resolve("src/main/java");
    Files.createDirectories(main);
    AnalysisContext context = builder("tc5-control", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    scanner.skippedSymbolicLinks();

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, scanner);
    assertEquals(1, codes(diagnostics).stream()
            .filter(code -> code.equals(EMPTY_SCAN)).count(),
        codes(diagnostics).toString());
  }

  // ---------------------------------------------------------------------
  // TC6 — duplicate-declaration keying pin (BLOCKER guard)
  // ---------------------------------------------------------------------

  /**
   * TC6 (control, GREEN at RED, plan-review round 1 finding 1): two
   * included root records sharing one declaredPath but backed by
   * different disk paths, one missing one present — the missing
   * record fires EXACTLY once (per-record outcomes; the canonical
   * (code, path, detail) collapse applies only at the facts boundary).
   * A declaredPath-keyed outcome map fails this cell.
   */
  @Test
  void tc6ControlDuplicateDeclaredPathFiresOnceForTheMissingRecord() throws IOException {
    Path repository = rootDirectory("tc6");
    Path main = repository.resolve("src/main/java");
    write(main, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = builder("tc6", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .sourceRoot("src/main/java", main, AnalysisContext.Scope.PRODUCTION, true)
        // Same declaredPath, different (missing) backing path — buildable
        // today (no validator), the #207 D9 shape.
        .sourceRoot("src/main/java", repository.resolve("elsewhere/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    scanner.skippedSymbolicLinks();

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, scanner);
    assertEquals(1, pathsOf(diagnostics, MISSING_ROOT).size(),
        "per-record outcomes, one fire for the missing declaration: "
            + codes(diagnostics));
  }

  /**
   * TC6 twin (review round 2, finding 2 — the masking-order half TC6
   * does not reach): the duplicate-declaration shape with the MISSING
   * record's backing path DEEPER than the present one (rootsBySpecificity
   * sorts deepest-first, so the missing record walks FIRST). Per-record
   * outcomes fire exactly once here too; an overwrite/last-wins
   * declaredPath-keyed map would let the PRESENT record's outcome
   * overwrite the missing one's and read clean — the one keying
   * defect TC6 cannot catch.
   */
  @Test
  void tc6TwinMissingRecordDeeperThanPresentStillFiresOnce() throws IOException {
    Path repository = rootDirectory("tc6-twin");
    Path shallow = repository.resolve("shallow");
    write(shallow, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = builder("tc6-twin", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        // Same declaredPath, the missing backing path DEEPER than the
        // present one — deepest-first iteration reaches it first.
        .sourceRoot("src/dup/java", repository.resolve("deep/nested/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/dup/java", shallow,
            AnalysisContext.Scope.PRODUCTION, true)
        .build();

    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    scanner.skippedSymbolicLinks();

    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, scanner);
    assertEquals(1, pathsOf(diagnostics, MISSING_ROOT).size(),
        "the missing declaration keeps its own fire when it walks first: "
            + codes(diagnostics));
  }

  // ---------------------------------------------------------------------
  // TC7 — the null-shared-scanner fallback (BINARY two-arg shape)
  // ---------------------------------------------------------------------

  /**
   * TC7 (control, GREEN at RED, plan-review round 1 finding 6): a
   * BINARY_ARCHIVE two-arg run with caller-supplied service_loader
   * edges gets a null shared scanner under the item-B gate — the
   * normalize fallback constructs exactly today's conditional scanner
   * and the fact set is unchanged.
   */
  @Test
  void tc7ControlBinaryArchiveNormalizeFallsBackUntouched() throws IOException {
    Path repository = rootDirectory("tc7");
    Path classes = repository.resolve("classes");
    Files.createDirectories(classes);
    Path binary = repository.resolve("application-1.0.0.jar");
    try (java.util.zip.ZipOutputStream output =
        new java.util.zip.ZipOutputStream(Files.newOutputStream(binary))) {
      output.putNextEntry(new java.util.zip.ZipEntry("META-INF/services/demo.Provider"));
      output.write("demo.DefaultProvider\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
      output.closeEntry();
    }
    AnalysisContext context = builder("tc7", repository,
            AnalysisContext.Framework.QUARKUS, "3.40.1")
        .inputMode(AnalysisContext.InputMode.BINARY_ARCHIVE)
        .addDependencyClasspath(binary)
        .build();
    CallEdge edge = new CallEdge(
        new MethodSymbol("demo.Bridge", "audit", "()V"),
        new MethodSymbol("demo.Provider", "record", "()V"),
        1,
        "classes-src/demo/Bridge.java",
        SemanticCallFacts.Certainty.DEFINITE,
        "service_loader");
    AnalysisGraph graph = new AnalysisGraph(
        List.of(edge), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 0, 1);

    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, graph);

    List<String> serviceLoader = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .map(SemanticCallFacts.Fact::id)
        .toList();
    assertEquals(1, serviceLoader.size(), facts.providerFacts().toString());
    assertTrue(facts.diagnostics().stream()
            .noneMatch(diagnostic -> diagnostic.code().startsWith("source_tree_")),
        "binary runs carry no source-tree diagnostics: "
            + facts.diagnostics());
  }

  // ---------------------------------------------------------------------
  // TC8 — mode-conjunct retention (SOURCE_ARCHIVE + SPRING) — sootup lane
  // ---------------------------------------------------------------------

  /**
   * TC8 (control, GREEN at RED, plan-review round 2 finding 1; one
   * SCENE cell — {@code @Tag("sootup")} per the AGENTS lane
   * convention): the SOURCE_ARCHIVE routing constructs AND walks the
   * shared scanner (the spring pass reads the extracted roots): the
   * walk-state derivation must retain the deleted pre-check's mode
   * conjuncts — an extracted tree that selects ZERO sources (a
   * services-only jar) must fire NEITHER the missing-root NOR the
   * empty-scan code. The empty-scan half bites exactly the most
   * likely conjunct-drop slip (all-present + empty selection holds on
   * the extracted tree).
   */
  @Tag("sootup")
  @Test
  void tc8ControlSourceArchiveSpringKeepsTheModeConjuncts() throws IOException {
    Path repository = rootDirectory("tc8");
    Path sourceRoot = repository.resolve("src/main/java");
    Path services = repository.resolve("src/main/resources/META-INF/services");
    Files.createDirectories(sourceRoot.resolve("demo"));
    Files.createDirectories(services);
    Files.writeString(sourceRoot.resolve("demo/Provider.java"),
        "package demo; public interface Provider { void record(); }\n");
    Files.writeString(sourceRoot.resolve("demo/DefaultProvider.java"),
        "package demo; public final class DefaultProvider implements Provider"
            + " { public void record() { } }\n");
    Files.writeString(services.resolve("demo.Provider"), "demo.DefaultProvider\n");
    Path classes = repository.resolve("classes");
    Files.createDirectories(classes);
    assertEquals(0, javax.tools.ToolProvider.getSystemJavaCompiler().run(
        null, null, null, "--release", "17", "-g", "-d", classes.toString(),
        sourceRoot.resolve("demo/Provider.java").toString(),
        sourceRoot.resolve("demo/DefaultProvider.java").toString()));
    // A services-ONLY sources jar: the extracted tree selects zero
    // source files — the shape that would fire the empty-scan code if
    // the mode conjunct were dropped.
    Path archive = repository.resolve("services-only-sources.jar");
    try (java.util.zip.ZipOutputStream output =
        new java.util.zip.ZipOutputStream(Files.newOutputStream(archive))) {
      output.putNextEntry(new java.util.zip.ZipEntry("META-INF/services/demo.Provider"));
      output.write("demo.DefaultProvider\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
      output.closeEntry();
    }
    AnalysisContext context = builder("tc8", repository,
            AnalysisContext.Framework.SPRING_BOOT, "3.2.0")
        .inputMode(AnalysisContext.InputMode.SOURCE_ARCHIVE)
        .sourceArchive(archive)
        .build();

    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);

    assertTrue(facts.diagnostics().stream().noneMatch(diagnostic ->
            diagnostic.code().equals(MISSING_ROOT)
                || diagnostic.code().equals(EMPTY_SCAN)),
        "the source-tree codes stay scoped to SOURCE_TREE runs even though"
            + " the shared scanner walked the extracted tree: "
            + facts.diagnostics());
  }
}
