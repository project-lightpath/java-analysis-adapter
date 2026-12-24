package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Production integration boundary: SootUp base graph plus project-owned
 * FrameworkModel and AnalysisContext produces separate SemanticCallFacts sets.
 */
public final class JavaAnalysisAdapter {
  private final SootUpBaseGraphProvider baseGraphProvider;
  private final FrameworkModel frameworkModel;

  public JavaAnalysisAdapter() {
    this(new SootUpBaseGraphProvider(), null);
  }

  public JavaAnalysisAdapter(SootUpBaseGraphProvider baseGraphProvider) {
    this(baseGraphProvider, null);
  }

  public JavaAnalysisAdapter(SootUpBaseGraphProvider baseGraphProvider, FrameworkModel frameworkModel) {
    this.baseGraphProvider = Objects.requireNonNull(baseGraphProvider, "base graph provider");
    this.frameworkModel = frameworkModel;
  }

  /** Builds the provider graph before applying framework enrichment. */
  public SemanticCallFacts analyze(AnalysisContext context) {
    Objects.requireNonNull(context, "analysis context");
    if (context.inputMode() == AnalysisContext.InputMode.SOURCE_ARCHIVE) {
      return analyzeSourceArchive(context);
    }
    SootUpInputLocationFactory.DependencyResolution dependencies =
        SootUpInputLocationFactory.dependencyResolution(context);
    AnalysisGraph graph = baseGraphProvider.analyze(context, dependencies);
    return enrich(context, graph, () -> dependencies);
  }

  /**
   * SOURCE_ARCHIVE routing (issue #42): the archives are extracted to one
   * owner-only temp root, the extracted trees become the run's source roots
   * for the existing source/javac analysis path, and the descriptor scan
   * follows the mode routing (no binary scan of the archives themselves).
   * The final facts carry the caller's original context so the random
   * extraction root never reaches RunMetadata.
   */
  private SemanticCallFacts analyzeSourceArchive(AnalysisContext context) {
    try (ServiceArchiveExtractor.Extraction extraction =
        ServiceArchiveExtractor.extract(context.sourceArchives())) {
      AnalysisContext derived = withExtractedSourceRoots(context, extraction);
      SootUpInputLocationFactory.DependencyResolution dependencies =
          SootUpInputLocationFactory.dependencyResolution(derived);
      // An optional classpath that resolves to nothing (e.g. an empty
      // deps/* wildcard) must still reach enrichment so the scan emits
      // descriptor_metadata_unavailable_for_source_archive instead of the
      // graph provider's "no valid entries" rejection (PR #47 review CR-3).
      AnalysisContext graphContext = derived;
      if (dependencies.entries().isEmpty()
          && !derived.dependencyClasspathRequired()
          && !derived.dependencyClasspath().isEmpty()) {
        graphContext = withDependencyClasspath(derived, List.of());
      }
      AnalysisGraph graph = baseGraphProvider.analyze(graphContext, dependencies);
      SemanticCallFacts facts = enrich(derived, graph, () -> dependencies);
      // #246 §CR1 P10 (round-2 fold 5a): the re-wrap forwards the
      // declined-declaration records too — an archive run must not
      // silently drop them. PLAN-354 §5.1 R8: the compile-error
      // degradation rows forward the same way.
      return new SemanticCallFacts(
          context,
          graph,
          facts.providerFacts(),
          facts.frameworkFacts(),
          facts.links(),
          facts.diagnostics(),
          facts.declinedDeclarations(),
          facts.javacCompileErrorDegradedFiles());
    }
  }

  /** Copies the context with the extracted trees as its required source roots. */
  private static AnalysisContext withExtractedSourceRoots(
      AnalysisContext context, ServiceArchiveExtractor.Extraction extraction) {
    List<AnalysisContext.SourceRoot> roots = new ArrayList<>();
    for (int index = 0; index < extraction.archiveRoots().size(); index++) {
      roots.add(AnalysisContext.SourceRoot.source(
          extraction.declaredPaths().get(index),
          extraction.archiveRoots().get(index),
          AnalysisContext.Scope.PRODUCTION,
          true,
          null));
    }
    return copyContext(context, context.dependencyClasspath(), roots);
  }

  /** Copies the context with a replaced dependency classpath. */
  private static AnalysisContext withDependencyClasspath(
      AnalysisContext context, List<java.nio.file.Path> classpath) {
    return copyContext(context, classpath, context.sourceRoots());
  }

  /**
   * One context copy: the caller names the dependency classpath and the
   * source roots to install (the extracted trees for a SOURCE_ARCHIVE run,
   * or the original roots when only the classpath changes).
   */
  private static AnalysisContext copyContext(
      AnalysisContext context,
      List<java.nio.file.Path> dependencyClasspath,
      List<AnalysisContext.SourceRoot> sourceRoots) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(context.id())
        .framework(context.framework())
        .frameworkVersion(context.frameworkVersion())
        .fixtureId(context.fixtureId())
        .javaRelease(context.javaRelease())
        .repositoryRoot(context.repositoryRoot())
        .applicationClasses(context.applicationClasses())
        .selectedProfile(context.selectedProfile())
        .analysisScope(context.analysisScope())
        .inputMode(context.inputMode())
        .sourceArchives(context.sourceArchives())
        .extractedSourceRoots()
        .dependencyClasspathRequired(context.dependencyClasspathRequired())
        .dependencyClasspath(dependencyClasspath)
        .dependencyCoordinateManifest(context.dependencyCoordinateManifest())
        .frameworkBindingMetadata(context.frameworkBindingMetadata())
        .provenance(context.provenance())
        .handoff(context.handoff());
    for (AnalysisContext.FrameworkMetadata metadata : context.frameworkMetadata()) {
      builder.frameworkMetadata(metadata);
    }
    for (AnalysisContext.SourceRoot root : context.generatedSourceRoots()) {
      builder.generatedSourceRoot(root.declaredPath(), root.path(), root.scope(),
          root.included(), root.required(), root.fingerprint());
    }
    for (AnalysisContext.SourceRoot root : sourceRoots) {
      builder.sourceRoot(root.declaredPath(), root.path(), root.scope(), root.required(),
          root.fingerprint());
    }
    return builder.build();
  }

  /** Caller owns graph/input consistency; enrichment uses fresh, lazily resolved inputs. */
  public SemanticCallFacts analyze(AnalysisContext context, AnalysisGraph graph) {
    Objects.requireNonNull(context, "analysis context");
    Objects.requireNonNull(graph, "analysis graph");
    if (context.inputMode() == AnalysisContext.InputMode.SOURCE_ARCHIVE) {
      // Fail closed: a prebuilt graph cannot carry the extracted source
      // roots the single-argument path derives, so silently enriching it
      // would skip the source/javac half of the run (issue #42 review F1).
      throw new IllegalArgumentException(
          "inputMode SOURCE_ARCHIVE requires the single-argument analyze path");
    }
    return enrich(context, graph, () -> SootUpInputLocationFactory.dependencyResolution(context));
  }

  private SemanticCallFacts enrich(
      AnalysisContext context,
      AnalysisGraph graph,
      Supplier<SootUpInputLocationFactory.DependencyResolution> dependencies) {
    FrameworkModel selectedModel = frameworkModel == null
        ? FrameworkModels.forContext(context.framework())
        : frameworkModel;
    // Issue #237 item C: ONE walk per enrich run — the shared scanner's
    // lazily-cached walk is the run's root-state snapshot. The shared
    // gate (AdapterScanDiagnostics.needsScanner — stated once,
    // implementation review round 1 finding 1) keeps every other shape
    // scanner-free. #246 §CR2 Q5 (CR 4898901351): a run whose selected
    // model is the BoundedFrameworkModel builds its scanner HERE
    // regardless of the needsScanner verdict — that model would
    // otherwise construct a PRIVATE scanner (BoundedFrameworkModel's
    // enrich fallback) whose declined-declaration records never
    // reach the facts (SOURCE_ARCHIVE and the two-arg BINARY_ARCHIVE
    // shape; the delta receipted in RESOLUTION-246 §CR2). Memory is
    // DOWN, not neutral: the shared instance replaces the private
    // duplicate; the isUnique blast radius is safe (all four
    // scanDiagnostics sub-producers gate on SOURCE_TREE/SPRING_BOOT
    // BEFORE consulting a scanner, so no archive run gains
    // diagnostics — the plan-review round-1 F10 receipt).
    boolean modelBuildsItsOwnScanner =
        selectedModel instanceof BoundedFrameworkModel;
    SourceMetadataScanner sharedScanner =
        AdapterScanDiagnostics.needsScanner(context) || modelBuildsItsOwnScanner
            ? new SourceMetadataScanner(context) : null;
    List<SemanticCallFacts.Diagnostic> diagnostics =
        AdapterScanDiagnostics.scanDiagnostics(context, sharedScanner);
    // CR-M5 (CodeRabbit round 1) + CR2-3(a): the Router visibility
    // sub-producer — the same shared scanner, the same cached compile,
    // ONE pass, in BOTH arms (the skip removed, PLAN §11.1/§11.3). The
    // path-keyed router-codes-only dedup at the ProviderFactNormalizer
    // merge keeps the SL-edge arm's fact evidence single-carried (the
    // SL lane wins on path); the OUTPUT carries the router codes in
    // both arms. The isUnique blast radius rides the SL lane's own
    // entry in the SL-edge arm and fires via the router codes in the
    // no-SL-edge arm (the AGENTS commit-message rule — stated in the
    // GREEN commit message).
    List<SemanticCallFacts.Diagnostic> allDiagnostics =
        new ArrayList<>(diagnostics);
    allDiagnostics.addAll(
        AdapterScanDiagnostics.routerDiagnostics(context, sharedScanner));
    diagnostics = List.copyOf(allDiagnostics);
    // CodeRabbit CR-1 (PR #241): materialize the shared content
    // snapshot BEFORE any intervening IO — the walk above fixed the
    // root-state inventory, and this read fixes its CONTENT, so the
    // dependency/descriptor work in normalize and the enrichment passes
    // below can no longer observe a disk that drifted from the
    // snapshot (a root vanishing DURING that work used to abort the
    // run at the first per-file read). Behavior-identical on unmutated
    // disks: every constructing shape's consumers read the same cache
    // either way — the read only moves earlier. The residual
    // walk-to-read window (inside scanDiagnostics) is the documented
    // PLAN-237 §4.4 accepted shape: a loud, fail-closed
    // IllegalStateException — full containment would be a NEW
    // scan-global diagnostic outside #237's no-new-codes scope.
    if (sharedScanner != null) {
      sharedScanner.files();
    }
    List<SemanticCallFacts.Fact> providerFacts = new ArrayList<>(
        ProviderFactNormalizer.normalize(
            context, graph, dependencies, diagnostics, sharedScanner));
    List<SemanticCallFacts.Fact> frameworkFacts = attachExactProviderIdentities(
        // Package-private seam when the model carries it (the default
        // BoundedFrameworkModel); the public-interface path stays for
        // caller-supplied models, whose fresh-construction behavior is
        // unchanged.
        selectedModel instanceof BoundedFrameworkModel boundedModel
            ? boundedModel.enrich(context, graph, sharedScanner)
            : selectedModel.enrich(context, graph),
        providerFacts);
    // #246 §CR1 P10: the declined-declaration visibility records join
    // the facts (null-safe: the scanner-free shapes produce none).
    // PLAN-354 §5.1 R8: the compile-error degradation rows — the
    // scan-level sweep lives in JavacCompileErrorDegradation (the
    // PMD-forced placement, behavior identical).
    return new SemanticCallFacts(
        context,
        graph,
        providerFacts,
        frameworkFacts,
        links(providerFacts, frameworkFacts),
        diagnostics,
        sharedScanner == null
            ? List.of()
            : sharedScanner.declinedDeclarations(),
        // FIX batch M9 (consolidated round, family D1 — bot 5045013073):
        // the degradation sweep is SCANNER-GATED like its sibling
        // channel above (the null-guard ternary, the bot's own diff):
        // a scanner-free shape (non-SOURCE_TREE, non-Spring, non-bounded
        // model) builds NO mirror — JSSI.of(context) would construct
        // the index on shapes that read no scanner, contradicting the
        // JavacCompileErrorDegradation class contract ("scanner-free
        // shapes produce no rows") and paying the build cost.
        sharedScanner == null
            ? List.of()
            : JavacCompileErrorDegradation.files(context));
  }

  /** Abstains open-world dynamic evidence and attaches identities for eligible targets. */
  private static List<SemanticCallFacts.Fact> attachExactProviderIdentities(
      List<SemanticCallFacts.Fact> frameworkFacts,
      List<SemanticCallFacts.Fact> providerFacts) {
    List<SemanticCallFacts.Fact> result = new ArrayList<>();
    for (SemanticCallFacts.Fact frameworkFact : frameworkFacts) {
      if (DynamicCertaintyPolicy.isOpenWorldFrameworkFact(frameworkFact)) {
        result.add(frameworkFact.abstainDynamic());
        continue;
      }
      if (frameworkFact.derivedFrom() != null) {
        boolean providerExists = providerFacts.stream()
            .anyMatch(provider -> provider.id().equals(frameworkFact.derivedFrom())
                && provider.certainty() != SemanticCallFacts.Certainty.UNRESOLVED);
        result.add(providerExists
            ? frameworkFact
            : frameworkFact.withDerivedFrom(null));
        continue;
      }
      if (frameworkFact.relationshipType().equals("framework_entrypoint")) {
        result.add(frameworkFact);
        continue;
      }
      List<SemanticCallFacts.Fact> exactTargets = providerFacts.stream()
          .filter(provider -> provider.certainty() != SemanticCallFacts.Certainty.UNRESOLVED)
          .filter(provider -> provider.callee().equals(frameworkFact.callee()))
          .filter(provider -> targetDescriptorsMatch(frameworkFact, provider))
          .filter(provider -> !provider.relationshipType().equals("reflection"))
          .filter(provider -> !provider.relationshipType().equals("proxy_dispatch")
              || frameworkFact.relationshipType().equals("proxy_dispatch"))
          .toList();
      result.add(exactTargets.size() == 1
          ? frameworkFact.withDerivedFrom(exactTargets.get(0).id())
          : frameworkFact);
    }
    return List.copyOf(result);
  }

  /** Requires matching full target descriptors before creating an implicit provider link. */
  private static boolean targetDescriptorsMatch(
      SemanticCallFacts.Fact frameworkFact,
      SemanticCallFacts.Fact providerFact) {
    Optional<String> frameworkDescriptor = evidenceAttribute(frameworkFact, "targetDescriptor");
    Optional<String> providerDescriptor = evidenceAttribute(providerFact, "calleeSignature");
    return frameworkDescriptor.isPresent()
        && providerDescriptor.isPresent()
        && frameworkDescriptor.get().equals(providerDescriptor.get());
  }

  /** Finds a nonblank identity attribute in framework or provider evidence. */
  private static Optional<String> evidenceAttribute(
      SemanticCallFacts.Fact fact,
      String attribute) {
    return fact.evidence().stream()
        .map(evidence -> evidence.attributes().get(attribute))
        .filter(value -> value != null && !value.isBlank())
        .findFirst();
  }

  /** Creates non-replacing enrichment links for exact provider matches. */
  private static List<SemanticCallFacts.Link> links(
      List<SemanticCallFacts.Fact> providerFacts,
      List<SemanticCallFacts.Fact> frameworkFacts) {
    Map<String, SemanticCallFacts.Fact> providers = new HashMap<>();
    providerFacts.forEach(fact -> providers.put(fact.id(), fact));
    List<SemanticCallFacts.Link> result = new ArrayList<>();
    for (SemanticCallFacts.Fact frameworkFact : frameworkFacts) {
      if (DynamicCertaintyPolicy.isOpenWorldFrameworkFact(frameworkFact)) {
        continue;
      }
      if (frameworkFact.derivedFrom() == null
          && !frameworkFact.relationshipType().equals("framework_entrypoint")) {
        continue;
      }
      SemanticCallFacts.Fact provider = providers.get(frameworkFact.derivedFrom());
      if (provider != null && provider.certainty() != SemanticCallFacts.Certainty.UNRESOLVED) {
        result.add(new SemanticCallFacts.Link(
            frameworkFact.id(),
            provider.id(),
            "enriches_without_replacing",
            true));
      }
    }
    return List.copyOf(result);
  }

}
