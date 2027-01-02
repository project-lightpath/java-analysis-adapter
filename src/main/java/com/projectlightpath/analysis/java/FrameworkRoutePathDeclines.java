package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import java.util.List;
import java.util.Set;

/**
 * The route-path lane's consult-blindness gates (the PMD-forced
 * placement, relocating both gates out of {@code FrameworkRouteScanning}
 * — the ArcVetoScanning/InjectionMemberScanning precedent). The Spring
 * CLASS-lane gate is a behavior-identical relocation; the METHOD-lane
 * gate adds the slice's per-root occurrence tie beside the escape
 * trigger (the LIVE-lane term per the slice's plan).
 */
final class FrameworkRoutePathDeclines {
  private FrameworkRoutePathDeclines() {}

  /**
   * The Quarkus method-path canonical set, cached static: the registry
   * row for (ROUTE_METHOD_VALUE, "Path") is constant data, and the
   * gate runs per route annotation per method - the per-call registry
   * rebuild was a hot-path cost. The eager build is the deliberate
   * fail-fast direction: the row is pinned by the registry's own
   * construction, and a registry regression fails at class load
   * (visible in every gate test) rather than deferring to the Quarkus
   * arm at runtime.
   */
  private static final Set<String> QUARKUS_PATH_CANONICAL =
      AnnotationSurfaceRegistry.canonicalSet(
          AnnotationSurfaceRegistry.row(
              AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path"));

  /**
   * The Spring class-mapping canonical set, cached beside the Quarkus
   * constant: the class-lane gate probes the FIXED "RequestMapping"
   * name (constant registry data; the method lane's Spring set varies
   * by annotation name and stays a per-call lookup). Package-private:
   * the media sibling references the same constant - one copy, both
   * gates.
   */
  static final Set<String> SPRING_REQUEST_MAPPING_CANONICAL =
      SourceMetadataScanner.canonicalSpringAnnotationTypes("RequestMapping");

  /**
   * The wholesale escape decline at the Spring class lane: a
   * qualified canonical class-level mapping the canonical consult
   * dropped (certain on the degradation lane and for escapes OUTSIDE
   * import territory; an import-position escape is javac-grounded and
   * the consult admits — the LOCAL trigger is the blanket
   * approximation, over-declining there: the threading-family
   * residual) would emit the method routes WITHOUT the class prefix —
   * the class's routes suppress instead (a missed route, never a wrong
   * prefix). The probe masks annotation arguments while the consult's
   * parity set counts value-nested occurrences (TextLayer09 masks only
   * comments and string literals) — a value-nested dropped shape
   * evades the probe: miss-direction, the standing mask-divergence
   * residual. The Quarkus lane self-suppresses through the
   * quarkusClassPath requirement in methodPathsAllowed's tail.
   * The unresolved single-static root class carries NO term here
   * (unlike the method lane below): the Spring shapes never reach
   * this trigger — the scanner-backed route-annotation ENUMERATION
   * drops the qualified mapping upstream of the value chains (a
   * DIFFERENT consult from the null-scanner condition-VALUES chain,
   * which admits — the FCPV trigger fires before that supply for
   * exactly that reason; both premises hold because the chains
   * differ), and the Quarkus lane self-suppresses through the
   * quarkusClassPath requirement — a term would be unreachable dead
   * code. The springUnresolvedRootRouteShapesSelfSuppress cell is
   * the in-tree liveness receipt: when the enumeration's drop
   * behavior ever changes, that cell flips and this gate is
   * reassessed.
   */
  static boolean classPathEscapeDeclined(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceFile file,
      String classBlock,
      List<String> classPaths) {
    if (framework != AnalysisContext.Framework.SPRING_BOOT
        || !classPaths.isEmpty()) {
      return false;
    }
    return MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)
        && SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
            SourceMetadataScanner.maskAnnotationArguments(classBlock),
            "RequestMapping", SPRING_REQUEST_MAPPING_CANONICAL);
  }

  /**
   * The class-lane ROUTEABLE gate (behavior-identical relocation from
   * FrameworkRouteScanning, the same PMD-forced placement the escape
   * gates took): the Spring lane requires the controller stereotype;
   * the Quarkus lane requires a class path when the metadata carries
   * one; the Spring class-lane escape decline (above) suppresses the
   * consult-blind shape; and a Spring class carrying a canonical
   * class-level RequestMapping with NO path suppresses the class's
   * routes ENTIRELY (never routes without the prefix).
   */
  static boolean classRouteable(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceFile file,
      String classBlock,
      boolean quarkusClassPath,
      boolean springController,
      List<String> classPaths) {
    if (framework == AnalysisContext.Framework.SPRING_BOOT && !springController) {
      return false;
    }
    if (framework == AnalysisContext.Framework.QUARKUS
        && quarkusClassPath && classPaths.isEmpty()) {
      return false;
    }
    if (classPathEscapeDeclined(scanner, framework, file, classBlock, classPaths)) {
      return false;
    }
    return framework != AnalysisContext.Framework.SPRING_BOOT
        || !scanner.canonicalSpringAnnotation(file, classBlock, "RequestMapping")
        || !classPaths.isEmpty();
  }

  /**
   * The wholesale route-path decline at the route seam: the canonical
   * consult drops every qualified spelling on the degradation lane and
   * for escapes OUTSIDE import territory (an import-position escape is
   * javac-grounded and the consult admits — the LOCAL trigger is the
   * blanket approximation, over-declining there: the threading-family
   * residual), so a qualified canonical occurrence with an empty
   * method-path supply is a DROPPED path, never an absent one — the
   * route suppresses (a missed route, never a wrong one). RESIDUAL:
   * the probe tests occurrence PRESENCE, so a VALUE-LESS marker
   * spelling (a qualified @GetMapping or @Path carrying no path
   * argument) legitimately supplies nothing, yet its class-path-supplied
   * route is suppressed too — the accepted over-decline direction
   * (restricting the probe to value-bearing occurrences is the
   * owner-gated follow-up). The Quarkus probe always reads the
   * PATH-SUPPLYING row (the verb annotations iterate the gate with the
   * same empty supply); the probe masks annotation arguments while the
   * consult's parity set counts value-nested occurrences — a
   * value-nested dropped shape evades the probe: miss-direction, the
   * standing mask-divergence residual.
   */
  static boolean methodPathEscapeDeclined(
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework,
      SourceFile file,
      MethodInfo method,
      List<String> methodPaths,
      String annotationName) {
    if (!methodPaths.isEmpty()) {
      return false;
    }
    String probeName = framework == AnalysisContext.Framework.QUARKUS
        ? "Path" : annotationName;
    // The canonical-set authorities differ by arm BY DESIGN: the
    // Quarkus arm always reads the path-supplying row through probeName
    // ("Path" — annotationName itself iterates the verb names here, and
    // the verb iterations share this gate with the same empty supply);
    // the Spring arm reads the same route-annotation registry families
    // (SPRING_*_ANNOTATION_TYPES) that routeAnnotations itself
    // enumerates from, so an unknown name cannot reach this call and
    // the empty-set shape is unreachable.
    Set<String> canonical =
        framework == AnalysisContext.Framework.QUARKUS
            ? QUARKUS_PATH_CANONICAL
            : SourceMetadataScanner.canonicalSpringAnnotationTypes(probeName);
    // The consult-blindness classes, this arm's own views: the blanket
    // escape trigger (the by-design over-decline; the UNRESOLVED arm
    // never runs beside it) OR the per-root occurrence tie — the
    // unresolved single-static root of an OCCURRING root's FQN (the
    // open-world class — a dependency-gap holder is textually
    // indistinguishable from the type form, so the scanner-backed
    // supply's drop leaves the method's true paths unprovable and the
    // route must not mint degraded; a javax blindness never declines
    // a jakarta-only block — the tie is per root, never per set). The
    // Spring branch of the unresolved term is inert —
    // every Spring route shape self-suppresses on the unresolved class
    // (the scanner-backed annotation enumeration drops the qualified
    // mapping before this arm can matter; the
    // springUnresolvedRootRouteShapesSelfSuppress cell is the
    // in-tree receipt) — kept for the shared predicate's shape.
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)) {
      return SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
          SourceMetadataScanner.maskAnnotationArguments(method.annotationBlock()),
          probeName, canonical);
    }
    return MintArbitration.occurrenceRootUnresolved(
        scanner, file,
        SourceMetadataScanner.maskAnnotationArguments(method.annotationBlock()),
        probeName, canonical);
  }
}
