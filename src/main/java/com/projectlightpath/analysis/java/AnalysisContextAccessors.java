package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Shared immutable state and accessors for one analysis context. */
abstract class AnalysisContextAccessors {
  final String id;
  final AnalysisContext.Framework framework;
  final String frameworkVersion;
  final String fixtureId;
  final int javaRelease;
  final Path repositoryRoot;
  final Path applicationClasses;
  final String selectedProfile;
  final AnalysisContext.Scope analysisScope;
  final List<AnalysisContext.SourceRoot> sourceRoots;
  final List<AnalysisContext.SourceRoot> generatedSourceRoots;
  final List<Path> dependencyClasspath;
  final boolean dependencyClasspathRequired;
  final AnalysisContext.InputMode inputMode;
  final List<Path> sourceArchives;
  final AnalysisContext.DependencyCoordinateManifest dependencyCoordinateManifest;
  final List<AnalysisContext.FrameworkMetadata> frameworkMetadata;
  final AnalysisContext.FrameworkBindingMetadata frameworkBindingMetadata;
  final AnalysisContext.Provenance provenance;
  final AnalysisContext.Handoff handoff;
  final String contextDigest;

  AnalysisContextAccessors(AnalysisContext.Builder builder) {
    id = AnalysisContext.requireValue(builder.id, "context id");
    framework = java.util.Objects.requireNonNull(builder.framework, "framework");
    frameworkVersion = AnalysisContext.requireValue(builder.frameworkVersion, "framework version");
    fixtureId = AnalysisContext.requireValue(builder.fixtureId, "fixture id");
    if (builder.javaRelease <= 0) {
      throw new IllegalArgumentException("java release must be positive");
    }
    javaRelease = builder.javaRelease;
    repositoryRoot = AnalysisContext.normalize(builder.repositoryRoot, "repository root");
    applicationClasses = AnalysisContext.normalize(builder.applicationClasses, "application classes");
    selectedProfile = AnalysisContext.requireValue(builder.selectedProfile, "selected profile");
    analysisScope = java.util.Objects.requireNonNull(builder.analysisScope, "analysis scope");
    sourceRoots = List.copyOf(builder.sourceRoots);
    generatedSourceRoots = List.copyOf(builder.generatedSourceRoots);
    dependencyClasspath = builder.dependencyClasspath.stream()
        .map(path -> AnalysisContext.normalize(path, "dependency classpath entry"))
        .toList();
    dependencyClasspathRequired = builder.dependencyClasspathRequired;
    inputMode = builder.inputMode;
    sourceArchives = builder.sourceArchives.stream()
        .map(path -> AnalysisContext.normalize(path, "source archive"))
        .toList();
    dependencyCoordinateManifest = java.util.Objects.requireNonNull(
        builder.dependencyCoordinateManifest, "dependency coordinate manifest");
    frameworkMetadata = List.copyOf(builder.frameworkMetadata);
    frameworkBindingMetadata = java.util.Objects.requireNonNull(
        builder.frameworkBindingMetadata, "framework binding metadata");
    provenance = java.util.Objects.requireNonNull(builder.provenance, "provenance");
    handoff = java.util.Objects.requireNonNull(builder.handoff, "handoff");
    contextDigest = AnalysisContext.optionalFingerprint(
        builder.contextDigest, "contextDigest");
  }

  public String id() {
    return id;
  }

  public AnalysisContext.Framework framework() {
    return framework;
  }

  public String frameworkVersion() {
    return frameworkVersion;
  }

  public String fixtureId() {
    return fixtureId;
  }

  public int javaRelease() {
    return javaRelease;
  }

  public Path repositoryRoot() {
    return repositoryRoot;
  }

  public Path applicationClasses() {
    return applicationClasses;
  }

  public String selectedProfile() {
    return selectedProfile;
  }

  public AnalysisContext.Scope analysisScope() {
    return analysisScope;
  }

  public List<AnalysisContext.SourceRoot> sourceRoots() {
    return sourceRoots;
  }

  public List<AnalysisContext.SourceRoot> generatedSourceRoots() {
    return generatedSourceRoots;
  }

  /**
   * #245: the VPE-supplied context digest, validated at the wire and
   * passed through — the adapter never derives it (VPE keys
   * GraphEvidenceReport from the context; see PLAN-245.md).
   * Null when the serialized context omits it.
   */
  public String contextDigest() {
    return contextDigest;
  }

  /** Returns source roots explicitly included in this analysis. */
  public List<AnalysisContext.SourceRoot> includedSourceRoots() {
    List<AnalysisContext.SourceRoot> result = new ArrayList<>();
    result.addAll(sourceRoots.stream()
        .filter(AnalysisContext.SourceRoot::included)
        .filter(root -> root.scope() == analysisScope)
        .toList());
    result.addAll(generatedSourceRoots.stream()
        .filter(AnalysisContext.SourceRoot::included)
        .filter(root -> root.scope() == analysisScope)
        .toList());
    return List.copyOf(result);
  }

  /**
   * Most-specific-first list of every declared root (source and
   * generated, ANY inclusion or scope) — the resolution order for
   * {@link #includesSourceFile}.
   */
  List<AnalysisContext.SourceRoot> declaredRootsBySpecificity() {
    List<AnalysisContext.SourceRoot> declared =
        new ArrayList<>(sourceRoots());
    declared.addAll(generatedSourceRoots());
    return AnalysisContext.rootsBySpecificity(declared);
  }

  /**
   * Reports whether one source file under a walked included root stays
   * in the analysis scope (issue #68): the file's most-specific
   * DECLARED containing root must be included and in the analysis
   * scope, so a nested excluded or out-of-scope root never contributes
   * files to the parent's walk. The most-specific root governs — an
   * included nested root under an excluded parent still contributes.
   * The safe default when no declared root contains the file is
   * {@code true} (the walked root, already included, governs).
   */
  boolean includesSourceFile(
      Path file, List<AnalysisContext.SourceRoot> declaredBySpecificity) {
    Path normalized = file.toAbsolutePath().normalize();
    for (AnalysisContext.SourceRoot root : declaredBySpecificity) {
      if (normalized.startsWith(root.path())) {
        return root.included() && root.scope() == analysisScope;
      }
    }
    return true;
  }

  public List<Path> dependencyClasspath() {
    return dependencyClasspath;
  }

  public boolean dependencyClasspathRequired() {
    return dependencyClasspathRequired;
  }

  /** Returns the caller-selected input mode; an unset mode reads as SOURCE_TREE. */
  public AnalysisContext.InputMode inputMode() {
    return inputMode == null ? AnalysisContext.InputMode.SOURCE_TREE : inputMode;
  }

  /** Returns the caller-selected mode, or null when the caller left it unset. */
  AnalysisContext.InputMode explicitInputMode() {
    return inputMode;
  }

  /** Returns the source archives selected for SOURCE_ARCHIVE runs. */
  public List<Path> sourceArchives() {
    return sourceArchives;
  }

  public AnalysisContext.DependencyCoordinateManifest dependencyCoordinateManifest() {
    return dependencyCoordinateManifest;
  }

  public List<AnalysisContext.FrameworkMetadata> frameworkMetadata() {
    return frameworkMetadata;
  }

  public AnalysisContext.FrameworkBindingMetadata frameworkBindingMetadata() {
    return frameworkBindingMetadata;
  }

  public List<AnalysisContext.BindingCandidateMetadata> bindingCandidates() {
    return frameworkBindingMetadata.candidates();
  }

  public List<AnalysisContext.ResolvedBindingMetadata> resolvedBindings() {
    return frameworkBindingMetadata.resolvedBindings();
  }

  public List<AnalysisContext.ProxyTargetMetadata> proxyTargetMetadata() {
    return frameworkBindingMetadata.proxyTargets();
  }

  public AnalysisContext.Provenance provenance() {
    return provenance;
  }

  public AnalysisContext.Handoff handoff() {
    return handoff;
  }

  /** Reports whether a framework metadata artifact was observed. */
  public boolean metadataObserved(String metadataId) {
    return frameworkMetadata.stream()
        .anyMatch(item -> item.id().equals(metadataId)
            && item.status() == AnalysisContext.MetadataStatus.OBSERVED);
  }

  /** Looks up one framework metadata declaration by ID. */
  public Optional<AnalysisContext.FrameworkMetadata> metadata(String metadataId) {
    return frameworkMetadata.stream()
        .filter(item -> item.id().equals(metadataId))
        .findFirst();
  }

  /** Returns a stable path relative to the selected source root for provenance. */
  public String displayPath(Path file) {
    Path normalized = file.toAbsolutePath().normalize();
    Optional<AnalysisContext.SourceRoot> root = AnalysisContext.mostSpecificRoot(
        normalized, includedSourceRoots());
    if (root.isPresent()) {
      Path relative = root.get().path().relativize(normalized);
      String suffix = relative.toString().replace(
          normalized.getFileSystem().getSeparator(), "/");
      return suffix.isEmpty()
          ? root.get().declaredPath()
          : root.get().declaredPath() + "/" + suffix;
    }
    return normalized.toString();
  }
}
