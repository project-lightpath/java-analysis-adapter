package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * End-to-end adapter routing for SOURCE_ARCHIVE inputs (issue #42 scope 2):
 * extraction feeds the existing source/javac analysis path, the descriptor
 * diagnostic keeps ServiceLoader facts POSSIBLE without binaries, binaries
 * stay authoritative in mixed mode, failures surface, and the random
 * extraction root never leaks into the output or the filesystem.
 */
class SourceArchiveAdapterTest {
  @TempDir Path temp;

  private static final String PROVIDER = """
      package demo;
      public interface Provider {
        String record();
      }
      """;
  private static final String DEFAULT_PROVIDER = """
      package demo;
      public final class DefaultProvider implements Provider {
        public String record() { return "default"; }
      }
      """;
  private static final String APP = """
      package demo;
      import java.util.*;
      public final class App {
        public static void audit() {
          ServiceLoader.load(Provider.class).findFirst()
              .ifPresent(provider -> provider.record());
        }
      }
      """;

  private record Fixture(Path sourcesJar, Path classes) {}

  /**
   * K158 (#246 §CR2 Q5, CR 4898901351): the declined-declaration
   * visibility channel reaches SOURCE_ARCHIVE runs. Pre-Q5 the only
   * scanner on this path was the BoundedFrameworkModel's PRIVATE one
   * (needsScanner is false for archive input modes) whose
   * declined-declaration records never reached the facts; the adapter
   * now builds the scanner itself when the selected model would build
   * a private duplicate — memory DOWN (the shared instance replaces
   * the private), the isUnique blast radius safe (scanDiagnostics'
   * sub-producers gate on SOURCE_TREE/SPRING_BOOT before any scanner
   * consult, plan-review F10). The anonymous-class main here IS
   * genuinely launchable (CR-12's probe) — the record carries path,
   * LINE, and the coverage note in the archive output. Fold F10: the
   * record's sourcePath derives from the temp extraction root — the
   * assertion keys on the note and line, not the path bytes.
   */
  @org.junit.jupiter.api.Tag("sootup")
  @org.junit.jupiter.api.Test
  void k158ArchiveRunsSurfaceDeclinedDeclarations() throws IOException {
    // #246 §CR2 AGENTS #206: the cell builds a SootUp scene (the
    // archive analyze path) — sootup lane + the EXTRACTION_LOCK its
    // siblings take (impl-review CR2 round-1 finding 5).
    synchronized (EXTRACTION_LOCK) {
    Path sourceRoot = temp.resolve("k158-src/src/main/java");
    Files.createDirectories(sourceRoot);
    Files.writeString(sourceRoot.resolve("Holder158.java"), """
        public class Holder158 {
          Object anonymous = new Object() {
            public static void main(String[] args) { }
          };
        }
        """);
    Path jar = zipSources(sourceRoot, temp.resolve("k158-sources.jar"));
    Path classes = temp.resolve("k158-classes");
    compile(sourceRoot, classes);
    AnalysisContext context = AnalysisContext.builder()
        .id("source-archive-adapter")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("source-archive-adapter")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("k158-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .inputMode(AnalysisContext.InputMode.SOURCE_ARCHIVE)
        .dependencyClasspathRequired(false)
        .sourceArchive(jar)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    assertEquals(1, facts.declinedDeclarations().size(),
        "the anonymous-body main's decline record REACHES the archive "
            + "run's output (the adapter-built scanner feeds the P10 "
            + "channel; the model's private duplicate is gone); "
            + "records: " + facts.declinedDeclarations());
    assertTrue(facts.declinedDeclarations().stream().anyMatch(item ->
                item.detail().contains("line 3")
                    && item.detail().contains("anonymous body")),
        "the record carries the LINE and the coverage note (path bytes "
            + "derive from the temp extraction root — not asserted); "
            + "records: " + facts.declinedDeclarations());
    assertTrue(facts.diagnostics().isEmpty(),
        "the channel never enters the scan-global diagnostics (the "
            + "isUnique blast radius); diagnostics: "
            + facts.diagnostics());
    }
  }

  private Fixture fixture(String jarName) throws IOException {
    Path sourceRoot = temp.resolve("src/main/java");
    Files.createDirectories(sourceRoot.resolve("demo"));
    Files.writeString(sourceRoot.resolve("demo/Provider.java"), PROVIDER);
    Files.writeString(sourceRoot.resolve("demo/DefaultProvider.java"), DEFAULT_PROVIDER);
    Files.writeString(sourceRoot.resolve("demo/App.java"), APP);
    Path jar = zipSources(sourceRoot, temp.resolve(jarName));
    Path classes = temp.resolve("classes");
    compile(sourceRoot, classes);
    return new Fixture(jar, classes);
  }

  private Path zipSources(Path sourceRoot, Path jar) throws IOException {
    try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(jar));
        Stream<Path> paths = Files.walk(sourceRoot)) {
      for (Path source : paths.filter(path -> path.toString().endsWith(".java")).sorted()
          .toList()) {
        output.putNextEntry(new ZipEntry(
            sourceRoot.relativize(source).toString().replace(
                source.getFileSystem().getSeparator(), "/")));
        Files.copy(source, output);
        output.closeEntry();
      }
    }
    return jar;
  }

  private void compile(Path sourceRoot, Path classes) throws IOException {
    Files.createDirectories(classes);
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    assertNotNull(compiler, "a JDK compiler is required");
    try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, null);
        Stream<Path> paths = Files.walk(sourceRoot)) {
      List<Path> sources = paths.filter(path -> path.toString().endsWith(".java"))
          .sorted().toList();
      assertTrue(compiler.getTask(
          null, manager, null,
          List.of("--release", "17", "-d", classes.toString()),
          null, manager.getJavaFileObjectsFromPaths(sources)).call(),
          "fixture compilation failed");
    }
  }

  private Path binaryDescriptorJar(String name) throws IOException {
    Path jar = temp.resolve(name);
    try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(jar))) {
      output.putNextEntry(new ZipEntry("META-INF/services/demo.Provider"));
      output.write("demo.DefaultProvider\n".getBytes(StandardCharsets.UTF_8));
      output.closeEntry();
    }
    return jar;
  }

  private AnalysisContext context(Fixture fixture, Path binary) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("source-archive-adapter")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("source-archive-adapter")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(fixture.classes())
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .inputMode(AnalysisContext.InputMode.SOURCE_ARCHIVE)
        .dependencyClasspathRequired(false)
        .sourceArchive(fixture.sourcesJar())
        .provenance(AnalysisContext.Provenance.forTesting());
    if (binary != null) {
      builder.addDependencyClasspath(binary);
    }
    return builder.build();
  }

  private List<SemanticCallFacts.Fact> serviceLoaderFacts(SemanticCallFacts facts) {
    return facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .toList();
  }

  /**
   * Deterministic cleanup check: the extractor's finally block is
   * synchronous, so the extraction root is deleted before extract()
   * returns. This test calls the extractor directly with a scoped
   * tempRootParent (the existing test seam) and verifies the root
   * exists during the call and is gone after — no adapter-path
   * snapshot diff, no retry loop, no Thread.sleep, no foreign-root
   * interference from parallel test classes (#171 — the snapshot-diff
   * approach could only observe foreign roots, since this test's own
   * roots are always cleaned up before analyze() returns).
   */
  @Test
  void extractorCleansUpItsRootSynchronously() throws IOException {
    Path parent = temp.resolve("extraction-parent");
    Files.createDirectories(parent);
    Path sourceRoot = temp.resolve("cleanup-src/main/java");
    Files.createDirectories(sourceRoot.resolve("demo"));
    Files.writeString(sourceRoot.resolve("demo/Provider.java"), PROVIDER);
    Path jar = zipSources(sourceRoot, temp.resolve("cleanup-test.jar"));
    long maxBytes = Long.MAX_VALUE;

    try (ServiceArchiveExtractor.Extraction extraction =
        ServiceArchiveExtractor.extract(List.of(jar), maxBytes, parent)) {
      assertTrue(
          Files.list(parent).anyMatch(
              path -> path.getFileName().toString().startsWith("flpath-42-sources-")),
          "the extraction root exists during the call");
    }

    assertTrue(
        Files.list(parent).noneMatch(
            path -> path.getFileName().toString().startsWith("flpath-42-sources-")),
        "the extraction root is gone after the try-with-resources close"
            + " (the finally block deletes it synchronously)");
  }

  /**
   * Deterministic failure-path cleanup: a broken archive throws AND the
   * extraction root is still cleaned up (the finally block runs on the
   * failure path too). Uses the same scoped tempRootParent approach as
   * the happy-path test — no snapshot diff, no retry (#171).
   */
  @Test
  void extractorCleansUpItsRootOnFailure() throws IOException {
    Path parent = temp.resolve("extraction-parent-failure");
    Files.createDirectories(parent);
    Path broken = temp.resolve("broken-sources.jar");
    Files.writeString(broken, "not a zip");

    assertThrows(IllegalArgumentException.class,
        () -> ServiceArchiveExtractor.extract(
            List.of(broken), Long.MAX_VALUE, parent));

    assertTrue(
        Files.list(parent).noneMatch(
            path -> path.getFileName().toString().startsWith("flpath-42-sources-")),
        "the extraction root is gone after the failure"
            + " (the finally block deletes it on the failure path too)");
  }

  /**
   * Serializes the residue assertions in this class: the adapter extracts
   * into the shared java.io.tmpdir, and JUnit runs these methods in
   * parallel, so a sibling method's live root would break a snapshot diff.
   */
  private static final Object EXTRACTION_LOCK = new Object();

  @Tag("sootup")
  @Test
  void sourceOnlyArchiveRunStaysPossibleWithTheScanDiagnostic() throws IOException {
    synchronized (EXTRACTION_LOCK) {
    Fixture fixture = fixture("app-sources.jar");

    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context(fixture, null));

    List<SemanticCallFacts.Fact> serviceFacts = serviceLoaderFacts(facts);
    assertEquals(1, serviceFacts.size(), facts.providerFacts().toString());
    SemanticCallFacts.Fact fact = serviceFacts.get(0);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty());
    assertTrue(fact.evidence().stream().noneMatch(
        item -> item.kind().equals("service_loader_descriptor")),
        fact.evidence().toString());
    assertTrue(fact.evidence().stream().anyMatch(item ->
            item.kind().equals("service_loader_scan_diagnostic")
                && "descriptor_metadata_unavailable_for_source_archive"
                    .equals(item.attributes().get("diagnosticCode"))
                && "incomplete".equals(item.attributes().get("scanStatus"))),
        fact.evidence().toString());
    assertNotNull(fact.limitation());
    assertTrue(fact.limitation().contains("descriptor_metadata_unavailable_for_source_archive"),
        fact.limitation());
    }
  }

  @Tag("sootup")
  @Test
  void mixedArchiveRunWithBinariesPromotesDefiniteFromBinaryTruth() throws IOException {
    synchronized (EXTRACTION_LOCK) {
    Fixture fixture = fixture("mixed-sources.jar");
    Path binary = binaryDescriptorJar("mixed-application-1.0.0.jar");

    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context(fixture, binary));

    List<SemanticCallFacts.Fact> serviceFacts = serviceLoaderFacts(facts);
    assertEquals(1, serviceFacts.size(), facts.providerFacts().toString());
    SemanticCallFacts.Fact fact = serviceFacts.get(0);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, fact.certainty());
    assertTrue(fact.evidence().stream().anyMatch(item ->
            item.kind().equals("service_loader_descriptor")
                && "meta_inf_services".equals(item.attributes().get("descriptorKind"))),
        fact.evidence().toString());
    assertTrue(fact.evidence().stream().noneMatch(item ->
            item.kind().equals("service_loader_scan_diagnostic")),
        fact.evidence().toString());
    }
  }

  @Test
  void extractionFailureFailsClosedWithoutResidue() throws IOException {
    synchronized (EXTRACTION_LOCK) {
    Path broken = temp.resolve("broken-sources.jar");
    Files.writeString(broken, "not a zip");
    AnalysisContext brokenContext = AnalysisContext.builder()
        .id("source-archive-adapter-broken")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("source-archive-adapter")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .inputMode(AnalysisContext.InputMode.SOURCE_ARCHIVE)
        .dependencyClasspathRequired(false)
        .sourceArchive(broken)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    Files.createDirectories(temp.resolve("classes"));

    assertThrows(IllegalArgumentException.class,
        () -> new JavaAnalysisAdapter().analyze(brokenContext));
    }
  }

  @Tag("sootup")
  @Test
  void optionalEmptyWildcardClasspathStillReachesTheScanDiagnostic() throws IOException {
    synchronized (EXTRACTION_LOCK) {
    Fixture fixture = fixture("optional-sources.jar");
    // deps/* resolves to no JARs; the classpath is optional, so the run
    // must reach enrichment and emit the source-archive diagnostic rather
    // than the graph provider's "no valid entries" rejection (review CR-3).
    Path emptyDependencies = Files.createDirectories(temp.resolve("empty-deps"));
    AnalysisContext context = AnalysisContext.builder()
        .id("source-archive-adapter-optional")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("source-archive-adapter")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(fixture.classes())
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .inputMode(AnalysisContext.InputMode.SOURCE_ARCHIVE)
        .dependencyClasspathRequired(false)
        .sourceArchive(fixture.sourcesJar())
        .addDependencyClasspath(emptyDependencies.resolve("*"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);

    List<SemanticCallFacts.Fact> serviceFacts = serviceLoaderFacts(facts);
    assertEquals(1, serviceFacts.size(), facts.providerFacts().toString());
    assertTrue(serviceFacts.get(0).evidence().stream().anyMatch(item ->
            item.kind().equals("service_loader_scan_diagnostic")
                && "descriptor_metadata_unavailable_for_source_archive"
                    .equals(item.attributes().get("diagnosticCode"))),
        serviceFacts.get(0).evidence().toString());
    }
  }

  @Test
  void prebuiltGraphOverloadFailsClosedForSourceArchive() throws IOException {
    Fixture fixture = fixture("prebuilt-sources.jar");

    assertThrows(IllegalArgumentException.class,
        () -> new JavaAnalysisAdapter().analyze(context(fixture, null), AnalysisGraph.empty()));
  }

  @Tag("sootup")
  @Test
  void repeatedRunsProduceIdenticalJsonWithoutLeakingTheExtractionRoot()
      throws IOException {
    synchronized (EXTRACTION_LOCK) {
    Fixture fixture = fixture("stable-sources.jar");
    Path binary = binaryDescriptorJar("stable-application-1.0.0.jar");

    Path firstOutput = temp.resolve("first.json");
    Path secondOutput = temp.resolve("second.json");
    SemanticCallFactsJsonWriter.write(
        new JavaAnalysisAdapter().analyze(context(fixture, binary)), firstOutput);
    SemanticCallFactsJsonWriter.write(
        new JavaAnalysisAdapter().analyze(context(fixture, binary)), secondOutput);

    assertEquals(Files.readString(firstOutput), Files.readString(secondOutput));
    assertTrue(!Files.readString(firstOutput).contains("flpath-42-sources-"),
        "the extraction root leaked into the output");
    }
  }
}
