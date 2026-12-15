package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * #266 GREEN: the SPI super-type registry's machine checks — the
 * pilot's consistency-test extension pattern (PLAN-266 §1.8). The
 * annotation-row inventories in {@code EntrySurfaceCoverageLedgerTest}
 * are UNTOUCHED (zero-edit); these are the SPI-side parallels in a NEW
 * class.
 *
 * <p>Default (non-sootup) surefire lane — no cell builds a SootUp
 * scene.
 */
final class SpiSuperTypeConsistencyTest {

  @TempDir
  Path temp;

  /**
   * The INDEPENDENT row-identity inventory (the CodeRabbit PR-#263
   * fold, SPI edition): count and uniqueness cannot pin WHICH six rows
   * exist; a renamed or replaced row must fail loudly. Covers ALL SIX
   * rows — the four fact-minting families AND the two LEGACY-consult
   * quartz rows.
   */
  @Test
  void spiRowsMatchTheIndependentRowInventory() {
    Set<String> expected = Set.of(
        "EXTENDS/servlet",
        "EXTENDS/websocket-endpoint",
        "IMPLEMENTS/websocket-handler",
        "IMPLEMENTS/jms-listener",
        "IMPLEMENTS/quartz-job",
        "EXTENDS/quartz-job-bean");
    Set<String> actual = SpiSuperTypeRegistry.rows().stream()
        .map(row -> row.clause() + "/" + row.family())
        .collect(Collectors.toSet());
    assertEquals(expected, actual,
        "the SPI registry must match the independent row-identity inventory"
            + " exactly (missing: "
            + expected.stream().filter(name -> !actual.contains(name)).toList()
            + "; extra: "
            + actual.stream().filter(name -> !expected.contains(name)).toList() + ")");
  }

  /** Row well-formedness, uniqueness, and the per-row POSSIBLE ceiling. */
  @Test
  void spiRowsAreWellFormedUniqueAndCeilingChecked() {
    List<SpiSuperTypeRegistry.SpiSuperTypeRow> rows = SpiSuperTypeRegistry.rows();
    assertEquals(6, rows.size(), "six rows, six families (PLAN-266 §1.5)");
    Set<String> families = rows.stream()
        .map(SpiSuperTypeRegistry.SpiSuperTypeRow::family)
        .collect(Collectors.toSet());
    assertEquals(rows.size(), families.size(), "family ids must be unique");
    for (SpiSuperTypeRegistry.SpiSuperTypeRow row : rows) {
      assertFalse(row.canonicalFqns().isEmpty(), "canonical set required: " + row);
      assertFalse(row.frameworks().isEmpty(), "framework applicability: " + row);
      assertFalse(row.members().isEmpty(), "member selector required: " + row);
      assertFalse(row.rationale().isBlank(), "per-row rationale required: " + row);
      // The #160 ENTRYPOINT-ladder ceiling: no SPI family ever reaches
      // DEFINITE — a drifted ceiling makes the coverage declaration
      // wrong while other tests stay green; this fails loudly instead.
      assertEquals(SemanticCallFacts.Certainty.POSSIBLE, row.ceiling(),
          "the metadata-gated ceiling: " + row);
      assertEquals(4, SpiSuperTypeRegistry.mintingRows().size(),
          "the four fact-minting families (the quartz rows excluded)");
    }
  }

  /**
   * The ceiling machine-check, SPI edition: every SPI fact emitted from
   * a canonical fixture stays at or below its rows' ceiling — a NEW
   * parallel cell (the annotation-side
   * {@code emittedFactsNeverExceedTheirRowsCeiling} is NOT edited,
   * zero-edit preserved).
   */
  @Test
  void emittedSpiFactsNeverExceedTheirRowsCeiling() throws IOException {
    Path sourceRoot = temp.resolve("spi-ceiling/spring/src/main/java");
    write(sourceRoot, "demo/TransferServlet.java", """
        package demo;
        import jakarta.servlet.http.HttpServlet;
        import jakarta.servlet.http.HttpServletRequest;
        import jakarta.servlet.http.HttpServletResponse;
        public class TransferServlet extends HttpServlet {
          protected void doGet(HttpServletRequest request, HttpServletResponse response) { }
          protected void doPost(HttpServletRequest request, HttpServletResponse response) { }
        }
        """);
    writeStubs(sourceRoot);
    AnalysisContext context = AnalysisContext.builder()
        .id("k266-spi-ceiling")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("k266-spi-consistency")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "servlet-entrypoints", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertFalse(facts.frameworkFacts().isEmpty(), "the canonical fixture must emit facts");
    for (SemanticCallFacts.Fact fact : facts.frameworkFacts()) {
      assertTrue(
          fact.certainty() == SemanticCallFacts.Certainty.POSSIBLE
              || fact.certainty() == SemanticCallFacts.Certainty.UNRESOLVED,
          "fact exceeds its rows' ceilings: " + fact);
    }
  }

  /**
   * CR2-1 (PLAN-266 §6): the tab-separated C-style classic main keeps
   * its entrypoint — the TL19 split must read the last JAVA
   * WHITESPACE, not the last ASCII space (the retired C-style arm's
   * `\s+` accepted this shape; the CR-5 fold must not lose it).
   */
  @Test
  void tabSeparatedCStyleMainKeepsItsEntrypoint() throws IOException {
    Path sourceRoot = temp.resolve("cstyle-tab/spring/src/main/java");
    write(sourceRoot, "demo/TabMain.java",
        "package demo;\n"
            + "public class TabMain {\n"
            + "  public static void main(String\targs[]) { }\n"
            + "}\n");
    AnalysisContext context = AnalysisContext.builder()
        .id("k266-cstyle-tab")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("k266-cstyle-tab-pin")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(1,
        facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.TabMain#main"))
            .count(),
        "the tab-separated C-style main keeps its entrypoint (CR2-1)");
  }

  /**
   * CR2-4 (PLAN-266 §6): a release-25 compact sibling unit's
   * implicit-class members are NOT unnamed-package top-level types —
   * a compact Holder.java declaring `class jakarta {}` must not
   * shadow a sibling CU's qualified clause spelling (the javac-probed
   * FrameworkMainMethodScanning compact precedent). The compact
   * detection is context-gated (javaRelease >= 25), so the DEFAULT
   * lane suffices — the text seam needs no JDK 25.
   */
  @Test
  void compactSiblingUnitDoesNotShadowTheQualifiedClause() throws IOException {
    Path sourceRoot = temp.resolve("compact-sibling/src/main/java");
    write(sourceRoot, "Holder.java",
        "class jakarta { }\nvoid main() { }\n");
    write(sourceRoot, "Usage.java",
        "import jakarta.servlet.http.HttpServletRequest;\n"
            + "import jakarta.servlet.http.HttpServletResponse;\n"
            + "class Usage extends jakarta.servlet.http.HttpServlet {\n"
            + "  protected void doGet(HttpServletRequest request, HttpServletResponse response) { }\n"
            + "}\n");
    write(sourceRoot, "jakarta/servlet/http/HttpServletRequest.java",
        "package jakarta.servlet.http;\npublic interface HttpServletRequest { }\n");
    write(sourceRoot, "jakarta/servlet/http/HttpServletResponse.java",
        "package jakarta.servlet.http;\npublic interface HttpServletResponse { }\n");
    write(sourceRoot, "jakarta/servlet/http/HttpServlet.java",
        "package jakarta.servlet.http;\npublic class HttpServlet { }\n");
    AnalysisContext context = AnalysisContext.builder()
        .id("k266-compact-sibling")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("3.5.0")
        .fixtureId("k266-compact-sibling-pin")
        .javaRelease(25)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "servlet-entrypoints", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertEquals(1,
        facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("Usage#doGet"))
            .count(),
        "a compact sibling's implicit-class members do not shadow the qualified"
            + " clause (CR2-4 — the false-decline pin)");
  }

  /** Writes the jakarta servlet stub tree for the ceiling fixture. */
  private static void writeStubs(Path root) throws IOException {
    write(root, "jakarta/servlet/http/HttpServletRequest.java",
        "package jakarta.servlet.http;\npublic interface HttpServletRequest { }\n");
    write(root, "jakarta/servlet/http/HttpServletResponse.java",
        "package jakarta.servlet.http;\npublic interface HttpServletResponse { }\n");
    write(root, "jakarta/servlet/http/HttpServlet.java",
        "package jakarta.servlet.http;\npublic class HttpServlet { }\n");
  }

  /** Writes one fixture source file. */
  private static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
