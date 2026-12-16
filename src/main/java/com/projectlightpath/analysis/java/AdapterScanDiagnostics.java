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
    return scanDiagnostics(context, null);
  }

  /**
   * The item-B/item-C scanner gate, stated ONCE (implementation review
   * round 1, finding 1 — the previously textually duplicated predicate
   * at the adapter and here could drift apart, resurrecting the
   * two-walk divergence with no cell to catch it). A scanner is
   * constructed exactly for the shapes that read it: SOURCE_TREE input
   * mode (the unset mode reads as SOURCE_TREE; walk-based #232/#233
   * codes and the #207 walk-state derivation) or SPRING_BOOT framework
   * (the Spring Data pass). Every other shape reads no scanner.
   */
  static boolean needsScanner(AnalysisContext context) {
    return context.inputMode() == AnalysisContext.InputMode.SOURCE_TREE
        || context.framework() == AnalysisContext.Framework.SPRING_BOOT;
  }

  /**
   * CR-M5 (CodeRabbit round 1, PLAN-267 §10.1(a)-(c)): the Router
   * visibility sub-producer — rejected router config files and
   * compile-wide failures become scan-global diagnostics so a Spring
   * scan with no ServiceLoader edges never drops Router facts as a
   * silent clean scan. Gated on SPRING_BOOT (the Router rows' gate);
   * SKIPPED when ServiceLoader edges exist in the materialized graph —
   * the {@code withSourceDiagnostics} lane then covers every error
   * file plus the compile-wide failure (the one-shared-rule dedup; the
   * synchronous {@code hasServiceLoaderEdges} precedent,
   * ProviderFactNormalizer:60-64). Because the channel only fires on
   * the NO-SL-edge side, a router diagnostic and a ServiceLoader edge
   * never coexist in one scan — the isUnique blast radius this channel
   * could in principle carry (an adapter-level diagnostic downgrades
   * every SL edge to POSSIBLE) is structurally unreachable HERE by
   * construction; the diagnostic instead makes the dropped Router
   * surface itself visible on the facts output. If the skip rule ever
   * changes, the blast radius becomes live and MUST be re-documented
   * (the AGENTS commit-message rule).
   */
  static List<SemanticCallFacts.Diagnostic> routerDiagnostics(
      AnalysisContext context, SourceMetadataScanner scanner, AnalysisGraph graph) {
    if (context.framework() != AnalysisContext.Framework.SPRING_BOOT
        || scanner == null) {
      return List.of();
    }
    boolean hasServiceLoaderEdges = graph.calls().stream()
        .anyMatch(edge -> edge.relationshipType().equals("service_loader"));
    if (hasServiceLoaderEdges) {
      return List.of();
    }
    return JavacRegistrationCallSiteResolver.routerDiagnostics(scanner);
  }

  /**
   * Issue #237 item C — one walk, one truth: derives the adapter-level
   * scan-global diagnostics from the SHARED scanner's cached walk (the
   * run's root-state snapshot) instead of independent disk pre-checks.
   * The #207 missing-root codes (both detail variants) and the #233
   * all-present conjunct read
   * {@link SourceMetadataScannerState#walkRootOutcomes()} — the
   * per-record walk-time truth — so a root vanishing or appearing
   * between check and walk (or between the two walks) can no longer
   * diverge the diagnostic channel from the facts: both read the same
   * snapshot. A null shared scanner falls back to the item-B gate
   * (SOURCE_TREE or SPRING_BOOT construct; other modes'
   * sub-producers gate out before any scanner consult), preserving
   * the context-only entry point's behavior exactly. #246 §CR2 Q5
   * ERRATUM (impl-review round-1 finding 3): the adapter now
   * constructs the shared scanner for EVERY run whose selected model
   * is the BoundedFrameworkModel (the private-scanner replacement)
   * — a scanner reference may arrive where the pre-Q5 form passed
   * null, but the sub-producers' gate-out order makes the
   * diagnostics byte-identical on every shape (the round's
   * blast-radius receipt; the old "other modes read no scanner /
   * dead-allocation" rationale is SUPERSEDED — the scanner is
   * alive on Bounded-model archive runs and carries the
   * declined-declaration channel). The deleted pre-check's mode conjuncts are RETAINED on
   * the derivation: SOURCE_ARCHIVE/BINARY_ARCHIVE runs never feed the
   * source-tree codes even when the shared scanner HAS walked
   * extracted roots (the SOURCE_ARCHIVE+SPRING_BOOT shape).
   */
  static List<SemanticCallFacts.Diagnostic> scanDiagnostics(
      AnalysisContext context, SourceMetadataScanner sharedScanner) {
    if (sharedScanner == null && needsScanner(context)) {
      // The shared gate (needsScanner): a null shared scanner means no
      // caller-side construction — construct ONLY for the shapes that
      // read it (BINARY_ARCHIVE/SOURCE_ARCHIVE non-SPRING runs read no
      // scanner; the dead-allocation removal, RESOLUTION-232-233
      // round-2 finding 2).
      sharedScanner = new SourceMetadataScanner(context);
    }
    List<SemanticCallFacts.Diagnostic> diagnostics =
        new ArrayList<>(sourceTreeZeroRootsDiagnostics(context));
    List<SemanticCallFacts.Diagnostic> missingRoots =
        sourceTreeMissingRootDiagnostics(context, sharedScanner);
    diagnostics.addAll(missingRoots);
    diagnostics.addAll(sourceTreeWalkDiagnostics(
        context, missingRoots.isEmpty(), sharedScanner));
    diagnostics.addAll(springDataDiagnostics(context, sharedScanner));
    return List.copyOf(diagnostics);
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

  private static List<SemanticCallFacts.Diagnostic> sourceTreeMissingRootDiagnostics(
      AnalysisContext context, SourceMetadataScanner scanner) {
    if (context.inputMode() != AnalysisContext.InputMode.SOURCE_TREE) {
      // Retained verbatim from the deleted pre-check (plan review
      // round 2, finding 1): the source-tree codes stay scoped to
      // SOURCE_TREE runs even when the shared scanner HAS walked
      // extracted roots (SOURCE_ARCHIVE+SPRING_BOOT).
      return List.of();
    }
    List<SemanticCallFacts.Diagnostic> result = new ArrayList<>();
    // One outcome PER ROOT RECORD of the shared walk — a duplicate
    // declaration backed by a missing path keeps its own fire (#207
    // decision 9; the (code, path, detail) canonical collapse at the
    // facts boundary remains the only dedup).
    for (SourceMetadataScannerState.RootWalkOutcome outcome :
        scanner.walkRootOutcomes()) {
      AnalysisContext.SourceRoot root = outcome.root();
      if (outcome.state() == SourceMetadataScannerState.RootWalkState.SYMBOLIC_LINK) {
        // The walk (plain Files.walk, no FOLLOW_LINKS) does not follow
        // a symlinked START, so any link at the root path contributes
        // zero files — the walk's own record, no separate probe.
        result.add(new SemanticCallFacts.Diagnostic(
            "source_tree_missing_declared_root",
            root.declaredPath(),
            "declared source root " + root.declaredPath() + " [" + root.scope()
                + ", included] is a symbolic link the source walk does not"
                + " follow (required=" + root.required()
                + "); its sources are excluded from the scan"));
        continue;
      }
      if (outcome.state() == SourceMetadataScannerState.RootWalkState.NOT_PRESENT) {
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
