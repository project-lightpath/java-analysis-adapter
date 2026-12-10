package com.projectlightpath.analysis.java;

import java.nio.file.Path;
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
   * the input-mode diagnostics (every framework). ONE shared
   * {@link SourceMetadataScanner} walks for the walk-based codes and the
   * Spring Data pass alike (issue #232 review: same walk, no duplicate
   * traversal for SPRING_BOOT).
   */
  static List<SemanticCallFacts.Diagnostic> scanDiagnostics(AnalysisContext context) {
    List<SemanticCallFacts.Diagnostic> diagnostics =
        new ArrayList<>(sourceTreeZeroRootsDiagnostics(context));    List<SemanticCallFacts.Diagnostic> missingRoots =
        sourceTreeMissingRootDiagnostics(context);
    diagnostics.addAll(missingRoots);
    // Issue #237 item B: construct the shared scanner only on the shapes
    // that touch it — SOURCE_TREE (the walk-based #232/#233 codes; the
    // unset input mode reads as SOURCE_TREE) or SPRING_BOOT (the Spring
    // Data pass). BINARY_ARCHIVE/SOURCE_ARCHIVE non-SPRING runs get no
    // scanner: both consumers below return at their own gates before
    // reading it, so this removes the dead allocation (the constructor
    // is a verified lazy no-op, RESOLUTION-232-233 round-2 finding 2)
    // with zero behavior change in any shape.
    SourceMetadataScanner scanner =
        context.inputMode() == AnalysisContext.InputMode.SOURCE_TREE
            || context.framework() == AnalysisContext.Framework.SPRING_BOOT
        ? new SourceMetadataScanner(context) : null;
    diagnostics.addAll(sourceTreeWalkDiagnostics(context, missingRoots.isEmpty(), scanner));
    diagnostics.addAll(springDataDiagnostics(context, scanner));
    return List.copyOf(diagnostics);
  }

  /**
   * RED stub for issue #237 item C (PLAN-237 §4.3): deliberately
   * IGNORES the shared scanner and delegates to the pre-check-based
   * {@link #scanDiagnostics(AnalysisContext)} — behavior-neutral so
   * the TC cells compile and fail for the right reason. GREEN
   * replaces this with the walk-state derivation: the #207 codes and
   * the #233 all-present conjunct read the shared walk's per-record
   * root outcomes (mode conjuncts retained), and the pre-check's
   * separate disk probes are deleted.
   */
  static List<SemanticCallFacts.Diagnostic> scanDiagnostics(
      AnalysisContext context, SourceMetadataScanner sharedScanner) {
    return scanDiagnostics(context);
  }

  /**
   * Issue #232: a symbolic link INSIDE a surviving source root is yielded
   * by the plain {@code Files.walk} but never traversed, so every source
   * behind it silently vanishes — a per-entry skip no root-path check can
   * see. The walk now RECORDS those entries and this method surfaces each
   * recording as one scan-global diagnostic. Recording never happens for
   * an entry that is itself a declared root path (#207 owns symlinked
   * declared roots — at most one of the two codes names the same physical
   * link) or inside a #68-excluded subtree (nothing there governs the
   * scan). A symlink to a regular file falls through to the selection
   * filters and CONTRIBUTES when its own name ends in .java
   * ({@code Files.isRegularFile} follows links); it never fires. The path
   * is the link RELATIVE to its owning walked root — stable and
   * caller-resolvable against the declaredPath, never an adapter-resolved
   * absolute disk path (the #33 leak precedent). Over-report is the
   * accepted direction: the walk cannot know what lies beyond a link
   * without following it.
   *
   * <p>Issue #233 (added in the same method): every included root is a
   * present non-symlink directory (the #207 set is empty) yet the walk
   * selected ZERO source files — the scan is silently clean while nothing
   * was analyzed, covering both emptiness shapes (empty on disk and
   * emptied by the #68 most-specific-root filter). ONE per-scan
   * diagnostic, never per-root: a not-yet-populated module among
   * contributing roots is a legal state, but a completely empty
   * source-backed scan never looks clean. Disjoint by construction from
   * #154 (which needs the included set empty — this requires it
   * non-empty) and from #207 (whose non-empty set suppresses this).
   * Fires for the unset input mode too, which reads as SOURCE_TREE;
   * SOURCE_ARCHIVE/BINARY_ARCHIVE never reach the walk. Issue #237
   * item B: the scanner argument is null when the caller's gate
   * (SOURCE_TREE or SPRING_BOOT) excluded construction — this method
   * returns at its own mode/included-set gate before reading it.
   */
  private static List<SemanticCallFacts.Diagnostic> sourceTreeWalkDiagnostics(
      AnalysisContext context, boolean allIncludedRootsPresent,
      SourceMetadataScanner scanner) {
    if (context.inputMode() != AnalysisContext.InputMode.SOURCE_TREE
        || context.includedSourceRoots().isEmpty()) {
      return List.of();
    }
    List<SemanticCallFacts.Diagnostic> result = new ArrayList<>();
    for (Map.Entry<Path, AnalysisContext.SourceRoot> skipped :
        scanner.skippedSymbolicLinks().entrySet()) {
      AnalysisContext.SourceRoot root = skipped.getValue();
      String relative = root.path().relativize(skipped.getKey()).toString()
          .replace(skipped.getKey().getFileSystem().getSeparator(), "/");
      result.add(new SemanticCallFacts.Diagnostic(
          "source_tree_unwalked_symbolic_link",
          relative,
          "symbolic link " + relative + " inside declared source root "
              + root.declaredPath() + " [" + root.scope() + ", included]"
              + " is not followed by the source walk (required=" + root.required()
              + "); nothing beyond it is read"));
    }
    if (allIncludedRootsPresent && scanner.selectedEntriesEmpty()) {
      result.add(new SemanticCallFacts.Diagnostic(
          "source_tree_empty_source_scan",
          context.includedSourceRoots().get(0).declaredPath(),
          "the source walk selected no source files from "
              + context.includedSourceRoots().size() + " included source roots ("
              + context.includedSourceRoots().stream()
                  .map(root -> root.declaredPath() + " [" + root.scope() + ", included]")
                  .collect(java.util.stream.Collectors.joining(", "))
              + "); the source-backed scan is empty"));
    }
    return result;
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
   * for the whole scan and must stay visible on the facts output. Issue #237
   * item B: the scanner argument is null for non-SPRING_BOOT runs — this
   * method returns at its framework gate before reading it.
   */
  private static List<SemanticCallFacts.Diagnostic> springDataDiagnostics(
      AnalysisContext context, SourceMetadataScanner scanner) {
    if (context.framework() != AnalysisContext.Framework.SPRING_BOOT) {
      return List.of();
    }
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
