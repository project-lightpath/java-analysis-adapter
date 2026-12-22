package com.projectlightpath.analysis.java;

import java.nio.file.Path;

/**
 * Issue #319 — the shared builder harness of the T-4 acceptance
 * cells (the {@code WildcardSamePackageNamesakeTest} scan pattern,
 * extracted so the two T-4 test classes share one builder; the
 * T-1/T-2/T-3 classes keep their own — no existing cell moves).
 */
final class WildcardTestHarness {

  /**
   * The standard healthy scan: the declared binary inputs are
   * declared-absent (the absent spelling is enumerable, healthy),
   * production scope, one PRODUCTION source root.
   */
  static SemanticCallFacts scan(String id, Path sourceRoot, Path temp) {
    return scan(id, sourceRoot, temp, null);
  }

  /**
   * The scan with an optional extra DECLARED TEST-scope root (the
   * T-3 cell-8 pattern — a declared-but-unselected root).
   */
  static SemanticCallFacts scan(String id, Path sourceRoot, Path temp,
      Path extraDeclaredRoot) {
    AnalysisContext.Builder builder = baseBuilder(id, sourceRoot, temp);
    if (extraDeclaredRoot != null) {
      builder.sourceRoot("src/test/java", extraDeclaredRoot,
          AnalysisContext.Scope.TEST, true);
    }
    return new JavaAnalysisAdapter().analyze(builder.build(),
        AnalysisGraph.empty());
  }

  /**
   * The scanner for seam-level adjudication (no analysis run).
   */
  static SourceMetadataScanner scanner(String id, Path sourceRoot,
      Path temp) {
    return new SourceMetadataScanner(baseBuilder(id, sourceRoot,
        temp).build());
  }

  private static AnalysisContext.Builder baseBuilder(String id,
      Path sourceRoot, Path temp) {
    return AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-319")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
  }

  private WildcardTestHarness() {}

}
