package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * The wildcard trust-and-mark machinery of the annotation-surface
 * registry (#262 pilot, #268 generalization): the trusted
 * argument/source collectors and the per-kind visibility marker.
 * EXTRACTED from {@code AnnotationSurfaceRegistry} at #268 — a
 * PMD-forced, behavior-identical move (the registry's WMC crossed the
 * GodClass threshold when the condition/profile lane's source collector
 * landed beside the route argument collector; placement documented per
 * AGENTS).
 *
 * <p>#264 rewires the internals to the {@link WildcardBindingResolution}
 * ladder: a wildcard-bound simple spelling is adjudicated over the FULL
 * type universe (the declared-root walk + the declared binary inputs).
 * PROVEN_CANONICAL trusts (arguments or sources) with NO marker;
 * SHADOWED keeps the canonical-only fallback with NO marker (the
 * binding is proven not canonical); UNPROVABLE keeps the fallback and
 * fires the per-kind marker (the genuinely ambiguous shapes); the
 * class javadoc's former "the cross-file shadow can still flip the
 * binding" residual is CLOSED for every shape the declared universe
 * can prove.
 */
final class AnnotationSurfaceWildcard {

  /**
   * The trust-and-mark value fallback's argument list (the owner
   * direction, PR #263; the resolution is #264), or NULL when the
   * ladder does not PROVE the binding: when the full type universe
   * proves the wildcard-bound simple spelling canonical, its arguments
   * (plus the qualified-canonical ones') are TRUSTED for value
   * extraction. {@code methodTypeParameters} follows the ladder's
   * contract: NULL is the extraction's unparseable-list abstention
   * (never passed by callers — the ladder result then governs);
   * {@code List.of()} is the class-header-site spelling.
   */
  static List<String> trustedArguments(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      List<String> methodTypeParameters) {
    return trustedOccurrences(row, scanner, file, owner, rawBlock,
        methodTypeParameters, false);
  }

  /**
   * The SOURCES channel of the trust-and-mark fold (#268, resolved by
   * #264): the same ladder gate, collecting the occurrence SOURCE
   * spellings (the condition lane's evidence shape) instead of the
   * argument texts. NULL when the ladder does not prove the binding —
   * the caller falls back to the canonical occurrence sources.
   */
  static List<String> trustedSources(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      List<String> methodTypeParameters) {
    return trustedOccurrences(row, scanner, file, owner, rawBlock,
        methodTypeParameters, true);
  }

  /** The shared collector: the ladder gate, then the per-occurrence filter. */
  private static List<String> trustedOccurrences(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      List<String> methodTypeParameters, boolean sources) {
    if (verdict(row, scanner, file, owner, rawBlock, methodTypeParameters)
        != WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      return null;
    }
    List<String> result = new ArrayList<>();
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if (type.equals(row.simpleName())
          || AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
        result.add(sources ? occurrence.source() : occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The wildcard-ambiguity abstention evidence for one value-arm site
   * (NONE when unambiguous). Visibility-only by the #209
   * javacRouteAbstention channel contract: the marked facts keep their
   * textual values, certainty, status, limitation, and ID. The CODE is
   * per-kind (#268): the route rows keep
   * {@code route_values_wildcard_ambiguous}; the condition/profile rows
   * carry {@code profile_values_wildcard_ambiguous} /
   * {@code condition_values_wildcard_ambiguous} under their own
   * attribute families — never the fail-closed abstention fields, so
   * the #202 caps fire exactly as before. The #264 narrowing: the
   * marker fires ONLY on the ladder's UNPROVABLE verdict — PROVEN and
   * SHADOWED are definite, nothing is ambiguous.
   */
  static JavacAbstentionEvidence ambiguityEvidence(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity,
      List<String> methodTypeParameters) {
    return verdict(row, scanner, file, owner, rawBlock, methodTypeParameters)
            == WildcardBindingResolution.Verdict.UNPROVABLE
        ? new JavacAbstentionEvidence(
            markerCode(row.kind()), memberIdentity, List.of())
        : JavacAbstentionEvidence.NONE;
  }

  /**
   * The #264 ladder verdict for one row's wildcard-bound spelling — the
   * full-universe successor of the #263 file-scoped probe (whose checks
   * became the ladder's rungs 1-2).
   */
  private static WildcardBindingResolution.Verdict verdict(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      List<String> methodTypeParameters) {
    return WildcardBindingResolution.adjudicate(
        scanner, file, owner, rawBlock, row.simpleName(),
        AnnotationSurfaceRegistry.canonicalSet(row),
        row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
        methodTypeParameters);
  }

  /** The per-kind visibility-only wildcard marker code. */
  private static String markerCode(AnnotationSurfaceRegistry.Kind kind) {
    return switch (kind) {
      case PROFILE_CLASS, PROFILE_METHOD -> "profile_values_wildcard_ambiguous";
      case CONDITION_CLASS, CONDITION_METHOD -> "condition_values_wildcard_ambiguous";
      default -> "route_values_wildcard_ambiguous";
    };
  }

  private AnnotationSurfaceWildcard() {}
}
