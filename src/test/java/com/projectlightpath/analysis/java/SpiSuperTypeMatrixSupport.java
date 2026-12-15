package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The #266 registry-b generated-matrix support (RED stage): the
 * test-declared SPI row specs the GREEN registry will carry, and the
 * shared fixture/assertion builders. Per PLAN-266 §2.1: the JLS matrix
 * is IDENTICAL per row — only the canonical set and the harness vary —
 * and cells are GENERATED so no family can skip a matrix cell.
 *
 * <p>RED discipline (the #262 pilot's): this class plus the generated
 * matrix are TESTS-ONLY (zero production edits); the row specs here are
 * the same data the production {@code SpiSuperTypeRegistry} will carry
 * at GREEN, where {@link #rows()} re-points at the production
 * declaration (one source of truth). The quartz rows are declared here
 * for inventory completeness but are EXCLUDED from the generated
 * fact-axis loop (PLAN-266 §2.1 axis 11: they are LEGACY-consult
 * registry data whose facts flow through quartzFacts only).
 *
 * <p>Lane placement: default (non-sootup) surefire lane — no cell
 * builds a SootUp scene; fixtures are in-JVM javac compilations.
 */
final class SpiSuperTypeMatrixSupport {

  /** The clause form a row matches on (PLAN-266 §1.1). */
  enum ClauseForm { EXTENDS, IMPLEMENTS }

  /** One entrypoint member of the base: name + per-parameter canonical FQN sets. */
  record MemberSpec(String name, List<List<String>> parameterFqns) {}

  /** One declarative SPI super-type row: the identity data the engine will consume. */
  record SpiRowSpec(
      String family,
      List<String> canonicalFqns,
      ClauseForm clause,
      List<String> frameworks,
      List<MemberSpec> members,
      String metadataId,
      String rationale) {

    SpiRowSpec {
      canonicalFqns = List.copyOf(canonicalFqns);
      frameworks = List.copyOf(frameworks);
      members = List.copyOf(members);
    }
  }

  // ------------------------------------------------------------------
  // The six row specs (PLAN-266 §1.5 — six rows, six families).
  // ------------------------------------------------------------------

  /**
   * The six row specs, delegated to the production
   * {@code SpiSuperTypeRegistry} (one source of truth; the RED stage's
   * test-declared specs collapsed into the production declaration).
   */
  static List<SpiRowSpec> rows() {
    return SpiSuperTypeRegistry.rows().stream()
        .map(row -> new SpiRowSpec(
            row.family(),
            row.canonicalFqns(),
            ClauseForm.valueOf(row.clause().name()),
            row.frameworks(),
            row.members().stream()
                .map(member -> new MemberSpec(member.name(), member.parameterFqns()))
                .toList(),
            row.metadataId(),
            row.rationale()))
        .toList();
  }

  /** The four fact-minting families (the generated loop's row set). */
  static List<SpiRowSpec> mintingRows() {
    return rows().stream()
        .filter(row -> !row.metadataId().equals("spring-quartz-job-registrations"))
        .toList();
  }

  /** The row's first (jakarta-flavored) canonical FQN. */
  static String jakartaFqn(SpiRowSpec row) {
    return row.canonicalFqns().get(0);
  }

  /** The row's javax FQN, or null when the set carries none. */
  static String javaxFqn(SpiRowSpec row) {
    return row.canonicalFqns().stream()
        .filter(name -> name.startsWith("javax."))
        .findFirst()
        .orElse(null);
  }

  /** The simple name of one FQN. */
  static String simpleNameOf(String fqn) {
    return fqn.substring(fqn.lastIndexOf('.') + 1);
  }

  /** The package prefix of one FQN. */
  static String pkgOf(String fqn) {
    return fqn.substring(0, fqn.lastIndexOf('.'));
  }

  // ------------------------------------------------------------------
  // Shared fixture / analysis builders (the zero-edit ruling: the
  // existing machinery is private to its test classes).
  // ------------------------------------------------------------------

  /** Writes one fixture source file under {@code root}. */
  static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  /**
   * Runs the adapter over one fixture root. {@code metadataObserved}
   * false passes NO framework metadata (the #160 ladder's UNRESOLVED
   * half, PLAN-266 §2.1 axis 10).
   */
  static SemanticCallFacts analyze(Path temp, AnalysisContext.Framework framework,
      Path sourceRoot, String metadataId, boolean metadataObserved) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("k266-spi-matrix-" + framework)
        .framework(framework)
        .frameworkVersion(framework == AnalysisContext.Framework.QUARKUS ? "3.40.1" : "2.7.18")
        .fixtureId("k266-spi-generated-matrix")
        .javaRelease(framework == AnalysisContext.Framework.QUARKUS ? 21 : 17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    if (metadataObserved) {
      builder.frameworkMetadata(new AnalysisContext.FrameworkMetadata(
          metadataId, "source_annotations", AnalysisContext.MetadataStatus.OBSERVED,
          "src/main/java"));
    }
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  // ------------------------------------------------------------------
  // Shared assertion helpers (the framework_entrypoint channel).
  // ------------------------------------------------------------------

  /** The SPI entrypoint facts whose callee matches. */
  static List<SemanticCallFacts.Fact> spiFacts(SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  /** Asserts the exact SPI fact count for one callee. */
  static void assertSpiCount(SemanticCallFacts facts, String callee, int expected) {
    List<SemanticCallFacts.Fact> found = spiFacts(facts, callee);
    assertEquals(expected, found.size(),
        "SPI fact count for " + callee + "; facts: " + found);
  }

  /** Asserts the single fact's certainty and evidence kind (the #160 ladder + the channel shape). */
  static void assertSpiPossibility(SemanticCallFacts facts, String callee,
      SemanticCallFacts.Certainty expectedCertainty) {
    List<SemanticCallFacts.Fact> found = spiFacts(facts, callee);
    assertEquals(1, found.size(), "expected exactly one fact for " + callee);
    assertEquals(expectedCertainty, found.get(0).certainty(),
        "the metadata-gated ladder for " + callee);
    assertTrue(
        found.get(0).evidence().stream()
            .anyMatch(evidence -> evidence.kind().equals("spi_super_type")),
        "the SPI evidence kind for " + callee + "; facts: " + found);
  }

  private SpiSuperTypeMatrixSupport() {}
}
