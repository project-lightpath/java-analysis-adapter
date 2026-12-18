package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * The wildcard trust-and-mark machinery of the annotation-surface
 * registry (#262 pilot, #268 generalization): the wildcard-canonical
 * ambiguity probe, the trusted argument/source collectors, and the
 * per-kind visibility marker. EXTRACTED from
 * {@code AnnotationSurfaceRegistry} at #268 — a PMD-forced,
 * behavior-identical move (the registry's WMC crossed the GodClass
 * threshold when the condition/profile lane's source collector landed
 * beside the route argument collector; placement documented per
 * AGENTS).
 *
 * <p>The trust mechanism (the owner direction, PR #263; the follow-up
 * charter is #264): when the wildcard probe's in-file shadowing checks
 * pass, the simple occurrences bind the ONE canonical package — their
 * arguments (or sources) are TRUSTED for value extraction instead of
 * dropped. The caller keeps the visibility marker: the cross-file
 * same-package/inherited shadow (the fragment boundary, #264) can
 * still flip the binding.
 */
final class AnnotationSurfaceWildcard {

  /**
   * The trust-and-mark value fallback's argument list (the owner
   * direction, PR #263; the follow-up charter is #264), or NULL when the
   * probe declines: when the wildcard probe's in-file shadowing checks
   * pass, the simple occurrences bind the ONE canonical package — their
   * arguments (plus the qualified-canonical ones') are TRUSTED for
   * value extraction instead of dropped. The caller keeps the
   * {@code route_values_wildcard_ambiguous} marker: the cross-file
   * same-package/inherited shadow (the fragment boundary, #264) can
   * still flip the binding.
   */
  static List<String> trustedArguments(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return trustedOccurrences(scanner, row, file, owner, rawBlock, false);
  }

  /**
   * The SOURCES channel of the trust-and-mark fold (#268): the same
   * probe, collecting the occurrence SOURCE spellings (the condition
   * lane's evidence shape) instead of the argument texts. NULL when the
   * probe declines — the caller falls back to the canonical occurrence
   * sources.
   */
  static List<String> trustedSources(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return trustedOccurrences(scanner, row, file, owner, rawBlock, true);
  }

  /** The shared collector: the probe, then the per-occurrence filter. */
  private static List<String> trustedOccurrences(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      boolean sources) {
    if (!canonicalAmbiguity(scanner, row, file, owner, rawBlock)) {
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
   * the #202 caps fire exactly as before.
   */
  static JavacAbstentionEvidence ambiguityEvidence(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity) {
    return canonicalAmbiguity(scanner, row, file, owner, rawBlock)
        ? new JavacAbstentionEvidence(
            markerCode(row.kind()), memberIdentity, List.of())
        : JavacAbstentionEvidence.NONE;
  }

  /** The per-kind visibility-only wildcard marker code. */
  private static String markerCode(AnnotationSurfaceRegistry.Kind kind) {
    return switch (kind) {
      case PROFILE_CLASS, PROFILE_METHOD -> "profile_values_wildcard_ambiguous";
      case CONDITION_CLASS, CONDITION_METHOD -> "condition_values_wildcard_ambiguous";
      default -> "route_values_wildcard_ambiguous";
    };
  }

  /**
   * The wildcard-canonical ambiguity probe (CodeRabbit round 2,
   * PR #263): TRUE when a simple-spelling occurrence of the row's name
   * is present in the raw block, the canonical policy DECLINED it (no
   * simple-bound canonical occurrence), and the file carries an
   * on-demand import of one of the row's canonical packages — the
   * simple name MAY bind canonically at runtime (JLS 6.4.1: a
   * same-package namesake wins over an on-demand import, so the
   * binding is genuinely ambiguous to the textual seam). A
   * wildcard-bound value is NOT error-typed when the framework is on
   * the compilation classpath: the runtime value is real, and a
   * mirror-disarmed fallback that drops it mints the route at the
   * WRONG path — the marker below makes that manifestation loud.
   */
  static boolean canonicalAmbiguity(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    boolean canonicalSimple = SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner,
            row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER
                ? InheritedShadowScope.HEADER : InheritedShadowScope.BODY,
            file, owner, rawBlock, row.simpleName(),
            AnnotationSurfaceRegistry.canonicalSet(row),
            row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER)
        .stream()
        .anyMatch(occurrence -> SourceMetadataScanner.annotationType(occurrence.source())
            .equals(row.simpleName()));
    if (canonicalSimple) {
      return false;
    }
    // CodeRabbit round 3 (PR #263): an EXPLICIT single-type import of the
    // simple name — canonical or not — provably wins the binding over
    // the on-demand import (JLS 6.4.1: single-type beats on-demand), so
    // the wildcard is not the binding force and there is no ambiguity.
    // (A canonical import already returned false above; a noncanonical
    // one makes the binding provably NOT canonical — no marker.)
    if (!SourceMetadataScanner.importedTypes(row.simpleName(), file).isEmpty()) {
      return false;
    }
    // CodeRabbit round 5 (the trust-path shadow fix, a Major): the
    // IN-FILE namesake shadows also provably win over the on-demand
    // import, and TRUSTING a shadowed occurrence fabricates its value.
    // Two forms, scope-aware (JLS 6.4.1/6.3):
    // (a) a same-compilation-unit TOP-LEVEL type named X — in scope for
    //     the whole CU, above the on-demand form;
    // (b) a MEMBER type named X in the occurrence owner's enclosing
    //     chain — the #246-B guard, body-scoped for method blocks,
    //     header-scoped for class headers (JDK-4901280: a SELF-member
    //     namesake does not shadow at its own header).
    if (sameFileTopLevelNamesake(file, row.simpleName())) {
      return false;
    }
    if (row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER
        ? SourceMetadataScanner.memberTypeShadowsImportForHeader(
            file, row.simpleName(), owner)
        : SourceMetadataScanner.memberTypeShadowsImportFor(
            file, row.simpleName(), owner)) {
      return false;
    }
    boolean simplePresent = SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())
        .stream()
        .anyMatch(occurrence -> SourceMetadataScanner.annotationType(occurrence.source())
            .equals(row.simpleName()));
    if (!simplePresent) {
      return false;
    }
    return row.canonicalFqns().stream()
        .map(fqn -> fqn.substring(0, fqn.lastIndexOf('.')))
        .anyMatch(SourceMetadataScanner.onDemandImportPackages(file)::contains);
  }

  /**
   * A same-compilation-unit TOP-LEVEL type named {@code simpleName} (a
   * declaration not nested inside any other declared type) — in scope
   * for the whole compilation unit, ranking above an on-demand import
   * (JLS 6.4.1). Nested member namesakes are NOT top-level; their
   * scope-aware handling is the #246-B guard. Delegates to the SHARED
   * helper (#267 implementation-review round 2: the byte-equivalent
   * private twins deduped — behavior-identical).
   */
  private static boolean sameFileTopLevelNamesake(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake(file, simpleName);
  }

  private AnnotationSurfaceWildcard() {}
}
