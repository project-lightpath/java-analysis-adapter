package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Adapter-level scan-global diagnostics (issue #154 placement: extracted
 * from {@link JavaAnalysisAdapter} so the integration boundary stays under
 * the PMD GodClass budget — behavior identical). Scan-global diagnostics
 * block DEFINITE promotion for the whole scan
 * ({@code ServiceLoaderDescriptorScanner.isUnique} requires an empty
 * diagnostics channel) and stay visible on the facts output.
 */
final class AdapterScanDiagnostics {
  private AdapterScanDiagnostics() {}

  /**
   * Computes the adapter-level scan-global diagnostics once, from the
   * (derived) context: the Spring Data diagnostics (SPRING_BOOT only) and
   * the input-mode diagnostics (every framework).
   */
  static List<SemanticCallFacts.Diagnostic> scanDiagnostics(AnalysisContext context) {
    List<SemanticCallFacts.Diagnostic> diagnostics =
        new ArrayList<>(sourceTreeZeroRootsDiagnostics(context));
    diagnostics.addAll(sourceTreeMissingRootDiagnostics(context));
    diagnostics.addAll(springDataDiagnostics(context));
    return List.copyOf(diagnostics);
  }

  /**
   * Issue #154: a SOURCE_TREE run whose analysisScope includes none of the
   * declared source roots would silently scan zero sources (strict-equality
   * root filtering in {@code AnalysisContextAccessors.includedSourceRoots})
   * — an incomplete scan that must be visible, never clean. The diagnostic
   * is scan-global (it blocks DEFINITE promotion for the whole scan) and
   * fires for the unset input mode too, which reads as SOURCE_TREE: unlike
   * {@code SourceArchiveDescriptorRouting.modeLimitations} (a non-blocking
   * limitation deliberately restricted to the explicit mode), this is a
   * real silent skip that occurs identically either way.
   *
   * <p>SOURCE_ARCHIVE is unreachable here, by construction: the scope is
   * non-null on every built context ({@code Objects.requireNonNull} in the
   * {@code AnalysisContextAccessors} constructor), a SOURCE_ARCHIVE run at
   * TEST scope is rejected at build time (issue #42 review F2), and a
   * SOURCE_ARCHIVE run at PRODUCTION scope always includes the extracted
   * PRODUCTION roots, so the empty-set condition cannot hold. BINARY_ARCHIVE
   * cannot declare source roots at all. (Implementation-review round 1
   * finding 1 asked whether a null scope reaches this code — it cannot;
   * the null-scope build failure is pinned in
   * {@code SourceTreeZeroRootsDiagnosticTest.z9NullScopeCannotBuild}.)
   */
  private static List<SemanticCallFacts.Diagnostic> sourceTreeZeroRootsDiagnostics(
      AnalysisContext context) {
    if (context.inputMode() != AnalysisContext.InputMode.SOURCE_TREE
        || !context.includedSourceRoots().isEmpty()) {
      return List.of();
    }
    List<AnalysisContext.SourceRoot> declared = new ArrayList<>(context.sourceRoots());
    declared.addAll(context.generatedSourceRoots());
    if (declared.isEmpty()) {
      return List.of();
    }
    String roots = declared.stream()
        .map(root -> root.declaredPath() + " [" + root.scope() + ", "
            + (root.included() ? "included" : "excluded") + "]")
        .collect(java.util.stream.Collectors.joining(", "));
    return List.of(new SemanticCallFacts.Diagnostic(
        "source_tree_zero_included_source_roots",
        declared.get(0).declaredPath(),
        "analysisScope " + context.analysisScope() + " includes none of the "
            + declared.size() + " declared source roots (" + roots
            + "); zero source roots are included and the source-backed scan is empty"));
  }

  /**
   * Issue #207: a declared source root that is INCLUDED and matches the
   * analysisScope but contributes nothing to the source walk (a typo'd
   * path, a not-yet-generated tree, a regular file at the root path, or
   * ANY symbolic link at the root path — the walk's plain
   * {@code Files.walk} does not follow a link start, probe-verified, so
   * a link root yields zero files while {@code Files.isDirectory} alone
   * would say true) is an incomplete scan that must be visible, never
   * clean. One diagnostic PER non-contributing root: a partially
   * missing root set degrades the scan even when surviving roots still
   * contribute files.
   *
   * <p>Like the #154 zero-roots diagnostic, this is scan-global (it
   * blocks DEFINITE promotion for the whole scan) and fires for the unset
   * input mode too, which reads as SOURCE_TREE. The SOURCE_ARCHIVE mode
   * is doubly excluded: a caller-built SOURCE_ARCHIVE context cannot
   * declare source roots at all (validator rejection — the
   * extracted-roots builder marker is adapter-internal), so the only
   * SOURCE_ARCHIVE roots reaching this code are the extractor's freshly
   * created trees; the mode gate is defense in depth. BINARY_ARCHIVE
   * cannot declare source roots. Disjoint from
   * the #154 code by construction: that one requires
   * {@code includedSourceRoots().isEmpty()}, this one requires it
   * non-empty, so at most one of the two fires.
   *
   * <p>The {@code required} flag never gates the diagnostic (a silently
   * skipped optional declared root is equally invisible to a default
   * facts consumer); it rides in the detail. The detail names only the
   * caller-supplied declaredPath — echoed as-is (the absolute-path
   * decision: the string is returned to the same caller that declared
   * it, unlike the #33 leak where the adapter resolved and added a disk
   * path).
   */
  private static List<SemanticCallFacts.Diagnostic> sourceTreeMissingRootDiagnostics(
      AnalysisContext context) {
    if (context.inputMode() != AnalysisContext.InputMode.SOURCE_TREE) {
      return List.of();
    }
    List<SemanticCallFacts.Diagnostic> result = new ArrayList<>();
    for (AnalysisContext.SourceRoot root : context.includedSourceRoots()) {
      if (java.nio.file.Files.isSymbolicLink(root.path())) {
        // Round-2 review HIGH, probe-verified: the walk (plain Files.walk,
        // no FOLLOW_LINKS) does not follow a symlinked START, so any link
        // at the root path contributes zero files - a silent skip the
        // check must mirror, never report clean (Files.isDirectory alone
        // follows the link and would).
        result.add(new SemanticCallFacts.Diagnostic(
            "source_tree_missing_declared_root",
            root.declaredPath(),
            "declared source root " + root.declaredPath() + " [" + root.scope()
                + ", included] is a symbolic link the source walk does not"
                + " follow (required=" + root.required()
                + "); its sources are excluded from the scan"));
        continue;
      }
      if (!java.nio.file.Files.isDirectory(root.path())) {
        result.add(new SemanticCallFacts.Diagnostic(
            "source_tree_missing_declared_root",
            root.declaredPath(),
            "declared source root " + root.declaredPath() + " [" + root.scope()
                + ", included] is not a directory on disk (required="
                + root.required() + "); its sources are excluded from the scan"));
      }
    }
    return result;
  }

  /**
   * Computes the Spring Data scan-global diagnostics once, from the (derived)
   * context: an out-of-scope repository base class blocks DEFINITE promotion
   * for the whole scan and must stay visible on the facts output.
   */
  private static List<SemanticCallFacts.Diagnostic> springDataDiagnostics(
      AnalysisContext context) {
    if (context.framework() != AnalysisContext.Framework.SPRING_BOOT) {
      return List.of();
    }
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    List<SourceMetadataScannerState.RepositoryBaseClass> baseClasses =
        scanner.springRepositoryBaseClasses();
    List<SemanticCallFacts.Diagnostic> result = new ArrayList<>();
    for (SourceMetadataScannerState.RepositoryBaseClass baseClass : baseClasses) {
      if (!baseClass.referenceResolved()) {
        result.add(new SemanticCallFacts.Diagnostic(
            "spring_data_repository_base_class_unresolved",
            baseClass.sourcePath(),
            "repositoryBaseClass reference " + baseClass.sourceSpelling()
                + " cannot be resolved from the analyzed sources"));
      } else if (!baseClass.applicationScoped()) {
        result.add(new SemanticCallFacts.Diagnostic(
            "spring_data_backing_selection_out_of_scope",
            baseClass.sourcePath(),
            "repositoryBaseClass " + baseClass.configuredType()
                + " is outside the analysis scope"));
      }
    }
    for (Map.Entry<String, String> unresolved : scanner.unresolvedRepositoryExtensions()) {
      result.add(new SemanticCallFacts.Diagnostic(
          "spring_data_repository_fragment_unresolved",
          unresolved.getKey(),
          "repository extends-clause reference " + unresolved.getValue()
              + " resolves to no type"));
    }
    for (Map.Entry<String, String> unconfirmed : scanner.unconfirmedFragmentImplementations()) {
      result.add(new SemanticCallFacts.Diagnostic(
          "spring_data_repository_fragment_impl_unconfirmed",
          unconfirmed.getKey(),
          "the conventional Impl class does not name fragment interface "
              + unconfirmed.getValue() + " in its implements clause"));
    }
    if (baseClasses.stream()
        .map(SourceMetadataScannerState.RepositoryBaseClass::configuredType)
        .distinct().count() > 1) {
      result.add(new SemanticCallFacts.Diagnostic(
          "spring_data_backing_selection_ambiguous",
          baseClasses.get(0).sourcePath(),
          "multiple repositoryBaseClass values are configured: "
              + baseClasses.stream()
                  .map(SourceMetadataScannerState.RepositoryBaseClass::configuredType)
                  .distinct().toList()));
    }
    return result;
  }
}
