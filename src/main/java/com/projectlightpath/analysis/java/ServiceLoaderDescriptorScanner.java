package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Resolves ServiceLoader edges against selected descriptor metadata. */
final class ServiceLoaderDescriptorScanner {
  private ServiceLoaderDescriptorScanner() {}

  static Scan scan(AnalysisContext context) {
    return ServiceLoaderDescriptorReader.scan(context);
  }

  static Scan scan(
      AnalysisContext context, SootUpInputLocationFactory.DependencyResolution dependencies) {
    return ServiceLoaderDescriptorReader.scan(context, dependencies);
  }

  static Scan scan(
      AnalysisContext context,
      SootUpInputLocationFactory.DependencyResolution dependencies,
      ServiceLoaderDescriptorSource.ScanState state) {
    return ServiceLoaderDescriptorReader.scan(context, dependencies, state);
  }

  /**
   * Adds the files javac rejected to the scan diagnostics. This is scan-global,
   * as required for descriptor diagnostics: one source error downgrades every
   * ServiceLoader edge in the scan to POSSIBLE.
   */
  static Scan withSourceDiagnostics(Scan scan, SourceMetadataScanner scanner) {
    Map<Path, String> errors = JavacServiceLoaderSiteResolver.errors(scanner);
    Optional<JavacServiceLoaderSiteResolver.Failure> failure =
        JavacServiceLoaderSiteResolver.failure(scanner);
    if (errors.isEmpty() && failure.isEmpty()) {
      return scan;
    }
    List<Diagnostic> diagnostics = new ArrayList<>(scan.diagnostics());
    failure.ifPresent(item -> diagnostics.add(
        new Diagnostic(item.code(), "selected-sources", item.detail())));
    errors.forEach((path, detail) -> diagnostics.add(new Diagnostic(
        "javac_source_error", diagnosticPath(scanner, path), detail)));
    return new Scan(scan.descriptors(), diagnostics, scan.limitations());
  }

  static String diagnosticPath(SourceMetadataScanner scanner, Path path) {
    Path root = scanner.context.repositoryRoot().toAbsolutePath().normalize();
    if (path.startsWith(root)) {
      return root.relativize(path).toString();
    }
    Path fileName = path.getFileName();
    return fileName == null ? "<external>" : "<external>/" + fileName;
  }

  static Resolution resolve(
      AnalysisContext context,
      CallEdge edge,
      Scan scan,
      SourceMetadataScanner scanner) {
    return resolve(context, edge, scan, scanner, new ServiceLoaderDescriptorEvidenceCache());
  }

  static Resolution resolve(
      AnalysisContext context,
      CallEdge edge,
      Scan scan,
      SourceMetadataScanner scanner,
      ServiceLoaderDescriptorEvidenceCache cache) {
    Scan effective = withSourceDiagnostics(scan, scanner);
    ServiceLoaderCallSiteReader.ServiceLoadHints hints =
        ServiceLoaderCallSiteReader.read(context, edge, effective, scanner);
    List<Descriptor> descriptors = selectedDescriptors(hints, effective);
    Set<String> providers = providerNames(descriptors);
    boolean moduleVisibilityProven = descriptors.stream().noneMatch(Descriptor::moduleInfo);
    // Issue #87: eligibility is evaluated whenever a sole provider is
    // selected (the evidence attribute rides every resolution); the
    // DOWNGRADE applies only when the selection would otherwise be unique.
    ServiceLoaderProviderEligibility.Eligibility eligibility = null;
    if (providers.size() == 1) {
      eligibility = cache.eligibility(context, providers.iterator().next());
    }
    boolean unique =
        isUnique(hints, edge, effective, descriptors, providers, moduleVisibilityProven)
            && (eligibility == null
                || !ServiceLoaderProviderEligibility.Eligibility.INELIGIBLE
                    .equals(eligibility.status()));
    String selection = selection(descriptors, unique);
    return new Resolution(
        certainty(edge, unique),
        evidence(edge, hints, effective, descriptors, providers, selection, cache, eligibility),
        limitation(unique, effective, descriptors, moduleVisibilityProven, eligibility,
            providers));
  }

  private static List<Descriptor> selectedDescriptors(
      ServiceLoaderCallSiteReader.ServiceLoadHints hints, Scan scan) {
    java.util.Map<DescriptorIdentity, Descriptor> selected = new java.util.LinkedHashMap<>();
    scan.descriptors().stream()
        .filter(item -> hints.serviceTypes().contains(item.serviceType()))
        .forEach(item -> selected.merge(
            DescriptorIdentity.from(item), item,
            (first, next) -> first.classpathBacked() || !next.classpathBacked()
                ? first : next));
    return List.copyOf(selected.values());
  }

  private static Set<String> providerNames(List<Descriptor> descriptors) {
    return descriptors.stream()
        .flatMap(item -> item.providers().stream())
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  private static boolean isUnique(
      ServiceLoaderCallSiteReader.ServiceLoadHints hints,
      CallEdge edge,
      Scan scan,
      List<Descriptor> descriptors,
      Set<String> providers,
      boolean moduleVisibilityProven) {
    return !hints.explicitClassLoader()
        && hints.callSiteBound()
        && providers.size() == 1
        && descriptors.stream().noneMatch(Descriptor::malformed)
        && descriptors.stream().anyMatch(Descriptor::classpathBacked)
        && scan.diagnostics().isEmpty()
        && moduleVisibilityProven
        && providers.contains(edge.callee().owner());
  }

  private static SemanticCallFacts.Certainty certainty(CallEdge edge, boolean unique) {
    if (edge.certaintyHint() == SemanticCallFacts.Certainty.UNRESOLVED) {
      return SemanticCallFacts.Certainty.UNRESOLVED;
    }
    return unique ? SemanticCallFacts.Certainty.DEFINITE : SemanticCallFacts.Certainty.POSSIBLE;
  }

  private static String selection(List<Descriptor> descriptors, boolean unique) {
    if (descriptors.isEmpty()) {
      return "not_observed";
    }
    return unique ? "unique" : "ambiguous";
  }

  private static List<SemanticCallFacts.Evidence> evidence(
      CallEdge edge,
      ServiceLoaderCallSiteReader.ServiceLoadHints hints,
      Scan scan,
      List<Descriptor> descriptors,
      Set<String> providers,
      String selection,
      ServiceLoaderDescriptorEvidenceCache cache) {
    return evidence(edge, hints, scan, descriptors, providers, selection, cache, null);
  }

  private static List<SemanticCallFacts.Evidence> evidence(
      CallEdge edge,
      ServiceLoaderCallSiteReader.ServiceLoadHints hints,
      Scan scan,
      List<Descriptor> descriptors,
      Set<String> providers,
      String selection,
      ServiceLoaderDescriptorEvidenceCache cache,
      ServiceLoaderProviderEligibility.Eligibility eligibility) {
    List<SemanticCallFacts.Evidence> evidence = new ArrayList<>();
    evidence.add(resolutionEvidence(edge, hints, descriptors, providers, selection, eligibility));
    descriptors.stream()
        .map(descriptor -> cache.descriptor(descriptor, selection))
        .forEach(evidence::add);
    scan.diagnostics().stream()
        .map(cache::diagnostic)
        .forEach(evidence::add);
    return List.copyOf(evidence);
  }

  private static SemanticCallFacts.Evidence resolutionEvidence(
      CallEdge edge,
      ServiceLoaderCallSiteReader.ServiceLoadHints hints,
      List<Descriptor> descriptors,
      Set<String> providers,
      String selection) {
    return resolutionEvidence(edge, hints, descriptors, providers, selection, null);
  }

  private static SemanticCallFacts.Evidence resolutionEvidence(
      CallEdge edge,
      ServiceLoaderCallSiteReader.ServiceLoadHints hints,
      List<Descriptor> descriptors,
      Set<String> providers,
      String selection,
      ServiceLoaderProviderEligibility.Eligibility eligibility) {
    Map<String, String> attributes = new java.util.LinkedHashMap<>();
    attributes.put("basis", "selected classpath ServiceLoader metadata");
    attributes.put("descriptorStatus", descriptors.isEmpty() ? "not_observed" : "observed");
    attributes.put("descriptorCount", Integer.toString(descriptors.size()));
    attributes.put("providerCount", Integer.toString(providers.size()));
    attributes.put(
        "classpathBackedDescriptorCount",
        Integer.toString((int) descriptors.stream().filter(Descriptor::classpathBacked).count()));
    attributes.put("providerCandidates", String.join(",", providers));
    attributes.put("selection", selection);
    attributes.put("callSiteBound", Boolean.toString(hints.callSiteBound()));
    attributes.put("classLoaderSelection", hints.explicitClassLoader() ? "explicit" : "default_context");
    // Issue #87: per-provider eligibility evidence — visibility-only (the
    // #62/#76 channel), never scan.diagnostics() (whose blast radius is
    // scan-global).
    if (eligibility != null) {
      attributes.put("providerEligibility", eligibility.status());
      if (eligibility.reason() != null) {
        attributes.put("providerEligibilityReason", eligibility.reason());
      }
      if (eligibility.basis() != null) {
        attributes.put("providerEligibilityBasis", eligibility.basis());
      }
    }
    String serviceType = descriptors.stream().map(Descriptor::serviceType).distinct().findFirst()
        .orElse(hints.serviceTypes().size() == 1 ? hints.serviceTypes().iterator().next() : null);
    if (serviceType != null) {
      attributes.put("serviceType", serviceType);
    }
    return new SemanticCallFacts.Evidence(
        "service_loader_resolution", edge.sourcePath(), List.of(edge.callee().displayName()),
        edge.line() > 0 ? edge.line() : null, attributes);
  }

  static SemanticCallFacts.Evidence descriptorEvidence(
      Descriptor descriptor, String selection) {
    Map<String, String> attributes = new java.util.LinkedHashMap<>();
    attributes.put(
        "basis", descriptor.moduleInfo()
            ? "module-info provides declaration" : "META-INF/services descriptor");
    attributes.put("serviceType", descriptor.serviceType());
    attributes.put("providerCount", Integer.toString(descriptor.providers().size()));
    attributes.put("providers", String.join(",", descriptor.providers()));
    attributes.put("descriptorKind", descriptor.kind());
    attributes.put("descriptorFingerprint", descriptor.fingerprint());
    attributes.put("descriptorStatus", descriptor.malformed() ? "malformed" : "observed");
    if (!descriptor.malformedEntries().isEmpty()) {
      attributes.put("malformedProviderEntries", String.join("|", descriptor.malformedEntries()));
    }
    attributes.put("selection", selection);
    // Issue #69 provenance labels: the admission mechanism and, when the
    // descriptor's real path sits under a declared source root, that root's
    // scope/inclusion — explicit selection overrides root-scope exclusion
    // BY DESIGN, and the label is what makes that override never-silent.
    attributes.put("descriptorProvenance", descriptor.origin().mechanism());
    if (descriptor.origin().rootScope() != null) {
      attributes.put("descriptorRootScope", descriptor.origin().rootScope());
    }
    if (descriptor.moduleInfo()) {
      attributes.put("moduleVisibility", "not_proven");
    }
    return new SemanticCallFacts.Evidence(
        "service_loader_descriptor", descriptor.path(), List.of(descriptor.serviceType()), null,
        attributes);
  }

  static SemanticCallFacts.Evidence diagnosticEvidence(Diagnostic diagnostic) {
    return new SemanticCallFacts.Evidence(
        "service_loader_scan_diagnostic", diagnostic.path(), List.of(), null,
        Map.of(
            "diagnosticCode", diagnostic.code(),
            "detail", diagnostic.detail(),
            "scanStatus", "incomplete"));
  }

  private static String limitation(
      boolean unique,
      Scan scan,
      List<Descriptor> descriptors,
      boolean moduleVisibilityProven,
      ServiceLoaderProviderEligibility.Eligibility eligibility,
      Set<String> providers) {
    String base;
    if (unique) {
      base = null;
    } else if (!scan.diagnostics().isEmpty()) {
      base = "Selected ServiceLoader metadata scan reported: " + scan.diagnostics().stream()
          .map(Diagnostic::code).distinct().sorted().collect(Collectors.joining(", ")) + ".";
    } else if (descriptors.stream().anyMatch(Descriptor::malformed)) {
      base = "Selected ServiceLoader descriptor contains malformed provider metadata; runtime selection is not proven unique.";
    } else if (!moduleVisibilityProven) {
      base = "module-info provides evidence is possible; selected loader module visibility is not explicit.";
    } else if (!scan.limitations().isEmpty()) {
      base = scan.limitations().stream().collect(Collectors.joining(" ")) + ".";
    } else {
      base = "ServiceLoader registration or runtime classloader selection is not unique.";
    }
    // Issue #87: the eligibility sentence is APPENDED after the existing
    // first-match-wins chain — one limitation string, composed explicitly.
    if (eligibility != null
        && ServiceLoaderProviderEligibility.Eligibility.INELIGIBLE.equals(eligibility.status())) {
      String provider = providers.isEmpty() ? "" : providers.iterator().next();
      String sentence = "ServiceLoader provider " + provider
          + " cannot be instantiated by ServiceLoader (" + eligibility.reason() + ").";
      return base == null ? sentence : base + " Additionally, " + sentence;
    }
    return base;
  }

  record Scan(List<Descriptor> descriptors, List<Diagnostic> diagnostics,
      List<String> limitations) {
    Scan {
      descriptors = List.copyOf(descriptors);
      diagnostics = List.copyOf(diagnostics == null ? List.of() : diagnostics);
      limitations = List.copyOf(limitations == null ? List.of() : limitations);
    }

    Scan(List<Descriptor> descriptors, List<Diagnostic> diagnostics) {
      this(descriptors, diagnostics, List.of());
    }

    Scan(List<Descriptor> descriptors) {
      this(descriptors, List.of(), List.of());
    }

    /** Returns a copy with additional scan-global diagnostics appended. */
    Scan withAdditionalDiagnostics(List<Diagnostic> additional) {
      return new Scan(descriptors,
          java.util.stream.Stream.concat(
              diagnostics.stream(),
              (additional == null ? List.<Diagnostic>of() : additional).stream()).toList(),
          limitations);
    }
  }

  record Diagnostic(String code, String path, String detail) {}

  record Resolution(
      SemanticCallFacts.Certainty certainty,
      List<SemanticCallFacts.Evidence> evidence,
      String limitation) {}

  record Descriptor(
      String serviceType,
      List<String> providers,
      String path,
      String fingerprint,
      String kind,
      List<String> malformedEntries,
      DescriptorOrigin origin) {
    Descriptor {
      providers = List.copyOf(providers);
      malformedEntries = List.copyOf(malformedEntries);
    }

    Descriptor(String serviceType, List<String> providers, String path,
        String fingerprint, String kind, List<String> malformedEntries) {
      this(serviceType, providers, path, fingerprint, kind, malformedEntries,
          DescriptorOrigin.UNCLASSIFIED);
    }

    /** True when the descriptor comes only from a source-root resource tree. */
    boolean sourceOnly() {
      return "source_meta_inf_services".equals(kind);
    }

    /** True when the descriptor is backed by output, a dependency, or a selection. */
    boolean classpathBacked() {
      return !sourceOnly();
    }

    boolean malformed() {
      return !malformedEntries.isEmpty();
    }

    boolean moduleInfo() {
      return kind.equals("module_info");
    }
  }

  /**
   * How one descriptor was admitted (issue #69): the admission mechanism
   * (which scan arm found it) and, when its real path sits under a declared
   * source root, that root's scope and inclusion — the provenance label that
   * makes explicit selection never-silent.
   */
  record DescriptorOrigin(String mechanism, String rootScope) {
    static final DescriptorOrigin UNCLASSIFIED = new DescriptorOrigin("unclassified", null);
  }

  private record DescriptorIdentity(
      String serviceType,
      List<String> providers,
      String fingerprint,
      List<String> malformedEntries) {
    static DescriptorIdentity from(Descriptor descriptor) {
      return new DescriptorIdentity(
          descriptor.serviceType(),
          descriptor.providers(),
          descriptor.fingerprint(),
          descriptor.malformedEntries());
    }
  }
}
